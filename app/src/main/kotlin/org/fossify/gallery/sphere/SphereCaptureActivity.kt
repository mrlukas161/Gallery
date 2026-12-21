package org.fossify.gallery.sphere

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.media.AudioManager
import android.media.MediaActionSound
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.Surface
import android.view.View
import android.view.WindowManager
import android.widget.PopupMenu
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.ZoomState
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.Observer
import org.fossify.commons.extensions.formatSize
import org.fossify.commons.extensions.viewBinding
import org.fossify.gallery.BuildConfig
import org.fossify.gallery.R
import org.fossify.gallery.activities.SimpleActivity
import org.fossify.gallery.databinding.ActivitySphereCaptureBinding
import org.fossify.gallery.spherecore.Mat3
import org.fossify.gallery.spherecore.PanoFrame
import org.fossify.gallery.spherecore.SphereFrame
import org.fossify.gallery.spherecore.SphereLens
import org.fossify.gallery.spherecore.SphereSession
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.min

/**
 * Sféra: snímanie guľovej fotky s navádzaním (CameraX + senzor natočenia + [CaptureGuide]) a obrazovka
 * výsledku skladania. Skladanie robí [SphereStitchService], táto aktivita len sleduje jeho stav.
 */
class SphereCaptureActivity : SimpleActivity() {
    private enum class Mode { CAPTURE, RESULT }

    private val binding by viewBinding(ActivitySphereCaptureBinding::inflate)
    private val handler = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()

    // hľadanie rozloženia cieľov môže trvať minúty na pomalom zariadení — vlastné vlákno, aby nezdržalo ostatné úlohy
    private val targetWorker = Executors.newSingleThreadExecutor()
    private var mode = Mode.CAPTURE

    // ladiaci ukážkový režim (len DEBUG): am start … --ez demo_sweep true [--ei demo_max N]
    private var demo = false
    private var demoMax = 0
    private var demoManualLock = false // ladenie: ručný zámok prepínačom pred prvým záberom (--ez demo_manual_lock true)
    private var demoManualLockDone = false
    private var demoJitter = false // ladenie: simulované chvenie ruky (--ez demo_jitter true)
    private var demoHold = 0 // ladenie: po N zábere sa simulácia zastaví a ďalej ovláda používateľ

    // kamera
    private var provider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var preview: Preview? = null
    private var imageCapture: ImageCapture? = null
    private var baseFov = LensFov.ASSUMED
    private var baseSource = "assumed"
    private var minZoom = 1f
    private var zoomInit = false
    private var wideChosen = true
    private val zoomObserver = Observer<ZoomState> { zs -> if (!zoomInit) onZoomReady(zs) }
    private val streamObserver = Observer<PreviewView.StreamState> { s ->
        if (s == PreviewView.StreamState.STREAMING) onStreaming()
    }

    // navádzanie a relácia
    private var guide = CaptureGuide(LensFov.ASSUMED.hDeg, LensFov.ASSUMED.vDeg, emptyList())
    private var targetsReady = false
    private var orientation: OrientationSource? = null
    private var sessionDir: File? = null
    private val frames = ArrayList<SphereFrame>()
    private var lens = SphereLens(1.0, LensFov.ASSUMED.hDeg, LensFov.ASSUMED.vDeg, 0, 0, "assumed")
    private var headingDeg: Double? = null
    private var exposureLocked = false
    private var startedMs = 0L

    @Volatile
    private var curR: Mat3 = Mat3.identity()
    private var busy = false
    private var lastState: GuideState? = null
    private var lastHintKey = ""
    private var prevAligned = false
    private var tickTarget = -1
    private var tickMs = 0L
    private var cameraStarted = false
    private var streaming = false
    private var bindAttempts = 0

    private var sound: MediaActionSound? = null

    // expozícia z výsledkov kamery (náhľad aj ostrý záber); píše vlákno kamery, číta hlavné
    @Volatile private var lastSnap: ExposureSnap? = null
    @Volatile private var lastStillSnap: ExposureSnap? = null
    // len náhľad: ostrý záber môže mať iný čas a ISO pri rovnakom jase, zámok sa posudzuje z náhľadu
    @Volatile private var lastPreviewSnap: ExposureSnap? = null
    private var captureStartMs = 0L
    private val exposureCallback = object : CameraCaptureSession.CaptureCallback() {
        override fun onCaptureCompleted(session: CameraCaptureSession, request: CaptureRequest, result: TotalCaptureResult) {
            val snap = ExposureSnap(
                aeState = result.get(CaptureResult.CONTROL_AE_STATE),
                aeLockReq = request.get(CaptureRequest.CONTROL_AE_LOCK),
                expNs = result.get(CaptureResult.SENSOR_EXPOSURE_TIME) ?: 0L,
                iso = result.get(CaptureResult.SENSOR_SENSITIVITY) ?: 0,
                atMs = SystemClock.elapsedRealtime(),
            )
            lastSnap = snap
            if (request.get(CaptureRequest.CONTROL_CAPTURE_INTENT) == CaptureRequest.CONTROL_CAPTURE_INTENT_STILL_CAPTURE) lastStillSnap = snap
            else lastPreviewSnap = snap
        }
    }

    // overenie zámku expozície a čakanie na ustálenie po návrate z pozadia
    private var lockChecked = false
    private var lockConfirmedState: Boolean? = null
    private var lockHeldState: Boolean? = null
    private val verifyLockRunnable = Runnable { verifyLock() }
    private var settleDeadlineMs = 0L
    private var settleStartMs = 0L
    private var lockRef: ExposureSnap? = null // expozícia náhľadu v čase overenia zámku
    private var previewHeldState: Boolean? = null // drží náhľad expozíciu od zamknutia?
    private var settleWhy = "" // do logu: prečo sa zamyká
    private val lockWatchRunnable = object : Runnable { override fun run() { watchLock() } }
    private val settleRunnable = object : Runnable {
        override fun run() {
            if (isDestroyed || !exposureLocked) return
            // rozhoduje len snímka náhľadu, ktorá prišla až po žiadosti o zámok (stará by mohla hlásiť ustálené z minula)
            val s = lastPreviewSnap
            val settled = s != null && s.atMs >= settleStartMs && aeSettled(s.aeState)
            if (settled || SystemClock.elapsedRealtime() >= settleDeadlineMs) {
                Log.i(TAG, "zámok ($settleWhy): AE aeState=${s?.aeState} ustálené=$settled čas=${s?.expSec} iso=${s?.iso}")
                if (setAeAwbLock(true)) scheduleVerifyLock() else {
                    exposureLocked = false
                    updateLockText()
                }
            } else handler.postDelayed(this, 100)
        }
    }

    // výsledok
    private var resultDir: File? = null
    private var thumbShownFor: String? = null

    private val cameraPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onCameraPermitted() else {
            Toast.makeText(this, R.string.sfera_c_perm_denied, Toast.LENGTH_LONG).show()
            finish()
        }
    }
    private var pendingStitchDir: File? = null
    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        pendingStitchDir?.let { runStitch(it) }
        pendingStitchDir = null
    }

    private val orientListener = OrientationSource.Listener { r, speed, _ -> onOrientation(r, speed) }

    private val pollRunnable = object : Runnable {
        override fun run() {
            if (mode != Mode.RESULT) return
            renderResult()
            handler.postDelayed(this, 300)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        setupEdgeToEdge(
            padTopSystem = listOf(binding.sphereTopbar, binding.sphereResultContent),
            padBottomSystem = listOf(binding.sphereBottombar)
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        worker.execute { SphereStore.purgeEmpty(this) }
        demo = BuildConfig.DEBUG && intent.getBooleanExtra("demo_sweep", false)
        demoMax = if (demo) intent.getIntExtra("demo_max", 0) else 0
        demoHold = if (demo) intent.getIntExtra("demo_hold", 0) else 0
        demoJitter = demo && intent.getBooleanExtra("demo_jitter", false)
        demoManualLock = demo && intent.getBooleanExtra("demo_manual_lock", false)
        binding.sphereGuide.setGuide(guide)
        setupClicks()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = onClosePressed()
        })

        val running = SphereStitchService.state
        if (intent.getBooleanExtra(EXTRA_SHOW_RESULT, false) && running !is SphereStitchService.State.Idle) {
            showResult()
            return
        }
        showCaptureViews()
        updateUi()
        ensureCameraPermission()
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_SHOW_RESULT, false) && SphereStitchService.state !is SphereStitchService.State.Idle) {
            showResult()
        }
    }

    override fun onStart() {
        super.onStart()
        if (mode == Mode.CAPTURE && cameraStarted) startOrientation()
        else if (mode == Mode.RESULT) handler.post(pollRunnable)
    }

    override fun onResume() {
        super.onResume()
        if (mode == Mode.CAPTURE && exposureLocked) {
            if (lockChecked) {
                handler.removeCallbacks(lockWatchRunnable)
                handler.postDelayed(lockWatchRunnable, 1000)
            } else {
                // zamykanie prerušila pauza
                settleDeadlineMs = SystemClock.elapsedRealtime() + 1500L
                handler.removeCallbacks(settleRunnable)
                handler.post(settleRunnable)
            }
        }
    }

    override fun onPause() {
        handler.removeCallbacks(settleRunnable)
        handler.removeCallbacks(verifyLockRunnable)
        handler.removeCallbacks(lockWatchRunnable)
        super.onPause()
    }

    override fun onStop() {
        orientation?.stop()
        handler.removeCallbacks(pollRunnable)
        super.onStop()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        orientation?.stop()
        sound?.release()
        worker.shutdown()
        targetWorker.shutdown()
        super.onDestroy()
    }

    // ---------------------------------------------------------------- ovládanie

    private fun setupClicks() {
        binding.sphereClose.setOnClickListener { onClosePressed() }
        binding.sphereShutter.setOnClickListener { onShutter() }
        binding.sphereUndo.setOnClickListener { onUndo() }
        binding.sphereDone.setOnClickListener { onDonePressed() }
        binding.sphereMore.setOnClickListener { v ->
            PopupMenu(this, v).apply {
                menu.add(R.string.sfera_c_btn_sources)
                setOnMenuItemClickListener { showSourcesDialog(); true }
            }.show()
        }
        binding.sphereLensWide.setOnClickListener { if (frames.isEmpty()) applyLens(true) }
        binding.sphereLensMain.setOnClickListener { if (frames.isEmpty()) applyLens(false) }
        // voľby sa pamätajú; zámok platí od prvého záberu, zvuk sa smie prepínať aj počas snímania
        binding.sphereLockExposure.isChecked = optPrefs().getBoolean(OPT_LOCK_EXPOSURE, true)
        binding.sphereShutterSound.isChecked = optPrefs().getBoolean(OPT_SHUTTER_SOUND, true)
        updateLockText()
        binding.sphereLockExposure.setOnCheckedChangeListener { _, checked ->
            optPrefs().edit().putBoolean(OPT_LOCK_EXPOSURE, checked).apply()
            onLockSwitch(checked)
        }
        binding.sphereShutterSound.setOnCheckedChangeListener { _, checked ->
            optPrefs().edit().putBoolean(OPT_SHUTTER_SOUND, checked).apply()
        }
        binding.sphereTipsOk.setOnClickListener {
            binding.sphereTips.visibility = View.GONE
            prefs().edit().putBoolean(PREF_TIPS, true).apply()
        }
        binding.sphereBtnView.setOnClickListener { openViewer() }
        binding.sphereBtnNew.setOnClickListener { startNewSession() }
        binding.sphereBtnZip.setOnClickListener { exportZip() }
        binding.sphereBtnRetry.setOnClickListener { retryStitch() }
        binding.sphereBtnCancel.setOnClickListener { SphereStitchService.requestCancel() }
        binding.sphereBtnSources.setOnClickListener { showSourcesDialog() }
        binding.sphereBtnClose.setOnClickListener { finish() }
    }

    private fun prefs() = getSharedPreferences(PREFS, MODE_PRIVATE)

    /** Voľby obrazovky snímania (zvuk spúšte, zámok expozície). */
    private fun optPrefs() = getSharedPreferences("sfera", MODE_PRIVATE)

    private fun showCaptureViews() {
        mode = Mode.CAPTURE
        handler.removeCallbacks(pollRunnable)
        binding.sphereResult.visibility = View.GONE
        for (v in listOf(binding.spherePreview, binding.sphereGuide, binding.sphereTopbar, binding.sphereBottombar)) {
            v.visibility = View.VISIBLE
        }
        if (!prefs().getBoolean(PREF_TIPS, false) && !demo) binding.sphereTips.visibility = View.VISIBLE
    }

    private fun onClosePressed() {
        if (mode == Mode.RESULT) {
            finish()
            return
        }
        if (frames.isNotEmpty()) {
            AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.sfera_c_discard_title)
                .setMessage(getString(R.string.sfera_c_discard_message, frames.size))
                .setPositiveButton(R.string.sfera_c_discard_yes) { _, _ ->
                    sessionDir?.let { d -> worker.execute { SphereStore.delete(d) } }
                    finish()
                }
                .setNegativeButton(R.string.sfera_c_discard_no, null)
                .show()
        } else {
            sessionDir?.let { SphereStore.delete(it) }
            finish()
        }
    }

    private fun onShutter() {
        if (busy || mode != Mode.CAPTURE || imageCapture == null || !targetsReady) return
        binding.sphereTips.visibility = View.GONE
        if (!guide.hasFirstFrame) {
            if (lastState?.firstFrameReady != true) {
                Toast.makeText(this, R.string.sfera_c_first_not_ready, Toast.LENGTH_SHORT).show()
                return
            }
            capture(0)
        } else {
            capture(guide.targetForManualShot(curR)) // −1 = ručný záber mimo cieľov
        }
    }

    private fun onUndo() {
        if (busy || frames.isEmpty()) return
        guide.undoLast() ?: return
        val f = frames.removeAt(frames.size - 1)
        val d = sessionDir
        if (d != null) File(d, f.file).delete()
        binding.sphereGuide.removeThumb(f.file)
        if (frames.isEmpty()) {
            unlockExposure()
            headingDeg = null
            sessionDir?.let { SphereStore.delete(it) }
            sessionDir = null
        } else {
            recomputeLockHeld(false)
            saveSession(false)
        }
        updateUi()
    }

    private fun onDonePressed() {
        if (busy || frames.size < 2) return
        if (!guide.horizonComplete && !guide.isComplete) {
            AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(R.string.sfera_c_partial_title)
                .setMessage(R.string.sfera_c_partial_message)
                .setPositiveButton(R.string.sfera_c_partial_yes) { _, _ -> finishSession() }
                .setNegativeButton(R.string.sfera_c_partial_no, null)
                .show()
        } else {
            finishSession()
        }
    }

    // ---------------------------------------------------------------- povolenia a štart kamery

    private fun ensureCameraPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            onCameraPermitted()
            return
        }
        if (demo) {
            cameraPermission.launch(Manifest.permission.CAMERA)
            return
        }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(R.string.sfera_c_perm_title)
            .setMessage(R.string.sfera_c_perm_message)
            .setCancelable(false)
            .setPositiveButton(R.string.sfera_c_perm_ok) { _, _ -> cameraPermission.launch(Manifest.permission.CAMERA) }
            .setNegativeButton(R.string.sfera_c_perm_cancel) { _, _ -> finish() }
            .show()
    }

    private fun onCameraPermitted() {
        if (orientation == null) {
            val o = if (demo) DemoOrientationSource({ demoPose() }, demoJitter) else SensorOrientationSource(this)
            if (o is SensorOrientationSource && !o.available) {
                Toast.makeText(this, R.string.sfera_c_no_sensor, Toast.LENGTH_LONG).show()
                finish()
                return
            }
            orientation = o
        }
        cameraStarted = true
        startCamera()
        startOrientation()
        if (!demo) offerResume()
    }

    private fun startOrientation() {
        orientation?.start(orientListener)
    }

    private fun offerResume() {
        if (frames.isNotEmpty() || sessionDir != null) return
        worker.execute {
            val found = SphereStore.findResumable(this)
            if (found != null) runOnUiThread {
                if (isFinishing || isDestroyed || frames.isNotEmpty()) return@runOnUiThread
                val (dir, session) = found
                AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle(R.string.sfera_c_resume_title)
                    .setMessage(R.string.sfera_c_resume_message)
                    .setCancelable(false)
                    .setPositiveButton(getString(R.string.sfera_c_resume_stitch, session.frames.size)) { _, _ ->
                        worker.execute {
                            try {
                                session.copy(finished = true).save(dir)
                            } catch (_: Throwable) {
                            }
                            runOnUiThread { startStitching(dir) }
                        }
                    }
                    .setNegativeButton(R.string.sfera_c_resume_discard) { _, _ -> worker.execute { SphereStore.delete(dir) } }
                    .setNeutralButton(R.string.sfera_c_resume_new, null)
                    .show()
            }
        }
    }

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            try {
                provider = future.get()
                bindCamera()
            } catch (e: Throwable) {
                Toast.makeText(this, R.string.sfera_c_camera_failed, Toast.LENGTH_LONG).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun bindCamera() {
        val p = provider ?: return
        if (isDestroyed) return
        p.unbindAll()
        binding.spherePreview.scaleType = PreviewView.ScaleType.FIT_CENTER
        binding.spherePreview.implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        val pvBuilder = Preview.Builder()
            .setResolutionSelector(
                ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY).build()
            )
        Camera2Interop.Extender(pvBuilder).setSessionCaptureCallback(exposureCallback)
        val pv = pvBuilder.build()
        pv.surfaceProvider = binding.spherePreview.surfaceProvider
        val icBuilder = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .setJpegQuality(95)
            .setTargetRotation(Surface.ROTATION_0)
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(
                        ResolutionStrategy(android.util.Size(4000, 3000), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)
                    )
                    .build()
            )
        Camera2Interop.Extender(icBuilder).setSessionCaptureCallback(exposureCallback)
        val ic = icBuilder.build()
        preview = pv
        imageCapture = ic
        val cam = p.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, pv, ic)
        camera = cam
        zoomInit = false
        streaming = false
        // pri pomalom zariadení sa relácia kamery môže pokaziť (náhľad nedostal plochu včas) — znova viazať
        handler.postDelayed({
            if (!streaming && mode == Mode.CAPTURE && !isDestroyed && bindAttempts < 3 && frames.isEmpty()) {
                bindAttempts++
                bindCamera()
            }
        }, 9000)
        cam.cameraInfo.zoomState.removeObserver(zoomObserver)
        cam.cameraInfo.zoomState.observe(this, zoomObserver)
        binding.spherePreview.previewStreamState.removeObserver(streamObserver)
        binding.spherePreview.previewStreamState.observe(this, streamObserver)
    }

    private fun unbindCamera() {
        camera?.cameraInfo?.zoomState?.removeObserver(zoomObserver)
        binding.spherePreview.previewStreamState.removeObserver(streamObserver)
        provider?.unbindAll()
        camera = null
        imageCapture = null
    }

    /** Skutočný pomer strán zobrazeného obrazu (na výšku). */
    private fun onStreaming() {
        streaming = true
        val res = preview?.resolutionInfo?.resolution ?: return
        val shortSide = min(res.width, res.height).toDouble()
        val longSide = max(res.width, res.height).toDouble()
        if (longSide > 0) binding.sphereGuide.setImageAspect(shortSide / longSide)
    }

    private fun onZoomReady(zs: ZoomState) {
        zoomInit = true
        minZoom = zs.minZoomRatio
        readBaseFov()
        val hasWide = minZoom < 0.95f
        binding.sphereLensWide.visibility = if (hasWide) View.VISIBLE else View.GONE
        binding.sphereLensMain.visibility = if (hasWide) View.VISIBLE else View.GONE
        if (frames.isEmpty()) {
            wideChosen = hasWide
            applyLens(hasWide)
        } else {
            // po návrate do popredia: objektív ostáva, zoom sa len obnoví
            camera?.cameraControl?.setZoomRatio(lens.zoomRatio.toFloat())
            if (exposureLocked) {
                // nezamykať hneď po štarte kamery (neustálená hodnota): počkať na CONVERGED/FLASH_REQUIRED, najviac 2,5 s
                // voľby Camera2CameraControl môžu prežiť nové viazanie kamery a zamkli by neustálenú hodnotu
                setAeAwbLock(false)
                beginLock("návrat z pozadia", 2500L)
            }
        }
        if (demo && demoManualLock && !demoManualLockDone) {
            demoManualLockDone = true
            handler.postDelayed({
                if (isDestroyed) return@postDelayed
                binding.sphereLockExposure.isChecked = false
                binding.sphereLockExposure.isChecked = true
            }, 300)
        }
        if (demo) handler.postDelayed({ demoFirstShot() }, 1500)
    }

    /** Zorné pole hlavného objektívu z charakteristík kamery; záloha = odhad 24 mm ekvivalentu. */
    private fun readBaseFov() {
        var fov = LensFov.ASSUMED
        var src = "assumed"
        try {
            val info = Camera2CameraInfo.from(camera!!.cameraInfo)
            val focal = info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
            val size = info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
            val pix = info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
            val act = info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
            if (focal != null && size != null) {
                var w = size.width.toDouble()
                var h = size.height.toDouble()
                if (pix != null && act != null && pix.width > 0 && pix.height > 0) {
                    w *= act.width().toDouble() / pix.width
                    h *= act.height().toDouble() / pix.height
                }
                LensFov.fromSensor(focal.toDouble(), w, h)?.let {
                    fov = it
                    src = "characteristics"
                }
            }
        } catch (_: Throwable) {
        }
        baseFov = fov
        baseSource = src
    }

    private fun applyLens(wide: Boolean) {
        if (exposureLocked && frames.isEmpty()) unlockExposure()
        wideChosen = wide
        val zoom = if (wide && minZoom < 0.95f) minZoom else 1f
        camera?.cameraControl?.setZoomRatio(zoom)
        val fov = LensFov.withZoom(baseFov, zoom.toDouble())
        binding.sphereGuide.setFov(fov.hDeg, fov.vDeg)
        lens = SphereLens(zoom.toDouble(), fov.hDeg, fov.vDeg, 0, 0, baseSource)
        // hľadanie rozloženia cieľov je pomalé: mimo hlavného vlákna
        targetsReady = false
        val cached = TargetCache.cached(fov.hDeg, fov.vDeg)
        if (cached != null) {
            guide.setFov(fov.hDeg, fov.vDeg, cached)
            targetsReady = true
        } else {
            targetWorker.execute {
                val t = TargetCache.get(fov.hDeg, fov.vDeg)
                runOnUiThread {
                    if (!isDestroyed && frames.isEmpty() && lens.hFovDeg == fov.hDeg && lens.vFovDeg == fov.vDeg) {
                        guide.setFov(fov.hDeg, fov.vDeg, t)
                        targetsReady = true
                        updateUi()
                    }
                }
            }
        }
        updateUi()
    }

    // ---------------------------------------------------------------- snímanie

    private fun onOrientation(r: Mat3, speed: Double) {
        curR = r
        val st = guide.update(r, speed, SystemClock.elapsedRealtime())
        lastState = st
        binding.sphereGuide.update(r, st)
        updateHint(st)
        tickWhenAligned(st)
        if (st.shouldCapture && !busy && mode == Mode.CAPTURE) capture(st.nearest)
    }

    /** Jemné cuknutie, keď sa mobil zarovná na cieľ (pre ten istý cieľ najviac raz za sekundu). */
    private fun tickWhenAligned(st: GuideState) {
        val was = prevAligned
        prevAligned = st.aligned
        if (!st.aligned || was || !st.hasFirstFrame || busy) return
        val now = SystemClock.elapsedRealtime()
        if (st.nearest == tickTarget && now - tickMs < 1000L) return
        tickTarget = st.nearest
        tickMs = now
        try {
            binding.sphereGuide.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        } catch (_: Throwable) {
        }
    }

    private fun capture(target: Int) {
        val ic = imageCapture ?: run { guide.abortCapture(); return }
        if (busy) return
        busy = true
        val dir = ensureSessionDir()
        val file = File(dir, "f_%03d.jpg".format(frames.size))
        var shutterR = curR
        captureStartMs = SystemClock.elapsedRealtime()
        guide.onCaptureStarted(shutterR)
        val options = ImageCapture.OutputFileOptions.Builder(file).build()
        ic.takePicture(options, ContextCompat.getMainExecutor(this), object : ImageCapture.OnImageSavedCallback {
            override fun onCaptureStarted() {
                // okamih spúšte: natočenie sa uloží k záberu
                shutterR = curR
                captureStartMs = SystemClock.elapsedRealtime()
                guide.onCaptureStarted(shutterR)
                feedback()
            }

            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                onFrameSaved(file, target, shutterR)
            }

            override fun onError(exception: ImageCaptureException) {
                file.delete()
                guide.abortCapture()
                busy = false
                dropEmptySession()
                Toast.makeText(this@SphereCaptureActivity, R.string.sfera_c_save_failed, Toast.LENGTH_SHORT).show()
            }
        })
    }

    /** Okamih spúšte: len zvuk, a len keď to režim zvonenia a voľba dovoľujú. Vibrácia počas expozície by rozmazala záber. */
    private fun feedback() {
        try {
            val ringer = (getSystemService(AUDIO_SERVICE) as? AudioManager)?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
            if (!shutterSoundAllowed(ringer, binding.sphereShutterSound.isChecked)) return
            if (sound == null) sound = MediaActionSound().also { it.load(MediaActionSound.SHUTTER_CLICK) }
            sound?.play(MediaActionSound.SHUTTER_CLICK)
        } catch (_: Throwable) {
        }
    }

    /** Po úspešnom uložení záberu: jemné „hotovo, môžeš ísť ďalej“. */
    private fun savedHaptic() {
        try {
            val type = if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
            binding.sphereGuide.performHapticFeedback(type)
        } catch (_: Throwable) {
        }
    }

    /** Expozícia záberu: čerstvý výsledok kamery (do 3 s), inak EXIF súboru. Vráti (čas s, ISO, AE stav, AE lock z požiadavky, zdroj). */
    private class FrameExposure(val expSec: Double?, val iso: Int?, val aeState: Int?, val aeLockReq: Boolean?, val source: String)

    private fun frameExposure(file: File): FrameExposure {
        val snap = lastStillSnap
        // musí byť z tohto záberu (prišla po okamihu spúšte), nie z predchádzajúceho
        if (ExposureWatch.isFresh(snap, SystemClock.elapsedRealtime()) && snap != null && snap.atMs >= captureStartMs && snap.expNs > 0L && snap.iso > 0) {
            return FrameExposure(snap.expSec, snap.iso, snap.aeState, snap.aeLockReq, "výsledok kamery")
        }
        return try {
            val ex = ExifInterface(file.path)
            val t = ex.getAttributeDouble(ExifInterface.TAG_EXPOSURE_TIME, 0.0)
            var iso = ex.getAttributeInt(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, 0)
            if (iso <= 0) iso = ex.getAttributeInt(ExifInterface.TAG_ISO_SPEED_RATINGS, 0)
            val okT = t > 0.0
            val okI = iso > 0
            FrameExposure(if (okT) t else null, if (okI) iso else null, null, null, "EXIF")
        } catch (_: Throwable) {
            FrameExposure(null, null, null, null, "žiadny")
        }
    }

    /** Porovná expozíciu záberov s prvým (len keď je zámok zapnutý): |EV| > 0,5 → zámok nedržal. Snímanie sa neprerušuje. */
    private fun recomputeLockHeld(logNew: Boolean) {
        val f0 = frames.firstOrNull()
        val e0 = f0?.expSec
        val i0 = f0?.iso
        if (!exposureLocked || e0 == null || i0 == null) {
            lockHeldState = null
            updateLockText()
            return
        }
        var compared = false
        var held = true
        for ((k, f) in frames.withIndex()) {
            if (k == 0) continue
            val e = f.expSec ?: continue
            val i = f.iso ?: continue
            compared = true
            val ev = evDiff(e0, i0, e, i)
            if (ExposureWatch.exceeds(ev)) {
                held = false
                if (logNew && k == frames.size - 1) Log.w(TAG, "zámok expozície nedržal: záber $k má $e s ISO $i, prvý $e0 s ISO $i0, rozdiel ${"%.2f".format(ev)} EV")
            }
        }
        lockHeldState = if (compared) held else null
        updateLockText()
    }

    private fun onFrameSaved(file: File, target: Int, shutterR: Mat3) {
        val moved = guide.onCaptureFinished(curR)
        if (moved > CaptureGuide.MAX_MOVE_DEG) {
            file.delete()
            busy = false
            dropEmptySession()
            Toast.makeText(this, R.string.sfera_c_moved, Toast.LENGTH_SHORT).show()
            return
        }
        savedHaptic()
        val first = !guide.hasFirstFrame
        var frameTarget = target
        if (first) {
            val (w, h) = readImageSize(file)
            lens = lens.copy(imageWidth = w, imageHeight = h)
            headingDeg = orientation?.compassHeadingDeg()
            startedMs = System.currentTimeMillis()
            guide.setFirstFrame(shutterR)
            frameTarget = 0
            lockExposure()
        } else {
            guide.markCaptured(target)
        }
        val ex = frameExposure(file)
        frames.add(
            SphereFrame(
                file.name, frameTarget, System.currentTimeMillis(), shutterR, moved,
                expSec = ex.expSec, iso = ex.iso, aeState = ex.aeState, aeLockReq = ex.aeLockReq,
            )
        )
        Log.i(TAG, "záber ${frames.size - 1}: expSec=${ex.expSec} iso=${ex.iso} aeState=${ex.aeState} aeLockReq=${ex.aeLockReq} zdroj=${ex.source}")
        recomputeLockHeld(true)
        saveSession(false)
        addThumb(file, shutterR)
        busy = false
        updateUi()
        if (guide.isComplete || (demoMax > 0 && frames.size >= demoMax)) finishSession()
    }

    private fun addThumb(file: File, r: Mat3) {
        worker.execute {
            val bmp = decodeThumb(file) ?: return@execute
            runOnUiThread {
                if (!isDestroyed && frames.any { it.file == file.name }) binding.sphereGuide.addThumb(file.name, bmp, r)
            }
        }
    }

    private fun dropEmptySession() {
        if (frames.isNotEmpty()) return
        sessionDir?.let { SphereStore.delete(it) }
        sessionDir = null
    }

    private fun ensureSessionDir(): File {
        sessionDir?.let { return it }
        val d = SphereStore.newSessionDir(this)
        sessionDir = d
        return d
    }

    private fun saveSession(finished: Boolean) {
        val d = sessionDir ?: return
        try {
            SphereSession(
                id = d.name,
                device = (Build.MANUFACTURER + " " + Build.MODEL).trim(),
                lens = lens,
                sensor = orientation?.sensorName ?: "",
                headingDeg = headingDeg,
                exposureLocked = exposureLocked,
                frames = frames.toList(),
                startedMs = startedMs,
                finished = finished,
                lockConfirmed = if (exposureLocked) lockConfirmedState else null,
                lockHeld = if (exposureLocked) ExposureWatch.mergeHeld(lockHeldState, previewHeldState) else null,
            ).save(d)
        } catch (e: Throwable) {
            Toast.makeText(this, R.string.sfera_c_save_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun lockExposure() {
        if (!binding.sphereLockExposure.isChecked) return
        if (exposureLocked) return // ručný zámok pred prvým záberom ostáva
        beginLock("prvý záber", 1000L)
    }

    /** Zamkne expozíciu po ustálení AE (CONVERGED/FLASH_REQUIRED), najneskôr po waitMs. */
    private fun beginLock(why: String, waitMs: Long) {
        exposureLocked = true
        lockChecked = false
        lockConfirmedState = null
        previewHeldState = null
        lockRef = null
        settleWhy = why
        handler.removeCallbacks(settleRunnable)
        handler.removeCallbacks(verifyLockRunnable)
        handler.removeCallbacks(lockWatchRunnable)
        settleStartMs = SystemClock.elapsedRealtime()
        settleDeadlineMs = settleStartMs + waitMs
        handler.post(settleRunnable)
        updateLockText()
    }

    /** Ťuknutie na prepínač pred prvým záberom: zapnutie zamyká hneď, vypnutie odomyká. */
    private fun onLockSwitch(checked: Boolean) {
        if (frames.isNotEmpty() || mode != Mode.CAPTURE) { updateLockText(); return }
        if (checked) {
            if (camera == null) { updateLockText(); return } // kamera ešte nebeží: ostane „zamkne prvý záber“
            beginLock("ručne prepínačom", 1500L)
            Toast.makeText(this, R.string.sfera_c_lock_now_toast, Toast.LENGTH_SHORT).show()
        } else unlockExposure()
    }

    private fun watchLock() {
        if (isDestroyed || !exposureLocked || !lockChecked || mode != Mode.CAPTURE) return
        val s = lastPreviewSnap
        if (s != null && ExposureWatch.isFresh(s, SystemClock.elapsedRealtime())) {
            val conf = lockConfirmed(s.aeLockReq, s.aeState)
            val held = ExposureWatch.previewHeld(lockRef, s)
            if (conf != lockConfirmedState || held != previewHeldState) {
                Log.i(TAG, "sledovanie zámku: potvrdený=$conf drží=$held aeLockReq=${s.aeLockReq} aeState=${s.aeState} čas=${s.expSec} iso=${s.iso}, pri zamknutí čas=${lockRef?.expSec} iso=${lockRef?.iso}")
                lockConfirmedState = conf
                previewHeldState = held
                updateLockText()
                if (frames.isNotEmpty()) saveSession(false)
            }
        }
        handler.postDelayed(lockWatchRunnable, 1000)
    }

    /** Po zamknutí počká ~700 ms a z náhľadu zistí, či kamera zámok prijala (AE_LOCK v požiadavke a AE_STATE LOCKED). */
    private fun scheduleVerifyLock() {
        lockChecked = false
        lockConfirmedState = null
        handler.removeCallbacks(verifyLockRunnable)
        handler.postDelayed(verifyLockRunnable, 700)
        updateLockText()
    }

    private fun verifyLock() {
        if (isDestroyed || !exposureLocked) return
        val s = lastPreviewSnap
        val fresh = s != null && ExposureWatch.isFresh(s, SystemClock.elapsedRealtime())
        // bez snímky z náhľadu (spätné volanie nefunguje) = neznáme
        lockConfirmedState = if (fresh) lockConfirmed(s?.aeLockReq, s?.aeState) else null
        if (fresh && s != null && s.expNs > 0 && s.iso > 0) lockRef = s
        lockChecked = true
        handler.removeCallbacks(lockWatchRunnable)
        handler.postDelayed(lockWatchRunnable, 1000)
        Log.i(TAG, "overenie zámku: potvrdený=$lockConfirmedState aeLockReq=${s?.aeLockReq} aeState=${s?.aeState} čerstvá snímka=$fresh")
        updateLockText()
        saveSession(false)
    }

    private fun updateLockText() {
        val label = ExposureWatch.lockLabel(
            binding.sphereLockExposure.isChecked, exposureLocked, lockChecked, lockConfirmedState,
            ExposureWatch.mergeHeld(lockHeldState, previewHeldState)
        )
        val res = when (label) {
            LockLabel.OFF -> R.string.sfera_c_lock_exposure
            LockLabel.PENDING -> R.string.sfera_c_lock_pending
            LockLabel.LOCKING -> R.string.sfera_c_lock_locking
            LockLabel.LOCKED -> R.string.sfera_c_lock_confirmed
            LockLabel.UNCONFIRMED -> R.string.sfera_c_lock_unconfirmed
            LockLabel.NOT_HELD -> R.string.sfera_c_lock_not_held
        }
        binding.sphereLockExposure.setText(res)
    }

    private fun unlockExposure() {
        handler.removeCallbacks(verifyLockRunnable)
        handler.removeCallbacks(settleRunnable)
        handler.removeCallbacks(lockWatchRunnable)
        lockRef = null
        previewHeldState = null
        if (exposureLocked) {
            try {
                camera?.let { Camera2CameraControl.from(it.cameraControl).clearCaptureRequestOptions() }
            } catch (_: Throwable) {
            }
        }
        exposureLocked = false
        lockChecked = false
        lockConfirmedState = null
        lockHeldState = null
        updateLockText()
    }

    private fun setAeAwbLock(lock: Boolean): Boolean {
        val c = camera ?: return false
        return try {
            Camera2CameraControl.from(c.cameraControl).setCaptureRequestOptions(
                CaptureRequestOptions.Builder()
                    .setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, lock)
                    .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, lock)
                    .build()
            )
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun readImageSize(f: File): Pair<Int, Int> {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        var w = o.outWidth
        var h = o.outHeight
        val rot = try {
            ExifInterface(f.path).rotationDegrees
        } catch (_: Throwable) {
            0
        }
        if (rot == 90 || rot == 270) {
            val t = w
            w = h
            h = t
        }
        return w to h
    }

    /** Zmenšenina ~256 px (dlhšia strana) otočená podľa EXIF. */
    private fun decodeThumb(f: File): Bitmap? = try {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        var sample = 1
        while (max(o.outWidth, o.outHeight) / (sample * 2) >= 256) sample *= 2
        val bmp = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
        if (bmp == null) null else {
            val rot = try {
                ExifInterface(f.path).rotationDegrees
            } catch (_: Throwable) {
                0
            }
            val k = 256f / max(bmp.width, bmp.height)
            val m = Matrix().apply { postRotate(rot.toFloat()); postScale(k, k) }
            Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        }
    } catch (_: Throwable) {
        null
    }

    // ---------------------------------------------------------------- stav obrazovky

    private fun updateUi() {
        val started = frames.isNotEmpty()
        binding.sphereCounter.text = getString(R.string.sfera_c_counter, guide.capturedCount, guide.total)
        binding.sphereUndo.alpha = if (started) 1f else 0.35f
        binding.sphereDone.alpha = if (frames.size >= 2) 1f else 0.35f
        binding.sphereMore.visibility = if (started) View.GONE else View.VISIBLE
        binding.sphereLockExposure.isEnabled = !started
        val wideSelected = wideChosen && minZoom < 0.95f
        styleChip(binding.sphereLensWide, wideSelected, !started)
        styleChip(binding.sphereLensMain, !wideSelected, !started)
    }

    private fun styleChip(v: android.widget.TextView, selected: Boolean, enabled: Boolean) {
        v.isSelected = selected
        v.setTextColor(if (selected) Color.BLACK else Color.WHITE)
        v.alpha = if (enabled) 1f else 0.6f
    }

    private fun updateHint(st: GuideState) {
        val tv = binding.sphereHint
        val res: Int? = when {
            guide.isComplete -> null
            !st.hasFirstFrame -> when (st.hint) {
                GuideHint.AIM_HORIZON -> R.string.sfera_c_hint_aim_horizon
                GuideHint.SLOWER -> R.string.sfera_c_hint_slower
                else -> R.string.sfera_c_hint_first
            }

            else -> when (st.hint) {
                GuideHint.SLOWER -> R.string.sfera_c_hint_slower
                GuideHint.HOLD -> R.string.sfera_c_hint_hold
                GuideHint.TURN_RIGHT -> R.string.sfera_c_hint_turn_right
                GuideHint.TURN_LEFT -> R.string.sfera_c_hint_turn_left
                GuideHint.AIM_UP -> R.string.sfera_c_hint_aim_up
                GuideHint.AIM_DOWN -> R.string.sfera_c_hint_aim_down
                GuideHint.ROLL_LEFT -> R.string.sfera_c_hint_roll_left
                GuideHint.ROLL_RIGHT -> R.string.sfera_c_hint_roll_right
                GuideHint.PORTRAIT -> R.string.sfera_c_hint_portrait
                else -> null
            }
        }
        val key = res?.toString() ?: ""
        if (key == lastHintKey) return
        lastHintKey = key
        if (res == null) tv.visibility = View.INVISIBLE else {
            tv.setText(res)
            tv.visibility = View.VISIBLE
        }
    }

    // ---------------------------------------------------------------- ukážkový režim

    private fun demoPose(): Mat3? {
        if (busy || mode != Mode.CAPTURE) return null
        if (demoHold > 0 && frames.size >= demoHold) return null
        val pf = guide.panoFrame ?: return null
        val i = guide.remaining.firstOrNull() ?: return null
        val t = guide.targets[i]
        return PanoFrame.cameraLookingAt(pf, t.yawDeg, t.pitchDeg)
    }

    private fun demoFirstShot() {
        if (isDestroyed || mode != Mode.CAPTURE || guide.hasFirstFrame) return
        if (!busy && streaming && targetsReady && lastState?.firstFrameReady == true && imageCapture != null) onShutter()
        else handler.postDelayed({ demoFirstShot() }, 300)
    }

    // ---------------------------------------------------------------- skladanie a výsledok

    private fun finishSession() {
        if (frames.size < 2 || mode != Mode.CAPTURE) return
        val d = sessionDir ?: return
        orientation?.stop()
        saveSession(true)
        startStitching(d)
    }

    private fun startStitching(d: File) {
        val needNotif = Build.VERSION.SDK_INT >= 33 && !demo &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            !prefs().getBoolean(PREF_NOTIF_ASKED, false)
        if (needNotif) {
            prefs().edit().putBoolean(PREF_NOTIF_ASKED, true).apply()
            pendingStitchDir = d
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            runStitch(d)
        }
    }

    private fun runStitch(d: File) {
        SphereStitchService.start(this, d)
        resultDir = d
        showResult()
    }

    private fun retryStitch() {
        val d = resultDir ?: return
        SphereStitchService.start(this, d)
    }

    private fun showResult() {
        mode = Mode.RESULT
        orientation?.stop()
        unbindCamera()
        for (v in listOf(binding.spherePreview, binding.sphereGuide, binding.sphereTopbar, binding.sphereBottombar, binding.sphereTips)) {
            v.visibility = View.GONE
        }
        binding.sphereHint.visibility = View.INVISIBLE
        lastHintKey = ""
        binding.sphereResult.visibility = View.VISIBLE
        thumbShownFor = null
        handler.removeCallbacks(pollRunnable)
        handler.post(pollRunnable)
    }

    private fun renderResult() {
        val b = binding
        val st = SphereStitchService.state
        fun show(vararg v: View) {
            for (x in listOf(b.sphereBtnView, b.sphereBtnRetry, b.sphereBtnNew, b.sphereBtnZip, b.sphereBtnSources, b.sphereBtnCancel, b.sphereBtnClose)) {
                x.visibility = if (x in v) View.VISIBLE else View.GONE
            }
        }
        when (st) {
            is SphereStitchService.State.Running -> {
                resultDir = File(st.dir)
                b.sphereResultTitle.setText(R.string.sfera_c_result_running)
                b.sphereResultProgress.visibility = View.VISIBLE
                b.sphereResultProgress.progress = (st.fraction * 1000).toInt().coerceIn(0, 1000)
                b.sphereResultStage.visibility = View.VISIBLE
                b.sphereResultStage.text = SphereStitchService.stageText(this, st.stage)
                b.sphereResultNote.visibility = View.VISIBLE
                b.sphereResultError.visibility = View.GONE
                b.sphereResultImage.visibility = View.GONE
                show(b.sphereBtnCancel, b.sphereBtnClose)
            }

            is SphereStitchService.State.Done -> {
                resultDir = File(st.dir)
                b.sphereResultTitle.setText(R.string.sfera_c_result_done)
                b.sphereResultProgress.visibility = View.GONE
                b.sphereResultStage.visibility = View.GONE
                b.sphereResultNote.visibility = View.GONE
                if (st.warnings.isNotEmpty()) {
                    b.sphereResultError.visibility = View.VISIBLE
                    b.sphereResultError.setTextColor(Color.parseColor("#B3FFFFFF"))
                    b.sphereResultError.text = getString(R.string.sfera_c_warnings, st.warnings.joinToString("; "))
                } else b.sphereResultError.visibility = View.GONE
                if (thumbShownFor != st.path) {
                    thumbShownFor = st.path
                    loadResultThumb(st.path)
                }
                show(b.sphereBtnView, b.sphereBtnNew, b.sphereBtnZip, b.sphereBtnSources, b.sphereBtnClose)
            }

            is SphereStitchService.State.Failed -> {
                if (st.dir.isNotEmpty()) resultDir = File(st.dir)
                b.sphereResultTitle.setText(if (st.cancelled) R.string.sfera_c_result_cancelled else R.string.sfera_c_result_failed)
                b.sphereResultProgress.visibility = View.GONE
                b.sphereResultStage.visibility = View.GONE
                b.sphereResultNote.visibility = View.GONE
                b.sphereResultImage.visibility = View.GONE
                b.sphereResultError.visibility = if (st.cancelled) View.GONE else View.VISIBLE
                b.sphereResultError.setTextColor(Color.parseColor("#FFFF8A80"))
                b.sphereResultError.text = st.message
                show(b.sphereBtnRetry, b.sphereBtnNew, b.sphereBtnZip, b.sphereBtnSources, b.sphereBtnClose)
            }

            else -> {
                b.sphereResultTitle.text = ""
                b.sphereResultProgress.visibility = View.GONE
                b.sphereResultStage.visibility = View.GONE
                b.sphereResultNote.visibility = View.GONE
                b.sphereResultError.visibility = View.GONE
                b.sphereResultImage.visibility = View.GONE
                show(b.sphereBtnNew, b.sphereBtnSources, b.sphereBtnClose)
            }
        }
    }

    private fun loadResultThumb(path: String) {
        worker.execute {
            val bmp = try {
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, o)
                var sample = 1
                while (o.outWidth / (sample * 2) >= 1200) sample *= 2
                BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
            } catch (_: Throwable) {
                null
            }
            runOnUiThread {
                if (!isDestroyed && bmp != null && mode == Mode.RESULT) {
                    binding.sphereResultImage.setImageBitmap(bmp)
                    binding.sphereResultImage.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun openViewer() {
        val st = SphereStitchService.state as? SphereStitchService.State.Done ?: return
        try {
            startActivity(SphereStitchService.viewerIntent(this, st.path))
        } catch (e: Throwable) {
            Toast.makeText(this, R.string.sfera_c_viewer_missing, Toast.LENGTH_SHORT).show()
        }
    }

    private fun exportZip() {
        val d = resultDir ?: return
        Toast.makeText(this, R.string.sfera_c_btn_zip, Toast.LENGTH_SHORT).show()
        worker.execute {
            val name = SphereStore.exportZip(this, d)
            runOnUiThread {
                if (name != null) Toast.makeText(this, getString(R.string.sfera_c_zip_saved, name), Toast.LENGTH_LONG).show()
                else Toast.makeText(this, R.string.sfera_c_zip_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    /** Nová relácia po skončení predchádzajúcej: čistý stav a znova kamera. */
    private fun startNewSession() {
        SphereStitchService.reset()
        guide = CaptureGuide(baseFov.hDeg, baseFov.vDeg, emptyList())
        targetsReady = false
        binding.sphereGuide.setGuide(guide)
        binding.sphereGuide.clearThumbs()
        frames.clear()
        sessionDir = null
        resultDir = null
        headingDeg = null
        unlockExposure()
        busy = false
        lastState = null
        thumbShownFor = null
        showCaptureViews()
        updateUi()
        if (cameraStarted && provider != null) {
            bindCamera()
            startOrientation()
        } else {
            ensureCameraPermission()
        }
    }

    // ---------------------------------------------------------------- zdrojové zábery

    private fun showSourcesDialog() {
        worker.execute {
            val dirs = SphereStore.list(this)
            val size = dirs.sumOf { SphereStore.sizeOf(it) }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                val b = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert).setTitle(R.string.sfera_c_sources_title)
                if (dirs.isEmpty()) {
                    b.setMessage(R.string.sfera_c_sources_empty)
                } else {
                    b.setMessage(getString(R.string.sfera_c_sources_message, dirs.size, size.formatSize()))
                    b.setPositiveButton(R.string.sfera_c_sources_delete_all) { _, _ -> confirmDeleteSources(size) }
                }
                b.setNegativeButton(R.string.sfera_c_sources_close, null).show()
            }
        }
    }

    private fun confirmDeleteSources(size: Long) {
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setMessage(getString(R.string.sfera_c_sources_confirm, size.formatSize()))
            .setPositiveButton(R.string.sfera_c_yes) { _, _ ->
                val keep = HashSet<String>()
                sessionDir?.let { keep.add(it.absolutePath) }
                (SphereStitchService.state as? SphereStitchService.State.Running)?.let { keep.add(File(it.dir).absolutePath) }
                worker.execute {
                    SphereStore.deleteAll(this, keep)
                    runOnUiThread { Toast.makeText(this, R.string.sfera_c_sources_deleted, Toast.LENGTH_SHORT).show() }
                }
            }
            .setNegativeButton(R.string.sfera_c_no, null)
            .show()
    }

    companion object {
        const val EXTRA_SHOW_RESULT = "show_result"
        private const val PREFS = "galeria_sfera"
        private const val PREF_TIPS = "tips_shown"
        private const val OPT_SHUTTER_SOUND = "shutter_sound"
        private const val OPT_LOCK_EXPOSURE = "lock_exposure"
        private const val TAG = "Sfera"
        private const val PREF_NOTIF_ASKED = "notif_asked"
    }
}
