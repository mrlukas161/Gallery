# Línia „brana069", krok 2 z 2 – zmena viditeľnosti: Fotky a Spomienka nesmú ukázať starý zoznam

Vetva `oprava069-brana`, pracovná kópia
`<scratchpad>/wt69/brana069`
(vetva aj pracovná kópia už existujú – krok 1 opravil `refreshItems()` z vlákna na pozadí, tlačidlo Späť
a jeden text; nadväzuješ na jeho commit). Nálezy celé sú v súbore
`<scratchpad>/zadania69/brana069-nalezy.md`
(časti označené „krok 2") – PREČÍTAJ ich a over v kóde. Kde sa návrh pohľadu líši od zadania, platí zadanie.

Železné pravidlo, o ktoré ide: zamknuté a vylúčené priečinky sa NIKDY neukážu. Skryté sa správajú ako
v hlavnej galérii (len pri zapnutom zobrazení skrytých). Rob LEN tieto body; `changelog.html`,
`gradle.properties`, `detekt-baseline.xml`, `lint-baseline.xml` a `.github` NEMEŇ.

## 1. Zmena vylúčených, zahrnutých, zamknutých a skrytých priečinkov, o ktorej hlavná obrazovka nevie (P2)

Stav: `MainScreenState.visibilityChanged()` volajú len `refreshItems()` (väčšina akcií v mriežke Priečinkov),
`toggleTemporarilyShowHidden` a časovač v `onStop`. Tieto zmeny stav NEzneplatnia:
- Nastavenia → „Spravovať vylúčené priečinky" (`ExcludedFoldersActivity`, `ManageFoldersAdapter`) a zahrnuté
  priečinky; import nastavení,
- Nastavenia → „Spravovať skryté priečinky" (`HiddenFoldersActivity`, `ManageHiddenFoldersAdapter`),
- album (`MediaActivity`): skrytie / odkrytie priečinka z ponuky ⋮, vylúčenie priečinka,
- karta Priečinky: `DirectoryAdapter.hideFolder` pri vypnutom zobrazení skrytých volá len
  `listener?.updateDirectories(newDirs)`, nie `refreshItems()`,
- všetko ďalšie, čo nájdeš (`ExcludeFolderDialog`, `SimpleActivity`, `SettingsActivity`).

Po návrate na hlavnú obrazovku `PhotosTab.onResume()` zneplatní cache Fotiek len vtedy, keď je staršia ako
`RECENT_CACHE_MAX_AGE` (2 min); pri prepnutí karty sa platná cache neprepočíta vôbec; Spomienka má 30 min,
počty na Hľadať 30 s. Scenár A: Viac → Nastavenia → „Spravovať vylúčené priečinky" → pridať priečinok X → Späť
→ karta Fotky ukazuje fotky z X, dajú sa otvoriť a prehliadač dostane ten istý zoznam ciest. Scenár B: na
Priečinkoch podržať priečinok → Skryť → prepnúť na Fotky → fotky skrytého priečinka sú tam ďalej.

Oprava – podpis viditeľnosti, porovnaný vždy, keď sa karta ide ukázať:
1. `helpers/Visibility.kt`, `companion`: nová funkcia (napr. `signature(context): String?`), ktorá z TÝCH ISTÝCH
   zdrojov ako `build()` zloží text: zamknuté priečinky (`lockedFolders(context)`), `config.excludedFolders`,
   `config.includedFolders` (každú množinu zoradenú, s oddeľovačom, ktorý sa v ceste nevyskytne) a počítadlo
   zmien `.nomedia` (bod 2). Pri `RuntimeException` vráti `null` = „neviem" → berie sa ako zmena. Bez prístupu
   na disk (volá sa z hlavného vlákna). Zobrazenie skrytých (`showHiddenMedia`, `temporarilyShowHidden`) do
   podpisu NEPATRÍ – to rieši `syncShowHidden`. Skladanie textu z množín a čísla daj do čistej funkcie.
2. Skrytie priečinka súborom `.nomedia` sa z nastavení vyčítať nedá. Nájdi VŠETKY miesta, kde appka `.nomedia`
   vytvára alebo maže (`addNoMedia`, `removeNoMedia` v `extensions/Activity.kt` a ich volajúci, prípadne priame
   `File(…, NOMEDIA)`), a na nich zvýš procesové počítadlo (malý `object` vedľa `Visibility`, `@Volatile` alebo
   `AtomicInteger`, bez odkazu na `Context`), ktoré je súčasťou podpisu. Počítadlo žije len v pamäti procesu –
   po zabití procesu sa stav hlavnej obrazovky aj tak počíta nanovo. Skrytie súboru premenovaním (bodka pred
   menom) mení cestu a rieši ho zmena knižnice – to nemeň.
3. `MainScreenState`: pamätá si posledný podpis; nová metóda (napr. `syncVisibility(signature: String?)`):
   prvé volanie podpis len uloží; ďalšie pri rozdiele (alebo pri `null`) urobí to isté ako
   `visibilityChanged()`. Čistá logika bez Androidu.
4. `MainActivity`: jedna súkromná funkcia, ktorá podpis prečíta a zavolá `mState.syncVisibility(…)`. Volaj ju
   (a) v `onResume()` PRED riadkom `mShownTab?.let { mPages[it]?.onResume() }` a (b) pri prepnutí karty PRED
   `onShown` novej karty. V `onResume` ešte aktivita nie je `RESUMED`, takže `refreshShownTab()` sa nevykoná –
   prepočet spustí `onResume` karty; over si, že `onResume` aj `onShown` KAŽDEJ zo štyroch kariet po zneplatnení
   naozaj prepočíta to, čo ukazuje (Fotky + pás Spomienky, počty na Hľadať, Podobné a duplikáty na Viac,
   riadok Zbierky na Priečinkoch). Jeden prepočet navyše po akcii, ktorá už volala `visibilityChanged()`, je
   v poriadku. Všetko na hlavnom vlákne (krok 1 to už stráži).

## 2. Po zmene viditeľnosti starý zoznam zmizne hneď, nie až po načítaní nového (P3 → súkromie)

Stav: po `visibilityChanged()` (zamknutie, vylúčenie, skrytie, vypnutie skrytých) `PhotosTab.loadPhotos()`
spustí nový dopyt, ale mriežka drží starý zoznam až do výsledku (pri veľkej knižnici stovky ms až sekundy)
a pás Spomienky ukazuje starú spomienku, kým nedobehne `Memories.build`. Fotky práve zamknutého priečinka tak
ešte chvíľu vidno – aj na karte, ktorá práve nie je na obrazovke (pri potiahnutí medzi kartami je susedná
karta vidno skôr, než príde jej `onShown`). Línia E1a (B7) zabezpečila len to, že sa neukáže VÝSLEDOK výpočtu
zo starého stavu.

Oprava:
1. Rozlíš dôvod neplatnosti. Zmena VIDITEĽNOSTI = `visibilityChanged()`, `syncVisibility` pri rozdiele
   a `syncShowHidden`, keď sa zobrazenie skrytých VYPLO (zapnutie nič neskrýva). Zmena KNIŽNICE / vek =
   `libraryChanged()`, 2 minúty mimo appky, potiahnutie nadol, zmazanie, premenovanie. Pri zmene viditeľnosti
   musí starý obsah zmiznúť v TOM ISTOM ťahu hlavného vlákna, v ktorom sa cache zneplatní, a to na všetkých
   kartách, ktoré ukazujú fotky – nie až pri `onShown`. Navrhovaný tvar: `MainScreenState` má druhé spätné
   volanie (napr. `onVisibilityLost`), `MainActivity` ho rozdá všetkým existujúcim kartám cez novú metódu
   `MainTabPage` s prázdnym predvoleným telom; `PhotosTab` v nej odstráni starý zoznam a skryje pás Spomienky.
2. `PhotosTab`: starý zoznam preč = adaptér dostane prázdny zoznam (ukončí sa aj výber viacerých) alebo je
   mriežka neviditeľná; počas načítania sa NEukáže prázdny stav („Zatiaľ žiadne fotky") ani veta o strope
   3 000; po výsledku (aj po zlyhaní dopytu) sa ukáže len nový stav – nikdy nie starý zoznam. `state.recentPaths`
   je ten istý objekt, ktorý drží adaptér, a číta ho aj otvorenie prehliadača (`PathTransfer.forViewer`) –
   po zmene viditeľnosti v ňom staré cesty nesmú ostať.
3. `MemoryStrip`: pri zmene viditeľnosti riadok Spomienky hneď skry a zahoď `state.memoryList`; ukáže sa až
   s novým výsledkom.
4. Pri zmene knižnice / veku ostáva dnešné správanie (starý zoznam do výsledku, žiadne bliknutie).
5. Ostatné karty fotky neukazujú (počty na Hľadať, čísla na Viac, čipy Zbierok) – ich obsah nemeň.

## 3. Dve drobnosti z pohľadu „spracovanie" (P3, pridané vedúcim 8. 12. 11:10)

1. Riadok „Spracovanie knižnice" na karte Viac po reštarte appky neukáže uloženú chybu, ktorú Nastavenia
   ukážu („Chyba: … — ťuknutím skúsiš znova"). `MoreTab.refreshStatus` číta `IndexingService.lastError` (len
   pamäť procesu), Nastavenia `IndexingService.lastErrorPersisted(this)` (aj predvoľby). Oprava: v
   `refreshStatus` (beží na vlákne na pozadí) použi `IndexingService.lastErrorPersisted(activity)`. Službu
   NEMEŇ. Test: čistá alebo dymová kontrola, že po „reštarte" (pamäť prázdna, chyba v predvoľbách) riadok na
   Viac ukáže chybu rovnako ako Nastavenia (vzor `MoreTabSmokeTest`).
2. Potvrdenie „Zastaviť spracovanie" sľubuje „Zvyšok sa spracuje pri ďalšom spustení.", čo pri vypnutom
   automatickom spracovaní neplatí. Nový text kľúča `e1a_more_processing_stop_confirm`
   (`values/strings_e1a.xml`): „Zastaviť spracovanie knižnice? Čo je už spracované, ostane uložené. Zvyšok
   dobehne, keď spracovanie spustíš znova alebo pri najbližšom automatickom spracovaní." Over testy s presným
   textom.

Tretí nález toho pohľadu („Zastaviť" a bodka reagujú aj na indexovanie polohy spustené z obrazovky Miesta
mimo služby) sa v 0.69.0 NErieši – `IndexingService` sa v tejto línii nemení; ide do 0.69.1.

## Testy (musia zlyhať na pôvodnom kóde – over a napíš to do výsledku)
- `MainScreenStateTest`: prvý podpis nič nezneplatní; rovnaký nič; iný zneplatní všetky štyri cache a zavolá
  spätné volanie straty viditeľnosti; `null` vždy; `syncShowHidden` z vypnutých na zapnuté spätné volanie
  nezavolá, zo zapnutých na vypnuté áno; `libraryChanged()` ho nezavolá.
- Čistý test podpisu: mení sa pri pridaní/odobratí vylúčeného, zahrnutého a zamknutého priečinka a pri zvýšení
  počítadla `.nomedia`; nemení sa pri inom poradí tých istých priečinkov; dve rôzne množiny nedajú rovnaký text.
- Dymové testy (`ui/`, vzory `MainTabsSmokeTest`, `AlbumExcludedSmokeTest`, `LibraryFixtures`):
  (a) Fotky načítané → priečinok s fotkou do `config.excludedFolders` (ako Nastavenia) → `pause` + `resume`
  aktivity → HNEĎ po `resume` (pred dobehnutím výpočtu) cesta z toho priečinka nie je v adaptéri mriežky ani
  v `state.recentPaths`; po dobehnutí tiež nie a ostatné fotky sú späť.
  (b) To isté pre zamknutie priečinka mimo mriežky (`config.addFolderProtection`) a pre pás Spomienky.
  (c) Karta Priečinky na obrazovke → skrytie priečinka cez `DirectoryAdapter` (alebo `addNoMedia` + zvýšenie
  počítadla, ak sa cesta cez adaptér nedá spoľahlivo spustiť) → prepnutie na Fotky → fotky skrytého priečinka
  tam nie sú.
  (d) `libraryChanged()` pri načítaných Fotkách starý zoznam NEodstráni (žiadne bliknutie).
- Statická stráž do `conventions/`: každé miesto v `app/src/main`, ktoré vytvára alebo maže `.nomedia`, zvyšuje
  počítadlo alebo ide cez funkciu, ktorá ho zvyšuje.

## Čo vrátiť
Toto je POSLEDNÝ krok línie – na konci celé overenie podľa SPOLOCNE.md (jednotkové testy, detekt, lint, dymové
testy v oboch režimoch) a počty testov. Okrem povinných polí: zoznam miest `.nomedia` (bod 1.2); čo robí
`onResume`/`onShown` každej karty po zneplatnení (bod 1.4); ku každému testu, či zlyhal na pôvodnom kóde.
Do `not_verified`: rýchlosť prepočtu Fotiek po návrate z Nastavení na veľkej knižnici, ako pôsobí krátko
prázdna mriežka na telefóne, potiahnutie medzi kartami na HyperOS. Do `changelog` vety pre používateľa.
