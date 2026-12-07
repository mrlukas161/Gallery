# Koncept „Minimálny zásah“: zjednotiť vzory a skrátiť cesty bez prestavby navigácie

Galéria+ 0.68.0 (vetva rel-0.68). Podklad: `mapa.md` a overenie v kóde (len čítanie, v repozitári nič nezmenené).

## Princíp

Kostra ostáva: spodná lišta so štyrmi stránkami (Domov, Priečinky, Posledné, Preskúmať), tie isté aktivity a tie isté databázy. Meníme len tri veci:

1. **Rovnaké veci vyzerajú a správajú sa rovnako.** Jedna šablóna obrazovky so zoznamom fotiek, jedno výberové menu, jeden spôsob mazania (Kôš + ConfirmationDialog), jedna lupa.
2. **Kratšie cesty k funkciám, ktoré človek hľadá.** Funkcia je tam, kde ju človek čaká: Sféra pri Fotoaparáte, záloha osôb pri Ľuďoch, Server pre PC v Nástrojoch a v skratke ikony appky.
3. **Nastavenia obsahujú len voľby.** Funkcie (spustiť, zálohovať, spárovať, aktualizovať) idú do sekcie **Nástroje**. Technicky ostáva jedna aktivita `SettingsActivity`, nová je len úvodná stránka so sekciami.

Pravidlo pre každú etapu: nič, na čo je Lukáš zvyknutý, nezmizne bez náhrady na tom istom alebo kratšom mieste. Žiadna zmena schémy databáz. Nové kľúče nastavení si pri prvom čítaní prevezmú hodnotu zo starého kľúča.

## Korekcie mapy (overené v kóde)

- **Zmazanie priečinka nie je vždy trvalé.** `MainActivity.deleteFolders()` (r. 1739–1806) pri zapnutom Koši presúva fotky a videá z priečinka do Koša cez `movePathsInRecycleBin`. Trvalé je len pri vypnutom Koši alebo pri `tempSkipRecycleBin`. Prázdny priečinok sa potom zmaže, ak je zapnuté „Zmazať prázdne priečinky“. Problémom je text dialógu `ConfirmDeleteFolderDialog`, ktorý to nehovorí zrozumiteľne, a vynechanie potvrdenia cez `skipDeleteConfirmation` (DirectoryAdapter r. 657).
- **Lupa v hlavnej lište už má režim „hľadať všade“.** Nastavenie `searchAllFilesByDefault` (Config r. 616, Nastavenia „Hľadať vo všetkých súboroch“) pri otvorení lupy spustí SearchActivity (MainActivity r. 1483). Predvolene je vypnuté. Na tom stavia etapa E4.
- **Zmenšenie v cab_photo_paths chýba zámerne.** Podľa komentára v `PhotoPathsAdapter.kt` (r. 63–65) nevratne prepíše originál a zneplatní rámčeky tvárí a OCR. Zjednotenie menu ho preto nepridá.
- **V tomto kontajneri nie je Android SDK** (`ANDROID_HOME` prázdne, úloha #1 „Lokálna kompilácia“ je otvorená). „Overiteľné tu“ preto znamená: hneď statická kontrola (xmllint, kontrola, či id v menu, layoutoch a kóde sedia, či existujú všetky reťazce) a po sprevádzkovaní SDK `./gradlew :app:compileFossDebugKotlin`, `testFossDebugUnitTest` a `lint`. Existujúce unit testy sú čisté JVM testy bez Robolectricu, takže testovať sa dá len logika vytiahnutá do pomocných tried.

## Etapy

Každá etapa je samostatné vydanie (0.68.x alebo 0.69.x). Poradie je podľa pomeru prínosu k riziku. E0 ide do 0.68.0 ešte pred vydaním.

### E0 – Zvuk spúšte rešpektuje tichý režim (U1, Lukášova sťažnosť) — S, riziko nízke

- **Čo sa zmení:** nový `helpers/ShutterSound.kt` s čistou funkciou `shouldPlay(ringerMode, mustPlayShutterSound, userPref)`. Zvuk zahrá len v normálnom režime zvonenia, keď je zapnutý prepínač, alebo vždy, keď to vyžaduje systém (`MediaActionSound.mustPlayShutterSound()`, API 33+). `SphereCaptureActivity.feedback()` (r. 564–571) pri zachytení bodu len zavibruje, cvak ostane pre ručnú spúšť a „Hotovo“. `PcCameraActivity.onShutter()` (r. 384–388) použije ten istý helper. V Nastaveniach pribudne prepínač **„Zvuk spúšte“** (predvolene zapnutý, aj tak sa riadi tichým režimom).
- **Súbory:** `sphere/SphereCaptureActivity.kt`, `pccamera/PcCameraActivity.kt`, nový `helpers/ShutterSound.kt`, `helpers/Config.kt` (1 kľúč), `res/layout/activity_settings.xml` (1 riadok), `SettingsActivity.kt` (setup + export a import nastavení), `strings.xml`.
- **Overiteľné tu:** unit test `ShutterSoundTest` (všetky kombinácie normal/vibrate/silent × mustPlay × prepínač), kompilácia, xmllint layoutu.
- **Až na telefóne:** Xiaomi 15 a POCO F8 v tichom aj vibračnom režime pri Sfére (desiatky bodov) a pri fotení z PC. Overiť aj to, či CameraX `takePicture` sám nevydá zvuk.

### E1 – Jednotné názvy, titulky a šípka späť (U8 čiastočne, U15 čiastočne, U18, U19, U21) — S, riziko nízke

- **Čo sa zmení:**
  - Jeden slovník: „Podobné a duplikáty“ (karta Domova a karta Preskúmať; „Na upratanie“ zostane len ako podtitulok s počtom). „Miesta“ všade, aj keď je zapnutý filter: titulok Mapy už nebude „Mapa (výber)“ ani „Galéria+“, filter pôjde do podtitulku. „Špeciálne fotky“ sa premenujú na „Pohyblivé fotky a panorámy“ (názov treba odsúhlasiť). „Filter media“ nahradia konkrétne texty („Druh dokumentu“, „Druh fotky“, „Osoby na mape“). „Prepojený telefón“ všade namiesto striedania prepojiť/spárovať/synchronizovať.
  - MediaActivity v režime „Zobraziť obsah všetkých priečinkov“ dostane šípku späť a prestane zatvárať MainActivity. „Prepnúť na zobrazenie priečinkov“ urobí `finish()` namiesto otvorenia novej MainActivity.
  - Manifest: `MapActivity` a `PhotoGridActivity` dostanú ako nadradenú `MainActivity` (dnes PeopleActivity a MapActivity). Šípka v lište zavolá `finish()`, takže sa vráti tam, odkiaľ si prišiel.
  - SearchActivity: šípka zavrie hľadanie na prvé ťuknutie.
  - Zmaže sa mŕtvy `menu_included_folders.xml`. „Ručná adresa (ladenie)“ v Prepojenom telefóne sa ukáže len v ladiacom zostavení.
  - Slovenský preklad upstream textov prejde na tykanie a „Galéria+“ namiesto „Fossify Galéria“ (`values-sk/strings.xml`, len texty).
- **Súbory:** `AndroidManifest.xml`, `MediaActivity.kt`, `MainActivity.kt` (show_all), `MapActivity.kt`, `SearchActivity.kt`, `family/PairingActivity.kt`, `res/values*/strings*.xml`, `res/menu/menu_docs.xml`, `res/menu/menu_map.xml`.
- **Overiteľné tu:** kompilácia, lint (chýbajúce preklady, nepoužívané zdroje), grep, že sa „Fossify Galéria“, „Filter media“ a „Mapa (výber)“ už v appke nezobrazujú.
- **Až na telefóne:** správanie tlačidla späť v reťazcoch Domov → Miesta → klaster a Domov → Spomienky → karta.

### E2 – Jedna šablóna obrazovky so zoznamom fotiek (U4, U7 čiastočne, U8, U16) — M, riziko stredné

- **Čo sa zmení:**
  - Nová abstraktná `activities/PhotoListActivity` s layoutom `activity_photo_list.xml` (zovšeobecnený `activity_docs.xml`). Obsahuje MaterialToolbar so šípkou, titulok a podtitulok „N fotiek“, voliteľnú ikonu filtra, `PhotoPathsAdapter` s cab_photo_paths, jednotný prázdny stav a pinch zoom. Prázdny stav rozlišuje tri situácie: „Nič tu nie je“, „Knižnica sa ešte spracúva (X %)“ a „Spracovanie ešte neprebehlo“ s tlačidlom „Spustiť spracovanie knižnice“, ktoré sa najprv opýta cez ConfirmationDialog.
  - Na šablónu prejdú `DocsActivity`, `SpecialActivity` a `PhotoGridActivity` (Spomienky aj Miesta). Ostanú ako tenké podtriedy, ktoré dodajú zdroj ciest, titulok a filter. Posledné a Celé fotky na Karte osoby prevezmú rovnaký prázdny stav a rovnaké CAB.
  - **cab_photo_paths sa zladí s cab_media:** rovnaké poradie, rovnaké `showAsAction` a navyše „Poslať do prepojeného telefónu“ a „Vytvoriť odkaz“. Zmenšenie zámerne chýba (viď korekcie) a CAB to vysvetlí v Info. Ak nie je spárovaný telefón, akcia „Poslať do prepojeného telefónu“ ponúkne rovno párovanie.
  - **Jeden počet stĺpcov pre všetky zoznamy fotiek** (`photo_list_columns`). Pri prvom čítaní prevezme hodnotu zo starých kľúčov `docs_columns`, `special_columns`, `grid_columns` a `recent_columns` (najčastejšiu hodnotu). Mriežka priečinka (`mediaColumnCnt`) zostane samostatná, lebo je upstream a stĺpce sa tam nastavujú pre každý priečinok zvlášť.
  - Spomienky: titulok mriežky bude názov spomienky (napr. „Pred rokom · Tatry“), nie „Fotiek: N“. Dlhé podržanie v mriežke Spomienok a Miest zapne výber (dnes nerobí nič).
- **Súbory:** nové `activities/PhotoListActivity.kt` a `res/layout/activity_photo_list.xml`, `DocsActivity.kt`, `SpecialActivity.kt`, `PhotoGridActivity.kt`, `PersonActivity.kt` (prázdny stav), `MainActivity.kt` (Posledné, prázdny stav), `adapters/PhotoPathsAdapter.kt`, `res/menu/cab_photo_paths.xml`, `helpers/Config.kt` (migrácia kľúča), zmazaný `activity_docs.xml`.
- **Overiteľné tu:** kompilácia; unit test migrácie kľúča stĺpcov (čistá funkcia nad mapou hodnôt); kontrola, že každé id v cab_photo_paths má vetvu v `PhotoPathsAdapter.actionItemPressed`; xmllint.
- **Až na telefóne:** vzhľad všetkých piatich obrazoviek, výber ťahaním, prázdne stavy na čerstvej inštalácii, poslanie do prepojeného telefónu z Dokumentov (na POCO F8).
- **Riziko:** DocsActivity a SpecialActivity majú vlastné skenovanie a filtre. Pri presune ich životného cyklu do základnej triedy sa môže rozbiť obnova stavu po otočení.

### E3 – Jeden spôsob mazania: Kôš + potvrdenie (U5) — S/M, riziko stredné (mení zvyk)

- **Čo sa zmení:**
  - Fotky v albume a v prehliadači sa mažú cez `ConfirmationDialog` „Presunúť do Koša?“ namiesto `DeleteWithRememberDialog`. Trvalé zmazanie bude len vnútri Koša alebo pri vypnutom Koši, vždy s potvrdením.
  - Prepínač „Preskočiť potvrdenie mazania“ zmizne z obrazovky. Kľúč `skipDeleteConfirmation` ostane v Configu aj v exporte a importe, aby nepadal import starých záloh, ale ignoruje sa. Náhradou je rýchle jednoriadkové potvrdenie.
  - Text pri mazaní priečinka povie presne, čo sa stane: „Fotky a videá z priečinka „X“ (N) pôjdu do Koša. Prázdny priečinok sa potom zmaže.“
  - V Koši bude „Obnoviť“ v CAB vždy viditeľná ikona (`always`).
  - Porovnávač si nechá lištu „Späť“, zjednotí sa jej dĺžka (10 s) s Podobnými a duplikátmi.
- **Súbory:** `adapters/MediaAdapter.kt` (r. 554), `activities/ViewPagerActivity.kt` (r. 1282), `adapters/DirectoryAdapter.kt` (r. 651–694), `dialogs/ConfirmDeleteFolderDialog.kt`, `dialogs/DeleteWithRememberDialog.kt` (prestane sa používať), `SettingsActivity.kt` (skryť riadok), `res/menu/cab_media.xml`, `compare/*` (dĺžka lišty), strings.
- **Overiteľné tu:** kompilácia; grep, že `DeleteWithRememberDialog(` a `skipDeleteConfirmation ->` sa už nikde nevolajú; unit test `DeletePolicy.decide(useRecycleBin, inRecycleBin, isFavoritesVirtual)` → {doKoša, natrvalo}.
- **Až na telefóne:** zmazanie a obnovenie fotky, zmazanie priečinka s Košom a bez neho, zamknutý priečinok (heslo pred zmazaním).

### E4 – Jedno hľadanie s filtrami (U2, U11) — M/L, riziko stredné

- **Čo sa zmení:**
  - **Lupa v hlavnej lište otvorí SearchActivity na všetkých štyroch stránkach** (dnešné `searchAllFilesByDefault` bude predvolene zapnuté). Hore vo výsledkoch bude sekcia **„Priečinky“** s priečinkami, ktorých názov sedí, a ťuk otvorí priečinok. To nahradí dnešné filtrovanie zoznamu priečinkov. Zamknuté a vylúčené priečinky sa tam nikdy neukážu (rovnaký filter `Visibility` ako pri fotkách). Kto chce starý filter, vypne „Hľadať vo všetkých súboroch“ a lupa na Priečinkoch bude filtrovať ako dnes.
  - **Čipy pod poľom: Všetko · Osoby · Text · Predmet · QR · Dátum.** Logika z `PeopleSearchActivity` (A/ALEBO, rozsah dátumov, len QR, „Na mape“) sa presunie do čistého helpera `helpers/SearchFilters.kt`. Mená porovnáva len `SearchTerms.nameMatches`, takže hľadanie osoby dá rovnaký výsledok odvšadiaľ. Čip „Predmet“ vynúti CLIP aj vtedy, keď niečo nájde OCR alebo názov (dnes je CLIP len posledná možnosť). Dátum sa vyberá cez dialóg appky namiesto systémového DatePickerDialog (U9).
  - `PeopleSearchActivity` sa zmení na presmerovanie: otvorí SearchActivity s čipom Osoby a skončí. V manifeste ostane kvôli odkazom a skratkám. Ikona „Hľadať“ v Ľuďoch otvorí SearchActivity s čipom Osoby.
  - Pole „Hľadať…“ na Domove otvorí to isté. Karta „Hľadať čokoľvek“ na Preskúmať zanikne, nahradí ju lupa, ktorá je na Preskúmať tiež.
  - Lupa v priečinku (MediaActivity) a pole v Dokumentoch ostanú filtrom aktuálneho zoznamu. Pravidlo: lupa v hlavnej lište hľadá všade, lupa alebo pole v jednom zozname filtruje ten zoznam. Napovie to text v poli („Hľadať v priečinku…“, „Hľadať v dokumentoch…“).
- **Súbory:** `SearchActivity.kt`, `res/layout/activity_search.xml` (riadok čipov a sekcia priečinkov), `PeopleSearchActivity.kt` (presmerovanie), nový `helpers/SearchFilters.kt`, `helpers/SmartSearch.kt` (voľba vynútenia CLIP), `MainActivity.kt` (r. 1475–1486, lupa), `PeopleActivity.kt` (ikona), `res/layout/page_explore.xml`, `res/menu/menu_search.xml`, `helpers/Config.kt` (nový predvolený stav pri nových inštaláciách, pri existujúcich jednorazová migrácia na zapnuté).
- **Overiteľné tu:** unit testy `SearchFilters` (A/ALEBO, dátum, QR, zhoda mien s ohýbaním: „Jana“ / „Janou“ / „Ján“), kompilácia, kontrola, že sa `Visibility.isVisible` volá aj pri sekcii priečinkov.
- **Až na telefóne:** porovnanie výsledkov starého a nového hľadania osôb na Lukášovej knižnici, rýchlosť (CLIP s čipom Predmet), klávesnica a šípka späť.
- **Riziko:** dnešná lupa na Priečinkoch filtruje živo, kým píšeš. Kto si na to zvykol, uvidí inú obrazovku. Preto sekcia Priečinky hore a návrat cez prepínač.

### E5 – Nastavenia po sekciách a sekcia „Nástroje“ (U6, U11, U17, U22) — M, riziko stredné

- **Čo sa zmení:**
  - `SettingsActivity` dostane parameter `EXTRA_SECTION`. Bez neho sa ukáže **úvodná stránka**: pole „Hľadať v nastaveniach“ (hľadá vo všetkých riadkoch ako dnes, `filterSettings` sa nemení) a pod ním sekcie. Ťuk na sekciu otvorí tú istú aktivitu s danou sekciou a ukáže len jej riadky. Šípka späť sa vráti na úvod. Technicky je to rovnaký mechanizmus skrývania detí `settings_holder` ako pri dnešnom hľadaní, preto žiadny riadok nemení svoj kód.
  - Sekcie s voľbami: **Vzhľad a jazyk** · **Priečinky a viditeľnosť** (Zahrnuté, Vylúčené, Skryté, Dočasne zobraziť) · **Miniatúry a posúvanie** · **Prehliadač a video** · **Mazanie a Kôš** · **Zabezpečenie** · **Spracovanie knižnice – voľby** (Profil, Výkon, Automaticky, Nové fotky hneď, presnosť tvárí) · **Zvuk a vibrácie** (Zvuk spúšte z E0).
  - **Sekcia „Nástroje“** obsahuje funkcie, nie voľby, každú s viditeľným tlačidlom namiesto skrytého dlhého podržania:
    - **Spracovanie knižnice:** stav po úlohách (dnes skrytý pod podržaním), tlačidlo Spustiť s ConfirmationDialog a Zastaviť s potvrdením, Pokročilé nástroje (11 spúšťačov).
    - **Server pre PC:** Spustiť/Zastaviť, „Kopírovať odkaz“ ako tlačidlo, Fotoaparát pre PC, Pomoc s batériou.
    - **Prepojený telefón:** stav a Prepojiť.
    - **Zálohy:** Zálohovať osoby teraz, Obnoviť osoby, Automatická záloha, Obnoviť zo zálohy, Export a import obľúbených a nastavení.
    - **Aplikácia:** Skontrolovať aktualizácie, Čo je nové, Vyčistiť cache (s potvrdením).
  - **Vstupy do Nástrojov:** ⋮ hlavnej obrazovky a priečinka „Nástroje“ (hneď pod Nastaveniami); riadok stavu na Domove (ťuk otvorí Nástroje → Spracovanie, spracovanie už nespustí bez opýtania); notifikácia Spracovania a notifikácia Servera pre PC (ťuk otvorí príslušnú časť, tlačidlá sa premenujú na „Zastaviť spracovanie“ a „Zastaviť server“); notifikácia zlyhanej synchronizácie (Nástroje → Prepojený telefón).
  - **Funkcie tam, kam patria (plus ostanú v Nástrojoch):** Zálohovať osoby a Import z Picasa v ⋮ Ľudí; Vyprázdniť kôš v ⋮ Koša (už je); Prepojiť telefón aj z akcie „Poslať do prepojeného telefónu“ (E2); „Viditeľnosť priečinkov“ (Zahrnuté a Vylúčené) aj z ⋮ na Priečinkoch.
  - **Skratky ikony appky** (statické, `res/xml/shortcuts.xml`): Hľadať, Sféra, Server pre PC, Fotoaparát pre PC. Spúšťajú sa len na ťuknutie, nič nebeží na pozadí.
  - `APPLICATION_PREFERENCES` a staré vstupy otvoria úvodnú stránku.
- **Súbory:** `SettingsActivity.kt` (režim sekcie, úvod, tlačidlá namiesto podržania), `res/layout/activity_settings.xml` (zoznam sekcií hore a tlačidlá v riadkoch nástrojov), `res/menu/menu_main.xml`, `res/menu/menu_media.xml`, `res/menu/menu_people.xml`, `MainActivity.kt` (r. 701, riadok stavu), `services/IndexingService.kt` a služba Servera pre PC (PendingIntent notifikácií), `family/*` (notifikácia), nový `res/xml/shortcuts.xml`, `AndroidManifest.xml` (meta-data skratiek), strings.
- **Overiteľné tu:** kompilácia; unit test mapy „id riadku → sekcia“ (každý `settings_*_holder` patrí práve do jednej sekcie, nič neostane mimo; test číta layout ako XML cez org.json/javax, bez Androidu); xmllint `shortcuts.xml`; grep, že `setOnLongClickListener` v Nastaveniach už nemá jedinú cestu k funkcii.
- **Až na telefóne:** prechody medzi sekciami, hľadanie, ktoré nájde riadok v inej sekcii (ukáže ho s nadpisom sekcie), skratky na ploche HyperOS, ťuk na notifikácie.
- **Riziko:** `SettingsActivity` ostane veľká (2306 riadkov). Režim sekcie je len pohľad nad jedným layoutom a skryté rodičovské riadky (Pokročilé nástroje, Kôš) môžu kolidovať s viditeľnosťou riadené nastaveniami. Rieši to rovnaká logika `filterEligible` ako pri hľadaní.

### E6 – Domov a Preskúmať: rovnaké ciele, rozdelené úlohy (U3, U11, U20) — S/M, riziko nízke

- **Čo sa zmení:**
  - Spoločný `helpers/Destinations.kt`: každý cieľ (Ľudia, Dokumenty, Miesta, Spomienky, Podobné a duplikáty, Pohyblivé fotky a panorámy, Obľúbené, Fotoaparát, Sféra, Kôš) má jednu funkciu `open()`, jeden názov a jednu vektorovú ikonu. Dlaždica na Domove aj karta na Preskúmať volajú to isté, preto sa už nemôže stať, že „Na upratanie“ a „Podobné“ otvoria inú záložku.
  - **Domov = dnes a rýchle skratky:** hľadanie; karta Spomienky je viditeľná vždy (keď dnes nie je spomienka, ukáže „Pozri všetky spomienky“), preto dlaždica Spomienky zanikne. Karty Podobné a duplikáty a nová karta **„Tváre čakajú na meno: N“** (len keď N > 0, ťuk otvorí rovno Označiť tváre). Dlaždice Ľudia, Dokumenty, Miesta, Obľúbené, Fotoaparát a **Sféra** (nová). Riadok stavu a priečinky.
  - **Preskúmať = úplný katalóg:** všetky ciele vrátane Obľúbených, Sféry a Koša, s počtami.
  - Emoji sa nahradia vektorovými ikonami (`res/drawable/ic_*`).
  - Zoznam priečinkov na Domove sa radí podľa toho istého zoradenia ako stránka Priečinky (ChangeSortingDialog). Vlastný dialóg FolderSort zanikne a hlavička „Priečinky · zoradenie“ otvorí ten istý dialóg ako ⋮ Zoradiť. Starý kľúč ostane v súbore nastavení nepoužitý.
- **Súbory:** nový `helpers/Destinations.kt`, `MainActivity.kt` (r. 548–737, karty a dlaždice), `res/layout/page_home.xml`, `res/layout/page_explore.xml`, nové `res/drawable/ic_*.xml`, strings.
- **Overiteľné tu:** kompilácia; unit test, že každý cieľ má názov, ikonu a triedu aktivity; lint (nepoužité zdroje po zmazaní dlaždice).
- **Až na telefóne:** rozloženie dlaždíc na šírke Xiaomi 15, karta tvárí po spracovaní, tmavý režim ikon.

### E7 – Tváre: jeden názov, menej krokov (U10) — S/M, riziko nízke

- **Čo sa zmení:**
  - Jeden pojem **„Priradiť k osobe“** v Karte osoby (dnes „Presunúť k inej osobe“), v Označiť tváre a v Návrhoch („Toto je <meno>“ ostane ako rýchla voľba v tom istom dialógu). Jeden protipól: „Toto nie je <meno>“.
  - Výber osoby zo zoznamu tvár rovno priradí, bez ďalšieho OK. Hneď potom sa ukáže lišta „Späť“ (10 s), rovnaká ako pri Podobných.
  - „Ignorovať“ bude aj v CAB Karty osoby. Dialóg na zadanie mena (`promptName`, dnes 3 kópie) sa zlúči do `dialogs/PersonNameDialog.kt` cez getAlertDialogBuilder + setupDialogStuff.
- **Súbory:** `PersonActivity.kt`, `FaceTaggingActivity.kt`, `PeopleActivity.kt`, `dialogs/DecideFacesDialog.kt`, nový `dialogs/PersonNameDialog.kt`, `res/menu/cab_person_faces.xml`, `res/menu/menu_tagging.xml`, strings.
- **Overiteľné tu:** kompilácia, grep na staré reťazce, unit test už existujúcich pomocníkov tvárí (`test/faces`) musí ostať zelený.
- **Až na telefóne:** priradenie, vrátenie, nová osoba.

### E8 – Lišty, dialógy a prehliadač (U8, U9, U12 čiastočne, U14) — S/M, riziko nízke

- **Čo sa zmení:**
  - Sféra: 5× `AlertDialog.Builder` nahradí getAlertDialogBuilder + setupDialogStuff. „X“ vľavo hore nahradí šípka späť (pri rozbehnutom snímaní sa najprv opýta). Rovnako Pairing a DataSafetyUi.
  - Prehliadač: „Zobraziť na mape“ otvorí Miesta vycentrované na fotku (MapActivity s extra polohou). Systémová mapa ostane ako „Otvoriť v inej mape“ v ⋮.
  - Live Text dostane viditeľnú ikonu „Text“ v lište. Dlhé podržanie ostane ako skratka (v prehliadači nie je výberový režim, takže nekoliduje s pravidlom).
  - Pre ifRoom akcie sa určí pevné poradie, aby sa na užšom POCO a širšom Xiaomi líšil len počet ikon, nie ich výber.
- **Súbory:** `sphere/SphereCaptureActivity.kt`, `sphere/*Viewer*`, `family/PairingActivity.kt`, `safety/DataSafetyUi.kt`, `ViewPagerActivity.kt`, `res/menu/menu_viewpager.xml`, `MapActivity.kt`.
- **Overiteľné tu:** kompilácia; grep `AlertDialog.Builder(` = 0 výskytov mimo commons.
- **Až na telefóne:** vzhľad dialógov v tmavom režime, mapa z prehliadača.

## Tabuľka ťuknutí pred a po

Ťuknutia sa rátajú od spustenia appky na stránke Priečinky, písanie sa neráta (ako v mape).

| Úloha | Pred | Po | Ako (po) |
|---|---|---|---|
| Fotky osoby X | 3 | 1 | Lupa + meno. Osoba je prvý výsledok, zhoda mena je všade rovnaká (E4) |
| Doklad alebo text na fotke | 2 | 1 | Lupa + text (čip Text voliteľne) |
| Predmet „mikroskop“ | 2 | 2 | Lupa + čip Predmet + text. CLIP sa vynúti aj vtedy, keď niečo nájde OCR alebo názov |
| Fotky z miesta na mape | 4 | 4 | Bez zmeny (Domov → Miesta → klaster → fotka). Zlepší sa len titulok a šípka späť |
| Spomienky | 3 | 3 | Bez zmeny. Mriežka má názov spomienky a výber |
| Nájsť a zmazať duplikáty | 5 | 5 | Bez zmeny. Potvrdenie je povinné pravidlo |
| Označiť neznáme tváre | 7 | 5 | Domov → karta „Tváre čakajú na meno“ → ťuknúť tváre → Priradiť k osobe → osoba (bez OK) |
| Obnoviť fotku z Koša | 5 | 4 | ⋮ → Otvoriť kôš → podržať → Obnoviť (vždy viditeľná ikona) |
| Obľúbené | 2 | 2 | Bez zmeny (cez priečinok Obľúbené 1) |
| Poslať fotku do prepojeného telefónu | 4 | 4 | Rovnaký počet, ale funguje z každej mriežky. Párovanie 6–8 → 3 (⋮ → Nástroje → Prepojiť) alebo priamo z akcie |
| Spustiť Server pre PC | 3 | 2 | Podržať ikonu appky → Server pre PC. V appke ⋮ → Nástroje → Spustiť = 3, bez posúvania |
| Spustiť Fotoaparát pre PC | 4 | 3 | Podržať ikonu appky → Fotoaparát pre PC → Spustiť server |
| Spracovanie knižnice: stav a spustenie | 2 | 2 / 3 | Detail stavu: Domov → riadok stavu = 2 (predtým 3 a skryté). Spustenie +1 za potvrdenie (zámerne) |
| Odfotiť Sféru a pozrieť si ju | 5 | 5 | Domov → dlaždica Sféra → spúšť → Hotovo → Zobraziť. Počet rovnaký, ale vstup je viditeľný. Body už necvakajú |
| Záloha osôb | 4 | 3 | ⋮ → Nástroje → Zálohovať osoby teraz (alebo Ľudia → ⋮ → Zálohovať) |
| Zamknúť priečinok | 4 | 4 | Bez zmeny |
| Vylúčiť priečinok | 4 | 4 | Bez zmeny. Cesta cez Nastavenia: ⋮ → Nastavenia → Priečinky a viditeľnosť → Vylúčené (5+ → 4+) |
| Zoradenie alebo veľkosť mriežky | 3 | 3 | Bez zmeny v počte. Jedno zoradenie pre Domov aj Priečinky, jeden počet stĺpcov pre všetky zoznamy fotiek |
| Skontrolovať aktualizáciu | 4 | 4 | ⋮ → Nástroje → Skontrolovať → potvrdiť, bez posúvania 70 riadkov |

Súhrn: 7 z 19 úloh sa skráti (−1 až −2 ťuknutia), 1 sa zámerne predĺži (spustenie spracovania s potvrdením), ostatné majú rovnaký počet ťuknutí, ale jednotnejšie správanie. Hlavný prínos nie je počet ťuknutí, ale to, že rovnaké gesto a rovnaké menu robí všade to isté.

## Obrazovky a prvky, ktoré zaniknú alebo sa zlúčia

- **PeopleSearchActivity** sa zlúči do SearchActivity (čip Osoby). Trieda ostane len ako presmerovanie.
- **DocsActivity, SpecialActivity, PhotoGridActivity** prejdú na jednu šablónu `PhotoListActivity`. Layout `activity_docs.xml` zanikne, nahradí ho `activity_photo_list.xml`.
- **Nastavenia:** jeden zvitok s ~90 riadkami nahradí úvodná stránka, 8 sekcií a sekcia Nástroje (tá istá aktivita).
- **Karta „Hľadať čokoľvek“** na Preskúmať zanikne (nahrádza ju lupa).
- **Dlaždica Spomienky** na Domove zanikne (karta Spomienky je viditeľná vždy).
- **FolderSort dialóg** na Domove zanikne (rovnaké zoradenie ako na Priečinkoch).
- **DeleteWithRememberDialog** a prepínač **„Preskočiť potvrdenie mazania“** zaniknú (nahrádza ich ConfirmationDialog).
- **Tri kópie promptName** sa zlúčia do PersonNameDialog. **5 surových AlertDialog** vo Sfére prejdú na štandardný vzor.
- **menu_included_folders.xml** (mŕtvy súbor) zanikne. **„Ručná adresa (ladenie)“** bude len v ladiacom zostavení.
- **Nezanikajú:** stránky Domov a Preskúmať, Posledné a „Zobraziť obsah všetkých priečinkov“, PhotoVideoActivity, VideoPlayerActivity, ChangelogActivity, HiddenFoldersActivity (pre Android ≤ 9).

## Slabiny konceptu (úprimne)

1. **Domov a Preskúmať ostávajú dva rozcestníky.** Duplicita sa zmenší (Spomienky 3× → 2×, rovnaké názvy aj ciele), ale Ľudia, Dokumenty a Miesta budú stále na dvoch miestach a spodná lišta má stále 4 položky. Lukášovu výhradu „veľa obrazoviek“ to rieši len čiastočne.
2. **Dva adaptéry mriežky ostávajú** (MediaAdapter pre priečinky, PhotoPathsAdapter pre zoznamy). Menu sa zladia ručne a časom sa môžu znova rozísť. Zmenšenie v zoznamoch zámerne chýba, takže úplná rovnosť nebude.
3. **Nástroje sú len pohľad nad Nastaveniami.** Kód ostáva v 2306-riadkovej SettingsActivity. Je to lacné a bezpečné, ale nie čisté. Skutočné vytiahnutie do vlastnej aktivity je ďalšia, väčšia práca.
4. **Lupa na Priečinkoch mení zvyk.** Živé filtrovanie zoznamu priečinkov nahradí sekcia Priečinky vo výsledkoch hľadania. Kto si zvykol, musí si zvyknúť znova alebo vypnúť prepínač.
5. **Zmena zvyku pri mazaní:** kto mal zapnuté „Preskočiť potvrdenie“, dostane jedno ťuknutie navyše pri každom mazaní.
6. **Úspora ťuknutí je skromná.** Najväčšie zisky sú pri hľadaní (−1 až −2), tvárach (−2), Koši, Serveri pre PC a zálohe (−1). Miesta, Spomienky, duplikáty, zamykanie a vylučovanie ostávajú rovnaké.
7. **Neriešené ostáva:** trojité akcie prehliadača (U12, len zladené poradie), druhý prehliadač PhotoVideoActivity, duplicita Posledné vs. „Zobraziť obsah všetkých priečinkov“, štyri pojmy pre skrytie (U13), päť druhov záloh (len zhromaždené na jednom mieste).
8. **Overenie bez telefónu je obmedzené.** V tomto kontajneri nie je Android SDK, takže kompilácia a unit testy budú možné až po vyriešení úlohy #1. Celý vzhľad, gestá, správanie HyperOS (tichý režim, skratky, notifikácie) sa dá overiť len na Xiaomi 15 a POCO F8. Unit testy pokryjú len vytiahnutú čistú logiku (ShutterSound, SearchFilters, DeletePolicy, priradenie riadkov k sekciám, migrácia stĺpcov).
9. **E2 a E4 sú najväčšie a najrizikovejšie.** Presun DocsActivity a SpecialActivity na spoločnú základnú triedu a zmena lupy sa dotknú obrazoviek, ktoré Lukáš používa denne. Mali by ísť do samostatných vydaní s rýchlou spätnou väzbou.
