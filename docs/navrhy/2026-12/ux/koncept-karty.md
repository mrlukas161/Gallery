# Koncept „Štyri karty dole": Fotky · Priečinky · Hľadať · Viac

Galéria+ 0.68.0 (rel-0.68). Návrh vychádza z mapy `diag/ux/mapa.md` a z kódu (len čítanie, v repozitári sa nič nemenilo).

## 0. Najprv zvuk Sféry (Lukášova sťažnosť, nezávislé od konceptu)

Toto je to, na čo sa Lukáš pýtal, a nesúvisí s kartami. Má ísť ako prvé, napríklad do 0.68.1 (etapa E0):
- `sphere/SphereCaptureActivity.kt` `feedback()` (r. 564–571, volá sa z r. 547): pri bodoch nechať len haptiku. Cvaknutie zahrať len pri spúšti alebo „Hotovo“ a len keď `AudioManager.ringerMode == RINGER_MODE_NORMAL` alebo `MediaActionSound.mustPlayShutterSound()` (API 33+).
- `pccamera/PcCameraActivity.kt` `onShutter()` (r. 384–388): rovnaká podmienka.
- Prepínač „Zvuk spúšte“ v Nastaveniach → Galéria+ (predvolene zapnutý, ale vždy s rešpektovaním tichého režimu).

## 1. Princíp

Hlavná obrazovka má práve štyri karty a každá má jednu úlohu:

| Karta | Otázka, na ktorú odpovedá | Obsah |
|---|---|---|
| **Fotky** | „Čo som fotil?“ | Pás Spomienok hore. Pod ním chronologická mriežka všetkého (dnešné Posledné). Na konci riadok „Staršie fotky ›“. |
| **Priečinky** | „Kde to mám uložené?“ | Riadok **Zbierky** hore: Obľúbené, Dokumenty, Pohyblivé fotky, Sféry, Kôš. Pod ním dnešná mriežka priečinkov. |
| **Hľadať** | „Nájdi mi…“ | Skutočné pole hľadania hore. Pod ním riadok **Ľudia** (tváre), „Označiť tváre (N)“, karta **Miesta** a čipy Text, Predmet, Dátum, QR. |
| **Viac** | „Čo appka robí a ako ju ovládam“ | Spracovanie knižnice (stav a detail po úlohách), Podobné a duplikáty, Server pre PC, Fotoaparát pre PC, Prepojený telefón, Sféra, Zálohy, Aktualizácia, Nastavenia, O aplikácii. |

Pravidlá konceptu:
1. **Každý cieľ má jedno miesto.** Nič nie je na dvoch kartách. Výnimkou je Fotoaparát: ikona v hornej lište zostáva, lebo je to štandard.
2. **Domov a Preskúmať zanikajú.** Ich obsah sa rozdelí do kariet podľa tabuľky v kap. 3. Najprv dostane každá položka nové miesto, až potom zanikne staré.
3. **Nastavenia obsahujú len voľby.** Funkcie (spustiť, zálohovať, spárovať, skontrolovať) sú vo Viac.
4. **Lupa v lište znamená filter na danej karte.** Na Priečinkoch filtruje priečinky, v priečinku filtruje ten priečinok. Hľadanie v celej knižnici je len karta Hľadať. Lupa ťa už nikdy nepresunie na inú kartu.
5. Zvyklosti ostávajú: dlhé podržanie = výber, mazanie cez Kôš a ConfirmationDialog, šípka späť, `setupEdgeToEdge`, `updateTextColors`, dialógy cez `getAlertDialogBuilder` a `setupDialogStuff`. Na pozadí nič trvalo nebeží: karty čítajú hotové dáta z databáz len pri zobrazení a s brzdou. Zamknuté a vylúčené priečinky sa filtrujú cez `helpers.Visibility` vo všetkých nových pásoch (Spomienky, tváre, počty Zbierok).
6. **Databázy sa nemenia.** Mení sa len rozloženie, navigácia a SharedPreferences (`start_page`, počty stĺpcov), vždy s migráciou.

### Overené v kóde (východiská)
- Stránky hlavnej obrazovky sú štyri pohľady v `activity_main.xml` (`page_home`, `directories_holder`, `page_recent`, `page_explore`) v `MyViewPager`. `MainPagesAdapter` iba vracia pohľady. Konštanty sú `PAGE_HOME=0`, `PAGE_FOLDERS=1`, `PAGE_RECENT=2`, `PAGE_EXPLORE=3`. Stránky sa dajú vymeniť bez prepisovania kódu priečinkov.
- Spodnú lištu definuje `res/menu/menu_bottom_nav.xml` a obsluhuje ju `MainActivity.setupPages()` (r. 405–502). Prepínanie stránok je v `onPageSelected`.
- Obrazovka po spustení je uložená ako **index** `start_page` (int 0–3) v prefs `galeria_faces`. Číta sa v MainActivity r. 486 a 1352 a zapisuje v SettingsActivity r. 1385–1394. Pri preusporiadaní treba migráciu.
- Pri výbere súboru pre inú appku (`mIsThirdPartyIntent`) sa spodná lišta skryje a zostane len PAGE_FOLDERS (r. 479–482). Táto väzba musí ostať.
- Posledné majú strop 3000 položiek (MainActivity r. 1126–1127).
- DocsActivity, SpecialActivity, PhotoGridActivity, MemoriesActivity, PeopleSearchActivity a PersonActivity už zdieľajú `PhotoPathsAdapter` a väčšinou aj `activity_docs.xml`. Zlúčiť ich do jednej mriežky je preto technicky lacné.
- SearchActivity hľadá cez `SmartSearch.extraPaths()` (OCR, QR, mená, CLIP) a filtruje `Visibility.isVisible()`. Zatiaľ nemá režimy ani čipy.
- SpecialActivity pri otvorení skenuje knižnicu. Zbierky „Pohyblivé fotky“ a „Sféry“ preto nesmú pri zobrazení karty spúšťať sken. Počet sa ukáže len z hotovej cache, inak bez čísla.
- V tomto kontajneri nie je Android SDK (`ANDROID_HOME` je prázdne, pozri úlohu č. 1). Kompilácia a unit testy preto pobežia až v prostredí so SDK. Tu sa dá urobiť len statická kontrola XML a odkazov.

## 2. Navigácia po zmene

```
Spodná lišta: [Fotky] [Priečinky] [Hľadať] [Viac]      (predvolená úvodná: Priečinky, ako dnes)

Horná lišta (MySearchMenu, jedna pre všetky karty, obsah podľa karty)
  Fotky      : Fotoaparát | ⋮ Stĺpce, Zobraziť obsah všetkých priečinkov
  Priečinky  : lupa = filter priečinkov | Fotoaparát | ⋮ Zoradiť, Filter, Stĺpce, Zmeniť zobrazenie,
               Dočasne zobraziť vylúčené, Nový priečinok, Predvolený priečinok
  Hľadať     : bez lupy (pole je v obsahu karty)
  Viac       : len titulok

Fotky
  ├─ pás Spomienok (vodorovný) → ťuk = mriežka spomienky (s názvom)   │ „Všetky ›“ → MemoriesActivity
  ├─ mriežka (PhotoPathsAdapter, cab_photo_paths) → ViewPager
  └─ koniec: „Staršie fotky ›“ → MediaActivity(SHOW_ALL)
Priečinky
  ├─ Zbierky: Obľúbené · Dokumenty · Pohyblivé fotky · Sféry · Kôš   → jedna mriežka zoznamu (E6) / MediaActivity
  └─ mriežka priečinkov (DirectoryAdapter, cab_directories) – bez zmeny
Hľadať
  ├─ pole „Hľadať osobu, text, miesto alebo predmet…“ → SearchActivity (kurzor v poli, klávesnica hore)
  ├─ čipy: Osoby · Text · Predmet · Dátum · QR → SearchActivity v danom režime (E5)
  ├─ Ľudia: 8 najčastejších tvárí → PersonActivity │ „Všetci ›“ → PeopleActivity │ „Označiť tváre (N)“ → FaceTagging
  └─ Miesta: karta s počtom fotiek s polohou → MapActivity
Viac
  ├─ Spracovanie knižnice: stav, % a detail po úlohách priamo na karte; [Spustiť] → ConfirmationDialog
  ├─ Upratovanie: Podobné a duplikáty (počet skupín) → CompareListActivity · Kôš → MediaActivity(Kôš)
  ├─ Prepojenia: Server pre PC (prepínač + odkaz) · Fotoaparát pre PC · Prepojený telefón → Pairing
  ├─ Fotenie: Sféra → SphereCaptureActivity
  ├─ Zálohy: Zálohovať osoby teraz · Automatická záloha · Obnoviť
  └─ Aplikácia: Skontrolovať aktualizácie · Čo je nové · Nastavenia · O aplikácii
```

## 3. Čo z dnešných stránok ostane a kam sa presunie

| Dnešná položka | Kam | Etapa |
|---|---|---|
| Domov: pole hľadania | Hľadať, pole hore | E2 |
| Domov: karta Na upratanie | Viac → Podobné a duplikáty (s počtom). Bez indexu sa spracovanie nespustí potichu, ale cez potvrdenie. | E3 |
| Domov: karta Spomienka a dlaždica Spomienky | Fotky, pás Spomienok | E3 |
| Domov: dlaždica Ľudia | Hľadať, riadok Ľudia | E2 |
| Domov: dlaždica Dokumenty | Priečinky → Zbierky → Dokumenty | E3 |
| Domov: dlaždica Miesta | Hľadať → Miesta | E2 |
| Domov: dlaždica Fotoaparát | ikona v hornej lište (už existuje) | – |
| Domov: dlaždica Obľúbené | Priečinky → Zbierky → Obľúbené | E3 |
| Domov: riadok stavu spracovania | Viac → Spracovanie knižnice (stav a detail). Počas behu bodka na ikone Viac. | E3 |
| Domov: hlavička „Priečinky · zoradenie“ (FolderSort) | zaniká, platí len Zoradiť na Priečinkoch | E4 |
| Domov: zoznam top priečinkov | zaniká, celá karta Priečinky | E4 |
| Preskúmať: Spomienky | Fotky (pás) | E3 |
| Preskúmať: Ľudia, Miesta, Hľadať čokoľvek | Hľadať | E2 |
| Preskúmať: Dokumenty | Priečinky → Zbierky | E3 |
| Preskúmať: Špeciálne fotky | Priečinky → Zbierky → Pohyblivé fotky, Sféry (HDR, RAW a panorámy cez filter v mriežke) | E3 |
| Preskúmať: Podobné | Viac → Podobné a duplikáty | E3 |
| Posledné | karta Fotky (premenovaná, s pásom Spomienok) | E3 |
| Priečinky | karta Priečinky (bez zmeny + Zbierky) | E3 |
| ⋮ Sféra 360° | Viac → Sféra | E3 (z ⋮ zmizne v E4) |
| ⋮ Otvoriť kôš | Priečinky → Zbierky → Kôš a Viac → Kôš | E3 (z ⋮ zmizne v E4) |
| ⋮ Nastavenia, O aplikácii (hlavná obrazovka) | Viac. V MediaActivity a prehliadači ostávajú. | E4 |
| Ikona „Zobraziť obsah všetkých priečinkov“ | Fotky ⋮ a riadok „Staršie fotky ›“ | E4 |
| Nastavenia: Spracovanie knižnice, Pokročilé nástroje, Server pre PC, Fotoaparát pre PC, Prepojiť telefón, zálohy, aktualizácia, Čo je nové | Viac. V Nastaveniach ostanú len voľby (Výkon, Automaticky, Profil, Automatická záloha – interval…). | E3 (pridanie) a E4 (odstránenie z Nastavení) |

## 4. Etapy

Každá etapa sa dá vydať samostatne. Starý vstup zmizne až v etape, ktorá nasleduje po tej, v ktorej dostal náhradu.

### E0 – Zvuk spúšte (S, riziko nízke)
- **Zmeny:** `sphere/SphereCaptureActivity.kt` (`feedback()`), `pccamera/PcCameraActivity.kt` (`onShutter()`), nový malý pomocník `helpers/ShutterSound.kt` (rozhodnutie podľa ringerMode, `mustPlayShutterSound` a prefs), riadok „Zvuk spúšte“ v `activity_settings.xml` a `SettingsActivity`, nový reťazec.
- **Tu (bez telefónu):** kompilácia a unit test rozhodovacej funkcie (vstup ringerMode, mustPlay, voľba → hrať áno alebo nie), `xmllint`.
- **Na telefóne:** Xiaomi 15 v tichom a vibračnom režime pri guli s mnohými bodmi a pri Fotoaparáte pre PC. POCO F8 pre kontrolu. Ak HyperOS vynucuje zvuk spúšte (napríklad podľa regiónu), `mustPlayShutterSound()` to povie.

### E1 – Príprava bez viditeľnej zmeny (S, riziko nízke)
- **Zmeny:**
  - nový `helpers/MainTabs.kt`: enum `MainTab {PHOTOS, FOLDERS, SEARCH, MORE}`, kľúč `start_tab` (String) a funkcia `migrateStartPage(oldInt)`: 0 Domov → SEARCH, 1 Priečinky → FOLDERS, 2 Posledné → PHOTOS, 3 Preskúmať → SEARCH. Pôvodný `start_page` sa ponechá kvôli prechodu späť na staršiu verziu.
  - nový `helpers/Destinations.kt`: jediné miesto s intentmi na Ľudí, Dokumenty, Miesta, Spomienky, Špeciálne, Podobné, Kôš, Sféru, Server pre PC, Pairing a Hľadanie. Domov, Preskúmať a Nastavenia ich začnú volať, takže presun neskôr znamená len presunúť tlačidlo.
  - lupa na hlavnej obrazovke na stránkach Domov, Posledné a Preskúmať otvorí SearchActivity namiesto tichého prepnutia na Priečinky (MainActivity r. 1479–1481).
- **Tu:** kompilácia, unit testy `migrateStartPage` (všetky hodnoty aj neplatné), grep, že žiadna dlaždica nevolá `Intent(this, XActivity)` mimo `Destinations`.
- **Na telefóne:** že každá dlaždica a karta otvára to isté ako predtým (rýchly preklik).

### E2 – „Preskúmať“ sa mení na „Hľadať“ (M, riziko stredné)
- **Zmeny:** `res/layout/page_explore.xml` sa prepíše na `page_search.xml` (pole, riadok Ľudia, Označiť tváre (N), Miesta a dočasne aj zvyšné karty Preskúmať: Dokumenty, Špeciálne, Podobné, Spomienky, aby nič nezmizlo). `menu_bottom_nav.xml`: `nav_explore` dostane titulok „Hľadať“ a ikonu lupy. `MainActivity` dostane nový `refreshSearchTab()` namiesto `refreshExploreCounts()`: číta top osoby z databázy tvárí len na čítanie, s brzdou ako `refreshHome` a filtrom `Visibility`. Reťazce. Odporúčané: logiku stránky vytiahnuť do `pages/SearchPage.kt`, aby MainActivity (2776 r.) ďalej nerástla.
- **Tu:** kompilácia, `xmllint`, kontrola, že všetky ID z `page_explore` použité v MainActivity buď existujú, alebo sú odstránené (grep `pageExplore.`). Unit test výberu top osôb, ak sa vytiahne do čistej funkcie (zoradenie, vylúčenie skrytých a zamknutých).
- **Na telefóne:** že tváre v riadku Ľudia nikdy neukážu fotku zo zamknutého alebo vylúčeného priečinka. Rýchlosť prepnutia karty pri veľkej knižnici. Tmavý režim.

### E3 – Fotky, Zbierky a karta Viac (L, riziko stredné)
- **Zmeny:**
  - `page_recent.xml`: pás Spomienok hore (`MemoriesAdapter` vo vodorovnom `RecyclerView`) a riadok „Staršie fotky ›“ na konci. `nav_recent` dostane titulok „Fotky“.
  - `activity_main.xml` → `directories_holder`: riadok Zbierky nad mriežkou (Obľúbené, Dokumenty, Pohyblivé fotky, Sféry, Kôš) cez `Destinations`. Počty len z cache, bez skenu.
  - nový `res/layout/page_more.xml` a `pages/MorePage.kt`, ktorý nahradí obsah `page_home` (pohľad zostáva na indexe 0, aby PICK režim a `start_page` ostali platné). `nav_home` dostane titulok „Viac“ a ikonu menu. Spracovanie knižnice so stavom po úlohách. Dnešný detail z dlhého podržania riadku v Nastaveniach je tu vidieť hneď. Spustenie je cez ConfirmationDialog (rieši U22).
  - logiku zo SettingsActivity (Server pre PC, zálohy, aktualizácia, Pairing) vytiahnuť do pomocníkov (`PcServerControl`, `PeopleBackupActions`, `UpdateActions`), ktoré volajú Nastavenia aj Viac. V Nastaveniach riadky v tejto etape **ostávajú**.
  - poradie v lište: Fotky, Priečinky, Hľadať, Viac. Mení sa len poradie položiek v menu a mapovanie ID na stránku, indexy stránok sa nemenia.
  - prvé spustenie po aktualizácii: jednorazový pás na karte Viac „Domov a Preskúmať sme rozdelili do kariet“ s tlačidlom Rozumiem. Je to pás, nie dialóg.
- **Tu:** kompilácia, `xmllint`, unit testy pomocníkov vytiahnutých zo SettingsActivity (napríklad poradie a formát stavu spracovania, ak je v `IndexProgress`; test už existuje: `IndexProgressTest`). Grep, že každá položka z tabuľky v kap. 3 má volanie v novom layoute.
- **Na telefóne:** šírka popisov v spodnej lište (4 × slovenské slová na 6,3″), počty bez skenu, bodka počas spracovania, že Viac nespúšťa nič samo.

### E4 – Upratanie duplicít (M, riziko stredné, mení zvyky)
- **Zmeny:** z `page_more` zmiznú posledné zvyšky Domova (FolderSort a top priečinky), takže `FolderSortDialog` a jeho prefs sa prestanú používať (zostanú v súbore kvôli spätnému prechodu). Z `page_search` zmiznú dočasné karty Dokumenty, Špeciálne, Podobné a Spomienky (majú už nové miesto z E3). `menu_main.xml`: preč Sféra, Otvoriť kôš, Nastavenia, O aplikácii, Viac appiek (sú vo Viac). „Zobraziť obsah všetkých priečinkov“ sa presunie do ⋮ na Fotkách. `SettingsActivity` a `activity_settings.xml`: odstránia sa riadky funkcií. Namiesto nich bude jeden riadok „Nástroje sú v karte Viac ›“ a hľadanie v Nastaveniach pri slovách server, záloha, aktualizácia, spárovať ponúkne skok do Viac. Nastavenie „Obrazovka po spustení“ ponúkne nové 4 karty a zapisuje `start_tab`.
- **Tu:** kompilácia, grep, že nijaké odstránené ID sa nepoužíva, a že v `strings*.xml` nie sú osirelé reťazce (iba upozornenie). Unit test `start_tab`.
- **Na telefóne:** prechod 0.68 → nová verzia so zachovanou obrazovkou po spustení. Hľadanie v Nastaveniach.

### E5 – Jedno hľadanie s čipmi (L, riziko stredné)
- **Zmeny:** `SearchActivity` dostane extra `mode` a riadok čipov pod lištou: Všetko · Osoby · Text · Predmet · Dátum · QR. Režim Osoby prevezme logiku `PeopleSearchActivity` (A/ALEBO, dátum cez `getAlertDialogBuilder` namiesto systémového DatePickera). Režim Text robí to, čo pole v Dokumentoch. `PeopleSearchActivity` a pole v `activity_docs` sa stanú presmerovaním do SearchActivity s príslušným režimom. Ikona Hľadať osoby v Ľuďoch zostáva, ale otvorí SearchActivity(Osoby). Zhoda mien sa zjednotí v `SmartSearch` (dnes podreťazec oproti celému slovu). Odkaz „Prepnúť na vyhľadávanie súborov…“ pod lupou Priečinkov zmizne.
- **Tu:** kompilácia a **unit testy `SmartSearch`** na zhodu mien (diakritika, ohýbanie, podreťazec), na čistú časť skladania dopytu podľa režimu a na filter `Visibility` (už existuje vzor v `helpers` testoch).
- **Na telefóne:** rýchlosť CLIP po prepnutí čipu, správanie späť (dnes 2× šípka, cieľ je 1×), klávesnica na HyperOS.

### E6 – Jedna mriežka zoznamu (L, riziko stredné)
- **Zmeny:** nová `CollectionActivity` (na `activity_docs.xml` a `PhotoPathsAdapter`) s režimami DOCS, SPECIAL(kind), MEMORY, MAP_CLUSTER, PATHS. DocsActivity, SpecialActivity a PhotoGridActivity zostanú v manifeste jednu verziu ako tenké presmerovania. `cab_photo_paths.xml` dostane chýbajúce akcie z `cab_media`: Poslať do prepojeného telefónu, Odkaz, Zmeniť veľkosť. Jeden kľúč počtu stĺpcov pre všetky mriežky zoznamu s migráciou z `docs_columns`, `special_columns`, `grid_columns`, `recent_columns`, `search_columns` (prefs, nie DB). Titulok vždy názov (napríklad názov spomienky, nie „Fotiek: N“). Filter sa volá podľa toho, čo filtruje.
- **Tu:** kompilácia, unit test migrácie stĺpcov, test, že `PhotoPathsAdapter` mapuje všetky položky `cab_photo_paths` (grep ID oproti `actionItemPressed`).
- **Na telefóne:** mazanie z každej zbierky ide do Koša s potvrdením, Poslať do prepojeného telefónu z Dokumentov, späť zo Spomienky vedie na Fotky.

Voliteľne neskôr (mimo konceptu kariet): Kôš pre mazanie priečinkov, odstránenie „Preskočiť potvrdenie mazania“, jedna „Viditeľnosť priečinkov“ namiesto troch obrazoviek, zlúčenie PhotoVideoActivity do prehliadača.

## 5. Ťuknutia pred a po

Počíta sa od spustenia appky na predvolenej obrazovke **Priečinky** (pred aj po). Písanie textu sa neráta.

| Úloha | Pred | Po | Nová cesta |
|---|---|---|---|
| Fotky osoby X | 3 | 2 | Hľadať → tvár v riadku Ľudia (inak Hľadať → pole + meno = 2) |
| Doklad alebo text na fotke | 2 | 2 | Hľadať → pole + text (alebo čip Text = 3) |
| Predmet „mikroskop“ | 2 | 2 | Hľadať → pole (alebo čip Predmet = 3, CLIP hneď) |
| Fotky z miesta na mape | 4 | 4 | Hľadať → Miesta → klaster → fotka |
| Spomienky | 3 | 2 | Fotky → spomienka v páse (1, ak je úvodná karta Fotky) |
| Nájsť a zmazať duplikáty | 5 | 5 | Viac → Podobné a duplikáty → podrž → Ponechať najlepšiu → potvrdiť |
| Označiť neznáme tváre | 7 | 6 | Hľadať → Označiť tváre (N) → tváre → Priradiť → osoba → OK |
| Obnoviť fotku z Koša | 5 | 4 | Zbierky → Kôš → podrž → ⋮ → Obnoviť (3, ak je Obnoviť v lište výberu) |
| Obľúbené | 2 | 1 | Zbierky → Obľúbené |
| Poslať fotku do prepojeného telefónu | 4 | 4 | bez zmeny, ale po E6 aj z Fotiek, Dokumentov a Hľadania |
| Spárovať telefón (prvýkrát) | 6–8 | 2 | Viac → Prepojený telefón |
| Spustiť Server pre PC | 3 | 2 | Viac → prepínač Server pre PC |
| Spustiť Fotoaparát pre PC | 4 | 3 | Viac → Fotoaparát pre PC → Spustiť server (2, ak server beží) |
| Vidieť stav spracovania knižnice | 2 (detail 3) | 1 | Viac (stav aj detail po úlohách na karte) |
| Spustiť spracovanie knižnice | 2 | 3 | Viac → Spustiť → potvrdiť (potvrdenie pribudlo zámerne, U22) |
| Odfotiť Sféru a pozrieť si ju | 5 | 5 | Viac → Sféra → spúšť → Hotovo → Zobraziť |
| Pozrieť si staršiu Sféru | 3 | 2 | Zbierky → Sféry → guľa (otvorí rovno prezeranie gule) |
| Záloha osôb | 4 | 2 | Viac → Zálohovať osoby teraz |
| Zamknúť priečinok | 4 | 4 | bez zmeny (podrž → ⋮ → Zamknúť) |
| Vylúčiť priečinok | 4 | 4 | bez zmeny |
| Zoradenie alebo veľkosť mriežky | 3 | 3 | bez zmeny, ale už len jedno zoradenie priečinkov |
| Skontrolovať aktualizáciu | 4 | 3 | Viac → Skontrolovať aktualizácie → potvrdiť |

Do 2 ťuknutí sa po zmene dostaneš na všetky ciele navigácie: Ľudia, Spomienky, Miesta, Dokumenty, Pohyblivé fotky, Sféry, Kôš, Podobné, Server pre PC, Prepojený telefón, Zálohy, Nastavenia. Viac ťuknutí ostáva len tam, kde je dlhý samotný úkon na obrazovke (duplikáty, tváre, mapa, Sféra).

## 6. Čo zanikne alebo sa zlúči

- **Stránka Domov** zanikne. Jej pohľad na indexe 0 sa stane kartou Viac a obsah sa rozdelí podľa kap. 3.
- **Stránka Preskúmať** sa zmení na kartu Hľadať.
- **Stránka Posledné** sa premenuje na kartu Fotky a pribudne do nej pás Spomienok.
- **Zoznam top priečinkov a FolderSort na Domove** zaniknú. Ostane jedno zoradenie priečinkov.
- **PeopleSearchActivity** sa zlúči do SearchActivity (čip Osoby).
- **Pole hľadania v Dokumentoch** sa zlúči do SearchActivity (čip Text).
- **Lupa hlavnej obrazovky ako globálne hľadanie** a odkaz „Prepnúť na vyhľadávanie súborov…“ zaniknú. Lupa ostane len ako filter priečinkov.
- **DocsActivity, SpecialActivity a PhotoGridActivity** sa zlúčia do jednej mriežky zoznamu CollectionActivity.
- **Riadky funkcií v Nastaveniach** sa presunú do karty Viac: Spracovanie, 11 spúšťačov, Server pre PC, Fotoaparát pre PC, Prepojiť telefón, zálohy, aktualizácia, Čo je nové.
- **Položky ⋮ hlavnej obrazovky** sa presunú do Viac a do Zbierok: Sféra, Otvoriť kôš, Nastavenia, O aplikácii a Viac appiek.
- **Ikona „Zobraziť obsah všetkých priečinkov“** odíde z hlavnej lišty do ⋮ na Fotkách a do riadku „Staršie fotky ›“. MediaActivity(SHOW_ALL) ostáva.
- **Karta „Na upratanie“ a karta „Podobné“** sa zlúčia do jedného riadku Viac → Podobné a duplikáty.

Ostávajú ako samostatné obrazovky druhej úrovne: PeopleActivity, PersonActivity, FaceTagging, MapActivity, MemoriesActivity (zoznam všetkých), CompareList a Comparator, SearchActivity, MediaActivity, prehliadače, Nastavenia, PcCamera, Pairing a Sféra.

Bilancia: 36 obrazoviek klesne asi na 32. Z 18 vstupov na hlavnej obrazovke (4 stránky, 13 dlaždíc a kariet, 11 položiek ⋮) ostanú 4 karty, každá s jedným vstupom na cieľ. Duplicity 1, 2, 3, 4 (čiastočne), 5, 7, 8, 9, 10 a 16 z mapy zaniknú.

## 7. Slabiny konceptu (úprimne)

1. **Počet obrazoviek takmer neklesne.** Ľudia, Mapa, Spomienky, Podobné aj Hľadanie ostávajú samostatné obrazovky, len majú jeden vstup. Vložiť ich priamo do kariet (napríklad živé hľadanie alebo mapu v karte) by si vyžadovalo prepísať MainActivity na fragmenty. To je XL práca s vysokým rizikom, preto ju koncept nenavrhuje. Pocit „samé prekliky“ sa zmenší, ale nezmizne.
2. **„Viac“ je šuplík na všetko.** Hrozí, že sa z neho stanú druhé Nastavenia. Treba prísne pravidlo: vo Viac sú len veci, ktoré niečo robia, a nanajvýš 6 skupín.
3. **Pole v karte Hľadať je stále len tlačidlo.** Otvorí SearchActivity. Je to o jeden prechod obrazovky viac, než by malo skutočné hľadanie vložené do karty. Riešenie (SearchPage s vlastným `MySearchMenu`) je ďalšia L etapa.
4. **MainActivity má 2776 riadkov.** Tri nové stránky so živými dátami (tváre, stav spracovania, prepínač servera) ju ďalej nafúknu. Bez vytiahnutia stránok do vlastných tried (`pages/*Page.kt`) rastie riziko regresií v kóde priečinkov a v režime výberu pre inú appku.
5. **Zmena zvykov.** Lukáš prichádza o Domov a Preskúmať. Kto mal úvodnú obrazovku Domov, skončí na Hľadať, čo nemusí sedieť. Pomáha pás s vysvetlením a migrácia `start_page`, ale prvé dni bude hľadať.
6. **Úkony na obrazovkách sa neskracujú.** Duplikáty (5), tváre (6), Sféra (5) a mapa (4) ostávajú dlhé. To sú problémy v samotných obrazovkách (U10, U4), nie v navigácii.
7. **Súkromie v nových pásoch.** Riadok tvárí, pás Spomienok a počty Zbierok sú nové miesta, kde môže presiaknuť fotka zo zamknutého alebo vylúčeného priečinka. Bez dôsledného `Visibility` a testu je to najväčšie riziko konceptu.
8. **Výkon pri prepínaní kariet.** `offscreenPageLimit = 3` drží všetky karty živé. Načítanie tvárí a spomienok pri každom prepnutí treba brzdiť. Pohyblivé fotky a Sféry nesmú spúšťať sken SpecialActivity, takže pred prvým otvorením budú bez počtu.
9. **Fotky majú strop 3000 položiek.** Názov „Fotky“ sľubuje všetko. Riadok „Staršie fotky ›“ je obchádzka, nie riešenie.
10. **Na telefóne sa nič neoverí.** V tomto prostredí nie je ani Android SDK. Kompilácia a unit testy predpokladajú vyriešenie úlohy č. 1. Vzhľad (dĺžka slovenských popisov v lište, HyperOS gestá, tmavý režim) sa dá overiť až na Xiaomi 15 a POCO F8.
11. **Etapy E3 a E4 sú dočasne duplicitné.** Medzi nimi sú funkcie aj v Nastaveniach aj vo Viac. Je to zámer kvôli spätnej kompatibilite, ale jednu verziu to zvýši nejednotnosť, na ktorú sa Lukáš sťažuje.
