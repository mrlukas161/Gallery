#!/usr/bin/env python3
"""Drobnosť vedúceho po línii brana069: skrytie priečinka na karte Priečinky (pri vypnutom zobrazení skrytých)
ohlási DirectoryAdapter len cez updateDirectories, nie cez refreshItems. Podpis viditeľnosti sa preto porovná aj
tam – susedná karta Fotky pri potiahnutí neukáže starý zoznam skôr, než sa vyberie.

Použitie: veduci-skrytie.py <pracovná kópia> [--write]
Každý starý text sa musí v súbore nachádzať práve raz, inak skript skončí chybou a nič nezapíše.
"""
import sys

root = sys.argv[1]
write = '--write' in sys.argv[2:]
MAIN = 'app/src/main/kotlin/org/fossify/gallery/activities/MainActivity.kt'
SMOKE = 'app/src/test/kotlin/org/fossify/gallery/ui/VisibilityChangeSmokeTest.kt'
GUARD = 'app/src/test/kotlin/org/fossify/gallery/conventions/MainStateThreadTest.kt'
DOC = 'docs/testy/poistka.md'

EDITS = [
    (MAIN,
     """    override fun updateDirectories(directories: ArrayList<Directory>) {
        ensureBackgroundThread {
            storeDirectoryItems(directories)
            removeInvalidDBDirectories()
        }
    }
""",
     """    // DirectoryAdapter po skrytí priečinka pri vypnutom zobrazení skrytých (hideFolder) ohlási len toto, nie
    // refreshItems: podpis viditeľnosti sa porovná hneď, nech susedná karta Fotky pri potiahnutí neukáže starý
    // zoznam skôr, než sa vyberie. Volá sa aj z vlákna na pozadí – stav sa mení len na hlavnom vlákne.
    override fun updateDirectories(directories: ArrayList<Directory>) {
        runOnUiThread { syncVisibility() }
        ensureBackgroundThread {
            storeDirectoryItems(directories)
            removeInvalidDBDirectories()
        }
    }
"""),
    (SMOKE,
     """        SmokeEnv.assertNoBackgroundCrash("skrytie na Priečinkoch")
    }
""",
     """        SmokeEnv.assertNoBackgroundCrash("skrytie na Priečinkoch")
    }

    // (c2) to isté skrytie BEZ prepnutia karty: susednú kartu Fotky vidno pri potiahnutí skôr, než sa vyberie,
    // preto starý zoznam zmizne hneď po skrytí (DirectoryAdapter.hideFolder ohlási len updateDirectories)
    @Test
    fun skrytieNaPriecinkochSusedneFotkyHnedBezPrepnutia() {
        val library = LibraryFixtures(withMemory = false).install()
        val folder = library.folders[1] // Screenshots
        onPhotos(library) { scenario ->
            scenario.onActivity { activity ->
                tab(activity, MainTab.FOLDERS)
                hideOnFolders(activity, folder)
                assertTrue("priečinok sa neskryl", File(folder, NOMEDIA).exists())
                assertGone(activity, folder, "skrytie, susedná karta bez prepnutia")
                assertTrue("skrytie: Fotky sa nezneplatnili", state(activity).photos.invalidated)
                tab(activity, MainTab.PHOTOS)
            }
            SmokeEnv.settle()
            scenario.onActivity { activity ->
                assertBack(activity, library, folder, "skrytie bez prepnutia, po výpočte")
            }
        }
        SmokeEnv.assertNoBackgroundCrash("skrytie na Priečinkoch bez prepnutia karty")
    }
"""),
    (GUARD,
     """    // poistka poistky: stav z 0.69.0 (r. 442 a 2296) stráž nájde, opravený nie
""",
     """    // skrytie priečinka pri vypnutom zobrazení skrytých ohlási DirectoryAdapter len cez updateDirectories:
    // podpis viditeľnosti sa porovná aj tam, a len na hlavnom vlákne (volá sa aj z vlákna na pozadí)
    @Test
    fun updateDirectoriesPorovnaPodpisNaHlavnomVlakne() {
        val body = MapSources.functionBody(MapSources.text("activities/MainActivity.kt"), "updateDirectories")
        assertTrue("MainActivity nemá updateDirectories", body.isNotEmpty())
        assertTrue("updateDirectories neporovná podpis viditeľnosti", "runOnUiThread { syncVisibility() }" in body)
        assertEquals("updateDirectories: stav mimo runOnUiThread", emptyList<String>(), stateOutsideUiThread(body))
    }

    // poistka poistky: stav z 0.69.0 (r. 442 a 2296) stráž nájde, opravený nie
"""),
    (DOC,
     "→ prepnutie na Fotky: fotky skrytého priečinka nie sú ani hneď, ani po výpočte; zmena knižnice",
     "→ prepnutie na Fotky: fotky skrytého priečinka nie sú ani hneď, ani po výpočte; to isté skrytie bez "
     "prepnutia karty: fotky zmiznú z mriežky Fotiek hneď, ešte na karte Priečinky (`updateDirectories` porovná "
     "podpis viditeľnosti – susednú kartu vidno pri potiahnutí skôr, než sa vyberie); zmena knižnice"),
    (DOC,
     "a obsluha `mState.onInvalidated` nevolá `refreshShownTab()` priamo (brana069) |",
     "a obsluha `mState.onInvalidated` nevolá `refreshShownTab()` priamo; `updateDirectories` porovná podpis "
     "viditeľnosti cez `runOnUiThread { syncVisibility() }` (brana069) |"),
]

texts = {}
for path, old, new in EDITS:
    s = texts.get(path)
    if s is None:
        s = open(root + '/' + path, encoding='utf-8').read()
    n = s.count(old)
    if n != 1:
        sys.exit('CHYBA: v %s je starý text %d× (má byť 1×): %r' % (path, n, old[:70]))
    texts[path] = s.replace(old, new)

for path, s in texts.items():
    if path.endswith('.kt'):
        long_lines = [(i + 1, len(l)) for i, l in enumerate(s.split('\n')) if len(l) > 120 and not l.startswith('import ')]
        # pôvodné dlhé riadky súboru sa neriešia – hlási sa len to, čo pribudlo touto úpravou
        added = set()
        for p2, old, new in EDITS:
            if p2 == path:
                added.update(l for l in new.split('\n') if len(l) > 120)
        if added:
            sys.exit('CHYBA: nový riadok dlhší než 120 znakov v %s: %r' % (path, sorted(added)[0][:80]))
    print('%s: %d znakov%s' % (path, len(s), ' → zapísané' if write else ' (nasucho)'))
    if write:
        open(root + '/' + path, 'w', encoding='utf-8').write(s)
