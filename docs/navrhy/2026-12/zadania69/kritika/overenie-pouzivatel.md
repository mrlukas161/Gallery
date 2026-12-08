# overenie-pouzivatel
SÚHRN: Preveril som 14 nálezov oponenta. Platí 10, neplatia 4.

**Neplatné:**
- **pouzivatel-3** (pevný pás nad Fotkami) je kritika rozhodnutí D12 a A24, nevedie k strate.
-
**pouzivatel-4** (hľadanie z Priečinkov na 2 ťuky): s týmto dôsledkom rozhodnutie A21 výslovne počíta a mieri ho zoznamom zmien a odkazom pod poľom. Prenos textu do SearchActivity
je nová funkcia v súbore, na ktorý E1a nesmie siahať.
- **pouzivatel-8** (Kôš a Obľúbené skáču medzi čipom a mriežkou) je doslovný dôsledok A25.
- **pouzivatel-10** (riadok Sféra):
názov „Sféra“ zadanie uvádza, odkaz na hotové gule je mimo rozsahu.

**Platné:**
- **P2, jeden nález:**
  - **pouzivatel-5:** súhrn riadku úvodnej obrazovky by pri karte Viac
ukázal „Domov“ a pri Hľadať „Preskúmať“ (SA:1413-1425 a `toStartPage`).
- **P3, deväť nálezov:**
  - **pouzivatel-1:** Nastavenia na konci zoznamu Viac. Riešenie je jeden riadok
navrchu, bez presúvania sekcie Zálohy.
  - **pouzivatel-2:** popisy odkazových riadkov nie sú určené; znížené z P2.
  - **pouzivatel-6:** riadok Spracovanie knižnice sa v
Nastaveniach počas behu pýta „Spustiť?“, čo je v rozpore s A28.
  - **pouzivatel-7:** pás po aktualizácii nemá určené miesto ani cieľ.
  - **pouzivatel-9:** dve rôzne pomenovania
pre ten istý cieľ hľadania.
  - **pouzivatel-11:** emoji 🕰️ v karte Spomienka. Platí len táto časť, spoločný vzhľad riadkov Hľadať a Viac je mimo zadania.
  - **pouzivatel-12:**
zoznam zmien vynecháva premenovanie Posledných, presun úvodnej obrazovky, „Na upratanie“ a zmiznutý prepínač.
  - **pouzivatel-13:** „Kopírovať adresu“ by bolo vidno aj pri
vypnutom serveri (SA:1825).
  - **pouzivatel-14:** názov „Export a import nastavení“ neexistuje a chýba id riadku.

**Prehliadnuté (missed), P3:** veta v e1a-2 „nikdy oboje“
neplatí pre čip Sféry, ktorý sa ukazuje práve vtedy, keď je priečinok Sfera v mriežke. Programátor by mohol priečinok z mriežky vyradiť.

**not_checked:**
- presné výšky pásu a
riadkov a počet riadkov na displeji (len odhad zo štýlov commons);
- či sa ikona Nastavení s `ifRoom` dnes naozaj zmestí do lišty mimo Priečinkov;
- správanie TASK_ALL, keď už beží
iná úloha, nad rámec `onStartCommand`.

**Hlavné dôkazy:** /home/user/gallery/app/src/main/kotlin/org/fossify/gallery/activities/SettingsActivity.kt:1395-1455, 1705-1727,
1823-1825; /home/user/gallery/app/src/main/kotlin/org/fossify/gallery/activities/MainActivity.kt:395-397, 1427-1478, 1634-1643, 2747-2751;
/home/user/gallery/app/src/main/res/menu/menu_main.xml:73-77; /home/user/gallery/app/src/main/res/layout/page_home.xml:97-102;
/home/user/gallery/app/src/main/res/layout/activity_settings.xml:1786, 1801.

## pouzivatel-1 platí=True P3
PREČO: Tvrdenie platí. Dnes sú Nastavenia v ⋮ hlavnej obrazovky na všetkých stránkach. Na stránkach mimo Priečinkov sú Zoradiť, Filter a Stĺpce skryté, takže položka s `ifRoom` sa
môže ukázať priamo ako ikona v lište. Po e1a-1 bod 4 z ⋮ zmiznú. Ostatné položky ⋮ na Viac Lukáš nevidí („Ďalšie aplikácie“ je pri hide_google_relations skrytá), takže ⋮ na Viac
nemá žiadnu položku. Podľa e1a-3 je riadok Nastavenia predposledný. Mimo behu a bez Ďalších aplikácií má Viac 17 až 18 riadkov v 6 sekciách a riadky majú štýl Nastavení (padding
activity_margin hore aj dole). Nastavenia teda budú pod okrajom obrazovky. Poradie sekcií pochádza z plánu (plan-etapy 1.1), nie z rozhodnutí A1–A30, takže jeho úprava je v
rozsahu. Ide o zhoršenie cesty, nie o stratu vstupu, preto P3. Presun sekcie Zálohy na koniec, ktorý oponent navrhuje, nie je potrebný.
DÔKAZ: menu_main.xml:73-77 (`settings` s `showAsAction="ifRoom"`); MA:1431-1442 (sort/filter/column_count skryté mimo Priečinkov); e1a-1.md bod 4 „Sféra, Nastavenia a O aplikácii z
⋮ ZMIZNÚ“; e1a-3.md bod 1, tabuľka: sekcia Aplikácia je posledná, Nastavenia je v nej tretí riadok; commons values.xml:3302-3308 `SettingsHolderTextViewStyle` (paddingTop/Bottom =
activity_margin).
ÚPRAVA: e1a-3.md bod 1, pod tabuľku doplniť: „Riadok **Nastavenia** je PRVÝ riadok karty Viac, nad sekciou Spracovanie knižnice, bez nadpisu sekcie. Dnes je v ⋮ na každej stránke a
vo Viac sa nesmie stratiť pod okrajom obrazovky. V sekcii Aplikácia potom ostávajú Skontrolovať aktualizácie, Čo je nové, O aplikácii a Ďalšie aplikácie Fossify. Snímka kroku 3
(1200×2670) musí ukázať riadok Nastavenia bez posúvania.“ Do changelogu e1a-3 doplniť: „Nastavenia nájdeš na karte Viac hneď navrchu.“

## pouzivatel-2 platí=True P3
PREČO: Zadanie žiada „riadky s názvom a jednoriadkovým popisom… vzhľad ako riadky Nastavení“ a názvy z tých istých kľúčov. Text popisu odkazových riadkov však neurčuje. Najbližšie
po ruke sú popisy Nastavení a tie sľubujú účinok ťuknutia (spustí server, uloží zálohu). Vo Viac by klamali, lebo ťuk len otvorí Nastavenia (A28). Že sú to odkazy, rozhodol vedúci
(A28). Chýba len pravdivý popis, preto P3, nie P2.
DÔKAZ: values/strings.xml:171 `pc_server_tap_to_start` „Vypnutý — ťuknutím spustíš server; adresa pre PC sa rovno skopíruje do schránky“; :172 `pc_server_running_at` „…Ťuknutím
zastavíš · podržaním znova skopíruješ adresu“; strings_family_backup.xml:6 `fb_backup_summary` „Uloží osoby…“; :8 `fb_restore_summary`; strings_server_rychlost.xml:7
`srv_battery_hint_action` „Ťukni a…“; e1a-3.md bod 1 („Názvy riadkov ber z existujúcich textov Nastavení“); rozhodnutia A28.
ÚPRAVA: e1a-3.md bod 1, pod vetu „Názvy riadkov ber z existujúcich textov Nastavení…“ doplniť: „Riadky, ktoré len otvoria Nastavenia na danom riadku (Server pre PC, všetky riadky
sekcie Zálohy, Skontrolovať aktualizácie v ostrej appke), majú jeden spoločný nový popis „Otvorí Nastavenia na tomto riadku“ (`strings_e1a.xml`). Popisy riadkov Nastavení, ktoré
opisujú účinok ťuknutia (`pc_server_tap_to_start`, `pc_server_running_at`, `fb_backup_summary`, `fb_restore_summary`, `srv_battery_hint_action` a podobné), vo Viac NEPOUŽÍVAJ. Unit
test tabuľky: každý riadok s cieľom „Nastavenia → …“ má tento popis.“ Do changelogu e1a-3: „Server pre PC, zálohy osôb a kontrola aktualizácií sú na karte Viac zatiaľ odkazmi:
otvoria Nastavenia priamo na správnom riadku.“

## pouzivatel-3 platí=False P3
PREČO: Ide o kritiku rozhodnutí D12 („Spomienka je pevný riadok nad mriežkou Fotiek už v E1a“) a A24 („pri dosiahnutí stropu pevný pás nad mriežkou povie…“). Návrh mení, kedy sa
veta o strope ukazuje, teda mení A24. Pás nespôsobuje stratu dát, funkcie ani vstupu a nie je nevykonateľný, preto podľa pravidiel posudku nie je nálezom. Výšky v nájdenom náleze
sú odhad, nie overený údaj. Časť o emoji 🕰️ v karte Spomienka je pravdivá a je zahrnutá v pouzivatel-11.
DÔKAZ: rozhodnutia-ui.md D12; A24; page_home.xml:79-123.
ÚPRAVA: 

## pouzivatel-4 platí=False P3
PREČO: Opísané zhoršenie (dnes 1 ťuk do Hľadania aj z Priečinkov, po zmene 2 ťuky, napísaný text sa neprenesie) je v kóde pravdivé. Je to však priamy dôsledok OD-3 a A21 a A21 s
ním výslovne počíta: „Lukáš má dnes zapnuté hľadanie v celej knižnici…, preto to musí byť v zozname zmien a odkaz… hneď pod poľom“. Obe opatrenia v zadaniach sú (e1a-1 bod 5, e1a-2
changelog). Neprenesenie textu nie je strata: odkaz `directories_switch_searching` ani dnes text neprenáša. Prenos dopytu cez `EXTRA_QUERY` je nová funkcia v SearchActivity. Na tú
E1a nesmie siahať ani v kroku 3, ten uvoľňuje len SettingsActivity a MainActivity. Návrh, aby changelog menoval zmiznutý prepínač, je zahrnutý vo verdikte pouzivatel-12.
DÔKAZ: MA:1467-1478 (pri `searchAllFilesByDefault` hneď `launchSearchActivity`); MA:395-397 a 1634-1643 (odkaz spustí SearchActivity bez extras); SearchActivity.kt:65-74 (číta len
savedInstanceState); rozhodnutia A21, OD-3; e1a-3.md úvod („NEPLATIA pre SettingsActivity, MainActivity a ich testy“).
ÚPRAVA: 

## pouzivatel-5 platí=True P2
PREČO: Overené. Dialóg aj súhrn riadku dnes skladajú texty z `nav_home`, `nav_folders`, `nav_recent` a `nav_explore` a súhrn číta `start_page`. Zadanie hovorí len „ponúkne 4 karty
a zapíše `start_tab` AJ starý `start_page`“. Neurčuje, odkiaľ súhrn číta a ktoré texty má použiť. Pri najmenšej zmene (prepíše sa len zápis) ukáže súhrn cez `toStartPage` pri karte
Viac (0) „Domov“ a pri karte Hľadať (3) „Preskúmať“. Pokyn „nemaž nav_*“ bez dôvodu navádza tieto kľúče ponechať v riadku. Lukáš by v Nastaveniach videl mená stránok, ktoré
zanikli.
DÔKAZ: SA:1395-1411 (RadioItem 0..3 s `nav_home`, `nav_folders`, `nav_recent`, `nav_explore`, výber podľa `start_page`); SA:1413-1425 `updateStartPageSummary` (0 → nav_home, 3 →
nav_explore); e0-1.md B1 `toStartPage` (PHOTOS → 2, FOLDERS → 1, SEARCH → 3, MORE → 0); values/strings.xml:578-581.
ÚPRAVA: e1a-1.md bod 7, vetu „Kľúče textov `nav_home`, `nav_recent`, `nav_explore` nemaž.“ nahradiť: „Dialóg (vybraná položka) aj súhrn riadku (`updateStartPageSummary`) čítajú
`start_tab` (cez `MainTab.fromKey`; keď kľúč chýba, rovnaká migrácia ako pri štarte). Voľby aj súhrn používajú TIE ISTÉ texty ako spodná lišta (Fotky, Priečinky, Hľadať, Viac).
`nav_home`, `nav_recent` a `nav_explore` riadok už nepoužíva. Kľúče nemaž len preto, že nepoužité kľúče sa upracú neskôr. Test: po voľbe Viac súhrn ukáže „Viac“ (nie „Domov“), po
voľbe Hľadať ukáže „Hľadať“ (nie „Preskúmať“).“

## pouzivatel-6 platí=True P3
PREČO: Overené. Ťuk na riadok Spracovanie knižnice v Nastaveniach dnes spustí TASK_ALL bez ohľadu na to, či spracovanie beží. Podľa e2a-2 bod 2 sa pred to vloží IndexStartFlow,
takže počas behu sa Nastavenia opýtajú „Spustiť…?“. A28 to isté na Viac výslovne zakazuje („nepýta sa ‚Spustiť?‘ na niečo, čo beží“), ale e2a-2 o stave behu mlčí. Ten istý riadok
by sa tak na dvoch miestach správal rôzne. Na Viac nie je určené ani podržanie riadku stavu, hoci v Nastaveniach podržanie otvára rozpis. Pozor: počas behu jednej úlohy dnes ťuk v
Nastaveniach pridá ostatné úlohy. Po úprave to pôjde až po dobehnutí, rovnako ako na Viac podľa A28.
DÔKAZ: SA:1428-1451 (ťuk → TASK_ALL bez kontroly behu); SA:1452-1455 (podržanie = `showIndexDetail`); IS:1015 `liveProgress`; rozhodnutia A28; e2a-2.md bod 2; e1a-3.md bod 1,
riadok „stav“.
ÚPRAVA: e2a-2.md bod 2, k riadku Spracovanie knižnice doplniť: „Počas behu spracovania (rovnaká podmienka, akú používa ticker stavu, napr. neprázdny `IndexingService.liveProgress`)
sa ťuk na riadok NEPÝTA „Spustiť…“, ale otvorí rozpis `showIndexDetail`, rovnako ako ťuk na riadok stavu vo Viac (A28). Podmienku „beží“ daj do čistej časti IndexStartFlow, nech ju
E1a použije tiež. Dymový test: počas behu ťuk neukáže dialóg IndexStartFlow.“ e1a-3.md bod 1, riadok „stav“ doplniť: „Podržanie riadku stavu otvorí rozpis (ten istý spoločný
pomocník), rovnako ako v Nastaveniach.“

## pouzivatel-7 platí=True P3
PREČO: Bod 12 určuje text, tlačidlo a podmienku, ale nie umiestnenie („Nesmie prekryť obsah ani lištu“ nehovorí kde, ani na ktorej karte). Text nikam neodkazuje. Pás sa ukazuje len
používateľovi, ktorý appku používal už pred touto verziou, teda presne tomu, kto bude hľadať Ľudí, Na upratanie a Kôš. Dnešné `checkWhatsNewDialog` má prázdny zoznam vydaní, takže
zmeny po aktualizácii appka sama neukáže. Oponentov text, ktorý menuje Dokumenty v Priečinkoch, by v kroku 1 nebol pravdivý (Dokumenty sú vtedy ešte na Hľadať). Lepšie je odkázať
na Čo je nové, cieľ pre to už je v Destinations.
DÔKAZ: e1a-1.md bod 12; MA:2747-2751 (`checkWhatsNew` s prázdnym `arrayListOf<Release>()`); e0-1.md B2 (Destinations má cieľ „čo je nové“); plan-etapy.md:305.
ÚPRAVA: e1a-1.md bod 12 doplniť: „Umiestnenie: v `activity_main.xml` tesne nad spodnou lištou, rovnaký na každej karte, najviac dva riadky textu. Nie je súčasťou pevného pásu
Fotiek ani riadku Zbierok. Tlačidlá: „Rozumiem“ a „Čo je nové“ (`Destinations` → ChangelogActivity). Obe pás natrvalo skryjú. Text: „Domov a Preskúmať sme rozdelili do kariet dole.
Čo kde nájdeš, ukáže Čo je nové.““

## pouzivatel-8 platí=False P3
PREČO: Opisované „skákanie“ Koša a Obľúbených medzi čipom a mriežkou je priamy a vedomý dôsledok A25: „čip sa ukáže vtedy, keď priečinok v mriežke nie je (teda aj pri prázdnych
Obľúbených a prázdnom Koši…). Rozhoduje sa zo zoznamu, ktorý mriežka naozaj ukazuje.“ Žiadny vstup ani dáta sa nestrácajú, je to len iný návrh rozhodnutia. Veta „Čo uvidí
používateľ“ o Obľúbených a Koši je pravdivá. (Pri Sférach pravdivá nie je, pozri missed.)
DÔKAZ: rozhodnutia A25; D2; MA:2135-2163; e1a-2.md „Čo uvidí používateľ“.
ÚPRAVA: 

## pouzivatel-9 platí=True P3
PREČO: Ten istý cieľ (SearchActivity bez režimu) dostane na Fotkách a Viac nápovedu „Hľadať v knižnici“ a pod filtrom Priečinkov odkaz „Hľadať v celej knižnici“ (e2a-3 r. 13).
Línia E2a pritom zjednocuje práve pravidlo „Tá istá vec sa všade volá rovnako“ a A21 menuje odkaz „Hľadať v celej knižnici“. Kľúč `switch_to_file_search` má do zlúčenia E2a ešte
dlhý text, preto v kroku 1 treba dočasný kľúč a v kroku 3 prechod. Tvrdenie, že nápoveda na Viac sa dá čítať ako filter, je špekulácia, preto ho do zdôvodnenia nepreberám.
DÔKAZ: e1a-1.md bod 5 („Fotky a Viac „Hľadať v knižnici““); e2a-3.md bod 1 r. 13 (`switch_to_file_search` → „Hľadať v celej knižnici“); values-sk/strings.xml:30 (dnes „Prepnúť na
vyhľadávanie súborov vo všetkých viditeľných priečinkoch“); rozhodnutia A21; e2a-3.md „Čo uvidí používateľ“.
ÚPRAVA: e1a-1.md bod 5: „Fotky a Viac „Hľadať v knižnici““ zmeniť na „Fotky a Viac: „Hľadať v celej knižnici“ (rovnaký text ako odkaz pod filtrom Priečinkov; v tomto kroku nový
kľúč v `strings_e1a.xml`, lebo `switch_to_file_search` zmení až E2a)“. Do e1a-3.md bod 4 doplniť: „Nápovedu poľa na Fotkách a Viac prepni na `switch_to_file_search` (po E2a „Hľadať
v celej knižnici“) a dočasný kľúč z kroku 1 zmaž.“

## pouzivatel-10 platí=False P3
PREČO: Tvrdenie „zadanie neurčuje názov“ neplatí. e1a-1 bod 3 menuje riadok tučne **Sféra**, presne podľa slovníka (SPOLOCNE pravidlo 4). Popis riadkov zadanie neurčuje pri žiadnom
riadku, ktorý koná priamo, a vymyslieť ho je bežná práca programátora. Odkaz zo snímania na zoznam hotových gúľ je nová funkcia mimo rozsahu čistého presunu (D11).
SphereCaptureActivity dnes otvára len prehliadač posledného výsledku (riadok 1304).
DÔKAZ: e1a-1.md bod 3 („riadok **Sféra** (dnes ⋮…)“); SPOLOCNE.md pravidlo 4; sphere/SphereCaptureActivity.kt:1304; strings_sfera_capture.xml:4.
ÚPRAVA: 

## pouzivatel-11 platí=True P3
PREČO: Overené. Zadania zakazujú emoji v kartách Hľadať (e1a-1 bod 3), v nápovedách (bod 5), v čipoch (e1a-2) aj vo Viac (e1a-3). Karta Spomienka sa však presúva 1 : 1 s emoji 🕰️ a
nikto ju nemení. Na karte Fotky by ostala ako jediné miesto s emoji. Druhá časť návrhu (spoločný layout riadku pre Hľadať aj Viac) je dizajnová zmena nad rámec zadania (vkus),
preto ju nepreberám.
DÔKAZ: page_home.xml:97-102 (`android:text="🕰️"` v karte `home_memories`); e1a-1.md bod 3 („Emoji v kartách nahraď vektorovými ikonami“ len pri Hľadať); e1a-2.md bod 1 („žiadne
emoji“); e1a-3.md bod 1 („žiadne emoji“).
ÚPRAVA: e1a-1.md bod 3, Fotky, k odrážke karta **Spomienka** doplniť: „Emoji 🕰️ v karte (`page_home.xml:101`) nahraď vektorovou ikonou, tou istou ako pri odkaze „Všetky spomienky
›“. Rozloženie karty inak nemeň.“

## pouzivatel-12 platí=True P3
PREČO: Zoznam povinného obsahu changelogu v e1a-3 (a v e1a-2) vynecháva zmeny, na ktoré Lukáš narazí hneď. Posledné sa premenujú na Fotky a presunú sa na prvé miesto (na tretej
pozícii je teraz Hľadať). Úvodná stránka Domov aj Preskúmať sa migruje na Hľadať. Karta „Na upratanie“ sa volá „Podobné a duplikáty“. Prepínač „Vyhľadávať medzi všetkými súbormi…“
v Nastaveniach zmizne. E2a pri zmiznutých voľbách výslovne žiada menovať ich presne (e2a-3 changelog), E1a takú požiadavku nemá. Vetu o Obľúbených a Koši nepreberám, A25 ju
nevyžaduje a „kde je Kôš“ už v zozname je.
DÔKAZ: menu_bottom_nav.xml:6-20 (dnes Domov · Priečinky · Posledné · Preskúmať); e1a-1.md bod 1; e0-1.md B1 (0 a 3 → SEARCH); values/strings.xml:590 `home_cleanup_title` „Na
upratanie“; values-sk/strings.xml:204 `search_all_files`; e1a-1.md bod 7 (riadok skrytý); e1a-3.md „Výsledok – changelog“.
ÚPRAVA: e1a-3.md „Výsledok“, k zoznamu povinného obsahu changelogu doplniť: „Musí povedať aj: Posledné sa volajú Fotky a sú v lište prvé zľava, na tretej pozícii je teraz Hľadať;
kto mal ako úvodnú obrazovku Domov alebo Preskúmať, otvorí sa mu karta Hľadať (zmena v Nastaveniach → Obrazovka po spustení); karta Na upratanie sa volá Podobné a duplikáty a je na
karte Viac; z Nastavení zmizol prepínač „Vyhľadávať medzi všetkými súbormi namiesto priečinkov na hlavnej obrazovke“ (použi presne toto meno).“

## pouzivatel-13 platí=True P3
PREČO: Overené. `copyServerLink` pri vypnutom serveri (alebo bez Wi-Fi adresy) potichu skončí na `?: return`. Dnešné podržanie preto kopíruje len pri `isRunning`. Zadanie žiada
„viditeľný riadok alebo tlačidlo“, ale neurčuje, kedy je vidno. Trvalo viditeľné „Kopírovať adresu“ by pri vypnutom serveri nerobilo nič. Lukáš sa na tento riadok dostane aj
odkazom z Viac (e1a-3).
DÔKAZ: SA:1823-1825 (`val link = HttpSyncService.shareUrl() ?: return`); SA:1724-1727 (podržanie len pri `isRunning`); SA:1709-1721 (pri spustení sa adresa skopíruje sama; bez
adresy sa ukáže návod na kábel).
ÚPRAVA: e2a-2.md bod 3, k odrážke Server pre PC doplniť: „„Kopírovať adresu“ je vidno len keď server beží a má adresu (`HttpSyncService.isRunning && HttpSyncService.shareUrl() !=
null`). Inak je skryté a viditeľnosť sa obnoví spolu so súhrnom riadku (`updatePcServerSummary`). Dymový test: pri vypnutom serveri „Kopírovať adresu“ nie je vidno.“

## pouzivatel-14 platí=True P3
PREČO: Overené. Text „Export a import nastavení“ v appke ani v commons nie je. Nastavenia majú dva riadky, „Exportovať nastavenia“ a „Importovať nastavenia“. Ten istý bod zadania
pritom žiada názvy z existujúcich kľúčov a pri ostatných odkazoch uvádza id riadku, len tu nie. Ide o rozpor vnútri jedného bodu a programátor ho rozhodne náhodne.
DÔKAZ: commons-aar res/values-sk/values-sk.xml:432 `export_settings` „Exportovať nastavenia“, :543 `import_settings` „Importovať nastavenia“; activity_settings.xml:1786
`settings_export_holder`, :1801 `settings_import_holder`; grep „Export a import nastavení“ v app/src/main/res = 0; e1a-3.md bod 1.
ÚPRAVA: e1a-3.md bod 1, riadok tabuľky „| | Export a import nastavení | Nastavenia → riadok exportu nastavení (OD-7) |“ zmeniť na „| | Exportovať nastavenia (názov z kľúča
`export_settings`) | Nastavenia → `settings_export_holder` (hneď pod ním je Importovať nastavenia; OD-7) |“.

## DOPLNENÉ-1 P3 | e1a-2.md „Čo uvidí používateľ“ („Každá zbierka má jedno miesto: buď je ako priečinok v mriežke, alebo ako čip v riadku – nikdy oboje.“) proti tabuľke čipov,
riadok Sféry
PROBLÉM: Čip Sféry sa podľa tabuľky (a D3) ukáže práve vtedy, keď je priečinok `Pictures/Sfera` vo viditeľnom zozname priečinkov. Ten istý priečinok je teda spravidla aj v mriežke,
okrem prípadu zoskupenia podpriečinkov. Veta „nikdy oboje“ preto pri Sférach neplatí. Programátor, ktorý ju berie doslova, môže priečinok Sfera z mriežky vyradiť, čím zmení
Priečinky (porušenie OD-1, D11 a pravidla 7). Alebo do changelogu napíše nepravdu. A25 pravidlo „jedno miesto“ určuje len pre Obľúbené a Kôš.
DÔKAZ: e1a-2.md tabuľka čipov, riadok Sféry („len keď je priečinok Sféry (`Pictures/Sfera`…) v zozname VIDITEĽNÝCH priečinkov… pred zoskupením podpriečinkov“); rozhodnutia D3, A25
(„Obľúbené a Kôš sú buď priečinkom v mriežke, alebo čipom“); sphere/SphereStitchService.kt:255, 267 (priečinok Pictures/Sfera je obyčajný priečinok MediaStore).
ÚPRAVA: e1a-2.md „Čo uvidí používateľ“, druhú vetu nahradiť: „Obľúbené a Kôš majú vždy práve jedno miesto: buď sú priečinkom v mriežke, alebo čipom v riadku (A25). Čip Sféry je
skratka k priečinku `Pictures/Sfera`. Priečinok ostáva v mriežke ako dnes a NEVYRAĎUJ ho z nej. Dokumenty a Špeciálne fotky nie sú priečinky, majú len čip.“
