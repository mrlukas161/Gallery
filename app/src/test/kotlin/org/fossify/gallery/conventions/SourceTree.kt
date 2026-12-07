package org.fossify.gallery.conventions

import org.junit.Assert.fail
import org.xml.sax.Attributes
import org.xml.sax.Locator
import org.xml.sax.helpers.DefaultHandler
import java.io.File
import java.util.Properties
import javax.xml.parsers.SAXParserFactory

// Poistka (statické pravidlá): spoločný prístup k zdrojákom modulu app pre testy v tomto balíku.
// Pracovný priečinok unit testov je app/, ale pri spustení z IDE alebo z koreňa repozitára môže byť
// iný – preto sa modul hľadá podľa súboru src/main/AndroidManifest.xml smerom nahor aj do podpriečinka app/.
object SourceTree {

    val appDir: File by lazy { findAppDir() }
    val mainDir: File get() = File(appDir, "src/main")
    val kotlinDir: File get() = File(mainDir, "kotlin")
    val resDir: File get() = File(mainDir, "res")

    /** Balík appky (namespace) z gradle.properties – manifest ho nemá, mená začínajúce bodkou sú voči nemu. */
    val appId: String by lazy {
        val props = Properties()
        val file = File(appDir.parentFile, "gradle.properties")
        if (file.exists()) file.inputStream().use { props.load(it) }
        props.getProperty("APP_ID") ?: "org.fossify.gallery"
    }

    val kotlinFiles: List<File> by lazy {
        kotlinDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.sortedBy { it.path }.toList()
    }

    /** Všetky manifesty, ktoré sa zlučujú do appky: src/main a priečinky flavorov/typov buildu, ak ho majú. */
    val manifestFiles: List<File> by lazy {
        File(appDir, "src").listFiles().orEmpty()
            .filter { it.name != "test" && it.name != "androidTest" }
            .map { File(it, "AndroidManifest.xml") }
            .filter { it.exists() }
            .sortedBy { it.path }
    }

    fun resFiles(dirPrefix: String): List<File> =
        resDir.listFiles().orEmpty()
            .filter { it.isDirectory && (it.name == dirPrefix || it.name.startsWith("$dirPrefix-")) }
            .flatMap { dir -> dir.listFiles().orEmpty().filter { it.extension == "xml" } }
            .sortedBy { it.path }

    /** Cesta pre hlásenie chyby, relatívna ku koreňu repozitára (app/src/main/…). */
    fun rel(file: File): String = file.relativeTo(appDir.parentFile).path

    fun where(file: File, line: Int): String = "${rel(file)}:$line"

    /** Riadok (od 1) pre posun v texte. */
    fun lineOf(text: String, offset: Int): Int = text.substring(0, offset).count { it == '\n' } + 1

    fun failIfAny(title: String, violations: List<String>) {
        if (violations.isNotEmpty()) {
            fail("$title (${violations.size}):\n" + violations.joinToString("\n") { "  $it" })
        }
    }

    private fun findAppDir(): File {
        val start = File(System.getProperty("user.dir")).absoluteFile
        var dir: File? = start
        while (dir != null) {
            for (candidate in listOf(dir, File(dir, "app"))) {
                if (File(candidate, "src/main/AndroidManifest.xml").exists()) return candidate
            }
            dir = dir.parentFile
        }
        error("Nenašiel som modul app (src/main/AndroidManifest.xml) od $start smerom nahor")
    }
}

/** Jeden XML element s riadkom, kde začína, a cestou predkov (mená tagov). */
data class XmlElement(val tag: String, val line: Int, val attrs: Map<String, String>, val ancestors: List<String>)

object XmlScan {

    /** Prejde XML a vráti všetky elementy v poradí, v akom sú v súbore (bez menných priestorov, tag = qName). */
    fun elements(file: File): List<XmlElement> {
        val lines = file.readLines()
        val out = mutableListOf<XmlElement>()
        val handler = object : DefaultHandler() {
            private var locator: Locator? = null
            private val stack = ArrayDeque<String>()

            override fun setDocumentLocator(locator: Locator) {
                this.locator = locator
            }

            override fun startElement(uri: String?, localName: String?, qName: String, attributes: Attributes) {
                val attrs = (0 until attributes.length).associate { attributes.getQName(it) to attributes.getValue(it) }
                out += XmlElement(qName, startLine(lines, qName, locator?.lineNumber ?: 0), attrs, stack.toList())
                stack.addLast(qName)
            }

            override fun endElement(uri: String?, localName: String?, qName: String) {
                stack.removeLast()
            }
        }
        SAXParserFactory.newInstance().newSAXParser().parse(file, handler)
        return out
    }

    // SAX hlási koniec otváracieho tagu; pre hlásenie chceme riadok, kde tag začína („<tag").
    private fun startLine(lines: List<String>, tag: String, endLine: Int): Int {
        var i = endLine - 1
        while (i >= 0 && i < lines.size) {
            if (lines[i].contains("<$tag")) return i + 1
            i--
        }
        return endLine
    }
}
