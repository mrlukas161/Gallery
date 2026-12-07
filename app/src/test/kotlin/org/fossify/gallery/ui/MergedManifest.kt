package org.fossify.gallery.ui

import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler
import java.io.File
import java.util.Properties
import javax.xml.parsers.SAXParserFactory

/**
 * Zlúčený manifest appky (src/main + knižnice), ktorý Gradle pripraví pre Robolectric
 * (isIncludeAndroidResources, cesta je v com/android/tools/test_config.properties). Číta sa mimo sandboxu
 * Robolectricu, preto zoznam aktivít pre parametrizovaný test nemôže ísť cez PackageManager.
 */
object MergedManifest {

    private val parsed: Pair<List<String>, Set<String>> by lazy { parse() }

    /** Aktivity (bez activity-alias a bez pomocných aktivít androidx.test) v poradí z manifestu. */
    val activities: List<String> get() = parsed.first.filterNot { isTestOnly(it) }

    /** Pomocné aktivity knižnice androidx.test – sú len v testovacom manifeste, do APK sa nedostanú. */
    fun isTestOnly(name: String): Boolean = name.startsWith("androidx.test.")

    val aliases: Set<String> get() = parsed.second

    private fun parse(): Pair<List<String>, Set<String>> {
        val props = Properties()
        val stream = MergedManifest::class.java.classLoader!!.getResourceAsStream(CONFIG)
            ?: error("Chýba $CONFIG – dymové testy spúšťaj s -Pui (isIncludeAndroidResources)")
        stream.use { props.load(it) }
        val file = File(props.getProperty("android_merged_manifest"))
        val activities = mutableListOf<String>()
        val aliases = mutableSetOf<String>()
        var pkg = ""
        val handler = object : DefaultHandler() {
            override fun startElement(uri: String?, localName: String?, qName: String, attributes: Attributes) {
                when (qName) {
                    "manifest" -> pkg = attributes.getValue("package").orEmpty()
                    "activity" -> activities += full(pkg, attributes.getValue("android:name"))
                    "activity-alias" -> aliases += full(pkg, attributes.getValue("android:name"))
                }
            }
        }
        SAXParserFactory.newInstance().newSAXParser().parse(file, handler)
        return activities to aliases
    }

    private fun full(pkg: String, name: String) = if (name.startsWith(".")) pkg + name else name

    private const val CONFIG = "com/android/tools/test_config.properties"
}
