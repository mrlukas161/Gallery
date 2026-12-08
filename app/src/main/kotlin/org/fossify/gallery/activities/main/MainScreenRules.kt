package org.fossify.gallery.activities.main

/**
 * Čistá logika hlavnej obrazovky (bez Androidu, pokrytá unit testami): čo robí pole v hornej lište, aká je jeho
 * nápoveda, kedy sa ukáže veta o strope Fotiek, jednorazový pás po aktualizácii a či je cache karty ešte platná.
 */
object MainScreenRules {

    /** Čo urobí ťuk na pole v hornej lište. */
    enum class TopSearch {
        /** pole filtruje mriežku Priečinkov (odkaz pod ním vedie do Hľadania) */
        FILTER,

        /** ťuk otvorí Hľadanie (SearchActivity) a karta sa neprepne */
        OPEN_SEARCH,
    }

    /** Nápoveda poľa v hornej lište. */
    enum class SearchHint {
        /** „Hľadať v knižnici" (A43) */
        LIBRARY,

        /** „Osoba, miesto, text alebo predmet" (karta Hľadať, A43) */
        SEARCH_TAB,

        /** commons „Vyhľadať priečinky" (pole filtruje priečinky) */
        FOLDERS,
    }

    /**
     * OD-3, A38: na Fotkách, Hľadať a Viac pole vždy otvorí Hľadanie; na Priečinkoch podľa nastavenia
     * „Hľadať vo všetkých súboroch" (`searchAllFilesByDefault`). Pri výbere pre inú appku pole vždy len filtruje.
     */
    fun topSearch(tab: MainTab, searchAllFilesByDefault: Boolean, pickMode: Boolean): TopSearch = when {
        pickMode -> TopSearch.FILTER
        tab != MainTab.FOLDERS || searchAllFilesByDefault -> TopSearch.OPEN_SEARCH
        else -> TopSearch.FILTER
    }

    fun searchHint(tab: MainTab, searchAllFilesByDefault: Boolean, pickMode: Boolean): SearchHint = when {
        topSearch(tab, searchAllFilesByDefault, pickMode) == TopSearch.FILTER -> SearchHint.FOLDERS
        tab == MainTab.SEARCH -> SearchHint.SEARCH_TAB
        else -> SearchHint.LIBRARY
    }

    /** Čo urobí Späť na hlavnej obrazovke. */
    enum class Back {
        /** zavrie pole v hornej lište */
        CLOSE_SEARCH,

        /** Priečinky vyjdú zo skupiny podpriečinkov o úroveň vyššie */
        SUBFOLDER_UP,

        /** vráti sa na úvodnú kartu */
        START_TAB,

        /** appka skončí (zamkne sa) */
        EXIT,
    }

    /**
     * Späť: otvorené pole sa zavrie; otvorená skupina podpriečinkov ([inSubfolderGroup]) má prednosť, ale len keď
     * sú Priečinky na obrazovke (pri výbere pre inú appku a v núdzovom režime sú len ony) – skupina na skrytej
     * karte sa potichu nezatvára; inak sa iná karta vráti na úvodnú a úvodná karta appku zavrie. [tab] = karta na
     * obrazovke (null = ešte žiadna).
     */
    fun back(
        tab: MainTab?,
        startTab: MainTab,
        searchOpen: Boolean,
        inSubfolderGroup: Boolean,
        pickMode: Boolean,
        emergency: Boolean,
    ): Back {
        val onlyFolders = pickMode || emergency
        return when {
            searchOpen -> Back.CLOSE_SEARCH
            inSubfolderGroup && (tab == MainTab.FOLDERS || onlyFolders) -> Back.SUBFOLDER_UP
            !onlyFolders && tab != startTab -> Back.START_TAB
            else -> Back.EXIT
        }
    }

    /** Odkaz pod poľom („Hľadať v knižnici") je len pri filtrovaní s neprázdnym textom, nikdy pri výbere. */
    fun showSwitchToSearch(text: String, pickMode: Boolean): Boolean = text.isNotEmpty() && !pickMode

    /** Veta o strope Fotiek (A24, A39): len keď je strop dosiahnutý A mriežka je posunutá na koniec. */
    fun showCapSentence(capReached: Boolean, atEnd: Boolean): Boolean = capReached && atEnd

    /** Strop zoznamu Fotiek je dosiahnutý, keď má zoznam aspoň [limit] položiek (`RecentPaths.LIMIT`). */
    fun isCapReached(count: Int, limit: Int): Boolean = count >= limit

    /** Stav jednorazového pásu po aktualizácii (A41) uložený v prefs. */
    enum class NoticeState(val stored: String) {
        PENDING("pending"),
        DONE("done"),
    }

    /**
     * Stav pásu: uložený stav platí; bez neho (prvé spustenie tejto verzie) sa pás ponúkne len tomu, kto appku
     * spustil už predtým (`appRunCount` po započítaní tohto spustenia je väčší ako 1) – nie pri čistej inštalácii.
     */
    fun noticeState(stored: String?, appRunCount: Int): NoticeState =
        NoticeState.entries.firstOrNull { it.stored == stored }
            ?: if (appRunCount > 1) NoticeState.PENDING else NoticeState.DONE

    /** Pás sa ukáže len v stave PENDING a nikdy pri výbere pre inú appku. */
    fun showNotice(state: NoticeState, pickMode: Boolean): Boolean = state == NoticeState.PENDING && !pickMode

    /**
     * Je cache karty platná? Neplatná je, keď ešte nevznikla, bola zneplatnená udalosťou, vznikla s iným
     * zobrazením skrytých (`config.shouldShowHidden`) – vtedy aj tesne po výpočte – alebo je staršia ako [maxAgeMs].
     */
    fun isCacheValid(
        computedAt: Long,
        createdShowHidden: Boolean,
        invalidated: Boolean,
        now: Long,
        nowShowHidden: Boolean,
        maxAgeMs: Long,
    ): Boolean {
        val exists = computedAt > 0 && !invalidated
        val sameVisibility = createdShowHidden == nowShowHidden
        return exists && sameVisibility && now - computedAt < maxAgeMs
    }
}
