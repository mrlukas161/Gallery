package org.fossify.gallery.pccamera

import android.annotation.SuppressLint
import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.graphics.Rect
import android.graphics.YuvImage
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.provider.Settings
import android.view.MotionEvent
import android.view.OrientationEventListener
import android.view.View
import android.view.WindowManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.setupDialogStuff
import org.fossify.commons.extensions.updateTextColors
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.NavigationIcon
import org.fossify.gallery.helpers.ShutterSound
import org.fossify.gallery.R
import org.fossify.gallery.activities.SimpleActivity
import org.fossify.gallery.databinding.ActivityPcCameraBinding
import org.fossify.gallery.services.HttpSyncService
import java.io.ByteArrayOutputStream
import java.time.LocalDateTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

// Nastavenia → „Fotoaparát pre PC“ (aj z notifikácie Servera pre PC). Kým je obrazovka otvorená v popredí, beží
// fotoaparát (CameraX – už je v appke kvôli Sfére, nič nové sa nepridáva): náhľad na displeji, náhľadové snímky pre
// web (ImageAnalysis -> JPEG ~1280 px, 12 snímok/s, len kým sa PC pozerá) a fotka v plnom rozlíšení na požiadanie
// z PC (POST /api/camera/shot -> PcCameraHub -> takePicture do DCIM/Camera cez MediaStore). Obrazovka nezhasne.
// Pri odchode (onPause) sa kamera hneď uvoľní a PC dostane 409 camera_closed — nič nebeží na pozadí.
@Suppress("TooManyFunctions")
class PcCameraActivity : SimpleActivity() {
    private val binding by viewBinding(ActivityPcCameraBinding::inflate)
    private val main = Handler(Looper.getMainLooper())
    private val hub = PcCameraHub.SHARED

    // kódovanie náhľadu pre PC a ukladanie fotiek mimo hlavného vlákna
    private val encoder: ExecutorService = Executors.newSingleThreadExecutor()
    private val saver: ExecutorService = Executors.newSingleThreadExecutor()
    private val pacer = FramePacer(PcCameraLogic.FPS)

    private var provider: ProcessCameraProvider? = null

    @Volatile
    private var capture: ImageCapture? = null
    private var analysis: ImageAnalysis? = null
    private var camera: Camera? = null
    private var front = false
    private var resumed = false

    // o povolenie sa sama pýta len raz za otvorenie (po systémovej otázke príde onResume znova)
    private var askedHere = false
    private var sound: ShutterSound? = null

    // nečinnosť: po PcCameraIdle.IDLE_MS bez záberu, pohľadu z PC a ťuknutia sa kamera uvoľní
    // (vysvetlenie + „Pokračovať“)
    private val idleTimer = PcCameraIdle()
    private var idleDialog: androidx.appcompat.app.AlertDialog? = null

    @Volatile
    private var info = PcCameraHub.Info()

    private val bridge = object : PcCameraHub.Camera {
        override val info: PcCameraHub.Info get() = this@PcCameraActivity.info
        override fun shoot(timeoutMs: Long): String = shootBlocking(timeoutMs)
    }

    private val cameraPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startCamera() else showNoPermission()
    }

    // otočenie telefónu (obrazovka je na výšku) -> otočenie fotky aj náhľadu pre PC
    private val orientation by lazy {
        object : OrientationEventListener(this) {
            override fun onOrientationChanged(deg: Int) {
                val rot = PcCameraLogic.targetRotation(deg) ?: return
                capture?.targetRotation = rot
                analysis?.targetRotation = rot
            }
        }
    }

    private val ticker = object : Runnable {
        override fun run() {
            updateStatus()
            if (idleTimer.expired(hub.wantsFrames(), hub.shots)) {
                sleepIdle()
                return
            }
            main.postDelayed(this, STATUS_EVERY_MS)
        }
    }

    // náhľad kamery: ťuknutie = zaostrenie (performClick sa volá vo focusAt), lint ho cez lambdu nevidí
    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        setupEdgeToEdge(
            padTopSystem = listOf(binding.pcCameraAppbar),
            padBottomSystem = listOf(binding.pcCameraHolder),
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        binding.pcCameraSwitch.setOnClickListener {
            front = !front
            if (resumed) bindCamera()
        }
        binding.pcCameraServer.setOnClickListener {
            HttpSyncService.start(this)
            main.postDelayed({ updateStatus() }, SERVER_START_MS)
        }
        binding.pcCameraGrant.setOnClickListener { askPermission(fromButton = true) }
        binding.pcCameraPreview.setOnTouchListener { v, e -> focusAt(v, e) }
    }

    override fun onResume() {
        super.onResume()
        setupTopAppBar(binding.pcCameraAppbar, NavigationIcon.Arrow)
        updateTextColors(binding.pcCameraHolder)
        resumed = true
        // uspatá pre nečinnosť: vysvetlenie ostáva, kamera aj displej sa zapnú až po „Pokračovať“
        if (idleTimer.sleeping) return
        // po návrate do obrazovky odpočet nečinnosti odznova a displej zasa drží
        idleDialog?.dismiss()
        idleDialog = null
        idleTimer.restart(hub.shots)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        when {
            hasPermission() -> startCamera()
            !askedHere -> {
                askedHere = true
                askPermission(fromButton = false)
            }
            else -> showNoPermission()
        }
        main.post(ticker)
    }

    override fun onPause() {
        resumed = false
        main.removeCallbacks(ticker)
        stopCamera()
        super.onPause()
    }

    // každé ťuknutie na displej = používateľ je pri mobile
    override fun onUserInteraction() {
        super.onUserInteraction()
        idleTimer.touch()
    }

    // zabudnutá obrazovka: uvoľniť kameru, nechať displej zhasnúť (FLAG_KEEP_SCREEN_ON preč) a vysvetliť
    private fun sleepIdle() {
        idleTimer.sleep()
        stopCamera()
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val minutes = (PcCameraIdle.IDLE_MS / MINUTE_MS).toInt()
        val view = android.widget.TextView(this).apply {
            val pad = resources.getDimensionPixelSize(org.fossify.commons.R.dimen.activity_margin)
            setPadding(pad, pad, pad, 0)
            text = getString(R.string.server_kamera_idle_message, minutes)
            setTextColor(getProperTextColor())
        }
        val builder = getAlertDialogBuilder()
            .setPositiveButton(R.string.server_kamera_idle_continue) { _, _ -> resumeAfterIdle() }
            .setNegativeButton(org.fossify.commons.R.string.close) { _, _ -> finish() }
            .setOnCancelListener { finish() }
        setupDialogStuff(view, builder, R.string.server_kamera_idle_title) { idleDialog = it }
    }

    private fun resumeAfterIdle() {
        idleDialog = null
        idleTimer.restart(hub.shots)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (resumed) {
            if (provider == null) startCamera() else bindCamera()
        }
        main.post(ticker)
    }

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        sound?.release()
        sound = null
        encoder.shutdown()
        saver.shutdown()
        super.onDestroy()
    }

    // ---------------------------------------------------------------- povolenie

    private fun hasPermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    // najprv vysvetlenie (prečo appka galérie chce fotoaparát), potom systémová otázka; po trvalom odmietnutí
    // tlačidlo otvorí nastavenia appky
    private fun askPermission(fromButton: Boolean) {
        if (fromButton && !shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) && permissionAsked()) {
            openAppSettings()
            return
        }
        val view = android.widget.TextView(this).apply {
            val pad = resources.getDimensionPixelSize(org.fossify.commons.R.dimen.activity_margin)
            setPadding(pad, pad, pad, 0)
            setText(R.string.kamera_perm_message)
            setTextColor(getProperTextColor())
        }
        getAlertDialogBuilder()
            .setPositiveButton(R.string.kamera_perm_ok) { _, _ ->
                markPermissionAsked()
                cameraPermission.launch(Manifest.permission.CAMERA)
            }
            .setNegativeButton(org.fossify.commons.R.string.cancel) { _, _ -> showNoPermission() }
            .apply { setupDialogStuff(view, this, R.string.kamera_perm_title) }
    }

    private fun prefs() = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun permissionAsked() = prefs().getBoolean(KEY_ASKED, false)
    private fun markPermissionAsked() = prefs().edit().putBoolean(KEY_ASKED, true).apply()

    private fun openAppSettings() {
        try {
            val uri = Uri.fromParts("package", packageName, null)
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri))
        } catch (ignored: RuntimeException) {
        }
    }

    private fun showNoPermission() {
        binding.pcCameraGrant.visibility = View.VISIBLE
        binding.pcCameraStatus.setText(R.string.kamera_perm_denied)
    }

    // ---------------------------------------------------------------- kamera

    private fun startCamera() {
        binding.pcCameraGrant.visibility = View.GONE
        if (sound == null) sound = ShutterSound(this).also { it.load() }
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            try {
                provider = future.get()
                if (resumed) bindCamera()
            } catch (ignored: Exception) {
                binding.pcCameraStatus.setText(R.string.kamera_failed)
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun bindCamera() {
        val p = provider ?: return
        if (isDestroyed || !resumed) return
        hub.detach(bridge)
        p.unbindAll()
        val ratio = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
        binding.pcCameraPreview.scaleType = PreviewView.ScaleType.FIT_CENTER
        binding.pcCameraPreview.implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        val pv = Preview.Builder().setResolutionSelector(ratio.build()).build()
        pv.setSurfaceProvider(binding.pcCameraPreview.surfaceProvider)
        val ic = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setJpegQuality(PcCameraLogic.PHOTO_QUALITY)
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
                    .build(),
            )
            .build()
        val an = ImageAnalysis.Builder()
            .setResolutionSelector(
                ratio.setResolutionStrategy(
                    ResolutionStrategy(
                        android.util.Size(PcCameraLogic.PREVIEW_W, PcCameraLogic.PREVIEW_H),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER,
                    ),
                ).build(),
            )
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
            .build()
        an.setAnalyzer(encoder) { img -> onFrame(img) }
        val selector = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        try {
            camera = p.bindToLifecycle(this, selector, pv, an, ic)
        } catch (ignored: Exception) {
            // napr. tablet bez zadného fotoaparátu -> skúsiť ten druhý
            if (!front && p.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                front = true
                bindCamera()
            } else {
                binding.pcCameraStatus.setText(R.string.kamera_failed)
            }
            return
        }
        capture = ic
        analysis = an
        val res = ic.resolutionInfo?.resolution
        info = PcCameraHub.Info(photoW = res?.width ?: 0, photoH = res?.height ?: 0, front = front)
        binding.pcCameraSwitch.beVisibleIf(
            p.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) && p.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA),
        )
        orientation.enable()
        hub.attach(bridge)
        updateStatus()
    }

    private fun stopCamera() {
        hub.detach(bridge)
        orientation.disable()
        capture = null
        analysis = null
        camera = null
        provider?.unbindAll()
    }

    private fun ProcessCameraProvider.hasCamera(sel: CameraSelector): Boolean = try {
        hasCamera(sel)
    } catch (ignored: Exception) {
        false
    }

    // ťuknutie do náhľadu = zaostriť a nastaviť expozíciu na to miesto
    private fun focusAt(v: View, e: MotionEvent): Boolean {
        if (e.action != MotionEvent.ACTION_UP) return true
        val cam = camera ?: return true
        val point = binding.pcCameraPreview.meteringPointFactory.createPoint(e.x, e.y)
        try {
            cam.cameraControl.startFocusAndMetering(FocusMeteringAction.Builder(point).build())
        } catch (ignored: Exception) {
        }
        v.performClick()
        return true
    }

    // náhľadová snímka pre PC: len kým sa PC pozerá a najviac FPS za sekundu; otočenie ako EXIF značka
    private fun onFrame(img: ImageProxy) {
        try {
            if (!hub.wantsFrames() || !pacer.take(SystemClock.elapsedRealtime())) return
            val w = img.width
            val h = img.height
            val pl = img.planes
            val nv21 = Nv21.from(
                w, h, pl[0].buffer, pl[0].rowStride, pl[1].buffer, pl[2].buffer, pl[1].rowStride, pl[1].pixelStride,
            )
            val out = ByteArrayOutputStream(w * h / JPEG_SIZE_GUESS)
            YuvImage(nv21, ImageFormat.NV21, w, h, null)
                .compressToJpeg(Rect(0, 0, w, h), PcCameraLogic.PREVIEW_QUALITY, out)
            val rot = img.imageInfo.rotationDegrees
            val turned = rot == ROT_90 || rot == ROT_270
            info = info.copy(frameW = if (turned) h else w, frameH = if (turned) w else h)
            hub.publish(JpegOrient.withOrientation(out.toByteArray(), rot))
        } catch (ignored: RuntimeException) {
        } finally {
            img.close()
        }
    }

    // volá vlákno servera (PcCameraHub.shoot): odfotí do DCIM/Camera a čaká na uloženie
    private fun shootBlocking(timeoutMs: Long): String {
        val ic = capture ?: throw PcCameraHub.Failure(PcCameraHub.CLOSED)
        val done = CountDownLatch(1)
        var uri: Uri? = null
        var failed: String? = null
        val name = PcCameraLogic.photoName(LocalDateTime.now())
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DCIM + "/" + PcCameraLogic.SUBDIR)
            }
        }
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val opts = ImageCapture.OutputFileOptions.Builder(contentResolver, collection, values).build()
        main.post {
            if (capture !== ic) {
                failed = PcCameraHub.CLOSED
                done.countDown()
                return@post
            }
            ic.takePicture(opts, saver, object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    uri = output.savedUri
                    done.countDown()
                }

                override fun onError(exception: ImageCaptureException) {
                    failed = if (capture == null) PcCameraHub.CLOSED else PcCameraHub.FAILED
                    done.countDown()
                }
            })
            onShutter()
        }
        val error = when {
            !done.await(timeoutMs, TimeUnit.MILLISECONDS) -> PcCameraHub.TIMEOUT
            failed != null -> failed
            uri == null -> PcCameraHub.FAILED
            else -> null
        }
        error?.let { throw PcCameraHub.Failure(it) }
        return uri.toString()
    }

    // zvuk spúšte a blesk na displeji: v mobile je vidno, že PC práve fotí
    private fun onShutter() {
        try {
            sound?.play()
        } catch (ignored: RuntimeException) {
        }
        val f = binding.pcCameraFlash
        f.animate().cancel()
        f.alpha = FLASH_ALPHA
        f.visibility = View.VISIBLE
        f.animate().alpha(0f).setDuration(FLASH_MS).withEndAction { f.visibility = View.GONE }.start()
        main.postDelayed({ updateStatus() }, FLASH_MS)
    }

    // ---------------------------------------------------------------- stav pre používateľa

    private fun updateStatus() {
        if (!hasPermission()) return
        val running = HttpSyncService.isRunning
        binding.pcCameraServer.beVisibleIf(!running)
        binding.pcCameraStatus.text = when {
            !running -> getString(R.string.kamera_server_off)
            hub.wantsFrames() -> getString(R.string.kamera_pc_watching, hub.shots)
            else -> {
                val links = HttpSyncService.linksText(this).ifEmpty { getString(R.string.kamera_no_address) }
                getString(R.string.kamera_open_on_pc, links)
            }
        }
    }

    companion object {
        private const val PREFS = "galeria_pc_camera"
        private const val KEY_ASKED = "perm_asked"
        private const val STATUS_EVERY_MS = 1_000L
        private const val MINUTE_MS = 60_000L
        private const val SERVER_START_MS = 1_200L
        private const val FLASH_MS = 250L
        private const val FLASH_ALPHA = 0.7f
        private const val ROT_90 = 90
        private const val ROT_270 = 270
        private const val JPEG_SIZE_GUESS = 8

        fun start(context: Context) {
            context.startActivity(Intent(context, PcCameraActivity::class.java))
        }
    }
}
