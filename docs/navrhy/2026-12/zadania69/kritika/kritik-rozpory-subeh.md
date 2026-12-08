# kritik-rozpory-subeh
SÚHRN: Zadania sa dajú súbežne vykonať a zlúčiť. Textové konflikty medzi E2a a E1a (SettingsActivity, activity_settings.xml, ScreenshotsTest, poistka.md, Config) sa riešia
mechanicky. Výnimkou môže byť FunctionMap, ak E1a zmení tvar jej riadkov.

Najvážnejšie problémy sú sémantické: jedna línia potichu rozbije predpoklad druhej. Nález P1 som
nenašiel.

1. ActivityPatternTest z E2a vznikne na vetve, kde MainActivity ešte volá updateTextColors (len pre Domov a Preskúmať). Po presune farieb do kariet v E1a test po zlúčení
zlyhá. E1a-3 pritom nesmie predĺžiť zoznam výnimiek a nesmie meniť nič mimo zadania. Rovnaké riziko je pri rozšírenom SlovakTextsTest nad strings_e1a.xml a pri DialogPatternTest
(P2).
2. E1a-3 žiada pre každý vstup „PRÁVE JEDNO miesto“, hoci dodatok, A4 a A14 dávajú Fotoaparát, show_all, Dočasne zobraziť skryté a pole na dve karty (P2).
3. Text odkazu
„Hľadať v celej knižnici“ má podľa e2a-3 robiť E2a, ale A21 a audit-5 r. 13 zvádzajú E1a založiť nový kľúč. Vznikli by dva kľúče pre jeden text a zmena E2a by bola mŕtva (P2).
Ďalej (P3):
- Zákaz pre E2a meniť vo FunctionMap iné než riadky Nastavení koliduje s jej vlastnými zmenami účinkov hlavnej obrazovky a s novým riadkom „Kopírovať adresu“.
- Dočasné
prepínače v pamäti prežijú medzi Robolectric testami (SmokeEnv to výslovne opisuje).
- Riadok Spracovanie knižnice sa počas behu správa v Nastaveniach inak než vo Viac (A28).
-
E1a-3 nemá v súbore zaručený podpis IndexStartFlow a DeletePolicy pre MainActivity.deleteFolders a nikto nemá rozšíriť DeletePatternTest o MainActivity.
- Dymový test mazania
priečinka z E2a môže stáť na PAGE_*, ktoré E1a odstráni.
- A12 hovorí „krok 2“, A30 a zadania „krok 3“.
- E1a-3 cituje neplatné čísla riadkov po zlúčení.
- Tá istá akcia má dve
mená: „Hľadať v knižnici“ a „Hľadať v celej knižnici“.
- SPOLOCNE pravidlo 9 (prepis aj vo values/) odporuje e2a-3 a dnešnej praxi.
- SPOLOCNE pravidlo 4 (ConfirmationDialog)
odporuje ponechanému ConfirmDeleteFolderDialog s varovaním „Chystáš sa vymazať“.
- Overenie medzikrokov e2a-1 a e1a-1 nepokrýva to, čo krok mení.

## rozpory-subeh-1 P2 rozpor | e2a-3.md bod 6 (ActivityPatternTest) × e1a-1.md bod 2–3 (presun kódu do kariet) × e1a-3.md odsek „Najprv“
PROBLÉM: E2a napíše ActivityPatternTest na vetve, kde MainActivity ešte volá `updateTextColors(` (len v `updatePageColors` pre Domov a Preskúmať). Preto MainActivity nedostane
výnimku. E1a krok 1 tieto stránky ruší a farby kariet si prirodzene presunie do `PhotosTab`/`SearchTab`/`MoreTab` (nie sú aktivity). Po zlúčení v e1a-3 statický test na
MainActivity zlyhá. Výnimku pridať nesmie (zoznamy sa smú len skracovať) a e1a-3 zároveň hovorí „meň len to, čo žiada toto zadanie“ a „až keď sú zelené, pokračuj“. Programátor tak
stojí medzi dvoma zákazmi. To isté riziko platí pre ďalšie testy, ktoré E2a sprísni a E1a pred zlúčením nevidí: rozšírený SlovakTextsTest (prvýkrát preverí `strings_e1a.xml` na
„CLIP“, „Vyhľadávanie“, „PC server“, „Fossify“…) a DialogPatternTest (`getAlertDialogBuilder` a `setupDialogStuff` do 30 riadkov v presunutom kóde).
DÔKAZ: e2a-3.md:105-107 „každá trieda *Activity, ktorá dedí zo SimpleActivity, volá setupEdgeToEdge( a (updateTextColors( alebo setupTopAppBar(). Dnešné výnimky zapíš… (zoznam sa
smie už len skracovať)“; MainActivity@796bd5fdc: `updateTextColors` je len na :732-733 (`updatePageColors` → pageHome/pageExplore) a :964 (`refreshHomeFolders`, ktorý e1a-1 b. 3
maže), `setupTopAppBar` nevolá vôbec; SPOLOCNE.md:48 „Zoznamy výnimiek… smieš len skracovať“; e1a-3.md:83-84 „meň však len to, čo žiada toto zadanie“, :89-90 „až keď sú zelené,
pokračuj“.
ÚPRAVA: Do e1a-1.md bod 2 doplniť: „Farby kariet (dnes `updatePageColors`, MA:725-750) ostávajú volané z MainActivity: karta dá svoj koreň (napr. `MainTabPage.root`) a MainActivity
v `onResume` volá `updateTextColors(root)` pre každú kartu. Po zlúčení s E2a musí MainActivity prejsť testom ActivityPatternTest bez výnimky.“ Do e1a-3.md, odsek „Najprv“, doplniť:
„Po zlúčení sa na kód E1a prvýkrát uplatnia statické testy z E2a (ActivityPatternTest, rozšírené DialogPatternTest a SlovakTextsTest aj nad `strings_e1a.xml`, DeletePatternTest).
Ak zlyhajú, oprav kód alebo text E1a v commite zlúčenia. Patrí to k tomuto zadaniu. Zoznamy výnimiek nepredlžuj.“

## rozpory-subeh-2 P2 rozpor | e1a-3.md bod 4 „Dokončenie a kontrola úplnosti“, 1. odrážka
PROBLÉM: Zadanie žiada, aby každý zo 62 vstupov mal „PRÁVE JEDNO miesto podľa dodatku“. Dodatok v e1a-1 a rozhodnutia však viacero vstupov zámerne dávajú na dve karty: Fotoaparát,
`show_all`, „Dočasne zobraziť skryté“ a pole v lište. Test alebo tabuľka podľa doslovného znenia buď neprejde, alebo programátor odstráni vstup z jednej karty, čo je strata vstupu
proti A4 a A14.
DÔKAZ: e1a-3.md:153 „každý z 62 vstupov audit-1-mapa.md tab. 1 má PRÁVE JEDNO miesto podľa dodatku“; e1a-1.md:196 r. 1 „Priečinky: filter; Fotky, Hľadať, Viac: otvorí Hľadanie“,
:198 r. 3 „Fotky, Priečinky“, :199 r. 4 „Fotky, Priečinky“, :202 r. 11–12 „⋮ Fotky a Priečinky“; rozhodnutia-ui.md A4 „viditeľné na kartách Fotky a Priečinky“, A14 „v ⋮ Priečinkov
aj Fotiek“.
ÚPRAVA: V e1a-3.md bod 4 nahradiť „má PRÁVE JEDNO miesto podľa dodatku“ textom: „má práve to miesto (alebo tie miesta), ktoré mu dáva dodatok v e1a-1.md, stĺpec „Po kroku 2 / 3“.
Vstupy, ktoré dodatok zámerne dáva na viac kariet (r. 1, 3, 4, 11–12), majú v tabuľke riadok pre každú kartu. Žiadny iný vstup nesmie byť na dvoch miestach.“

## rozpory-subeh-3 P2 riziko | e1a-1.md bod 5 (pole v hornej lište a odkaz `directories_switch_searching`) × e2a-3.md bod 1 r. 13
PROBLÉM: A21 (E1a ho má čítať celý) žiada odkaz „Hľadať v celej knižnici“ hneď pod poľom. Audit-5 r. 13 nechal vykonávateľa otvorený („E2a (alebo E1a v strings_e1a.xml)“). Zadanie
e1a-1 o texte odkazu mlčí a zároveň dovoľuje nové kľúče v `strings_e1a.xml`. Programátor E1a teda pravdepodobne založí nový kľúč a prepne naň `activity_main.xml:36`. Súčasne E2a
prepíše hodnotu `switch_to_file_search`. Po zlúčení vzniknú dva kľúče pre jeden text, zmena E2a bude mŕtva a nikto to nezachytí. Krok e1a-2 navyše generuje snímky a zoznam zmien na
vetve, kde odkaz ešte znie „Prepnúť na vyhľadávanie súborov…“, čo zvádza text „opraviť“ už v E1a.
DÔKAZ: rozhodnutia-ui.md A21 „…odkaz „Hľadať v celej knižnici“ hneď pod poľom“; audit-5-texty.md r. 13 stĺpec etapa „E2a (alebo E1a v `strings_e1a.xml`)“; e2a-3.md:47-48
„switch_to_file_search … → „Hľadať v celej knižnici“. Línia E1a ten istý kľúč použije na karte Priečinky; layout nemeň.“; e1a-1.md:12 „nové kľúče len v strings_e1a.xml“;
activity_main.xml@796bd5fdc:36 `android:text="@string/switch_to_file_search"`.
ÚPRAVA: Do e1a-1.md bod 5 doplniť: „Text odkazu nemeň a nezakladaj preň nový kľúč. Odkaz ostáva `@string/switch_to_file_search` a na „Hľadať v celej knižnici“ ho prepíše línia E2a
(e2a-3 r. 13). Na tvojej vetve preto ešte znie po starom. Na snímkach to nehlás ako chybu a v zozname zmien použi budúci názov „Hľadať v celej knižnici“.“

## rozpory-subeh-4 P3 rozpor | e2a-1.md odsek „NESIAHAJ na“ (veta o T/ui/FunctionMap.kt) × e2a-1.md body 4–5 × e2a-2.md bod 3 × e1a-1.md Testy („NavigationMap a FunctionMap: prepíš
na nové miesta“)
PROBLÉM: E2a smie vo FunctionMap upraviť „len riadky Nastavení, ktorých účinok meníš“. E0′ však do FunctionMap dáva aj účinky hlavnej obrazovky typu „prepínač v configu“ (r. 11–14
„Dočasne zobraziť skryté/vylúčené“) a ConfirmationDialog. E2a ich mení: prepínače presúva z uložených nastavení do pamäte (b. 5) a mení dialóg mazania priečinkov (b. 4). Ak riadok
overuje uloženú hodnotu alebo typ dialógu, E2a ho podľa zákazu nesmie opraviť. E2a-2 tiež pridáva nový vstup „Kopírovať adresu“, ktorý by mal mať vlastný riadok, a „uprav len
riadky“ znie ako zákaz pridať riadok. E1a-1 má tabuľku „prepísať“. Ak zmení tvar riadkov (dátovú triedu, stĺpce) aj pri riadkoch Nastavení, zlúčenie s úpravami E2a v tých istých
riadkoch sa nedá vyriešiť mechanicky.
DÔKAZ: e2a-1.md:10-11 „V T/ui/FunctionMap.kt uprav len riadky Nastavení, ktorých účinok meníš.“; e0-1.md:149-150 FunctionMap = „vstupy BEZ novej aktivity → očakávaný účinok
(spustená služba s úlohou, ConfirmationDialog, schránka, prepínač v configu)“; e2a-1.md:89-96 (prepínače do pamäte); e2a-2.md:177-180 (nový riadok alebo tlačidlo „Kopírovať
adresu“); e1a-1.md:170 „prepíš na nové miesta“. Obsah FunctionMap z E0′ som nečítal (wt69 je mimo dosahu).
ÚPRAVA: V e2a-1.md vetu o FunctionMap nahradiť: „V T/ui/FunctionMap.kt smieš meniť OČAKÁVANÝ ÚČINOK každého riadku, ktorého účinok tvoja línia mení (riadky Nastavení, mazanie
priečinkov, „Dočasne zobraziť skryté/vylúčené“), a pridať riadky pre nové vstupy (napr. „Kopírovať adresu“). Vstup (id, miesto) riadkov hlavnej obrazovky nemeň, ten prepíše E1a.“
Do e1a-1.md, Testy, doplniť: „Tvar riadkov FunctionMap (dátovú triedu, stĺpce) pri riadkoch Nastavení nemeň. Nové stĺpce pridaj s predvolenou hodnotou, aby sa zlúčenie s E2a dalo
vyriešiť mechanicky.“

## rozpory-subeh-5 P3 riziko | e2a-1.md bod 5 (dočasné prepínače len v pamäti)
PROBLÉM: Dnes sú „Dočasne zobraziť skryté/vylúčené“ v SharedPreferences, ktoré Robolectric pred každým testom vyčistí. Po presune do `object` s `@Volatile` poľami prežije hodnota
medzi dymovými testami v tom istom sandboxe. MainMenuSmokeTest ťuká aj na `temporarily_show_hidden` a `temporarily_show_excluded` a predpokladá „čerstvé dáta“. Pribudnú aj nové
testy, ktoré prepínače zapínajú: E2a-2 položka albumu, E1a-1 ⋮ na Fotkách. Testy, ktoré nezačínajú čerstvou MainActivity (napr. ActivityLaunchSmokeTest pre MediaActivity, testy
viditeľnosti), potom môžu bežať so zapnutým zobrazením skrytých alebo vylúčených. Výsledok závisí od poradia testov a môže zakryť únik cez filter viditeľnosti (pravidlo 2) v
testoch oboch línií.
DÔKAZ: T/ui/SmokeEnv.kt@796bd5fdc (tearDown, pri `resetPicasso`): „v Robolectricu pri každom teste (statický stav prežíva v tom istom sandboxe), preto sa singleton po teste
uvoľní“; T/ui/MainMenuSmokeTest.kt:21-22 „Každá položka beží v čerstvých dátach appky“ a parametre = všetky id z menu_main.xml (vrátane :36 `temporarily_show_hidden` a :46
`temporarily_show_excluded`); helpers/Config.kt:97-103 (dnes prefs).
ÚPRAVA: Do e2a-1.md bod 5 doplniť: „Držiak je statický stav procesu a v Robolectricu prežíva medzi testami. V `T/ui/SmokeEnv.setUp` ho vynuluj (tú istú funkciu použi v teste „nový
proces“), aby každý dymový test začínal s vypnutými dočasnými prepínačmi ako dnes s čistými prefs.“

## rozpory-subeh-6 P3 rozpor | e2a-2.md bod 2 (riadok Spracovanie knižnice v Nastaveniach) × e1a-3.md bod 1 (riadok stavu vo Viac) × rozhodnutia A28
PROBLÉM: Tá istá funkcia dostane v dvoch vstupoch rôzne podmienky. Podľa A28 a e1a-3 ťuk na riadok stavu počas behu otvorí rozpis a „nepýta sa „Spustiť?“ na niečo, čo beží“. E2a-2
pre riadok v Nastaveniach stav behu nerieši. Dnes ťuk počas behu znova pošle `TASK_ALL`. Po E2a sa teda Nastavenia počas behu opýtajú „Spustiť…?“ a Viac nie.
DÔKAZ: rozhodnutia-ui.md A28 „počas behu spracovania ťuk na riadok stavu otvorí rozpis podľa úloh (nepýta sa „Spustiť?“ na niečo, čo beží)“; e1a-3.md:112 „mimo behu:
IndexStartFlow; počas behu: otvorí Rozpis podľa úloh“; SettingsActivity.kt@796bd5fdc:1428-1451 (ťuk bez kontroly behu → `IndexingService.start(TASK_ALL…)`); e2a-2.md:162-163 (o
behu nič).
ÚPRAVA: Do e2a-2.md bod 2, prvá odrážka, doplniť: „Počas behu spracovania (`IndexingService.liveProgress` nie je prázdne) ťuk na riadok dialóg štartu NEUKÁŽE a otvorí rozpis
(`showIndexDetail`), rovnako ako bude vo Viac (A28). Zahrň to do `IndexStartFlowTest` alebo do dymového testu.“

## rozpory-subeh-7 P3 chýba | e2a-1.md bod 1 (DeletePolicy) a e2a-2.md bod 1 (IndexStartFlow, „presný podpis napíš do výsledku“) × e1a-3.md body 2–3
PROBLÉM: E1a krok 3 má podpis aj príklady čítať „v jeho súbore a teste“. E2a-2 však podpis žiada len do výsledku pre vedúceho a príklady v súbore nežiada. E2a-1 vôbec nehovorí, že
DeletePolicy bude volať aj `MainActivity.deleteFolders`. Ten dostane len zoznam skutočných priečinkov po odfiltrovaní v DirectoryAdapter (Kôš, Obľúbené a zamknuté sú už preč).
E1a-3 zároveň DeletePolicy meniť nesmie. Ak E2a navrhne vstup len pre DirectoryAdapter (napr. so zoznamom `Directory` vrátane virtuálnych), E1a-3 ho nevie poctivo zavolať. Nikto
tiež nemá rozšíriť DeletePatternTest o MainActivity.
DÔKAZ: e1a-3.md:139 „podpis a príklady sú v jeho súbore a teste“; e1a-3.md:148 „Rozhodnutie tu ber z DeletePolicy (tá istá funkcia ako text potvrdenia v DirectoryAdapter)“, :175
„Nerob: Zmena … IndexStartFlow alebo DeletePolicy“; e2a-2.md:151-152 „presný podpis napíš do výsledku“; DirectoryAdapter.kt@796bd5fdc:712-735 (do `listener?.deleteFolders` idú len
skutočné, odomknuté priečinky); e2a-1.md:98-101 (DeletePatternTest nemá MainActivity).
ÚPRAVA: Do e2a-2.md bod 1 doplniť: „Nad verejným vstupom `IndexStartFlow` napíš KDoc s príkladom volania pre všetky tri druhy štartu (všetko, jedna úloha `TASK_PHASH`, chýba len
model). Línia E1a ho prečíta zo súboru.“ Do e2a-1.md bod 1 doplniť: „DeletePolicy bude volať aj `MainActivity.deleteFolders` (zapojí E1a v kroku 3), ktorá má len zoznam skutočných
priečinkov po filtri v DirectoryAdapter. Rozhodnutie Kôš/natrvalo preto musí ísť zavolať aj len s počtom skutočných priečinkov a `useRecycleBin`, bez objektov `Directory`. Opíš to
v KDoc.“ Do e1a-3.md bod 3 doplniť: „Pridaj MainActivity do zoznamu súborov v `DeletePatternTest`, ktoré sa musia pýtať DeletePolicy.“

## rozpory-subeh-8 P3 riziko | e2a-1.md bod 6 (dymový test mazania „pri priečinku“) × e1a-1.md bod 1 × e1a-3.md odsek „Najprv“ (zoznam typických konfliktov)
PROBLÉM: E2a-1 má napísať dymový test mazania priečinka. Ten beží v MainActivity, ktorú E1a súbežne prestavuje. Ak sa test pri prepnutí na Priečinky opiera o
`MainPagesAdapter.PAGE_FOLDERS` alebo o `nav_*` (tak to robí vzorový MainScreenSmokeTest), po zlúčení v e1a-3 sa testy neskompilujú alebo spadnú. E1a-3 tento súbor v zozname
konfliktov nemá, lebo ide o nový súbor bez textového konfliktu.
DÔKAZ: T/ui/MainScreenSmokeTest.kt@796bd5fdc:69 `val folders = MainPagesAdapter.PAGE_FOLDERS`; e1a-1.md:46-47 „PAGE_* nahraď MainTab na všetkých miestach“; e1a-3.md:88-89 (zoznam:
SettingsActivity, activity_settings.xml, FunctionMap, ScreenshotsTest, poistka.md, texty).
ÚPRAVA: Do e2a-1.md bod 6 (dymový test) doplniť: „Test mazania priečinka nesmie používať `MainPagesAdapter.PAGE_*`, `nav_*` ani id stránok Domov, Posledné a Preskúmať. Spoľahni sa
na predvolenú úvodnú stránku Priečinky a na `R.id.directories_grid`, ktoré E1a nemení.“ Do e1a-3.md, odsek „Najprv“, doplniť do zoznamu: „…a nové dymové testy E2a, ktoré spúšťajú
MainActivity (mazanie priečinka): po zlúčení ich prejdi, aj keď nemajú textový konflikt.“

## rozpory-subeh-9 P3 rozpor | rozhodnutia-ui.md A12 × A30 × e1a-2.md „Nerob“ × e1a-1.md dodatok r. 25 (a audit.md C5)
PROBLÉM: Na to, kto a kedy zapojí `IndexStartFlow` do riadku Podobné a duplikáty bez indexu, sú tri rôzne odpovede. A12 hovorí „zapojí E1a v kroku 2“ a audit C5 „E1a krok 2 (e1a-2
b. 3)“. A30, e1a-1 dodatok a e1a-2 „Nerob“ hovoria krok 3. Krok 1 E1a má čítať celý oddiel A1–A30 a SPOLOCNE dáva rozhodnutiam prednosť pred auditom aj plánom. Programátor kroku 2
tak dostane rozkaz aj zákaz naraz. Na vetve kroku 2 navyše `IndexStartFlow` ešte neexistuje.
DÔKAZ: rozhodnutia-ui.md A12 „Bez indexu riadok ponúkne spracovanie cez IndexStartFlow (zapojí E1a v kroku 2).“; A30 „3 Viac s odkazmi a zapojenie potvrdenia (po zlúčení E2a)“;
e1a-2.md:60 „potvrdenie pred spracovaním – krok 3“; e1a-1.md:212 r. 25 „krok 3: bez indexu cez potvrdenie“; audit.md C5 „E1a krok 2 cez IndexStartFlow(TASK_PHASH) (e1a-2 b. 3)“.
ÚPRAVA: V rozhodnutia-ui.md A12 opraviť „(zapojí E1a v kroku 2)“ na „(zapojí E1a v kroku 3, po zlúčení E2a – A30)“. Do e1a-1.md, Podklady, bod 3, doplniť: „Odkazy na „e1a-2 b. …“ v
audit.md kap. 3 a 6.3 sa vzťahujú na staré číslovanie. Zapojenie IndexStartFlow je krok 3.“

## rozpory-subeh-10 P3 nejasné | e1a-3.md body 1–3 (čísla riadkov SA a MA)
PROBLÉM: E1a krok 3 pracuje na strome po vlastnej prestavbe MainActivity (kroky 1–2) a po zlúčení E2a, ktorá výrazne zmenila SettingsActivity (IndexStartFlow, potvrdenia,
„Kopírovať adresu“, skrytý riadok). Zadanie však cituje čísla riadkov zo stromu 796bd5fdc bez upozornenia: `SA:1510-1533`, `SA:1737-1758`, `SA:1558-1587`, `SA:1730-1731`,
`SA:840-846`, `MA:705-708`, `MA:824-826`, `MA:509-522`. Len v bode 3 je slovo „pôvodne“. Programátor môže hľadať kód na nesprávnom mieste.
DÔKAZ: e1a-3.md:113, 117, 119, 127, 135, 142-144 (čísla bez „pôvodne“) a :147, 150 („pôvodne MA:1786“, „pôvodne MA:285-286…“).
ÚPRAVA: Na začiatok e1a-3.md, odsek „Podklady“, doplniť: „Všetky čísla riadkov `SA:` a `MA:` v tomto zadaní sú zo stromu 796bd5fdc. Po krokoch 1–2 a po zlúčení E2a už nesedia,
preto kód hľadaj podľa mena funkcie (`showIndexDetail`, `advancedHolders`, `setupIndexOverview`, `refreshHomeStatus`…).“

## rozpory-subeh-11 P3 rozpor | e1a-1.md bod 5 (nápoveda poľa) × e2a-3.md bod 1 r. 13 × rozhodnutia A21
PROBLÉM: Tá istá akcia (otvoriť Hľadanie nad celou knižnicou, SearchActivity) dostane v dvoch líniách dve mená. Nápoveda poľa na Fotkách a vo Viac bude „Hľadať v knižnici“ (E1a),
odkaz pod poľom na Priečinkoch „Hľadať v celej knižnici“ (E2a, A21). E2a-3 má pritom za cieľ „jedna vec, jedno meno“.
DÔKAZ: e1a-1.md:122-123 „Fotky a Viac „Hľadať v knižnici““; e2a-3.md:47 „→ „Hľadať v celej knižnici““; rozhodnutia-ui.md A21; e2a-3.md:23 „Texty – jedna vec, jedno meno.“
ÚPRAVA: V e1a-1.md bod 5 zmeniť „Fotky a Viac „Hľadať v knižnici““ na „Fotky a Viac „Hľadať v celej knižnici“ (rovnaké meno ako odkaz pod poľom na Priečinkoch, A21, e2a-3 r. 13)“.

## rozpory-subeh-12 P3 rozpor | SPOLOCNE.md pravidlo 9 (výnimka pre prepis commons) × e2a-3.md bod 1 r. 7, 12, 30, 32
PROBLÉM: SPOLOCNE žiada, aby prepis textu z commons bol vo `values-sk/strings_commons_sk.xml` „a pre ostatné jazyky aj vo `values/`“. E2a-3 pri `search_folders`, `search`,
`deleting_items`, `could_not_create_*` a `source_file_doesnt_exist` hovorí len o `vsk/`. Existujúci súbor prekrytí je tiež len vo `values-sk` (s
`tools:ignore=…MissingDefaultResource`). Programátor nevie, či má pridať aj kópie do `values/`. Tie by na anglickom telefóne zmenili anglický text knižnice na slovenský.
DÔKAZ: SPOLOCNE.md:41-42 „…musí byť vo values-sk/ … a pre ostatné jazyky aj vo values/“; e2a-3.md:45-46 „(prepis vo vsk/strings_commons_sk.xml …)“, :60 „prepis vo vsk/“, :65
„commons → prepis vo vsk/strings_commons_sk.xml“; values-sk/strings_commons_sk.xml@796bd5fdc:4-5 „predvolený (anglický) text týchto mien je v knižnici commons“ a
`tools:ignore="ExtraTranslation,MissingDefaultResource"`.
ÚPRAVA: V SPOLOCNE.md pravidle 9 spresniť výnimku: „Prepis textu z commons (rovnaký kľúč) patrí do `values-sk/strings_commons_sk.xml`. Do `values/` ho pridaj len vtedy, keď appka
ten kľúč už vo `values/` má (napr. `select_all`, `loading`). Inak ostáva anglický text knižnice.“

## rozpory-subeh-13 P3 rozpor | SPOLOCNE.md pravidlo 4 („mazanie cez Kôš + ConfirmationDialog“) × e2a-1.md bod 4 (Priečinky, `dialogs/ConfirmDeleteFolderDialog.kt`)
PROBLÉM: Pri priečinkoch e2a-1 ponecháva vlastný `ConfirmDeleteFolderDialog` (správa + varovný riadok) a mení len texty. Varovný riadok dnes plní `delete_warning` „UPOZORNENIE:
Chystáš sa vymazať %d priečinok“ aj vtedy, keď sa ide do Koša. Zadanie nehovorí, čo s ním. Výsledok môže v jednom dialógu povedať „pôjdu do Koša“ aj „Chystáš sa vymazať“. Zároveň
nie je jasné, či sa má dialóg nahradiť ConfirmationDialog podľa SPOLOCNE.
DÔKAZ: SPOLOCNE.md:26 „mazanie cez Kôš + ConfirmationDialog“; DirectoryAdapter.kt@796bd5fdc:685-689 (`delete_warning` → `ConfirmDeleteFolderDialog(activity, question, warning)`);
ConfirmDeleteFolderDialog.kt:9-15 (správa + `messageWarning`); audit-5-texty.md r. 4 „(aj keď ide do Koša) – nahradí ho text podľa skutočnosti z e2a-1“.
ÚPRAVA: Do e2a-1.md bod 4 doplniť: „Potvrdenie mazania priečinkov je `ConfirmationDialog` s textom z DeletePolicy (rovnako ako pri súboroch). `ConfirmDeleteFolderDialog` a text
`delete_warning` už mazanie priečinkov nepoužíva. Ak ich nič iné nepoužíva, zmaž ich a pridaj `ConfirmDeleteFolderDialog(` do `DeletePatternTest`.“ Ak má vlastný dialóg ostať,
uviesť výslovne, čo ukáže varovný riadok pri `TO_BIN`.

## rozpory-subeh-14 P3 nejasné | e2a-1.md „Overenie na konci kroku“ a e1a-1.md „Overenie na konci kroku“
PROBLÉM: Overenie medzikrokov nepokrýva to, čo krok mení. E2a-1 vyžaduje dymový test mazania (`-Pui`) a mení ScreenshotsTest, ale overenie žiadny beh `-Pui` nemá. Nový dymový test
sa tak prvý raz spustí až v kroku 2, keď už pod ním leží ďalšia práca. E1a-1 mení všetky menu a layouty hlavnej obrazovky, ale z overenia vyplýva len „cielené unit testy“:
neistota, či pôjdu MenuHandlersTest, LayoutBindingIdsTest, FastScrollerLayoutTest (podľa audit-3 C1 ich E1a priamo zasiahne), a chýba lint (baseline sa meniť nesmie). Chyby sa
ukážu až v bráne kroku 2.
DÔKAZ: e2a-1.md:103-104 (dymový test) vs :113-114 (overenie bez `-Pui`); e1a-1.md:185-187 „`:app:compileFossDebugKotlin`, `:app:detekt`, cielené unit testy a dymové testy“;
audit-3-plan.md kap. C1 (MenuHandlersTest, LayoutBindingIdsTest, FastScrollerLayoutTest – dopad E1a).
ÚPRAVA: V e2a-1.md, Overenie, doplniť: „…a `:app:testFossDebugUnitTest -Pui --tests 'org.fossify.gallery.ui.*'` (aspoň režim skúšobnej kópie).“ V e1a-1.md, Overenie, nahradiť
„cielené unit testy“ textom: „celý balík `org.fossify.gallery.conventions.*` (najmä MenuHandlersTest, LayoutBindingIdsTest, FastScrollerLayoutTest, ManifestTargetsTest),
`MainTabTest`, nové testy čistých funkcií a `:app:lintFossDebug`“.

OVERENÉ: Celé som prečítal SPOLOCNE.md, e0-1.md, e2a-1..3.md, e1a-1..3.md a rozhodnutia-ui.md. Z auditu som prečítal audit.md kap. 1–7, audit-3-plan.md kap. C a hlavné zistenia,
audit-1-mapa.md tab. 3 (S1–S30) a audit-5-texty.md hlavnú tabuľku (r. 1–41). Z plan-etapy.md som prešiel grep na súbežnosť a MainActivity.

Kód na strome 796bd5fdc (git show, nič
nemenené):
- MainActivity.kt: :188-205, :278-296, :725-740, :1060-1076, :1240-1258, :1300-1332, :1700-1716, :1740-1800 a grep na setupEdgeToEdge/updateTextColors
-
SettingsActivity.kt: :328-334, :716-722, :930-1010 (hľadanie v Nastaveniach), :1395-1600
- DirectoryAdapter.kt: :640-760
- PhotoPathsAdapter.kt: :335-420
-
ConfirmDeleteFolderDialog.kt, Config.kt (temp*), SpecialActivity.kt :135-160, PeopleActivity.kt :400-450
- grep na lištu „Späť“ (undo) v app/src/main/kotlin
- layouty a zdroje:
activity_main.xml (id, switch_to_file_search), page_explore.xml/page_home.xml, menu_main.xml (id), activity_settings.xml (id riadkov), values/strings.xml :95-136, values-
sk/strings_commons_sk.xml
- testy: T/ui/MainMenuSmokeTest.kt, SmokeEnv.kt (setUp/tearDown), MainScreenSmokeTest.kt :60-75

Súbory, ktorých sa podľa zadaní dotknú obe súbežné línie:
- SettingsActivity.kt: E2a-2 S1, S4, S9, S11–S14, S16/17, S28, skip riadok; E1a-1 setupStartPage a search_all_files; susedné bloky :1395-1426 a :1428+.
- activity_settings.xml
-
T/ui/FunctionMap.kt
- T/ui/ScreenshotsTest.kt: E2a :23, 154 a Sféra; E1a :74-77, 84 a snímky kariet.
- docs/testy/poistka.md
- helpers/Config.kt: E2a temp*; E1a smie pridávať
vlastnosti.

Sémantické väzby bez textového konfliktu:
- MainActivity proti novým statickým testom E2a (ActivityPatternTest, DialogPatternTest, DeletePatternTest, SlovakTextsTest
nad strings_e1a.xml)
- switch_to_file_search a search_folders: E2a mení text, E1a kľúč používa
- PhotoPathsAdapter: E2a mazanie, E1a updateItems/finishActMode a onDeleted v
MainActivity
- SearchScreen: E2a spoločný pomocník, E1a volá downloadClip
- dočasné prepínače v pamäti proti izolácii dymových testov

Textové konflikty pri týchto súboroch sú
podľa mňa mechanické, okrem FunctionMap (nález 4).

Nadväznosť:
- E0′ → E1a: MainTab.migrateStartPage/toStartPage, Destinations.similar(), EXTRA_FOCUS_ROW, ciele PcCamera, Pairing,
Changelog a Docs/Special sú v e0-1 B1/B2 zaručené.
- E2a → E1a-3: podpis IndexStartFlow a DeletePolicy zaručený nie je (nález 7).
- Posledný krok každého behu (e2a-3, e1a-2, e1a-3,
e0-1) má celú bránu podľa SPOLOCNE.
NEOVERENÉ: - Skutočný obsah a tvar T/ui/FunctionMap.kt a NavigationMap.kt z E0′. Pracovnú kópiu v wt69 som nečítal, preto je nález 4 podmienený tým, či FunctionMap obsahuje riadky
r. 11–14 alebo riadky mazania priečinkov.
- Či Robolectric naozaj nechá hodnotu objektu medzi konkrétnymi testami v poradí, v akom bežia. Opieram sa o komentár v SmokeEnv.kt, beh
som nerobil. Tiež som neoveril, či MediaActivity nuluje prepínač vylúčených okamžite alebo s oneskorením.
- Či git pri SettingsActivity (setupStartPage :1395-1426 proti
setupIndexOverview :1428+) naozaj ohlási konflikt. Medzi blokmi je jeden nezmenený riadok, preto predpokladám, že nie.
- Či `performIdentifierAction` na skrytej položke vráti true
(MainMenuSmokeTest po E1a).
- Možný únik cez filter viditeľnosti: karta Spomienka na Fotkách (brzda 30 min) sa po automatickom vypnutí „Dočasne zobraziť skryté“ v onStop
(MA:1309-1316, po 5 min) neobnoví, lebo visibilityChanged() sa podľa e1a-1 volá len z prepínača. Zdá sa, že to platí už dnes pre Domov. Neoveroval som, či Memories.build číta
temporarilyShowHidden cez Visibility práve takto, preto to nehlásim ako nález.
- Pokrytie bodov auditu C1–C48 vykonávateľmi (mimo môjho pohľadu) a OD-6 (odstránenie Nastavení a O
aplikácii z ⋮ albumu), ktoré žiadne zadanie 0.69.0 nemá.
- Gradle som nespúšťal.