package org.fossify.gallery.helpers

/**
 * „Dočasne zobraziť skryté" a „Dočasne zobraziť vylúčené" žijú len v pamäti procesu (A10): keď systém proces
 * zabije, so zánikom procesu vždy skončia (staré uložené hodnoty sa už nečítajú). Čítajú a zapisujú sa len
 * cez `Config.temporarilyShowHidden` a `Config.temporarilyShowExcluded`.
 */
object TemporaryToggles {
    @Volatile
    var showHidden = false

    @Volatile
    var showExcluded = false

    /** Stav ako v novom procese (oba prepínače vypnuté). */
    fun reset() {
        showHidden = false
        showExcluded = false
    }
}
