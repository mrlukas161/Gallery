# Zjednotenie appky – rozhodnutia vedúceho (7. 12. 2026)

Podklady: `plan-etapy.md` (realizačný plán konceptu B „štyri karty") a `plan-kritika.md` (nezávislá oponentúra).
Verdikt oponentúry „realizovateľné po úprave" prijímam. Kde sa plán a oponentúra líšia, platí tento súbor.

## Smer
Štyri karty dole: **Fotky · Priečinky · Hľadať · Viac**. Každý cieľ má jedno miesto. Nastavenia obsahujú len
voľby, všetko, čo niečo spúšťa, je vo Viac. Všetky zoznamy fotiek majú jednu mriežku a jedno výberové menu.
Mazanie vždy cez Kôš s jedným potvrdením.

## Rozhodnutia k otvoreným bodom plánu
| # | Rozhodnutie |
|---|---|
| OD-1 | (c) jedna MainActivity, pohľady v `MyViewPager`, radiče kariet (`MainTabPage`). Kód Priečinkov sa nepresúva. |
| OD-2 | Uložená úvodná stránka Domov → karta Hľadať. Preskúmať → Hľadať, Posledné → Fotky. |
| OD-3 | Pole v hornej lište: na Fotkách, Hľadať a Viac otvorí Hľadanie; na Priečinkoch sa správa podľa nastavenia `searchAllFilesByDefault` ako dnes (A38). Commons sa neupravuje. |
| OD-4 | Hľadanie priamo v karte až neskôr (po E4). |
| OD-5 | **Podľa oponentúry (Z1, Z2):** v E1 sa na `config.showAll` nesiaha, trvalý režim ostáva. Prechod na „showAll z intentu", šípka späť pri SHOW_ALL a migrácia importu sú samostatná etapa E1c. |
| OD-6 | Nastavenia a O aplikácii ostávajú v prehliadači, z ⋮ priečinka sa odstránia. |
| OD-7 | Export a import nastavení ostáva v Nastaveniach, vo Viac → Zálohy len odkaz. |
| OD-8 | Snímky obrazoviek sa do gitu zatiaľ NECOMMITUJÚ. Generujú sa na požiadanie pre vedúceho (prehľadové listy). Prehodnotiť, keď budú stabilné. |
| OD-9 | **Podľa oponentúry (D5):** Hľadanie prejde na spoločnú mriežku až v E4, nie v E3. Zoznamový režim a „Zobraziť názvy súborov" sa nesmú stratiť bez náhrady. |
| OD-10 | Samostatná obrazovka „Spracovanie knižnice" (stav + spúšťače). Je aj cieľom ťuknutia na notifikáciu (Z3: bez `CLEAR_TOP`, cez `TaskStackBuilder`). |
| OD-11 | Podržanie = výber aj v Označiť tváre. |
| OD-12 | Vypnutý Kôš ostáva ako voľba, mazanie je vtedy vždy s potvrdením so slovom „natrvalo". „Preskočiť Kôš" a „nepýtať sa znova" v dialógu mazania zanikajú (železné pravidlo: Kôš + potvrdenie). Natrvalo sa maže len v Koši. Lukášovi to treba v zozname zmien povedať. Mazanie po hesle musí tiež potvrdzovať (D4). |
| OD-13 | Jedna zbierka „Pohyblivé fotky a panorámy" s filtrom. Sféry sú samostatná zbierka. |
| OD-14 | Strop 3000 na Fotkách zatiaľ ostáva s odkazom „Staršie fotky ›". Stránkovanie celej knižnice je samostatná úloha, ktorú treba spraviť skôr, než budú Fotky predvolenou kartou. |

## Rozhodnutia k nálezom oponentúry
- **D1** po otočení vždy zavolať `onShown` aktuálnej karty; test overuje obsah, nielen index.
- **D2** Zbierky neukazujú Obľúbené ani Kôš, kým sú pripnuté v mriežke. Import z Picasa má jedno miesto (Viac).
- **D3** Čip Sféry len keď je `Pictures/Sfera` viditeľný (nie zamknutý, vylúčený ani skrytý). Spresnené v A25.
- **D6** Hľadanie osôb musí nájsť aj časť mena. Pod čipom Text ostáva filter druhu dokumentu.
- **D7** Brána = statické testy (vždy) + dymové testy. Kým sú Actions vypnuté, bežia dymové testy na
  Robolectricu v kontajneri (línia „poistka", už v 0.68). Po zapnutí Actions pribudnú inštrumentované dymové
  testy na emulátore podľa `tvare-e-ci.yml` (zmena `.github` až so súhlasom Lukáša).
- **D8** K `NavigationMap` pribudne `FunctionMap` (funkcia → účinok).
- **D9** V E5 tabuľka všetkých riadkov s triedou (voľba / spúšťač / výpočet / hybrid). `face_auto` je voľba a
  ostáva v Nastaveniach, `face_accuracy` je výpočet a ide do „Spracovanie knižnice".
- **D11** E1 sa delí na E1a (čistý presun) a E1b (živé ovládanie vo Viac).
- **D12** E6 sa ruší. Spomienka je pevný riadok nad mriežkou Fotiek už v E1a; pás nad mriežkou má najviac jeden
  riadok (spresnené v A39).
- **D13** Pred E0′ audit po zlúčení línií 0.68 (čísla riadkov, `PhotoGridState`, `RecentPaths.visible`).
- **D14** E7 bez lišty „Späť" pri priradení tváre (nemeníme protokol rodiny ani `family.db`).
- Drobné d1–d8 sa zapracujú do príslušných etáp (REVIEW intenty, texty z commons s tykaním, odkaz v PICK,
  počty cez Visibility, rodič PcCamera a Changelog, ťuk na notifikácie hotových úloh).

## Poradie vydaní
| Vydanie | Etapy | Čo uvidí Lukáš |
|---|---|---|
| 0.68.0 | línie opráv + „poistka" (statické a dymové testy) | Opravy, Sféra, hľadanie, spracovanie. Navigácia sa nemení. |
| 0.69.0 | E0′ (audit, `MainTab`, `Destinations`) + **E2a** + **E1a** | Štyri karty (čistý presun), Zbierky, rovnaké dialógy a slová, mazanie Kôš + potvrdenie, spustenie spracovania s potvrdením. |
| 0.69.1 | **E5 + E1b** | Viac naplno, Nastavenia len voľby, obrazovka „Spracovanie knižnice", notifikácie vedú na miesto. |
| 0.69.2 | E1c | „Zobraziť všetko" z intentu, šípka späť, migrácia importu. |
| 0.70.0 | E3 (bez Hľadania) | Dokumenty, Pohyblivé fotky, Spomienka a klaster z Miest v jednej mriežke. |
| 0.70.x | E4 | Jedno hľadanie s čipmi na spoločnej mriežke (po rozhodnutí o modeli hľadania). |
| 0.71 | E7 (bez Späť), E8 | Jeden tok práce s tvárami, upratanie. |

E2a a E1a idú súbežne v dvoch líniách (E2a: adaptéry mazania, dialógy, texty; E1a: MainActivity a layouty
hlavnej obrazovky), zlúčenie v poradí E2a → E1a. Každá etapa má vlastnú nezávislú kontrolu diffu a bránu.

---

# Rozhodnutia po audite kódu (8. 12. 2026)

Podklad: `../audit-069/audit.md` (súhrn pre línie) a päť preverených častí `audit-1-mapa.md` … `audit-5-texty.md`
(kód 0.68.0, commit `2c765834b`). Audit našiel 48 vecí, ktoré by sa pri prestavbe mohli stratiť (C1–C48), a nechal
desať otázok na vedúceho (Q1–Q10). Kde sa tento oddiel líši od rozhodnutí OD/D vyššie, platí tento oddiel.

## Odpovede na otázky auditu
| # | Otázka | Rozhodnutie |
|---|---|---|
| A1 | Q1 – podržanie s celým menu v Priečinkoch pri výbere pre inú appku (GET_CONTENT `image/*`, `video/*`) | Ostáva ako dnes (čistý presun, D11). Zjednotenie s PICK je samostatná drobnosť po 0.69.0. |
| A2 | Q2 – potiahnutie prstom medzi kartami | Ostáva (dnes funguje medzi štyrmi stránkami). Riadok Zbierok si vodorovné gesto, ktoré na ňom začne, berie pre seba – nikdy neprepne kartu. |
| A3 | Q3 – názov zbierky pre SpecialActivity | V 0.69.0 sa volá ako doteraz: **„Špeciálne fotky"** (čip aj nadpis; obsahuje panorámy, pohyblivé fotky, HDR a RAW). Názov z OD-13 sa odkladá do E3, kde sa rozhodne spolu s obsahom zbierky. Čipy: Obľúbené · Dokumenty · Špeciálne fotky · Sféry · Kôš. |
| A4 | Q4 – kam ide „Zobraziť obsah všetkých priečinkov" (`show_all`) | V 0.69.0 ostáva tým istým tlačidlom v hornej lište, viditeľné na kartách Fotky a Priečinky, skryté na Hľadať a Viac. Správanie bez zmeny (OD-5). Jedno miesto dostane v E1c. |
| A5 | Q5 – čo potvrdzuje `IndexStartFlow` | Len ručné spustenia: riadok Spracovanie knižnice, spúšťače jednotlivých úloh v Nastaveniach, riadok Podobné a duplikáty bez indexu. Prepínače „Automatické spracovanie" a „Rozpoznávanie textu automaticky" sú voľby, potvrdenie nemajú. Ponuky v riadku stavu hľadania (stiahnuť model, spracovať zvyšok, viacjazyčný model) ostávajú ako dnes. |
| A6 | Q6 – „Zmazať" na virtuálnych priečinkoch Obľúbené a Kôš | Jeden vybraný priečinok: Obľúbené = zrušenie označení s pravdivým potvrdením (súbory ostávajú), Kôš = „Vysypať Kôš" s potvrdením so slovom „natrvalo". **Pri výbere viacerých priečinkov sa Kôš a Obľúbené vynechajú** a potvrdenie to povie. Dôvod nižšie (nález N1). |
| A7 | Q7 – dialóg z PC s dvoma potvrdeniami, heslo na mazanie mimo hlavných ciest | Mimo 0.69.0. Samostatná línia „heslo-mazanie" pre 0.69.1 (heslo má chrániť aj vysypanie Koša, porovnávač, „Ponechať najlepšiu", dialóg z PC). |
| A8 | Q8 – šípka Hľadania na dvakrát, X v Sfére, lišta „Späť" 8 s / 10 s | Do E2a idú dve drobnosti: Sféra dostane šípku namiesto X (správanie zatvárania bez zmeny) a lišta „Späť" má všade 10 s (jedna spoločná konštanta). Šípka Hľadania ostáva: prvý ťuk dnes maže text a pole z commons nemá iné tlačidlo na vymazanie; rieši sa v E4 pri prestavbe hľadania. |
| A9 | Q9 – „Fossify Gallery" v pozvánke a „Prispieť projektu Fossify" v O aplikácii | Bez zmeny. Je to pravdivý údaj o pôvode appky (obrazovka z commons, licencia GPL). Skrytie riadku „Pozvať priateľov" sa zváži v E8. |
| A10 | Q10 – dočasne zobrazené skryté a vylúčené po zabití procesu | Opraviť v 0.69.0 (línia E2a): dočasné prepínače sa držia len v pamäti procesu, nie v uložených nastaveniach, takže so zánikom procesu vždy skončia. `tempSkipDeleteConfirmation` a `tempSkipRecycleBin` po OD-12 vracajú vždy `false`. |

## Nález N1 (z čítania kódu pri rozhodovaní Q6) – hromadné mazanie priečinkov spolu s Košom
Keď je medzi vybranými priečinkami virtuálny Kôš, `DirectoryAdapter.deleteFolders` spustí vysypanie Koša
(`tryEmptyRecycleBin(false)`, vlastné vlákno) a hneď nato `MainActivity.deleteFolders` začne v druhom vlákne presúvať
fotky vybraných priečinkov do Koša. Vysypanie maže celý podstrom úložiska v priečinku Koša a potom riadky Koša
v databáze. Ak presun dobehne skôr než vysypanie (veľký Kôš, malý priečinok), zmažú sa aj čerstvo presunuté kópie
a originály sa po „úspešnom presune" zmažú tiež. Dialóg pritom hovorí „presunúť do Koša". Je to zdedené z pôvodnej
appky, v 0.68 sa nič nezhoršilo, ale ide o stratu fotiek. Oprava je rozhodnutie A6, robí ju línia E2a.

## Ďalšie rozhodnutia k bodom C1–C48
| # | Rozhodnutie |
|---|---|
| A11 | **Jeden dialóg pred spracovaním.** `IndexStartFlow` ukáže najviac jeden dialóg. Ak treba sťahovať model hľadania, povie to ten istý dialóg aj s veľkosťou; na mobilných dátach ponúkne „Stiahnuť a spustiť", „Spustiť bez hľadania predmetov" a „Zrušiť". Pozná tri druhy štartu: všetko (`TASK_ALL`), jedna úloha (napr. `TASK_PHASH`) a „chýba len model" (`TASK_CLIP`). Ručný beh batéria nezastaví, text to nesmie sľubovať. |
| A12 | Viac má jeden riadok „Podobné a duplikáty" so správaním dnešného Domova (počty, otvorí správnu záložku; kým počty nie sú, otvorí zoznam bez záložky). Karta z Preskúmať tým zaniká. Bez indexu riadok ponúkne spracovanie cez `IndexStartFlow` (zapojí E1a v kroku 3, po zlúčení E2a – A30). |
| A13 | Odkaz „Všetky spomienky ›" je na Fotkách vždy, aj keď sa dnes žiadna spomienka nenašla: pri karte Spomienka ako „Všetky ›" na konci jej riadku, bez spomienky ako úzky riadok len s odkazom (A39). |
| A14 | „Dočasne zobraziť vylúčené" je len v ⋮ Priečinkov (obsah Fotiek nemení). „Dočasne zobraziť skryté" je v ⋮ Priečinkov aj Fotiek a prepnutie obnoví Fotky aj Spomienku. |
| A15 | ⋮ položka, ktorá ruší predvolený priečinok, sa volá pravdivo „Odobrať predvolený priečinok" (existujúci text). |
| A16 | Počty: Ľudia len cez `FaceVisibility`; Miesta a Dokumenty bez čísla; Špeciálne fotky s číslom len ak línia overí, že uložený počet vznikol až po filtri viditeľnosti, inak bez čísla. V 0.69.0 sú bez čísla (A31). |
| A17 | „Ďalšie aplikácie Fossify" ide do Viac → Aplikácia a ukáže sa len tam, kde sa ukazuje dnes (v Lukášovej zostave nie). |
| A18 | „Zastaviť" vo Viac je vidno len počas behu spracovania a ide cez existujúcu cestu služby (`TASK_STOP`), s potvrdením. |
| A19 | Ticker stavu ostáva v MainActivity (alebo v držiaku stavu) a beží na každej karte; karta Viac sa prekresľuje len keď je na obrazovke. Pokračovanie po dennom limite, štartové dialógy a automatické akcie ostávajú v MainActivity. |
| A20 | „Nová verzia rozpoznávania tvárí" (`settings_face_v2`) patrí do tabuľky D9 pre E5 ako spúšťač. V 0.69.0 bez zmeny. |
| A21 | Nahradené A38. |
| A22 | Texty C42–C47 (Filter médií, Mapa (výber), Prepojiť telefón, Rodinné prepojenie, Vyhľadať priečinky, Galéria → Galéria+) robí E2a. Texty s cestou „v Nastaveniach → …" (C48) až E5. |
| A23 | Veta o prázdnom priečinku v potvrdení mazania sa riadi voľbou `deleteEmptyFolders` aj v albume a v prehliadači, nielen pri priečinkoch. |

## Rozhodnutia pri písaní zadaní (8. 12. 2026)
| # | Rozhodnutie |
|---|---|
| A24 | **Fotky ukazujú najnovších 3 000 položiek** (strop `RecentPaths.LIMIT` ostáva, OD-14). Karta sa po novom volá „Fotky", preto pri dosiahnutí stropu to povie veta na KONCI mriežky: „Najnovších 3 000 fotiek a videí. Staršie nájdeš v Priečinkoch." V páse nad mriežkou nie je (A39). Odkaz „Staršie fotky ›" príde až s E1c. |
| A25 | **Obľúbené a Kôš majú vždy práve jedno miesto.** Buď sú priečinkom v mriežke, alebo čipom v riadku Zbierky, nikdy oboje; čip sa ukáže, keď priečinok v mriežke nie je (aj pri prázdnych Obľúbených a prázdnom Koši; Kôš len pri zapnutom Koši). Čip **Sféry** je výslovná výnimka – SKRATKA na priečinok `Pictures/Sfera`, ktorý v mriežke ostáva. Ukáže sa, keď je ten priečinok v plochom zozname priečinkov, ktorý Priečinky po dokončenom načítaní majú (aj keď je pri zoskupovaní podpriečinkov vnorený), a nie je zamknutý on ani jeho predok. Dokumenty a Špeciálne fotky majú len čip. Riadok Zbierky je skrytý pri výbere pre inú appku, pri otvorenom filtri a vo vnútri podpriečinka. |
| A26 | **Miesta:** titulok obrazovky s mapou je vždy „Miesta" (nikdy „Mapa (výber)" ani „Galéria+"). Filter mapy sa volá „Čo ukázať na mape" (filtruje fotky, videá, osoby a QR kódy, preto nie „Osoby na mape" z plánu). Položka v hľadaní osôb je „Zobraziť na mape". Filter Dokumentov je „Druh dokumentu", filter Špeciálnych fotiek „Druh fotky". |
| A27 | Texty knižnice, ktoré na slovenskom telefóne prebíjali texty appky: platí slovník appky – „Vybrať všetko", „Načítavam…", „Hľadať priečinky", „Hľadať". Sloveso mazania je „vymazať"; „odstrániť" ostáva len tam, kde sa nič nemaže. Slovo „CLIP" z textov pre používateľa mizne (funkcia sa volá „hľadanie predmetov"). |
| A28 | **Viac v 0.69.0:** počas behu spracovania ťuk na riadok stavu otvorí rozpis podľa úloh (nepýta sa „Spustiť?" na niečo, čo beží); rozpis má aj vlastný riadok. Pomoc s batériou otvára nastavenia batérie priamo. Server pre PC, zálohy a aktualizácie sú odkazy do Nastavení posunuté na daný riadok (živé ovládanie v 0.69.1). Spresnené v A34 a A40. |
| A29 | Poistka dostane `ActivityPatternTest` (každá obrazovka má jednotný základ) a `DialogPatternTest` stráži aj `MaterialAlertDialogBuilder`, `TimePickerDialog` a `getAlertDialogBuilder` bez `setupDialogStuff`. Robí E2a. |
| A30 | E1a má tri kroky: 1 kostra a čistý presun, 2 Zbierky, 3 Viac s odkazmi a zapojenie potvrdenia (po zlúčení E2a). Karty Dokumenty a Špeciálne fotky ostávajú medzi krokmi 1 a 2 dočasne na karte Hľadať, aby žiadny vstup ani na chvíľu nezmizol (aj Obľúbené – A36). |
| A31 | **„Špeciálne fotky" bez čísla.** Čip Zbierok (E1a krok 2) aj dočasná karta na Hľadať (E1a krok 1) sú v 0.69.0 bez čísla. Pref `special_count` sa filtruje len v čase skenu a môže byť starý (obsahovať fotky, ktoré sa medzitým skryli alebo zamkli). Správny počet cez filter viditeľnosti je úloha na neskôr (spresňuje A16). |
| A32 | **Jedno meno hľadania v celej knižnici.** Odkaz pod poľom na Priečinkoch (keď pole filtruje priečinky, A38) aj nápoveda poľa na Fotkách, vo Viac a na Priečinkoch pri zapnutom hľadaní v celej knižnici znejú „Hľadať v celej knižnici". Odkaz ostáva na kľúči `switch_to_file_search` (text prepíše E2a, e2a-3 r. 13); E1a preň NEZAKLADÁ nový kľúč. Nápoveda poľa je nový kľúč v `strings_e1a.xml` s tým istým textom a ostáva ním natrvalo (v kroku 3 sa na `switch_to_file_search` neprepína). |
| A33 | **Mazanie priečinkov cez `ConfirmationDialog`.** Potvrdenie mazania priečinkov je `ConfirmationDialog` s textom z DeletePolicy, rovnako ako pri súboroch. `ConfirmDeleteFolderDialog` a varovný riadok `delete_warning` („Chystáš sa vymazať…") sa pri mazaní priečinkov už nepoužijú; ak ich nič iné nevolá, trieda aj jej layout sa zmažú a `ConfirmDeleteFolderDialog(` pribudne do `DeletePatternTest` ako zakázané volanie. Prepis `delete_warning` vo `values-sk/strings_commons_sk.xml` ostáva (kľúč patrí knižnici). |
| A34 | **Riadok „Spracovanie knižnice" robí v Nastaveniach aj vo Viac to isté.** Mimo behu ťuk potvrdí štart cez `IndexStartFlow`; počas behu sa nepýta „Spustiť?" a otvorí rozpis podľa úloh. Rozpis je JEDEN spoločný dialóg: E2a ho v kroku 2 vytiahne zo `SettingsActivity.showIndexDetail` do spoločného pomocníka a popri „OK" mu pridá tlačidlo „Spracovať všetko" (cez `IndexStartFlow` druhu „všetko" so všetkými vetvami – model, mobilné dáta, ľahký profil); E1a ho v kroku 3 vo Viac len zavolá. Tak ostáva možnosť doplniť počas čiastočného behu zvyšné úlohy (`TASK_ALL` spustí len to, čo ešte nebeží). Tlačidlo je v rozpise vždy; počas behu dialóg navyše povie „Spracovanie už beží. Spustí sa len to, čo ešte nebeží." Podržanie riadku otvorí rozpis v Nastaveniach aj vo Viac. „Beh" určuje jedna spoločná funkcia (`IndexingService.liveProgress` alebo `runningTasks()` nie je prázdne), ktorú založí E2a v kroku 2 pri `IndexStartFlow`; E1a ju v kroku 3 použije pre riadok stavu, „Zastaviť" aj bodku na Viac. A28 platí ďalej. |
| A35 | **Núdzový režim hlavnej obrazovky.** Keď `bind()` kariet zlyhá (lišta skrytá, ostanú len Priečinky), ⋮ ukáže Nastavenia, O aplikácii a Sféru ako dnes. Viditeľnosť položiek ⋮ počíta čistá funkcia so vstupmi „karta", „núdzový režim" a „výber pre inú appku"; má test. |
| A36 | **Dočasné karty na Hľadať v kroku 1.** Dokumenty, Špeciálne fotky a Obľúbené ostávajú po kroku 1 E1a dočasne na karte Hľadať (Obľúbené cez `itemClicked(FAVORITES)` ako dnes), krok 2 ich nahradí čipmi Zbierok. Dodatok e1a-1 r. 32, stĺpec „Po kroku 1" = „Hľadať → Obľúbené (dočasne); v Priečinkoch aj virtuálny priečinok, keď ho mriežka ukazuje". |
| A38 | **Pole Hľadať na Priečinkoch ostáva ako dnes** (nahrádza A21, mení OD-3). Na Fotkách, Hľadať a Viac ťuk na pole vždy otvorí Hľadanie (SearchActivity) a kartu neprepne. Na Priečinkoch sa pole správa podľa nastavenia `searchAllFilesByDefault` (predvolene zapnuté): zapnuté → ťuk otvorí Hľadanie (jeden ťuk, ako dnes); vypnuté → pole filtruje priečinky a pri neprázdnom texte je pod ním odkaz „Hľadať v celej knižnici" (`directories_switch_searching`, `switch_to_file_search`, A32). Riadok `search_all_files` v Nastaveniach ostáva viditeľný a funkčný. Pri výbere pre inú appku pole vždy len filtruje priečinky, SearchActivity neotvorí a odkaz je skrytý. Prenos napísaného textu do Hľadania sa v 0.69.0 nerobí (patrí k E4). Dôvod: po E4 bude hľadanie ukazovať aj zhodné priečinky a pole bude hľadať všade; dočasný filter by pridal ťuk k najčastejšej akcii a o dve verzie by sa pole zmenilo znova. |
| A39 | **Pás nad Fotkami je jeden riadok, veta o strope je na konci mriežky** (mení A24, spresňuje D12 a A13). Keď `Memories.build` niečo nájde, je v páse kompaktná karta Spomienka (najviac 64 dp; vektorová ikona namiesto „🕰️", názov a jednoriadkový podtitul; ťuk ako dnešná karta Domova) a na konci toho istého riadku samostatný cieľ „Všetky ›" → MemoriesActivity; keď spomienka nie je, úzky riadok (najviac 40 dp) len s odkazom „Všetky spomienky ›". Veta o strope (A24) sa ukáže až na konci mriežky – len pri dosiahnutom strope a keď je mriežka posunutá na koniec; veľkosť mriežky sa pri tom nemení (prekrytie a spodné odsadenie, adaptér bez pätičky). Kontrola na snímke: karta Fotky na 1200×2670 pri 3 stĺpcoch ukazuje aspoň 4 celé riadky náhľadov. Dôvod: hlavná karta nesmie natrvalo stratiť riadky náhľadov kvôli vete, ktorá je dôležitá až na konci mriežky. |
| A40 | **Viac: Nastavenia navrchu, odkazy s pravdivým popisom.** Riadok Nastavenia je prvý riadok karty Viac (nad sekciou Spracovanie knižnice, bez nadpisu sekcie) už od kroku 1 E1a; v sekcii Aplikácia ostávajú Skontrolovať aktualizácie, Čo je nové, O aplikácii a Ďalšie aplikácie Fossify. Poradie ostatných sekcií sa nemení, sekcia Zálohy sa nepresúva. Riadky, ktoré len otvoria Nastavenia na danom riadku (Server pre PC, sekcia Zálohy, Skontrolovať aktualizácie v ostrej appke), majú jeden spoločný popis „Otvorí sa v Nastaveniach"; popisy Nastavení, ktoré sľubujú účinok ťuknutia (`pc_server_tap_to_start`, `pc_server_running_at`, `fb_backup_summary`, `fb_restore_summary`, `srv_battery_hint_action` a podobné), sa vo Viac nepoužijú. Riadky, ktoré konajú priamo (Sféra, Čo je nové, Podobné a duplikáty, Fotoaparát pre PC, Prepojený telefón…), majú vlastný krátky popis toho, čo otvoria. Riadky Viac nedostanú šípky „›" (vyzerajú ako riadky Nastavení). |
| A41 | **Jednorazový pás po aktualizácii.** V `activity_main.xml` tesne nad spodnou lištou, rovnaký na každej karte, najviac dva riadky textu; nie je súčasťou pásu Fotiek ani riadku Zbierky a neprekrýva obsah. Text: „Domov a Preskúmať sme rozdelili do kariet dole. Čo kde nájdeš, ukáže Čo je nové." Tlačidlá „Rozumiem" a „Čo je nové" (`Destinations.App.changelog` → ChangelogActivity); obe pás natrvalo skryjú. Ukáže sa raz, len pri aktualizácii zo staršej verzie, nie pri výbere pre inú appku. |

## Rozhodnutia po snímkach kroku 2 (8. 12. 2026)
| # | Rozhodnutie |
|---|---|
| A42 | **Popisy v spodnej lište sú vidno vždy.** `main_bottom_nav` má `labelVisibilityMode="labeled"`: Fotky, Priečinky, Hľadať aj Viac majú popis stále, nielen vybraná karta. Robí E1a krok 3 (dodatok S1). |
| A43 | **Text v hľadacom poli sa musí zmestiť** (mení A32). Jedno meno ostáva, ale kratšie: „Hľadať v knižnici" – nápoveda poľa na Fotkách, Priečinkoch a vo Viac, odkaz pod poľom na Priečinkoch (`switch_to_file_search`) aj veta prepínača v Nastaveniach („Na karte Priečinky hľadať v knižnici (inak pole filtruje priečinky)"). Nápoveda na karte Hľadať: „Osoba, miesto, text alebo predmet". Dôvod: na 411 dp s dvoma ikonami a ⋮ v lište sa „Hľadať v celej knižnici" orezalo na „Hľadať v celej kniž…". Ikony v lište sa nemenia (A4). Robí E1a krok 3 (dodatok S2). |

## Poradie práce na 0.69.0
1. E0′ časť B (kód bez viditeľnej zmeny; časť A = audit je hotová) → zlúčiť do `rel-0.69`.
2. Súbežne E2a (celá, tri kroky: mazanie; spustenie spracovania a Nastavenia; slová a dialógy) a E1a kroky 1–2
   (kostra a presun; Zbierky). Každá línia má vlastnú bránu, nezávislú kontrolu diffu a kontrolu opráv. Zlúčiť E2a.
3. E1a krok 3 (Viac s odkazmi, zapojenie `IndexStartFlow`, jedno rozhodovanie mazania priečinkov) → zlúčiť.
4. Krížová kontrola celku v dvoch režimoch (ostrá appka, skúšobná kópia), snímky kariet, skúšobná kópia pre Lukáša.
