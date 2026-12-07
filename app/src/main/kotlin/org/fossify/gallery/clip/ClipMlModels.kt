package org.fossify.gallery.clip

import android.content.Context
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.gallery.R
import java.io.File

// VOLITEĽNÝ multilingválny CLIP text encoder — priama slovenčina bez SK->EN slovníka.
// Model: ajaleksa/clip-onnx-models -> text-multilingual (DistilBERT multilingual + projekcia 768->512,
// výstup L2-normalizovaný, zarovnaný na OpenAI ViT-B/32). To je ROVNAKÝ priestor ako naše obrázkové
// embeddingy (immich ViT-B-32__openai) -> BEZ re-indexácie fotiek (overené meraním 12/2026, diag/benchmark).
// Sťahuje sa až na výslovné zapnutie (~500 MB). Vizuálny model ostáva pôvodný.
object ClipMlModels {
    // pripnuté na commit + SHA-256 (ModelChecksum); overené 12/2026 — model je zarovnaný s ViT-B/32 (meranie
    // na Caltech-256 a COCO: anglické dopyty takmer rovnako ako pôvodný text enkodér nad tými istými vektormi)
    private const val REPO = "https://huggingface.co/ajaleksa/clip-onnx-models/resolve/" +
        "c3aca86861ae09d2d12ae69e19092f35a33acdd7/text-multilingual"
    private const val TEXT_URL = "$REPO/model.onnx"
    private const val TEXT_SHA256 = "5bd22dbfc18be10318d51db3512a700fbbe54a2954eb1385e4a58cbe1bb6f48e"
    private const val TOKENIZER_URL = "$REPO/tokenizer.json"
    private const val TOKENIZER_SHA256 = "2559494e39f3b9db569650f75dd5cee79571a63950be9f4d52bafb453fe6e793"
    private const val TEXT_MIN = 120_000_000L      // fp32 ~500 MB; konzervatívny prah proti useknutému súboru
    private const val TOKENIZER_MIN = 1_000_000L   // tokenizer.json (multilingválny vocab) ~ niekoľko MB

    @Volatile
    var isRunning = false
        private set

    fun dir(context: Context): File = File(context.applicationContext.filesDir, "clip_ml").apply { mkdirs() }
    fun textFile(context: Context): File = File(dir(context), "text.onnx")
    fun tokenizerFile(context: Context): File = File(dir(context), "tokenizer.json")

    fun textPresent(context: Context): Boolean = textFile(context).let { it.exists() && it.length() >= TEXT_MIN }
    fun tokenizerPresent(context: Context): Boolean = tokenizerFile(context).let { it.exists() && it.length() >= TOKENIZER_MIN }
    fun present(context: Context): Boolean = textPresent(context) && tokenizerPresent(context)

    // stiahne chýbajúce súbory na pozadí; onProgress(fáza, done, total)
    fun download(
        context: Context,
        onProgress: (phase: String, done: Int, total: Int) -> Unit,
        onDone: () -> Unit,
        onError: (String) -> Unit,
    ) {
        if (isRunning) return
        isRunning = true
        val appCtx = context.applicationContext
        ensureBackgroundThread {
            try {
                val ok = ensure(appCtx, { isRunning }) { phase, pct -> onProgress(phase, pct, 100) }
                if (!isRunning) {
                    onError(appCtx.getString(R.string.q1_stopped))
                } else if (ok) {
                    onDone()
                } else {
                    onError(appCtx.getString(R.string.q1_clip_ml_download_failed))
                }
            } catch (e: Throwable) {
                onError(e.javaClass.simpleName + (e.message?.let { ": " + it.take(120) } ?: ""))
            } finally {
                isRunning = false
            }
        }
    }

    fun stop() {
        isRunning = false
    }

    private fun ensure(context: Context, running: () -> Boolean, onProgress: (phase: String, pct: Int) -> Unit): Boolean {
        if (!tokenizerPresent(context)) {
            val phase = context.getString(R.string.q1_clip_ml_phase_tokenizer)
            val file = tokenizerFile(context)
            if (!ModelDownload.fetch(TOKENIZER_URL, TOKENIZER_SHA256, file, running) { p -> onProgress(phase, p) }) {
                return false
            }
        }
        if (!running()) return false
        if (!textPresent(context)) {
            val phase = context.getString(R.string.q1_clip_ml_phase_model)
            if (!ModelDownload.fetch(TEXT_URL, TEXT_SHA256, textFile(context), running) { p -> onProgress(phase, p) }) {
                return false
            }
        }
        return present(context)
    }
}
