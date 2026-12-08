# Línia „zámok": rozhodnutia vedúceho

Stav 8. 12. 2026. Podklady v tejto zložke: `mapa-kod.md`, `mapa-povrchy.md`, `navrh.md` (D1–D13, Z1–Z21),
`oponentura-regresie.md` (N1–N17), `oponentura-uplnost.md` (F1–F20). Obe oponentúry: „zadať po úpravách".

**Poradie platnosti:** tento súbor > `navrh.md`. Kde sa líšia, platí tento súbor. Čísla riadkov v podkladoch sú zo
stromu `fc9e04859` (pred E1a a E2a) a v zadaní sa nahradia menami funkcií.

## 1. Pravidlo

1. Priečinok je zamknutý, keď má vlastný zámok, alebo keď má zámok niektorý jeho nadradený priečinok.
   Rozhoduje **najbližší** zámok (D13). Na jeho vzor, PIN alebo odtlačok sa appka pýta.
2. Zámok = kľúč `protected_folder_type_<cesta>` s typom iným ako „žiadny". Rozhoduje **typ, nikdy hash**
   (zámok odtlačkom má prázdny hash, N2).
3. Dva zápisy tej istej cesty (`/sdcard/…` a `/storage/emulated/0/…`): najprv presná zhoda zápisu, až potom zhoda po
   normalizácii (N16).
4. Jedna funkcia (`helpers/FolderLocks`) a jedna brána (`handleLockedTreeOpening`). Nikde inde sa zámok neposudzuje
   (statický test, N17).
5. Chyba pri čítaní nastavení = všetko zamknuté, žiadne náhľady (zlyhanie zatvorene).

### 1.1 Výnimka pre staré zámky (nové rozhodnutie D17 = c)

Zámok, ktorý existoval **pred aktualizáciou**, chráni len svoj priečinok (ako doteraz), kým ho používateľ prvý raz
úspešne neoverí. Od toho okamihu chráni aj podpriečinky. Zámky vytvorené po aktualizácii chránia podpriečinky hneď.

- **Prečo:** kto si kedysi zamkol `DCIM` a zámok zabudol, dnes `DCIM/Camera` normálne otvára. Bez výnimky by sa po
  aktualizácii k fotoaparátu v appke nedostal a jediná cesta von by bola zmazať údaje appky, teda prísť o mená osôb
  (N4, F8). Aktualizácia nesmie vziať prístup, ktorý používateľ mal.
- **Stav:** jedna množina presných kľúčov „starý zámok, ešte neoverený" + príznak, že sa už naplnila. Množina sa len
  zmenšuje: úspešné overenie, odomknutie alebo zánik kľúča ho z nej vyberie. Keby sa stratila, všetky zámky chránia
  podpriečinky (bezpečnejší smer).
- **Prepnutie:** pri každom úspešnom overení starého zámku (otvorenie priečinka, ponuka z oznámenia). Appka to povie
  krátkou hláškou „Zámok priečinka %1$s odteraz chráni aj podpriečinky."
- **Čo sa nemení:** `Visibility`, `IndexScope` a `FaceVisibility` posudzujú podľa nadradeného priečinka už dnes
  a ostávajú tak (karta Fotky, hľadanie, Ľudia, Server pre PC, spracovanie). Výnimka platí len pre bránu a dlaždice.
- **Vnorenie:** pri hľadaní najbližšieho zámku sa starý neoverený zámok ráta len pri presnej zhode. Podpriečinok
  starého zámku tak môže chrániť vzdialenejší nový zámok.

## 2. Rozhodnutia k návrhu

| Bod | Rozhodnutie |
|---|---|
| D1 | (a) Podpriečinok sa ukáže so zámkom: názov a počet, bez náhľadu. Do skupiny sa vojde bez overenia. |
| D2 | (a) Z vnútornej cache sa nič nemaže. Rozhoduje sa pri čítaní. |
| D3 | (c) Položky Koša zo zamknutého stromu bez náhľadu, otvorenie a obnovenie až po overení. Krok 3. Dlaždica Kôš (F4) už v kroku 2. |
| D4 | (c) Nový text jednorazového oznámenia a potvrdenie pri zamykaní priečinka s podpriečinkami. |
| D5 | (b) „Odomknúť priečinok" aj na dlaždici zamknutej nadradeným priečinkom. Len pri výbere jednej dlaždice (F17). |
| D6 | Mení sa na **ponuku** (výnimka 1.1): jednorazové oznámenie s tlačidlom „Overiť teraz". Spoločná funkcia, volá sa aj v režime „Zobraziť obsah všetkých priečinkov" (F6, N9), najviac raz, nie pri zatváranej obrazovke, počíta z cache (F18). |
| D7 | (b) a je to súčasť pravidla, nie voľba (F10): widget a skratky bez náhľadu zo zamknutého stromu. Platí aj pre skratku fotky (F5) a pre obal priečinka (N15). Predvolený výber vo widgete preskočí zamknuté (F10). |
| D8 | (a) Vstup z inej appky pýta najbližší zámok. |
| D9 | (b) Jednorazová značka v pamäti namiesto `skip_authentication`. Krok 3. Spotrebuje sa raz pri vzniku obrazovky, výsledok sa drží v poli a v uloženom stave, ďalšej obrazovke sa vydá nová značka (N11). Rovnako `IS_FROM_GALLERY` (F16). |
| D10 | (b) Päť úloh spracovania tvárí = samostatná línia hneď po tejto, s vlastnou kontrolou. Smú zamknuté súbory len **preskočiť**, z faces.db, people.db ani family.db nič nemazať. |
| D11 | (a) Server pre PC a Prepojený telefón bez zmeny. |
| D12 | (a) Názov a počet ostávajú. |
| D13 | Najbližší zámok. Vlastný zámok na podpriečinku zamknutého priečinka sa dá nastaviť **až po overení nadradeného zámku** (N1, F1). |

## 3. Nové rozhodnutia z oponentúr

| Bod | Rozhodnutie |
|---|---|
| D14 výber priečinka z commons (F3, N12) | (b) Vlastný jednoduchý výber priečinka bez súborov a náhľadov, zamknuté priečinky so zámkom a vstup po overení. Krok 4. Výber obalu: najprv priečinok, súbor až v našom výbere fotky po overení. Výber súboru (import nastavení a pod.) zinventarizovať a previesť na systémový výber. Dovtedy je to známa medzera, v krokoch 1–3 sa nič neskrýva. |
| D15 zamknutie pod zamknutým (N1, F1) | Brána nadradeného zámku pred nastavením vlastného. Dymový test. |
| D16 premenovanie (F2, pôvodné N5) | Premenovanie zamknutého priečinka (po overení) **prenesie zámok** na novú cestu, aj príznak starého zámku. Premenovanie priečinka, ktorý **obsahuje** zamknutý priečinok, appka odmietne s vysvetlením. Krok 2. Premenovanie mimo appky zámok stratí ďalej (známe obmedzenie). |
| D17 zabudnutý starý zámok (N4, F8) | (c) Výnimka 1.1. |
| D18 opakované overovanie (N7, F7) | Po úspešnej bráne si album odomknutie pamätá (pole + uložený stav) a posiela ho prehliadaču ako pri ťuku z mriežky. Krok 1. |

## 4. Prijaté opravy bez rozhodovania

- **N2** typ, nie hash + test s odtlačkom a prázdnym hashom. **F19** text bez „Skús to znova".
- **N3** prehliadač v režime všetkých priečinkov: pri fotke zo zamknutého stromu listovať len v jej priečinku + dymový test.
- **N5** po zamknutí a odomknutí prepočítať zámky celej mriežky a prekresliť. **N14, F14** zavolať `updateWidgets()`,
  widget prekresliť vždy, pri zamknutom strome bez obrázka.
- **N6, N13** hromadné akcie (2 a viac dlaždíc) zamknuté dlaždice vynechajú a povedia to. Jedna dlaždica ide cez bránu.
  Skrytie sa správa rovnako. Mazanie má vlastné hlášky z E2a (`DeletePolicy`) a „zamknuté" tam musí znamenať to isté
  pravidlo.
- **N8, F15** náhľad v dlaždici vyčistiť, nie len nenačítať. **F4** dlaždica Kôš posudzuje pôvodnú cestu fotky.
- **N10** zámky držať v adaptéri, čítať nastavenia len pri zamknutí, odomknutí a návrate na obrazovku, nie pri každej
  zmene počas skenu.
- **N16** poradie zápisov cesty. **N17** statický test viazať na súbor + funkciu, zakázať alias importu, zoznam
  povolených odosielateľov „už overené".
- **F9** pred zadaním znovu prejsť povrchy na strome s kartami (E1a) a novým mazaním (E2a). Každý nový povrch
  s fotkou, náhľadom alebo počtom ide cez `FolderLocks` alebo `Visibility`.
- **F11** slová: „vzor, PIN alebo odtlačok", v texte radšej len „zámok"; „Uzamknúť priečinok", „Odomknúť priečinok",
  tlačidlo „Uzamknúť". **F13** „…aj jeho podpriečinky, ktoré nemajú vlastný zámok".
- **F20** výber pre inú appku v režime všetkých priečinkov sa k zamknutému stromu nedostane: zapísať ako známe
  obmedzenie.

## 5. Texty (návrh, doladí sa na snímkach)

| Kľúč | Text |
|---|---|
| `lock_folder_notice` | „Zámok chráni priečinok aj jeho podpriečinky. Funguje len v tejto appke a nenahrádza šifrovanie v systéme." |
| `lock_folder_subfolders_confirm` | „Zámok bude platiť aj pre podpriečinky: %1$s. Uzamknúť?" · tlačidlá „Uzamknúť" / „Zrušiť" |
| `lock_folder_subfolders_confirm_more` | „Zámok bude platiť aj pre podpriečinky: %1$s a ďalšie (%2$d). Uzamknúť?" |
| `unlock_parent_folder_confirm` | „Zámok je nastavený na priečinku %1$s. Ak ho zrušíš, odomkne sa %1$s aj jeho podpriečinky, ktoré nemajú vlastný zámok. Pokračovať?" |
| `lock_tree_offer` | „Zamknutý priečinok po novom chráni aj svoje podpriečinky. Pri priečinku %1$s (%2$s) sa to zapne, keď jeho zámok overíš." · tlačidlá „Overiť teraz" / „Neskôr" |
| `lock_tree_enabled` | „Zámok priečinka %1$s odteraz chráni aj podpriečinky." |
| `lock_tree_cant_verify` | „Zámok priečinka %1$s sa nedá overiť, priečinok preto ostáva zamknutý." |
| `locked_folders_skipped` | „Zamknuté priečinky sa vynechali." |
| `rename_contains_locked` | „Priečinok %1$s obsahuje zamknutý priečinok %2$s. Najprv ho odomkni, potom premenuj." |

## 6. Kroky

Začína sa zo stromu, kde sú zlúčené E1a aj E2a. Pred zadaním krátky prieskum povrchov na tom strome (F9).

1. **Jadro:** `FolderLocks` s výnimkou 1.1, brána, všetky otvorenia a filtre, D15, D18, N2, N3, N6, N10, N13, N16.
   Testy: čisté (aj staré zámky, odtlačok, dva zápisy), dymové, statický.
2. **Dlaždice, plocha, texty:** D1, D4, D5, ponuka D6, D7 (widget, skratky priečinka aj fotky), D16, N5, N8, N14,
   N15, F4, F10.
3. **Kôš a značka:** D3, D9 (+ F16), oznámenie Sféry cez bránu.
4. **Vlastný výber priečinka:** D14.

Samostatne po línii: päť úloh spracovania tvárí (D10).

## 7. Mimo línie (zoznam vedúceho)

- Zoznam zamknutých priečinkov v Nastaveniach.
- Zabudnutý zámok bez straty údajov. Dnes texty v Nastaveniach radia „preinštaluj appku"
  (`fingerprint_setup_successfully`, `protection_setup_successfully`). Do línie „heslo-mazanie" (0.69.1): text doplniť
  o zálohu osôb (týždenná záloha v `Documents/Galeria+/zalohy` preinštalovanie prežije). Otázka na Lukáša, či chce
  cestu „zrušiť zámky po overení zámkom obrazovky".
- Centrálna poistka náhľadov (jedno miesto, ktoré nenačíta obrázok zo zamknutého stromu, kým ho niekto neoveril).
- Export a import nastavení zámky neprenáša.
