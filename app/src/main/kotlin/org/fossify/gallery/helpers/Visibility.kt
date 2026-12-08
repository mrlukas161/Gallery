package org.fossify.gallery.helpers

import android.content.Context
import org.fossify.commons.extensions.getSharedPrefs
import org.fossify.commons.helpers.NOMEDIA
import org.fossify.commons.helpers.PROTECTED_FOLDER_TYPE
import org.fossify.commons.helpers.PROTECTION_NONE
import org.fossify.gallery.extensions.config
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

// Spoločný filter viditeľnosti fotiek pre všetky obrazovky mimo bežných priečinkov (Ľudia, hľadanie,
// Spomienky, Špeciálne, Dokumenty, mapa, Obľúbené, prehliadač otvorený bez PIN-u…). Tenký Android obal
// nad VisibilityRules: načíta zamknuté, vylúčené a zahrnuté priečinky z nastavení a .nomedia zistí na disku.
//
// Filtrovať sa má pri ZOBRAZENÍ — indexy (OCR, poloha, tváre…) môžu obsahovať fotky z priečinka zamknutého
// až po spracovaní. Jedna inštancia = jedno načítanie obrazovky (nastavenia sa čítajú pri vytvorení).
// Volať z vlákna na pozadí — prvé zistenie .nomedia pre priečinok siaha na disk.
class Visibility(context: Context) {
    private val rules: VisibilityRules? = try {
        build(context.applicationContext)
    } catch (ignored: RuntimeException) {
        null // nastavenia sa nedajú prečítať — radšej neukázať nič (súkromie má prednosť)
    }

    @Synchronized
    fun isVisible(path: String): Boolean = rules?.isVisible(path) ?: false

    // rozsah spracovania (bez ohľadu na skrytie) — IndexScope
    @Synchronized
    fun allows(path: String): Boolean = rules?.allows(path) ?: false

    @Synchronized
    fun isLocked(path: String): Boolean = rules?.isLocked(path) ?: true

    // zamknutý priečinok (alebo jeho zamknutý predok), pre ktorý treba PIN; null = fotka nie je zamknutá
    @Synchronized
    fun lockedFolderOf(path: String): String? = rules?.lockedFolderOf(path)

    fun filterPaths(paths: Iterable<String>): List<String> = paths.filter { isVisible(it) }

    companion object {
        private fun build(context: Context): VisibilityRules {
            val config = context.config
            return VisibilityRules(
                lockedFolders = lockedFolders(context),
                excludedFolders = config.excludedFolders,
                includedFolders = config.includedFolders,
                showHidden = config.showHiddenMedia || config.temporarilyShowHidden,
                hasNoMedia = { folder -> File(folder, NOMEDIA).exists() },
                isLockedExact = { folder -> config.isFolderProtected(folder) },
            )
        }

        /**
         * Podpis toho, čo sa smie ukázať, z TÝCH ISTÝCH nastavení ako [build] (zamknuté, vylúčené a zahrnuté
         * priečinky) a počítadla zmien `.nomedia` ([NoMediaChanges]). Hlavná obrazovka ho porovná
         * pri návrate, pri prepnutí karty a po skrytí priečinka na Priečinkoch – zmenu v Nastaveniach, v albume
         * alebo skrytie priečinka tak nepremešká. Bez prístupu na
         * disk (volá sa z hlavného vlákna). Zobrazenie skrytých sem nepatrí (to porovnáva `syncShowHidden`).
         * null = nastavenia sa nedajú prečítať; berie sa ako zmena.
         */
        fun signature(context: Context): String? = try {
            val config = context.applicationContext.config
            signatureOf(lockedFolders(context), config.excludedFolders, config.includedFolders, NoMediaChanges.count)
        } catch (ignored: RuntimeException) {
            null
        }

        /**
         * Text podpisu: každá množina zoradená, s počtom položiek a každá cesta ukončená znakom NUL (v ceste
         * sa nevyskytne) – rôzne množiny tak nikdy nedajú rovnaký text, iné poradie tých istých ciest áno.
         */
        fun signatureOf(
            locked: Set<String>,
            excluded: Set<String>,
            included: Set<String>,
            noMediaChanges: Int,
        ): String = buildString {
            listOf('L' to locked, 'E' to excluded, 'I' to included).forEach { (tag, folders) ->
                append(tag).append(folders.size).append(':')
                folders.sorted().forEach { append(it).append(SIGNATURE_END) }
            }
            append('N').append(noMediaChanges)
        }

        private const val SIGNATURE_END = '\u0000'

        // všetky priečinky chránené PIN-om/heslom/odtlačkom (commons ich ukladá ako protected_folder_type_<cesta>)
        fun lockedFolders(context: Context): Set<String> {
            val out = HashSet<String>()
            context.getSharedPrefs().all.forEach { (key, value) ->
                if (key.startsWith(PROTECTED_FOLDER_TYPE) && value is Int && value != PROTECTION_NONE) {
                    out.add(key.removePrefix(PROTECTED_FOLDER_TYPE))
                }
            }
            return out
        }
    }
}

/**
 * Počítadlo zmien skrytia priečinkov súborom `.nomedia` v tomto procese – z nastavení sa skrytie vyčítať nedá.
 * Zvyšuje ho každé miesto, ktoré `.nomedia` vytvorí alebo zmaže (`addNoMedia`, `removeNoMedia`); je súčasťou
 * [Visibility.signature]. Žije len v pamäti: po zabití procesu sa hlavná obrazovka aj tak počíta nanovo.
 */
object NoMediaChanges {
    private val changes = AtomicInteger()

    val count: Int
        get() = changes.get()

    fun bump() {
        changes.incrementAndGet()
    }
}
