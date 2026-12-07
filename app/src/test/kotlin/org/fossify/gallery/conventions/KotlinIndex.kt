package org.fossify.gallery.conventions

import android.app.Activity
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ContentProvider
import java.io.File

/** Druh komponentu Androidu = tag, pod ktorým musí byť trieda v manifeste. */
enum class ComponentKind(val tag: String, val base: Class<*>) {
    ACTIVITY("activity", Activity::class.java),
    SERVICE("service", Service::class.java),
    RECEIVER("receiver", BroadcastReceiver::class.java),
    PROVIDER("provider", ContentProvider::class.java),
}

/** Index tried zo src/main/kotlin: balík súboru, importy a top-level triedy (jednoduché meno → plné mená). */
object KotlinIndex {

    private val packageRegex = Regex("""^package\s+([\w.]+)""", RegexOption.MULTILINE)
    private val importRegex = Regex("""^import\s+([\w.]+)\s*$""", RegexOption.MULTILINE)
    private val classRegex = Regex(
        """^(?:(?:public|internal|open|abstract|sealed|data|final)\s+)*(?:class|object)\s+(\w+)""",
        RegexOption.MULTILINE,
    )

    /** Jednoduché meno → plné mená top-level tried a objektov v našich zdrojákoch. */
    val classesBySimpleName: Map<String, List<String>> by lazy {
        SourceTree.kotlinFiles.flatMap { file -> classesIn(file) }
            .groupBy({ it.substringAfterLast('.') }, { it })
    }

    fun packageOf(text: String): String = packageRegex.find(text)?.groupValues?.get(1).orEmpty()

    fun classesIn(file: File): List<String> {
        val text = file.readText()
        val pkg = packageOf(text)
        return classRegex.findAll(text).map { "$pkg.${it.groupValues[1]}" }.toList()
    }

    /** Plné meno pre jednoduché meno použité v súbore: import, potom rovnaký balík, potom jediná trieda toho mena. */
    fun resolve(simpleName: String, fileText: String): String? {
        importRegex.findAll(fileText).map { it.groupValues[1] }
            .firstOrNull { it.endsWith(".$simpleName") }
            ?.let { return it }
        val candidates = classesBySimpleName[simpleName].orEmpty()
        val samePackage = "${packageOf(fileText)}.$simpleName"
        return when {
            samePackage in candidates -> samePackage
            candidates.size == 1 -> candidates.single()
            else -> null
        }
    }

    fun loadClass(name: String): Class<*>? = try {
        Class.forName(name, false, KotlinIndex::class.java.classLoader)
    } catch (ignored: ClassNotFoundException) {
        null
    } catch (ignored: LinkageError) {
        null
    }

    fun kindOf(cls: Class<*>): ComponentKind? = ComponentKind.entries.firstOrNull { it.base.isAssignableFrom(cls) }
}
