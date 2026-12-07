# Galéria+ 0.68.0 (rel-0.68) – navigačná mapa a katalóg UX problémov

Zdroj: inventár piatich skupín + overenie v kóde (len čítanie). Počty ťuknutí rátajú od spustenia appky s predvolenou úvodnou stránkou **Priečinky** (`start_page` = PAGE_FOLDERS, MainActivity r. 486). Písanie textu sa neráta ako ťuknutie. Ak má položka v lište `ifRoom` a na displeji sa nezmestí, pribudne +1 za ⋮.

## 0. Zvuk pri Sfére (Lukášova sťažnosť, overené v kóde)

- `sphere/SphereCaptureActivity.kt` r. 564–571, `feedback()`, volá sa z r. 547 pri **každom** zachytenom bode:
  ```kotlin
  binding.sphereGuide.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
  if (sound == null) sound = MediaActionSound().also { it.load(MediaActionSound.SHUTTER_CLICK) }
  sound?.play(MediaActionSound.SHUTTER_CLICK)
  ```
- `pccamera/PcCameraActivity.kt` r. 384–388, `onShutter()`: rovnako `sound?.play(SHUTTER_CLICK)` pri každom fotení z PC.
- V appke nie je žiadna kontrola `AudioManager.ringerMode` ani `MediaActionSound.mustPlayShutterSound()` a žiadne nastavenie zvuku spúšte. `MediaActionSound` hrá cez systémový stream (v niektorých krajinách cez vynútený stream), ktorý HyperOS v tichom režime nemusí stlmiť. Lukášov dojem sedí. Pri guli s desiatkami bodov to cvaká desiatky ráz.
- Oprava (návrh, nič nemením): zvuk hrať len pri `RINGER_MODE_NORMAL` alebo keď to vyžaduje `mustPlayShutterSound()` (API 33+). Pridať prepínač „Zvuk spúšte“ (Nastavenia → Galéria+). Pri bodoch Sféry stačí haptika, cvaknutie nechať len pre spúšť alebo pre „Hotovo“. To isté použiť vo Fotoaparáte pre PC.

## 1. Navigačná mapa

Legenda hrán: **[BN]** spodná navigácia, **[swipe]**, **[⋮]** menu hornej lišty, **[ikona]** ikona v lište, **[karta]**, **[dlaždica]**, **[ťuk]** na položku, **[podrž]** dlhé podržanie, **[CAB]** výberové menu, **[tl.]** tlačidlo, **[pás]** banner, **[riadok]** riadok v Nastaveniach, **[notif]** notifikácia, **[ext]** intent z inej appky.

```
Ikona appky
└─ SplashActivity (bez UI) ──► MainActivity
   │   (pri predvolenom priečinku rovno MediaActivity)
   │   (pri prvom štarte: Uvítanie → [tl.] Spustiť spracovanie → IndexingService)
   │   (pri štarte: DataSafetyUi dialóg / NewerDataActivity – samo)
   │
   ├─ Horná lišta MainActivity (MySearchMenu, spoločná pre 4 stránky)
   │   ├─ [lupa] hľadanie → filtruje LEN Priečinky (z Domova/Posledných/Preskúmať prepne na Priečinky)
   │   │     └─ [odkaz pod poľom] „Prepnúť na vyhľadávanie súborov…“ → SearchActivity
   │   ├─ [ikona always] Otvoriť fotoaparát → systémový fotoaparát
   │   ├─ [ikona always] Zobraziť obsah všetkých priečinkov → MediaActivity(SHOW_ALL) + finish MainActivity
   │   ├─ [ifRoom] Zoradiť, Filter, Stĺpce (len Priečinky), Nastavenia, O aplikácii
   │   └─ [⋮] Sféra 360° → SphereCaptureActivity; Zmeniť zobrazenie; Dočasne zobraziť skryté/vylúčené;
   │         Nastaviť ako predvolený priečinok; Nový priečinok; Otvoriť kôš → MediaActivity(Kôš); Viac appiek
   │
   ├─ [BN] Domov (page_home)
   │   ├─ [pole-tlačidlo] „Hľadať osobu, text, miesto alebo predmet…“ → SearchActivity
   │   ├─ [karta] Na upratanie → CompareListActivity (záložka s najviac skupinami) | bez indexu: spustí IndexingService
   │   ├─ [karta] Spomienka (ak existuje) → MemoriesActivity
   │   ├─ [dlaždica] Ľudia → PeopleActivity
   │   ├─ [dlaždica] Dokumenty → DocsActivity
   │   ├─ [dlaždica] Miesta → MapActivity
   │   ├─ [dlaždica] Spomienky → MemoriesActivity
   │   ├─ [dlaždica] Fotoaparát → systémový fotoaparát
   │   ├─ [dlaždica] Obľúbené → MediaActivity(FAVORITES)
   │   ├─ [riadok stavu] ťuk = IndexingService TASK_ALL (bez potvrdenia), % živo
   │   ├─ [hlavička] „Priečinky · zoradenie“ → FolderSort dialóg (vlastné zoradenie, iné než ⋮ Zoradiť)
   │   └─ [zoznam top priečinkov] → MediaActivity;  „Zobraziť všetky priečinky“ → stránka Priečinky
   │
   ├─ [BN] Priečinky (DirectoryAdapter) – predvolená úvodná
   │   ├─ [ťuk] priečinok → (SecurityDialog pri zamknutom) → MediaActivity
   │   ├─ [ťuk] virtuálny Obľúbené / Kôš → MediaActivity
   │   └─ [podrž] CAB cab_directories: Zmazať (ConfirmDeleteFolderDialog, trvalo!), Vlastnosti, Pripnúť, Premenovať,
   │         Skryť (.nomedia), Kopírovať/Presunúť, Vytvoriť odkaz, Vylúčiť (ExcludeFolderDialog),
   │         Zamknúť (SecurityDialog/FolderLockingNoticeDialog), Zmeniť obálku (PickMediumDialog), Vyprázdniť kôš
   │
   ├─ [BN] Posledné (PhotoPathsAdapter, 3000 položiek)
   │   ├─ [ťuk] → ViewPagerActivity (listuje len v Posledných)
   │   └─ [podrž] CAB cab_photo_paths (bez Poslať do prepojeného telefónu, Odkazu, Zmeniť veľkosť)
   │
   └─ [BN] Preskúmať (page_explore, 7 kariet)
       ├─ [karta] Spomienky → MemoriesActivity
       ├─ [karta] Ľudia → PeopleActivity
       ├─ [karta] Miesta → MapActivity
       ├─ [karta] Dokumenty → DocsActivity
       ├─ [karta] Špeciálne fotky → SpecialActivity   (iba tu!)
       ├─ [karta] Podobné → CompareListActivity (posledná záložka)
       └─ [karta] Hľadať čokoľvek → SearchActivity

MediaActivity (priečinok / Zobraziť všetko / Obľúbené / Kôš)
   ├─ lišta MySearchMenu + šípka (pri Zobraziť všetko bez šípky); [lupa] filtruje v priečinku
   ├─ [⋮] Zoradiť, Filter, Zobrazenie, Zoskupiť podľa (len tu), Stĺpce, Nový priečinok, Otvoriť kôš,
   │     Vyprázdniť kôš / Obnoviť všetky (v Koši), Fotoaparát, Predvolený priečinok, Prezentácia → ViewPager,
   │     Prepnúť na zobrazenie priečinkov (Zobraziť všetko) → nová MainActivity, Nastavenia, O aplikácii
   ├─ [ťuk] fotka → ViewPagerActivity; video → ViewPager alebo VideoPlayerActivity (podľa Nastavení)
   └─ [podrž] CAB cab_media: Zmazať (DeleteWithRememberDialog), Zdieľať, Poslať do prepojeného telefónu,
         Upraviť → EditActivity/systémový výber, Obnoviť z koša, Zmeniť veľkosť, Odkaz, Nastaviť ako…

ViewPagerActivity (prehliadač)
   ├─ lišta MaterialToolbar priehľadná: Zmazať, Zdieľať (always), Otočiť/Vlastnosti/Skryť/Upraviť/Obľúbené/
   │     Prezentácia/Nastavenia (ifRoom); [⋮] Zobraziť text OCR, Pohyblivá fotka, Info (poloha a osoby),
   │     Poslať do prepojeného telefónu, Premenovať, Kopírovať do schránky, Kopírovať/Presunúť, Odkaz,
   │     Otvoriť v, Nastaviť ako, Orientácia, Tlačiť, Zmeniť veľkosť, Zobraziť na mape (systémová mapa), Obnoviť súbor
   ├─ spodná lišta (nastaviteľná) – tie isté akcie znova
   ├─ [podrž] fotku → TextSelectActivity (Live Text)  ← iný význam podržania
   ├─ [ikona panorámy] → SphereViewerActivity
   ├─ [⋮ Info] BottomSheet → [tl.] Označiť osoby → FaceTaggingActivity (tváre tejto fotky)
   ├─ [⋮ Upraviť] → EditActivity (SaveAsDialog, ResizeDialog…)
   └─ [tl. prehrať] video → VideoPlayerActivity

SearchActivity (MySearchMenu, MediaAdapter/cab_media) → ViewPagerActivity / VideoPlayerActivity
PeopleActivity
   ├─ [ťuk] osoba → PersonActivity
   │     ├─ [ikona] Celé fotky / Tváre, Triedenie (ChangeSortingDialog)
   │     ├─ [pás] Potvrď: N tvárí → režim Potvrď (ťuk = potvrdiť)
   │     ├─ [ikona] Návrhy → FaceTaggingActivity(MODE_SUGGESTIONS)
   │     ├─ [ťuk] tvár → ViewPagerActivity
   │     └─ [podrž] CAB: Presunúť k inej osobe, Toto nie je táto osoba
   ├─ [ikona] Hľadať osoby → PeopleSearchActivity → [ikona Mapa] MapActivity(filter) / ViewPagerActivity
   ├─ [ikona] Miesta → MapActivity
   ├─ [ikona] Skupiny → RadioGroupDialog filtra
   ├─ [ikona] Označiť tváre → FaceTaggingActivity (neoznačené; ťuk = výber, tlačidlá dole)
   ├─ [⋮] Pomôž mi rozhodnúť → DecideFacesDialog (sled dialógov); Upraviť skupiny; Vrátiť zlúčenie
   ├─ [pás] Návrhy z telefónu → FamilyProposalsDialog → dialóg návrhu → ConfirmationDialog
   ├─ [pás] Picasa reimport → systémový výber ZIP → PicasaImportService
   ├─ [pás] „A ↔ B sa pletú“ → DecideFacesDialog
   └─ [podrž] CAB: Odstrániť osobu, Premenovať/Pomenovať, Skupiny…, Zlúčiť
DocsActivity (pole hľadania pod lištou, [ikona] filter RadioGroupDialog) → ViewPagerActivity
SpecialActivity (sken pri otvorení, [ikona] filter) → ViewPagerActivity
MemoriesActivity → [ťuk karta] PhotoGridActivity („Fotiek: N“) → ViewPagerActivity
MapActivity ([ikona] filter – vlastný multi-výber) → [klaster] PhotoGridActivity | [1 fotka] ViewPagerActivity
CompareListActivity (záložky Série/Presné kópie/Podobné, [ikona] Zoradiť, [⋮] Upratať presné kópie…)
   ├─ [ťuk] skupina / [CAB Otvoriť] / [tl.] Ďalšia skupina › → ComparatorActivity (vlastná lišta, vlastný výber, CompareOptions dialóg)
   └─ [podrž] CAB: Ponechať najlepšiu, Ponechať všetky / Nie sú to duplikáty, Vrátiť do zoznamu, Otvoriť
SphereCaptureActivity (vlastná lišta s X; surové AlertDialog)
   ├─ snímanie: spúšť, body sa zachytávajú samy → cvak + vibrácia pri každom (U1)
   └─ [tl.] Hotovo → režim výsledku (SphereStitchService, notif) → [tl.] Zobraziť → SphereViewerActivity
        [notif priebehu] → režim výsledku; [notif hotovo] → SphereViewerActivity

Nastavenia (SettingsActivity) – vstup: [ifRoom/⋮] v MainActivity, MediaActivity, [ifRoom] v ViewPagerActivity; APPLICATION_PREFERENCES
   ├─ pole „Hľadať v nastaveniach“ (vo zvitku, nie v lište)
   ├─ upstream sekcie (~60 riadkov): Farby → CustomizationActivity; Zahrnuté/Vylúčené/Skryté priečinky
   │     → Included/Excluded/HiddenFoldersActivity (Skryté len ≤ Android 9); Videá; Miniatúry; Celá obrazovka;
   │     Zabezpečenie (SecurityDialog); Spodné akcie (ManageBottomActionsDialog); Kôš (Vyprázdniť kôš)
   ├─ Galéria+: Obrazovka po spustení; Spracovanie knižnice ([ťuk] štart, [podrž] detail); Výkon / Automatické /
   │     Profil / Nové fotky hneď (ťuk prepína); Pokročilé nástroje (rozbaliť → 11 spúšťačov);
   │     Server pre PC ([ťuk] štart/stop, [podrž] kopírovať odkaz) → notif „Server pre PC beží“
   │         └─ [notif tl.] Fotoaparát → PcCameraActivity (cvak pri každom fotení z PC, U1)
   │     Fotoaparát pre PC → PcCameraActivity → [tl.] Spustiť server pre PC
   │     Pomoc s batériou → systém; Prepojiť telefón → PairingActivity (QR, fotka QR, Ručná adresa (ladenie))
   │     Zálohovať osoby / Obnoviť osoby (systémový výber); Automatická záloha osôb (RadioGroupDialog);
   │     Obnoviť zo zálohy; Skontrolovať aktualizácie (ConfirmationDialog → inštalácia); Kontrolovať automaticky;
   │     Čo je nové → ChangelogActivity (WebView)
   └─ Migrácia: Vyčistiť cache (bez potvrdenia), Export/Import obľúbených, Export/Import nastavení

Mimo appky (externé vstupy)
   [ext VIEW] → PhotoVideoActivity (iná lišta, menšie menu) → ViewPager / VideoPlayer / TextSelect
   [ext PICK/GET_CONTENT] → MainActivity len Priečinky (menu_main_intent, bez BN) → MediaActivity(pick)
   [ext EDIT/CROP] → EditActivity;  [ext ATTACH_DATA/SET_WALLPAPER] → SetWallpaperActivity
   [widget] → WidgetConfigureActivity (konfigurácia), ťuk na widget → MediaActivity
   [odkaz na ploche] → MediaActivity / ViewPagerActivity
   [galeriaplus://family/pair] alebo [notif zlyhaná synchronizácia] → PairingActivity
   [notif Spracovanie knižnice] ťuk → úvodná stránka appky (nie stav); tl. Zastaviť
   [notif Server pre PC] ťuk → nič; tl. Zastaviť, Fotoaparát
```

Počet obrazoviek (Activity s UI, bez dialógov): 36 – Main (4 stránky), Media, ViewPager, PhotoVideo, VideoPlayer, Search, PeopleSearch, Docs, Special, Memories, Map, PhotoGrid, TextSelect, People, Person, FaceTagging, CompareList, Comparator, Edit, SetWallpaper, WidgetConfigure, SphereCapture (2 režimy), SphereViewer, PcCamera, Settings, Included/Excluded/HiddenFolders, Pairing, Changelog, NewerData, commons Customization a About. Plus ~40 dialógov.

Korekcia inventára: „Poslať rodine“ vs. „Odoslať rodine“ neplatí – cab_media aj menu_viewpager používajú ten istý reťazec `family_send_action` = „Poslať do prepojeného telefónu“. Rozdiel je len v tom, že Posledné, Dokumenty, Hľadanie osôb a ďalšie mriežky s PhotoPathsAdapter túto akciu nemajú vôbec.

## 2. Tabuľka ťuknutí (štart na Priečinkoch)

| Úloha | Najkratšia cesta | Ťuknutia | Poznámka |
|---|---|---|---|
| Fotky osoby X | BN Domov → dlaždica Ľudia → osoba | 3 | alebo Domov → pole hľadania (2) + meno; dve cesty s rôznou logikou zhody mena |
| Doklad / text na fotke | BN Domov → pole hľadania + text | 2 | alebo Domov → Dokumenty (2) + pole; text z jednej fotky: fotka + podržanie (Live Text) |
| Predmet „mikroskop“ | BN Domov → pole hľadania + „mikroskop“ | 2 | CLIP sa použije len ak nič nenájde OCR, osoba ani názov |
| Fotky z miesta na mape | BN Domov → Miesta → klaster → fotka | 4 | mapa pri každom otvorení sama spúšťa indexovanie polohy |
| Spomienky | BN Domov → dlaždica Spomienky → karta | 3 | v mriežke chýba názov spomienky („Fotiek: N“) |
| Nájsť a zmazať duplikáty | BN Domov → Na upratanie → podrž skupinu → Ponechať najlepšiu → potvrdiť | 5 | cez porovnávač: Domov → karta → skupina → „Ponechať ★…“ → potvrdiť = 5 |
| Označiť neznáme tváre | BN Domov → Ľudia → Označiť tváre (ifRoom) → ťuk na tváre → Priradiť k osobe → osoba → OK | 7+ | +1 ak je ikona v ⋮; nová osoba + meno = +2 |
| Obnoviť fotku z Koša | ⋮ → Otvoriť kôš → podrž fotku → ⋮ CAB → Obnoviť | 5 | alebo virtuálny priečinok Kôš (ak je zapnutý) = 4 |
| Obľúbené | BN Domov → dlaždica Obľúbené | 2 | alebo priečinok Obľúbené na Priečinkoch = 1 |
| Poslať fotku do prepojeného telefónu | priečinok → fotka → ⋮ → Poslať do prepojeného telefónu | 4 | najprv párovanie: ⋮ → Nastavenia → (scroll) Prepojiť telefón → … ≈ 6–8 |
| Server pre PC | ⋮ → Nastavenia → (scroll/hľadať) Server pre PC | 3 | Nastavenia sú ifRoom, na Xiaomi zvyčajne v ⋮ |
| Fotoaparát pre PC | ⋮ → Nastavenia → Fotoaparát pre PC → Spustiť server pre PC | 4 | alebo s bežiacim serverom notif → Fotoaparát = 2 (mimo appky) |
| Spustiť spracovanie knižnice + stav | BN Domov → riadok stavu | 2 | stav ako % na Domove a v notifikácii; detail po úlohách: ⋮ → Nastavenia → podrž riadok = 3 (skryté) |
| Odfotiť Sféru a pozrieť ju | ⋮ → Sféra → spúšť → (body samy) → Hotovo → Zobraziť | 5 | neskôr: priečinok → fotka → ikona panorámy = 3; cez Preskúmať → Špeciálne → filter → fotka → ikona = 6 |
| Záloha osôb | ⋮ → Nastavenia → (scroll) Automatická záloha osôb → Zálohovať teraz | 4 | ručná: Zálohovať osoby → systémový výber → Uložiť = 5 |
| Zamknúť priečinok | podrž priečinok → ⋮ CAB → Zamknúť → (nastaviť zámok) | 3–5 | |
| Vylúčiť priečinok | podrž priečinok → ⋮ CAB → Vylúčiť → OK | 4 | alebo ⋮ → Nastavenia → Vylúčené → + → výber = 5+ |
| Zoradenie / veľkosť mriežky | Priečinky: Zoradiť (ifRoom) → voľba → OK | 3 | stĺpce: ikona Stĺpce → počet = 2, alebo pinch; na Domove iné zoradenie (hlavička, 2–3); v ostatných mriežkach len pinch s vlastným kľúčom |
| Skontrolovať aktualizáciu | ⋮ → Nastavenia → (scroll na koniec Galéria+) Skontrolovať aktualizácie → potvrdiť | 4 | riadok je asi po 70 riadkoch |

## 3. Katalóg problémov

| Id | Problém | Kde | Závažnosť |
|---|---|---|---|
| U1 | Sféra cvaká a vibruje pri každom zachytenom bode aj v tichom režime | SphereCaptureActivity.feedback() r. 564; PcCameraActivity.onShutter() r. 384 | veľký |
| U2 | Hľadanie na 5 miestach s rôznou logikou | Main lupa (len priečinky), Media lupa, SearchActivity, PeopleSearch, Docs pole | veľký |
| U3 | Domov a Preskúmať sú dva rozcestníky s rovnakými cieľmi | page_home, page_explore | veľký |
| U4 | Štyri rôzne mriežky fotiek s rôznym výberovým menu | MediaAdapter, PhotoPathsAdapter, CompareGroups, FaceTag | veľký |
| U5 | Štyri rôzne spôsoby mazania, priečinok mimo Koša | DirectoryAdapter, MediaAdapter/ViewPager, Posledné, Porovnávač, „Preskočiť potvrdenie mazania“ | veľký |
| U6 | Nastavenia: jeden zvitok ~90 riadkov, funkcie zmiešané s voľbami | SettingsActivity | veľký |
| U7 | Dlhé podržanie má 4 významy | prehliadač, Nastavenia, Označiť tváre, Porovnávač | stredný |
| U8 | Päť vzorov hornej lišty | MySearchMenu, MaterialToolbar, priehľadný toolbar, vlastné LinearLayout, bez lišty | stredný |
| U9 | Tri vlastné dialógové vzory a surové AlertDialog | SphereCapture, Pairing, DataSafetyUi, PeopleActivity | stredný |
| U10 | Priradenie tváre: 4 cesty, 4 názvy, 3 významy ťuku | Person, FaceTagging, DecideFaces, Info panel | stredný |
| U11 | Schované funkcie | Hľadanie osôb, Špeciálne, Sféra, Live Text, detail spracovania, Fotoaparát pre PC | stredný |
| U12 | Prehliadač: tie isté akcie trikrát | ViewPagerActivity | stredný |
| U13 | Skryť / Skryť priečinok / Vylúčiť / Zamknúť | cab_directories, Nastavenia | stredný |
| U14 | Mapa a polohy: tri rôzne „na mape“ | ViewPager Zobraziť na mape, Info panel, MapActivity | stredný |
| U15 | Zmiešaný jazyk a štýl textov | upstream sk/en vs. Galéria+ | stredný |
| U16 | Prázdne stavy nejednotné | Domov, Preskúmať, Karta osoby, mriežky | stredný |
| U17 | Notifikácie sa správajú rôzne | IndexingService, HttpSyncService, FamilySend | malý |
| U18 | Navigácia späť a „hore“ nesedí | Zobraziť všetko, MapActivity parent, PhotoGrid | malý |
| U19 | Mŕtve a zbytočné obrazovky | HiddenFoldersActivity, PhotoVideoActivity, Ručná adresa (ladenie) | malý |
| U20 | Emoji vs. vektorové ikony | Domov, Preskúmať vs. BN a prehliadač | malý |
| U21 | Pojmy nezodpovedajú slovníku appky | Špeciálne, Podobné, Na upratanie, Miesta/Mapa (výber)/Galéria+ | malý |
| U22 | Riadok stavu na Domove a Uvítanie spustia spracovanie jedným ťuknutím | page_home, maybeShowIntro | malý |

### Detail

- **U1 – zvuk spúšte (veľký).** Pozri kap. 0. `MediaActionSound.SHUTTER_CLICK` + haptika pri každom bode, bez kontroly `ringerMode`, bez nastavenia. Rovnako vo Fotoaparáte pre PC pri každom fotení z PC. Jediná zvuková voľba v appke je `muteVideos` pri videu.
- **U2 – hľadanie (veľký).** Lupa v MainActivity filtruje len názvy priečinkov a z Domova, Posledných aj Preskúmať ťa potichu prehodí na Priečinky. K plnému hľadaniu sa dostaneš z Priečinkov až cez odkaz, ktorý sa ukáže po napísaní textu. Na Domove je „pole“, ktoré je v skutočnosti tlačidlo. PeopleSearch hľadá meno podreťazcom s A/ALEBO, SearchActivity celým slovom s ohýbaním. Docs hľadá len OCR. Návrh: jedna lupa v lište = SearchActivity, so záložkami alebo čipmi Osoby / Text / Predmet / Dátum / QR. Filter priečinkov ponechať len ako filter na stránke Priečinky.
- **U3 – Domov vs. Preskúmať (veľký).** Spomienky sú 3× (karta Domova, dlaždica Domova, karta Preskúmať). Ľudia, Dokumenty a Miesta sú 2×, Podobné 2× (Na upratanie / Podobné, rôzna záložka, len jedna spúšťa index). Špeciálne sú len na Preskúmať, Fotoaparát a Obľúbené len na Domove. Návrh: zlúčiť do jednej stránky alebo nechať Preskúmať ako jediný katalóg a Domov ako prehľad bez dlaždíc. BN by mala 3 položky.
- **U4 – mriežky a výber (veľký).** cab_media (Album, Hľadanie) a cab_photo_paths (Posledné, Dokumenty, Špeciálne, PhotoGrid, Hľadanie osôb, Celé fotky osoby) majú rôzne sady akcií: v druhej chýba Poslať do prepojeného telefónu, Odkaz, Zmeniť veľkosť, Obnoviť z koša. Spomienky a Mapa nemajú výber. Počet stĺpcov má každá mriežka v inom kľúči (mediaColumnCnt, recent_columns, docs_columns, special_columns, grid_columns, search_columns, GridZoom ľudí 3/3/4).
- **U5 – mazanie (veľký).** Priečinok: ConfirmDeleteFolderDialog, trvalé zmazanie mimo Koša. Fotka v albume a prehliadači: DeleteWithRememberDialog so „zapamätať“ a preskočením Koša. Posledné a mriežky PhotoPaths: Kôš + ConfirmationDialog (správne). Porovnávač: vlastné tlačidlá + lišta „Späť“ (8 s), zoznam skupín 10 s. V Nastaveniach je prepínač „Preskočiť potvrdenie mazania“, ktorý je proti pravidlu.
- **U6 – Nastavenia (veľký).** ~90 riadkov v jednom zvitku, pole hľadania vo zvitku. Funkcie, ktoré nie sú nastavenia: Spracovanie knižnice, 11 spúšťačov v Pokročilých nástrojoch, Server pre PC, Fotoaparát pre PC, Prepojiť telefón, zálohy osôb, obnova, kontrola aktualizácie, Čo je nové, Vyprázdniť kôš, Vyčistiť cache. Opačne: zoradenie priečinkov na Domove (FolderSort) a filtre skupín v Ľuďoch sú nastavenia schované na obrazovkách. Riadky typu „ťuk prepne“, „ťuk spustí dlhý proces“ a „ťuk otvorí obrazovku“ vyzerajú rovnako. Dlhé podržanie na dvoch riadkoch nemá žiadnu nápovedu. Návrh: samostatná obrazovka „Nástroje“ (Spracovanie knižnice so stavom po úlohách, Server pre PC + Fotoaparát pre PC, Prepojený telefón, Zálohy, Aktualizácia). V Nastaveniach nechať len voľby.
- **U7 – dlhé podržanie (stredný).** Železné pravidlo = výber. Prehliadač: Live Text. Nastavenia: detail / kopírovať odkaz. Označiť tváre: ťahový výber (ťuk = výber). Porovnávač: vlastný výber bez CAB. Domov, Preskúmať, Spomienky, Mapa: nič.
- **U8 – lišty (stredný).** MySearchMenu (Main, Media, Search), MaterialToolbar (väčšina), priehľadný toolbar s ručne bielymi ikonami (ViewPager, PhotoVideo, VideoPlayer), vlastné LinearLayout (Comparator, SphereCapture s X namiesto šípky, SphereViewer), bez lišty (WidgetConfigure, Sféra výsledok). MediaActivity pri Zobraziť všetko nemá šípku. Titulky: „Dokumenty (N)“, „Fotiek: N“, Mapa sa mení na „Mapa (výber)“ a po vymazaní filtra na „Galéria+“.
- **U9 – dialógy (stredný).** SphereCaptureActivity používa 5× `AlertDialog.Builder(Theme_DeviceDefault_Dialog_Alert)`, čo porušuje pravidlo. Pairing má vlastné showFamily*Dialog, DataSafetyUi messageDialog, Ľudia ručné zoznamy MyTextView, promptName je skopírovaný 3×. PeopleSearch používa systémový DatePickerDialog. Pre povolenia k súborom sú 3 dialógy (AllFiles, GrantAllFiles, StoragePermissionRequired).
- **U10 – tváre (stredný).** „Presunúť k inej osobe“ (Karta osoby), „Priradiť k osobe“ (Označiť tváre), „Toto je <meno>“ (Návrhy), voľby v DecideFacesDialog. K tomu „Áno, je to táto osoba“ vs. „Toto je…“ a „Toto nie je táto osoba“ vs. „Toto nie je“. Ťuk na tvár: otvorí fotku / potvrdí / vyberie. Ignorovať tváre ide len v Označiť tváre. Návrhy (ikona) a Potvrď (pás) sú dva mechanizmy na podobnú vec.
- **U11 – schované príliš hlboko (stredný).** Hľadanie osôb a textu je len z ikony v Ľuďoch (3–4 ťuky). Špeciálne fotky len z Preskúmať. Sféra len v ⋮ hlavnej obrazovky (na Domove je dlaždica Fotoaparát, ale Sféra nie). Live Text len podržaním. Detail spracovania len podržaním riadku v Nastaveniach. Fotoaparát pre PC je na konci Nastavení. Prezeranie gule je len cez ikonu na fotke. Ignorované tváre sú v ⋮ Označiť tváre.
- **U12 – prehliadač (stredný).** Horná lišta (ifRoom), spodná lišta (nastaviteľná) a ⋮ obsahujú tie isté akcie. Na rôznych displejoch je preto iný vzhľad. Nastavenia priamo v prehliadači, Kopírovať do schránky len tu. OCR je na 3 miestach (⋮ Zobraziť text OCR, podržanie, Dokumenty). PhotoVideoActivity je druhý prehliadač s menšou sadou akcií (bez Zmazať a Obľúbené).
- **U13 – obmedzenie viditeľnosti (stredný).** Skryť (fotka), Skryť priečinok (.nomedia), Vylúčiť, Zamknúť. „Dočasne zobraziť vylúčené“ je len v MainActivity, v MediaActivity chýba. Porovnávač navyše používa „skryť skupinu“ v inom význame. Spravovať skryté priečinky je na Android 10+ nedostupné.
- **U14 – mapa (stredný).** „Zobraziť na mape“ v prehliadači otvorí systémovú mapu, nie Miesta. Info panel ukazuje polohu ďalší raz. Ikona Miesta je aj v lište Ľudí. MapActivity má v manifeste parent PeopleActivity.
- **U15 – texty (stredný).** Predvolené values/strings.xml sú upstream anglicky („Open camera“, „Show all folders content“), sk preklad upstreamu vyká („nemáte“, „Chcete“, „Fossify Galéria“). Galéria+ texty tykajú, často s emoji. Filter sa volá „Filter media“ v Dokumentoch, Špeciálnych aj na Mape, hoci filtruje iné veci.
- **U16 – prázdne stavy (stredný).** Domov a Preskúmať pri prázdnej knižnici len skryjú karty. Karta osoby ukáže prázdnu mriežku. Len Dokumenty odkazujú na Spracovanie knižnice. Ľudia majú text bez tlačidla. Používateľ nerozlíši „nič nie je“ od „ešte sa spracúva“ (Špeciálne a Mapa skenujú samy pri otvorení, ostatné čítajú hotové dáta).
- **U17 – notifikácie (malý).** Ťuk na Spracovanie knižnice otvorí úvodnú stránku (nie stav). Ťuk na Server pre PC nerobí nič. Zlyhaná synchronizácia otvorí Prepojiť telefón. Tlačidlo „Zastaviť“ má rovnaký názov pre dve služby.
- **U18 – späť (malý).** „Zobraziť všetko“ ukončí MainActivity a „Prepnúť na zobrazenie priečinkov“ vytvorí novú. MapActivity má parent PeopleActivity, PhotoGrid parent MapActivity, aj keď sa otvárajú zo Spomienok alebo Domova. SearchActivity potrebuje 2× šípku pri neprázdnom texte. Back v Porovnávači ruší postupne 4 vrstvy.
- **U19 – mŕtve a zbytočné (malý).** HiddenFoldersActivity je na Android 16 nedostupná. Nepoužívaný menu_included_folders.xml. „Ručná adresa (ladenie)“ je viditeľná pre všetkých. PortraitPhotosAdapter je zavádzajúci názov.
- **U20 – ikony (malý).** Emoji (🧹 🕰️ 👤 🗺️ 📄 ✨ 🔁 🔎) na Domove a Preskúmať vs. vektory v BN a prehliadači. TextSelect má ako ikonu kopírovania ic_menu_save.
- **U21 – pojmy (malý).** „Špeciálne fotky“ nie je pojem appky (Pohyblivé fotky, Sféra). „Podobné a duplikáty“ = „Podobné“ = „Na upratanie“. „Miesta“ = „Mapa (výber)“ = „Galéria+“. „Prepojiť / spárovať / synchronizovať / rodina“. Štyri riadky o jednom procese (Spracovanie, Automatické, Profil, Výkon). „Zálohovať osoby“ / „Automatická záloha“ / „Exportovať obľúbené“ / „Exportovať nastavenia“ v dvoch sekciách.
- **U22 – spustenie bez potvrdenia (malý).** Ťuk na riadok stavu na Domove spustí foreground službu TASK_ALL (MainActivity r. 701) bez potvrdenia a môže stiahnuť CLIP model. Opakovaný ťuk na spúšťač v Pokročilých nástrojoch službu zastaví, tiež bez potvrdenia.

### Takmer rovnaké obrazovky (kandidáti na zlúčenie)
- Domov + Preskúmať → jeden rozcestník.
- Posledné + MediaActivity „Zobraziť obsah všetkých priečinkov“ → jedna chronologická mriežka všetkého s jedným výberovým menu.
- Docs + Special + PhotoGrid + Hľadanie osôb (výsledky) → jedna „mriežka zoznamu“ s titulkom, filtrom a rovnakým CAB (už zdieľajú activity_docs a PhotoPathsAdapter).
- SearchActivity + PeopleSearchActivity + pole v Docs → jedno hľadanie s filtrami.
- Included/Excluded/HiddenFoldersActivity → jedna „Viditeľnosť priečinkov“ (Skryté na Android 10+ vypustiť).
- ViewPagerActivity + PhotoVideoActivity → jeden prehliadač s režimom „jedna fotka“.
- VideoPlayerActivity + VideoFragment → jedno ovládanie videa.
- Karta osoby (režim Potvrď a Návrhy) + FaceTaggingActivity (Návrhy) → jedno „Potvrdiť tváre osoby“.
- Changelog obrazovka + commons „Čo je nové“ dialóg → jedno.

## 4. Duplicity funkcií

1. Spomienky: karta Domova, dlaždica Domova, karta Preskúmať.
2. Ľudia, Dokumenty, Miesta: dlaždica Domova a karta Preskúmať.
3. Podobné a duplikáty: karta Na upratanie (Domov) a karta Podobné (Preskúmať), s inou záložkou a iným správaním pri chýbajúcom indexe.
4. Hľadanie: pole Domova, Hľadať čokoľvek, lupa Main (priečinky), lupa Media, odkaz „Prepnúť na vyhľadávanie súborov…“, PeopleSearch, pole Dokumentov.
5. Fotoaparát: ikona Main (always), ⋮ Media, dlaždica Domova. Sféra len v ⋮ Main.
6. Obľúbené: dlaždica Domova, virtuálny priečinok, akcia v CAB a v prehliadači.
7. Kôš: ⋮ Main, ⋮ Media, virtuálny priečinok, Nastavenia (Vyprázdniť), CAB priečinkov (Vyprázdniť).
8. Zoradenie priečinkov: FolderSort (Domov) a ChangeSortingDialog (⋮ Priečinky), dve nezávislé hodnoty.
9. Zoznam priečinkov: top N na Domove a stránka Priečinky.
10. Všetky fotky: Posledné a Zobraziť obsah všetkých priečinkov.
11. Akcie prehliadača: horná lišta, spodná lišta, ⋮.
12. Poloha: Zobraziť na mape (systém), Info panel, MapActivity, ikona Miesta v Ľuďoch.
13. OCR: ⋮ Zobraziť text OCR, Live Text podržaním, Dokumenty, OCR v hľadaní.
14. Prehliadače: ViewPager, PhotoVideo, SphereViewer, VideoPlayer + VideoFragment.
15. Spracovanie knižnice: riadok stavu Domova, Uvítanie, karta Na upratanie (bez indexu), riadok v Nastaveniach, 11 spúšťačov v Pokročilých nástrojoch, Mapa a Špeciálne (vlastný sken).
16. Server pre PC: riadok v Nastaveniach a tlačidlo vo Fotoaparáte pre PC.
17. Priradenie tváre: Presunúť k inej osobe, Priradiť k osobe, Toto je <meno>, DecideFacesDialog, Označiť osoby z Info panela.
18. Zálohy: Zálohovať osoby, Automatická záloha, Obnoviť osoby, Obnoviť zo zálohy, DataSafetyUi obnova, Export obľúbených, Export nastavení.
19. Nastavenia a O aplikácii: ⋮ Main, ⋮ Media, ikona v prehliadači.
20. Orezanie: EditActivity (CROP) a SetWallpaperActivity.
21. Dialógy povolení k súborom: AllFilesPermissionDialog, GrantAllFilesDialog, StoragePermissionRequiredDialog. Resize: ResizeDialog a ResizeMultipleImagesDialog. Uloženie: SaveAsDialog a ResizeWithPathDialog.
22. Čo je nové: commons dialóg po aktualizácii a ChangelogActivity.
23. Lišta „Späť“ po mazaní: zoznam skupín (10 s) a porovnávač (8 s), inde nie je.
