# kritik-pouzivatel
SÚHRN: Pre Lukáša je 0.69.0 v počte ťuknutí väčšinou neutrálna. Prepojenia (Server pre PC, Fotoaparát pre PC, Prepojený telefón) a hotové Sféry sa zlepšia. Ľudia, Miesta,
Spomienky, Dokumenty, Podobné a Obľúbené ostanú na 1–2 ťuknutia ako dnes. Zhoršia sa štyri časté veci. Nastavenia padnú na spodok dlhej karty Viac (dnes ⋮ → Nastavenia). Hľadanie v
knižnici stojí z Priečinkov o ťuk viac a napísaný text sa pri prechode stratí. Pevný pás nad Fotkami zaberie natrvalo 14–27 % plochy mriežky. Odkazy vo Viac majú meno aj vzhľad
riadkov Nastavení, ale robia niečo iné. Nejednotnosť zavádzajú aj zadania. Riadok Spracovanie sa vo Viac a v Nastaveniach správa rôzne. Pre ten istý cieľ sú tri nápovedy. Kôš skáče
medzi čipom a mriežkou podľa toho, či je prázdny. Súhrn úvodnej stránky v Nastaveniach by ukazoval „Domov“ a „Preskúmať“. Jednorazový pás nepovie, kam čo išlo. Zoznam zmien
vynecháva presun Posledných na prvé miesto, premenovanie Na upratanie, migráciu úvodnej stránky a zmiznutý prepínač hľadania. Hlásim 14 nálezov (5 × P2, 9 × P3, žiadny P1). Ku
každému je konkrétna veta do zadania bez rozšírenia rozsahu. Tri nálezy spochybňujú rozhodnutia vedúceho (A21, A24, A25), sú tak označené a ponúkajú malú alternatívu.

## pouzivatel-1 P2 ux | e1a-3.md bod 1, tabuľka sekcií Viac (poradie Spracovanie → Upratovanie → Prepojenia → Fotenie → Zálohy → Aplikácia), spolu s e1a-1.md bod 4 („Sféra,
Nastavenia a O aplikácii z ⋮ ZMIZNÚ“)
PROBLÉM: Nastavenia sú dnes na každej stránke cez ⋮ → Nastavenia (2 ťuknutia). Po kroku 3 je riadok Nastavenia predposledný v zozname asi 17 riadkov a 6 nadpisov, teda asi o
obrazovku nižšie, než siaha displej 6,3″. Vo Viac sú navyše skoro všetky odkazy len skoky do Nastavení, takže Nastavenia ostávajú Lukášovým najčastejším cieľom. Tá istá úloha sa
zhorší o posúvanie a hľadanie v dlhom zozname.
DÔKAZ: menu_main.xml:76 (`settings` v ⋮ hlavnej obrazovky na všetkých stránkach); e1a-3.md:30-52 (sekcia Aplikácia je posledná, Nastavenia v nej tretie); commons
`SettingsHolderTextViewStyle` = padding 16 dp hore aj dole, `SettingsTextLabelStyle`/`ValueStyle` 14sp → riadok ≈ 70 dp (commons-aar values.xml:3302-3324). 17 × 70 + 6 × ~44 ≈ 1
400 dp proti ≈ 700 dp úžitkovej výšky (1200×2670, odhad hustoty 3,0).
ÚPRAVA: Do e1a-3.md bod 1 pod tabuľku doplniť: „Riadok **Nastavenia** je PRVÝ riadok karty Viac, nad sekciou Spracovanie knižnice a bez nadpisu sekcie. Sekcia Aplikácia potom
obsahuje Skontrolovať aktualizácie, Čo je nové, O aplikácii a Ďalšie aplikácie Fossify. Sekcia Zálohy ide úplne na koniec. Snímka kroku 3 (1200×2670) musí ukázať riadok Nastavenia
bez posúvania.“ Do changelogu e1a-3: „Nastavenia nájdeš na karte Viac hneď navrchu.“

## pouzivatel-2 P2 nepravda | e1a-3.md bod 1: „riadky s názvom a jednoriadkovým popisom… vzhľad ako riadky Nastavení“ a „Názvy riadkov ber z existujúcich textov Nastavení (tie isté
kľúče)“; riadky Server pre PC, Zálohovať osoby, Obnoviť osoby, Automatická záloha osôb, Obnoviť zo zálohy, Import tvárí z Picasy, Export a import nastavení, Skontrolovať
aktualizácie
PROBLÉM: Odkazový riadok vo Viac má podľa zadania rovnaké meno aj vzhľad ako riadok v Nastaveniach, ktorý akciu naozaj robí. Ťuk však len otvorí Nastavenia. Lukáš ťukne na
„Zálohovať osoby“ a nič sa nezálohuje, musí ťuknúť na rovnako pomenovaný riadok druhý raz. Zadanie neurčuje text popisu. Najbližšie po ruke sú popisy riadkov Nastavení, ktoré
sľubujú účinok ťuknutia, a vo Viac by klamali. Z pohľadu Lukáša je to tá istá vec na dvoch miestach s rôznym správaním.
DÔKAZ: values/strings.xml:171 `pc_server_tap_to_start` „Vypnutý — ťuknutím spustíš server; adresa pre PC sa rovno skopíruje do schránky“; :172 `pc_server_running_at` „…Ťuknutím
zastavíš · podržaním znova skopíruješ adresu“; strings_family_backup.xml:6 `fb_backup_summary` (dlhý viacriadkový popis); strings_server_rychlost.xml:7 `srv_battery_hint_action`;
SA:1705-1728 (ťuk v Nastaveniach server spúšťa a zastavuje).
ÚPRAVA: Do e1a-3.md bod 1 doplniť: „Odkazové riadky (stĺpec „Nastavenia → …“) majú nový krátky popis „Otvorí Nastavenia pri tomto riadku“ (`strings_e1a.xml`) a vpravo znak ›. NIKDY
nepoužívaj popisy riadkov Nastavení, ktoré opisujú účinok ťuknutia (`pc_server_tap_to_start`, `pc_server_running_at`, `fb_backup_summary`, `fb_restore_summary`,
`srv_battery_hint_action`…). Riadky, ktoré konajú priamo (Spracovanie, Podobné a duplikáty, Fotoaparát pre PC, Prepojený telefón, pomoc s batériou, Sféra, Čo je nové, Nastavenia, O
aplikácii), znak › nemajú. Unit test tabuľky: každý riadok s cieľom „Nastavenia“ má tento popis.“ Do changelogu: „Server pre PC, zálohy osôb a kontrola aktualizácií sú na karte
Viac zatiaľ odkazmi. Otvoria Nastavenia priamo na správnom riadku.“

## pouzivatel-3 P2 ux | e1a-1.md bod 3 Fotky – pevný pás nad mriežkou (karta Spomienka + „Všetky spomienky ›“ + veta o strope); spochybňuje umiestnenie podľa A24/D12
PROBLÉM: Pás sa neposúva s mriežkou a skladá sa z troch častí. Pri nájdenej spomienke zaberá asi 170–190 dp, bez nej asi 90–100 dp, teda 14–27 % plochy mriežky na displeji 6,3″.
Veta o strope je vidno vždy, keď má knižnica ≥ 3 000 viditeľných položiek (u Lukáša pravdepodobne stále). Hlavná karta s fotkami tak natrvalo stratí 1–2 riadky náhľadov kvôli
informácii, ktorá je dôležitá až na konci mriežky. Rozhodnutie A24 umiestnenie predpisuje, no používateľovi zjavne berie miesto.
DÔKAZ: page_home.xml:79-123 (karta `home_memories`: padding `activity_margin` 16 dp, nadpis `bigger_text_size` 16sp + podtitul, okraj `normal_margin` 12 dp → ≈ 90 dp);
e1a-1.md:69-76; veta „Najnovších 3 000 fotiek a videí. Staršie nájdeš v Priečinkoch.“ má ~62 znakov, pri šírke ~400 dp sú to 2 riadky; `RecentPaths.LIMIT` = 3 000 (audit-1-mapa r.
43).
ÚPRAVA: V e1a-1.md bod 3 Fotky nahradiť opis pásu: „Pás má najviac dva riadky: (1) karta Spomienka, len keď je, kompaktná (výška do 64 dp, vektorová ikona namiesto 🕰️); (2) jeden
riadok výšky ~40 dp: vpravo „Všetky spomienky ›“ (vždy), vľavo veta o strope. Vetu o strope ukáž LEN keď je mriežka posunutá na koniec (`!recentGrid.canScrollVertically(1)`,
poslucháč posunu, adaptér sa nemení), inak je v riadku len odkaz. Čistá funkcia „ukázať vetu“ (strop dosiahnutý ∧ na konci) + test. Snímka kroku 2 na 1200×2670 pri 3 stĺpcoch musí
ukázať aspoň 4 celé riadky mriežky.“ Vedúci: ide o úpravu A24 (text ostáva, mení sa len kedy je vidno).

## pouzivatel-4 P2 ux | e1a-1.md bod 5 (pole v lište na Priečinkoch filtruje, odkaz pod ním) a bod 7 (skrytie `search_all_files`); spochybňuje A21 v časti „bez náhrady pre zvyk“
PROBLÉM: Lukáš má dnes `searchAllFilesByDefault = true` (predvolené). Lupa s nápovedou „Hľadať“ ho z každej stránky, aj z Priečinkov, dostane do hľadania v knižnici na 1 ťuk. Po
0.69.0 to na Priečinkoch (predvolená úvodná karta) stojí 2 ťuknutia. Ak zo zvyku najprv napíše „Peter“, filter nenájde žiadny priečinok. Ťuk na „Hľadať v celej knižnici“ potom
otvorí prázdne Hľadanie a text píše znova. Prepínač v Nastaveniach je skrytý, takže sa k starému správaniu nevráti.
DÔKAZ: MA:1467-1478 (dnes pri `searchAllFilesByDefault` hneď `launchSearchActivity`); MA:1634-1643 (`launchSearchActivity` posiela Intent bez extras); SearchActivity.kt:40, 75
(číta len `savedInstanceState`, žiadne extra s dopytom); MA:1236-1240 + values-sk/strings_commons_sk.xml:115 (dnešná nápoveda „Hľadať“); Config.kt:616-620 (predvolene true).
ÚPRAVA: Do e1a-3.md (po zlúčení E2a smie E1a volať aj upraviť vstup SearchActivity) pridať bod: „Odkaz „Hľadať v celej knižnici“ pod filtrom Priečinkov odovzdá napísaný text:
SearchActivity prečíta voliteľné `SearchActivity.EXTRA_QUERY`, vloží ho do svojho poľa a spustí hľadanie. Bez extra sa správa ako dnes. Dymový test: text „abc“ vo filtri → odkaz →
SearchActivity má v poli „abc“.“ Do e1a-1.md bod 7 doplniť: „Do zoznamu zmien povedz menom, že prepínač „Vyhľadávať medzi všetkými súbormi namiesto priečinkov na hlavnej obrazovke“
zmizol.“ Na rozhodnutie vedúceho: či pri uloženom `searchAllFilesByDefault = true` nemá pole na Priečinkoch ostať 1-ťukovým hľadaním v knižnici (Lukáš dnes filter priečinkov vôbec
nemá, takže by o nič neprišiel).

## pouzivatel-5 P2 nepravda | e1a-1.md bod 7: „riadok úvodnej stránky ponúkne 4 karty a zapíše `start_tab` AJ starý `start_page`… Kľúče textov `nav_home`, `nav_recent`,
`nav_explore` nemaž.“
PROBLÉM: Zadanie neurčuje, odkiaľ súhrn riadku číta hodnotu a aké texty majú voľby. Dnešný kód skladá voľby aj súhrn z `nav_home`, `nav_folders`, `nav_recent`, `nav_explore` a
súhrn číta `start_page`. Pokyn „nemaž“ bez dôvodu navádza tieto kľúče v riadku ponechať. Keď programátor zmení len zápis, súhrn cez `toStartPage` (MORE → 0, SEARCH → 3) ukáže pri
karte Viac „Domov“ a pri Hľadať „Preskúmať“. Lukáš tak uvidí v Nastaveniach mená stránok, ktoré už neexistujú.
DÔKAZ: SA:1401-1405 (RadioItem s `nav_home`, `nav_folders`, `nav_recent`, `nav_explore`); SA:1414-1425 `updateStartPageSummary` číta `start_page` a mapuje 0 → `nav_home`, 3 →
`nav_explore`; e0-1.md B1 `toStartPage` (PHOTOS → 2, FOLDERS → 1, SEARCH → 3, MORE → 0); values/strings.xml:573, 578-581.
ÚPRAVA: V e1a-1.md bod 7 nahradiť poslednú vetu: „Dialóg aj súhrn riadku čítajú `start_tab` (cez `MainTab.fromKey`, pri chýbajúcom kľúči migrácia) a používajú TIE ISTÉ texty ako
spodná lišta (kľúče z `menu_bottom_nav.xml`: nové „Fotky“, „Hľadať“, „Viac“ a `nav_folders`). `nav_home`, `nav_recent`, `nav_explore` riadok už nepoužíva. Nemaž ich len preto, že
nepoužité kľúče sa upracú neskôr. Test: po voľbe Viac súhrn ukáže „Viac“, po voľbe Hľadať „Hľadať“.“

## pouzivatel-6 P3 ux | e2a-2.md bod 2 (riadok Spracovanie knižnice v Nastaveniach cez IndexStartFlow) proti e1a-3.md bod 1 (riadok stavu vo Viac: počas behu otvorí rozpis; rozpis
má vlastný riadok; Zastaviť s potvrdením)
PROBLÉM: Riadok s tým istým menom sa v 0.69.0 správa na dvoch miestach rôzne. Počas behu ťuk vo Viac otvorí rozpis (A28), v Nastaveniach ukáže otázku „Spustiť…?“ na niečo, čo už
beží. Podržanie otvorí rozpis len v Nastaveniach, vo Viac nerobí nič. Zastavenie je vo Viac s potvrdením, v Nastaveniach pri jednotlivých úlohách a v notifikácii bez neho. Lukáš sa
sťažuje práve na takúto nejednotnosť.
DÔKAZ: SA:1428-1451 (ťuk spustí `TASK_ALL` bez ohľadu na beh, E2a pred to vloží IndexStartFlow); SA:1452-1455 (podržanie = `showIndexDetail`); e1a-3.md:32-35; e2a-2.md bod 2
(„Zastavenie bežiacej úlohy tým istým riadkom ostáva bez potvrdenia“).
ÚPRAVA: Do e2a-2.md bod 2 (riadok Spracovanie knižnice) doplniť: „Počas behu (`IndexingService.liveProgress` nie je prázdny) sa ťuk na riadok v Nastaveniach nepýta „Spustiť“.
Otvorí rozpis `showIndexDetail`, rovnako ako vo Viac (A28). Test: počas behu ťuk neukáže dialóg IndexStartFlow.“ Do e1a-3.md bod 1, riadok stav doplniť: „Podržanie riadku stavu
otvorí rozpis (ten istý spoločný pomocník), nech gesto funguje rovnako ako v Nastaveniach.“

## pouzivatel-7 P3 ux | e1a-1.md bod 12 (jednorazový pás „Domov a Preskúmať sme rozdelili do kariet dole.“ + „Rozumiem“); e1a-2.md (o páse mlčí)
PROBLÉM: Veta hovorí, že sa niečo rozdelilo, ale nie kam. Lukáš bude hľadať najmä Ľudí (sú pod „Hľadať“), Na upratanie (je to „Podobné a duplikáty“ vo Viac), Dokumenty a Obľúbené
(Priečinky). Pás ho nikam nepošle. Zadanie neurčuje, na ktorej karte a kde sa pás ukáže. Na Fotkách by sa pridal k pevnému pásu (pozri pouzivatel-3), na Priečinkoch k riadku
Zbierok.
DÔKAZ: e1a-1.md:158-162; dodatok e1a-1 r. 25-30, 48-52 (ciele rozdelené na tri karty a do Zbierok); Destinations má cieľ „čo je nové“ (e0-1.md B2).
ÚPRAVA: V e1a-1.md bod 12 nahradiť text a doplniť: „Text: „Domov a Preskúmať sme rozdelili: Ľudia a Miesta sú v karte Hľadať, Dokumenty a Špeciálne fotky v Priečinkoch,
spracovanie, Sféra a Nastavenia vo Viac.“ Tlačidlá „Rozumiem“ a „Čo je nové“ (`Destinations` → ChangelogActivity; pás tým tiež zmizne). Umiestnenie: v `activity_main.xml` tesne nad
spodnou lištou, rovnaký na všetkých kartách, najviac 2 riadky textu. Nie je súčasťou pevného pásu Fotiek ani riadku Zbierok.“ Do e1a-2.md bod 4 doplniť: „Dymový test pásu overí, že
jeho text menuje Dokumenty a Špeciálne fotky v Priečinkoch (platí až po tomto kroku).“

## pouzivatel-8 P3 ux | e1a-2.md bod 1, tabuľka čipov, riadky Kôš a Obľúbené („keď virtuálny priečinok … NIE JE v zozname… teda aj prázdny Kôš“) a „Čo uvidí používateľ“;
spochybňuje A25/D2 v časti „podľa počtu“
PROBLÉM: Lukáš má predvolené zobrazenie Koša v Priečinkoch. Prázdny Kôš je preto čip v Zbierkach. Po prvom zmazaní čip zmizne a Kôš sa objaví ako PRVÝ priečinok v mriežke. Po
vysypaní alebo 30-dňovom čistení je opäť čipom. To isté hrozí Obľúbeným pri prechode 0 ↔ 1. Miesto tej istej veci skáče podľa obsahu, čo je opak cieľa „každý cieľ má jedno miesto“.
Text „Čo uvidí používateľ“ navyše sľubuje päť čipov, Lukáš bežne uvidí tri.
DÔKAZ: MA:2135-2152 (Kôš sa do mriežky pridá len pri `showRecycleBinAtFolders` a `getDeletedMediaCount() > 0`, `dirs.add(0, …)` = prvé miesto); MA:2154-2163 (Obľúbené len pri počte
> 0); MA:1439-1440 (⋮ Otvoriť Kôš dnes len pri `!showRecycleBinAtFolders`, takže prázdny Kôš dnes pri predvolenom nastavení vstup nemá).
ÚPRAVA: Návrh vedúcemu (zmena A25), v e1a-2.md bod 1 riadky čipov: „Kôš: čip pri `useRecycleBin && !showRecycleBinAtFolders` (rozhoduje nastavenie, nie počet; je to presne dnešná
podmienka ⋮ „Otvoriť Kôš“). Pri zobrazení Koša v Priečinkoch je Kôš len v mriežke. Prázdny Kôš sa dnes tiež nedá otvoriť z hlavnej obrazovky, nič sa nestratí. Obľúbené: čip, keď
`FAVORITES` nie je v zozname priečinkov vôbec (bez ohľadu na počet).“ Ak vedúci A25 ponechá, aspoň v „Čo uvidí používateľ“ a v changelogu: „Obľúbené a Kôš ostávajú ako priečinky v
mriežke. V riadku Zbierky sú len vtedy, keď ich v mriežke nemáš (napr. prázdny Kôš).“

## pouzivatel-9 P3 ux | e1a-1.md bod 5 (nápovedy: Fotky a Viac „Hľadať v knižnici“, Hľadať „Hľadať osobu, text, miesto alebo predmet…“) proti e2a-3.md bod 1 r. 13
(`switch_to_file_search` → „Hľadať v celej knižnici“)
PROBLÉM: Ten istý cieľ (SearchActivity) dostane tri rôzne pomenovania: „Hľadať v knižnici“, „Hľadať v celej knižnici“ a dlhú nápovedu. Dnes je všade „Hľadať“. Na karte Viac je
navyše zoznam vzhľadu Nastavení a v Nastaveniach pole hore filtruje riadky. „Hľadať v knižnici“ nad podobným zoznamom môže Lukáš čítať ako filter Viac.
DÔKAZ: e1a-1.md:121-123; e2a-3.md r. 13; values-sk/strings_commons_sk.xml:115 (`search_files` = „Hľadať“, dnešná nápoveda pri `searchAllFilesByDefault`, MA:1236-1240); SA
`filterSettings` (pole v Nastaveniach filtruje riadky, plan-etapy.md kap. 0).
ÚPRAVA: V e1a-1.md bod 5 zmeniť: „Fotky a Viac: nápoveda „Hľadať v celej knižnici“ (rovnaký text ako odkaz pod filtrom Priečinkov; po zlúčení E2a použi kľúč
`switch_to_file_search`, dovtedy nový kľúč s rovnakým textom v `strings_e1a.xml`). Hľadať: „Hľadať osobu, text, miesto alebo predmet…“. Priečinky: `search_folders`.“

## pouzivatel-10 P3 ux | e1a-1.md bod 3 Viac („riadok **Sféra** (dnes ⋮)“), e1a-3.md sekcia Fotenie, e1a-2.md čip „Sféry“
PROBLÉM: Snímanie (Viac → Sféra) a hotové gule (Priečinky → čip Sféry) sú na dvoch kartách, majú takmer rovnaké meno (Sféra/Sféry) a SphereCaptureActivity nemá odkaz na hotové
gule. Zadanie neurčuje názov ani popis riadku vo Viac. Ponúka sa titulok položky ⋮ „Guľová fotka 360° (Sféra)“, ktorý sa líši od čipu aj od slovníka.
DÔKAZ: menu_main.xml:12 + strings_sfera_capture.xml:4 (`sfera_c_menu_capture` „Guľová fotka 360° (Sféra)“); grep `SphereViewerActivity|Sfera` v sphere/SphereCaptureActivity.kt –
žiadny vstup do zoznamu hotových gúľ; e1a-2.md tabuľka čipov (Sféry → `itemClicked(Pictures/Sfera)`).
ÚPRAVA: Do e1a-1.md bod 3 Viac doplniť: „Riadok Sféra: názov „Sféra“, popis „Nasnímaj guľovú fotku 360°. Hotové nájdeš v Priečinkoch → Sféry.“ (nový kľúč v `strings_e1a.xml`;
`sfera_c_menu_capture` nepoužívaj).“ V kroku 1, keď čip ešte nie je, môže popis znieť „…Hotové nájdeš v priečinku Sfera.“; krok 2 ho prepne.

## pouzivatel-11 P3 ux | e1a-1.md bod 3 (Hľadať: „Emoji v kartách nahraď vektorovými ikonami“ len pri kartách z Preskúmať; Fotky: karta Spomienka „dnešná z Domova“) a e1a-3.md bod
1 („žiadne emoji; vzhľad ako riadky Nastavení“)
PROBLÉM: Štyri karty dostanú štyri rôzne vizuálne jazyky. Hľadať má veľké MaterialCard karty s ikonou (len dve, zvyšok obrazovky je prázdny). Viac má riadky Nastavení bez kariet.
Priečinky majú čipy. Na Fotkách ostáva karta Spomienka z Domova s emoji 🕰️, hoci Viac a čipy emoji zakazujú. Lukáš vidí tú istú appku štyrikrát inak.
DÔKAZ: page_home.xml:101 `android:text="🕰️"` v karte `home_memories`; e1a-1.md:88-90 (výmena emoji len pre karty Hľadať); e1a-3.md:30-31.
ÚPRAVA: Do e1a-1.md bod 3 Fotky doplniť: „Aj v karte Spomienka nahraď emoji 🕰️ (page_home.xml:101) vektorovou ikonou, tou istou ako pri odkaze „Všetky spomienky ›“.“ Do e1a-3.md
bod 1 doplniť: „Karty Ľudia a Miesta na Hľadať dostanú ten istý vzhľad riadku ako Viac (ikona, názov, jednoriadkový popis, počet vpravo). Jeden spoločný layout riadku pre Hľadať aj
Viac.“

## pouzivatel-12 P3 chýba | e1a-2.md „Výsledok – changelog“ a e1a-3.md „Výsledok – changelog za CELÚ líniu E1a“ (zoznam povinných viet)
PROBLÉM: Povinný obsah zoznamu zmien vynecháva zmeny, na ktoré Lukáš narazí hneď. Posledné sa premenujú na Fotky a presunú z 3. na 1. pozíciu, na 3. pozícii je teraz Hľadať
(svalová pamäť aj potiahnutie z Priečinkov vedú inam). „Na upratanie“ sa volá „Podobné a duplikáty“. Úvodná stránka Domov aj Preskúmať sa mení na Hľadať. Z Nastavení zmizne
prepínač hľadania. Obľúbené a Kôš sú v Zbierkach len niekedy.
DÔKAZ: menu_bottom_nav.xml:6-20 (dnes Domov · Priečinky · Posledné · Preskúmať); e1a-1.md bod 1 (Fotky · Priečinky · Hľadať · Viac); values/strings.xml:590 `home_cleanup_title` „Na
upratanie“; e0-1.md B1 (migrácia 0 a 3 → SEARCH); values-sk/strings.xml:204 `search_all_files`; e1a-1.md bod 7 (riadok skrytý).
ÚPRAVA: Do e1a-3.md „Výsledok – changelog“ doplniť povinné vety: „Posledné sa volajú Fotky a sú v lište prvé zľava; tam, kde boli Posledné, je teraz Hľadať.“ · „Karta Na upratanie
sa volá Podobné a duplikáty a nájdeš ju na karte Viac.“ · „Ak sa ti appka otvárala na Domove alebo na Preskúmať, otvorí sa teraz na karte Hľadať; zmeníš to v Nastaveniach →
Obrazovka po spustení.“ · „Prepínač „Vyhľadávať medzi všetkými súbormi namiesto priečinkov na hlavnej obrazovke“ zmizol: pole na Priečinkoch filtruje priečinky, hľadanie v celej
knižnici je hneď pod ním a v poli na ostatných kartách.“ · „Obľúbené a Kôš ostávajú ako priečinky v mriežke; v riadku Zbierky sú, len keď ich v mriežke nemáš.“

## pouzivatel-13 P3 nepravda | e2a-2.md bod 3, Server pre PC: „Pridaj viditeľný riadok alebo tlačidlo „Kopírovať adresu“…“
PROBLÉM: Zadanie neurčuje, kedy je „Kopírovať adresu“ vidno. Pri vypnutom serveri `copyServerLink` potichu skončí. Viditeľné tlačidlo by tak nerobilo nič a jeho text by nesedel s
výsledkom. Lukáš sa z Viac dostane presne na tento riadok (posun na `settings_pc_server_holder`), takže ho uvidí aj pri vypnutom serveri.
DÔKAZ: SA:1824-1825 (`val link = HttpSyncService.shareUrl() ?: return`); SA:1725-1727 (dnešné podržanie kopíruje len pri `isRunning`); SA:1714-1721 (po spustení sa adresa skopíruje
sama).
ÚPRAVA: Do e2a-2.md bod 3 doplniť: „„Kopírovať adresu“ je vidno len keď server beží a má adresu (`HttpSyncService.isRunning && shareUrl() != null`), inak je skrytý. Pri spustení
servera sa adresa kopíruje sama ako dnes. Dymový test: pri vypnutom serveri riadok nie je vidno.“

## pouzivatel-14 P3 rozpor | e1a-3.md bod 1, sekcia Zálohy, riadok „Export a import nastavení | Nastavenia → riadok exportu nastavení (OD-7)“ proti vete „Názvy riadkov ber z
existujúcich textov Nastavení (tie isté kľúče)“
PROBLÉM: Text „Export a import nastavení“ v appke ani v commons nie je. Nastavenia majú dva riadky „Exportovať nastavenia“ a „Importovať nastavenia“. Zadanie si samo protirečí a
neuvádza id riadku pre `EXTRA_FOCUS_ROW`, hoci pri ostatných áno. Vznikne nové meno pre vec, ktorá sa inde volá inak.
DÔKAZ: commons-aar res/values-sk/values-sk.xml:432 `export_settings` „Exportovať nastavenia“, :543 `import_settings`; activity_settings.xml:1786 `settings_export_holder`, :1801
`settings_import_holder`.
ÚPRAVA: V e1a-3.md riadok tabuľky zmeniť na: „| | Exportovať nastavenia | Nastavenia → `settings_export_holder` (pod ním je Importovať nastavenia; OD-7) |“, názov z kľúča
`export_settings`.

OVERENÉ: Celé som prečítal: SPOLOCNE.md, e0-1.md, e1a-1.md (aj dodatok so 62 vstupmi), e1a-2.md, e1a-3.md, e2a-1.md, e2a-2.md, e2a-3.md, rozhodnutia-ui.md (OD, D, A1–A30, N1),
audit.md kap. 1–7 a audit-1-mapa.md (tab. 1 r. 1–62, X1–X23, S1–S30, zmeny po kontrole). Z plan-etapy.md som čítal kap. 0 a 1.1–1.4, z plan-kritika.md len vybrané miesta (grep).
Kód na strome 796bd5fdc: menu_main.xml (celé), menu_bottom_nav.xml, MA:425-503 (lišta, opätovný ťuk, úvodná stránka), MA:1232-1242 (nápoveda), MA:1462-1486 (pole v lište),
MA:1634-1643 (launchSearchActivity), MA:2128-2166 (virtuálne Kôš a Obľúbené), SA:1395-1455 (úvodná stránka, riadok Spracovanie), SA:1705-1765 (Server pre PC, batéria, Prepojený
telefón), SA:1824-1832 (copyServerLink), grep extras v SearchActivity.kt, page_home.xml:70-135 (karta Spomienka), page_recent.xml, activity_settings.xml (search_all_files, id
riadkov Prepojení a Záloh, export), texty v values/strings*.xml a values-sk, štýly riadkov Nastavení a rozmery v commons-aar values.xml, sphere/ (či má snímanie odkaz na hotové
gule).
NEOVERENÉ: Neoverené (len odvodené z kódu a štýlov, appka sa nespúšťala): skutočná hustota displeja Xiaomi 15 v HyperOS (rátal som s 3,0), presné výšky pásov, čipov a riadkov,
súhra `toggleHideOnScroll` hornej lišty s pevným pásom Fotiek. Či sa ikona Nastavení dnes ukáže priamo v lište: podľa pravidla ActionMenu (max. 3 tlačidlá pri šírke 360–499 dp,
jedno miesto si vezme ⋮) som odvodil, že nie, teda ⋮ → Nastavenia = 2 ťuknutia, na telefóne neoverené. Lukášove skutočné nastavenia nepoznám (úvodná stránka,
skipDeleteConfirmation, počet položiek ≥ 3 000, showRecycleBinAtFolders). Nevidel som, čo IndexingService robí pri druhom štarte TASK_ALL počas behu. Časti auditu
audit-2-presun.md, audit-3-plan.md, audit-4-mazanie-dialogy.md a audit-5-texty.md som nečítal celé, len cez súhrn audit.md. plan-etapy.md od kap. 2 ďalej a plan-kritika.md som len
prebehol. Nečítal som PeopleActivity, MemoriesActivity, CompareListActivity ani výšku kariet `page_explore.xml`.