# Audit 0.69 – časť 5: Texty (0.68.0, `ui069-e0` @ `2c765834b`)

**Čo som prešiel a ako.** Pre každý kľúč textu som zistil, ktorý text naozaj uvidí telefón v slovenčine:
`app/src/main/res/values-sk/*` → `values-sk` knižnice commons → `app/src/main/res/values/strings*.xml` → `values` knižnice
(poradie, v akom Android vyberá zdroje; app vyhráva nad knižnicou pri rovnakom jazyku). Commons = `org.fossify:commons:6.1.6`
(`gradle/libs.versions.toml:33`), AAR z Gradle cache rozbalený v `diag/ui-069/commons-aar` (`res/values-sk/values-sk.xml`,
`res/values/values.xml`, `classes.jar`). Výpočet som **overil proti zostavenému výsledku** zlúčenia zdrojov
(`scratchpad/wt/ci17/app/build/intermediates/incremental/fossDebug/mergeFossDebugResources/merged.dir/values-sk/values-sk.xml`,
strom `796bd5fdc`, ktorého `app/src/main/res` sa od `2c765834b` nelíši): 2 254 kľúčov, zhoda vo všetkých okrem 3 kľúčov
skúšobnej kópie (`app/src/debug/res`). Použitie kľúča: `git grep` `R.string.X` / `@string/X` (aj plurals, array) v `app/src/main`
mimo `values*`; pri textoch commons navyše **bajtkód** commons (`javap -c` nad `classes.jar`: ktorá trieda a metóda číta
`R$string.X`) a `@string/X` v layoutoch AAR. Flavor `foss` (ostrá appka) mení len `bools.xml` (`app/src/foss/res/values/bools.xml:3-5`).
Ďalej: literály v `app/src/main/kotlin` (Toast, setTitle, setMessage, text =, výnimky, ktoré idú do UI), natvrdo texty v
layoutoch a menu, web Servera pre PC (`app/src/main/assets/gallery.html`). Kód som nemenil, Gradle som nespúšťal.
Pomocné skripty a medzivýsledky: `diag/ui-069/skripty-5/` (`eff.tsv` = efektívny slovenský text + použitie pre každý kľúč).

Skratky: `vsk/` = `app/src/main/res/values-sk/`, `v/` = `app/src/main/res/values/`, `csk:` = `commons-aar/res/values-sk/values-sk.xml:`,
`kt/` = `app/src/main/kotlin/org/fossify/gallery/`. Etapa: **E2a** = línia e2a (texty, dialógy, mazanie), **E1a** = karty,
**E5** = 0.69.1 (Nastavenia → Viac), **E3/E4** = neskôr.

## 0. Čo už spravila 0.68 (neplánovať znova)
| Čo | Kde | Dopad na plán |
|---|---|---|
| 163 prekrytí textov commons (157 prepisuje existujúci slovenský text AAR, 6 dopĺňa chýbajúci; tykanie, Kôš, „…“, „O aplikácii“) | `vsk/strings_commons_sk.xml` (commit `b18fa8b71`, `e5b246576`, `d3c7dd974`) | d2 je z veľkej časti hotové. Prekrytie **naozaj vyhrá** nad AAR: zlúčený výsledok má `move_to_recycle_bin_confirmation` = „Naozaj chceš presunúť %s do Koša?“ (merged.dir values-sk, pozri úvod). |
| 58 zdedených textov upstreamu na tykanie, „Galéria+“ namiesto „Fossify Galéria“ | `vsk/strings.xml` | „Fossify Galéria“ v slovenských textoch už nie je (0 výskytov). |
| Test `SlovakTextsTest` (vykanie bez výnimiek, zakázané slová, menovité texty) | `app/src/test/kotlin/org/fossify/gallery/texty/SlovakTextsTest.kt:45-119` | Plánovaný `StringsSlovakTest` (e2a-1 b. 8) by ho z väčšej časti zdvojil; medzery testu sú v riadku 34 hlavnej tabuľky. |

## A. Vykanie v textoch, ktoré používateľ vidí
**Výsledok: 0 reťazcov.** Regex `FORMAL` zo `SlovakTextsTest.kt:91-98` a širšie hľadanie (každé slovo na -te/-ťe, zámená
vy/vás/vám/váš/vaše, „ste“, „prosím“) nad **efektívnym** slovenským textom všetkých 2 254 kľúčov (aj nepoužitých, aj textov
commons bez prekrytia) nenašli vykanie. Jediný zásah regexu je `startup_error_message` (`v/strings.xml:572`, „Pošli mi
prosím…“) – to je tykanie, „prosím“ je zdvorilostné slovo. „nám“ v textoch commons (`vsk/strings_commons_sk.xml:142,146,156,167,204`)
je hlas tímu Fossify, patrí do časti B. Natvrdo v Kotline, layoutoch ani v `gallery.html` vykanie nie je (grep).

Kontrola d2 – texty commons, ktoré appka ukazuje v citlivých dialógoch (všetky tykajú; nálezy k obsahu sú v hlavnej tabuľke):
| Oblasť | Kľúč | Text (efektívny, zdroj) | Kde sa ukazuje |
|---|---|---|---|
| Mazanie súborov | `move_to_recycle_bin_confirmation` | „Naozaj chceš presunúť %s do Koša?“ (`vsk/strings_commons_sk.xml:22`) | `kt/adapters/MediaAdapter.kt:584`, `kt/activities/ViewPagerActivity.kt:1319`, `kt/adapters/PhotoPathsAdapter.kt:367`, `kt/adapters/DirectoryAdapter.kt:684` |
| Mazanie natrvalo | `deletion_confirmation` | „Naozaj chceš vymazať %s?“ (`vsk/strings_commons_sk.xml:21`) | `MediaAdapter.kt:584`, `ViewPagerActivity.kt:1321`, `PhotoPathsAdapter.kt:369`, `DirectoryAdapter.kt:682` |
| Dialóg mazania | `proceed_with_deletion`, `do_not_ask_again`, `skip_the_recycle_bin` | „Naozaj chceš pokračovať vo vymazaní?“ (`vsk/strings_commons_sk.xml:23`), „Nepýtať sa už v tomto spustení“ (`csk:385`), „Vynechať Kôš a vymazať natrvalo“ (`vsk/strings_commons_sk.xml:24`) | `res/layout/dialog_delete_with_remember.xml:16,24,31`; `proceed_with_deletion` je aj predvolený text `ConfirmationDialog` (bajtkód) |
| Priečinky | `delete_warning` (plurals), `delete_items` | „UPOZORNENIE: Chystáš sa vymazať %d priečinok…“ (`vsk/strings_commons_sk.xml:13`), „%d položku…“ (`csk:58`) | `DirectoryAdapter.kt:688`, `:677`; `MediaAdapter.kt:578` |
| Kôš | `empty_recycle_bin_confirmation`, `empty_recycle_bin`, `recycle_bin_emptied` | „Naozaj chceš vysypať Kôš? Súbory sa stratia natrvalo.“, „Vysypať Kôš“, „Kôš je vysypaný“ (`vsk/strings_commons_sk.xml:28,26,35`) | `DirectoryAdapter.kt:664`, `res/layout/activity_settings.xml:1001`, `kt/extensions/Activity.kt:532` |
| Heslo | `enter_pin`, `please_enter_pin`, `repeat_pin`, `insert_pattern`, `repeat_pattern`, `place_finger`, `no_fingerprints_registered`, `authentication_blocked`, `protection_setup_successfully` | „Zadaj PIN“, „Zopakuj vzor“, „Prilož prst…“, „Nemáš zaregistrované…“, „Heslo je nastavené. Ak ho zabudneš, preinštaluj appku.“ (`vsk/strings_commons_sk.xml:90-103`) | commons `PinTab`, `PatternTab`, `FingerprintTab`, `SecurityDialog` (bajtkód) cez `handleDeletePasswordProtection` (`MediaAdapter.kt:551`, `DirectoryAdapter.kt:653`, `ViewPagerActivity.kt:1300`); `SettingsActivity.kt:471` |
| Povolenia | `access_storage_prompt`, `media_management_alternative`, `full_storage_permission_required`, `hidden_all_files`, `confirm_storage_access_*` | „Povoľ appke prístup ku všetkým súborom…“ (`vsk/strings_commons_sk.xml:65`), „Ak to nechceš povoliť…“ (`vsk/strings.xml:200`), „Galéria+ potrebuje plný prístup…“ (`vsk/strings.xml:251`) | `kt/extensions/Activity.kt:197-199`, `res/layout/dialog_storage_permission_required.xml:16`, commons `WritePermissionDialog` |
| Nastavenia | `skip_delete_confirmation`, `clear_cache`, `export_settings`, `import_settings` | „Stále preskočiť potvrdenie vymazania súborov“ (`csk:878`), „Vymazať cache“ (`csk:301`), „Exportovať nastavenia“ (`csk:432`) | `activity_settings.xml:889,1743,1796,1811` |

## B. „Fossify“ v textoch, ktoré používateľ vidí
V slovenských textoch Galérie+ (`vsk/*`, `v/strings_*.xml`) „Fossify“ ako meno appky už nie je. Ostali texty knižnice a meno
appky, ktoré appka sama posiela do obrazovky O aplikácii – pozri hlavnú tabuľku, riadky 24–29. Zhrnutie:
- `app_name` = „Fossify Gallery“ (`v/donottranslate.xml:3`) ide do `startAboutActivity` (`kt/extensions/Activity.kt:187`);
  commons `AboutActivity` z neho skladá text pozvánky `share_text` „Ahoj, skús %1$s na %2$s“ (`csk:858`) a predmet e-mailu
  (bajtkód `AboutActivity.onInviteClick`, `launchEmailIntent`). Pri foss (`hide_google_relations=true`) je druhý parameter
  odkaz `https://github.com/FossifyOrg/…` (bajtkód `getGithubUrl`).
- „Ďalšie aplikácie Fossify“ v ⋮ hlavnej obrazovky sa v ostrej appke **neukáže** (`kt/activities/MainActivity.kt:1441-1442`,
  `app/src/foss/res/values/bools.xml:4`). V O aplikácii tiež nie: `OtherSection` dostane `showMoreApps = !hide_google_relations` = false
  (bajtkód `AboutActivity.onCreate$lambda$0$0` → `onCreate$lambda$0$0$6` → `AboutScreenKt.OtherSection`; overené pri kontrole).
- V O aplikácii ostrej appky **sa ukážu** „Pozvať priateľov“ (`showInvite = showGoogleRelations || showGithubRelations`, repozitár
  „Gallery“ z `SimpleActivity.kt:116` nie je prázdny), „Prispievatelia“ (vždy) a „Prispieť projektu Fossify“
  (`showDonate = !isThankYouInstalled || !showGoogleRelations` = true pri foss) – bajtkód `AboutActivity.onCreate$lambda$0$0$3` →
  `AboutScreenKt.HelpUsSection` (overené pri kontrole). Riadky 27, 28 hlavnej tabuľky.
- Otázky FAQ o Google Play (`faq_6/7/10_*_commons`) pridáva appka len pri `!hide_google_relations` (`kt/extensions/Activity.kt:172-177`) → v ostrej appke nie.
- Anglické predvolené texty `v/strings.xml:309,324,326,533,535,543` („Fossify Gallery…“) uvidí len telefón v inom jazyku než slovenčine.

## C. Slová mimo slovníka, anglické zvyšky, úvodzovky – zhrnutie
- Rovné úvodzovky "…" v slovenských textoch: **0** viditeľných (jediné `"` v `v/strings_a3.xml:4` sú XML obal medzery,
  ostatné sú v `href="…"`). V `gallery.html` sa používa „…“ (97×).
- Kôš: všade „Kôš“ s veľkým K, „odpadkový kôš“ 0× (test `FORBIDDEN`, `SlovakTextsTest.kt:103`).
- Spracovanie knižnice: „indexovanie/skenovanie“ 0× v UI (jediné „naskenuj“ je QR kód). Podúlohy majú vlastné mená
  („Rozpoznávanie tvárí“, „Rozpoznávanie textu (OCR)“, `v/strings_q1.xml:9-10`) – nie je to iné meno tej istej veci.
- Nálezy so súbor:riadok sú v hlavnej tabuľke, kategória C.

## D. Texty natvrdo v Kotline
| # | Súbor:riadok | Text / čo sa ukáže | Poznámka |
|---|---|---|---|
| D1 | `kt/activities/EditActivity.kt:398`, `kt/activities/SetWallpaperActivity.kt:148` | `toast("${getString(R.string.image_editing_failed)}: ${error?.message}")` | k slovenskej vete sa lepí surová správa výnimky (spravidla anglicky) |
| D2 | `kt/activities/ViewPagerActivity.kt:1255` | `showErrorToast(e?.localizedMessage ?: "")` | surová správa výnimky |
| D3 | `kt/faces/PicasaImportService.kt:159` → `kt/activities/PicasaReimportBanner.kt:83` | „Chyba importu: “ + `e.javaClass.simpleName` + správa (napr. `IllegalStateException: Nepodarilo sa otvoriť ZIP`, `:68`, `:184`) | anglické meno triedy výnimky v páse |
| D4 | `kt/activities/SettingsActivity.kt:1828` | štítok schránky „Galéria+ server“ | slovník: „Server pre PC“; či HyperOS štítok ukazuje, neoverené |
| D5 | `kt/sync/ServerExtrasLogic.kt:43` | „Galéria+ – súbory, ktoré v ZIP-e nie sú“ (textový súbor v ZIP pre PC) | text je v poriadku, len natvrdo |
| D6 | `kt/sync/MediaServer.kt:692`, `:60` | chybová stránka „gallery.html chýba“; meno servera „Galéria+“ (`:550`) | do prehliadača na PC |
| D7 | `kt/activities/ViewPagerActivity.kt:1904,1913` | „📍 %.5f, %.5f“, „👤 “ + mená | emoji v UI (U20) |
| D8 | `kt/fragments/VideoFragment.kt:640` | `TODO("Panorama is not yet implemented.")` | nie text UI, ale pád s anglickou správou, ak sa zavolá |
Ostatné literály s textom v `app/src/main/kotlin` sú správy výnimiek a záznamy do logu, ktoré sa podľa grepu do UI nedostanú
(napr. `kt/safety/AutoBackup.kt:60-221`, `kt/faces/RefreshFaces.kt:88-90` – `lastResult` nikto nečíta). Layouty a menu majú
natvrdo len pomery strán („16:9“), „✕“ a emoji (`res/layout/page_explore.xml:39-315`, `page_home.xml:52,101`, `item_compare_strip.xml:74`).

## Hlavná tabuľka – nálezy a priradenie k etape (E)
Kat.: A = d2/mazanie, B = Fossify, C = slová/anglické zvyšky/úvodzovky, D = natvrdo v Kotline, T = test.
| # | Kat. | Kľúč (zdroj) | Kde sa ukazuje | Dnešný text | Návrh / čo treba | Etapa |
|---|---|---|---|---|---|---|
| 1 | A | `deletion_confirmation` (`vsk/strings_commons_sk.xml:21`) | `MediaAdapter.kt:584`, `ViewPagerActivity.kt:1321`, `PhotoPathsAdapter.kt:369`, `DirectoryAdapter.kt:682` | „Naozaj chceš vymazať %s?“ | OD-12 žiada slovo „natrvalo“: napr. „Naozaj chceš natrvalo vymazať %s?“. Text je zamknutý v `NAMED` (`SlovakTextsTest.kt:108`) – zmeniť spolu. | E2a |
| 2 | A | `proceed_with_deletion`, `do_not_ask_again`, `skip_the_recycle_bin` (`vsk/strings_commons_sk.xml:23`, `csk:385`, `vsk/strings_commons_sk.xml:24`) | `dialog_delete_with_remember.xml:16,24,31` | „Naozaj chceš pokračovať vo vymazaní?“, „Nepýtať sa už v tomto spustení“, „Vynechať Kôš a vymazať natrvalo“ | zanikajú s `DeleteWithRememberDialog`. Zoznam zmien musí použiť **skutočné** mená volieb („Vynechať Kôš a vymazať natrvalo“, „Nepýtať sa už v tomto spustení“), nie „Preskočiť Kôš“ / „nepýtať sa znova“ zo zadania. `skip_the_recycle_bin` je v `NAMED` (`SlovakTextsTest.kt:107`), `proceed_with_deletion` tiež (`:110`) – to je zároveň predvolený text `ConfirmationDialog`, ktorý E2a nasadí, takže nový dialóg musí dostať vlastný text (inak ukáže „Naozaj chceš pokračovať vo vymazaní?“ bez slova „natrvalo“). | E2a |
| 3 | A | `skip_delete_confirmation` (`csk:878`, bez prekrytia) | `activity_settings.xml:889` | „Stále preskočiť potvrdenie vymazania súborov“ | riadok sa skrýva; v zozname zmien použiť toto meno (zadanie e2a-1 b. 5 a OD-12 píšu „Preskočiť potvrdenie mazania“) | E2a |
| 4 | A | `delete_warning` (`vsk/strings_commons_sk.xml:12-17`) | `DirectoryAdapter.kt:688` (dialóg priečinkov) | „UPOZORNENIE: Chystáš sa vymazať %d priečinok“ (aj keď ide do Koša) | nahradí ho text podľa skutočnosti z e2a-1 b. 3 („…pôjdu do Koša“ / „…natrvalo“) | E2a |
| 5 | A/C | `clear_cache` (`csk:301`, bez prekrytia) | `activity_settings.xml:1743` | „Vymazať cache“ | zadanie e2a-1 b. 5 ho volá „Vyčistiť cache“ – názov riadku a nadpis nového potvrdenia zjednotiť; „cache“ je anglický zvyšok (ak meniť, prekryť v `vsk/`) | E2a |
| 6 | A/C | `pc_server_running_at` (`v/strings.xml:172`), `pc_server_tap_to_start` (`:171`), `pc_server_link_copied` (`:173`) | `SettingsActivity.kt:1897,1902,1829` | „…podržaním znova skopíruješ adresu“, „…adresa pre PC sa rovno skopíruje…“, „Adresa skopírovaná: %1$s…“ | po pridaní tlačidla (e2a-1 b. 5) text o podržaní upraviť; appka volá vec **„adresa“**, zadanie „Kopírovať **odkaz**“ → jedno slovo (napr. „Kopírovať adresu“) | E2a |
| 7 | C | `select_all` (`v/strings.xml:55`), `loading` (`:22`), `share` (`:69`) | `res/menu/cab_media.xml:124`, `cab_directories.xml:115`, `cab_compare_groups.xml:30`; `activity_people.xml:85`; `ViewPagerActivity.kt:1091` | na slovenskom telefóne vyhrá commons: „Označiť všetko“ (`csk:840`), „Načítavanie…“ (`csk:600`); text appky „Vybrať všetko“, „Načítavam…“ sa **nikdy neukáže**. `share` má v appke aj v commons rovnaké „Zdieľať“ (`csk:857`) – dnes bez viditeľného rozdielu, platí len mechanizmus | ak má platiť text appky, presunúť do `vsk/` (prepis v `v/` nevyhrá nad `values-sk` knižnice – overené v merged.dir) | E2a |
| 8 | C | `filter_media` (`vsk/strings.xml:36`) | nadpis dialógu v `kt/activities/DocsActivity.kt:177` (druh dokumentu), `MapActivity.kt:316` (filter mapy), `SpecialActivity.kt:233` (druh fotky); správne v ⋮ Priečinkov (`menu_main.xml:28`) a albumu (`menu_media.xml:24`); rovnaký text má aj položka ponuky na Dokumentoch (`res/menu/menu_docs.xml:7`) a na mape (`res/menu/menu_map.xml:7`), ktorá tieto dialógy otvára | „Filter médií“ | plán E2/U15: „Druh dokumentu“, „Druh fotky“, „Osoby na mape“ (nové kľúče, 3 volania + 2 položky ponuky `menu_docs.xml:7`, `menu_map.xml:7`; `menu_main.xml`/`menu_media.xml` nechať) – **v e2a-1 nie je menovite** | E2a |
| 9 | C | `map_selection` (`v/strings.xml:245`), `map_action` (`:244`) vs `map_title` „Miesta“ (`:89`) | `MapActivity.kt:103`; `res/menu/menu_people_search.xml:7` | „Mapa (výber)“, „Mapa“ | slovník: „Miesta“; plán (`plan-etapy.md` 3.3) zakazuje „Mapa (výber)“ – **v e2a-1 nie je menovite** | E2a |
| 10 | C | `family_pair_title` (`v/strings_family.xml:5`) + texty, ktoré ho citujú: `f068_send_failed` (`:67`), `family_pair_unreachable` (`:31`), `f068_sync_unreachable` (`:61`), `family_send_no_peer` (`v/strings_family_send.xml:10`) | `AndroidManifest.xml:250`, riadok Nastavení (audit-1 S20), `PairingActivity`; `FamilySend.kt:203`, `PairingActivity.kt:201`, `PairingSections.kt:219`, `FamilySendUi.kt:24` | „Prepojiť telefón“ | slovník: „Prepojený telefón“. Ak sa mení, zmeniť **naraz** nadpis aj 4 vety, ktoré ho citujú v „…“ | E2a |
| 11 | C | `family_send_channel` (`v/strings_family_send.xml:23`) | kanál oznámení (`kt/family/FamilySend.kt:253`) | „Rodinné prepojenie“ | „Prepojený telefón“ (kanál vidno v systémových nastaveniach oznámení) | E2a |
| 12 | C | `search_folders` (`csk:828`), `search` (`csk:817`), oba bez prekrytia | nápoveda poľa na Priečinkoch `MainActivity.kt:1239`, `kt/dialogs/PickDirectoryDialog.kt:115`; `search` = názov SearchActivity (`AndroidManifest.xml:123`) a predvolená nápoveda commons `menu_search.xml:45` | „Vyhľadať priečinky“, „Vyhľadávanie“ (vedľa „Hľadať“ z `search_files`, `vsk/strings_commons_sk.xml:115`) | karta sa volá „Hľadať“: prekryť na „Hľadať priečinky“, „Hľadanie“ v `vsk/` (E1a mení len volanie `updateHintText`, texty mimo `strings_e1a.xml` nesmie) | E2a |
| 13 | C | `switch_to_file_search` (`vsk/strings.xml:30`) | odkaz pod filtrom Priečinkov `res/layout/activity_main.xml:36` | „Prepnúť na vyhľadávanie súborov vo všetkých viditeľných priečinkoch“ | plán 1.4 r. 2: „Hľadať v celej knižnici“ (E2). e1a-1 b. 8 už s týmto menom počíta, **e2a-1 ho nemá** | E2a (alebo E1a v `strings_e1a.xml`) |
| 14 | C | `search_all_files` (`vsk/strings.xml:204`) | `activity_settings.xml:237` | „Vyhľadávať medzi všetkými súbormi namiesto priečinkov na hlavnej obrazovke“ | riadok sa v E1a skrýva (OD-3); text netreba meniť | E1a |
| 15 | C | `special_title` (`v/strings.xml:211`), `special_sub` (`:212`) | `AndroidManifest.xml:220`, `page_explore.xml:236` (podtitul `special_sub` `:243`), nadpis `kt/activities/SpecialActivity.kt:54,130,137` | „Špeciálne fotky“ | OD-13: zbierka „Pohyblivé fotky a panorámy“. V 0.69.0 bude čip Zbierok (e1a-2) a nadpis obrazovky, ktorú otvorí, iný – rozhodnúť, kto premenuje | E1a / E3 |
| 16 | C | `home_cleanup_title` (`v/strings.xml:590`), `home_cleanup_none` (`:592`) | `page_home.xml:65`, `kt/helpers/HomeStats.kt:42` | „Na upratanie“, „Nič na upratanie ✓“ | Domov zaniká; vo Viac použiť „Podobné a duplikáty“ (`compare_title`, `v/strings.xml:247`) | E1a |
| 17 | C | `nav_home`, `nav_recent`, `nav_explore` (`v/strings.xml:578,580,581`), `nav_folders` | spodná lišta `res/menu/menu_bottom_nav.xml:8,12,16,20`; dialóg a súhrn úvodnej stránky `SettingsActivity.kt:1402-1405,1420-1423` | „Domov“, „Posledné“, „Preskúmať“ | nahradia ich 4 karty (nové texty v `strings_e1a.xml`); kľúče ostanú, kým ich niečo číta | E1a |
| 18 | C | `index_overview_done` (`v/strings.xml:102`) | riadok stavu na Domove `MainActivity.kt:916` a v Nastaveniach `SettingsActivity.kt:1491` | „Hotovo ✓ … Podržaním zobrazíš rozpis.“ | **Na Domove text klame už dnes:** `home_status` má len ťuk (`MainActivity.kt:704-713`, pri „Hotovo“ hneď spustí `IndexingService` TASK_ALL), dlhé podržanie tam nie je (v `MainActivity.kt` ani `activities/main/` žiadny `setOnLongClickListener`). Rozpis (`showIndexDetail`) je len v Nastaveniach cez podržanie (`SettingsActivity.kt:1452-1455`). Pri presune riadku do Viac: buď pridať podržanie → rozpis (nové správanie, rozhodnutie vedúceho), alebo vo Viac použiť text bez vety o podržaní | E1a |
| 19 | C | texty s cestou „v Nastaveniach → …“: `people_empty` (`v/strings.xml:21`), `docs_empty_run_ocr` (`:186`), `spr_limit_notif_text_manual` (`v/strings_spracovanie.xml:9`), `web068_server_idle_stopped` (`v/strings_web068.xml:4`), `a3_clip_metered_skipped` (`v/strings_a3.xml:12`), `phash_result` (`v/strings.xml:109`), `fix068_corrupt_no_backup` (`v/strings_fix068_data.xml:7`, „…obnov osoby v Nastaveniach cez „Obnoviť osoby““), `ta1_corrupt_faces` (`v/strings_ta1.xml:10`, „…v Nastaveniach použi „Obnoviť zo zálohy““), + riadky 10 | `PeopleActivity.kt:228`, `DocsActivity.kt:153`, `IndexLimitNotice.kt:57`, `HttpSyncService.kt:101`, `IndexingService.kt:250`, `SettingsActivity.kt:1373`, `kt/safety/DataSafetyUi.kt:100,109` | napr. „v Nastaveniach → Galéria+ ťukni na „Spracovanie knižnice““ | v 0.69.0 platia (Nastavenia sa v E1a nemenia, e1a-2 b. 2). Po E5 (spúšťače preč z Nastavení; zálohy a obnova → Viac → Zálohy, plán 1.4 r. 71) **budú klamať** – nikto ich nemá v zadaní | E5 |
| 20 | C | `intro_message` (`v/strings.xml:575`) | uvítanie `MainActivity.kt:514` | „…Spracovanie beží na pozadí…“ | plán 1.4 r. 85: text odkáže na kartu Viac | E5 |
| 21 | C | web Servera pre PC: `gallery.html:10,310,569` + `kamera_open_on_pc` (`v/strings_kamera.xml:17`) | prehliadač na PC; `PcCameraActivity.kt:467` | „Galéria+ Sync“ | tretie meno pre „Server pre PC“; ak meniť, naraz web aj text kamery | neskôr (rozhodnutie) |
| 22 | C | `gallery.html:570`; `gallery.html:1485` | prihlásenie PIN-om na PC; chyba „camera_closed“ na webe | „…v notifikácii servera (Nastavenia → PC server).“; „Otvor v mobile Fotoaparát pre PC (Nastavenia → Fotoaparát pre PC alebo…)“ | riadok sa volá „Server pre PC (Wi-Fi)“ (`v/strings.xml:170`) → „Nastavenia → Server pre PC“; po E5 obe cesty „Viac → …“ (plán 1.4 r. 69) | E2a (slovo) / E5 (cesta) |
| 23 | C | `kamera_server_start` (`v/strings_kamera.xml:14`); web `gallery.html:2000` | `res/layout/activity_pc_camera.xml:88`; pás „Mobil neodpovedá“ na webe | „Spustiť server pre PC“; „…server pre PC je vypnutý…“ | „Spustiť Server pre PC“ (meno funkcie ako v `kamera_server_off`, `:13`) | E2a |
| 24 | C | `clip_title` (`v/strings.xml:114`), `indexing_clip` (`:98`), `clip_running` (`:117`), `adv_tools_show` (`:136`) | `activity_settings.xml:1437`, `kt/helpers/IndexStatus.kt:130`, `SettingsActivity.kt:1648,1586` | „Hľadanie predmetov (CLIP, beta)“, „…pre CLIP…“, „(tváre, OCR, QR, duplikáty, CLIP…)“ | „CLIP“ je anglický technický názov modelu – vypustiť alebo „hľadanie predmetov“ | E2a / E5 |
| 25 | B/C | `startup_error_message` (`v/strings.xml:572`) | dialóg po páde štartu `MainActivity.kt:383` | „Galéria beží ďalej v režime priečinkov…“ | „Galéria+ beží…“ | E2a |
| 26 | B | `app_launcher_name` (`vsk/strings.xml:3`) | názov v Nedávnych aplikáciách, len pri zmenenej farbe ikony (`SimpleActivity.kt:114` → commons `updateRecentsAppIcon`, bajtkód) | „Galéria“ | „Galéria+“ (skúšobná kópia to má prekryté v `app/src/debug/res/values-sk/strings.xml`) | E2a |
| 27 | B | `app_name` (`v/donottranslate.xml:3`) → `startAboutActivity` (`kt/extensions/Activity.kt:187`) | O aplikácii → Pozvať priateľov / e-mail (commons `share_text`, `csk:858`) | „Ahoj, skús Fossify Gallery na https://github.com/FossifyOrg/…“, predmet „Fossify Gallery“ | odovzdať `R.string.app_name_brand` (zmena 1 riadku kódu, nie textu). Riadok „Pozvať priateľov“ sa v ostrej appke **ukáže** (overené z bajtkódu, časť B). Pozor: odkaz v pozvánke ostane `https://github.com/FossifyOrg/Gallery` (konštanta v `AboutActivity.getGithubUrl` + `getRepositoryName()` = „Gallery“, `SimpleActivity.kt:116`) – po zmene mena by pozvánka sľubovala Galériu+ a viedla na upstream; rozhodnutie vedúceho | E2a |
| 28 | B | `donate_to_fossify` (`csk:397`), `more_fossify_apps` (`csk:629`), `contributors_label` (`vsk/strings_commons_sk.xml:146`) | commons `AboutScreenKt` (HelpUs/Other), obrazovka Prispievatelia | „Prispieť projektu Fossify“, „Ďalšie aplikácie Fossify“, „…ktorejkoľvek appke zo sady Fossify…“ | v ostrej appke sa **ukážu** „Prispieť projektu Fossify“ a Prispievatelia s `contributors_label`; „Ďalšie aplikácie Fossify“ nie (bajtkód, časť B). Prekryť v `vsk/` alebo ponechať ako pravdivý údaj o pôvode – rozhodnutie vedúceho | neskôr |
| 29 | B | `apply_to_all_apps` (`csk:238`), `all_fossify_apps` (`csk:209`), `global_theme_success` (`vsk/strings_commons_sk.xml:130`), `shared_theme_note` (`:131`) | commons `activity_customization.xml`, `CustomizationActivity`, `PurchaseThankYouDialog` | „Použiť tieto farby na všetky aplikácie Fossify“ … | sekciu „Všetky Fossify aplikácie“ ukáže `CustomizationActivity.showOrHideThankYouFeatures` len pri `canAccessGlobalConfig() || !hide_google_relations`; v foss teda len ak je v telefóne appka `org.fossify.thankyou` s udeleným povolením `WRITE_GLOBAL_SETTINGS` (bajtkód `ContextKt.canAccessGlobalConfig`, `isThankYouInstalled`). `pretend_thank_you_installed` v tejto podmienke nie je. Či ju Lukáš má, neoverené | neskôr |
| 30 | C | slovesá mazania: `delete` (`csk:368`), `deleting_items` (`csk:68`), `delete_empty_folders` (`vsk/strings.xml:157`) | `ViewPagerActivity.kt:1097`, `MediaActivity.kt:1177`, `activity_settings.xml:859` | „Vymazať“, „Odstraňuje sa %d položka“, „Odstrániť prázdne priečinky…“ | v používaných kľúčoch appky (efektívny slovenský text) je kmeň „vymaz-“ v 30 kľúčoch, „odstr-“ v 18, „zmaz-“ v 7 (počty z kontroly; pôvodné 31/22/9 sa nedali zopakovať); zadanie e2a-1 b. 3 navrhuje „zmaže/zmažú“ – pri nových textoch držať „vymazať“ | E2a |
| 31 | C | `empty_recycle_bin`, `empty_and_disable_recycle_bin` (`vsk/strings_commons_sk.xml:26-27`) | `activity_settings.xml:1001`, `cab_directories.xml:81` | „Vysypať Kôš“, „Vysypať a vypnúť Kôš“ | zadanie e2a-1 b. 3 píše „Vyprázdniť“ – appka má jednotne „Vysypať“, nemeniť | E2a (len pozor) |
| 32 | C | mená bez „…“: `could_not_create_folder` (`csk:344`), `could_not_create_file` (`csk:343`), `source_file_doesnt_exist` (`csk:894`), `not_this_person_confirm` (`v/strings.xml:144`), `pa_reason_original_folder` (`v/strings_porovnavac_a.xml:70`), `ta1_auto_backup_done` (`v/strings_ta1.xml:32`) | commons `CreateNewFolderDialog`, `CopyMoveTask`, `RenameItemDialog`; `PersonActivity.kt:483`, `CompareTexts.kt:69`, `AutoBackupSettings.kt:119` | „Nepodarilo sa vytvoriť priečinok %s“, „…od osoby %1$s?“ | „…priečinok „%s““, „…od osoby „%1$s“?“ (prekryť v `vsk/`) | E2a |
| 33 | C | `faq_6/7/10_title_commons` (`csk:461,463,443`) | len pri `!hide_google_relations` (`kt/extensions/Activity.kt:171-176`) | „…ikonka apky…“, „…stiahnuť aplikáciu…“ | v ostrej appke (foss) sa neukážu – bez zásahu | – |
| 34 | T | `SlovakTextsTest` | `app/src/test/kotlin/org/fossify/gallery/texty/SlovakTextsTest.kt:16-19,103` | číta len `values-sk/*.xml` a `values/strings_*.xml` | **nečíta `values/strings.xml`** (265 kľúčov bez slovenského prekrytia – slovenské texty Galérie+, napr. riadky 16–20, 25 tejto tabuľky), nehľadá „Fossify“, nevidí texty commons bez prekrytia ani kľúče, kde `values-sk` knižnice prebije text appky (riadok 7). Rozšíriť v E2a namiesto nového `StringsSlovakTest` | E2a |
| 35 | D | – | `EditActivity.kt:398`, `SetWallpaperActivity.kt:148`, `ViewPagerActivity.kt:1255` | „Úprava obrázka zlyhala: <anglická správa výnimky>“ | len slovenská veta (správu výnimky do logu) | neskôr |
| 36 | D | `picasa_import_error` (`v/strings.xml:42`) | `PicasaImportService.kt:159` → `PicasaReimportBanner.kt:83` | „Chyba importu: IllegalStateException: …“ | bez mena triedy výnimky | neskôr |
| 37 | D | – | `SettingsActivity.kt:1828` | štítok schránky „Galéria+ server“ | „Galéria+ – Server pre PC“ (ak ho systém ukazuje) | E2a (ak sa tam aj tak siaha kvôli „Kopírovať“) |
| 38 | D | – | `ViewPagerActivity.kt:1904,1913`, `page_explore.xml:39-315`, `page_home.xml:52,101` | emoji „📍“, „👤“, „🕰️“… | emoji v kartách rieši E1a (e1a-1 b. 3, U20); v Info prehliadača neskôr | E1a / E8 |
| 39 | B | `faq_18_text` (`vsk/strings.xml:244`, v FAQ `kt/extensions/Activity.kt:168`) | O aplikácii → Časté otázky | „Naše appky nemajú vôbec žiadne reklamy…“ | hlas tímu Fossify („naše appky“) v FAQ, ktoré ostrá appka ukazuje; ak meniť, „Galéria+ nemá žiadne reklamy…“ (doplnené pri kontrole) | neskôr |
| 40 | C | `faq_7_text`, `faq_8_text` (`vsk/strings.xml:223,225`) | O aplikácii → Časté otázky (`Activity.kt:155,162`; pri Android 11+ bez plného prístupu ich `Activity.kt:182,184` vyradí) | „Choď do Nastavenia -> Spravovať pridané priečinky…“ | ASCII šípka „->“ a „do Nastavenia“ → „Choď do Nastavení → …“ (zvyšok textov appky má „→“) (doplnené pri kontrole) | neskôr |
| 41 | D | – | `kt/family/BundleReceiver.kt:133`, `kt/sync/ServerUpload.kt:23` (`SAVE_SUBDIR`) | priečinok „Galéria“ pre fotky prijaté z PC a z prepojeného telefónu (vidno ho v Priečinkoch) | meno je natvrdo a nie je „Galéria+“; **nemeniť** (nové fotky by išli do druhého priečinka) – len na vedomie (doplnené pri kontrole) | – |

## E. Rozdelenie podľa etáp (súhrn)
- **E2a (0.69.0):** riadky 1–13, 22 (slovo), 23, 25–27, 30–32, 34, 37. Z nich v zadaní e2a-1 **menovite nie sú**: 7 (prepis v `values/` nevyhrá),
  8 („Filter médií“), 9 („Mapa (výber)“), 10–11 („Prepojiť telefón“, „Rodinné prepojenie“), 12 („Vyhľadať priečinky“,
  „Vyhľadávanie“), 13 („Hľadať v celej knižnici“), 26–27 (meno appky v Nedávnych a v O aplikácii).
- **E1a (0.69.0):** 14–18, 38 (emoji kariet); 13 ak ho vedúci dá E1a do `strings_e1a.xml`; 15 v spolupráci s E3.
- **E5 (0.69.1):** 19, 20, 22 (cesta), 24 (časť v Nastaveniach).
- Pozn. pri kontrole: 24 je zapísaný ako „E2a / E5“ – „CLIP“ v názvoch riadkov Nastavení (`clip_title`, `adv_tools_show`) sa v E2a meniť môže, ale nie je to v zadaní e2a-1 menovite.
- **Neskôr / rozhodnutie:** 21, 28, 29, 35, 36, 39, 40; 33 a 41 bez zásahu.

## Najdôležitejšie zistenia
1. Vykanie v slovenskom UI už **nie je** (0 nálezov nad efektívnym textom 2 254 kľúčov vrátane commons) – 0.68 to vyriešila
   prekrytiami v `vsk/strings_commons_sk.xml`; d2 netreba robiť znova, len doplniť medzery.
2. Prepis textu v `values/` **nevyhrá** nad `values-sk` knižnice: `select_all` „Vybrať všetko“ (`v/strings.xml:55`) sa
   na slovenskom telefóne ukazuje ako „Označiť všetko“ (`csk:840`); rovnako `loading`, `share`. E2a musí prepisovať v `vsk/`.
3. `deletion_confirmation` (`vsk/strings_commons_sk.xml:21`) nemá slovo „natrvalo“ (OD-12) a je zamknutý testom
   (`SlovakTextsTest.kt:108`).
4. Skutočné mená zanikajúcich volieb sú „Stále preskočiť potvrdenie vymazania súborov“ (`csk:878`), „Vynechať Kôš a vymazať
   natrvalo“ (`vsk/strings_commons_sk.xml:24`), „Nepýtať sa už v tomto spustení“ (`csk:385`) – zoznam zmien ich má citovať presne.
5. „Filter médií“ ako nadpis troch rôznych filtrov (`DocsActivity.kt:177`, `MapActivity.kt:316`, `SpecialActivity.kt:233`)
   a „Mapa (výber)“ (`v/strings.xml:245`) sú v pláne E2, ale v zadaní e2a-1 nie sú menovite.
6. Meno appky: O aplikácii posiela pozvánku „Ahoj, skús Fossify Gallery na https://github.com/FossifyOrg/Gallery“ (`v/donottranslate.xml:3` → `Activity.kt:187`; riadok sa v ostrej appke ukáže – overené z bajtkódu);
   v Nedávnych pri zmenenej ikone je „Galéria“ (`vsk/strings.xml:3`); po páde štartu „Galéria beží…“ (`v/strings.xml:572`).
7. Jedenásť textov s cestou „v Nastaveniach …“ (riadok 19, vrátane `fix068_corrupt_no_backup` a `ta1_corrupt_faces`) a na webe
   „Nastavenia → PC server“ (`gallery.html:570`) a „Nastavenia → Fotoaparát pre PC“ (`gallery.html:1485`) začnú po E5 klamať; nikto ich nemá v zadaní.
9. „Podržaním zobrazíš rozpis.“ (`index_overview_done`) na Domove klame už v 0.68: riadok `home_status` nemá dlhé podržanie
   (`MainActivity.kt:704-713`), rozpis je len v Nastaveniach (`SettingsActivity.kt:1452`). Riadok 18.
8. `SlovakTextsTest` nečíta `values/strings.xml` (`SlovakTextsTest.kt:16-19`), kde je 265 slovenských textov Galérie+ bez prekrytia vo `values-sk`.

## Neoverené
- ~~Či sa v ostrej appke ukážu riadky O aplikácii~~ – rozhodnuté pri kontrole z bajtkódu: „Pozvať priateľov“, Prispievatelia a „Prispieť
  projektu Fossify“ áno, „Ďalšie aplikácie Fossify“ a „Ohodnotiť appku“ nie (časť B). Na telefóne neoverené.
- Presný tvar odkazu v pozvánke: konštanta `https://github.com/FossifyOrg/\u0001` v `AboutActivity.getGithubUrl` + „Gallery“ (`SimpleActivity.kt:116`) – overené z bajtkódu, na telefóne nie.
- Či má Lukáš nainštalovanú appku `org.fossify.thankyou` (od toho závisí riadok 29; podmienka overená z bajtkódu).
- Či HyperOS ukazuje štítok schránky „Galéria+ server“ (D4).
- Akým jazykom je telefón Lukáša a manželky (predpokladám slovenčinu; pri inom jazyku sa ukážu anglické texty upstreamu
  vrátane „Fossify Gallery“ v `v/strings.xml:309-543`).
- `SphereCaptureActivity.kt:1265` ukazuje `st.message` – odkiaľ správa pochádza, som nesledoval.
- Texty skladané v kóde z viacerých kľúčov (napr. `getString(a) + getString(b)`) a kľúče čítané cez `getIdentifier` grep nevidí.
- Overenie efektívneho textu je zo zostavenia `fossDebug` stromu `796bd5fdc` (zdroje zhodné s `2c765834b`); `fossRelease` som nezostavoval.

## Zmeny po nezávislej kontrole
Kontrolu som robil nad `ui069-e0` @ `2c765834b` (kód som nemenil). AAR `commons-6.1.6.aar` som znovu rozbalil z Gradle cache do
`diag/ui-069/chk5/` (`classes.jar` a `values-sk.xml` sú zhodné s `commons-aar/`), efektívny slovenský text som vypočítal vlastným
skriptom (`chk5/s/eff.py`, 2 259 kľúčov vrátane polí) a proti zostavenému `merged.dir` overil 6 kľúčov.

**Potvrdené:** vykanie 0 (vlastné vzory: zámená vy/vás/vám/váš/vaše, „ste“, „prosím“, každé slovo na -te/-ťe nad efektívnym textom
appky aj commons a nad literálmi v Kotline, layoutoch, menu a `gallery.html` – všetky zásahy sú falošné: ešte, mieste, pamäte, siete,
kvalite, fronte, karte, texte, widgete, auguste, spúšte, „prosím“ v `startup_error_message`); rovné úvodzovky 0; anglický text
v používaných kľúčoch 0 (okrem licencií a „Material You“ z commons); `select_all`/`loading` v `values/` nevyhrajú (merged.dir);
všetkých 3 kľúčov `values/` zatienených `values-sk` knižnice je presne `loading`, `select_all`, `share`. Riadky citácií som overil
pri 120+ tvrdeniach (súbor:riadok a znenie).

**Opravené:**
- Časť 0: „161 prekrytí“ → 163 (157 prepisuje slovenský text AAR, 6 dopĺňa chýbajúci).
- Časť B a riadky 27, 28, 29: viditeľnosť v O aplikácii a Prispôsobiť farby rozhodnutá z bajtkódu (pôvodne „neoverené“);
  riadok 27 doplnený o upstreamový odkaz v pozvánke.
- `Activity.kt:171-176` → `:172-177` (časť B).
- Riadok 2: doplnené, že `proceed_with_deletion` je tiež zamknutý (`SlovakTextsTest.kt:110`) a je predvoleným textom `ConfirmationDialog`.
- Riadok 7: `share` má v appke aj commons rovnaký text – bez viditeľného rozdielu.
- Riadok 8: `menu_main.xml:26` → `:28`; doplnené položky ponuky `menu_docs.xml:7`, `menu_map.xml:7` (tiež „Filter médií“).
- Riadok 15: `page_explore.xml:243` je `special_sub`, `special_title` je `:236`; doplnené `SpecialActivity.kt:54,130,137`.
- Riadok 17: kľúče `nav_*` sú aj popisy spodnej lišty `menu_bottom_nav.xml:8,12,16,20` a súhrn `SettingsActivity.kt:1420-1423`.
- **Riadok 18 (vecná chyba):** tvrdenie „MoreTab musí podržanie zachovať“ – na Domove žiadne podržanie nie je, text klame už dnes;
  rozpis je len v Nastaveniach (`SettingsActivity.kt:1452`). Pridané ako zistenie 9.
- Riadok 30: počty „31/22/9“ sa nedali zopakovať, nahradené vlastným meraním (30/18/7 používaných kľúčov).
- Časť E: riadok 24 bol súčasne v E2a aj E5 a 22 v E2a celý – spresnené.

**Doplnené (vynechané):**
- Riadok 19: `fix068_corrupt_no_backup` (`v/strings_fix068_data.xml:7`) a `ta1_corrupt_faces` (`v/strings_ta1.xml:10`) – odkazujú na
  „Obnoviť osoby“ / „Obnoviť zo zálohy“ v Nastaveniach, ktoré plán (1.4 r. 71) presúva do Viac → Zálohy.
- Riadok 22: web `gallery.html:1485` „Nastavenia → Fotoaparát pre PC“.
- Riadok 23: web `gallery.html:2000` „server pre PC“ s malým s.
- Riadky 39 (`faq_18_text` „Naše appky“), 40 (`faq_7_text`, `faq_8_text` s „->“), 41 (priečinok „Galéria“ natvrdo, nemeniť).

**Ostáva neoverené:** viditeľnosť riadkov O aplikácii a Prispôsobiť farby na skutočnom telefóne (rozhodnuté len z bajtkódu);
či má Lukáš `org.fossify.thankyou`; štítok schránky na HyperOS (D4); pôvod `st.message` v `SphereCaptureActivity.kt:1265`;
texty skladané cez `getIdentifier`; počet „58 zdedených textov“ v časti 0 (diff `322f702dd..HEAD` má 62 pridaných riadkov
s `<string`/`<item`, presný počet kľúčov som nepočítal).
