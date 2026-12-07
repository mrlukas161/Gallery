package org.fossify.gallery.sphere

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.Surface
import android.view.View
import android.view.WindowManager
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.TextView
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
import androidx.camera.core.CameraState
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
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
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.setupDialogStuff
import org.fossify.commons.extensions.viewBinding
import org.fossify.gallery.helpers.ShutterSound
import org.fossify.gallery.BuildConfig
import org.fossify.gallery.R
import org.fossify.gallery.activities.SimpleActivity
import org.fossify.gallery.databinding.ActivitySphereCaptureBinding
import org.fossify.gallery.spherecore.Mat3
import org.fossify.gallery.spherecore.PanoFrame
import org.fossify.gallery.spherecore.SphereDensity
import org.fossify.gallery.spherecore.SphereFrame
import org.fossify.gallery.spherecore.SphereLens
import org.fossify.gallery.spherecore.SphereSession
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.abs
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
    private var mode = Mode.CAPTURE

    // ladiaci ukážkový režim (len DEBUG): am start … --ez demo_sweep true [--ei demo_max N]
    private var demo = false
    private var demoMax = 0
    private var demoHold = 0 // ladenie: po N zábere sa simulácia zastaví a ďalej ovláda používateľ

    // kamera
    private var provider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var preview: Preview? = null
    private var imageCapture: ImageCapture? = null
    private var baseFov = LensFov.ASSUMED
    private var baseSource = SphereLenses.SOURCE_ASSUMED
    private var minZoom = 1f
    private var maxZoom = 1f
    private var zoomInit = false
    private var chips: List<LensChip> = emptyList()
    private var lensKey = SphereLenses.KEY_MAIN
    private var density = SphereDensity.STANDARD
    private var backCams: List<CamSpec> = emptyList()
    private var logicalCam: CamSpec? = null

    // zvolené priblíženie a zámky musia platiť aj po návrate z pozadia; kým nie sú potvrdené, nefotí sa
    private val gate = CameraGate()
    private var cameraOpen = false

    // z výsledkov snímania (vlákno kamery)
    @Volatile
    private var exposureNs = 0L

    @Volatile
    private var at1xPhysicalId: String? = null

    @Volatile
    private var at1xFocalMm: Double? = null

    // diagnostika do relácie: posledný výsledok náhľadu a výsledok samotného záberu
    @Volatile
    private var lastPreviewResult: CaptureResult? = null

    @Volatile
    private var lastStillResult: CaptureResult? = null
    private var previewAtShutter: CaptureResult? = null
    private var cameraId: String? = null

    private val zoomObserver = Observer<ZoomState> { zs ->
        if (!zoomInit) onZoomReady(zs) else gate.zoomObserved(zs.zoomRatio.toDouble())?.let { applyZoom(it) }
    }
    private val cameraStateObserver = Observer<CameraState> { onCameraState(it) }
    private val relockRunnable = Runnable { relockExposure() }
    private val resultCallback = object : CameraCaptureSession.CaptureCallback() {
        override fun onCaptureCompleted(
            session: CameraCaptureSession,
            request: CaptureRequest,
            result: TotalCaptureResult,
        ) {
            if (SphereShotReader.isStill(request)) lastStillResult = result else onCaptureResult(result)
        }
    }

    // výsledky samotných záberov (session callback na ImageCapture); náhľad spracúva resultCallback
    private val stillCallback = object : CameraCaptureSession.CaptureCallback() {
        override fun onCaptureCompleted(
            session: CameraCaptureSession,
            request: CaptureRequest,
            result: TotalCaptureResult,
        ) {
            if (SphereShotReader.isStill(request)) lastStillResult = result
        }
    }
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

    // ostrenie zamknuté spolu s expozíciou (aj po návrate z pozadia sa obnoví)
    private var focusLocked = false
    private var startedMs = 0L

    @Volatile
    private var curR: Mat3 = Mat3.identity()
    private var busy = false
    private var lastState: GuideState? = null
    private var lastHintKey = ""
    private var cameraStarted = false
    private var streaming = false
    private var bindAttempts = 0

    private var sound: ShutterSound? = null
    private var soundOn = true // „podľa telefónu"; false = vypnutý (prefs galeria_sfera)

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
        binding.sphereGuide.setGuide(guide)
        lensKey = prefs().getString(PREF_LENS, null) ?: SphereLenses.KEY_MAIN
        density = SphereDensity.values().firstOrNull { it.name == prefs().getString(PREF_DENSITY, null) }
            ?: SphereDensity.STANDARD
        soundOn = !prefs().getBoolean(PREF_SOUND_OFF, false)
        updateSoundButton()
        setupClicks()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = onClosePressed()
        })

        // počas skladania sa fotoaparát neotvára, ani keď sa Sféra otvorí z menu (bez EXTRA_SHOW_RESULT)
        val showResultExtra = intent.getBooleanExtra(EXTRA_SHOW_RESULT, false)
        if (SphereResume.showResultOnOpen(SphereStitchService.state, showResultExtra)) {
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
        // rozrobené snímanie novej gule nepreruší ťuk na staré oznámenie „Skladanie zlyhalo"
        val capturing = mode == Mode.CAPTURE && (frames.isNotEmpty() || busy)
        val showResultExtra = intent.getBooleanExtra(EXTRA_SHOW_RESULT, false)
        if (SphereResume.showResultOnNewIntent(SphereStitchService.state, showResultExtra, capturing)) {
            showResult()
        }
    }

    override fun onStart() {
        super.onStart()
        if (mode == Mode.CAPTURE && cameraStarted) startOrientation()
        else if (mode == Mode.RESULT) handler.post(pollRunnable)
    }

    override fun onStop() {
        orientation?.stop()
        // CameraX pri zastavení odpojí kameru a vynuluje priblíženie; po návrate sa nastaví znova (onCameraState)
        cameraOpen = false
        gate.cameraClosed()
        handler.removeCallbacks(relockRunnable)
        handler.removeCallbacks(pollRunnable)
        super.onStop()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        orientation?.stop()
        sound?.release()
        worker.shutdown()
        super.onDestroy()
    }

    // ---------------------------------------------------------------- ovládanie

    private fun setupClicks() {
        binding.sphereClose.setOnClickListener { onClosePressed() }
        binding.sphereSound.setOnClickListener { toggleSound() }
        binding.sphereShutter.setOnClickListener { onShutter() }
        binding.sphereUndo.setOnClickListener { onUndo() }
        binding.sphereDone.setOnClickListener { onDonePressed() }
        binding.sphereMore.setOnClickListener { v ->
            PopupMenu(this, v).apply {
                menu.add(R.string.sfera_c_btn_sources)
                setOnMenuItemClickListener { showSourcesDialog(); true }
            }.show()
        }
        for ((v, key) in lensViews()) v.setOnClickListener { if (canChangePlan()) selectLens(key, remember = true) }
        binding.sphereDensityStandard.setOnClickListener { selectDensity(SphereDensity.STANDARD) }
        binding.sphereDensityDetailed.setOnClickListener { selectDensity(SphereDensity.DETAILED) }
        binding.sphereLockExposure.setOnCheckedChangeListener { _, _ -> /* platí od prvého záberu */ }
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

    /** Zvuk spúšte: „podľa telefónu" (tichý a vibračný režim = bez zvuku) alebo vypnutý. */
    private fun toggleSound() {
        soundOn = !soundOn
        prefs().edit().putBoolean(PREF_SOUND_OFF, !soundOn).apply()
        updateSoundButton()
        val msg = if (soundOn) R.string.sfera_c_sound_phone else R.string.sfera_c_sound_off
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun updateSoundButton() {
        val b = binding.sphereSound
        b.setImageResource(if (soundOn) R.drawable.ic_vector_speaker_on else R.drawable.ic_vector_speaker_off)
        b.contentDescription = getString(if (soundOn) R.string.sfera_c_sound_phone else R.string.sfera_c_sound_off)
    }

    /**
     * Dialóg podľa pravidiel projektu (getAlertDialogBuilder + setupDialogStuff): pozadie, text aj tlačidlá
     * majú farby témy appky, takže je čitateľný aj nad zámerne čiernou obrazovkou snímania.
     */
    private fun showSferaDialog(
        titleId: Int,
        message: String,
        cancelable: Boolean = true,
        configure: AlertDialog.Builder.() -> Unit,
    ) {
        if (isDestroyed || isFinishing) return
        val pad = resources.getDimensionPixelSize(org.fossify.commons.R.dimen.activity_margin)
        val text = TextView(this).apply {
            this.text = message
            setTextColor(getProperTextColor())
            setPadding(pad, pad, pad, 0)
        }
        val scroll = ScrollView(this).apply { addView(text) }
        val builder = getAlertDialogBuilder().setCancelable(cancelable)
        builder.configure()
        setupDialogStuff(scroll, builder, titleId, cancelOnTouchOutside = cancelable)
    }

    private fun lensViews() = listOf(
        binding.sphereLensUw to SphereLenses.KEY_UW,
        binding.sphereLensMain to SphereLenses.KEY_MAIN,
        binding.sphereLens2x to SphereLenses.KEY_2X,
        binding.sphereLensTele to SphereLenses.KEY_TELE,
    )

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
            // od 2 záberov sa dá zložiť aj neúplná guľa
            val canStitch = frames.size >= 2
            val msg = if (canStitch) R.string.sfera_c_discard_message_stitch else R.string.sfera_c_discard_message
            showSferaDialog(R.string.sfera_c_discard_title, getString(msg, frames.size)) {
                setPositiveButton(R.string.sfera_c_discard_yes) { _, _ ->
                    sessionDir?.let { d -> worker.execute { SphereStore.delete(d) } }
                    finish()
                }
                setNegativeButton(R.string.sfera_c_discard_no, null)
                if (canStitch) setNeutralButton(R.string.sfera_c_discard_stitch) { _, _ -> stitchWhenIdle() }
            }
        } else {
            sessionDir?.let { SphereStore.delete(it) }
            finish()
        }
    }

    private fun onShutter() {
        if (busy || mode != Mode.CAPTURE || imageCapture == null || !targetsReady) return
        if (!gate.ready) { // priblíženie ešte nie je potvrdené
            retryStalledZoom()
            return
        }
        binding.sphereTips.visibility = View.GONE
        if (!guide.hasFirstFrame) {
            if (lastState?.firstFrameReady != true) {
                Toast.makeText(this, R.string.sfera_c_first_not_ready, Toast.LENGTH_SHORT).show()
                return
            }
            capture(0)
        } else {
            capture(-1) // ručný záber mimo cieľov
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
            saveSession(false)
        }
        updateUi()
    }

    private fun onDonePressed() {
        if (busy || frames.size < 2) return
        if (!guide.horizonComplete && !guide.isComplete) {
            showSferaDialog(R.string.sfera_c_partial_title, getString(R.string.sfera_c_partial_message)) {
                setPositiveButton(R.string.sfera_c_partial_yes) { _, _ -> stitchWhenIdle() }
                setNegativeButton(R.string.sfera_c_partial_no, null)
            }
        } else {
            finishSession()
        }
    }

    /** Zložiť, čo je nasnímané; ak sa práve ukladá záber (aj automatický počas dialógu), počká sa naň. */
    private fun stitchWhenIdle() {
        if (isDestroyed || mode != Mode.CAPTURE) return
        if (busy) handler.postDelayed({ stitchWhenIdle() }, STITCH_WAIT_MS) else finishSession()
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
        showSferaDialog(R.string.sfera_c_perm_title, getString(R.string.sfera_c_perm_message), cancelable = false) {
            setPositiveButton(R.string.sfera_c_perm_ok) { _, _ -> cameraPermission.launch(Manifest.permission.CAMERA) }
            setNegativeButton(R.string.sfera_c_perm_cancel) { _, _ -> finish() }
        }
    }

    private fun onCameraPermitted() {
        if (orientation == null) {
            val o = if (demo) DemoOrientationSource { demoPose() } else SensorOrientationSource(this)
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
            // práve skladaná (aj práve zložená) relácia sa neponúka: „Zahodiť" by zmazalo zábery počas skladania
            val found = SphereStore.findResumable(this, SphereResume.exclude(SphereStitchService.state))
            if (found != null) runOnUiThread {
                if (isFinishing || isDestroyed || frames.isNotEmpty()) return@runOnUiThread
                val (dir, session) = found
                // skladanie mohlo medzitým začať
                if (SphereResume.isBusy(SphereStitchService.state, dir)) return@runOnUiThread
                val msg = getString(R.string.sfera_c_resume_message)
                showSferaDialog(R.string.sfera_c_resume_title, msg, cancelable = false) {
                    setPositiveButton(getString(R.string.sfera_c_resume_stitch, session.frames.size)) { _, _ ->
                        worker.execute {
                            try {
                                session.copy(finished = true).save(dir)
                            } catch (_: Throwable) {
                            }
                            runOnUiThread { startStitching(dir) }
                        }
                    }
                    setNegativeButton(R.string.sfera_c_resume_discard) { _, _ ->
                        worker.execute {
                            // ak sa relácia medzitým skladá, zábery ostávajú
                            if (!SphereResume.isBusy(SphereStitchService.state, dir)) SphereStore.delete(dir)
                        }
                    }
                    setNeutralButton(R.string.sfera_c_resume_new, null)
                }
            }
        }
    }

    private fun startCamera() {
        // zvuk načítať vopred, inak sa prvý zvuk spúšte môže stratiť alebo oneskoriť
        if (sound == null) sound = ShutterSound(this).also { it.load() }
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

    /** Viazanie kamery; zlyhanie (aj pri opakovaní alebo „Nová guľa") nesmie zhodiť appku. */
    private fun bindCamera() {
        try {
            bindCameraUseCases()
        } catch (_: Exception) {
            Toast.makeText(this, R.string.sfera_c_camera_failed, Toast.LENGTH_LONG).show()
        }
    }

    @androidx.annotation.OptIn(markerClass = [androidx.camera.camera2.interop.ExperimentalCamera2Interop::class])
    private fun bindCameraUseCases() {
        val p = provider ?: return
        if (isDestroyed) return
        camera?.cameraInfo?.cameraState?.removeObserver(cameraStateObserver)
        p.unbindAll()
        binding.spherePreview.scaleType = PreviewView.ScaleType.FIT_CENTER
        binding.spherePreview.implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        val pvb = Preview.Builder()
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .build()
            )
        // výsledky snímania: expozičný čas a objektív aktívny pri priblížení 1,0
        Camera2Interop.Extender(pvb).setSessionCaptureCallback(resultCallback)
        val pv = pvb.build()
        pv.surfaceProvider = binding.spherePreview.surfaceProvider
        val icb = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .setJpegQuality(95)
            .setTargetRotation(Surface.ROTATION_0)
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            android.util.Size(4000, 3000), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER
                        )
                    )
                    .build()
            )
        // diagnostika: výsledok samotného záberu (ohnisko, výrez, expozícia, ostrenie)
        Camera2Interop.Extender(icb).setSessionCaptureCallback(stillCallback)
        val ic = icb.build()
        preview = pv
        imageCapture = ic
        val cam = p.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, pv, ic)
        camera = cam
        // voľby Camera2 (zámok AE/AWB) prežijú odpojenie: nová guľa nesmie zdediť expozíciu predchádzajúcej
        if (!exposureLocked) clearRequestOptions(cam)
        zoomInit = false
        streaming = false
        cameraOpen = false
        // pri pomalom zariadení sa relácia kamery môže pokaziť (náhľad nedostal plochu včas) — znova viazať
        handler.postDelayed({
            if (!streaming && mode == Mode.CAPTURE && !isDestroyed && bindAttempts < 3 && frames.isEmpty()) {
                bindAttempts++
                bindCamera()
            }
        }, 9000)
        cam.cameraInfo.zoomState.removeObserver(zoomObserver)
        cam.cameraInfo.zoomState.observe(this, zoomObserver)
        cam.cameraInfo.cameraState.removeObserver(cameraStateObserver)
        cam.cameraInfo.cameraState.observe(this, cameraStateObserver)
        binding.spherePreview.previewStreamState.removeObserver(streamObserver)
        binding.spherePreview.previewStreamState.observe(this, streamObserver)
    }

    private fun unbindCamera() {
        camera?.cameraInfo?.zoomState?.removeObserver(zoomObserver)
        camera?.cameraInfo?.cameraState?.removeObserver(cameraStateObserver)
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
        maxZoom = zs.maxZoomRatio
        readCameras()
        refreshLenses()
        if (frames.isEmpty()) selectLens(lensKey, remember = false)
        if (demo) handler.postDelayed({ demoFirstShot() }, 1500)
    }

    // ---------------------------------------------------------------- objektívy a priblíženie

    /** Kamera sa (znova) otvorila, napr. po návrate z pozadia: znova nastaviť priblíženie a zámky. */
    private fun onCameraState(s: CameraState) {
        val open = s.type == CameraState.Type.OPEN
        if (open && !cameraOpen) {
            handler.removeCallbacks(relockRunnable)
            if (exposureLocked) setAeAwbLock(false) // zamkne sa znova, až sa expozícia ustáli
            // CameraX pri odpojení zruší aj zámok ostrenia: obnoví sa spolu s expozíciou
            applyZoom(gate.cameraOpened(exposureLocked || focusLocked))
        } else if (!open) {
            // zatvorená (alebo ešte neotvorená) kamera: nefotí sa, kým sa neotvorí a nepotvrdí priblíženie a zámky
            handler.removeCallbacks(relockRunnable)
            gate.cameraClosed()
        }
        cameraOpen = open
    }

    /** Ručná spúšť, keď sa priblíženie nepodarilo nastaviť: skúsi sa znova (inak by snímanie stálo). */
    private fun retryStalledZoom() {
        if (!cameraOpen || !gate.stalled) return
        Toast.makeText(this, R.string.sfera_c_lens_retry, Toast.LENGTH_SHORT).show()
        applyZoom(gate.retry())
    }

    private fun applyZoom(token: Int) {
        val c = camera ?: return
        val f = c.cameraControl.setZoomRatio(gate.zoom.toFloat())
        f.addListener({
            val ok = try {
                f.get()
                true
            } catch (_: Exception) {
                false
            }
            onZoomApplied(token, ok)
        }, ContextCompat.getMainExecutor(this))
    }

    private fun onZoomApplied(token: Int, ok: Boolean) {
        if (isDestroyed || !gate.isCurrent(token)) return
        gate.zoomResult(token, ok)
        if (ok) {
            if (gate.relockPending) handler.postDelayed(relockRunnable, RELOCK_SETTLE_MS)
            return
        }
        if (!cameraOpen) return // kamera je zatvorená: priblíženie sa nastaví znova, keď sa otvorí
        if (gate.zoomFailed()) {
            handler.postDelayed({ if (gate.isCurrent(token)) applyZoom(gate.requestZoom(gate.zoom)) }, ZOOM_RETRY_MS)
        } else if (canChangePlan() && lensKey != SphereLenses.KEY_MAIN) {
            // záloha: hlavný objektív (selectLens začne s čerstvými pokusmi); nie počas ukladania prvého záberu,
            // relácia musí niesť objektív, ktorým bol nafotený (potom sa skúsi znova spúšťou)
            Toast.makeText(this, R.string.sfera_c_lens_failed, Toast.LENGTH_SHORT).show()
            selectLens(SphereLenses.KEY_MAIN, remember = false)
        } else {
            Toast.makeText(this, R.string.sfera_c_lens_failed_retry, Toast.LENGTH_LONG).show()
        }
    }

    private fun relockExposure() {
        if (isDestroyed || !gate.relockPending || !gate.zoomConfirmed) return
        if (exposureLocked) exposureLocked = setAeAwbLock(true)
        if (focusLocked) lockFocus()
        gate.relocked()
    }

    /** Vlákno kamery: expozičný čas a (raz) objektív aktívny pri priblížení 1,0. */
    private fun onCaptureResult(r: CaptureResult) {
        lastPreviewResult = r
        r.get(CaptureResult.SENSOR_EXPOSURE_TIME)?.let { exposureNs = it }
        if (at1xFocalMm != null || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val zoom = r.get(CaptureResult.CONTROL_ZOOM_RATIO) ?: return
        if (abs(zoom - 1f) > CameraGate.ZOOM_TOLERANCE) return
        val focal = r.get(CaptureResult.LENS_FOCAL_LENGTH) ?: return
        at1xPhysicalId = r.get(CaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID)
        at1xFocalMm = focal.toDouble()
        runOnUiThread { onBaseFromResult() }
    }

    private fun onBaseFromResult() {
        if (isDestroyed || !zoomInit || frames.isNotEmpty()) return
        if (!canChangePlan()) {
            // prvý záber sa ukladá: zorné pole sa spresní až po ňom (ak sa neuložil), relácia nesie to z expozície
            handler.postDelayed({ onBaseFromResult() }, STITCH_WAIT_MS)
            return
        }
        val before = baseFov
        refreshLenses()
        if (before != baseFov) selectLens(lensKey, remember = false) else updateUi()
    }

    /** Zorné pole pri 1,0 (aktívny objektív → ohnisko z výsledku → charakteristiky → odhad) a čipy objektívov. */
    private fun refreshLenses() {
        val b = SphereLenses.resolveBase(at1xPhysicalId, at1xFocalMm, logicalCam, backCams)
        baseFov = b.fov
        baseSource = b.source
        chips = SphereLenses.chips(minZoom.toDouble(), maxZoom.toDouble(), baseFov, backCams)
    }

    /** Zadné kamery (logická, jej fyzické objektívy a samostatné) s ohniskom a rozmerom snímača. */
    @androidx.annotation.OptIn(markerClass = [androidx.camera.camera2.interop.ExperimentalCamera2Interop::class])
    private fun readCameras() {
        val cm = getSystemService(CameraManager::class.java) ?: return
        val cam = camera ?: return
        val logicalId = try {
            Camera2CameraInfo.from(cam.cameraInfo).cameraId
        } catch (_: Exception) {
            null
        }
        val physical = HashSet<String>()
        if (logicalId != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                physical.addAll(cm.getCameraCharacteristics(logicalId).physicalCameraIds)
            } catch (ignored: Exception) {
            }
        }
        val ids = LinkedHashSet<String>()
        try {
            ids.addAll(cm.cameraIdList)
        } catch (ignored: Exception) {
        }
        ids.addAll(physical)
        backCams = ids.mapNotNull { camSpec(cm, it, it in physical) }
        logicalCam = backCams.firstOrNull { it.id == logicalId }
        cameraId = logicalId
    }

    private fun camSpec(cm: CameraManager, id: String, physicalOfBack: Boolean): CamSpec? = try {
        val ch = cm.getCameraCharacteristics(id)
        val facing = ch.get(CameraCharacteristics.LENS_FACING)
        val back = facing == CameraMetadata.LENS_FACING_BACK || (facing == null && physicalOfBack)
        val focal = ch.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
        val size = ch.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
        if (!back || focal == null || size == null) null else {
            val pix = ch.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
            val act = ch.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
            var w = size.width.toDouble()
            var h = size.height.toDouble()
            if (pix != null && act != null && pix.width > 0 && pix.height > 0) {
                w *= act.width().toDouble() / pix.width
                h *= act.height().toDouble() / pix.height
            }
            val caps = ch.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
            val logical = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                caps?.contains(CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_LOGICAL_MULTI_CAMERA) == true
            CamSpec(id, focal.toDouble(), w, h, logical)
        }
    } catch (_: Exception) {
        null
    }

    /** Výber objektívu (pred prvým záberom); `remember` = voľba používateľa sa uloží. */
    private fun selectLens(key: String, remember: Boolean) {
        if (chips.isEmpty()) return
        val chip = SphereLenses.pick(chips, key)
        lensKey = chip.key
        if (remember) prefs().edit().putString(PREF_LENS, chip.key).apply()
        applyZoom(gate.selectZoom(chip.zoom))
        applyPlan(chip)
    }

    private fun selectDensity(d: SphereDensity) {
        if (!canChangePlan()) return
        density = d
        prefs().edit().putString(PREF_DENSITY, d.name).apply()
        chips.firstOrNull { it.key == lensKey }?.let { applyPlan(it) }
    }

    /** Objektív a hustota sa menia len pred prvým záberom a nie počas jeho ukladania. */
    private fun canChangePlan() = SphereLenses.canChangePlan(frames.isEmpty(), busy)

    /** Zorné pole a body navádzania pre zvolený objektív a hustotu (pevné rady, výpočet je okamžitý). */
    private fun applyPlan(chip: LensChip) {
        val fov = chip.fov
        binding.sphereGuide.setFov(fov.hDeg, fov.vDeg)
        lens = SphereLens(chip.zoom, fov.hDeg, fov.vDeg, 0, 0, baseSource)
        guide.setFov(fov.hDeg, fov.vDeg, TargetCache.get(fov.hDeg, fov.vDeg, density))
        targetsReady = true
        updateUi()
    }

    // ---------------------------------------------------------------- snímanie

    private fun onOrientation(r: Mat3, speed: Double) {
        curR = r
        guide.exposureS = exposureNs.takeIf { it > 0 }?.let { it / NS_PER_S }
        val st = guide.update(r, speed, SystemClock.elapsedRealtime())
        lastState = st
        binding.sphereGuide.update(r, st)
        updateHint(st)
        if (st.shouldCapture && !busy && mode == Mode.CAPTURE) {
            // kým kamera nepotvrdí zvolené priblíženie (napr. po návrate z pozadia), nefotí sa
            if (gate.ready) capture(st.nearest) else guide.abortCapture()
        }
    }

    private fun capture(target: Int) {
        val ic = imageCapture ?: run { guide.abortCapture(); return }
        if (busy) return
        busy = true
        updateUi() // čipy objektívu a hustoty zošednú, kým sa prvý záber uloží
        val dir = ensureSessionDir()
        val file = File(dir, "f_%03d.jpg".format(frames.size))
        var shutterR = curR
        lastStillResult = null
        previewAtShutter = lastPreviewResult
        guide.onCaptureStarted(shutterR, SystemClock.elapsedRealtime())
        val options = ImageCapture.OutputFileOptions.Builder(file).build()
        ic.takePicture(options, ContextCompat.getMainExecutor(this), object : ImageCapture.OnImageSavedCallback {
            override fun onCaptureStarted() {
                // okamih spúšte: natočenie sa uloží k záberu
                shutterR = curR
                previewAtShutter = lastPreviewResult
                guide.onCaptureStarted(shutterR, SystemClock.elapsedRealtime())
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
                updateUi()
                Toast.makeText(this@SphereCaptureActivity, R.string.sfera_c_save_failed, Toast.LENGTH_SHORT).show()
            }
        })
    }

    /** Potvrdenie záberu: zvuk podľa telefónu a voľby; bez zvuku hmatovo (CONFIRM) a bliknutím krúžku. */
    private fun feedback() {
        try {
            if (sound == null) sound = ShutterSound(this)
            val v = binding.sphereGuide
            if (sound?.play(soundOn) == true) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            } else {
                val haptic = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.CONFIRM
                } else {
                    HapticFeedbackConstants.VIRTUAL_KEY
                }
                v.performHapticFeedback(haptic)
                v.flash()
            }
        } catch (_: Throwable) {
        }
    }

    private fun onFrameSaved(file: File, target: Int, shutterR: Mat3) {
        // pohyb len počas expozície (od spustenia), nie počas kódovania a zápisu JPEG
        val moved = guide.onCaptureFinished(curR, SystemClock.elapsedRealtime())
        if (moved > CaptureGuide.MAX_MOVE_DEG) {
            file.delete()
            busy = false
            dropEmptySession()
            updateUi()
            Toast.makeText(this, R.string.sfera_c_moved, Toast.LENGTH_SHORT).show()
            return
        }
        val first = !guide.hasFirstFrame
        var frameTarget = target
        if (first) {
            val (w, h) = readImageSize(file)
            lens = lens.copy(imageWidth = w, imageHeight = h)
            if (w > 0) guide.imageWidthPx = w
            headingDeg = orientation?.compassHeadingDeg()
            startedMs = System.currentTimeMillis()
            guide.setFirstFrame(shutterR)
            frameTarget = 0
            lockExposure()
        } else {
            guide.markCaptured(target)
        }
        val shot = SphereShotReader.read(lastStillResult, SphereShotReader.SOURCE_STILL)
            ?: SphereShotReader.read(previewAtShutter, SphereShotReader.SOURCE_PREVIEW)
        frames.add(SphereFrame(file.name, frameTarget, System.currentTimeMillis(), shutterR, moved, shot))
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
                camera = cameraDiag(),
            ).save(d)
        } catch (e: Throwable) {
            Toast.makeText(this, R.string.sfera_c_save_failed, Toast.LENGTH_SHORT).show()
        }
    }

    /** Diagnostika fotoaparátu do relácie; zlyhanie nesmie ovplyvniť snímanie. */
    private fun cameraDiag() = try {
        SphereLenses.cameraDiag(cameraId, backCams, lensKey, lens.zoomRatio, density.name, guide.total)
    } catch (_: Exception) {
        null
    }

    private fun lockExposure() {
        if (!binding.sphereLockExposure.isChecked) return
        exposureLocked = setAeAwbLock(true)
        lockFocus()
    }

    /**
     * Zámok ostrenia v strede záberu (len AF, bez automatického zrušenia), aby sa ostrosť a ohnisko medzi
     * zábermi nemenili. Ak to kamera nevie alebo zlyhá, sníma sa ďalej bez neho.
     */
    private fun lockFocus() {
        val c = camera ?: return
        try {
            val point = SurfaceOrientedMeteringPointFactory(1f, 1f).createPoint(CENTER, CENTER)
            val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF).disableAutoCancel().build()
            if (!c.cameraInfo.isFocusMeteringSupported(action)) return
            c.cameraControl.startFocusAndMetering(action)
            focusLocked = true
        } catch (_: Exception) {
        }
    }

    private fun unlockFocus() {
        if (!focusLocked) return
        focusLocked = false
        try {
            camera?.cameraControl?.cancelFocusAndMetering()
        } catch (_: Exception) {
        }
    }

    private fun unlockExposure() {
        unlockFocus()
        if (!exposureLocked) return
        camera?.let { clearRequestOptions(it) }
        exposureLocked = false
    }

    @androidx.annotation.OptIn(markerClass = [androidx.camera.camera2.interop.ExperimentalCamera2Interop::class])
    private fun clearRequestOptions(c: Camera) {
        try {
            Camera2CameraControl.from(c.cameraControl).clearCaptureRequestOptions()
        } catch (_: Throwable) {
        }
    }

    @androidx.annotation.OptIn(markerClass = [androidx.camera.camera2.interop.ExperimentalCamera2Interop::class])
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
        val planEnabled = canChangePlan()
        for ((v, key) in lensViews()) {
            val chip = chips.firstOrNull { it.key == key }
            v.visibility = if (chip == null) View.GONE else View.VISIBLE
            if (chip != null) {
                v.text = chip.label
                styleChip(v, key == lensKey, planEnabled)
            }
        }
        styleChip(binding.sphereDensityStandard, density == SphereDensity.STANDARD, planEnabled)
        styleChip(binding.sphereDensityDetailed, density == SphereDensity.DETAILED, planEnabled)
        updatePlanInfo()
    }

    /**
     * „35 bodov · asi 2 min"; pri priblížení 2× a viac zvýraznené: bodov je vyše sto a výsledná guľa
     * (najviac 8192 px na šírku) pritom nie je detailnejšia než pri 1×.
     */
    private fun updatePlanInfo() {
        val tv = binding.spherePlanInfo
        val n = guide.total
        if (!targetsReady || n == 0) {
            tv.visibility = View.INVISIBLE
            return
        }
        val long = lens.zoomRatio >= LONG_ZOOM
        val res = if (long) R.string.sfera_c_plan_long else R.string.sfera_c_plan
        tv.text = getString(res, n, SphereLenses.estimateMinutes(n))
        tv.setTextColor(if (long) Color.parseColor(LONG_COLOR) else Color.WHITE)
        tv.visibility = View.VISIBLE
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
                GuideHint.LEVEL -> R.string.sfera_c_hint_level
                GuideHint.HOLD -> R.string.sfera_c_hint_hold
                GuideHint.MOVE_TO_TARGET -> if (st.distanceDeg < 25.0) R.string.sfera_c_hint_move else null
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
        if (!busy && streaming && targetsReady && lastState?.firstFrameReady == true &&
            imageCapture != null
        ) onShutter()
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
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED &&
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
        val views = listOf(
            binding.spherePreview, binding.sphereGuide, binding.sphereTopbar, binding.sphereBottombar, binding.sphereTips
        )
        for (v in views) {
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
            val buttons = listOf(
                b.sphereBtnView, b.sphereBtnRetry, b.sphereBtnNew, b.sphereBtnZip,
                b.sphereBtnSources, b.sphereBtnCancel, b.sphereBtnClose
            )
            for (x in buttons) {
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
                b.sphereResultTitle.setText(
                    if (st.cancelled) R.string.sfera_c_result_cancelled else R.string.sfera_c_result_failed
                )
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
                if (name != null) {
                    Toast.makeText(this, getString(R.string.sfera_c_zip_saved, name), Toast.LENGTH_LONG).show()
                }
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
        unlockExposure() // zruší aj zámok ostrenia; voľby kamery sa vyčistia aj pri bindCamera
        exposureLocked = false
        focusLocked = false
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
                val msg = if (dirs.isEmpty()) {
                    getString(R.string.sfera_c_sources_empty)
                } else {
                    getString(R.string.sfera_c_sources_message, dirs.size, size.formatSize())
                }
                showSferaDialog(R.string.sfera_c_sources_title, msg) {
                    if (dirs.isNotEmpty()) {
                        setPositiveButton(R.string.sfera_c_sources_delete_all) { _, _ -> confirmDeleteSources(size) }
                    }
                    setNegativeButton(R.string.sfera_c_sources_close, null)
                }
            }
        }
    }

    private fun confirmDeleteSources(size: Long) {
        showSferaDialog(0, getString(R.string.sfera_c_sources_confirm, size.formatSize())) {
            setPositiveButton(R.string.sfera_c_yes) { _, _ ->
                val keep = HashSet<String>()
                sessionDir?.let { keep.add(it.absolutePath) }
                (SphereStitchService.state as? SphereStitchService.State.Running)
                    ?.let { keep.add(File(it.dir).absolutePath) }
                val ctx = this@SphereCaptureActivity
                worker.execute {
                    SphereStore.deleteAll(ctx, keep)
                    runOnUiThread { Toast.makeText(ctx, R.string.sfera_c_sources_deleted, Toast.LENGTH_SHORT).show() }
                }
            }
            setNegativeButton(R.string.sfera_c_no, null)
        }
    }

    companion object {
        const val EXTRA_SHOW_RESULT = "show_result"
        private const val PREFS = "galeria_sfera"
        private const val PREF_TIPS = "tips_shown_2" // nová rada o otáčaní okolo jedného miesta
        private const val PREF_SOUND_OFF = "sound_off"
        private const val PREF_NOTIF_ASKED = "notif_asked"
        private const val PREF_LENS = "lens"
        private const val PREF_DENSITY = "density"
        private const val RELOCK_SETTLE_MS = 1000L
        private const val ZOOM_RETRY_MS = 300L
        private const val NS_PER_S = 1e9
        private const val LONG_ZOOM = 1.95
        private const val LONG_COLOR = "#FFFFC107"
        private const val STITCH_WAIT_MS = 200L
        private const val CENTER = 0.5f
    }
}
