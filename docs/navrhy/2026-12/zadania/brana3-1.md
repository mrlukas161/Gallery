# Línia „brana3", krok 1 z 1 – opravy po krížovej kontrole (časť B1): Sféra, skúšobná kópia, režim dymových testov

Vetva `fix068b-brana3`, pracovná kópia `/tmp/claude-0/-home-user-gallery/6d7318b2-1902-5f16-a88a-0102b2846012/scratchpad/wt/brana3`
(základ `origin/rel-0.68`, hlava f034c5723 alebo novšia – texty, poistka a brana1 sú už zlúčené).
Druhá časť záverečnej krížovej kontroly 0.68 (pohľady „Sféra", „texty" a „skúšobná kópia", strom f034c5723)
potvrdila 4 nálezy P3. Sú celé (scenár, dôkaz, nezávislé overenie, návrh opravy) v
`/tmp/claude-0/-home-user-gallery/6d7318b2-1902-5f16-a88a-0102b2846012/scratchpad/zadania/vysledok-brana-b1.json`
(`dims[].confirmed[]`, pri každom aj `verdict.fix`) – PREČÍTAJ ICH CELÉ a každý si najprv over v kóde.
Žiadny nepoškodzuje dáta. Ide o to, aby appka nemlčala o zlyhaní, nezapísala záber s nesprávnym objektívom,
aby skúšobná kópia nesiahala na ostrú appku a aby testy obrazoviek naozaj prešli aj cesty ostrej appky.

Súbežne beží línia „brana2" (iná vetva, zlúči sa pred tebou). Mení `IndexingService`, `ProcessingPolicy`,
`IndexLimitNotice`, `SmartSearch`, `SearchScreen`, `clip/*`, texty hľadania a spracovania a v `SettingsActivity`
LEN funkciu `setupAutoIndex`. Týchto miest sa nedotýkaj; v `SettingsActivity` meň len to, čo žiada bod 3.

Rozhodnutia vedúceho (záväzné; kde sa líšia od návrhu overovateľa, platí toto zadanie):

## 1. Sféra: objektív a hustota sa počas ukladania prvého záberu nedajú zmeniť (sfera-1)
`sphere/SphereCaptureActivity.kt`: čip objektívu (r. ~295) aj `selectDensity` strážia len `frames.isEmpty()`.
Kým sa prvý záber ukladá (`busy = true`, `frames` je ešte prázdne), ťuknutie prepne objektív a do `session.json`
sa pre záber f_000 zapíše zorné pole iného objektívu, než ktorým bol nafotený.
- Čistá funkcia mimo aktivity (napr. v `sphere/SphereLenses.kt` alebo malý objekt vedľa; bez Androidu):
  `canChangePlan(framesEmpty: Boolean, busy: Boolean): Boolean = framesEmpty && !busy` + JVM test
  (4 kombinácie).
- Poslucháč čipov objektívu: `if (canChangePlan(frames.isEmpty(), busy)) selectLens(key, remember = true)`.
- `selectDensity`: na začiatku `if (!canChangePlan(frames.isEmpty(), busy)) return`.
- `updateUi`: čipy objektívu aj hustoty `styleChip(..., enabled = canChangePlan(...))`; `updateUi()` zavolaj hneď
  po `busy = true` v `capture()` a po KAŽDOM `busy = false` na ceste, kde záber nepribudol (chyba ukladania,
  vetva „pohol si sa", zahodenie prázdnej relácie) – over si všetky miesta, kde sa `busy` vracia na `false`
  (r. ~840, ~872, ~896, ~1324), a nevolaj `updateUi()` dvakrát tam, kde ho už volá okolitý kód.
- Stráž NEDÁVAJ priamo do `selectLens`: volajú ho aj systémové cesty (`onZoomReady`, záloha pri zlyhaní
  priblíženia r. ~675, `onBaseFromResult` r. ~708) a tie sa nesmú ticho zahodiť. Pri nich si ale over, či
  niektorá môže prebehnúť počas `busy` s prázdnymi `frames` a zmeniť `lensKey`/`baseFov` medzi stlačením spúšte
  a zápisom záberu; ak áno, oprav to tak, aby sa do `session.json` zapísal objektív a zorné pole platné v čase
  expozície (napr. hodnoty zachytené v `capture()` pri `busy = true`), a napíš na to test čistej časti.
  Alternatívu „shotLens" ako JEDINÚ opravu nerob (pozri `verdict.fix`).
- Zamknutie expozície (`sphereLockExposure.isEnabled = !started`) nechaj, ako je.

## 2. Sféra: zlyhanie skladania na pozadí sa musí oznámiť (texty-1)
`sphere/SphereStitchService.kt`: `notifyDone` sa volá len pri úspechu; pri zlyhaní (pamäť, časový limit
Androidu, všeobecná chyba) `finish()` odstráni oznámenie o priebehu a používateľ sa nič nedozvie – po otvorení
Sféry vidí len ponuku „Rozrobená guľa". Zdedené z 0.67.4.
- Súkromná `notifyFailed(message: String)`: rovnaký kanál a štýl ako `notifyDone`, ikona
  `android.R.drawable.stat_notify_error`, nadpis `R.string.sfera_c_result_failed` („Skladanie zlyhalo"), text =
  `message`, `NotificationCompat.BigTextStyle().bigText(message)`, `setAutoCancel(true)`, ContentIntent =
  `PendingIntent.getActivity` na `SphereCaptureActivity` s `EXTRA_SHOW_RESULT = true` (rovnaké príznaky ako
  v `buildProgress`), celé v `try/catch` ako `notifyDone`. ID `NOTIF_DONE_ID` (9121) – úspech a zlyhanie sa
  navzájom nahrádzajú; `NOTIF_ID` (9120) je oznámenie služby na popredí, to nepoužívaj.
- Volaj ju na konci `run()` AŽ PO `finish()` (inak ju `STOP_FOREGROUND_REMOVE` zmaže), keď
  `(state as? State.Failed)?.takeIf { !it.cancelled }` – teda pamäť, časový limit aj všeobecná chyba áno,
  zrušenie používateľom nie. Vetvu „skladanie sa nepodarilo spustiť" v `onStartCommand` (r. ~81–84) nechaj.
- Čistá funkcia `SphereStitchMessages.notifyOnFailure(failed: Boolean, cancelled: Boolean): Boolean` (alebo
  ekvivalent nad stavom) + JVM test: zlyhanie → áno, zrušenie → nie, úspech/beh/nečinnosť → nie.
- Over, čo sa stane s oznámením, keď je Sféra na obrazovke a ukazuje výsledok: správaj sa rovnako ako pri
  `notifyDone` (ak aktivita oznámenie o hotovej guli ruší, ruš aj toto; ak nie, nič nepridávaj).
- Ďalší pokus („Skúsiť znova" / „Zložiť rozrobenú") má staré oznámenie o zlyhaní zrušiť alebo nahradiť – over,
  že po úspešnom druhom pokuse neostane v lište „Skladanie zlyhalo" (rovnaké ID to rieši pri úspechu; pri
  spustení nového behu ho zruš, ak sa tak už nedeje).
- `SphereResume.showResultOnOpen` NEMEŇ (test `SphereResumeTest` je zámerný). Nový text netreba – použi
  existujúce `sphere_stitch_err_*` cez `failureText`.

## 3. Skúšobná kópia neponúka aktualizáciu (kopia-1)
`helpers/AppUpdater.kt` číta posledné vydanie na GitHube a ponúkne ho, keď má vyšší kód verzie. Vydávaný APK
má balík ostrej appky, takže „aktualizácia" zo skúšobnej kópie by nainštalovala novú verziu do OSTREJ appky
(a kópia by ju ponúkala každý deň znova). Odporuje to vete „ostrej appky sa nedotkne".
- `safety/TestCopy.kt`: `fun allowsSelfUpdate(packageId: String): Boolean = isLive(packageId)` s komentárom
  prečo + test v `TestCopyTest` (ostrá → true, `.debug` → false).
- `AppUpdater.checkForUpdate`: úplne na začiatku (pred `force`, pred čítaním nastavení, pred sieťou)
  `if (!TestCopy.allowsSelfUpdate(activity.packageName)) { onResult(null); return }`.
  `AppUpdater.downloadAndInstall`: rovnaká stráž ako druhá poistka (zavolaj `onError` na hlavnom vlákne a skonči,
  nič nesťahuj). Kópia sa teda na GitHub kvôli aktualizácii vôbec nepripája.
- `SettingsActivity`: v kópii riadky „Skontrolovať aktualizácie" (`settingsCheckUpdatesHolder`) a automatickú
  kontrolu (`settingsAutoUpdateCheckHolder`) NEUKAZUJ. Pozor na `filterSettings`/`setupSettingItems`: po
  vyhľadaní a vymazaní hľadania sa skryté riadky nesmú znova objaviť a pri hľadaní „aktualiz" sa v kópii nesmú
  nájsť – pozri, ako sú v `SettingsActivity` riešené iné podmienene skryté riadky, a urob to rovnako (ak taký
  vzor nie je, v kópii riadky z rozloženia odstráň). Ak by po skrytí ostal nadpis sekcie bez riadkov, skry aj
  ten. Verziu appky musí byť v kópii stále kde vidieť (ak ju ukazuje len súhrn skrytého riadku, nechaj
  v kópii riadok viditeľný, bez ťuknutia, so súhrnom „Verzia %s · skúšobná kópia sa neaktualizuje" – nový
  reťazec do `strings_skuska.xml`; rozhodni podľa toho, čo v Nastaveniach naozaj je, a napíš to do výsledku).
- `res/values/strings_skuska.xml`, `skuska_notice_message`: vetu „S iným telefónom sa táto kópia neprepája."
  nahraď vetou „S iným telefónom sa táto kópia neprepája a sama sa neaktualizuje." Inak text nemeň.
- Ostrá appka (`sk.havrila.galeria`, foss aj gplay) sa musí správať presne ako doteraz – over čítaním každej
  zmenenej cesty.

## 4. Dymové testy musia prejsť aj cesty ostrej appky (kopia-2)
Robolectric berie balík zo zlúčeného manifestu. Varianta `fossDebug` má `applicationIdSuffix = ".debug"`,
takže dymové testy (balík `org.fossify.gallery.ui`, `-Pui`) bežia ako SKÚŠOBNÁ KÓPIA: `PairingActivity` ukáže
len vysvetlenie a uvítanie sa nahradí upozornením. Ostré cesty párovania a uvítania tak od línie brana1
netestuje nič.
Vedúci overil: s prepínačom `-Pandroid.onlyEnableUnitTestForTheTestedBuildType=false` existuje úloha
`:app:testFossReleaseUnitTest` (AGP 9 inak vytvára unit testy len pre debug) a beh
`:app:testFossReleaseUnitTest -Pui -Pandroid.onlyEnableUnitTestForTheTestedBuildType=false --tests 'org.fossify.gallery.ui.*'`
na strome f034c5723 skončil 111 testov, 0 zlyhaní, `PairingActivity: SPUSTENÁ` (balík `sk.havrila.galeria`).
`build.gradle.kts` ani `gradle.properties` preto NEMEŇ a do `TestCopy` NEPRIDÁVAJ žiadny testovací prepínač
(alternatíva s `liveOverride` sa zamieta – menila by kód, ktorý ide do vydania).
- Nový test v balíku `ui`, napr. `ModeSmokeTest` (beží v oboch variantoch; každý test si cez
  `org.junit.Assume` vyberie svoj režim podľa `TestCopy.isLive(app.packageName)`):
  - vypíše riadok `REŽIM: ostrá appka (<balík>)` alebo `REŽIM: skúšobná kópia (<balík>)` (do výstupu testu,
    rovnakým spôsobom, akým `ActivityLaunchSmokeTest` vypisuje „DYM …"), aby bolo z výsledkov vidno, čo bežalo;
  - ostrá appka: `PairingActivity` ukáže párovanie (viditeľný je obsah párovania, vysvetlenie kópie
    `skuska_family_message` NIE) a nespadne ani na pozadí (`SmokeEnv.assertNoBackgroundCrash`);
  - skúšobná kópia: `PairingActivity` ukáže vysvetlenie `skuska_family_message` a rodinný server sa nespustí
    (over tak, ako to kód dovoľuje – napr. `FamilyNet.allowed(app) == false` a žiadne vlákno servera);
  - ostrá appka: pri prvom spustení (`intro_shown = false`) hlavná obrazovka ukáže uvítanie;
  - skúšobná kópia: pri prvom spustení ukáže upozornenie „Skúšobná kópia" a uvítanie nie;
  - Nastavenia: v ostrej appke je riadok kontroly aktualizácií viditeľný, v kópii nie (bod 3).
  Použi existujúce pomôcky (`SmokeEnv`, `SmokeFixtures`, `LaunchTable`); nič z nich nerozbi – ostatné dymové
  testy musia prejsť v OBOCH režimoch bez zmeny počtu spustených obrazoviek (41 spustených, úvodná sa zavrie
  sama, úprava fotky preskočená).
- `docs/testy/poistka.md`: doplň, že `fossDebug` overuje skúšobnú kópiu a `fossRelease` ostrú appku, oba
  príkazy (druhý s prepínačom vyššie), prečo prepínač (AGP 9), a v časti o bráne vedúceho nový krok `ui-ostra`
  (skript brány je mimo repozitára, upraví ho vedúci). Snímky (`-Psnimky`) sa dajú rovnako robiť na
  `fossRelease` – doplň príkaz, nič viac.

## Overenie (posledný a jediný krok línie)
Podľa SPOLOCNE.md cez `gw.sh` (na pozadí, čakaj na výsledok; zámok je spoločný s inými líniami):
1. `:app:compileFossDebugKotlin :app:testFossDebugUnitTest :app:detekt :app:lintFossDebug` → exit=0;
2. zvlášť `:app:testFossDebugUnitTest -Pui --tests 'org.fossify.gallery.ui.*'` → 0 zlyhaní (režim kópie);
3. zvlášť `:app:testFossReleaseUnitTest -Pui -Pandroid.onlyEnableUnitTestForTheTestedBuildType=false --tests 'org.fossify.gallery.ui.*'`
   → 0 zlyhaní (režim ostrej appky); výsledky sú v `app/build/test-results/testFossReleaseUnitTest/`;
4. `git status --short app/schemas` prázdny.
Do výsledku napíš počty testov z oboch dymových behov a riadok „REŽIM: …" z každého.

## Hranice
Meň len: `sphere/SphereCaptureActivity.kt`, `sphere/SphereStitchService.kt`, `sphere/SphereStitchMessages.kt`
(alebo nový malý súbor v `sphere/` pre čisté funkcie), `safety/TestCopy.kt`, `helpers/AppUpdater.kt`,
`activities/SettingsActivity.kt` (len riadky aktualizácií a ich skrývanie), `res/values/strings_skuska.xml`,
testy v `app/src/test/`, `docs/testy/poistka.md`. `MainActivity.checkForAppUpdate` meniť netreba (stráž je
v `AppUpdater`).
NEMEŇ: `app/spherecore`, `family/*` (okrem čítania), `services/*`, `clip/*`, `values-sk/`, `build.gradle.kts`,
`gradle.properties`, `app/schemas`, `changelog.html`, `detekt-baseline.xml`, `lint-baseline.xml`, `.github`.
Žiadna nová knižnica, žiadna zmena Room entít, nič trvalo na pozadí. Texty: slovenčina, tykanie, slovník
projektu, úvodzovky „…".

Do `changelog` vo výsledku daj vety pre používateľa (tykanie, bez technických slov), napr.: „Keď sa guľa na
pozadí nepodarí zložiť, príde o tom oznámenie." / „Počas ukladania prvého záberu sa už nedá prepnúť objektív ani
hustota bodov." / „Skúšobná kópia neponúka aktualizácie." Do `not_verified` uveď všetko, čo sa bez telefónu
overiť nedá (oznámenie o zlyhaní na Androide 16 / HyperOS, správanie čipov pri skutočnej spúšti).
