package org.fossify.gallery.helpers

// Posledné na Domove: najnovšie fotky a videá cez spoločný filter viditeľnosti (Visibility.isVisible) —
// zamknuté priečinky aj s podpriečinkami, vylúčené (aj pri „dočasne zobraziť vylúčené“) a skryté podľa
// nastavení. Posledné tak ukážu len to, čo prehliadač otvorí bez PIN-u. Čistá logika (RecentPathsTest).
object RecentPaths {
    // pri veľkých knižniciach stačí najnovších 3000 položiek
    const val LIMIT = 3000

    // newestFirst = cesty zoradené od najnovšej
    fun visible(newestFirst: Iterable<String>, isVisible: (String) -> Boolean, limit: Int = LIMIT): ArrayList<String> {
        val list = ArrayList<String>()
        for (path in newestFirst) {
            if (list.size >= limit) break
            if (isVisible(path)) list.add(path)
        }
        return list
    }
}
