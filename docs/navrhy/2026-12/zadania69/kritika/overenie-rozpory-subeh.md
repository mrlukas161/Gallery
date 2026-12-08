# overenie-rozpory-subeh
SÚHRN: Preveril som 14 nálezov proti zadaniam, rozhodnutiam, auditu a kódu na strome 796bd5fdc. FunctionMap z E0′ som čítal len cez `git show fc9e04859`, bez zásahu do wt69.

Platí
12 nálezov:
- **P2:** rozpory-subeh-2. Požiadavka „PRÁVE JEDNO miesto“ odporuje A4, A14 a dodatku e1a-1.
- **P3, ostatných 11:**
  - rozpory-subeh-1: závažnosť som znížil z P2,
lebo „až keď sú zelené, pokračuj“ vedie programátora opraviť kód.
  - rozpory-subeh-3: kľúč `switch_to_file_search` je vo values-sk, ktoré E1a nesmie meniť.
  - rozpory-subeh-5:
statický držiak prežíva v Robolectricu. MediaActivity nuluje prepínače len oneskorene v onStop a v onDestroy len pri `showAll`.
  - rozpory-subeh-7: platí čiastočne. Užitočný je
KDoc s príkladmi pre E1a a doplnenie MainActivity do DeletePatternTest. Vstup DeletePolicy je už opísaný primitívami.
  - rozpory-subeh-8, 9, 10, 11, 12 a 14.
  - rozpory-subeh-13:
platí čiastočne, lebo audit-4 r. 12 ConfirmationDialog už žiada.

Neplatia 2 nálezy:
- **rozpory-subeh-4:** riadky FunctionMap r. 11–14 overujú prepínače cez Config
(`it.config.temporarilyShowHidden`), nie cez prefs, takže po presune do pamäte ostanú platné.
- **rozpory-subeh-6:** A28 sa týka len karty Viac. V Nastaveniach ťuk počas behu cez
`launch()`/`canStart` spustí zvyšné úlohy, takže navrhnutá úprava by odobrala funkciu.

Ďalšie overené chyby som nenašiel. Mechanizmy skrytia riadkov v hľadaní Nastavení (E1a
`search_all_files`, E2a `skip_delete_confirmation`) sa nebijú, lebo filter rešpektuje riadky skryté samotnými nastaveniami (SettingsActivity.kt:972-984).

Neoveril som:
- či lint
pri nových kľúčoch commons vo `values/` (nález 12) ohlási chýbajúce preklady,
- obsah tela budúceho ActivityPatternTest, teda či kontroluje volanie v súbore aktivity alebo inak.

## rozpory-subeh-1 platí=True P3
PREČO: Tvrdenie sedí. MainActivity prejde ActivityPatternTestom len vďaka `updateTextColors(` v `updatePageColors`, ktorá farbí stránky Domov a Preskúmať (MA:732-733), a v
`refreshHomeFolders` (MA:964). `setupTopAppBar` nevolá. E1a krok 1 obe stránky ruší, `refreshHomeFolders` maže a karty nie sú aktivity, takže po čistom presune môže MainActivity
volanie stratiť. ActivityPatternTest aj rozšírený SlovakTextsTest (číta `values/strings_*.xml`, teda aj `strings_e1a.xml`) vzniknú až na vetve E2a, a E1a ich pred zlúčením nevidí.
Tvrdenie o „dvoch zákazoch“ je však prehnané: e1a-3 „až keď sú zelené, pokračuj“ programátora prirodzene vedie opraviť kód. Je to skôr nejasnosť než rozpor, preto P3. Úprava e1a-1
b. 2 je zbytočne návrhová. Stačí jedna veta v e1a-3, prípadne krátka poistka v e1a-1.
DÔKAZ: MainActivity.kt@796bd5fdc:725-735 (`updatePageColors` → `updateTextColors(binding.pageHome.root)`, `updateTextColors(binding.pageExplore.root)`), :964
(`refreshHomeFolders`), :182 `class MainActivity : SimpleActivity()`; e2a-3.md:105-107; SlovakTextsTest.kt:16-19 (`values/` súbory `strings_*`); SPOLOCNE.md:48; e1a-3.md:83-84,
89-90.
ÚPRAVA: e1a-3.md, odsek „Najprv“, za vetu „…až keď sú zelené, pokračuj.“ doplniť: „Po zlúčení sa na kód E1a prvýkrát uplatnia statické testy z E2a (ActivityPatternTest, rozšírené
DialogPatternTest a SlovakTextsTest aj nad `strings_e1a.xml`, DeletePatternTest). Ak zlyhajú, oprav kód alebo texty E1a v commite zlúčenia. Patrí to k tomuto zadaniu. Zoznamy
výnimiek nepredlžuj (napr. MainActivity musí sama volať `updateTextColors(` pre korene kariet).“ e1a-1.md bod 2 doplniť: „Farbenie kariet a lišty (dnes `updatePageColors`,
MA:725-750) ostáva v MainActivity a volá `updateTextColors(…)` nad koreňmi kariet, ktoré to potrebujú.“

## rozpory-subeh-2 platí=True P2
PREČO: Overené. Dodatok e1a-1 aj rozhodnutia A4 a A14 dávajú niektoré vstupy zámerne na viac kariet. Doslovné „PRÁVE JEDNO miesto“ v e1a-3 b. 4 im odporuje. Statický test napísaný
podľa tohto znenia by neprešiel, alebo by programátor vstup z jednej karty odstránil.
DÔKAZ: e1a-3.md:153 „každý z 62 vstupov … má PRÁVE JEDNO miesto podľa dodatku“; e1a-1.md:196 (r. 1 Priečinky filter + Fotky/Hľadať/Viac), :198-199 (r. 3, 4 Fotky, Priečinky), :202
(r. 11–12 ⋮ Fotky a Priečinky); rozhodnutia-ui.md A4 „viditeľné na kartách Fotky a Priečinky“, A14 „v ⋮ Priečinkov aj Fotiek“.
ÚPRAVA: e1a-3.md bod 4, prvá odrážka: nahradiť „má PRÁVE JEDNO miesto podľa dodatku v `e1a-1.md`“ textom: „má presne tie miesta, ktoré mu dáva dodatok v `e1a-1.md` (stĺpec „Po
kroku 2 / 3“). Vstupy, ktoré dodatok zámerne dáva na viac kariet (r. 1, 3, 4, 11–12), majú v tabuľke riadok pre každú kartu a žiadne z týchto miest neodstraňuj. Žiadny iný vstup
nesmie byť na dvoch miestach.“

## rozpory-subeh-3 platí=True P3
PREČO: Overené. Odkaz `directories_switch_searching` má text `@string/switch_to_file_search`, ktorého slovenská hodnota je vo `values-sk/strings.xml:30`. Tento súbor E1a meniť
nesmie. E1a číta A21 („odkaz „Hľadať v celej knižnici““) a nové texty smie dávať len do `strings_e1a.xml`, takže je pravdepodobné, že založí nový kľúč. Prepis z E2a (e2a-3 r. 13)
by tak zostal mŕtvy a vznikli by dva kľúče. Veta „Línia E1a ten istý kľúč použije“ je len v zadaní E2a, ktoré E1a nečíta. Používateľ by správny text dostal tak či tak, preto P3,
nie P2.
DÔKAZ: activity_main.xml@796bd5fdc:29-37 (`android:text="@string/switch_to_file_search"`); values-sk/strings.xml:30 „Prepnúť na vyhľadávanie súborov vo všetkých viditeľných
priečinkoch“; e1a-1.md:12-13 (nové kľúče len v strings_e1a.xml, values-sk/* nemeň); e1a-1.md:118-124 (o texte odkazu mlčí); e2a-3.md:47-48; rozhodnutia-ui.md A21.
ÚPRAVA: e1a-1.md bod 5 doplniť: „Text odkazu `directories_switch_searching` nemeň a nezakladaj preň nový kľúč: ostáva `@string/switch_to_file_search`, ktorý línia E2a prepíše na
„Hľadať v celej knižnici“ (A21). Na tvojej vetve preto znie po starom. Na snímkach (krok 2) to nehlás ani neopravuj, v zozname zmien použi nový názov.“

## rozpory-subeh-4 platí=False 
PREČO: Hlavné tvrdenie neplatí. Riadky FunctionMap r. 11–14 neoverujú uloženú hodnotu v prefs, ale vlastnosť `it.config.temporarilyShowHidden/Excluded` cez `configFlag`, a
`prepareActivity` ju nastavuje tiež cez Config. Po presune držiaka do pamäte (e2a-1 b. 5: „Config ich len sprostredkuje“) ostávajú tieto riadky platné bez úpravy. Mazanie
priečinkov vo FunctionMap riadok nemá. „Kopírovať adresu“ nie je zmena navigácie a dymový test novej obrazovky pokrýva SPOLOCNE pravidlo „Ku každej zmene obrazovky dymový test“.
Konflikty vo FunctionMap pri zlúčení už výslovne pomenúva e1a-3 „Najprv“ a E2a s E1a menia rôzne zoznamy riadkov (`settingsIndexing`/`settingsTools` oproti
`processing`/`mainMenu`). Riziko zmeny tvaru riadkov je špekulatívne.
DÔKAZ: git show fc9e04859:app/src/test/kotlin/org/fossify/gallery/ui/FunctionMap.kt:185, 194-204 (`configFlag("temporarilyShowHidden = true") { it.config.temporarilyShowHidden }`,
`prepareActivity = { it.config.temporarilyShowHidden = true }`), :136-183 vs :212-315 (oddelené zoznamy riadkov); e2a-1.md:92-95; e1a-3.md:87-89.
ÚPRAVA: 

## rozpory-subeh-5 platí=True P3
PREČO: Overené. Statický stav prežíva v sandboxe Robolectricu (výslovne to hovorí SmokeEnv). MainActivity prepínače nuluje v onDestroy, ktoré ActivityScenario.use spustí.
MediaActivity ich však nuluje len oneskorene (5 min) v onStop a v onDestroy len pri `showAll`. Test v albume, ktorý prepínač zapne (nový „Dočasne zobraziť vylúčené“ z e2a-2 b. 4),
by po prechode do pamäte nechal `true` pre ďalšie testy v tom istom sandboxe. Dnes to rieši vyčistenie prefs medzi testami. Výsledok testov viditeľnosti by potom závisel od
poradia.
DÔKAZ: SmokeEnv.kt@796bd5fdc:87-89 „…v Robolectricu pri každom teste (statický stav prežíva v tom istom sandboxe)“; MediaActivity.kt:309-330 (onStop postDelayed, onDestroy reset
len pri `config.showAll`); Constants.kt:136 `SHOW_TEMP_HIDDEN_DURATION = 300000L`; Config.kt:97-103 (dnes prefs); e2a-2.md:181-185.
ÚPRAVA: e2a-1.md bod 5 doplniť: „Držiak je statický stav procesu a v Robolectricu prežíva medzi testami. V `T/ui/SmokeEnv.setUp` ho vynuluj tou istou funkciou ako v teste „nový
proces“. Každý iný test, ktorý prepínač zapne, ho vynuluje v `@After`. Každý test tak začína s vypnutými dočasnými prepínačmi ako dnes s čistými prefs.“

## rozpory-subeh-6 platí=False 
PREČO: Fakt sedí: riadok v Nastaveniach beh nekontroluje (SA:1428-1451). Nejde však o chybu zadania a navrhnutá úprava by odobrala funkciu. A28 sa výslovne týka len karty Viac. V
Nastaveniach má ťuk počas behu zmysel: `TASK_ALL` cez `launch()` spustí úlohy, ktoré ešte nebežia (`canStart`), napríklad keď beží len rozpoznávanie textu spustené z Nastavení.
Rozpis tam už má vlastné gesto (podržanie, SA:1452-1455). Presmerovanie ťuku na `showIndexDetail` počas behu by v Nastaveniach zrušilo možnosť doplniť zvyšné úlohy a menilo by
správanie mimo rozsahu (SPOLOCNE pravidlo 7).
DÔKAZ: IndexingService.kt@796bd5fdc:187-194 (`TASK_ALL` → `launch(tasks…)`), :408-410 (`tasks.filter { canStart(it) }`); SettingsActivity.kt:1428-1455; rozhodnutia-ui.md A28
„**Viac v 0.69.0:** …“.
ÚPRAVA: 

## rozpory-subeh-7 platí=True P3
PREČO: Čiastočne platí. E1a krok 3 dostane podľa svojho zadania len súbor a test IndexStartFlow („podpis a príklady sú v jeho súbore a teste“). Príklad volania troch druhov štartu
však E2a-2 žiada len do výsledku pre vedúceho a IndexStartFlowTest testuje čistú rozhodovaciu funkciu, nie volanie z UI. Časť o DeletePolicy je slabšia: vstup v e2a-1 b. 1 je už
opísaný primitívami (počet skutočných, či je Kôš alebo Obľúbené, `useRecycleBin`), takže MainActivity ju zavolať vie. Užitočné je doplniť MainActivity do DeletePatternTest, keď ju
E1a-3 zapojí. Inak nič nestráži, že MainActivity rozhoduje cez DeletePolicy.
DÔKAZ: e1a-3.md:139 „podpis a príklady sú v jeho súbore a teste“; e2a-2.md:151-152 a :198 („Vo výsledku: presný podpis… s príkladom volania“); e2a-1.md:31-36 (vstup DeletePolicy),
:98-101 (DeletePatternTest bez MainActivity); DirectoryAdapter.kt@796bd5fdc:712-735 (do `listener?.deleteFolders` idú len skutočné, odomknuté priečinky).
ÚPRAVA: e2a-2.md bod 1, odrážka „Tenká časť s UI“ doplniť: „Nad verejným vstupom `IndexStartFlow` napíš KDoc s príkladom volania pre všetky tri druhy štartu (všetko, jedna úloha
`TASK_PHASH`, chýba len model). Línia E1a ho prečíta zo súboru, výsledok tvojho kroku neuvidí.“ e2a-1.md bod 1 doplniť: „DeletePolicy zavolá aj `MainActivity.deleteFolders` (zapojí
ju E1a v kroku 3). Má len zoznam skutočných priečinkov po filtri v DirectoryAdapter, preto vstup pre priečinky nesmie vyžadovať objekty `Directory`.“ e1a-3.md bod 3 doplniť:
„Pridaj MainActivity do zoznamu súborov v `DeletePatternTest`, ktoré sa musia pýtať DeletePolicy.“

## rozpory-subeh-8 platí=True P3
PREČO: Overené. Vzorový MainScreenSmokeTest používa `MainPagesAdapter.PAGE_FOLDERS`, ktoré E1a krok 1 ruší. Ak E2a napíše dymový test mazania priečinka podľa tohto vzoru, po
zlúčení sa testy neskompilujú. `compileFossDebugKotlin` z e1a-3 kompiluje len hlavný kód, chyba vyskočí až pri testoch. Nový súbor nespôsobí textový konflikt, a preto nie je v
zozname typických konfliktov. Programátor by to pri zelených testoch opravil, ale zbytočne až pri zlúčení.
DÔKAZ: MainScreenSmokeTest.kt@796bd5fdc:69 `val folders = MainPagesAdapter.PAGE_FOLDERS`; e1a-1.md:46-47; e2a-1.md:103-104; e1a-3.md:87-90.
ÚPRAVA: e2a-1.md bod 6, odrážka o dymovom teste, doplniť: „Test mazania priečinka nesmie používať `MainPagesAdapter.PAGE_*`, `nav_*` ani id stránok Domov, Posledné a Preskúmať.
Spoľahni sa na predvolenú úvodnú stránku Priečinky a na `R.id.directories_grid`, ktoré E1a nemení.“ e1a-3.md, odsek „Najprv“, do zoznamu doplniť: „…a nové dymové testy E2a, ktoré
spúšťajú MainActivity (mazanie priečinka). Po zlúčení ich preveď, aj keď nemajú textový konflikt.“

## rozpory-subeh-9 platí=True P3
PREČO: Overené. A12 hovorí „zapojí E1a v kroku 2“, A30, dodatok e1a-1 (r. 25) a e1a-2 „Nerob“ hovoria krok 3. Audit C5 a C8 aj E2-5 až E2-11 v kap. 6.3 sa odvolávajú na staré
číslovanie („e1a-2 b. 2/3“ = dnešný krok 3). Programátor kroku 2 A12 nečíta (e1a-2 Podklady uvádzajú len A2, A3, A16) a jeho zadanie hovorí jasne, takže praktické riziko je malé.
Rozpor v záväznom dokumente je však skutočný a programátor kroku 1 číta celé A1–A30.
DÔKAZ: rozhodnutia-ui.md A12 „(zapojí E1a v kroku 2)“ vs A30; e1a-2.md:60; e1a-1.md:212 (r. 25 „krok 3“); audit.md:104 C5 „E1a krok 2 … (e1a-2 b. 3)“, :107 C8 „(e1a-2 b. 2)“.
ÚPRAVA: rozhodnutia-ui.md A12: „(zapojí E1a v kroku 2)“ zmeniť na „(zapojí E1a v kroku 3, po zlúčení E2a – A30)“. e1a-3.md, Podklady bod 3, doplniť: „Odkazy „e1a-2 b. 2/3“ a „E1a
krok 2“ v audit.md kap. 3 a 6.3 (C5, C8, C9, E2-5 až E2-11) sa vzťahujú na staré číslovanie a patria tomuto kroku 3.“

## rozpory-subeh-10 platí=True P3
PREČO: Overené. e1a-3 cituje riadky `SA:` a `MA:` zo stromu 796bd5fdc bez upozornenia. Strom kroku 3 je však po prestavbe MainActivity (kroky 1–2) a po zlúčení E2a, ktorá mení
SettingsActivity (IndexStartFlow, skrytý riadok, Kopírovať adresu, potvrdenie cache). „Pôvodne“ je len v bode 3. Ide o nejasnosť, nie o stratu.
DÔKAZ: e1a-3.md:113 (`SA:1510-1533`), :117 (`SA:1730-1731`), :119 (`SA:1737-1758`), :127 (`SA:840-846`), :135 (`SA:1558-1587`), :142-144 (`MA:705-708`, `MA:824-826`, `MA:509-522`)
vs :147, :150 („pôvodne“).
ÚPRAVA: e1a-3.md, Podklady, doplniť bod: „Všetky čísla riadkov `SA:` a `MA:` v tomto zadaní sú zo stromu 796bd5fdc. Po krokoch 1–2 a po zlúčení E2a už nesedia, preto kód hľadaj
podľa mena funkcie alebo id (`showIndexDetail`, `advancedHolders`, `setupIndexOverview`, `openBatterySettings`, `settings_check_updates_holder`…).“

## rozpory-subeh-11 platí=True P3
PREČO: Overené. Tá istá akcia (otvoriť SearchActivity nad celou knižnicou) dostane v nápovede poľa na Fotkách a vo Viac meno „Hľadať v knižnici“ (E1a) a v odkaze pod poľom na
Priečinkoch „Hľadať v celej knižnici“ (A21, E2a). Odporuje to cieľu „jedna vec, jedno meno“. Rozhodnutie A21 sa týka len odkazu, nápovedu nerieši, takže zjednotenie nejde proti
rozhodnutiu.
DÔKAZ: e1a-1.md:122-123 „Fotky a Viac „Hľadať v knižnici““; e2a-3.md:23 a :47; rozhodnutia-ui.md A21.
ÚPRAVA: e1a-1.md bod 5: „Fotky a Viac „Hľadať v knižnici““ zmeniť na „Fotky a Viac „Hľadať v celej knižnici“ (rovnaké meno ako odkaz pod poľom na Priečinkoch, A21)“.

## rozpory-subeh-12 platí=True P3
PREČO: Rozpor je skutočný. SPOLOCNE 9 žiada pri prepise textu z commons aj kópiu vo `values/`. e2a-3 pri r. 12, 30 a 32 (`search_folders`, `search`, `deleting_items`,
`could_not_create_*`, `source_file_doesnt_exist`) hovorí len o `vsk/`. Doterajší súbor prekrytí je len vo `values-sk` s `tools:ignore="…MissingDefaultResource"` a s poznámkou, že
predvolený text je v knižnici. Výnimkou sú `select_all` a `loading`, ktoré appka vo `values/` už má. Programátor nevie, ktorému pokynu dať prednosť. Dopad (či lint pri nových
kľúčoch vo `values/` neohlási chýbajúce preklady proti nemennému baseline) som neoveroval.
DÔKAZ: SPOLOCNE.md:41-42; e2a-3.md:45-46, :60, :65; values-sk/strings_commons_sk.xml@796bd5fdc:4-5; values/strings.xml:22, 55 (`loading`, `select_all` už vo `values/`).
ÚPRAVA: SPOLOCNE.md pravidlo 9, výnimku spresniť: „Prepis textu z commons (rovnaký kľúč) patrí do `values-sk/strings_commons_sk.xml`. Do `values/` ho pridaj LEN vtedy, keď appka
ten kľúč vo `values/` už má (dnes napr. `select_all`, `loading`) – tam ho uprav na mieste. Inak kópiu do `values/` nepridávaj (na inom jazyku ostáva text knižnice).“

## rozpory-subeh-13 platí=True P3
PREČO: Čiastočne platí. Kontrolný zoznam audit-4 r. 12 (stĺpec „Po E2a“) chce pri priečinkoch `ConfirmationDialog` a audit-5 r. 4 pripisuje E2a náhradu `delete_warning`. Samotné
e2a-1 b. 4 však `ConfirmDeleteFolderDialog` uvádza ako miesto práce a o jeho varovnom riadku „UPOZORNENIE: Chystáš sa vymazať %d priečinok“ mlčí. Programátor tak môže nechať dialóg
s novou správou „…pôjdu do Koša“ a pod ňou starým varovaním o vymazaní. Dnes je ConfirmDeleteFolderDialog len na jednom mieste.
DÔKAZ: DirectoryAdapter.kt@796bd5fdc:687-691 (`delete_warning` → `ConfirmDeleteFolderDialog(activity, question, warning)`); ConfirmDeleteFolderDialog.kt:9-15; values-
sk/strings_commons_sk.xml:13-18; audit-4-mazanie-dialogy.md r. 12 („Po E2a: `ConfirmationDialog` s presným textom…“); audit-5-texty.md r. 4; e2a-1.md:68-80.
ÚPRAVA: e2a-1.md bod 4 doplniť: „Potvrdenie mazania priečinkov je `ConfirmationDialog` s textom z DeletePolicy, rovnako ako pri súboroch (audit-4 r. 12).
`ConfirmDeleteFolderDialog` ani varovanie `delete_warning` („UPOZORNENIE: Chystáš sa vymazať…“) sa pri priečinkoch už nepoužívajú. Ak ich nič iné nepoužíva, zmaž dialóg aj jeho
layout a pridaj `ConfirmDeleteFolderDialog(` do zakázaných vzorov v `DeletePatternTest`.“

## rozpory-subeh-14 platí=True P3
PREČO: Overené. e2a-1 žiada dymový test mazania a úpravu ScreenshotsTest, no jeho overenie nemá žiadny beh `-Pui`, takže test sa prvý raz spustí až v kroku 2. Overenie v e1a-1
dymové testy v oboch režimoch má. Statické testy však uvádza len ako „cielené“ a lint nemá vôbec, hoci krok mení menu a layouty, ktoré strážia MenuHandlersTest,
LayoutBindingIdsTest a FastScrollerLayoutTest (audit-3). Chyby sa ukážu až v bráne kroku 2.
DÔKAZ: e2a-1.md:103-104 vs :112-114; e1a-1.md:185-187; audit-3-plan.md:218-221 (FastScrollerLayoutTest, MenuHandlersTest, LayoutBindingIdsTest – dopad E1a).
ÚPRAVA: e2a-1.md, Overenie, doplniť: „…a `:app:testFossDebugUnitTest -Pui --tests 'org.fossify.gallery.ui.*'` (aspoň režim skúšobnej kópie), aby nový dymový test mazania a upravený
ScreenshotsTest bežali už v tomto kroku.“ e1a-1.md, Overenie: „cielené unit testy“ nahradiť textom: „celý balík `org.fossify.gallery.conventions.*` (najmä MenuHandlersTest,
LayoutBindingIdsTest, FastScrollerLayoutTest), `MainTabTest`, nové testy čistých funkcií a `:app:lintFossDebug`“.
