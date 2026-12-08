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
| OD-3 | Pole v hornej lište: na Priečinkoch filtruje, na ostatných kartách otvorí Hľadanie. Commons sa neupravuje. |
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
- **D3** Čip Sféry len keď je `Pictures/Sfera` viditeľný (nie zamknutý, vylúčený ani skrytý).
- **D6** Hľadanie osôb musí nájsť aj časť mena. Pod čipom Text ostáva filter druhu dokumentu.
- **D7** Brána = statické testy (vždy) + dymové testy. Kým sú Actions vypnuté, bežia dymové testy na
  Robolectricu v kontajneri (línia „poistka", už v 0.68). Po zapnutí Actions pribudnú inštrumentované dymové
  testy na emulátore podľa `tvare-e-ci.yml` (zmena `.github` až so súhlasom Lukáša).
- **D8** K `NavigationMap` pribudne `FunctionMap` (funkcia → účinok).
- **D9** V E5 tabuľka všetkých riadkov s triedou (voľba / spúšťač / výpočet / hybrid). `face_auto` je voľba a
  ostáva v Nastaveniach, `face_accuracy` je výpočet a ide do „Spracovanie knižnice".
- **D11** E1 sa delí na E1a (čistý presun) a E1b (živé ovládanie vo Viac).
- **D12** E6 sa ruší. Spomienka je pevný riadok nad mriežkou Fotiek už v E1a.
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
| A12 | Viac má jeden riadok „Podobné a duplikáty" so správaním dnešného Domova (počty, otvorí správnu záložku; kým počty nie sú, otvorí zoznam bez záložky). Karta z Preskúmať tým zaniká. Bez indexu riadok ponúkne spracovanie cez `IndexStartFlow` (zapojí E1a v kroku 2). |
| A13 | Odkaz „Všetky spomienky ›" je na Fotkách vždy, aj keď sa dnes žiadna spomienka nenašla. |
| A14 | „Dočasne zobraziť vylúčené" je len v ⋮ Priečinkov (obsah Fotiek nemení). „Dočasne zobraziť skryté" je v ⋮ Priečinkov aj Fotiek a prepnutie obnoví Fotky aj Spomienku. |
| A15 | ⋮ položka, ktorá ruší predvolený priečinok, sa volá pravdivo „Odobrať predvolený priečinok" (existujúci text). |
| A16 | Počty: Ľudia len cez `FaceVisibility`; Miesta a Dokumenty bez čísla; Špeciálne fotky s číslom len ak línia overí, že uložený počet vznikol až po filtri viditeľnosti, inak bez čísla. |
| A17 | „Ďalšie aplikácie Fossify" ide do Viac → Aplikácia a ukáže sa len tam, kde sa ukazuje dnes (v Lukášovej zostave nie). |
| A18 | „Zastaviť" vo Viac je vidno len počas behu spracovania a ide cez existujúcu cestu služby (`TASK_STOP`), s potvrdením. |
| A19 | Ticker stavu ostáva v MainActivity (alebo v držiaku stavu) a beží na každej karte; karta Viac sa prekresľuje len keď je na obrazovke. Pokračovanie po dennom limite, štartové dialógy a automatické akcie ostávajú v MainActivity. |
| A20 | „Nová verzia rozpoznávania tvárí" (`settings_face_v2`) patrí do tabuľky D9 pre E5 ako spúšťač. V 0.69.0 bez zmeny. |
| A21 | Pole v hornej lište na Priečinkoch po novom filtruje priečinky (OD-3). Lukáš má dnes zapnuté hľadanie v celej knižnici (predvolená voľba), preto to musí byť v zozname zmien a odkaz „Hľadať v celej knižnici" hneď pod poľom. |
| A22 | Texty C42–C47 (Filter médií, Mapa (výber), Prepojiť telefón, Rodinné prepojenie, Vyhľadať priečinky, Galéria → Galéria+) robí E2a. Texty s cestou „v Nastaveniach → …" (C48) až E5. |
| A23 | Veta o prázdnom priečinku v potvrdení mazania sa riadi voľbou `deleteEmptyFolders` aj v albume a v prehliadači, nielen pri priečinkoch. |

## Rozhodnutia pri písaní zadaní (8. 12. 2026)
| # | Rozhodnutie |
|---|---|
| A24 | **Fotky ukazujú najnovších 3 000 položiek** (strop `RecentPaths.LIMIT` ostáva, OD-14). Karta sa po novom volá „Fotky", preto pri dosiahnutí stropu pevný pás nad mriežkou povie: „Najnovších 3 000 fotiek a videí. Staršie nájdeš v Priečinkoch." Odkaz „Staršie fotky ›" príde až s E1c. |
| A25 | **Zbierka má vždy práve jedno miesto.** Obľúbené a Kôš sú buď priečinkom v mriežke, alebo čipom v riadku Zbierky – čip sa ukáže vtedy, keď priečinok v mriežke nie je (teda aj pri prázdnych Obľúbených a prázdnom Koši; Kôš len pri zapnutom Koši). Rozhoduje sa zo zoznamu, ktorý mriežka naozaj ukazuje. Riadok Zbierky je skrytý pri výbere pre inú appku, pri otvorenom filtri a vo vnútri podpriečinkov. |
| A26 | **Miesta:** titulok obrazovky s mapou je vždy „Miesta" (nikdy „Mapa (výber)" ani „Galéria+"). Filter mapy sa volá „Čo ukázať na mape" (filtruje fotky, videá, osoby a QR kódy, preto nie „Osoby na mape" z plánu). Položka v hľadaní osôb je „Zobraziť na mape". Filter Dokumentov je „Druh dokumentu", filter Špeciálnych fotiek „Druh fotky". |
| A27 | Texty knižnice, ktoré na slovenskom telefóne prebíjali texty appky: platí slovník appky – „Vybrať všetko", „Načítavam…", „Hľadať priečinky", „Hľadať". Sloveso mazania je „vymazať"; „odstrániť" ostáva len tam, kde sa nič nemaže. Slovo „CLIP" z textov pre používateľa mizne (funkcia sa volá „hľadanie predmetov"). |
| A28 | **Viac v 0.69.0:** počas behu spracovania ťuk na riadok stavu otvorí rozpis podľa úloh (nepýta sa „Spustiť?" na niečo, čo beží); rozpis má aj vlastný riadok. Pomoc s batériou otvára nastavenia batérie priamo. Server pre PC, zálohy a aktualizácie sú odkazy do Nastavení posunuté na daný riadok (živé ovládanie v 0.69.1). |
| A29 | Poistka dostane `ActivityPatternTest` (každá obrazovka má jednotný základ) a `DialogPatternTest` stráži aj `MaterialAlertDialogBuilder`, `TimePickerDialog` a `getAlertDialogBuilder` bez `setupDialogStuff`. Robí E2a. |
| A30 | E1a má tri kroky: 1 kostra a čistý presun, 2 Zbierky, 3 Viac s odkazmi a zapojenie potvrdenia (po zlúčení E2a). Karty Dokumenty a Špeciálne fotky ostávajú medzi krokmi 1 a 2 dočasne na karte Hľadať, aby žiadny vstup ani na chvíľu nezmizol. |

## Poradie práce na 0.69.0
1. E0′ časť B (kód bez viditeľnej zmeny; časť A = audit je hotová) → zlúčiť do `rel-0.69`.
2. Súbežne E2a (celá, tri kroky: mazanie; spustenie spracovania a Nastavenia; slová a dialógy) a E1a kroky 1–2
   (kostra a presun; Zbierky). Každá línia má vlastnú bránu, nezávislú kontrolu diffu a kontrolu opráv. Zlúčiť E2a.
3. E1a krok 3 (Viac s odkazmi, zapojenie `IndexStartFlow`, jedno rozhodovanie mazania priečinkov) → zlúčiť.
4. Krížová kontrola celku v dvoch režimoch (ostrá appka, skúšobná kópia), snímky kariet, skúšobná kópia pre Lukáša.
