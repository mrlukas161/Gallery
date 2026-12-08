# Prehľad línií 0.69.0 pre záverečnú krížovú kontrolu (zostavil vedúci, 8. 12. 2026)

Zostavené z výsledkov, ktoré ohlásili programátori a nezávislí recenzenti línií. Čo je tu uvedené ako opravené,
znova nehlás, pokiaľ oprava nie je chybná. Časť E1a (beh B) sa doplní po jeho dokončení.

## Poradie zlúčení do `rel-0.69`

- `796bd5fdc` – 0.68.0 (posledný overený stav, základ).
- `fc9e04859` – línia E0′ (príprava: `MainTab`, `Destinations`, `NavigationMap`, `FunctionMap` a ich testy). Dve nezávislé kontroly, druhá bez nálezov.
- `6cde62900` – línia E2a (4 commity: `469f0b2ce`, `1f78c2485`, `ea6962ed7`, `f37a07281`).
- `e9989319d` – línia E1a (9 commitov: štyri karty, Zbierky, Viac; strom zhodný s `9fc06cba7`).
- `6956dd49e` – 0.69.0 (95): blok 0.69.0 v `changelog.html`, „Pripravuje sa" bez štyroch kariet, číslo verzie
  v `gradle.properties`. Tento stav prešla záverečná krížová kontrola (10 pohľadov).
- `ae6cf77da` – línia brana069 (opravy z krížovej kontroly; 6 commitov, strom zhodný s `3ff1d1392`).
- `20969cfc5` – drobnosť vedúceho: skrytie priečinka porovná podpis viditeľnosti hneď.
- `cb7c87ac5` – zoznam zmien 0.69.0: sedem spresnených viet. **Toto je strom záverečného overenia** (ak ho
  kontrola úprav vedúceho nezmení).

## Línia E2a – mazanie, potvrdenie pred spracovaním, slová a dialógy

### Krok 1 – commit `469f0b2ce`

E2a krok 1 je hotový a pushnutý na ui069-e2a (469f0b2ce). Mazanie teraz rozhoduje helpers/DeletePolicy, potvrdzuje ho jeden ConfirmationDialog (dialogs/DeleteConfirmation) a pred potvrdením sa nič nezmaže. Platí to v albume, v prehliadači, v Hľadaní, v mriežkach fotiek aj pri priečinkoch, aj po hesle na mazanie a aj so starým zapnutým „Stále preskočiť“. Pri zapnutom Koši ide všetko do Koša. Natrvalo sa maže len v Koši alebo pri vypnutom Koši a text vtedy obsahuje slovo „natrvalo“. DeleteWithRememberDialog a ConfirmDeleteFolderDialog sú zmazané aj s layoutmi. tempSkip* sú v Config vždy false. Dočasné zobrazenie skrytých a vylúčených žije len v pamäti procesu (TemporaryToggles). N1 je opravené: pri hromadnom mazaní priečinkov sa Kôš nikdy nevysype a Obľúbené sa nezrušia. Stráži to čistý test, statický test aj dymový test. Testy: 1065 unit testov, 0 zlyhaní. Balík ui s -Pui: 133 testov, 0 zlyhaní, 46 preskočených podľa ich podmienok. Detekt prešiel po oprave v kóde, schémy sa nezmenili. MainActivity, súbory hlavnej obrazovky, FunctionMap ani setupStartPage som nemenil.

**Nespravené:**
- item: A23 – veta o prázdnom priečinku pri súboroch vo všetkých prípadoch; why: Ukazuje sa len tam, kde sa to vie lacno bez čítania disku: album skutočného priečinka, keď sú vybrané všetky jeho položky (mMedia), a prehliadač pri poslednej fotke priečinka. V albume s filtrom médií alebo so skrytými súbormi môže priečinok po zmazaní ostať neprázdny (veta sa ukáže, ale priečinok sa nezmaže, lebo deleteDirectoryIfEmpty to overí), a naopak. V Hľadaní sa veta neukazuje nikdy (zadanie), v mriežke fotiek (PPA) tiež nie, lebo PPA prázdny priečinok nemaže.
- item: Skrytie riadku „Stále preskočiť potvrdenie vymazania súborov“ v Nastaveniach; why: Nie je súčasťou kroku 1 (Nastavenia sú krok 2). Mazanie toto nastavenie už nečíta; riadok v Nastaveniach zatiaľ ostáva a nemá účinok.

**Neoverené:**
- Správanie na telefóne: výzva MANAGE_MEDIA, heslo na mazanie, PIN zamknutého priečinka a SAF dialógy pred novým potvrdením; overené len v Robolectricu a čistými testmi.
- Lint (:app:lintFossDebug) sa v tomto kroku nespúšťal (zadanie kroku ho nežiada); detekt prešiel.
- Dymový N1 kontroluje databázu Koša ešte pri otvorenej MainActivity. Po zatvorení aktivity (onDestroy volá GalleryDatabase.destroyInstance) čítanie v Robolectricu raz vrátilo prázdny zoznam a raz nie, preto sa po zatvorení nekontroluje. Na zariadení sa to netýka mazania, ide o artefakt testu.
- Riadok 43 (výber viacerých pre inú appku) je overený len tým, že používa ten istý kód MediaAdapter ako album; samostatne spustený nebol.
- Smart albumy (smart_album_*) a ich mazanie z Priečinkov sa v Robolectricu neskúšali.

**Riziká:**
- Smart albumy (predvolene vypnuté): DeletePolicy ich v Priečinkoch počíta ako skutočné priečinky (text „Fotky a videá priamo v priečinku …“), ale MainActivity.deleteFolders ich vyfiltruje (nie sú adresáre), takže po potvrdení sa nemusí nič stať.
- Popisy tlačidiel potvrdenia („Do Koša“, „Vymazať natrvalo“, „Vysypať Kôš“, Áno/Nie pri Obľúbených) sú nová voľba tohto kroku a nie sú v zadaní doslova; Zrušiť/Nie (commons cancel/no) sa v Robolectricu zobrazilo po anglicky („Cancel“), lebo sa ukazuje predvolený jazyk; na telefóne so slovenčinou platí preklad z commons.
- Nové kľúče e2a_delete_files_* čiastočne opakujú obsah commons textov move_to_recycle_bin_confirmation / deletion_confirmation; tie ostali nedotknuté, ale appka ich v mazaní už nepoužíva.
- MediaActivity.deletesWholeFolder porovnáva výber s mMedia; pri veľmi veľkom albume to je jeden HashSet a jeden prechod zoznamom na hlavnom vlákne pri ťuknutí na Zmazať.
- E1a (súbežne, ui069-e1a) nesmie vrátiť tempSkip* ani starý dialóg; DeletePatternTest to stráži. MainActivity do zoznamu DELETE_PATHS pridá E1a v kroku 3 (poznámka je v teste).
- Nastavenie skipDeleteConfirmation ostáva v BaseConfig a v exporte/importe; mazanie ho ignoruje. Kto ho mal zapnuté, uvidí po aktualizácii potvrdenie znova (zámer OD-12).

### Krok 2 – commit `1f78c2485`

Step 2 of E2a is done and pushed to ui069-e2a (1f78c2485d0444b5b4a7bc3f6a8d914033eec2be). Full debug tests: 1072/0. detekt is green. Settings and album UI suite: 146/0 in both debug and release modes. app/schemas is unchanged. **IndexStartFlow API for E1a** - `IndexStartFlow.start(activity: Activity, request: IndexStartFlow.Request, onStarted: () -> Unit = {})`. Examples: - `IndexStartFlow.start(this, IndexStartFlow.Request.all()) { refresh() }` - `IndexStartFlow.start(this, IndexStartFlow.Request.task(IndexingService.TASK_PHASH))` - `IndexStartFlow.start(this, IndexStartFlow.Request.modelOnly())` (TASK_CLIP) - 'Beží' function: `IndexStartFlow.isProcessingRunning(): Boolean` = `IndexingService.liveProgress.isNotEmpty() || IndexingService.runningTasks().isNotEmpty()`. - Row tap: `IndexStartFlow.rowTap(running: Boolean, clipModelOnly: Boolean): RowTap` returns DETAIL, START_ALL or START_MODEL_ONLY. - Breakdown: `IndexDetailDialog.show(activity: Activity, onStarted: () -> Unit = {})` (org.fossify.gallery.dialogs). Its 'Spracovať všetko' button leads to `start(Request.all())`. - Pure part: `IndexStartFlow.plan(request, modelPresent, metered, profile, running): Plan(sentences, choices, model)`. - Metered question: `IndexStartFlow.confirmOnMetered(activity, sizeText, action)`. **Dialog texts (key → text)** Start dialog title: e2a_index_start_title = 'Spracovanie knižnice'. What will  …

**Neoverené:**
- Real phone behavior: the look of the dialogs on HyperOS and the readability of the long message in the start dialog
- Actually switching Wi-Fi / mobile data on a phone (Robolectric: MOBILE is the default = metered; Wi-Fi was simulated with ShadowNetworkInfo)
- Actually downloading the model after 'Stiahnuť a spustiť' and the foreground notification of IndexingService
- The 'Kopírovať adresu' row with the PC server actually running (in tests the server does not run; the row is guarded only by static needles and the hidden check)
- Resetting 'Dočasne zobraziť vylúčené' after a real app switch on a phone (onStop delay) and entering the excluded-folder password through the real dialog

**Riziká:**
- a3_clip_metered_skipped: after 'Spustiť bez hľadania predmetov' (ALL, allowMetered=false, model missing on mobile data), IndexingService.allTasks writes the a3_clip_metered_skipped error as before. The user is warned by the MODEL_METERED_ALL sentence, but the error/notification still shows. Step 3 or E1a may want to soften it.
- A single task (ONE_TASK/MODEL_ONLY) sends allowMetered according to the choice, but IndexingService ignores EXTRA_ALLOW_METERED outside TASK_ALL and runs with true. That is why a single task that needs a missing model offers only 'Stiahnuť a spustiť' on mobile data.
- Merge with E1a: FunctionMap.kt (rows S1a/S1b/S2b/S4–S14/S17b/S28 plus new imports/helpers) and SettingsActivity (setupIndexOverview, setupClearCache, setupPcServer). E1a should call IndexStartFlow/IndexDetailDialog, not copy them.
- The breakdown (IndexDetailDialog) loads IndexStatus on a background thread just as before; its content was not changed.

### Krok 3 – commit `ea6962ed7`

Krok 3 línie E2a je hotový, overený celou bránou a pushnutý (ea6962ed7 na ui069-e2a). Texty: jedna vec má teraz jedno meno – Miesta, Prepojený telefón, Hľadať / Hľadať priečinky / Hľadať v celej knižnici, Server pre PC, hľadanie predmetov namiesto CLIP, Galéria+, sloveso „vymazať“ v priebehu mazania, mená v „…“. Tri filtre majú vlastné nadpisy (Druh dokumentu, Druh fotky, Čo ukázať na mape) a položka ponuky má rovnaký text ako nadpis dialógu, ktorý otvára. Titulok mapy je vždy „Miesta“; že ukazuje len výsledky hľadania alebo má zapnutý filter, hovorí stavový text dole. Ďalšie zmeny: - Sféra má šípku späť namiesto X, správanie zatvárania je rovnaké. - Lišta „Späť“ po akcii je na oboch miestach (porovnávač, Podobné a duplikáty) 10 s z jednej konštanty. - Automatický album sa nikdy nemaže. Keď je vo výbere sám, ukáže sa len krátka hláška, bez potvrdenia aj bez hesla. V MainActivity.deleteFolders je navyše jednoriadková poistka. Nové a rozšírené testy: DialogPatternTest, ActivityPatternTest, UndoBarPatternTest, SlovakTextsTest (číta efektívny slovenský text), MapStatusTest, DeletePolicyTest, DeleteSmokeTest, SlovakOverridesSmokeTest; poistka.md je doplnená. Brána: - unit testy: 1 085 / 0 zlyhaní; detekt aj lint zelené; - dymové testy v skúšobnej kópii: 149 / 0 zlyhaní (46 preskočených už predtým); - dymové testy v ostrej appke: 149 / 0 zlyhaní (46 preskočených už predtým); - app/sc …

**Nespravené:**
- item: r. 9 – mapa: zmena titulku pri výbere/filtri; why: Hotové bez výnimky; len upozornenie: stavový text je teraz pri výsledkoch hľadania alebo zapnutom filtri viditeľný trvalo (malá tmavá pilulka dole, kým sa obmedzenie nezruší). Predtým sa ukazoval len pri indexovaní a prázdnej mape. Ak to vedúci nechce, stačí vrátiť MapStatus na 2 stavy.
- item: Kód kvôli ActivityPatternTest; why: Zadanie to nežiada. 9 dnešných výnimiek je zapísaných v zozname EXCEPTIONS aj s dôvodom. Zjavná jednoriadková chyba sa nenašla.

**Neoverené:**
- Na telefóne neoverené, či HyperOS v slovenčine naozaj ukáže prepisy commons (Vybrať všetko, Načítavam…, Hľadať, Hľadať priečinky, Vymazáva sa…). Overené len v Robolectricu so zlúčenými zdrojmi a kvalifikátorom sk
- Vzhľad stavovej pilulky Miest („Len výsledky hľadania“, „Zapnutý filter“) nad skutočnou mapou osmdroid a jej prekrytie s ovládaním mapy
- Šípka Sféry na skutočnom telefóne, prekrytie s výrezom kamery. Overené len na snímke z Robolectricu
- Kanál oznámení „Prepojený telefón“: Android pri existujúcom kanáli môže v systémových nastaveniach ešte ukazovať staré meno, kým ho appka nezaregistruje znova
- Meno „Galéria+“ v Nedávnych pri zmenenej farbe ikony (cez updateRecentsAppIcon v commons)
- Dlaždica automatického albumu na Priečinkoch: dnešný kód ju nikde nevytvára (showSmartAlbums sa nečíta, Directory so SMART_ALBUM_PATHS nevzniká). Oprava je teda poistka a dymový test dlaždicu do adaptéra vkladá ručne

**Riziká:**
- Automatické albumy: v rel-0.69 žiadna cesta nepridá dlaždicu Videá/GIFy/RAW na Priečinky (config.showSmartAlbums sa nikde nečíta). Chyba z kroku 1 sa dnes v appke nedá vyvolať. Oprava v DeletePolicy, DirectoryAdapter a MainActivity je obranná a pokrytá testami
- Súbeh s E1a: v MainActivity.kt sú pridané 2 riadky na začiatku deleteFolders (komentár + removeAll), inak sa súbory hlavnej obrazovky nemenili. values-sk/strings.xml (switch_to_file_search, search_all_files) a strings_commons_sk.xml (search, search_folders) sú texty, ktoré E1a podľa A32/A38 len používa
- startup_error_message: okrem „Galéria“ → „Galéria+“ vypadlo aj slovo „prosím“. Inak by rozšírený SlovakTextsTest (FORMAL obsahuje „prosím“) potreboval novú výnimku, a zoznamy výnimiek sa majú len skracovať
- Stavový text Miest je pri obmedzení viditeľný trvalo. Je to nové správanie v mieste, kde predtým bol len pri indexovaní a prázdnej mape
- ActivityPatternTest kontroluje text súborov triedy a jej predkov po SimpleActivity. Volanie v pomocnej triede v inom súbore nevidí; to sa vtedy rieši výnimkou s dôvodom

### Krok 4 – commit `f37a07281`

Krok 4 línie E2a (dodatok vedúceho D1) je hotový, celá brána prešla a vetva je pushnutá: commit f37a07281f2259a4f035defc30bf11ecd84cbb4a na ui069-e2a. Kroky 1–3 sa nemenili. Keď človek na mobilných dátach bez modelu ťukne „Spustiť bez hľadania predmetov“, spracovanie sa spustí a appka už nezapíše chybu „model sa na mobilných dátach nesťahuje…“. Ako to funguje: voľba posiela službe vlastný príznak `without_objects`, ktorý je predvolene vypnutý. O hľadaní predmetov pri „Spracovať všetko“ teraz rozhoduje jedna funkcia `ClipModelPolicy.manualClip`. Môže ho spustiť, vynechať potichu (ľahký profil alebo táto vedomá voľba) alebo vynechať s doterajším dôvodom. Ostatné cesty sa správajú ako predtým: starý intent bez príznaku, automatické behy, sťahovanie počas behu, „Stiahnuť a spustiť“ aj „Spustiť“ na Wi-Fi. Dialóg, texty, rozpis spracovania ani súbory hlavnej obrazovky (časť E1a) sa nemenili. Brána: - unit testy: 1 088 / 0 zlyhaní; - detekt a lint zelené; - dymové testy v skúšobnej kópii: 150 / 0 zlyhaní (46 preskočených podľa ich podmienok); - dymové testy v ostrej appke: 150 / 0 zlyhaní (46 preskočených); - app/schemas bez zmeny. Pribudli 3 unit testy a 1 dymový test. Dymový test výber úloh služby nespúšťa cez intent, ale volá ho priamo. Preto čítanie príznaku z intentu v službe test nepokrýva (je to v not_verified).

**Neoverené:**
- Robolectric po startForegroundService službu nespustí. Dymový test preto vezme intent, ktorý dialóg naozaj odoslal, a jeho príznaky odovzdá súkromnej funkcii allTasks na službe vytvorenej cez Robolectric.buildService (reflexiou). Dva riadky, ktorými onStartCommand číta príznaky z intentu, tak test priamo nepokrýva.
- Celé správanie na telefóne nie je overené: skutočné mobilné dáta bez modelu, ťuk na „Spustiť bez hľadania predmetov“ a čo potom ukážu Nastavenia a karta Viac.
- Chyba hľadania predmetov, ktorá ostala z predošlého behu bez voľby, sa týmto behom nezmaže (zadanie zakazuje mazať ju z iného dôvodu). Ostane viditeľná, kým sa hľadanie predmetov znova nespustí. Na zariadení to nie je overené.

**Riziká:**
- IndexingService.allTasks teraz zisťuje stav modelu (ClipModels.bothPresent) a siete aj v ľahkom profile. Predtým v ňom skončil hneď. Ide o lacnú kontrolu súborov a siete, výsledok sa nemení.
- Príznak má prednosť aj pred allowMetered=true a pred stiahnutým modelom: s ním sa TASK_CLIP v tomto behu nespustí nikdy. Dnes taká kombinácia z rozhrania nevzniká, len „Spustiť bez hľadania predmetov“ posiela príznak.
- Dymový test volá súkromné metódy služby allTasks(Boolean, Boolean) a clearLastError reflexiou. Ak sa ich podpis zmení, test zlyhá nahlas, nie náhodne.
- Zlúčenie s E1a: E1a má volať IndexStartFlow.start a nové IndexingService.start(…, withoutObjects) nekopírovať. Súbory hlavnej obrazovky som nemenil.

### Nezávislá kontrola celej línie E2a (kroky 1–3 + D1)

Verdikt ok, v kóde bez nálezu. Jediný nález P3 sa týkal viet zoznamu zmien (veta o automatických albumoch opisuje poistku, ktorú používateľ nemá ako vyvolať – do zoznamu zmien nejde). Pod prahom nálezu: riadok „Kopírovať adresu" sa po zastavení servera môže pri otvorenom hľadaní v Nastaveniach ukázať ešte najviac 1,5 s. Medzera podľa zadania: chyba hľadania predmetov z predošlého behu sa po „Spustiť bez hľadania predmetov" nezmaže (zadanie zakazuje mazať ju z iného dôvodu).

## Línia E1a, beh A – štyri karty a riadok Zbierky

### Krok 1 – commit `a9d78661b`

## E1a krok 1 je hotový a pushnutý Vetva `ui069-e1a`, HEAD `a9d78661b2c57bd3062b864bfbe49d51c21f28c7`, nad fc9e04859. Má tri commity: | commit | obsah | |---|---| | 1e596e0b3 | štyri karty | | 8d9cb93d4 | úvodná karta v Nastaveniach | | a9d78661b | poistka | Všetko overené prešlo: kompilácia, detekt, lint, testy bez telefónu (1 069) a dymové testy v oboch režimoch (debug aj release 141 testov, 0 zlyhaní). Schémy DB sú bez zmeny. ## Vstup → karta (všetkých 62 riadkov audit-1-mapa tab. 1) | r. | Vstup dnes | Po kroku 1 | |---|---|---| | 1 | Pole hľadania v lište | Fotky, Hľadať, Viac: otvorí Hľadanie a kartu neprepne. Priečinky: podľa nastavenia „hľadať vo všetkých súboroch“. Pri výbere pre inú appku len filtruje. | | 2 | Odkaz pod filtrom | Priečinky, pri vypnutom nastavení a napísanom texte; pri výbere pre inú appku skrytý | | 3 | Ikona Fotoaparát | Fotky, Priečinky | | 4 | Ikona „Zobraziť všetko“ | Fotky, Priečinky | | 5–9 | Zoradiť, Filter médií, Typ zobrazenia, Počet stĺpcov, Nový priečinok | ⋮ Priečinky | | 10 | ⋮ Sféra | Viac → Sféra; ⋮ len v núdzovom režime | | 11–12 | Dočasne zobraziť skryté / ukončiť | ⋮ Fotky a Priečinky | | 13–14 | Dočasne zobraziť vylúčené / ukončiť | ⋮ Priečinky | | 15 | Zrušiť predvolený priečinok | ⋮ Priečinky, titulok „Odobrať predvolený priečinok“ | | 16 | ⋮ Otvoriť Kôš | ⋮ Priečinky | | 17 | ⋮ Nastavenia | Viac → Nastavenia (prvý riadok); ⋮ len …

**Neoverené:**
- Vizuálne rozloženie kariet, pásu Spomienka, riadkov Viac a jednorazového pásu na skutočnom telefóne (snímky nevznikli, ScreenshotsTest beží len s -Psnimky)
- Spodné odsadenie: posuvník Fotiek a obsah kariet nie sú pod spodnou lištou ani pod pásom, aj po zatvorení pásu a pri dosiahnutom strope (mriežka + výška vety)
- Veta o strope pri skutočne dosiahnutom strope 3 000 položiek a posune na koniec (v Robolectricu nie sú fotky; pokryté len čistou funkciou)
- Bodka na „Viac“ počas behu spracovania (ticker)
- Ukončenie výberu viacerých (CAB) na Fotkách a Priečinkoch pri prepnutí karty – kód je zapojený, samostatný dymový test chýba
- Núdzový režim (výnimka v setupTabs) – Robolectric ho nevyvolá; ⋮ položky núdzového režimu sú overené len cez performIdentifierAction

**Riziká:**
- Zlúčenie s E2a: NavigationMap a FunctionMap majú nové stĺpce len s predvolenou hodnotou (Click.screen, Handler.screen, Screen.tab, FunctionMap.Row.handlerFile už existoval), takže sa riadky E2a zlúčia mechanicky. Ak však E2a mení očakávaný účinok r. 33a/33b alebo r. 25, tie sú teraz na more_processing / more_similar s handlerFile MoreTab.
- FunctionMapTest r. 25 ráta s tým, že HomeStats.compute v Robolectricu dobehne počas settle po štarte na Viac (pred tým to platilo pre Domov); pri pomalom stroji by riadok mohol otvoriť CompareListActivity namiesto TASK_PHASH.
- Pole v lište sa v testoch otvára cez MySearchMenu.focusView() (fokus = to isté, čo ťuk do poľa); zmena správania commons pri fokuse by testy r. 1/r. 2 zhodila.
- Pás po aktualizácii závisí od toho, že commons appLaunched zvýši appRunCount pred setupTabsNotice (overené v bytekóde commons); dymový test ho skúša len v ostrej appke.

### Krok 2 – commit `ddde311bd`

Krok 2 línie E1a (Zbierky) je hotový. Commit ddde311bd je pushnutý na ui069-e1a. Všetky tri záverečné behy skončili exit=0 a `git status --short app/schemas` je prázdny. Prvý beh `:app:testFossDebugUnitTest :app:detekt :app:lintFossDebug` som spustil dvakrát: prvýkrát spadol iba na detekte (NestedBlockDepth v novom teste; testy aj tak prešli), opravil som kód a beh zopakoval. Testy: unit 1 087/0 zlyhaní. Dymové (-Pui): 150 v režime kópie (47 Assume) a 150 v ostrej appke (46 Assume), 0 zlyhaní; z toho nový CollectionsSmokeTest 10/10 v oboch režimoch. Nový CollectionsRulesTest má 17 testov. MainMenuSmokeTest má 16 testov (predtým 17), lebo položka open_recycle_bin z ⋮ zmizla. Zámerné zmeny správania (nie do zoznamu zmien): - Čip Špeciálne fotky je bez počtu (A31). - Kôš už nie je v ⋮ ani vtedy, keď nie je v mriežke; vedie k nemu čip. - Dočasné karty Dokumenty, Špeciálne a Obľúbené na karte Hľadať zanikli. Tabuľka vstup → miesto po krokoch 1+2 (audit-1-mapa tab. 1, 62 riadkov): - r.1 pole v lište: Fotky/Hľadať/Viac otvoria Hľadanie bez prepnutia karty; Priečinky podľa searchAllFilesByDefault (vypnuté = filter, ktorý skryje riadok Zbierky); vo výbere pre inú appku vždy filter. - r.2 odkaz pod filtrom: Priečinky pri vypnutom searchAll a neprázdnom texte; vo výbere skrytý. - r.3 Fotoaparát: ikona na Fotkách a Priečinkoch. - r.4 show_all: Fotky, Priečinky. - r.5–9 Zoradiť/Filter médií …

**Nespravené:**
- item: Krok 3 (Viac so sekciami a odkazmi, Zastaviť, potvrdenie pred spracovaním, premenovanie Špeciálnych fotiek A3, počty pre Dokumenty/Miesta/Špeciálne); why: Podľa zadania a pokynu vedúceho to do kroku 2 nepatrí.
- item: Overenie snímkou, že karta Fotky na 1200×2670 pri 3 stĺpcoch ukáže aspoň 4 celé riadky; why: V Robolectricu je MediaStore prázdny, takže mriežka Fotiek je na snímke prázdna a riadky sa vizuálne overiť nedajú. Krok 2 kartu Fotky nemení. Výpočet: 411 dp šírky / 3 = 137 dp na bunku; výška 915 dp − lišta ≈64 − pás so Spomienkou ≈72 − spodná lišta 80 ≈ 699 dp ≈ 5,1 riadka, teda ≥ 4. Treba overiť na telefóne.

**Neoverené:**
- Gesto na skutočnom telefóne: Robolectric test potvrdil, že ťah začatý na riadku kartu neprepne a ťah mimo neho áno. Pocit pri šikmom ťahu, rýchlom švihu a posúvaní samotného riadku na zariadení som neoveril.
- Vzhľad čipov na telefóne (Material3 Chip.Assist v téme commons, dynamické farby) a správanie čítačky obrazovky (TalkBack prečíta contentDescription). Overené je len, že popis sa nastaví.
- Karta Fotky so skutočnými fotkami (aspoň 4 celé riadky pri 3 stĺpcoch). Na snímke je mriežka prázdna, pozri not_done.
- Čip Sféry so skutočne zamknutým priečinkom Pictures/Sfera na telefóne. Pokryté je to len unit testom cez VisibilityRules, dymový test so zámkom nie je.
- Snímky v režime ostrej appky som negeneroval (len fossDebug).

**Riziká:**
- `collectionsRowVisible()` sa volá aj z vlákna setupAdapter na pozadí. Číta pritom `binding.mainMenu.isSearchOpen`, `mPages` a `mCurrentPathPrefix` mimo hlavného vlákna (iba čítanie boolean/String). Samotné uplatnenie ide cez runOnUiThread. Pri súbehu môže riadok na jeden snímok ukázať starý stav; ďalší setupAdapter alebo listener ho opraví.
- Pred prvým dokončeným gotDirectories sú vidno len Dokumenty a Špeciálne fotky. Obľúbené, Kôš a Sféry sa ukážu až po prvom behu. Je to zámer (bez blikania), ale na pomalom telefóne sa môžu objaviť s oneskorením.
- Na úzkom displeji je čip Kôš mimo obrazovky vpravo, takže riadok treba posunúť. Na snímke 02 je tesne orezaný okraj čipu Špeciálne fotky; naznačuje, že riadok pokračuje.
- Riadok Zbierky zaberá ~48 dp nad mriežkou Priečinkov aj vtedy, keď sú v ňom len Dokumenty a Špeciálne fotky.
- Snímky 02–05 obsahujú v režime kópie dialóg „Skúšobná kópia“, ktorý prekrýva časť obrazovky.

### Nezávislá kontrola krokov 1–2 línie E1a

Verdikt: ok. Nálezy:
- P3 Zneplatnenie cache počas bežiaceho výpočtu sa stratí – stamp() ho po dobehnutí zmaže (app/src/main/kotlin/org/fossify/gallery/activities/main/MainScreenState.kt:28) – Používateľ prepne na Fotky, spustí sa loadPhotos (photos.running = true, showHidden = true pri dočasne zobrazených skrytých). Kým dopyt beží, ťukne v ⋮ na „Ukončiť zobrazenie skrytých“ (alebo na Priečinkoch dokončí zamknutie priečinka a zavolá sa refreshItems). visibilityChanged() nastaví invalidated = true a refreshShownTab → onShown → loadPhotos sa vráti, lebo running == true. Starý beh potom v PhotosTab.kt:101-104 zavolá photos.stamp(...), ktorý invalidated vynuluje, a mriežka ukáže zoznam zo …
- P3 Viditeľnosť riadku Zbierky sa počíta na vlákne na pozadí a zastaraný výsledok môže prepísať novší (app/src/main/kotlin/org/fossify/gallery/activities/MainActivity.kt:2043) – setupAdapter beží počas skenu gotDirectories opakovane na pozadí (r. 1773, 1811, 1889). collectionsRowVisible() sa tam vyhodnotí na pozadí (isSearchOpen = false → true) a výsledok sa pošle cez runOnUiThread. Ak medzi výpočtom a vykonaním posta používateľ (pri vypnutom searchAllFilesByDefault) otvorí filter, onSearchOpenListener riadok skryje, no zastaraný post ho hneď znova ukáže. Pri otvorenom filtri tak riadok Zbierky ostane vidno, kým sa setupAdapter nezavolá znova (napr. pri písaní). Ide o k …

### Opravy po kontrole – commit `673f6cb08`

- Nález 1 (P3): zneplatnenie cache počas bežiaceho výpočtu sa stratí – platí, opravené na všetkých štyroch miestach — Overené v kóde: stamp() bezpodmienečne nastavil invalidated = false, takže visibilityChanged()/refreshItems() počas behu loadPhotos/Memories.build/HomeStats.compute/počtu Ľudí sa po dobehnutí stratilo. Oprava: MainScreenState.Cache má počítadlo generácií (invalidate() a syncShowHidden() ho zvýšia, invalidated = computedGeneration != generation). Výpočet si pri start() zapamätá generáciu; stamp(now, showHidden, startGen) priradí výsledok tej generácii. Nová MainScreenState.finish(cache, startGen, showHidden, nowShowHidden, now) vráti true len keď výsledok platí (žiadna udalosť počas behu a rovnaké zobrazenie skrytých ako teraz). Inak sa výsledok NEUKÁŽE (mriežka, Spomienka, počty Viac a Hľadať ostanú bez zastaraných dát), cache ostane neplatná a zavolá sa onInvalidated → ref …
- Nález 2 (P3): viditeľnosť riadku Zbierky sa počíta na vlákne na pozadí – platí, opravené — Overené: setupAdapter (volá ho aj gotDirectories na pozadí) vyhodnotil collectionsRowVisible() na pozadí a výsledok poslal cez runOnUiThread, takže zastaraný post mohol znova ukázať riadok pri otvorenom filtri. Oprava: runOnUiThread { updateCollectionsRow() } – viditeľnosť sa počíta až na hlavnom vlákne, kde sa menia isSearchOpen aj mCurrentPathPrefix.
- Poistka — docs/testy/poistka.md doplnený o oba nové dymové testy a generácie cache.

**Nespravené:**
- item: E1a krok 3 (e1a-3.md: karta Viac s odkazmi, potvrdenie pred spracovaním); why: Podľa pokynu vedúceho príde až v druhom behu po zlúčení línie E2a.
- item: Medzery zadania z kontroly (assignment_gaps): 4 celé riadky náhľadov na 1200×2670 (A39), počet pri „Všetky spomienky ›“, súlad s ActivityPatternTest z E2a; why: Bez zmeny. Riadky sa dajú overiť len na telefóne, lebo v Robolectricu je MediaStore prázdny. Počet pri odkaze recenzent sám neberie ako chybu: odkaz sa ukazuje len pri 0 spomienkach. ActivityPatternTest sa dá overiť až po zlúčení E2a.

**Neoverené:**
- Správanie opravy na skutočnom telefóne: zamknutie priečinka alebo vypnutie skrytých počas načítavania Fotiek s tisícami fotiek. Overené je to len unit testami a dymovým testom v Robolectricu, kde je MediaStore prázdny.
- Ostáva z krokov 1–2: vizuálne rozloženie kariet, pásu Spomienka, riadkov Viac a jednorazového pásu; spodné odsadenia; veta o strope pri skutočných 3 000 položkách; bodka na „Viac“ počas spracovania; gesto na riadku Zbierky; vzhľad čipov a TalkBack; čip Sféry so skutočne zamknutým priečinkom.
- Ukončenie výberu viacerých (CAB) pri prepnutí karty nemá samostatný dymový test.

**Riziká:**
- Keď počas výpočtu príde zmena, výsledok sa zahodí a karta počíta znova. Pri veľmi častých udalostiach knižnice počas behu (napr. hromadný import) sa Fotky môžu načítať o niečo neskôr; každý nový výpočet však začína z aktuálneho stavu, takže sa nezacyklia.
- Zlúčenie s E2a: MainScreenState.Cache.running má teraz private set a výpočty idú cez start()/finish(). Ak E2a alebo krok 3 pridá ďalšiu cache, musí použiť ten istý vzor.
- Pri zahodenom výsledku na karte, ktorá nie je na obrazovke, môže ostať točiť ukazovateľ potiahnutia nadol na Fotkách, kým sa karta znova neukáže (len pri potiahnutí nadol a okamžitom prepnutí karty).

Kontrola opráv (druhý nezávislý recenzent): verdikt ok, 0 nálezov.

## Línia E1a, beh B – karta Viac a dodatok vedúceho

Beh B = krok 3 zadania (`e1a-3.md`) po zlúčení E2a a dva dodatky vedúceho (`e1a-3-dodatok.md` S1–S3,
`e1a-4-dodatok.md` V1–V4).

**Commity:**
- `734de150e` – zlúčenie rel-0.69 do línie; konflikt v `FunctionMap.kt` vyriešený v prospech oboch línií.
- `104fda9b0` – karta Viac v sekciách (`MoreRows.kt`, `MoreTab.kt`, `page_more.xml`); riadok stavu cez
  `IndexStartFlow.rowTap`; Podobné a duplikáty bez indexu → `Request.task(TASK_PHASH)`; `MainActivity.deleteFolders`
  cez `DeletePolicy.folderAction`; `Destinations.App.settingsAt` + `SettingsActivity.focusRequestedRow` (Nastavenia
  sa otvoria posunuté na riadok).
- `e49655c7f` – A42 (popisy spodnej lišty vždy vidno), A43 („Hľadať v knižnici").
- `ee694565d` – len testy: `LibraryFixtures`, `FakeMediaStore`, `JxlCoderShadow`, `PhotosRowsSmokeTest`, snímky
  s naplnenou knižnicou.
- `9fc06cba7` – dodatok 2: nadpis sekcie „Knižnica" (riadok sa ďalej volá „Spracovanie knižnice"), popisy riadkov
  karty Viac na dva riadky, ikona `ic_linked_phone_vector` pri Prepojenom telefóne, dva statické testy
  v `MoreRowsSourcesTest`.

**Kontroly:**
- Nezávislá kontrola behu B (kroky 1–2): verdikt ok, jeden nález P3 – odkaz z karty Viac na „Import tvárí
  z Picasy" rozbalí v Nastaveniach „Pokročilé nástroje" a rozbalenie sa zapamätá (`adv_tools_open=true`).
  **Vedúci ho prijal bez zmeny** (pamätá sa rovnako ako po ručnom ťuknutí, nič sa nestratí). Nehlásiť znova.
- Kontrola dodatku 2 (diff `ee694565d..9fc06cba7`): verdikt ok, 0 nálezov.

**Overené:** brána línie na `9fc06cba7` – unit testy, detekt a lint bez chyby; dymové testy 193 (48 preskočených)
v skúšobnej kópii a 193 (47 preskočených) v ostrej appke, 0 zlyhaní; `app/schemas` bez zmeny.

**Čo videl vedúci na snímkach** (58 PNG, `diag/snimky/069/krok3`): štyri karty vo svetlej aj tmavej téme, popisy
lišty celé aj pri písme 1,3, bodka na „Viac" počas spracovania a riadok „Zastaviť spracovanie", karta Viac bez
orezaných popisov, ikona Prepojeného telefónu sa farbí ako ostatné.

**Neoverené (dá sa len na telefóne):** vzhľad kariet a karty Viac na HyperOS; štyri celé riadky Fotiek na Xiaomi 15
(test počíta s lištami 40 + 24 dp a vychádza presne na hrane); posun Nastavení na riadok; zastavenie bežiaceho
spracovania zo skutočnej služby; systémové nastavenia batérie; variant gplay (riadok „Ďalšie aplikácie").

**Známe obmedzenia testov (nie nálezy):** na snímke 05 (ponuka ⋮ na Priečinkoch) a 18 (obsah priečinka) sú
náhľady čierne; v tmavej téme má snímka 02 pri troch dlaždiciach ikonu varovania namiesto náhľadu; bunka videa
nemá náhľad (fiktívne MP4). Je to Glide v Robolectricu, produkčný kód sa kvôli snímkam nemenil. Snímky ukazujú
„Verzia 0.68.0", lebo vznikli pred zmenou čísla verzie.

**Riziká z línie:** zvýraznenie riadku v Nastaveniach (stlačený stav na 1,2 s) nemusí byť na telefóne vidno;
pomoc s batériou na karte Viac sa obnoví až pri návrate na kartu; `JxlCoderShadow` umožní Glide načítať obrázky
vo všetkých testoch obrazoviek (dnes všetky prechádzajú).

## Línia „brana069" – opravy po záverečnej krížovej kontrole 0.69.0

Vetva `oprava069-brana` nad `6956dd49e` (0.69.0 / 95). Zadania `zadania69/brana069-1.md`, `brana069-2.md`, nálezy
`zadania69/brana069-nalezy.md`. Zlúčené do `rel-0.69` commitom `ae6cf77da` (strom zhodný s `3ff1d1392`).

### Krok 1 – commity `b72587af8`, `d37549e94`, `501043ecd`
- **P1 (našlo 5 z 10 pohľadov kontroly):** `MainActivity.refreshItems()` volá `DirectoryAdapter` aj z vlákna na
  pozadí (zrušenie Obľúbených → pád; vysypanie Koša → chybná hláška „Vyskytla sa neznáma chyba"; premenovanie →
  chybová hláška). Stav hlavnej obrazovky a karta sa menia už len na hlavnom vlákne (`runOnUiThread`), rovnako
  obsluha `mState.onInvalidated`.
- **Späť:** čisté pravidlo `MainScreenRules.back(...)`; na úvodnej karte inej než Priečinky už Späť nevychádza zo
  skupiny podpriečinkov skrytej karty Priečinky (appka sa zavrie hneď).
- Text `c4_recent_failed` = „Fotky sa nepodarilo načítať" (bez starého názvu karty).
- Testy: `conventions/MainStateThreadTest` (statická stráž, kontroluje aj samu seba), `ui/BackgroundRefreshSmokeTest`
  (skutočné cesty: Obľúbené → Zmazať, vysypanie Koša, `refreshItems` z vlákna), `MainScreenRulesTest` (320
  kombinácií), `MainTabsSmokeTest` (Späť; prepnutie karty ukončí výber viacerých). Na pôvodnom kóde zlyhalo 8 testov.

### Krok 2 – commity `9f3392cbd`, `eaf0e5410`
- **P2:** zmena viditeľnosti mimo mriežky priečinkov (vylúčenie a zahrnutie v Nastaveniach, zámok, skrytie v albume)
  sa nikde neohlásila. Nový podpis viditeľnosti `Visibility.signature` (zamknuté, vylúčené a zahrnuté priečinky +
  počítadlo zmien `.nomedia` `NoMediaChanges`, ktoré zvyšujú `addNoMedia` aj `removeNoMedia`) sa porovná v
  `onResume` a pri prepnutí karty. Pri zmene starý obsah zmizne HNEĎ (`onVisibilityLost`: mriežka Fotiek, veta
  o strope, pás Spomienky), nie až s novým výsledkom; to isté pri vypnutí zobrazenia skrytých.
- Karta Viac číta uloženú chybu spracovania (`IndexingService.lastErrorPersisted`), veta potvrdenia „Zastaviť
  spracovanie" nesľubuje samočinné dobehnutie pri štarte appky.
- Testy: `MainScreenStateTest`, `helpers/VisibilitySignatureTest`, `conventions/NoMediaCounterTest`,
  `ui/VisibilityChangeSmokeTest` (s bránou `FakeMediaStore.gate` – stav „pred dobehnutím výpočtu"), `MoreTabSmokeTest`.
  Jedenásť nových testov na pôvodnom kóde zlyhá.

### Nezávislá kontrola celej línie – verdikt ok, 1× P3
`refreshItems` vyprázdnil Fotky a skryl Spomienku aj pri akciách, ktoré viditeľnosť nemenia (premenovanie, zmazanie,
kopírovanie, presun, obal, Kôš, Obľúbené); Fotky navyše stratili miesto v mriežke.

### Dopracovanie – commit `3ff1d1392`
`MainScreenState.contentChanged(signature)`: najprv porovná podpis (`syncVisibility` vracia Boolean). Pri zmene
urobí to isté ako `visibilityChanged` (starý obsah preč hneď, karta sa obnoví raz); inak len zneplatní všetky cache
a starý zoznam, miesto v mriežke aj Spomienka ostanú do nového výsledku. Testy: 2 unit + 2 dymové (zmena obalu drží
zoznam aj miesto; vylúčenie dvoch priečinkov na Priečinkoch odstráni ich fotky hneď). Overené aj chybnou opravou
bez porovnania podpisu – test súkromia zlyhal, ako má.

### Prekontrola dopracovania – verdikt ok, 0 nálezov
Zvyškové riziko (nie nález, nie regresia): presun do zamknutého, vylúčeného alebo skrytého cieľa podpis nezmení –
rozhodnutie vedúceho je v `poznamky-veduceho-069.md` (ide do línie „zámok", 0.69.1).

### Drobnosť vedúceho – commit `20969cfc5`
Skrytie priečinka pri vypnutom zobrazení skrytých ohlási `DirectoryAdapter.hideFolder` len cez `updateDirectories`,
nie cez `refreshItems`; podpis sa porovnal až pri prepnutí karty a susedná karta Fotky pri potiahnutí ešte ukazovala
fotky práve skrytého priečinka. `MainActivity.updateDirectories` teraz volá `runOnUiThread { syncVisibility() }`.
Testy: `VisibilityChangeSmokeTest.skrytieNaPriecinkochSusedneFotkyHnedBezPrepnutia`, stráž
`MainStateThreadTest.updateDirectoriesPorovnaPodpisNaHlavnomVlakne`. Overené spustením: s úpravou 11 z 11, s pôvodným
`MainActivity.kt` zlyhajú presne tieto dva.

### Zoznam zmien – commit `cb7c87ac5`
Sedem viet (R1–R7) prepísaných skriptom `tools/changelog-069-opravy.py`; veta o súkromí popisuje nové správanie.

**Overené programátorom na `3ff1d1392`:** 1 181 unit testov, 0 zlyhaní; dymové 207 v skúšobnej kópii (48 preskočených
podľa režimu) a 207 v ostrej appke (47 preskočených), 0 zlyhaní; detekt, lint; `app/schemas` bez zmeny.

**Prijaté odchýlky od zadania:** `@Suppress("TooManyFunctions")` na rozhraní `MainTabPage` a na `PhotosTab`
(v projekte má precedens); `syncShowHidden` sa volá aj v `MainActivity.syncVisibility()`.

**Neoverené (dá sa len na telefóne):** rýchlosť prepočtu Fotiek na veľkej knižnici; ako pôsobí nakrátko prázdna
mriežka po zmene viditeľnosti; potiahnutie medzi kartami na HyperOS; vetva SAF v `addNoMedia`; zrušenie Obľúbených,
vysypanie Koša a premenovanie pri viditeľnom čipe Sféry na Xiaomi 15 / POCO F8.

**Nespravené s dôvodom:** test premenovania priečinka cez `DirectoryAdapter` (Robolectric nezavolá spätné volanie
`MediaScannerConnection.scanFile`); tú istú vetvu pokrýva test `refreshItems` z vlákna a test zmeny obalu.

**Odložené do 0.69.1:** „Zastaviť spracovanie" a bodka na „Viac" nevidia spracovanie polohy spustené z obrazovky
Miesta; presun do cieľa mimo filtra viditeľnosti (pozri vyššie).

## Rozhodnutia vedúceho, ktoré zmenili zadania počas práce

- A42: popisy kariet v spodnej lište sú vidno stále (`labelVisibilityMode="labeled"`).
- A43: hľadanie v celej knižnici sa volá „Hľadať v knižnici" (kratšie, zmestí sa do poľa); nápoveda na karte Hľadať je „Osoba, miesto, text alebo predmet".
- D1 (E2a): „Spustiť bez hľadania predmetov" nezapíše chybu hľadania predmetov (príznak `without_objects`).
- Zadania: `e2a-d1.md`, `e1a-3-dodatok.md` a `e1a-4-dodatok.md` v priečinku zadaní sú súčasťou zadania línií.

