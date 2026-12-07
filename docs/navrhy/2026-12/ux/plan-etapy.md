# Realizačný plán UI: koncept B „Štyri karty“ (+ prevzaté časti A a C)

Galéria+ 0.68.0, vetva `rel-0.68` (stav `01f3d025c`). Podklady: `docs/navrhy/2026-12/ux/mapa.md`, `koncept-karty.md` (B), z `koncept-hladanie.md` (C) jedna mriežka výsledkov a zbierok so spoločným výberovým menu, z `koncept-minimalny.md` (A) upratanie vzorov (mazanie, hľadanie s čipmi, názvy, dialógy, lišty, tváre).
Čísla riadkov sú zo stavu pred zlúčením 7 línií opráv (MainActivity, SettingsActivity, SearchActivity, MediaActivity, ViewPagerActivity). Ber ich orientačne a hľadaj podľa názvu funkcie.

## 0. Východiská overené v kóde

- **Kostra kariet už existuje.** Hlavná obrazovka je jedna aktivita so 4 pohľadmi v `MyViewPager` (`res/layout/activity_main.xml`). `adapters/MainPagesAdapter.kt` len vracia pohľady (PAGE_HOME=0, PAGE_FOLDERS=1, PAGE_RECENT=2, PAGE_EXPLORE=3). Spodná lišta je Material `BottomNavigationView` (`menu/menu_bottom_nav.xml`) obsluhovaná v `MainActivity.setupPages()` r. 408–502, `offscreenPageLimit = 3` (r. 416). Meníme obsah a poradie kariet, nie mechanizmus.
- **Commons 6.1.6 nemá vlastnú spodnú navigáciu** (overené v AAR z Gradle cache): má `MyViewPager`, `MySearchMenu` (verejné `binding`, `updateHintText`, `onSearchOpenListener`, `toggleForceArrowBackIcon`, `closeSearch`) a layout `bottom_tablayout_item.xml` pre lištu z TabLayoutu (vzor Fossify Kontaktov: pohľady v ViewPageri, nie Fragmenty). Commons nemá fragmenty pre stránky, len `BaseBottomSheetDialogFragment`. Galéria+ používa androidx Fragment len v prehliadači (`fragments/PhotoFragment.kt`, `VideoFragment.kt`).
- **Úvodná stránka** je `start_page` (Int 0–3) v prefs `galeria_faces`. Číta sa v MainActivity r. 485–487 a v `onBackPressedCompat()` r. 1351–1353, zapisuje sa v `SettingsActivity.setupStartPage()` r. 1381–1398.
- **Výber pre inú appku** (PICK, GET_CONTENT, SET_WALLPAPER): `mIsThirdPartyIntent` (r. 297–303) skryje lištu a zamkne pager na Priečinkoch (r. 479–483). Domov a Preskúmať sa vtedy nenastavujú (r. 674–676, r. 577). Toto správanie musí ostať.
- **Poistka:** `setupPages/setupExplorePage/setupHomePage` sú v try/catch (r. 318–329). Pri chybe ostanú len Priečinky. Ponechať aj pre nové karty.
- **Ciele sa volajú roztrúsene.** Domov a Preskúmať volajú `Intent(this, X::class.java)` priamo (r. 547–570, 680–712). Spoločné miesto neexistuje.
- **Spracovanie sa spúšťa bez potvrdenia** z Uvítania (r. 512–516), z riadku stavu (r. 701–705) a z karty „Na upratanie“ bez indexu (r. 815–819). Pozri U22.
- **Hľadanie.** Lupa na hlavnej obrazovke prepne na Priečinky (r. 1475–1482). Pri `searchAllFilesByDefault` otvorí SearchActivity (r. 1483–1485). SearchActivity používa `MediaAdapter` + `cab_media` a `tryDeleteFiles(skipRecycleBin)`. PeopleSearchActivity má vlastné A/ALEBO, dátum cez systémový `DatePickerDialog` (r. 154), filter QR, mapu (r. 133–135) a mriežku `PhotoPathsAdapter` (r. 311).
- **Mriežky.** Posledné (MainActivity r. 1042), DocsActivity, SpecialActivity, PhotoGridActivity, PeopleSearchActivity a PersonActivity už používajú `PhotoPathsAdapter` + `cab_photo_paths`. Docs, Special a Memories zdieľajú `activity_docs.xml`. `cab_photo_paths` nemá `cab_send_family`, `cab_create_shortcut`, `cab_resize` ani `cab_restore_recycle_bin_files`. Zmenšiť chýba zámerne (PhotoPathsAdapter r. 63–65).
- **Mazanie.** MediaAdapter r. 549–596 a ViewPagerActivity r. 1278–1315 používajú `DeleteWithRememberDialog` + `skipDeleteConfirmation`. DirectoryAdapter `askConfirmDelete()` r. 650–694 preskočí potvrdenie pri `skipDeleteConfirmation` (r. 657). Vzorom je PhotoPathsAdapter r. 371 (Kôš + `ConfirmationDialog`).
- **Nastavenia.** Jedna `SettingsActivity` (2306 r.) a ~90 riadkov v `activity_settings.xml`. Sekcia Galéria+ ide od `settings_galeria_label` (r. 1018) po `settings_migrating_label` (r. 1726). Hľadanie robí `filterSettings()` r. 909. Detail spracovania sa ukáže len dlhým podržaním (r. 1431–1434, `showIndexDetail()` r. 1475). Server pre PC: ťuk aj podržanie (r. 1666–1696). 11 spúšťačov je v `advancedHolders()` r. 1523–1535.
- **Sféry** sa ukladajú do `Pictures/Sfera` (`sphere/SphereStitchService.kt` r. 178–211). Zbierka Sféry je teda `MediaActivity(DIRECTORY)` bez nového skenu.
- **Vstupy zvonka.** Notifikácia Spracovania otvára launch intent appky, teda úvodnú kartu (`IndexingService.openAppIntent()` r. 692–697). Server pre PC nemá content intent, len akcie (HttpSyncService r. 278–292). Zlyhaná synchronizácia vedie na PairingActivity (FamilySend r. 216–224), Sféra na Sphere* (SphereStitchService r. 239–279). Widget otvára MediaActivity(DIRECTORY) (MyWidgetProvider r. 27–33). Odkazy na ploche vedú na MediaActivity alebo ViewPagerActivity. Pri `onResume` sa ukazuje dialóg z PC servera (`checkPcMarkedDeletions()` r. 1387). MainActivity nemá `onNewIntent`.
- **Súkromie.** `helpers/Visibility.kt` (isVisible, lockedFolderOf, filterPaths) už používajú Memories (r. 164), Map (r. 200), Docs (r. 95) a Special (r. 159). Posledné filtrujú vlastným kódom (MainActivity r. 1103–1131, strop 3000 r. 1127).
- **Testy.** Dnes sú len čisté JVM testy (JUnit 4.13.2, org.json) v `app/src/test/kotlin`, napríklad `VisibilityRulesTest`, `SearchTermsTest`, `IndexProgressTest`, `ShutterSoundTest`. `androidTest` obsahuje len Room migrácie. Robolectric ani snímkové testy nie sú. Prostredie: JDK 21.0.13, AGP 9.2.0 (vstavaný Kotlin, `app/build.gradle.kts` nemá plugin kotlin-android), Kotlin 2.3.10, Gradle 9.4.1, compileSdk a targetSdk 36, minSdk 26, flavory foss a gplay. CI spúšťa `:app:testFossDebugUnitTest`, `:app:lintFossDebug` a `:app:detekt`.
- **Zvuk spúšte (U1) je hotový** (`helpers/ShutterSound.kt`, commit `01f3d025c`). E0 je preto bezpečnostná sieť, nie zvuk.

## 1. Cieľový stav

### 1.1 Štyri karty

Poradie v lište: **Fotky · Priečinky · Hľadať · Viac**. Predvolená úvodná karta ostáva Priečinky.

| Karta | Obsah (zhora nadol) | Horná lišta (`MySearchMenu`) |
|---|---|---|
| **Fotky** | Pás Spomienok (vodorovný, len keď nejaká existuje; „Všetky ›“ → MemoriesActivity). Chronologická mriežka všetkého (dnešné Posledné, `PhotoPathsAdapter`, potiahnutie obnoví). Na konci „Staršie fotky ›“ (→ MediaActivity SHOW_ALL), ak sa dosiahne strop. | Pole „Hľadať v knižnici“ → Hľadanie. Fotoaparát. ⋮ Stĺpce, Zobraziť obsah všetkých priečinkov |
| **Priečinky** | Riadok **Zbierky** (čipy): Obľúbené · Dokumenty · Pohyblivé fotky a panorámy · Sféry · Kôš. Pod ním mriežka priečinkov bez zmeny (`DirectoryAdapter`, `cab_directories`). | Pole = filter priečinkov + odkaz „Hľadať v celej knižnici“. Fotoaparát. ⋮ Zoradiť, Filter, Stĺpce, Zmeniť zobrazenie, Dočasne zobraziť skryté a vylúčené, Nový priečinok, Zrušiť predvolený priečinok |
| **Hľadať** | (Pole „Hľadať osobu, text, miesto alebo predmet…“ je horná lišta, pozri vpravo.) Čipy Osoby · Text · Predmet · Dátum · QR → Hľadanie v danom režime. Riadok **Ľudia** (8 tvárí → PersonActivity, „Všetci ›“ → PeopleActivity). „**Označiť tváre (N)**“ → FaceTagging. Karta **Miesta** (počet fotiek s polohou) → MapActivity. | Pole s nápovedou „Hľadať osobu, text, miesto alebo predmet…“ → Hľadanie (OD-3) |
| **Viac** | **Spracovanie knižnice:** stav, riadky po úlohách, Spustiť a Zastaviť s potvrdením, „Pokročilé ›“. **Upratovanie:** Podobné a duplikáty (počty). **Prepojenia:** Server pre PC (prepínač + Kopírovať odkaz), Fotoaparát pre PC, Prepojený telefón, Pomoc s batériou. **Fotenie:** Sféra. **Zálohy:** Zálohovať osoby teraz, Obnoviť osoby, Obnoviť zo zálohy, Import z Picasa. **Aplikácia:** Skontrolovať aktualizácie, Čo je nové, Nastavenia, O aplikácii. | Pole „Hľadať v knižnici“ → Hľadanie, rovnako ako na Fotkách (OD-3) |

Pravidlá:
1. **Každý cieľ má jedno miesto na kartách.** Výnimkou je Fotoaparát v lište, ktorý je štandard.
2. **Nastavenia obsahujú len voľby.** Všetko, čo niečo spúšťa, je vo Viac.
3. **Pole v hornej lište:** na Priečinkoch (a v priečinku) filtruje ten zoznam, na ostatných kartách otvorí Hľadanie (SearchActivity). Nikdy nepreskočí na inú kartu. Hľadanie nemá druhé pole v obsahu karty, takže `MySearchMenu` z commons netreba upravovať.
4. **Nič nebeží trvalo.** Karty čítajú hotové dáta len pri zobrazení a s brzdou (vzor `HOME_CLEANUP_MIN_INTERVAL`). Počty Pohyblivých fotiek sa berú len z cache `SpecialPhoto.ScanCache`, bez skenu.
5. **Súkromie.** Každý nový pás alebo počet (Spomienky, Ľudia, Zbierky, Miesta) filtruje cez `Visibility`.

### 1.2 Spoločné vzory (cieľ po E8)

- **Jedna mriežka zoznamu (z C).** Pre všetko okrem priečinka je jedna mriežka: Fotky, zbierky, výsledky hľadania, Spomienka, klaster z mapy a celé fotky osoby. Tvorí ju `PhotoPathsAdapter` + `cab_photo_paths` cez nový `views/PhotoGridController` (layout, stĺpce, pinch, prázdny stav, otvorenie prehliadača cez `PathTransfer.forViewer`). Mriežka priečinka, Koša a Obľúbených ostáva `MediaAdapter`, lebo ide o upstream kód so zoskupovaním a výberom pre inú appku. `cab_media` a `cab_photo_paths` budú mať rovnaké poradie a rovnaké `showAsAction`. Rozdiely sú len zdôvodnené: Zmenšiť nie je v zozname, Obnoviť je len v Koši, Potvrdiť výber je len pri výbere pre inú appku.
- **Mazanie (z A).** Vždy Kôš + `ConfirmationDialog`, aj pri priečinkoch a výsledkoch hľadania. Natrvalo sa maže len v Koši alebo pri vypnutom Koši, vždy s potvrdením. `DeleteWithRememberDialog` a prepínač „Preskočiť potvrdenie mazania“ zaniknú.
- **Hľadanie (z A a C).** Jedna SearchActivity s čipmi Všetko · Osoby · Text · Predmet · Dátum · QR. Mená sa porovnávajú len cez `SearchTerms` a výsledky vždy prechádzajú cez `Visibility`.
- **Lišty.** `MySearchMenu` majú hlavná obrazovka, priečinok a hľadanie. Ostatné obrazovky majú MaterialToolbar so šípkou (`setupTopAppBar(..., NavigationIcon.Arrow)`). Titulok je názov a počet je v podtitulku. Nikdy nie „Fotiek: N“, „Mapa (výber)“ ani „Galéria+“.
- **Dialógy.** Všetky cez `getAlertDialogBuilder` + `setupDialogStuff`, potvrdenia cez `ConfirmationDialog`, výber cez `RadioGroupDialog`. Žiadny surový `AlertDialog.Builder` ani systémový `DatePickerDialog`.
- **Tváre (z A, E7).** Jeden pojem „Priradiť k osobe“ a jeden protipól „Toto nie je <meno>“, Ignorovať všade, jeden `dialogs/PersonNameDialog`, jeden vstup „Označiť tváre (N)“.
- **Slovník:** Spracovanie knižnice, Ľudia / osoba / tvár, Dokumenty, Pohyblivé fotky, Spomienky, Miesta, Preskúmať (len ako sloveso v texte), Podobné a duplikáty, Kôš, Server pre PC, Sféra, Prepojený telefón. Tykanie.

### 1.3 Obrazovky

- **Zanikajú stránky:** Domov (pohľad sa stane kartou Viac), Preskúmať (stane sa kartou Hľadať), Posledné (premenuje sa na Fotky).
- **Zlučujú sa:**
  - DocsActivity, SpecialActivity a PhotoGridActivity → `CollectionActivity` (E3). Staré triedy ostanú jedno vydanie ako presmerovanie a zmažú sa v E8.
  - PeopleSearchActivity a pole v Dokumentoch → SearchActivity s čipmi (E4).
  - Pás „Potvrď“ a ikona „Návrhy“ na karte osoby → jeden „Potvrdiť tváre osoby“ (E7).
- **Ostávajú ako druhá úroveň bez spodnej lišty:** Media, ViewPager, PhotoVideo, VideoPlayer, Search, People, Person, FaceTagging, Map, Memories (zoznam všetkých), CompareList, Comparator, Edit, SetWallpaper, WidgetConfigure, SphereCapture, SphereViewer, PcCamera, Pairing, Settings, Included/Excluded/HiddenFolders, Changelog, NewerData, TextSelect, commons Customization a About.
- **Bilancia:** aktivity s UI klesnú z 36 na 33. Vstupy na hlavnej obrazovke klesnú z 4 stránok + 13 dlaždíc a kariet + 11 položiek ⋮ na 4 karty, kde má každý cieľ jeden vstup.

### 1.4 Dnes → potom (každý vstup z mapy)

Pravidlo: starý vstup zmizne až v etape, v ktorej alebo po ktorej má náhradu. Riadok bez etapy sa nemení.

| # | Dnes | Potom | Etapa |
|---|---|---|---|
| **Horná lišta hlavnej obrazovky** ||||
| 1 | Lupa: filtruje priečinky, z iných stránok potichu preskočí na Priečinky | Priečinky: filter. Fotky, Hľadať a Viac: pole otvorí Hľadanie (bez prepnutia karty) | E1 |
| 2 | Odkaz „Prepnúť na vyhľadávanie súborov…“ pod filtrom | ostáva pod filtrom Priečinkov s textom „Hľadať v celej knižnici“ | E2 |
| 3 | Ikona Otvoriť fotoaparát | ostáva na Fotkách a Priečinkoch | – |
| 4 | Ikona Zobraziť obsah všetkých priečinkov (trvalý režim `config.showAll`: MainActivity sa pri štarte presmeruje, r. 1617 a 1677–1690) | ⋮ na Fotkách a riadok „Staršie fotky ›“ otvoria MediaActivity(SHOW_ALL) ako druhú úroveň so šípkou, bez `config.showAll` a bez ukončenia MainActivity. Trvalý režim sa jednorazovo zmení na `start_tab = PHOTOS` (OD-5) | E1, E2 |
| 5 | Zoradiť, Filter, Stĺpce, Zmeniť zobrazenie, Nový priečinok | len Priečinky (už dnes cez `refreshMenuItems` r. 1434) | – |
| 6 | Nastavenia, O aplikácii (ifRoom) | Viac → Aplikácia | E1 |
| 7 | ⋮ Sféra 360° | Viac → Fotenie → Sféra | E1 |
| 8 | ⋮ Dočasne zobraziť skryté a vylúčené | ⋮ Priečinky. „Dočasne zobraziť vylúčené“ pribudne aj do ⋮ MediaActivity (U13) | E2 |
| 9 | ⋮ Nastaviť ako predvolený priečinok (zrušenie) | ⋮ Priečinky | – |
| 10 | ⋮ Otvoriť kôš | Priečinky → Zbierky → Kôš | E1 |
| 11 | ⋮ Viac appiek | Viac → Aplikácia (len keď nie je `hide_google_relations`) | E1 |
| **Domov** ||||
| 12 | Pole-tlačidlo hľadania | horná lišta (na karte Hľadať s nápovedou „Hľadať osobu, text…“) | E1 |
| 13 | Karta Na upratanie (bez indexu potichu spustí TASK_PHASH) | Viac → Podobné a duplikáty s počtami (`HomeStats`). Bez indexu sa najprv ukáže ConfirmationDialog | E1 |
| 14 | Karta Spomienka | Fotky: karta navrchu (E1), potom vodorovný pás (E6) | E1, E6 |
| 15 | Dlaždica Ľudia | Hľadať: karta Ľudia (E1), potom riadok tvárí (E4) | E1, E4 |
| 16 | Dlaždica Dokumenty | Priečinky → Zbierky → Dokumenty | E1 |
| 17 | Dlaždica Miesta | Hľadať → Miesta | E1 |
| 18 | Dlaždica Spomienky | Fotky → „Všetky spomienky ›“ (MemoriesActivity) | E1 |
| 19 | Dlaždica Fotoaparát | ikona v lište | E1 |
| 20 | Dlaždica Obľúbené | Priečinky → Zbierky → Obľúbené | E1 |
| 21 | Riadok stavu (ťuk spustí TASK_ALL bez potvrdenia) | Viac → Spracovanie knižnice: stav, po úlohách, Spustiť s potvrdením. Počas behu bodka na ikone Viac | E1 |
| 22 | Hlavička „Priečinky · zoradenie“ (FolderSort) | zaniká, platí ⋮ Zoradiť na Priečinkoch | E1 |
| 23 | Zoznam top priečinkov a „Zobraziť všetky priečinky“ | zaniká, je na to karta Priečinky | E1 |
| **Priečinky** ||||
| 24 | Ťuk na priečinok (SecurityDialog pri zamknutom) | bez zmeny | – |
| 25 | Virtuálne priečinky Obľúbené a Kôš | ostávajú podľa nastavení, navyše sú v Zbierkach | – |
| 26 | CAB Zmazať (`ConfirmDeleteFolderDialog`, pri `skipDeleteConfirmation` bez potvrdenia) | vždy potvrdenie s presným textom: „Fotky a videá z „X“ (N) pôjdu do Koša…“ | E2 |
| 27 | CAB Skryť, Vylúčiť, Zamknúť a ostatné akcie | akcie ostávajú, popisy sa zjednotia (U13) | E2 |
| **Posledné** ||||
| 28 | Mriežka 3000 položiek, ťuk → prehliadač (listuje len v nich) | karta Fotky, rovnaké správanie | E1 |
| 29 | CAB `cab_photo_paths` (chýba Poslať, Odkaz) | doplnené Poslať do prepojeného telefónu a Vytvoriť odkaz | E3 |
| **Preskúmať** ||||
| 30 | Spomienky | Fotky | E1 |
| 31 | Ľudia | Hľadať | E1 |
| 32 | Miesta | Hľadať | E1 |
| 33 | Dokumenty | Priečinky → Zbierky | E1 |
| 34 | Špeciálne fotky | Priečinky → Zbierky → Pohyblivé fotky a panorámy | E1 |
| 35 | Podobné | Viac → Podobné a duplikáty | E1 |
| 36 | Hľadať čokoľvek | zaniká, nahrádza ho pole v hornej lište | E1 |
| **MediaActivity (priečinok, Zobraziť všetko, Obľúbené, Kôš)** ||||
| 37 | Lupa filtruje v priečinku | bez zmeny, nápoveda „Hľadať v priečinku X“ | – |
| 38 | ⋮ Zoradiť, Filter, Zobrazenie, Zoskupiť, Stĺpce, Nový priečinok, Otvoriť kôš, Vyprázdniť/Obnoviť, Fotoaparát, Predvolený, Prezentácia | bez zmeny | – |
| 39 | ⋮ Prepnúť na zobrazenie priečinkov (otvorí novú MainActivity) | `finish()` (U18) | E2 |
| 40 | ⋮ Nastavenia, O aplikácii | ostávajú (druhá úroveň). Pozri OD-6 | – |
| 41 | CAB Zmazať (`DeleteWithRememberDialog`) | Kôš + ConfirmationDialog | E2 |
| **Prehliadač** ||||
| 42 | Zmazať (`DeleteWithRememberDialog`) | Kôš + ConfirmationDialog | E2 |
| 43 | Tie isté akcie v hornej lište, spodnej lište aj ⋮ | pevné poradie `ifRoom` (U12) | E8 |
| 44 | Podržanie = Live Text | ostáva ako skratka a pribudne viditeľná ikona „Text“ | E8 |
| 45 | ⋮ Info → Označiť osoby | vedie do jedného toku tvárí | E7 |
| 46 | ⋮ Zobraziť na mape (systémová mapa) | Miesta vycentrované na fotku. Systémová ako „Otvoriť v inej mape“ | E8 |
| 47 | Ikona panorámy → SphereViewer, Upraviť → EditActivity, video → VideoPlayer, Nastavenia | bez zmeny | – |
| **Hľadanie a Ľudia** ||||
| 48 | SearchActivity (MediaAdapter, `cab_media`) | jedna mriežka (E3) a čipy (E4). Šípka zavrie na 1× (E2) | E2–E4 |
| 49 | Ľudia → osoba → PersonActivity | bez zmeny | – |
| 50 | Ľudia: ikona Hľadať osoby → PeopleSearchActivity | SearchActivity s čipom Osoby | E4 |
| 51 | Ľudia: ikona Miesta | zaniká, Miesta sú na karte Hľadať | E4 |
| 52 | Ľudia: Skupiny, Upraviť skupiny, Vrátiť zlúčenie, Pomôž mi rozhodnúť | ostávajú, len texty podľa slovníka | E7 |
| 53 | Ľudia: Označiť tváre | ostáva a pribudne „Označiť tváre (N)“ na karte Hľadať | E4 |
| 54 | Ľudia: pásy Návrhy z telefónu, Picasa reimport, A ↔ B | bez zmeny. Import z Picasa je navyše vo Viac → Zálohy | E5 |
| 55 | Karta osoby: pás Potvrď + ikona Návrhy | jeden „Potvrdiť tváre osoby“ | E7 |
| 56 | Karta osoby: CAB Presunúť k inej osobe, Toto nie je táto osoba | „Priradiť k osobe“, „Toto nie je <meno>“, Ignorovať | E7 |
| 57 | PeopleSearch: A/ALEBO, dátum od–do, len QR, Na mape | čip Osoby (ťuk na čip prepne „všetci spolu“ ↔ „ktokoľvek“), čip Dátum (dialóg appky), čip QR, ⋮ Zobraziť na mape | E4 |
| **Zoznamy** ||||
| 58 | Dokumenty: pole hľadania a filter druhu | pole zaniká (čip Text v Hľadaní). Filter druhu ostáva v `CollectionActivity(DOCS)` | E3, E4 |
| 59 | Špeciálne: sken pri otvorení, filter | `CollectionActivity(SPECIAL)`, sken len kým je obrazovka otvorená (ako dnes) | E3 |
| 60 | Spomienky → karta → PhotoGrid („Fotiek: N“, bez výberu) | `CollectionActivity(MEMORY)` s názvom spomienky a výberom | E3 |
| 61 | Mapa → klaster → PhotoGrid. Parent v manifeste je PeopleActivity | `CollectionActivity(PATHS)`. Parent MapActivity a PhotoGrid → MainActivity | E2, E3 |
| 62 | CompareList a Comparator (lišta „Späť“ 10 s a 8 s) | bez zmeny toku, jednotne 10 s | E2 |
| 63 | Sféra: 5× surový `AlertDialog.Builder`, X vľavo hore | štandardné dialógy, šípka späť (počas snímania sa opýta) | E2 |
| **Nastavenia** ||||
| 64 | Pole „Hľadať v nastaveniach“ | ostáva. Slová server, záloha, aktualiz, spárovať ukážu riadok „Je to v karte Viac ›“ | E5 |
| 65 | Upstream sekcie (Farby, Zahrnuté/Vylúčené/Skryté, Videá, Miniatúry, Celá obrazovka, Zabezpečenie, Spodné akcie, Kôš) | bez zmeny | – |
| 66 | Obrazovka po spustení (4 staré stránky) | 4 karty, zapisuje `start_tab` | E1 |
| 67 | Spracovanie knižnice (ťuk = štart, podržanie = detail) | Viac. V Nastaveniach ostanú voľby Výkon, Automaticky, Profil a Nové fotky hneď | E1 (Viac), E5 (preč z Nastavení) |
| 68 | Pokročilé nástroje (11 spúšťačov) | Viac → Spracovanie knižnice → Pokročilé ›. Prepínače (Automatické OCR, presnosť tvárí) ostávajú ako voľby | E5 |
| 69 | Server pre PC (ťuk, podržanie), Fotoaparát pre PC, Pomoc s batériou | Viac → Prepojenia (Kopírovať odkaz ako tlačidlo) | E1, E5 |
| 70 | Prepojiť telefón | Viac → Prepojený telefón | E1, E5 |
| 71 | Zálohovať a Obnoviť osoby, Obnoviť zo zálohy, Import z Picasa | Viac → Zálohy. Voľba „Automatická záloha (interval)“ ostáva v Nastaveniach | E1, E5 |
| 72 | Skontrolovať aktualizácie, Čo je nové | Viac → Aplikácia. „Kontrolovať automaticky“ ostáva voľbou | E1, E5 |
| 73 | Migrácia: Vyčistiť cache, Export a Import obľúbených a nastavení | ostávajú v Nastaveniach. Vyčistiť cache dostane potvrdenie. Pozri OD-7 | E2 |
| 74 | Preskočiť potvrdenie mazania | zaniká (kľúč ostáva kvôli importu) | E2 |
| 75 | Hľadať vo všetkých súboroch (`searchAllFilesByDefault`) | zaniká, správanie je dané kartou. Kľúč ostáva kvôli importu | E1 |
| **Zvonka** ||||
| 76 | VIEW → PhotoVideoActivity | bez zmeny (mimo plánu) | – |
| 77 | PICK / GET_CONTENT / SET_WALLPAPER → MainActivity len s Priečinkami, bez lišty | **musí ostať**. Zbierky sú v tomto režime skryté | E1 |
| 78 | EDIT/CROP → EditActivity; ATTACH_DATA → SetWallpaper | bez zmeny | – |
| 79 | Widget a odkazy na ploche → MediaActivity / ViewPager | bez zmeny. Test overí, že nemieria na rušené triedy | E0 |
| 80 | `galeriaplus://family/pair`, notifikácia zlyhanej synchronizácie → Pairing | bez zmeny. Parent Pairing → MainActivity (karta Viac) | E5 |
| 81 | Notifikácia Spracovania → úvodná karta | MainActivity na karte Viac (`EXTRA_TAB`) | E5 |
| 82 | Notifikácia Servera pre PC (ťuk nič nerobí) | MainActivity na karte Viac | E5 |
| 83 | Notifikácie Sféry | bez zmeny | – |
| 84 | `APPLICATION_PREFERENCES` → Nastavenia | bez zmeny | – |
| 85 | Uvítanie po prvom štarte (tlačidlo Spustiť) | ostáva, dialóg je sám osebe potvrdením. Text odkáže na kartu Viac | E5 |
| 86 | Dialóg z PC servera pri `onResume`, DataSafetyUi, NewerData | musí fungovať na každej karte. Dialógy podľa vzoru | E1 (test), E2 |

## 2. Technický návrh spodnej lišty

### 2.1 Možnosti

| | (a) 1 aktivita + androidx Fragmenty | (b) 4 aktivity so spoločnou lištou | **(c) 1 aktivita + pohľady v `MyViewPager` + radiče kariet** |
|---|---|---|---|
| Zásah do dnešného kódu | XL. Priečinky (≈2000 r. v MainActivity: `DirectoryOperationsListener`, `gotDirectories`, výber pre inú appku, `setupEdgeToEdge` nad `binding.directoriesGrid`) by sa presúvali do fragmentu | L. Rozdelenie MainActivity, 4× `MySearchMenu`, 4× poistka a farby | **M. Mechanizmus ostáva (r. 408–502), pribudnú triedy kariet** |
| Stav pri otočení a obnove procesu | fragmenty a ich back stack, `FragmentStatePagerAdapter` je zastaraný, prechod na ViewPager2 mení `MyViewPager` z commons | každá aktivita zvlášť, karta = úloha v zásobníku | ViewPager si ukladá pozíciu sám (+ vlastný `STATE_TAB`) |
| Späť | treba vlastnú logiku | zložité: `REORDER_TO_FRONT`, bez animácií, Späť z karty nesmie listovať históriou kariet | ostáva dnešná (`onBackPressedCompat` r. 1347): najprv na úvodnú kartu, potom zavrieť |
| Výber pre inú appku | presun `mIsThirdPartyIntent` a `onActivityResult` (r. 1399) do fragmentu | výber by musel ostať v jednej aktivite, takže by vznikli dve cesty | bez zmeny (r. 479–483) |
| Prepínanie kariet | plynulé | bliká (štart aktivity), stráca polohu zvitku | plynulé, `offscreenPageLimit` drží karty živé |
| Súlad s commons | commons fragmenty pre stránky nemá | – | áno (vzor Fossify Kontaktov: pohľady v `MyViewPager`) |

### 2.2 Odporúčanie: (c), radiče kariet ako obyčajné triedy

- **`activities/main/MainTab.kt`**: `enum class MainTab(val key: String, val navId: Int, val titleRes: Int, val iconRes: Int) { PHOTOS, FOLDERS, SEARCH, MORE }`. Poradie v enum = poradie v pageri aj v lište. Obsahuje `fun fromKey(String?)` a `fun migrateStartPage(oldInt: Int): MainTab` (0 Domov → SEARCH, 1 → FOLDERS, 2 → PHOTOS, 3 Preskúmať → SEARCH, mimo rozsahu → FOLDERS). Domov ide na Hľadať, lebo kto si vybral Domov, chcel rozcestník (Ľudia, Miesta, hľadanie), nie nástroje. Pozri OD-2.
- **`activities/main/MainTabPage.kt`** (rozhranie):
  ```kotlin
  interface MainTabPage {
      val tab: MainTab
      val root: View                       // pohľad z activity_main.xml (include)
      fun bind()                           // kliky, adaptéry – raz v onCreate
      fun onShown(first: Boolean)          // karta je aktívna: lenivé načítanie s brzdou
      fun onHidden() {}                    // napr. finishActMode
      fun onResume() {}; fun onPause() {}
      fun onReselected()                   // ťuk na aktívnu kartu = hore
      fun prepareMenu(menu: Menu) {}       // viditeľnosť položiek hornej lišty
      fun searchMode(): TopSearch          // FILTER | OPEN_SEARCH | NONE
      fun paddedScrollViews(): List<ViewGroup> // odsadenie pod lištou (r. 979–1009)
  }
  ```
- **Triedy kariet:** `PhotosTab.kt` (dnes `loadRecentPage`, `setupRecentGrid`, `queryRecentPaths`, `invalidateRecent`, `openRecentPhoto` r. 1012–1165 a karta Spomienky r. 828–870), `SearchTab.kt` (z `setupExplorePage`/`refreshExploreCounts` r. 546–671), `MoreTab.kt` (z `setupHomePage`, `refreshHomeCleanup`, `refreshHomeStatus`, ticker r. 673–900 a 1284–1302). **FoldersTab** zostáva v E1 tenkým obalom nad kódom v MainActivity (`binding.directoriesHolder`). Kód priečinkov sa nepresúva, je to najrizikovejšia časť.
- **MainActivity** si nechá lištu, priečinky, oprávnenia, výber pre inú appku a dialógy pri štarte. Udalosti životného cyklu rozosiela kartám. Odhad −700 r. v MainActivity a +900 r. v 4 nových súboroch.
- **Druhá úroveň** (Media, Search, People, Collection…) ostáva samostatnými aktivitami bez spodnej lišty (M3: lišta len na najvyššej úrovni). Späť ich zavrie a vráti na kartu, z ktorej prišiel používateľ.
- **Lišta** ostáva `BottomNavigationView` (Material 1.13 prichádza s commons). Farby rieši `updatePageColors()` (r. 718). Bodka počas spracovania je `mainBottomNav.getOrCreateBadge(R.id.nav_more)`. Popisy musia byť krátke (Fotky, Priečinky, Hľadať, Viac) kvôli šírke na 6,3″.
- **Vstup na konkrétnu kartu:** `MainActivity.EXTRA_TAB` (String key) sa číta v `onCreate` a v novom `onNewIntent`. Notifikácie použijú `FLAG_ACTIVITY_NEW_TASK | CLEAR_TOP | SINGLE_TOP`.
- **Cesta ďalej:** rozhranie `MainTabPage` nechá neskôr vymeniť ktorúkoľvek kartu za Fragment bez zmeny zvyšku (napríklad keď bude Hľadanie vložené priamo do karty, OD-4).

## 3. E0 – Bezpečnostná sieť (S/M, riziko nízke, bez viditeľnej zmeny)

Cieľ: pred prvým presunom mať na JVM (1) snímky obrazovky súčasného stavu, (2) dymové testy navigácie, (3) statické kontroly pravidiel a (4) prípravu `MainTab`/`Destinations` bez zmeny UI. Všetko je len `testImplementation`, do APK sa nič nedostane.

### 3.1 Snímky bez emulátora: zhodnotenie

| | **Robolectric 4.18.1 + Roborazzi 1.79.0** (odporúčané) | Paparazzi 2.0.0-alpha05 |
|---|---|---|
| Verzie (Maven Central, overené 7. 12. 2026) | Robolectric 4.18.1 vyšiel 18. 11. 2026, android-all-instrumented pre SDK 36 (`16-robolectric-13921718-2-i7`). Roborazzi 1.79.0 vyšiel 12. 11. 2026 (1.80 a 1.81 sú mladšie ako 14 dní, zatiaľ nebrať) | 2.0.0-alpha05 (9/2026). Stabilná 1.3.x nepodporuje AGP 9 ani SDK 36 |
| Čo vie vykresliť | **celú Activity** cez `ActivityScenario` (onCreate, onResume, MySearchMenu, BottomNav, dialógy) v natívnej grafike (`@GraphicsMode(NATIVE)`) | len pohľad alebo layout (layoutlib), bez životného cyklu aktivity, takže MainActivity ani dialógy nie |
| Dymové testy navigácie | áno, rovnaký nástroj (kliky, `shadowOf(activity).nextStartedActivity`, `recreate()`) | nie |
| Gradle | stačí `testImplementation` a `unitTests.isIncludeAndroidResources = true`. **Gradle plugin Roborazzi netreba:** nahrávanie a porovnanie sa riadi systémovými vlastnosťami `roborazzi.test.record` / `compare` / `verify` | vlastný Gradle plugin, súlad s AGP 9.2 nie je istý. V tom istom module sa bije s Robolectricom |
| JDK | SDK 35+ potrebuje JDK 21. V kontajneri je 21.0.13, pozor na CI | JDK 17+ |
| Riziká | pozri nižšie | alfa, layoutlib neskorší ako SDK, nič nepokryje MainActivity |

**Záver: Robolectric + Roborazzi bez Gradle pluginu.** Paparazzi len ako záloha pre čisté layouty, ak by natívna grafika Robolectricu v kontajneri zlyhala.

Zmeny v `app/build.gradle.kts` (jediný zásah mimo testov; v `gradle/libs.versions.toml` pribudnú 4 verzie):
```kotlin
android {
    testOptions {
        unitTests {
            isIncludeAndroidResources = true          // Robolectric potrebuje zlúčené zdroje
            all {
                it.systemProperty("robolectric.graphicsMode", "NATIVE")
                it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                it.systemProperty("roborazzi.test.record", providers.gradleProperty("shots.record").isPresent.toString())
                it.systemProperty("roborazzi.test.verify", providers.gradleProperty("shots.verify").isPresent.toString())
                it.systemProperty("roborazzi.output.dir", "$projectDir/src/test/screenshots")
                // snímky a Robolectric len na požiadanie – rýchle JVM testy ostávajú rýchle
                if (!providers.gradleProperty("ui").isPresent) it.exclude("**/ui/**")
                it.maxHeapSize = "3g"
            }
        }
    }
}
dependencies {
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.79.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-junit-rule:1.79.0")
    testImplementation("androidx.test:core-ktx:1.7.0")
    testImplementation("androidx.test.ext:junit-ktx:1.3.0")
    testImplementation("androidx.test.espresso:espresso-core:3.7.0")
}
```
Spúšťanie: `./gradlew :app:testFossDebugUnitTest -Pui` (dymové testy), `-Pui -Pshots.record` (nahrať referenčné snímky), `-Pui -Pshots.verify` (porovnať). Snímky sú v `app/src/test/screenshots/` (PNG, ~30 súborov po ~100 kB). Pozri OD-8.

**Riziká a opatrenia:**
- *Prvé spustenie sťahuje* android-all-instrumented (~150 MB) cez Maven Central (proxy z `JAVA_TOOL_OPTIONS` je nastavené). V CI ho treba uložiť do cache. Pri obmedzenej sieti sa dá použiť `robolectric.dependency.repo.url` a `robolectric.offline=true`.
- *`App.onCreate`* volá `DbRestore`, `Reprint.initialize`, `FaceEmbedVersion`, Picasso. Ak niečo z toho na Robolectricu padne, testy použijú `@Config(application = TestApp::class)`, teda podtriedu `App` bez Reprintu a FamilyHandlers.
- *MainActivity pri štarte* spúšťa `IndexingService.startAutoOnce`, `FamilyAutoSync`, `DataSafetyUi`, `checkForAppUpdate`, `checkWhatsNewDialog` a `appLaunched`. V `@Before` sa nastavia prefs: `auto_index=false`, bez automatickej kontroly aktualizácií, `lastVersion = VERSION_CODE`, `appRunCount` > 0, `intro_shown=true`. Oprávnenia sa udelia cez `shadowOf(app).grantPermissions(READ_MEDIA_IMAGES, READ_MEDIA_VIDEO, …)`. Služby sa v Robolectricu len zaznamenajú, nespúšťajú sa.
- *Prázdny MediaStore:* snímky ukážu kostru (lišty, karty, prázdne stavy, BottomNav, menu). Miniatúry sa netestujú, pretože Glide na JVM dekóduje nespoľahlivo. Pre mriežky sa použijú vygenerované jednofarebné PNG v `TemporaryFolder` a porovnanie s prahom `changeThreshold = 0.02`.
- *Natívne knižnice* (MediaPipe, OpenCV, ONNX, Tesseract) sa načítavajú lenivo (`System.loadLibrary` len v SphereStitchService r. 358 a EditActivity r. 91). Testy na tieto obrazovky nesiahajú.
- *Rozdiely v pixeloch medzi strojmi* (fonty, antialiasing): referenčné snímky sa nahrávajú v tom istom kontajneri, kde sa porovnávajú. Porovnanie je *informatívne* (správa v `build/outputs/roborazzi`), nie povinná brána. Brána sú dymové testy.

### 3.2 Dymové testy navigácie (JVM, Robolectric) – `app/src/test/kotlin/org/fossify/gallery/ui/`

V E0 opisujú **dnešný** stav a každá ďalšia etapa ich upraví na nový. Zmena testu je teda zámerná a viditeľná v diffe.
1. `MainNavSmokeTest.launches()`: MainActivity sa spustí s udelenými oprávneniami, lišta je viditeľná a má 4 položky so správnymi ID a titulkami v poradí z `MainTab`.
2. `tabClick_switchesPage()`: pre každú položku lišty `performClick` → `mainPager.currentItem` a `selectedItemId` sedia, `refreshMenuItems` skryje Zoradiť a Filter mimo Priečinkov.
3. `back_fromOtherTab_goesToStartTab_thenFinishes()`.
4. `recreate_keepsTab()`: `scenario.recreate()` (otočenie) nechá zvolenú kartu.
5. `pickIntent_onlyFolders()`: `ACTION_PICK` s `image/*`, `GET_CONTENT` s `type` a `SET_WALLPAPER` skryjú lištu, pager ostane na Priečinkoch a Zbierky nie sú vidieť (od E1).
6. `everyEntry_startsExpectedActivity()`: tabuľka „vstup (ID pohľadu) → trieda cieľa“ z kap. 1.4. Klik a potom `nextStartedActivity.component.className`. **Toto je strážca pravidla „nič sa nestratí“.** Tabuľka sa udržiava v `NavigationMap.kt` (test) a v každej etape sa mení len zámerne.
7. `startTabFromPrefs()`: prefs `start_page` 0–3 aj neplatné hodnoty, a od E1 `start_tab` → správna karta.
8. `externalEntries_resolve()`: `queryIntentActivities` pre `APPLICATION_PREFERENCES`, `galeriaplus://family/pair`, `ACTION_PICK image/*`, `ACTION_GET_CONTENT`, `ATTACH_DATA`, `EDIT` → očakávané triedy. Launch intent → SplashActivity → MainActivity.
9. `widgetAndShortcuts_targetsExist()`: `MyWidgetProvider` a odkazy (`DirectoryAdapter`, `ViewPagerActivity.createShortcut`) mieria len na triedy z manifestu, ktoré sa nerušia.
10. `settingsOpens()`: SettingsActivity sa spustí, pole hľadania filtruje (`filterSettings("server")` nechá riadok Server pre PC).

Snímky (Roborazzi, svetlá a tmavá téma, približne Xiaomi 15: `@Config(qualifiers = "w411dp-h915dp-xxhdpi")`): 4 stránky MainActivity, PICK režim, Nastavenia (vrch a sekcia Galéria+), SearchActivity prázdna, PeopleActivity prázdna, DocsActivity prázdna, CompareListActivity prázdna, dialóg Uvítania, dialóg mazania z `PhotoPathsAdapter`. Spolu ~26 súborov.

### 3.3 Statické kontroly pravidiel (čisté JVM testy, bez Robolectricu, vždy zapnuté)

Testy čítajú zdrojové súbory z `projectDir` (pracovný priečinok testov = `app/`):
- `FastScrollerLayoutTest`: každý `RecyclerView`/`MyRecyclerView` vnútri `RecyclerViewFastScroller` v `res/layout/*.xml` má `app:layoutManager`.
- `DialogPatternTest`: v `src/main/kotlin` nie je `AlertDialog.Builder(` ani `DatePickerDialog(`. Dnešné výskyty (Sphere, PeopleSearch, Pairing…) sú v zozname výnimiek, ktorý sa v E2 a E4 vyprázdni.
- `ActivityPatternTest`: každá trieda `*Activity : SimpleActivity` volá `setupEdgeToEdge(` a (`updateTextColors(` alebo `setupTopAppBar(`). Výnimky sú v zozname.
- `DeletePatternTest`: mimo Koša sa nevolá `DeleteWithRememberDialog(` a `skipDeleteConfirmation` sa nepoužíva v podmienke. Výnimky platia do E2.
- `ManifestTargetsTest`: každé `Intent(…, X::class.java)` v `src/main/kotlin` má `X` v `AndroidManifest.xml`.
- `MenuHandlersTest`: každé `android:id` v `menu/cab_photo_paths.xml` má vetvu v `PhotoPathsAdapter.actionItemPressed`. To isté platí pre `cab_media` → `MediaAdapter` a `menu_main` → `MainActivity`.
- `StringsSlovakTest`: v `values-sk*/strings*.xml` nie je „Fossify Galéria“, „Filter media“, „Mapa (výber)“ ani vykanie („nemáte“, „Chcete“). Výnimky do E2.

### 3.4 Príprava kódu bez zmeny UI
- `activities/main/MainTab.kt` (kap. 2.2) + `MainTabTest` (migrácia, `fromKey`). V E0 sa ešte nepoužíva v UI.
- `helpers/Destinations.kt`: `object Destinations { fun people(ctx); docs; places; memories; special(kind?); similar(tab?); search(mode?); recycleBin; favorites; sphere; pcServer…; pairing; settings; about }`. Domov, Preskúmať a Nastavenia ho začnú volať namiesto `Intent(this, X)`. Žiadna zmena správania, `everyEntry_startsExpectedActivity` to potvrdí.
- Súbory: `app/build.gradle.kts`, `gradle/libs.versions.toml`, nové `app/src/test/kotlin/org/fossify/gallery/ui/*`, `…/conventions/*`, `app/src/test/screenshots/`, `helpers/Destinations.kt`, `activities/main/MainTab.kt`, `MainActivity.kt` (r. 546–712 len volania), `SettingsActivity.kt` (Pairing, Changelog, PcCamera cez Destinations).
- Rozsah: ~800 r. testov a ~150 r. kódu. Riziko pre používateľa: žiadne. Riziko pre build: `isIncludeAndroidResources` predĺži unit testy o zlúčenie zdrojov (~30 s), preto sú Robolectric testy za `-Pui`.
- Hotovo, keď: `testFossDebugUnitTest` (bez `-Pui`) je zelený ako dnes, `-Pui` je zelený a nahrané snímky sú skontrolované okom, `lintFossDebug` a `detekt` sú bez nových nálezov.

## 4. Etapy E1–E8

Každá etapa je samostatné vydanie: appka po nej funguje a je jednotnejšia než pred ňou. Pri každej etape sa upravia dymové testy a tabuľka `NavigationMap.kt` z E0, a nahrajú sa nové snímky (diff snímok je súčasťou revízie). Spoločné overenie každej etapy: `./gradlew :app:compileFossDebugKotlin :app:testFossDebugUnitTest`, potom `-Pui` a `-Pui -Pshots.verify`, `:app:lintFossDebug` (UnusedResources, MissingTranslation), `:app:detekt`. Nižšie je len to, čo pribúda navyše.

Kontrolný zoznam rizík (R1–R8), na ktoré sa etapy odvolávajú:
R1 stav aktivity a lenivé načítanie · R2 Späť a „hore“ · R3 vstupy z notifikácií a zo servera (dialóg z PC pri `onResume`) · R4 výber viacerých (CAB pri prepnutí karty) · R5 otočenie a obnova procesu · R6 zamknuté a vylúčené priečinky · R7 intenty z iných appiek (PICK, GET_CONTENT, VIEW, SET_WALLPAPER) · R8 widget a odkazy na ploche.

### E1 – Štyri karty: kostra (L, riziko stredné) → 0.69.0

**Používateľ uvidí:** lištu Fotky · Priečinky · Hľadať · Viac. Domov a Preskúmať zmizli a ich obsah je presunutý 1:1 (tabuľka 1.4, riadky 12–36). Na Priečinkoch pribudne riadok Zbierky. Viac ukazuje stav spracovania hneď aj s detailom po úlohách a spracovanie sa spúšťa až po potvrdení. ⋮ na hlavnej obrazovke je kratšie. Raz sa ukáže pás „Domov a Preskúmať sme rozdelili do kariet“ s tlačidlom Rozumiem.

**Zmeny:**
- `menu/menu_bottom_nav.xml`: `nav_photos`, `nav_folders`, `nav_search`, `nav_more`, titulky Fotky, Priečinky, Hľadať, Viac, vektorové ikony.
- `adapters/MainPagesAdapter.kt`: zoznam pohľadov sa skladá podľa `MainTab.entries`. Konštanty PAGE_* sa odstránia a všetky miesta v MainActivity (r. 320, 420–499, 937, 1150, 1251–1256, 1295, 1351–1357, 1438, 1479–1481) prejdú na `MainTab`.
- Nové `activities/main/MainTabPage.kt`, `PhotosTab.kt`, `SearchTab.kt`, `MoreTab.kt` (kap. 2.2). Logika sa z MainActivity presúva, nepíše sa nanovo.
- `res/layout/page_recent.xml` (karta Fotky): koreň je vertikálny `LinearLayout`, navrchu karta Spomienka (presunutá z `page_home`, `home_memories` → `photos_memory`) s odkazom „Všetky spomienky ›“, pod ňou dnešný SwipeRefresh + FastScroller + `recent_grid` (`app:layoutManager` ostáva).
- `res/layout/page_explore.xml` (karta Hľadať): ostanú karty Ľudia a Miesta, zmiznú Spomienky, Dokumenty, Špeciálne, Podobné a Hľadať čokoľvek. Emoji sa nahradia vektormi (U20). Hack `exploreCardSubtitle()` (r. 666, hľadá text podľa poradia detí) sa nahradí `android:id` podtitulkov.
- `res/layout/activity_main.xml` → `directories_holder`: riadok Zbierky (`HorizontalScrollView` s `Chip` z Material, ktorý už prichádza s commons) pod `directories_switch_searching`, nad `directories_refresh_layout`. Ciele: Obľúbené `itemClicked(FAVORITES)`, Dokumenty `Destinations.docs`, Pohyblivé fotky a panorámy `Destinations.special`, Sféry `itemClicked(Pictures/Sfera)` (ak priečinok existuje), Kôš `openRecycleBin()` (len pri `useRecycleBin`). V režime výberu pre inú appku a pri otvorenom filtri sa riadok skryje.
- `res/layout/page_home.xml` → karta Viac: zmiznú pole, dlaždice, hlavička FolderSort a zoznam priečinkov (`refreshHomeFolders` r. 902–945 sa zmaže, `FolderSort.kt` ostane nepoužitý do E8). Sekcie podľa 1.1:
  - Spracovanie knižnice: `ProgressBar`, súhrn, riadky z `IndexStatus.all()` (rovnaké dáta ako `showIndexDetail` r. 1475), tlačidlá Spustiť a Zastaviť.
  - Podobné a duplikáty (dnešná `home_cleanup`).
  - Sféra.
  - Server pre PC (prepínač + Kopírovať odkaz), Fotoaparát pre PC, Prepojený telefón.
  - Zálohy a Skontrolovať aktualizácie: v E1 otvoria Nastavenia posunuté na príslušný riadok (nové `SettingsActivity.EXTRA_FOCUS_ROW`: po `setupSettingItems` `scrollTo` + krátke zvýraznenie).
  - Čo je nové, Nastavenia, O aplikácii, Viac appiek.
- Nový `helpers/IndexStartFlow.kt`: ConfirmationDialog „Spustiť spracovanie knižnice?“ → `confirmClipDownloadOnMetered` (dnes Settings r. 1502, presunie sa sem) → `IndexingService.start`. Volajú ho Viac, Nastavenia (r. 1414–1430) a karta Podobné bez indexu (TASK_PHASH, r. 815–819). Uvítanie (r. 512) ostáva, je samo potvrdením.
- Nový `helpers/PcServerControl.kt`: vytiahnuté `setupPcServer` logika, `copyServerLink`, `showPcUsbHelp`, `updatePcServerSummary` (Settings r. 1666–1696, 1785–1865). Volajú ho Nastavenia aj Viac. Dlhé podržanie v Nastaveniach sa nahradí tlačidlom „Kopírovať odkaz“ (U7).
- Bodka na `nav_more` počas `IndexingService.liveProgress` (ticker r. 1284–1302 sa prenesie do `MoreTab`, beží len pri resumed).
- `menu/menu_main.xml`: preč `sphere_capture`, `open_recycle_bin`, `settings`, `about`, `more_apps_from_us`. `show_all` → `never`, viditeľné len na Fotkách. `refreshMenuItems` sa riadi `page.prepareMenu()`.
- `MainActivity.setupOptionsMenu` r. 1474–1486: `onSearchOpenListener` na karte ≠ Priečinky → `launchSearchActivity()` bez prepínania kariet. `updateHintText` podľa karty. `searchAllFilesByDefault` sa prestane čítať a riadok v Nastaveniach sa skryje (kľúč ostáva kvôli importu r. 2140, 2285).
- `start_tab`: MainActivity číta `start_tab`. Ak chýba, použije `MainTab.migrateStartPage(start_page)` a zapíše ho. Nastavenia (`setupStartPage` r. 1381–1410) ponúknu 4 karty a zapíšu `start_tab` aj starý `start_page` (spätný prechod na 0.68). Jednorazovo `config.showAll == true` → `start_tab = PHOTOS`, `showAll = false` (OD-5). `showAllMedia()` z Fotiek otvorí MediaActivity s extra `SHOW_ALL` bez `finish()`. Šípku dostane v E2.
- Stav: `onSaveInstanceState` uloží `STATE_TAB`. `setupPages` pri `savedInstanceState != null` nenastavuje úvodnú kartu (R5).
- Reťazce `values/strings.xml`, `values-sk/strings.xml` (a ďalšie jazyky len predvolené anglické).

**Rozsah:** ~1200 riadkov zmien. MainActivity −700, 4 nové triedy ~900, layouty ~300.
**Riziká:**
- R1: karty sa načítavajú lenivo v `onShown`, brzdy (`HOME_CLEANUP_MIN_INTERVAL`, `HOME_MEMORIES_MIN_INTERVAL`, `RECENT_CACHE_MAX_AGE`) sa prenesú bez zmeny.
- R2: `onBackPressedCompat` → `MainTab`; podpriečinky a otvorené hľadanie majú naďalej prednosť.
- R3: dialóg z PC pri `onResume` musí vyskočiť na ľubovoľnej karte (dymový test). Notifikácie sa ešte nemenia.
- R4: `onHidden()` volá `finishActMode()` na mriežke Fotiek aj Priečinkov, inak CAB visí nad inou kartou.
- R5: `recreate` test. MainActivity má v manifeste len `configChanges="orientation"`, takže sa pri otočení vytvára nanovo.
- R6: karta Spomienka používa `Memories.build` (Visibility r. 164). Zbierky ukazujú počty len z cache a z dát filtrovaných cez Visibility, inak bez čísla. Pozor na `countGeotagged()` na karte Miesta, ktorý počíta aj zamknuté. V E1 sa počet neukáže, v E4 príde cez Visibility.
- R7: `mIsThirdPartyIntent` musí naďalej skryť lištu a Zbierky a nenaviazať karty (test 5).
- R8: bez zmeny.
**Overenie navyše:** unit `MainTabTest` (migrácia aj spätný zápis), `IndexStartFlow` (čistá časť: rozhodnutie potvrdiť alebo stiahnuť CLIP alebo spustiť), dymové testy 1–7 pre nové poradie, test, že ťuk na Spustiť vo Viac **nespustí** službu bez potvrdenia (`shadowOf(app).nextStartedService == null` pred OK).
**Na telefóne (po vydaní):** dĺžka popisov v lište na Xiaomi 15 a POCO F8, bodka počas spracovania, tmavý režim, PICK z WhatsAppu.

### E2 – Rovnaké gestá a slová (M, riziko nízke až stredné) → 0.69.0 spolu s E1, alebo skôr

Nezávisí od E1. Súbory sa prekrývajú len v reťazcoch a v SettingsActivity (iné funkcie), takže sa dá robiť súbežne.
**Používateľ uvidí:** mazanie je všade rovnaké (Kôš + jedno potvrdenie, aj pri priečinkoch a v hľadaní). Šípka späť sedí. Názvy sú jednotné. Sféra a Prepojený telefón majú dialógy ako zvyšok appky.
**Zmeny:**
- Nový `helpers/DeletePolicy.kt`: čistá funkcia `decide(useRecycleBin, inRecycleBin, isFavoritesVirtual, isFolder) → TO_BIN | PERMANENT` a kľúč textu.
- `adapters/MediaAdapter.kt` r. 549–596 a `activities/ViewPagerActivity.kt` r. 1278–1315: `DeleteWithRememberDialog` → `ConfirmationDialog` (text s počtom a veľkosťou ostáva). Heslo pri mazaní (`isDeletePasswordProtectionOn`) ostáva ako prvý krok. `tempSkipDeleteConfirmation` a `tempSkipRecycleBin` sa už nenastavujú (polia v Config ostávajú).
- `adapters/DirectoryAdapter.kt` r. 650–694: odstrániť vetvu `skipDeleteConfirmation -> deleteFolders()` (r. 657). `dialogs/ConfirmDeleteFolderDialog.kt` dostane presný text („Fotky a videá z „X“ (N) pôjdu do Koša. Prázdny priečinok sa potom zmaže.“). Pri vypnutom Koši text povie „natrvalo“.
- `activities/SearchActivity.kt` `tryDeleteFiles`: vždy cez Kôš a potvrdenie (do E3).
- `SettingsActivity`: skryť `settings_skip_delete_confirmation_holder` (kľúč ostáva v exporte a importe, r. 2101 a 2247). „Vyčistiť cache“ (r. 1924) dostane ConfirmationDialog.
- Späť (U18): `MediaActivity` šípka aj pri SHOW_ALL (r. 516–522). `switchToFolderView()` r. 658 → `finish()`. `onDestroy` r. 305 nesmie pri otvorení z Fotiek zničiť `GalleryDatabase`, ktorú MainActivity ďalej používa, preto podmienka na `config.showAll` ostane len pre starý trvalý režim. `AndroidManifest.xml`: parent `MapActivity` a `PhotoGridActivity` → `.activities.MainActivity`. `SearchActivity.onNavigateBackClickListener` → vždy `finish()`.
- Dialógy (U9): `sphere/SphereCaptureActivity.kt` 5× `AlertDialog.Builder` → `getAlertDialogBuilder` + `setupDialogStuff`, X → šípka (pri rozbehnutom snímaní ConfirmationDialog). Rovnako `family/PairingActivity.kt` (`showFamily*Dialog`) a `safety/DataSafetyUi.kt`. „Ručná adresa (ladenie)“ len v `BuildConfig.DEBUG` (U19).
- Texty (U15, U21): `values/strings.xml` a `values-sk/strings.xml` podľa slovníka (kap. 1.2). „Filter media“ → „Druh dokumentu“, „Druh fotky“, „Osoby na mape“. Upstream slovenčina na tykanie, „Galéria+“ namiesto „Fossify Galéria“. Lišta „Späť“ v porovnávači 10 s.
- MediaActivity ⋮: pribudne „Dočasne zobraziť vylúčené“ (U13).
- Statické testy z E0 (`DialogPatternTest`, `DeletePatternTest`, `StringsSlovakTest`): zoznamy výnimiek sa vyprázdnia.

**Rozsah:** ~500 riadkov, väčšinou texty.
**Riziká:**
- Zmena zvyku: kto mal „Preskočiť potvrdenie“, má o jedno ťuknutie viac.
- R2: šípka v SHOW_ALL a `finish()`.
- R6: zamknutý priečinok pri mazaní stále pýta heslo cez `handleLockedFolderOpening`.
- Mazanie Obľúbených (virtuálny priečinok) a Koša (Vyprázdniť) musí ostať správne. Pokryje to `DeletePolicyTest`.
**Overenie navyše:** `DeletePolicyTest` (všetky kombinácie), Robolectric `DeleteDialogTest`: CAB Zmazať v MediaActivity aj v hľadaní ukáže `ConfirmationDialog` (nie `DeleteWithRememberDialog`), snímky dialógov.
**Na telefóne:** zmazanie a obnova fotky, priečinka s Košom aj bez neho, zamknutý priečinok.

### E3 – Jedna mriežka zoznamu a spoločné výberové menu (L, riziko stredné) → 0.69.1

**Používateľ uvidí:** Dokumenty, Pohyblivé fotky a panorámy, Spomienka, klaster z Miest aj výsledky hľadania vyzerajú a ovládajú sa rovnako: titulok s názvom, počet v podtitulku, podržanie = výber s rovnakým menu (navyše Poslať do prepojeného telefónu a Vytvoriť odkaz), mazanie do Koša. Všetky zoznamy majú jeden počet stĺpcov.
**Zmeny:**
- Nový `views/PhotoGridController.kt` a layout `res/layout/view_photo_grid.xml` (zovšeobecnený obsah `activity_docs.xml`: FastScroller + `MyRecyclerView` s `app:layoutManager` + prázdny stav). Prázdny stav rozlišuje tri situácie: nič tu nie je / ešte sa spracúva (X %) / spracovanie neprebehlo + tlačidlo cez `IndexStartFlow`. Kontrolér zapojí `PhotoPathsAdapter`, `GridZoom`, `PathTransfer.forViewer`.
- Nová `activities/CollectionActivity.kt` + `activity_collection.xml` (MaterialToolbar so šípkou + include). Zdroj je `sealed class CollectionSource { Docs(kind?), Special(kind?), Memory(id), Paths(title) }`. Logika skenu a filtra sa presunie z `DocsActivity` (192 r.), `SpecialActivity` (248 r.) a `PhotoGridActivity` (122 r.) do tried `collection/DocsSource.kt`, `SpecialSource.kt`, `MemorySource.kt`, `PathsSource.kt`. Sken Špeciálnych beží len kým je obrazovka otvorená (ako dnes). Veľké zoznamy idú cez `PathTransfer.forGrid` a stavový súbor (dnes PhotoGrid r. 71–120).
- `DocsActivity`, `SpecialActivity`, `PhotoGridActivity`: telo nahradí `startActivity(CollectionActivity…)` + `finish()` (jedno vydanie kvôli prípadným odkazom). `Destinations` ukazuje rovno na CollectionActivity.
- `MemoriesActivity` r. 69–70 a `MapActivity` (klaster) → `CollectionActivity(Memory/Paths)` s názvom spomienky a s „Miesta · N fotiek“.
- `menu/cab_photo_paths.xml` + `PhotoPathsAdapter.actionItemPressed`: `cab_send_family` (rovnaké volanie ako `MediaAdapter`), `cab_create_shortcut`. Poradie a `showAsAction` sa zladia s `cab_media`.
- `SearchActivity`: `MediaAdapter` → `PhotoGridController`. Zoskupovanie podľa dátumu z `MediaFetcher.groupMedia` sa stratí, pozri OD-9.
- Fotky (`PhotosTab`) a `PersonActivity` (celé fotky) prejdú na `PhotoGridController`.
- Jeden kľúč stĺpcov `photo_list_columns` (prefs `galeria_faces`) s jednorazovou migráciou z `recent_columns`, `docs_columns`, `special_columns`, `grid_columns`, `search_columns` (najčastejšia hodnota). `mediaColumnCnt` priečinkov ostáva samostatný.
**Rozsah:** ~900 riadkov (nové ~600, zmazané ~400).
**Riziká:**
- R1/R5: obnova stavu CollectionActivity po otočení a po zabití procesu. Zoznam ciest musí ísť cez stavový súbor, nie Bundle (`TransactionTooLargeException` pri ~4800 fotkách klastra).
- R2: šípka vedie späť na Fotky alebo Mapu.
- R4: drag-select a CAB v novej mriežke.
- R6: každý zdroj volá `Visibility.filterPaths` pri zobrazení (dnes Docs r. 95, Special r. 159, Memories r. 164, Map r. 200). Jednotne to vynúti kontrolér.
- R8: odkazy na ploche na Docs, Special a PhotoGrid nie sú (overí test 9 z E0).
**Overenie navyše:** `CollectionSourceTest` (filter a poradie nad falošnými dátami s falošným `Visibility`), `ColumnsMigrationTest`, `MenuHandlersTest` pre nové ID, Robolectric: každý zdroj otvorí CollectionActivity so správnym titulkom a `recreate()` zachová zoznam.
**Na telefóne:** Poslať do prepojeného telefónu z Dokumentov (POCO F8), klaster s tisíckami fotiek.

### E4 – Jedno hľadanie s čipmi a obsah karty Hľadať (L, riziko stredné) → 0.70.0

**Používateľ uvidí:** v Hľadaní je rad čipov Všetko · Osoby · Text · Predmet · Dátum · QR. Hľadanie osôb je to isté hľadanie (žiadna druhá obrazovka). Na karte Hľadať je riadok tvárí najčastejších osôb, „Označiť tváre (N)“, karta Miesta s počtom a tie isté čipy ako skratky.
**Zmeny:**
- Nový `helpers/SearchFilters.kt` (čistý): režim, osoby (A/ALEBO), dátum od–do, len QR, vynútiť predmet (CLIP). Mená len cez `SearchTerms.nameMatches`, takže PeopleSearch (podreťazec, r. 281) a SmartSearch dajú rovnaký výsledok.
- `SearchActivity` + `activity_search.xml`: `ChipGroup` pod lištou, extra `EXTRA_MODE`, `EXTRA_PERSON_IDS`. Dátum cez dialóg appky (dva `RadioGroupDialog` mesiac a rok alebo vlastný dialóg cez `getAlertDialogBuilder`), nie `DatePickerDialog`. ⋮ Zobraziť na mape (`PathTransfer.forMap`, dnes PeopleSearch r. 133–135). `helpers/SmartSearch.kt` dostane voľbu vynútiť CLIP pre čip Predmet.
- `PeopleSearchActivity` → presmerovanie na `SearchActivity(EXTRA_MODE=PEOPLE)` + `finish()`. `menu_people.xml`: `search_people` vedie do Hľadania, `show_map` zmizne (Miesta sú na karte Hľadať).
- `SearchTab` (`page_explore.xml`): riadok Ľudia (`RecyclerView` vodorovne s `app:layoutManager`, 8 osôb podľa počtu tvárí, výrez tváre len z fotky, ktorá prejde `Visibility`; osoba bez viditeľnej fotky sa neukáže), „Označiť tváre (N)“ (počet neoznačených tvárí na viditeľných fotkách, s brzdou), Miesta s počtom cez `Visibility`, čipy → `SearchActivity(EXTRA_MODE)`.
- DocsSource: pole hľadania v Dokumentoch zmizne a nahradí ho riadok „Hľadať text v Hľadaní ›“ (`SearchActivity(TEXT)`).
**Rozsah:** ~900 riadkov.
**Riziká:**
- R6 (najvyššie v celom pláne): riadok tvárí je nové miesto, kde môže presiaknuť zamknutá fotka. Výber top osôb musí byť čistá funkcia s testom.
- Výkon: čítanie databázy tvárí len na čítanie a s brzdou. **people.db a faces.db sa nemenia.**
- R2: Hľadanie sa zavrie jednou šípkou.
- R1: generácia hľadania (SearchActivity `mSearchGeneration`) ostáva.
**Overenie navyše:** `SearchFiltersTest` (A/ALEBO, dátum, QR, „Jana/Janou/Ján“, diakritika), `TopPeopleTest` (zamknutá alebo vylúčená fotka nikdy nie je výrez, osoba bez viditeľnej fotky vypadne), Robolectric: ikona Hľadať osoby v Ľuďoch otvorí `SearchActivity` s režimom PEOPLE, čip na karte Hľadať odovzdá režim. Grep: `PeopleSearchActivity::class` sa používa len v manifeste.
**Na telefóne:** porovnať výsledky starého a nového hľadania osôb na Lukášovej knižnici, rýchlosť čipu Predmet.

### E5 – Viac naplno, Nastavenia len voľby, notifikácie (M/L, riziko stredné) → 0.70.1

**Používateľ uvidí:**
- Vo Viac sa všetko robí priamo: zálohy, obnova, Import z Picasa, aktualizácia, Pokročilé (11 spúšťačov) ako podzoznam Spracovania knižnice.
- Nastavenia sú kratšie a majú len voľby. Hľadanie v Nastaveniach pri slovách „server“, „záloha“ a podobne ukáže „Je to v karte Viac ›“.
- Ťuk na notifikáciu Spracovania alebo Servera pre PC otvorí kartu Viac.
**Zmeny:**
- Nový `helpers/PeopleBackupActions.kt`: launchery `CreateDocument`/`OpenDocument` (dnes Settings r. 1740–1783) sa zaregistrujú v MainActivity a odovzdajú `MoreTab`. `safety/AutoBackupSettings` ostane v Nastaveniach (voľba intervalu) a obnova ide do Viac.
- Nový `helpers/UpdateActions.kt` z `setupCheckForUpdates` (r. 835–880).
- Pokročilé: nový `activities/ProcessingToolsActivity.kt` alebo rozbaľovací blok vo Viac (OD-10) so spúšťačmi z `advancedHolders()` (r. 1523). Každý spúšťač má tlačidlo Spustiť/Zastaviť s potvrdením (U22). Voľby (Automatické OCR, presnosť tvárí, CLIP ML) ostanú v Nastaveniach.
- `activity_settings.xml` a `SettingsActivity`: odstrániť riadky funkcií (index_overview, adv_toggle a 11 spúšťačov, pc_server, pc_camera, pc_server_battery, family_pairing, people_backup, people_restore, auto_restore, check_updates, changelog, picasa_import) a ich `setup*`. Nový riadok „Spracovanie, zálohy a Server pre PC sú v karte Viac ›“ (`Destinations.mainTab(MORE)`). `filterSettings` (r. 909) pri zhode so zoznamom kľúčových slov ukáže tento riadok. **Export a import nastavení (r. 2051–2300) sa nemení**, kľúče ostávajú.
- `MainActivity.onNewIntent` + `EXTRA_TAB`. `IndexingService.openAppIntent()` (r. 692) a `HttpSyncService` (nový `setContentIntent`) → MainActivity(MORE). „Zastaviť“ v notifikáciách sa rozlíši na „Zastaviť spracovanie“ a „Zastaviť server“ (U17). Parent `PairingActivity` → MainActivity.
- Uvítanie (`maybeShowIntro` r. 506) v texte spomenie kartu Viac.
**Rozsah:** ~700 riadkov (Settings −500, Viac +400, pomocníci +250).
**Riziká:**
- R3: notifikácia pri bežiacej MainActivity (`onNewIntent`) aj po zabití procesu (`onCreate` + `EXTRA_TAB`), pri PICK nikdy nie (PICK beží v inej úlohe).
- R1: `registerForActivityResult` v MainActivity musí byť pred `onStart`.
- R5: výsledok SAF výberu po zabití procesu.
- Zmena zvyku: kto hľadá v Nastaveniach, dostane odkaz.
**Overenie navyše:** `SettingsSectionsTest` (statický: parsuje `activity_settings.xml` a v Nastaveniach nie je žiadny riadok zo zoznamu funkcií, každý odstránený `settings_*_holder` má náhradu vo `page_home.xml`), Robolectric: intent s `EXTRA_TAB=more` → karta Viac v `onCreate` aj `onNewIntent`, `HttpSyncService` notifikácia má content intent.
**Na telefóne:** záloha a obnova osôb cez SAF, ťuk na notifikácie, aktualizácia.

### E6 – Fotky naplno (S/M, riziko nízke) → 0.70.1 alebo 0.70.2

**Používateľ uvidí:** na Fotkách je vodorovný pás Spomienok (ťuk → spomienka s názvom). Na konci mriežky je „Staršie fotky ›“, keď sa dosiahne strop. ⋮ obsahuje Zobraziť obsah všetkých priečinkov.
**Zmeny:**
- `page_recent.xml` → `CoordinatorLayout` + `AppBarLayout` s pásom (`RecyclerView` vodorovne, `MemoriesAdapter`, `app:layoutManager` v XML, `scrollFlags=scroll|enterAlways`), aby pás odchádzal so zvitkom. Nepoužiť `ConcatAdapter`: `PhotoPathsAdapter` (MyRecyclerViewAdapter) počíta výber podľa pozície.
- Pätička „Staršie fotky ›“ ako pohľad pod mriežkou viditeľný pri `list.size == 3000` (MainActivity r. 1127), alebo položka v ⋮ (OD-5).
- Posledné filtrujú vlastným kódom (r. 1103–1131). Prejdú na `Visibility.filterPaths`, aby bolo jedno pravidlo (R6).
**Rozsah:** ~250 riadkov.
**Riziká:** R4 (výber v mriežke pod pásom), R1 (Memories.build drží cache 30 minút), výkon pri 50 tis. fotiek.
**Overenie navyše:** `RecentFilterTest` (zamknuté, vylúčené, .nomedia a strop) nad čistou funkciou, snímky karty Fotky.

### E7 – Jeden tok práce s tvárami (M, riziko nízke až stredné) → 0.71.0

**Používateľ uvidí:**
- Všade jedno „Priradiť k osobe“, jedno „Toto nie je <meno>“, Ignorovať aj na karte osoby.
- Výber osoby rovno priradí a ukáže lištu Späť (10 s).
- Namiesto pásu Potvrď a ikony Návrhy je jedno „Potvrdiť tváre osoby“.
- Rovnaké tlačidlá v Označiť tváre, v Info paneli prehliadača aj v DecideFaces.
**Zmeny:**
- `PersonActivity.kt` (pás Potvrď, ikona Návrhy, CAB), `FaceTaggingActivity.kt` (MODE_SUGGESTIONS sa stane režimom Potvrdiť), `PeopleActivity.kt`, `dialogs/DecideFacesDialog.kt`.
- Nový `dialogs/PersonNameDialog.kt` (3 kópie `promptName` → 1, `getAlertDialogBuilder`). `menu/cab_person_faces.xml`, `menu/menu_tagging.xml`, reťazce.
- Ručné zoznamy `MyTextView` v Ľuďoch sa nahradia `RadioGroupDialog`.
- **Žiadna zmena schémy people.db ani faces.db.** Ak by zjednotenie „Ignorovať“ potrebovalo nový stĺpec, ide to do samostatnej úlohy s Room migráciou a exportovanou schémou (`app/schemas`, CI `room-schemas.yml`).
**Rozsah:** ~500 riadkov.
**Riziká:**
- Logika priradenia sa nesmie zmeniť, len vstupy a texty. Platí to aj pre op-log rodinného prepojenia (`FamilyHandlers`): priradenie musí ísť cez tie isté funkcie ako dnes.
- R4: ťuk v Označiť tváre = výber (dnes), na karte osoby = otvoriť fotku. Zjednotiť na „podržanie = výber“ (OD-11).
**Overenie navyše:** existujúce testy `test/faces` a `test/family` (MergeUndo, OpApplier, FaceMatch) zelené, Robolectric: CAB na karte osoby obsahuje Priradiť, Toto nie je a Ignorovať.

### E8 – Upratanie a prehliadač (S/M, riziko nízke) → 0.71.x

**Zmeny:**
- Zmazať presmerovania `DocsActivity`, `SpecialActivity`, `PhotoGridActivity`, `PeopleSearchActivity` (kód, manifest, `activity_docs.xml`, `activity_photo_grid.xml`, `activity_people_search.xml`, `menu_docs.xml`, `menu_people_search.xml`), `FolderSort.kt`, mŕtvy `menu_included_folders.xml` (U19). Premenovať `page_home/page_explore/page_recent` → `page_more/page_search/page_photos` (binding názvy). Nečítané kľúče prefs (`docs_columns`…) ostanú v súbore bez vplyvu.
- Prehliadač (U12, U14): pevné poradie `ifRoom` v `menu_viewpager.xml`, ikona „Text“ (Live Text), „Zobraziť na mape“ → `MapActivity` s extra polohy, systémová mapa ako „Otvoriť v inej mape“.
**Riziká:** R8 (odkazy na ploche na zmazané triedy nie sú, test 9). Spätný prechod na staršiu verziu nevadí, prefs sú zachované.
**Overenie navyše:** `lintFossDebug` bez UnusedResources pre zmazané súbory, `ManifestTargetsTest`.

## 5. Poradie, závislosti a súbeh

```
E0 ──► E1 ──► E3 ──► E4 ──► E5 ──► E8
  └──► E2 ─┘      └──► E6        E7 (kedykoľvek po E2; E7 ⟂ E1–E6)
```
- **E0 je podmienkou všetkého.** Bez dymových testov a tabuľky `NavigationMap` nevieme na JVM dokázať, že sa nič nestratilo.
- **E1 a E2 môžu bežať súbežne** (dvaja programátori). E1 mení MainActivity, layouty hlavnej obrazovky a SettingsActivity (štart, spracovanie, server). E2 mení adaptéry mazania, ViewPager, MediaActivity, Sphere, Pairing a texty. Spoločné sú len `strings.xml` a SettingsActivity (iné funkcie), takže stačí zlúčiť v poradí E2 → E1.
- **E3 pred E4:** Hľadanie s čipmi stojí na jednej mriežke. **E4 pred E5:** E5 odstráni z Nastavení posledné duplicity až vtedy, keď má Viac všetky funkcie.
- **Prínos pre Lukáša v čase:**
  - 0.69.0 (E1 + E2): štyri karty bez duplicít, jedno mazanie, stav spracovania na jedno ťuknutie.
  - 0.69.1 (E3): všetky zoznamy fotiek rovnaké.
  - 0.70.0 (E4): jedno hľadanie a tváre na karte Hľadať.
  - 0.70.1 (E5, E6): Nastavenia len voľby, notifikácie vedú na miesto, Spomienky na Fotkách.
  - 0.71 (E7, E8): tváre a upratanie.
- **Kolízie s bežiacimi líniami opráv:** plán sa začne až po ich zlúčení do `rel-0.68`. Pred E0 treba prejsť diff línií v MainActivity (`setupPages`, `onResume`, `setupOptionsMenu`), SettingsActivity (Galéria+ sekcia), SearchActivity, MediaActivity (`onDestroy`, menu) a ViewPagerActivity (mazanie) a aktualizovať čísla riadkov v tomto pláne. E0 mení `app/build.gradle.kts` (len `testOptions` a `testImplementation`), čo treba ohlásiť ostatným agentom, ktorí stavajú.
- **Dočasná duplicita:** medzi E1 a E5 sú Server pre PC, Prepojiť telefón a Spracovanie aj v Nastaveniach, aj vo Viac (zámer: náhrada skôr, než zmizne originál). Vo Viac sú hlavné, v Nastaveniach ostávajú bez zmeny. Okno je jedno až dve vydania.

## 6. Otvorené rozhodnutia pre vedúceho

| # | Otázka | Možnosti | Odporúčanie |
|---|---|---|---|
| OD-1 | Technika kariet | (a) Fragmenty, (b) 4 aktivity, (c) pohľady v `MyViewPager` + radiče kariet | **(c)**, kap. 2. Najmenší zásah, zachová výber pre inú appku a Späť, súlad s commons |
| OD-2 | Kam presmerovať uloženú úvodnú stránku Domov (0) | Hľadať / Viac / Priečinky | **Hľadať.** Domov bol rozcestník (Ľudia, Miesta, hľadanie). Viac sú nástroje |
| OD-3 | Horná lišta na kartách Fotky, Hľadať a Viac | (a) pole otvorí Hľadanie, (b) skryť pole a ukázať titulok (zásah do `MySearchMenu.binding`) | **(a)** jedno pravidlo: „pole hore hľadá“. Na Priečinkoch filtruje s odkazom na celé hľadanie. Bez úprav commons |
| OD-4 | Hľadanie vložené priamo do karty Hľadať (bez prechodu do SearchActivity) | teraz / neskôr | **Neskôr** (po E4, ako výmena `SearchTab` za Fragment). Teraz je to o jeden prechod obrazovky viac, ale bez rizika v MainActivity |
| OD-5 | Trvalý režim „Zobraziť obsah všetkých priečinkov“ (`config.showAll`) | ponechať / zmeniť na `start_tab = PHOTOS` | **Zmeniť jednorazovo na Fotky.** MediaActivity(SHOW_ALL) ostane dostupná z ⋮ Fotiek (zoskupenie po dňoch) |
| OD-6 | Nastavenia a O aplikácii v ⋮ priečinka a v prehliadači | ponechať / len vo Viac | **Ponechať** v prehliadači (ladenie zobrazenia počas prezerania). Z ⋮ priečinka odstrániť, je to o jedno Späť od Viac |
| OD-7 | Export a import nastavení a obľúbených | Nastavenia → Migrácia / Viac → Zálohy | **Ponechať v Nastaveniach.** Ide o nastavenia, nie údaje knižnice. Vo Viac → Zálohy dať len odkaz |
| OD-8 | Referenčné snímky v gite | commitovať PNG / generovať len v CI ako artefakt | **Commitovať** (~3 MB), aby bol diff snímok súčasťou revízie. Porovnanie len informatívne, nie brána |
| OD-9 | Hľadanie po prechode na `PhotoPathsAdapter` stratí hlavičky po dňoch | prijať / doplniť hlavičky dátumu | **Prijať v E3**, hlavičky doplniť neskôr, ak bude chýbať. Výsledky sú zoradené podľa dátumu |
| OD-10 | „Pokročilé“ (11 spúšťačov) | rozbaľovací blok vo Viac / samostatná obrazovka | **Samostatná obrazovka** „Spracovanie knižnice“ (stav + spúšťače), aby Viac neprerástla do druhých Nastavení (slabina B č. 2) |
| OD-11 | Ťuk na tvár v Označiť tváre (dnes = výber) | ponechať / podržanie = výber, ťuk = fotka | **Podržanie = výber** podľa železného pravidla, ťuk na tvár v režime výberu pridá alebo odoberie |
| OD-12 | Vypnutý Kôš (upstream voľba) | ponechať možnosť mazať natrvalo / Kôš vždy zapnutý | **Ponechať**, ale vždy s potvrdením so slovom „natrvalo“ (pravidlo „Kôš + potvrdenie“ platí, kým je Kôš zapnutý) |
| OD-13 | Názov zbierky pre `SpecialActivity` | „Pohyblivé fotky a panorámy“ / dve zbierky | **Jedna zbierka** „Pohyblivé fotky a panorámy“ s filtrom (HDR, RAW sú vo filtri). Sféry sú samostatná zbierka (priečinok `Pictures/Sfera`) |
| OD-14 | Strop 3000 na Fotkách | ponechať + „Staršie fotky ›“ / stránkovanie | **Ponechať** v tomto pláne. Stránkovanie MediaStore je samostatná úloha (výkon) |
