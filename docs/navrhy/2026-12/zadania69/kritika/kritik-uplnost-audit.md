# kritik-uplnost-audit
SÚHRN: Zadania pokrývajú audit takmer úplne. Všetkých 48 bodov C, 47 navrhnutých zmien E1-x, E2-x a E3-x, otázky Q1–Q10, desať zistení a riziká B1–B16 majú vykonávateľa alebo
výslovné odloženie (A7 → 0.69.1, A8 → E4, A20/A22 → E5, E1c → 0.69.2). Pri delení E1a a E2a na kroky sa nič podstatné nestratilo: Kôš ostáva v ⋮ do kroku 2, Dokumenty a Špeciálne
fotky dočasne na Hľadať, potvrdenie a mazanie priečinkov cez DeletePolicy rieši e1a-3. Kritický bod straty dát N1 má jasného vykonávateľa (e2a-1 b. 4). Našiel som 11 menších
nálezov, všetky P3. Čiastočne zapracované zostali B12 (výber pre inú appku: ponuka, ticker a nastavovanie kariet), B11 (queryRecentPaths) a E3-2 (album Obľúbené = bežné mazanie).
B4(e), skrývanie hornej lišty po prepnutí karty, nemá vykonávateľa. Pri Obľúbených pripúšťa dodatok e1a-1 výpadok vstupu medzi krokmi 1 a 2 v rozpore s duchom A30. A16 (overiť
special_count) zadanie tvrdí ako hotové; podľa kódu je počet filtrovaný len k času skenu. A12 a A30 si odporujú v čísle kroku. Kontrolu C33–C48 žiadne zadanie nežiada. Emoji karty
Spomienka na Fotkách nemá vykonávateľa a veta o „Čo je nové“ v ⋮ je nepravdivá.

## uplnost-audit-1 P3 chýba | e1a-1.md, bod 10 (Výber pre inú appku) v spojení s bodom 4 (prepareMenu) a bodom 11 (ticker)
PROBLÉM: Riziko B12 je zapracované len čiastočne. Zadanie rieši lištu, potiahnutie, pole a odkaz. Chýbajú tri veci, ktoré dnes v PICK chráni výslovná stráž. (1) Ponuka: dnes
`refreshMenuItems` nastavuje Zoradiť, Filter, Kôš, predvolený priečinok… len pri `!mIsThirdPartyIntent`. V PICK sa nafukuje `menu_main_intent.xml`, ktorý má iba 4 položky. Zadanie
hovorí „viditeľnosť položiek riadi prepareMenu() karty“, no nepovie, že v PICK smie siahať len na tieto 4 položky. Pri `findItem(R.id.sort).isVisible` by v PICK nastal NPE a vstupy
X (PICK/GET_CONTENT) by spadli. (2) Ticker: dnes v PICK nebeží (`MA:1277-1279`), bod 11 hovorí „beží pri resumed na každej karte“. (3) Návrh auditu „v PICK nevolať bind() ani
onShown() žiadnej karty okrem FoldersTab“ chýba.
DÔKAZ: Kód 796bd5fdc: `MA:1427` `if (!mIsThirdPartyIntent) { … findItem(R.id.sort) … findItem(R.id.open_recycle_bin) …}`; `menu_main_intent.xml` má len id temporarily_show_hidden,
stop_showing_hidden, temporarily_show_excluded, stop_showing_excluded; `MA:1275-1279` `scheduleHomeStatusTick(): if (mIsThirdPartyIntent) return`; `MA:677-679` Domov sa v PICK
nenastavuje. audit-2-presun.md B12: „V PICK nevolať bind() ani onShown() žiadnej karty okrem tenkého FoldersTab“. e1a-1 b. 11: „Ticker … beží pri resumed na každej karte“.
ÚPRAVA: Do e1a-1 b. 10 doplniť vetu: „V tomto režime sa volá len `bind()`/`onShown()` karty Priečinky (ostatné karty sa nenastavujú, ako dnes Domov `MA:677-679`). `prepareMenu()` v
ňom smie meniť len štyri položky z `menu_main_intent.xml` (dočasne zobraziť/ukončiť skryté a vylúčené), dnes to stráži `MA:1427`. Ticker stavu v ňom nebeží (dnes `MA:1277-1279`).
Čistá funkcia viditeľnosti ponuky má aj vstup ‚výber pre inú appku‘ a test.“

## uplnost-audit-2 P3 chýba | e1a-1.md, bod 5 (Pole v hornej lište) alebo bod 13 (Odsadenia); riziko B4(e)
PROBLÉM: Riziko B4(e) nemá vykonávateľa ani výslovné odloženie. `toggleHideOnScroll` skrýva hornú lištu spoločne pre všetky stránky, takže po prepnutí karty môže lišta ostať
skrytá. Body B4 a–c sú v e1a-1 zapracované, B4 e chýba. Po zmene sa to dotkne aj pevného pásu Spomienky nad mriežkou Fotiek, kde je lišta zároveň vstupom do Hľadania (A21).
DÔKAZ: audit-2-presun.md B4: „(e) `toggleHideOnScroll` skrýva hornú lištu pri zvitku spoločne pre všetky stránky. Po prepnutí karty môže lišta ostať skrytá (neoverené).“ Kód:
`MA:1464` `binding.mainMenu.toggleHideOnScroll(!config.scrollHorizontally)`. e1a-1 b. 5 a b. 13 ho nespomínajú.
ÚPRAVA: Do e1a-1 b. 5 doplniť: „Horná lišta sa pri zvitku skrýva spoločne pre všetky karty (`toggleHideOnScroll`, `MA:1464`). Pri prepnutí karty (`onPageSelected`) ju vráť do
zobrazeného stavu, aby na novej karte nebolo pole hľadania skryté. Over to na snímkach (e1a-2 b. 5). Ak sa to v Robolectricu overiť nedá, napíš to do `not_verified`.“

## uplnost-audit-3 P3 chýba | e2a-1.md, bod 1 (DeletePolicy – vstup a pravidlá) a test DeletePolicyTest
PROBLÉM: Audit E3-2 výslovne žiada, aby mazanie súborov v albume Obľúbené (MediaActivity s `mPath == FAVORITES`) ostalo bežným mazaním do Koša. Zadanie pozná vstup „virtuálny
priečinok Obľúbené“ s výsledkom `CLEAR_FAVORITES`. Nepovie však, že album Obľúbených je „súbory v albume“, a v tabuľke testu tento prípad nemá. Programátor, ktorý v MediaAdapter
pošle príznak „Obľúbené“ podľa cesty albumu, by „Zmazať“ v albume Obľúbené zmenil na zrušenie označení. To je zmena funkcie mimo rozhodnutia A6, ktoré hovorí len o priečinku v
Priečinkoch.
DÔKAZ: audit.md E3-2: „…Obľúbené v albume = bežné súbory do Koša (`MAd:549-635`, `MedA:1155-1172`)“. audit-4 r. 2: „DeletePolicy: `isFavoritesVirtual` pri fotkách = bežné mazanie
do Koša“. e2a-1 b. 1: vstup „…virtuálny priečinok Obľúbené…“ a v teste len zmiešaný výber priečinkov.
ÚPRAVA: Do e2a-1 b. 1 za pravidlo A6 doplniť: „`CLEAR_FAVORITES` a `EMPTY_BIN` vznikajú LEN pri mazaní priečinka v Priečinkoch. Súbory v albume Obľúbené (MediaActivity s cestou
`FAVORITES`, `MedA:569`) a v prehliadači otvorenom z neho sú bežné súbory: `TO_BIN`, resp. `PERMANENT` pri vypnutom Koši (dnes `MedA:1155-1172`). Súbory v albume Kôš sú
`PERMANENT`. DeletePolicyTest má tieto dva riadky výslovne.“

## uplnost-audit-4 P3 nejasné | e1a-1.md b. 3 (Hľadať – Špeciálne fotky) a e1a-2.md b. 1 (tabuľka čipov, stĺpec Číslo)
PROBLÉM: A16 povoľuje číslo pri Špeciálnych fotkách „len ak línia overí, že uložený počet vznikol až po filtri viditeľnosti“. Audit to má v zozname Neoverené. Obe zadania to tvrdia
ako fakt („vzniká až po filtri viditeľnosti“) a overovaciu úlohu programátorovi nedávajú. Čítaním som overil, že filter sa použije, ale len v čase skenu: `queryImages` volá
`Visibility.isVisible` a Visibility berie aj `temporarilyShowHidden`. Počet je preto filtrovaný k času posledného skenu. Po zamknutí alebo vylúčení priečinka ostane staré číslo a
sken spustený pri „Dočasne zobraziť skryté“ do čísla zaráta aj skryté fotky. Číslo sa obnoví až pri ďalšom otvorení Špeciálnych fotiek.
DÔKAZ: `K/activities/SpecialActivity.kt` (796bd5fdc): `saveSpecialCount()` zapisuje `special_count` z `found` (r. ~150-154). `queryImages()` filtruje `visibility.isVisible(it)` pri
dopyte (r. ~158-170). `K/helpers/Visibility.kt` `build`: `showHidden = config.showHiddenMedia || config.temporarilyShowHidden`, zamknuté a vylúčené sa čítajú pri vytvorení.
audit.md, oddiel Neoverené: „či `special_count` prešiel filtrom Visibility“. rozhodnutia A16.
ÚPRAVA: V e1a-1 b. 3 a v e1a-2 tabuľke nahradiť zátvorku „(vzniká až po filtri viditeľnosti, …)“ textom: „(filtruje sa cez `Visibility` pri skene v SpecialActivity, `queryImages`.
Číslo platí k poslednému skenu. SpecialActivity nech `special_count` nezapisuje, keď je zapnuté „Dočasne zobraziť skryté“. Zastaranosť po zamknutí alebo vylúčení priečinka napíš do
rizík.)“ Ak vedúci zásah do SpecialActivity nechce, podľa A16 ukázať čip bez čísla.

## uplnost-audit-5 P3 rozpor | e1a-1.md, dodatok r. 32 (dlaždica Obľúbené, stĺpec „Po kroku 1“)
PROBLÉM: A30 zavádza dočasné miesta medzi krokmi 1 a 2 preto, „aby žiadny vstup ani na chvíľu nezmizol“. Dodatok pri Obľúbených výslovne pripúšťa „keď v mriežke nie je, dočasne bez
vstupu“. Dlaždica Obľúbené je dnes vždy. Virtuálny priečinok v mriežke chýba pri 0 obľúbených a aj vtedy, keď obľúbené existujú, ale ich miniatúra je skrytá pri vypnutom
zobrazovaní skrytých. Vtedy by po kroku 1 nebolo ako sa k obľúbeným dostať. NavigationMap v kroku 1 to podľa dodatku pustí.
DÔKAZ: e1a-1 dodatok r. 32: „…keď v mriežke nie je, dočasne bez vstupu“. rozhodnutia A30: „…aby žiadny vstup ani na chvíľu nezmizol“. Kód `MA:2094-2103`: pri
`!config.shouldShowHidden` a miniatúre s bodkou sa Obľúbené zo zoznamu vyradia. `MA:2154-2163`: pridajú sa len pri počte > 0. audit-1 r. 32: dlaždica „Vždy, aj pri 0 obľúbených“.
ÚPRAVA: V e1a-1 b. 3 (Hľadať) doplniť k dočasným kartám: „Dočasne tu ostáva aj karta **Obľúbené** (ťuk = `itemClicked(FAVORITES)`, nie Destinations), ktorú krok 2 nahradí čipom.“
Dodatok r. 32, stĺpec „Po kroku 1“, zmeniť na „Hľadať → Obľúbené (dočasne)“. Alternatíva: do A30 dopísať, že výpadok medzi krokmi 1 a 2 na jednej vetve je prijatý.

## uplnost-audit-6 P3 chýba | e1a-3.md, bod 3 (Mazanie priečinkov – jedno rozhodovanie)
PROBLÉM: E2a pridá `DeletePatternTest`, ktorý stráži, že sa súbory s mazaním pýtajú DeletePolicy a že sa nikde nepriraďuje `tempSkip… = true`. MainActivity v ňom byť nemôže, lebo
E2a na ňu nesmie. Krok 3 E1a prepne `MainActivity.deleteFolders` na DeletePolicy a odstráni čítania `tempSkip*`, statickú stráž však nerozšíri. Z bodu E3-13 auditu (stráž
`tempSkip`) tak pre MainActivity nevznikne trvalá poistka. Čítanie `tempSkipRecycleBin` sa môže pri neskoršej zmene vrátiť a test to nezachytí.
DÔKAZ: e2a-1 b. 6: DeletePatternTest pre „`MediaAdapter`, `ViewPagerActivity`, `PhotoPathsAdapter`, `DirectoryAdapter`, `SearchActivity`“. e1a-3 b. 3 hovorí o DeletePolicy a
odstránení `MA:285-286, 1309-1327, 1756`, o teste len „`DeletePolicyTest` alebo nový“. audit.md E3-13.
ÚPRAVA: Na koniec e1a-3 b. 3 doplniť: „Rozšír `T/conventions/DeletePatternTest.kt`: `MainActivity` patrí medzi súbory, ktoré sa pýtajú DeletePolicy, a v `app/src/main/kotlin` sa
`tempSkipRecycleBin` ani `tempSkipDeleteConfirmation` nečíta mimo `helpers/Config.kt`.“

## uplnost-audit-7 P3 chýba | e2a-3.md, oddiel Výsledok
PROBLÉM: Krok e1a-3 b. 4 musí ku každému bodu C1–C32 napísať, kde je vyriešený. Pre C33–C48 (mazanie, dialógy, texty, línia E2a) takúto kontrolu žiadne zadanie nežiada. E2a vracia
tabuľky po riadkoch audit-4 (len vybrané riadky, krok 1) a audit-5 (krok 3). Body C36 (veta o prázdnom priečinku v albume a prehliadači), C38 (zamknuté sa potichu vynechávajú) a
C39–C41 (odložené) tak nikto výslovne nepotvrdí.
DÔKAZ: e1a-3 b. 4: „Prejdi `audit.md` kap. 3 (C1–C32)…“. e2a-1 Výsledok: „…riadky 1–3, 8–10, 12–18 a 43–44“. e2a-3 Výsledok: tabuľka audit-5 r. 1–41. C33–C48 v žiadnom Výsledku nie
sú.
ÚPRAVA: Do e2a-3 Výsledok pridať odrážku: „Tabuľka `audit.md` kap. 3.4–3.5 (C33–C48) → kde je po línii vyriešené (krok a súbor), alebo kam je odložené (A7 → 0.69.1, A8 → E4, A22 →
E5).“

## uplnost-audit-8 P3 rozpor | rozhodnutia-ui.md A12 vs. A30 a e1a-3.md b. 2 (zadania e1a-1 b. 1, e1a-2 b. 1 a e1a-3 b. 2 odkazujú na celý oddiel A)
PROBLÉM: A12 hovorí, že riadok Podobné a duplikáty bez indexu zapojí cez `IndexStartFlow` „E1a v kroku 2“. Podľa A30 a zadaní (e1a-1 Zásady, dodatok r. 25, e1a-2 Nerob, e1a-3 b. 2)
je to krok 3. V kroku 2 to ani nejde, lebo `IndexStartFlow` príde až zlúčením E2a. e1a-1 každému kroku prikazuje čítať CELÝ oddiel A1–A30, takže programátor kroku 2 narazí na
protichodný pokyn.
DÔKAZ: rozhodnutia A12: „Bez indexu riadok ponúkne spracovanie cez `IndexStartFlow` (zapojí E1a v kroku 2).“ A30: „…3 Viac s odkazmi a zapojenie potvrdenia (po zlúčení E2a)“. e1a-2
Nerob: „…potvrdenie pred spracovaním – krok 3“.
ÚPRAVA: V rozhodnutiach A12 zmeniť „(zapojí E1a v kroku 2)“ na „(zapojí E1a v kroku 3, po zlúčení E2a – A30)“. Ak sa rozhodnutia meniť nemajú, doplniť do e1a-2 Nerob: „A12 „v kroku
2“ je po A30 krok 3.“

## uplnost-audit-9 P3 chýba | e1a-1.md b. 3 (Fotky – karta Spomienka; Viac – Podobné a duplikáty)
PROBLÉM: audit-5 r. 38 priraďuje E1a odstránenie emoji z kariet vrátane `page_home.xml:52, 101` („🧹“ Na upratanie, „🕰️“ Spomienka). e1a-1 žiada nahradiť emoji vektorovými ikonami
len pri kartách Hľadať. Karta Spomienka ide na Fotky presunom 1 : 1, takže si emoji prenesie. Bod r. 38 tak nemá vykonávateľa pre Fotky ani pre Viac v kroku 1. e1a-3 síce pre Viac
hovorí „žiadne emoji“, pre Fotky nič.
DÔKAZ: audit-5-texty.md r. 38: „`page_explore.xml:39-315`, `page_home.xml:52,101` | emoji … | emoji v kartách rieši E1a (e1a-1 b. 3, U20)“. Kód 796bd5fdc `page_home.xml`:
`android:text="🧹"` (r. 52) a `android:text="🕰️"` (r. 101). e1a-1 b. 3: „Emoji v kartách nahraď vektorovými ikonami“ len v odrážke Hľadať.
ÚPRAVA: Do e1a-1 b. 3 (Fotky, karta Spomienka) doplniť: „Emoji „🕰️“ (`page_home.xml:101`) nahraď vektorovou ikonou ako pri kartách Hľadať.“ K riadku Podobné a duplikáty vo Viac
doplniť: „bez emoji „🧹“ (`page_home.xml:52`)“.

## uplnost-audit-10 P3 nepravda | e1a-1.md b. 3, odrážka Viac: „riadky Čo je nové, Nastavenia, O aplikácii (cez Destinations, správanie ako dnešné položky ⋮)“
PROBLÉM: „Čo je nové“ dnes v ⋮ hlavnej obrazovky nie je. ChangelogActivity otvára len riadok v Nastaveniach. Veta „správanie ako dnešné položky ⋮“ pre ňu neplatí a programátor môže
v ⋮ hľadať neexistujúcu položku. Dodatok r. 17–18 správne mapuje len Nastavenia a O aplikácii.
DÔKAZ: `res/menu/menu_main.xml` (796bd5fdc) má id: open_camera, sphere_capture, show_all, sort, filter, change_view_type, temporarily_*/stop_*, set_as_default_folder,
create_new_folder, open_recycle_bin, column_count, settings, about, more_apps_from_us (žiadne changelog). Ďalej `git grep ChangelogActivity`: len `SettingsActivity.kt:1591`.
ÚPRAVA: Zmeniť na: „riadky Nastavenia a O aplikácii (cez `Destinations`, správanie ako dnešné položky ⋮, `MA:1506-1507`) a Čo je nové (`Destinations` → ChangelogActivity, ako dnes
riadok v Nastaveniach `SA:1591`)“.

## uplnost-audit-11 P3 nejasné | e1a-1.md b. 2, odrážka Detekt
PROBLÉM: Zoznam úprav pre detekt vyzerá úplne, no jednu presúvanú funkciu vynecháva. Baseline kryje aj `CyclomaticComplexMethod` pre `queryRecentPaths` (kód Posledných, ide na
Fotky). Riziko B11 ju menuje, zadanie z nej nemá nič. Prejaví sa to až pri behu detektu, čo stojí jeden beh Gradle navyše.
DÔKAZ: `app/detekt-baseline.xml:63` `CyclomaticComplexMethod:MainActivity.kt$MainActivity$private fun queryRecentPaths()`. audit-2-presun.md B11: „`CyclomaticComplexMethod` pre
`queryRecentPaths` a `refreshExploreCounts`…“. e1a-1 b. 2 menuje len `refreshExploreCounts`.
ÚPRAVA: V e1a-1 b. 2 (Detekt) zmeniť „`refreshExploreCounts` (86 riadkov) rozdeľ podľa kariet“ na „`refreshExploreCounts` (86 riadkov) rozdeľ podľa kariet a zložitosť
`queryRecentPaths` (baseline `:63`) zníž rozdelením na menšie funkcie; v baseline sú pre `MainActivity.kt` aj ďalšie `MagicNumber`, každé presunuté číslo pomenuj.“

OVERENÉ: Celé som prečítal SPOLOCNE.md, e0-1.md, e1a-1/2/3.md, e2a-1/2/3.md, rozhodnutia-ui.md (OD, D, A1–A30, N1) a audit.md (kap. 1–7, Neoverené). Z audit-2-presun.md som
prečítal kap. 4 (B1–B16), kap. 5, zistenia, Neoverené a Zmeny po kontrole. Z audit-4 som prečítal kap. A (r. 1–45, F1–F4, A2), z audit-1 tab. 1 (r. 1–62, skrátene), z audit-5 r.
14–21 a 33–41. Kód som čítal na strome 796bd5fdc (git show, bez checkoutu): MainActivity.kt r. 395-520, 674-680, 836-880, 1272-1296, 1420-1520 a 2090-2170, ďalej SpecialActivity.kt
r. 100-170, Visibility.kt, DirectoryAdapter.kt r. 645-755, SettingsActivity.kt r. 1700-1770, menu_main.xml, menu_main_intent.xml, activity_main.xml r. 25-40, values-sk/strings.xml
r. 28-32, id riadkov v activity_settings.xml (všetky id z e1a-3 b. 1 existujú), detekt-baseline.xml (MainActivity), MenuHandlersTest.kt, MainMenuSmokeTest.kt, grep allowMetered v
IndexingService.kt a grep ChangelogActivity.
NEOVERENÉ: Plan-etapy.md a plan-kritika.md som nečítal celé (tabuľku 1.4, d1–d8, Z1–Z3 som nekontroloval proti zadaniam). Z audit-1-mapa nekontrolujem po jednom externé vstupy
X1–X23 ani spúšťače S1–S30. Celé som nečítal audit-3-plan.md (kap. A, B, C) ani kap. B časti audit-4 (dialógy). Riadky audit-5 1–13 a 22–32 som kontroloval len cez zadanie e2a-3,
nie v kóde. Zmeny E0-1…E0-10 (kap. 6.1) sú mimo zadaného rozsahu. Nevidel som obsah FunctionMap a NavigationMap, lebo línia E0′ ešte beží, a preto neviem, či E2a pri mazaní
priečinkov nemusí meniť riadky FunctionMap mimo Nastavení. Či findItem na položke, ktorá v menu chýba, v PICK naozaj spadne, je odvodené z kódu (platform type), nespúšťal som to.
Čítal som len kód, Gradle som nespúšťal.