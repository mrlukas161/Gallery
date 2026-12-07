package org.fossify.gallery.conventions

import java.io.File

/** Komponent z manifestu (activity, activity-alias, service, receiver, provider) s plným menom triedy. */
data class ManifestComponent(
    val tag: String,
    val className: String,
    val file: File,
    val line: Int,
    val attrs: Map<String, String>,
)

/** Zlúčený pohľad na manifesty modulu app (src/main + flavory/typy buildu, ak nejaké majú). */
class ManifestModel(files: List<File>, private val appId: String) {

    val components: List<ManifestComponent>
    val permissions: Set<String>

    init {
        val comps = mutableListOf<ManifestComponent>()
        val perms = mutableSetOf<String>()
        for (file in files) {
            for (el in XmlScan.elements(file)) {
                val name = el.attrs["android:name"] ?: continue
                when (el.tag) {
                    in COMPONENT_TAGS -> comps += ManifestComponent(el.tag, resolve(name), file, el.line, el.attrs)
                    "uses-permission" -> perms += name
                }
            }
        }
        components = comps
        permissions = perms
    }

    fun ofTag(tag: String): List<ManifestComponent> = components.filter { it.tag == tag }

    fun classNames(tag: String): Set<String> = ofTag(tag).map { it.className }.toSet()

    /** Mená v manifeste: „.x.Y" a „Y" sú voči balíku appky, inak plné meno. */
    fun resolve(name: String): String = when {
        name.startsWith(".") -> appId + name
        !name.contains('.') -> "$appId.$name"
        else -> name
    }

    companion object {
        val COMPONENT_TAGS = setOf("activity", "activity-alias", "service", "receiver", "provider")

        fun load(): ManifestModel = ManifestModel(SourceTree.manifestFiles, SourceTree.appId)
    }
}
