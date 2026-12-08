# overenie-uplnost-audit
SÚHRN: Preveril som 11 nálezov oponenta. Platí 7, neplatia 4. Žiadnu chybu, ktorú by oponent prehliadol, som nepridal.

Platné nálezy:
- **uplnost-audit-1 (zvýšené na P2).** Výber
pre inú appku nemá v e1a-1 stráž. V tomto režime appka nafukuje `menu_main_intent.xml`, ktorý má len 4 položky; dnes zvyšok ponuky chráni podmienka `MA:1427`. Bez nej by
`findItem(R.id.sort).isVisible` v `prepareMenu()` spadol. Odporúčanie auditu B12 (v tomto režime nastavovať len kartu Priečinky) nemá v zadaní vykonávateľa.
- **uplnost-audit-4
(zvýšené na P2).** `special_count` sa filtruje cez `Visibility` len v čase skenu. Zahŕňa aj „Dočasne zobraziť skryté“, ostáva po zamknutí priečinka a zapisuje sa aj čiastkové
číslo. Zadania to podávajú ako overený fakt, hoci audit to mal medzi neoverenými a A16 overenie žiada.
- **uplnost-audit-5 (P3).** Rozpor medzi A30 a dodatkom r. 32 pri Obľúbených.
Oponent prehliadol, že pri jeho oprave treba dočasnú kartu v e1a-2 b. 2 aj zmazať; doplnil som to.
- **uplnost-audit-8 (P3).** A12 hovorí „krok 2“, A30 a zadania „krok 3“.
-
**uplnost-audit-9 (P3).** Emoji „🕰️“ v karte Spomienka (`page_home.xml:101`) nemá vykonávateľa.
- **uplnost-audit-10 (P3).** „Čo je nové“ dnes v ⋮ nie je; `Destinations.changelog`
už existuje.
- **uplnost-audit-11 (P3).** `queryRecentPaths` je v baseline detektu pod `CyclomaticComplexMethod` (`:63`) a zoznam v e1a-1 b. 2 ju vynecháva. Doplnil som aj ďalšie
čísla pod `MagicNumber`.

Neplatné nálezy:
- **uplnost-audit-2.** `MySearchMenu.toggleHideOnScroll` je v commons prázdna metóda (bytecode `return`) a nikde nie sú `scrollFlags`.
Horná lišta sa pri zvitku neskrýva, takže riziko B4(e) neexistuje.
- **uplnost-audit-3.** Album Obľúbené už rieši riadok 2 tabuľky audit-4. Zadanie ju robí kontrolným zoznamom a vo
Výsledku žiada aj riadok 2.
- **uplnost-audit-6.** E3-13 je splnený v e2a-1 b. 6 a čítanie `tempSkip*` je neškodné, lebo getter vracia vždy `false`. Navrhnutý test by navyše spadol
na `MediaActivity.kt:312-328`.
- **uplnost-audit-7.** Každý bod C33–C48 má v zadaniach výslovného vykonávateľa alebo výslovné odloženie.

Neoveril som:
- či zámok potiahnutia vo
výbere pre inú appku naozaj drží stránku;
- prečo virtuálne Obľúbené pridáva `MA:2154` len vtedy, keď už v zozname sú;
- či je rozbalená commons v `diag/ui-069/commons-aar` presne
tá verzia, s ktorou sa appka stavia.

Hlavné cesty: <scratchpad>/zadania69/e1a-1.md, /tmp/claude-0/-home-user-
gallery/6d7318b2-1902-5f16-a88a-0102b2846012/scratchpad/zadania69/e1a-2.md, <scratchpad>/plan-
wt/docs/navrhy/2026-12/ux/rozhodnutia-ui.md, /home/user/gallery (strom 796bd5fdc).

## uplnost-audit-1 platí=True P2
PREČO: Tvrdenie platí. Dnes je ponuka v režime výberu pre inú appku chránená na dvoch miestach. `refreshMenuItems` mení Zoradiť, Filter, Zobrazenie, Nový priečinok, predvolený
priečinok, Kôš a Fossify len pri `!mIsThirdPartyIntent`. V tomto režime sa nafukuje `menu_main_intent.xml`, ktorý má len 4 položky (dočasne zobraziť/ukončiť skryté a vylúčené). Ak
`FoldersTab.prepareMenu()` urobí „ako dnes“ bez tejto stráže, `findItem(R.id.sort)` vráti null a `.isVisible` spadne. Výber pre inú appku (PICK, GET_CONTENT) by sa tým stratil.
e1a-1 b. 4 hovorí len „Režim výberu pre inú appku používa `menu_main_intent.xml` – bez zmeny“ a tabuľka b. 4 ani čistá funkcia viditeľnosti tento režim nemajú. b. 11 hovorí, že
ticker beží „na každej karte“, hoci dnes v tomto režime nebeží. Odporúčanie B12 „V PICK nevolať bind() ani onShown() žiadnej karty okrem tenkého FoldersTab“ nemá v zadaní
vykonávateľa. Dnes to strážia samostatné podmienky v `MA:580, 677, 727, 766, 972`, ktoré sa presunom do kariet ľahko stratia. Pád by pravdepodobne zachytil dymový test výberu pre
inú appku z e1a-1, preto P2, nie P1. Ide však o bod auditu bez vykonávateľa a o zavádzajúci text.
DÔKAZ: MA (796bd5fdc):1426-1427 `private fun refreshMenuItems() { if (!mIsThirdPartyIntent) { … findItem(R.id.sort).isVisible = onFoldersPage …`; `menu_main_intent.xml` má len id
temporarily_show_hidden, stop_showing_hidden, temporarily_show_excluded, stop_showing_excluded. MA:1276-1280 `scheduleHomeStatusTick() … if (mIsThirdPartyIntent) { return }`.
MA:676-679 `setupHomePage() { if (mIsThirdPartyIntent) return`. Ďalšie stráže: MA:580 (refreshExploreCounts), 727 (updatePageColors), 766 (refreshHome), 972
(setupBottomNavPadding). audit-2-presun.md B12: „V PICK nevolať `bind()` ani `onShown()` žiadnej karty okrem tenkého FoldersTab“.
ÚPRAVA: e1a-1.md b. 10 – na koniec doplniť: „V tomto režime sa volá `bind()`/`onShown()`/`onResume()` LEN karty Priečinky. Fotky, Hľadať a Viac sa nenastavujú ani nenačítavajú
(dnes to strážia `MA:580, 677, 727, 766, 972`). Ticker stavu z bodu 11 v ňom nebeží (dnes `MA:1278-1280`). `prepareMenu()` v ňom smie meniť len štyri položky z
`menu_main_intent.xml` (dočasne zobraziť/ukončiť skryté a vylúčené). Ostatné položky v tejto ponuke nie sú a `findItem` by vrátil null (dnes stráž `MA:1427`). Čistá funkcia
viditeľnosti ponuky z bodu 4 má vstup ‚výber pre inú appku‘ a test.“ V e1a-1 b. 11 doplniť za „beží pri resumed na každej karte“: „(okrem výberu pre inú appku, bod 10)“.

## uplnost-audit-2 platí=False P3
PREČO: Riziko B4(e) v kóde neexistuje. `MySearchMenu.toggleHideOnScroll(boolean)` je v použitej knižnici commons prázdna metóda (bytecode `0: return`). V `activity_main.xml` ani v
zdrojoch commons nie je `layout_scrollFlags` a appka nikde nevolá `setExpanded`. Horná lišta sa pri zvitku neskrýva, takže po prepnutí karty nemôže ostať skrytá. Audit to sám
označil ako „neoverené“. Navrhovaná veta by programátora poslala riešiť neexistujúci problém.
DÔKAZ: `javap -c commons-aar/classes/org/fossify/commons/views/MySearchMenu.class`: `public final void toggleHideOnScroll(boolean); Code: 0: return`. `grep -r scrollFlags commons-
aar/res` je prázdny. `git grep layout_scrollFlags\|setExpanded 796bd5fdc -- app/src/main` je prázdny. activity_main.xml:8-11 `MySearchMenu` bez scroll flags.
ÚPRAVA: 

## uplnost-audit-3 platí=False P3
PREČO: Doslova je pravda, že text b. 1 album Obľúbené nemenuje. Riziko však už rieši podklad, ktorý zadanie robí záväzným. e2a-1 Podklady 4: tabuľka audit-4 kap. A je „tvoj
kontrolný zoznam“. Riadok 2 tejto tabuľky je presne MediaActivity s `mPath == FAVORITES` a v stĺpci „Po E2a“ hovorí „DeletePolicy: `isFavoritesVirtual` pri fotkách = bežné mazanie
do Koša“. Výsledok e2a-1 výslovne žiada tabuľku pre riadky „1–3, …“, teda aj riadok 2. Vstup DeletePolicy navyše oddeľuje „súbory v albume“ od „virtuálny priečinok Obľúbené“ a
pravidlo A6 hovorí o „vybranom priečinku“. MediaAdapter dnes Obľúbené pri mazaní nerozlišuje. Programátor tak má výslovný pokyn aj kontrolu.
DÔKAZ: e2a-1 Podklady 4: „kap. A: tabuľka VŠETKÝCH ciest mazania (45 riadkov) so stĺpcom ‚Po E2a‘. Je to tvoj kontrolný zoznam.“ audit-4 r. 2: „`MedA` s `mPath == FAVORITES`
(MedA:569, 808, 830) … ako r. 1 (DeletePolicy: `isFavoritesVirtual` pri fotkách = bežné mazanie do Koša)“. e2a-1 Výsledok: „riadky 1–3, 8–10, 12–18 a 43–44“. MedA:1155-1158
`config.useRecycleBin && !skipRecycleBin && !…startsWith(recycleBinPath)`.
ÚPRAVA: 

## uplnost-audit-4 platí=True P2
PREČO: Overené čítaním. `special_count` sa filtruje cez `Visibility`, ale len v čase skenu. `queryImages()` vytvára `Visibility(this)` a filtruje cesty. `Visibility.build` berie
`showHidden = config.showHiddenMedia || config.temporarilyShowHidden` a zamknuté a vylúčené priečinky číta pri vytvorení. Sken spustený pri zapnutom „Dočasne zobraziť skryté“ preto
zapíše počet so skrytými fotkami. Po A10 dočasný prepínač so zánikom procesu zmizne, ale číslo v pref ostane a čip ho ukáže v bežnom režime. Po zamknutí alebo vylúčení priečinka
ostane staré číslo, kým používateľ znova neotvorí Špeciálne fotky. Pri prerušenom skene sa zapíše aj čiastkové číslo (zápis každých 60 fotiek). Sám `Visibility.kt` hovorí
„Filtrovať sa má pri ZOBRAZENÍ“. Obe zadania tvrdia „vzniká až po filtri viditeľnosti“ ako hotový fakt, hoci audit to mal medzi neoverenými a A16 výslovne žiada overenie.
Programátor je teda uvedený do omylu, preto P2. Zásah do SpecialActivity nie je pre E1a zakázaný. E2a v kroku 3 mení `SpecialActivity.kt:233`, čo je iný úsek, zlúčenie je
triviálne.
DÔKAZ: K/activities/SpecialActivity.kt (796bd5fdc): `saveSpecialCount()` volané priebežne (`if (checked % 60 == 0 …) saveSpecialCount()`) aj na konci; `private fun
saveSpecialCount() { … prefs.edit().putInt("special_count", count) }`; `queryImages() { val visibility = Visibility(this) … takeIf { visibility.isVisible(it) }`.
K/helpers/Visibility.kt: „Filtrovať sa má pri ZOBRAZENÍ… nastavenia sa čítajú pri vytvorení“, `showHidden = config.showHiddenMedia || config.temporarilyShowHidden`. rozhodnutia
A16: „…s číslom len ak línia overí, že uložený počet vznikol až po filtri viditeľnosti, inak bez čísla.“ audit.md C31: „Či ich SpecialActivity zapisuje až po filtri, je neoverené.“
ÚPRAVA: e1a-1.md b. 3 (Hľadať) a e1a-2.md b. 1, tabuľka, riadok Špeciálne fotky, stĺpec Číslo: zátvorku „(vzniká až po filtri viditeľnosti,
`K/activities/SpecialActivity.kt:147-158`)“ nahradiť textom „(filtruje sa cez `Visibility` pri skene v SpecialActivity, `queryImages`. Číslo platí k poslednému skenu. V
`SpecialActivity.saveSpecialCount()` doplň: pri zapnutom `config.temporarilyShowHidden` sa `special_count` nezapisuje. Zastaranosť čísla po zamknutí alebo vylúčení priečinka a
čiastkové číslo pri prerušenom skene napíš do rizík. Ak tento zásah nechceš robiť, čip ukáž bez čísla – A16.)“ Ten istý pokyn v e1a-2 stačí odkazom na e1a-1 b. 3.

## uplnost-audit-5 platí=True P3
PREČO: Rozpor platí. A30 zdôvodňuje dočasné miesta tým, „aby žiadny vstup ani na chvíľu nezmizol“. Dodatok e1a-1 r. 32 pritom pre dlaždicu Obľúbené výslovne pripúšťa „dočasne bez
vstupu“. Dlaždica je dnes vždy (`itemClicked(FAVORITES)`). Virtuálny priečinok v mriežke chýba pri 0 obľúbených a aj pri existujúcich obľúbených, keď je ich miniatúra skrytá a
skryté sa nezobrazujú. Praktický dopad je malý, lebo kroky 1 a 2 bežia na jednej vetve a zlučuje sa až po kroku 2. Je to však vnútorný rozpor s rozhodnutím a NavigationMap kroku 1
by výpadok zapísal ako prípustný. Oponent prehliadol, že pri jeho oprave treba dočasnú kartu v kroku 2 aj zmazať (e1a-2 b. 2 dnes menuje len Dokumenty a Špeciálne fotky).
DÔKAZ: e1a-1 dodatok r. 32: „Priečinky: virtuálny priečinok v mriežke (r. 38); keď v mriežke nie je, dočasne bez vstupu“. rozhodnutia A30: „…ostávajú medzi krokmi 1 a 2 dočasne na
karte Hľadať, aby žiadny vstup ani na chvíľu nezmizol.“ MA:2094-2102 (pri `!config.shouldShowHidden` a miniatúre začínajúcej „.“ `newDirs.remove(favoritesFolder)`); MA:2154-2163
(pridanie len pri `getFavoritesCount() > 0`); MA:700-702 `homeTileFavorites … itemClicked(FAVORITES)`.
ÚPRAVA: e1a-1.md b. 3, odrážka Hľadať – vetu „V TOMTO kroku tu dočasne ostávajú aj karty Dokumenty a Špeciálne fotky“ zmeniť na „V TOMTO kroku tu dočasne ostávajú aj karty
Dokumenty, Špeciálne fotky a Obľúbené (Obľúbené: ťuk = `itemClicked(FAVORITES)` ako dnešná dlaždica `MA:700-702`, NIE cez Destinations, bez čísla)“. Dodatok r. 32, stĺpec „Po kroku
1“: „Hľadať → Obľúbené (dočasne); v Priečinkoch aj virtuálny priečinok, keď ho mriežka ukazuje“. e1a-2.md b. 2, prvá odrážka: „Z karty Hľadať zmaž dočasné karty Dokumenty,
Špeciálne fotky a Obľúbené (ostávajú Ľudia a Miesta).“

## uplnost-audit-6 platí=False P3
PREČO: Bod E3-13 auditu má vykonávateľa a je splnený v e2a-1 b. 6. E3-13 žiada, aby `DeletePatternTest` strážil `DeleteWithRememberDialog(` a zápis `tempSkip… = true`, „nie resety
v MainActivity“. e2a-1 b. 6 stráži zápis `= true` v celom `app/src/main`, teda aj v MainActivity. Opätovné čítanie `tempSkipRecycleBin` by bolo neškodné, lebo e2a-1 b. 3 robí
getter vždy `false` a stráži to testom. Navrhovaná veta „nečíta sa mimo `helpers/Config.kt`“ je navyše nevykonateľná. Čítania a nulovania `tempSkip*` ostávajú v
`MediaActivity.kt:312-328`, ktoré žiadne zadanie neodstraňuje, takže taký test by spadol.
DÔKAZ: audit.md E3-13: „`DeletePatternTest` nech stráži `DeleteWithRememberDialog(` a zápis `tempSkip… = true`, nie resety v MainActivity.“ e2a-1 b. 6: „v `app/src/main` … nikde sa
nepriraďuje `tempSkipDeleteConfirmation = true` ani `tempSkipRecycleBin = true`“. e2a-1 b. 3: getter „VŽDY `false`“ + test. `git grep tempSkip 796bd5fdc`: MediaActivity.kt:312,
315-316, 327-328.
ÚPRAVA: 

## uplnost-audit-7 platí=False P3
PREČO: Každý bod C33–C48 už má v zadaniach výslovného vykonávateľa alebo výslovné odloženie, takže žiadny nie je bez miesta. C33/C34 → e2a-1 b. 1 a 4 (A6, N1). C35 → e2a-1 a
changelog e2a-3. C36 → e2a-1 b. 1, pravidlo A23, a vo Výsledku e2a-1 je audit-4 r. 44, z ktorého C36 vychádza („č4 r. 44“). C37 → zmena v MAd (audit-4 r. 43 vo Výsledku). C38 →
e2a-1 b. 4 „Zamknuté priečinky … – nemeň“. C39/C40 → e2a-3 Nerob (A7). C41 → e2a-3 b. 4, 5 a Nerob. C42–C47 → e2a-3 b. 1. C48 → e2a-3 b. 2 (0.69.1). Súhrnná tabuľka by bola len
kontrolné pohodlie, nie oprava chyby zadania.
DÔKAZ: audit.md C36 „č4 r. 44“; e2a-1 Výsledok „riadky … 43–44“; e2a-1 b. 4 „Zamknuté priečinky sa pri hromadnom mazaní vynechávajú už dnes (`DA:741-751`) – nemeň.“; e2a-3 Nerob:
„Dialóg z PC s dvoma potvrdeniami a rozsah hesla na mazanie … 0.69.1 (A7)“; e2a-3 b. 4–5 (Sféra, 10 s).
ÚPRAVA: 

## uplnost-audit-8 platí=True P3
PREČO: Rozpor medzi rozhodnutiami platí. A12 hovorí „zapojí E1a v kroku 2“. A30 a všetky zadania hovoria o kroku 3 a v kroku 2 to ani nejde, lebo `IndexStartFlow` príde až zlúčením
E2a. e1a-1 prikazuje čítať celý oddiel A1–A30. SPOLOCNE pritom hovorí, že pri rozpore platí skorší podklad a rozhodnutia sú prvé. Programátor kroku 2 tak môže A12 brať ako
nadradené vlastnému „Nerob“. e1a-2 Nerob to síce správne vylučuje a A30 je novšie, ale oprava jedného slova odstráni nejasnosť.
DÔKAZ: rozhodnutia-ui.md A12: „Bez indexu riadok ponúkne spracovanie cez `IndexStartFlow` (zapojí E1a v kroku 2).“ A30: „3 Viac s odkazmi a zapojenie potvrdenia (po zlúčení E2a)“.
e1a-2 Nerob: „…potvrdenie pred spracovaním – krok 3“. SPOLOCNE: „pri rozpore platí skorší“.
ÚPRAVA: rozhodnutia-ui.md A12: „(zapojí E1a v kroku 2)“ zmeniť na „(zapojí E1a v kroku 3, po zlúčení E2a – A30)“. Ak sa rozhodnutia nemajú meniť, do e1a-2.md Nerob doplniť: „A12 ‚v
kroku 2‘ znamená po A30 krok 3; IndexStartFlow v tomto kroku ešte neexistuje.“

## uplnost-audit-9 platí=True P3
PREČO: Overené. `page_home.xml` má emoji „🧹“ (r. 52, karta Na upratanie) a „🕰️“ (r. 101, karta Spomienka). audit-5 r. 38 ich priraďuje E1a s odkazom na e1a-1 b. 3. e1a-1 b. 3 však
žiada nahradiť emoji len v kartách Hľadať. Karta Spomienka ide na Fotky presunom 1 : 1, takže si emoji prenesie a v žiadnom kroku ho nikto neodstráni. e1a-3 hovorí „žiadne emoji“
len pre Viac. e2a-3 b. 2 r. 38 výslovne nerobí („karty, línia E1a“). Bod auditu pre Fotky nemá vykonávateľa. Je to drobnosť, preto P3.
DÔKAZ: page_home.xml (796bd5fdc):52 `android:text="🧹"`, :101 `android:text="🕰️"`. audit-5-texty.md r. 38: „`page_home.xml:52,101` | emoji … | emoji v kartách rieši E1a (e1a-1 b. 3,
U20)“. e1a-1 b. 3: „Emoji v kartách nahraď vektorovými ikonami“ (v odrážke Hľadať). e2a-3 b. 2: „r. 14–18 a 38 (karty, línia E1a)“.
ÚPRAVA: e1a-1.md b. 3: vetu „Emoji v kartách nahraď vektorovými ikonami“ presunúť z odrážky Hľadať pred zoznam kariet a zmeniť na: „Emoji v presúvaných kartách (Preskúmať
`page_explore.xml`, Domov `page_home.xml:52` „🧹“ a `:101` „🕰️“) nahraď vektorovými ikonami – platí pre Hľadať, kartu Spomienka na Fotkách aj riadok Podobné a duplikáty vo Viac.“

## uplnost-audit-10 platí=True P3
PREČO: Overené. `menu_main.xml` nemá položku Čo je nové a ChangelogActivity dnes otvára len riadok v Nastaveniach (`SA:1591`). Veta „správanie ako dnešné položky ⋮“ pre Čo je nové
neplatí. Nič sa tým nestratí, ide o pridaný vstup, ale text zavádza. `Destinations.changelog()` z E0′ už existuje.
DÔKAZ: menu_main.xml (796bd5fdc) id: open_camera, sphere_capture, show_all, sort, filter, change_view_type, temporarily_*/stop_*, set_as_default_folder, create_new_folder,
open_recycle_bin, column_count, settings, about, more_apps_from_us. `git grep ChangelogActivity 796bd5fdc -- app/src/main`: len SettingsActivity.kt:1591. origin/rel-0.69
helpers/Destinations.kt:78 `fun changelog(context: Context): Intent = Intent(context, ChangelogActivity::class.java)`.
ÚPRAVA: e1a-1.md b. 3, odrážka Viac: „riadky **Čo je nové**, **Nastavenia**, **O aplikácii** (cez `Destinations`, správanie ako dnešné položky ⋮)“ zmeniť na „riadky **Nastavenia**
a **O aplikácii** (cez `Destinations`, správanie ako dnešné položky ⋮, `MA:1506-1507`) a nový riadok **Čo je nové** (`Destinations.changelog` → ChangelogActivity, ako riadok v
Nastaveniach `SA:1591`; v ⋮ dnes nie je)“.

## uplnost-audit-11 platí=True P3
PREČO: Overené. Baseline má `CyclomaticComplexMethod` pre `queryRecentPaths` (r. 63). Funkcia ide do PhotosTab, kde kľúč `MainActivity.kt$MainActivity$…` neplatí, takže detekt
zlyhá. B11 ju menuje, ale zoznam v e1a-1 b. 2 ju vynecháva, hoci pôsobí úplne. Stojí to jeden beh Gradle navyše. Baseline má pre MainActivity aj ďalšie `MagicNumber` (20, 30, 50,
100, 200, 500, 3000, 3000L, 0.16f). Každé, ktoré sa presunie do súboru karty, zlyhá rovnako.
DÔKAZ: app/detekt-baseline.xml (796bd5fdc):63 `CyclomaticComplexMethod:MainActivity.kt$MainActivity$private fun queryRecentPaths(): ArrayList&lt;String&gt;`; :626-635
`MagicNumber:MainActivity.kt$MainActivity$…`. audit-2-presun.md B11: „`CyclomaticComplexMethod` pre `queryRecentPaths` a `refreshExploreCounts`“. e1a-1 b. 2 Detekt menuje len
`refreshExploreCounts`.
ÚPRAVA: e1a-1.md b. 2, odrážka Detekt: „`refreshExploreCounts` (86 riadkov) rozdeľ podľa kariet.“ zmeniť na „`refreshExploreCounts` (86 riadkov) rozdeľ podľa kariet a zložitosť
`queryRecentPaths` (baseline `:63`, ide do PhotosTab) zníž rozdelením na menšie funkcie. Baseline kryje pre `MainActivity.kt` aj `MagicNumber` 20, 30, 50, 100, 200, 500, 3000,
3000L, 0.16f (`:626-635`) – každé číslo, ktoré presunieš do súboru karty, pomenuj konštantou.“
