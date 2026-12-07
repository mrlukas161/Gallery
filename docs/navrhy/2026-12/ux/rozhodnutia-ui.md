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
