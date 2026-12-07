package org.fossify.gallery.family

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.TextView
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.setupDialogStuff
import org.fossify.commons.extensions.toast
import org.fossify.commons.extensions.updateTextColors
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.NavigationIcon
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.gallery.R
import org.fossify.gallery.activities.SimpleActivity
import org.fossify.gallery.databinding.ActivityPairingBinding
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

// Nastavenia → „Prepojiť telefón“. Zobrazí QR s jednorazovým tokenom (kým je obrazovka otvorená,
// beží FamilyServer, aby sa druhý telefón mohol spárovať), naskenuje QR druhého telefónu
// (systémový skener otvorí odkaz galeriaplus://, záloha je fotka cez ACTION_IMAGE_CAPTURE + ZxingDecoder)
// a spravuje prepojené telefóny (zrušenie prepojenia).
@Suppress("TooManyFunctions")
class PairingActivity : SimpleActivity() {
    private val binding by viewBinding(ActivityPairingBinding::inflate)

    // server sa spúšťa a zastavuje v poradí, v akom prišli onResume/onPause
    private val serverThread: ExecutorService = Executors.newSingleThreadExecutor()
    private val qr by lazy { PairingQrSection(this, binding, serverThread) }
    private val peers by lazy { PairingPeersSection(this, binding) }
    private val options by lazy { PairingOptionsSection(this, binding) { qr.refresh() } }
    private val scanFile by lazy { File(cacheDir, SCAN_FILE) }

    // skúšobná kópia sa neprepája (FamilyNet): len vysvetlenie, bez servera, QR a odkazu
    private val familyAllowed by lazy { FamilyNet.allowed(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        setupEdgeToEdge(
            padTopSystem = listOf(binding.pairingAppbar),
            padBottomSystem = listOf(binding.pairingNestedScrollview),
        )
        setupMaterialScrollListener(binding.pairingNestedScrollview, binding.pairingAppbar)
        if (!familyAllowed) {
            explainTestCopy()
            return
        }
        options.bind()
        binding.pairingScanHolder.setOnClickListener {
            // appka deklaruje CAMERA (Sféra, Fotoaparát pre PC) – systém potom ACTION_IMAGE_CAPTURE bez
            // povolenia odmietne SecurityException-om, preto si ho najprv vypýtať
            handlePermission(org.fossify.commons.helpers.PERMISSION_CAMERA) { granted ->
                when {
                    !granted -> explainCameraDenied()
                    !startFamilyScan(scanFile, REQUEST_SCAN) -> toast(R.string.family_scan_no_camera)
                }
            }
        }
        // ťuknutie na vypršaný kód vytvorí nový
        binding.pairingQr.setOnClickListener { qr.refresh() }
        if (savedInstanceState == null) handleLink(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (familyAllowed) handleLink(intent)
    }

    override fun onResume() {
        super.onResume()
        setupTopAppBar(binding.pairingAppbar, NavigationIcon.Arrow)
        updateTextColors(binding.pairingHolder)
        binding.pairingThisPhoneLabel.setTextColor(getProperPrimaryColor())
        binding.pairingPeersLabel.setTextColor(getProperPrimaryColor())
        if (!familyAllowed) return // server sa nespúšťa (a v onPause ani neuvoľňuje)
        options.updateManualSummary()
        FamilyServer.onPaired = { peerId, name, code -> runOnUiThread { onPairedHere(peerId, name, code) } }
        serverThread.execute { FamilyServer.acquire(applicationContext, FamilyServer.OWNER_PAIRING) }
        qr.refresh()
        qr.start()
        peers.load()
        peers.startProgress()
    }

    override fun onPause() {
        super.onPause()
        if (!familyAllowed) return
        qr.stop()
        peers.stopProgress()
        FamilyServer.onPaired = null
        serverThread.execute { FamilyServer.release(FamilyServer.OWNER_PAIRING) }
    }

    override fun onDestroy() {
        super.onDestroy()
        serverThread.shutdown()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_SCAN || resultCode != Activity.RESULT_OK) return
        val file = scanFile
        ensureBackgroundThread {
            val text = decodeFamilyQr(file)
            file.delete()
            runOnUiThread {
                val uri = text?.let { PairUri.parse(it) }
                when {
                    isDestroyed -> Unit
                    uri == null -> toast(R.string.family_scan_not_found)
                    else -> confirmPair(uri)
                }
            }
        }
    }

    // Skúšobná kópia: nezrušiteľné vysvetlenie, po potvrdení sa obrazovka zavrie (aj pri odkaze zo skenera)
    private fun explainTestCopy() {
        val padding = resources.getDimensionPixelSize(org.fossify.commons.R.dimen.activity_margin)
        val view = TextView(this).apply {
            text = getString(R.string.skuska_family_message)
            setTextColor(getProperTextColor())
            setPadding(padding, padding, padding, 0)
        }
        getAlertDialogBuilder()
            .setCancelable(false)
            .setPositiveButton(R.string.skuska_notice_ok) { _, _ -> finish() }
            .apply { setupDialogStuff(view, this, R.string.skuska_notice_title, cancelOnTouchOutside = false) }
    }

    // Povolenie fotoaparátu odmietnuté (aj natrvalo, vtedy systém dialóg neukáže): povedať prečo a kam ísť
    private fun explainCameraDenied() {
        if (isDestroyed || isFinishing) return
        showFamilyMessageDialog(
            R.string.rodina_camera_denied_title,
            getString(R.string.rodina_camera_denied),
            R.string.rodina_open_settings,
        ) { openAppSettings() }
    }

    private fun openAppSettings() {
        try {
            val uri = Uri.fromParts("package", packageName, null)
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri))
        } catch (ignored: ActivityNotFoundException) {
            // detail appky chýba len vo výnimočných ROM; dialóg už povedal, kde povolenie zapnúť
        }
    }

    // odkaz galeriaplus://family/pair?… zo skenera HyperOS / systémového fotoaparátu
    private fun handleLink(intent: Intent?) {
        val data = intent?.data ?: return
        if (intent.action != Intent.ACTION_VIEW || data.scheme != PairUri.SCHEME) return
        intent.data = null
        val uri = PairUri.parse(data.toString())
        if (uri == null) toast(R.string.family_pair_rejected) else confirmPair(uri)
    }

    // PairUri prijme len lokálnu adresu (LocalNet); ukáže sa, aby bolo vidieť, s čím sa telefón prepája
    private fun confirmPair(uri: PairUri) {
        showFamilyMessageDialog(
            R.string.family_pair_confirm_title,
            getString(R.string.f068_pair_confirm, uri.name, uri.host),
            R.string.family_pair_confirm_button,
        ) { pairWith(uri) }
    }

    // Overovací kód páru: rovnaký musí ukázať aj druhý telefón (inak sa tento spároval s niečím iným).
    // Pri nezhode sa prepojenie dá zrušiť hneď tu (s potvrdením ako zo zoznamu).
    private fun showVerification(peerId: String?, name: String, code: String?) {
        if (isDestroyed || isFinishing) return
        if (code == null || peerId == null) {
            toast(getString(R.string.family_paired_with, name))
            return
        }
        showFamilyChoiceDialog(
            getString(R.string.f068_verify_title),
            getString(R.string.f068_verify_text, name, code),
            getString(R.string.f068_verify_ok),
            {},
            getString(R.string.family_unpair_button),
        ) { peers.confirmUnpair(peerId, name) }
    }

    private fun pairWith(uri: PairUri) {
        toast(R.string.family_pairing)
        ensureBackgroundThread {
            val outcome = FamilyClient(applicationContext).pair(uri)
            runOnUiThread {
                val name = outcome.peerName ?: uri.name
                when (outcome.status) {
                    FamilyClient.Status.OK -> showVerification(outcome.peerId, name, outcome.code)
                    FamilyClient.Status.UNREACHABLE -> toast(R.string.family_pair_unreachable)
                    FamilyClient.Status.REJECTED -> toast(R.string.family_pair_rejected)
                    else -> toast(R.string.family_pair_error)
                }
                if (!isDestroyed) peers.load()
            }
        }
    }

    // druhý telefón sa práve spároval s týmto (token sa spotreboval → nový QR)
    private fun onPairedHere(peerId: String, name: String, code: String) {
        if (isDestroyed) return
        showVerification(peerId, name, code)
        qr.refresh()
        peers.load()
    }

    private companion object {
        const val REQUEST_SCAN = 7301
        const val SCAN_FILE = "family_scan.jpg"
    }
}
