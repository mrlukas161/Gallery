# Spoločné pravidlá línie H2 (SigLIP 2 namiesto CLIP B/32)

## Projekt
Android appka „Galéria+" – repo /home/user/gallery (GitHub mrlukas161/Gallery, Kotlin, fork Fossify Gallery).
Hľadanie podľa predmetu dnes používa CLIP ViT-B/32. Línia H2 ho nahradí modelom SigLIP 2 B/16 (224 px, vektor 768).
Tri súbory modelu (spolu 284 632 839 B) sa sťahujú mimo APK do `filesDir/clip2/`.

- **Jadro (H2-1 … H2-7)** vzniká na vetve `h2-siglip2` z `origin/rel-0.69`. Je **vypnuté**:
  `SearchModelSpec.ENABLED = false`. Pri vypnutom jadre sa appka správa presne ako 0.68 (aj po každom kroku).
- **Beh A** = H2-1 čisté jadro, H2-2 enkodér a samokontrola, H2-3 sťahovanie, H2-4 nový index a stav prechodu.
  **Beh B** = H2-5 úloha prepočtu, H2-6 hľadanie a upratanie, H2-7 rodina.
- **UI (H2-8)** príde až po vydaní 0.69.0. Všetko, čo potrebuje obrazovky, menu, texty v existujúcich súboroch alebo
  `IndexStartFlow`, patrí do H2-8. **H2-0** (hosting súborov, `LICENSE`/`NOTICE`) čaká na súhlas Lukáša (R1, R2).
- **R32 (záväzné pre H2-8, nie pre jadro).** V jadre „Spracovať všetko" (`TASK_ALL`) v stave NONE a v NEW bez súborov
  nový model nesťahuje a nehlási chybu. Ponuku stiahnutia (dialóg ako dnes pre starý model, na mobilných dátach
  s voľbou „Spustiť bez hľadania predmetov") doplní až H2-8 v `IndexStartFlow`. Jadro to nesmie riešiť samo.
- Používateľ Lukáš: Xiaomi 15 (HyperOS 3, Android 16), manželka POCO F8. Telefón ani emulátor tu nie je.

Skratky v zadaniach línie:
- `S/` = `<scratchpad>/`
- `H/` = `S/h2-files/` (modely, zlaté dáta, skripty, doklady overenia – len na čítanie)
- `K/` = `app/src/main/kotlin/org/fossify/gallery/`, `T/` = `app/src/test/kotlin/org/fossify/gallery/`
- `TR/` = `app/src/test/resources/`, `A/` = `app/src/main/assets/`
- `WT` = pracovná kópia línie `S/wt69/h2` (nižšie)

## Záväzné podklady (pri rozpore platí skorší)
1. `S/diag/siglip2/rozhodnutia-veduceho.md` – rozhodnutia vedúceho R1–R32 a N1–N15 (k nálezom oponenta).
2. `S/zadaniaH2/navrh-v2.md` – zjednotený záväzný návrh. Kap. A je **zmluva mien**: mená súborov, tried, funkcií
   a konštánt ber z nej PRESNE. Kap. 0.2 hovorí, kde staršie podklady nesedia s kódom.
3. `S/diag/siglip2/oponent/sprava.md` – nálezy N1–N15 (dôvody rozhodnutí).
4. `H/README.md` a `H/golden/README.md` – formáty súborov (`SGTK`, `SGSC`, zlatá sada), čo je overené a ako.
5. Starší `S/diag/siglip2/navrh.md` a prieskumy (`architekt/`, `runtime/`, `tokenizer/`, `hosting/`) len na pozadie.

Kód hľadaj podľa SÚBORU a FUNKCIE. Čísla riadkov v podkladoch sú zo stromu `fc9e04859` (rel-0.69) a sú len pomôcka.
Ak zadanie a kód nesedia, nevymýšľaj náhradné API. Urob, čo sa dá, a rozpor napíš do výsledku.

## Železné pravidlá (porušenie = práca sa nezlúči)
1. **Nenahraditeľné dáta.** people.db, faces.db, extras.db a family.db (pomenované tváre) sa nemenia: žiadna zmena
   Room entít ani verzie žiadnej existujúcej databázy. V `app/schemas` smie pribudnúť LEN nový priečinok
   `org.fossify.gallery.clip2.SearchIndexDatabase/` so súborom `1.json` (vzniká v H2-2, lebo do `search.db/meta`
   zapisuje už `LoadGuard`; H2-4 ju overí a doplní). Existujúce priečinky ostanú bajtovo
   rovnaké. Kontrola (oba výstupy musia byť prázdne):
   ```sh
   git -C WT status --short app/schemas | grep -v 'app/schemas/org.fossify.gallery.clip2.SearchIndexDatabase/'
   git -C WT diff --name-status origin/rel-0.69 -- app/schemas \
     | grep -v -E '^A\s+app/schemas/org\.fossify\.gallery\.clip2\.SearchIndexDatabase/1\.json$'
   ```
2. **Vypnuté = 0.68.** Pri `SearchModelSpec.ENABLED = false` sa nič nové nespustí, nič nevytvorí na disku a nič
   nestiahne. Starý CLIP B/32 (`K/clip/*`) sa správa ako dnes. Nový kód sa smie volať z existujúceho len tam,
   kde to zadanie kroku výslovne hovorí, a vždy za podmienkou `ENABLED`.
3. **Zakázané súbory jadra.** Paralelne bežia línie 0.69 (štyri karty). Jadro sa NESMIE dotknúť:
   - `K/activities/*`, `K/adapters/DirectoryAdapter*`, `app/src/main/res/layout/`, `app/src/main/res/menu/`,
   - existujúcich `strings*.xml` (vo všetkých `values*/`, aj `app/src/debug/`),
   - `K/helpers/IndexStartFlow*`, `K/helpers/DeletePolicy*` (na rel-0.69 ešte nie sú, pridajú ich línie 0.69),
   - `T/ui/*` (dymové testy, `FunctionMap.kt`, `NavigationMap.kt`) a `T/conventions/FunctionMapStaticTest.kt`,
     `T/conventions/NavigationMapStaticTest.kt`.
   Čo z toho potrebuje UI, patrí do H2-8. Ďalšie súbory, ktoré menia línie 0.69 (napr. `K/services/IndexingService.kt`,
   `K/helpers/Config.kt`, `K/extensions/Context.kt`, `T/texty/SlovakTextsTest.kt`), meň len vtedy, keď to zadanie
   kroku výslovne žiada, a čo najmenším zásahom (konflikt pri zlúčení sa čaká). Kontrola na konci každého kroku:
   ```sh
   cd WT && git diff --name-status origin/rel-0.69 -- app/src/main/kotlin/org/fossify/gallery/activities \
     'app/src/main/kotlin/org/fossify/gallery/adapters/DirectoryAdapter*' app/src/main/res/layout app/src/main/res/menu \
     'app/src/main/kotlin/org/fossify/gallery/helpers/IndexStartFlow*' \
     'app/src/main/kotlin/org/fossify/gallery/helpers/DeletePolicy*' app/src/test/kotlin/org/fossify/gallery/ui \
     'app/src/test/kotlin/org/fossify/gallery/conventions/*MapStaticTest.kt' 'app/src/*/res/values*/strings*.xml' \
     | grep -v -E '^A\s+app/src/main/res/values/strings_h2\.xml$'
   ```
   Výstup musí byť prázdny.
4. **Texty.** Nové texty jadra idú LEN do `app/src/main/res/values/strings_h2.xml` (slovensky, tykanie, úvodzovky
   „…"), presne podľa tabuľky navrh-v2 A.15. Existujúce `strings*.xml` sa nemenia. Texty musia prejsť
   `T/texty/SlovakTextsTest`.
5. **Súbory modelu sa nikdy necommitnú.** Do gitu nesmie ísť: `*.onnx`, `tokenizer.sgtk`, `*.sgtk`, `*.sgtk.xz`,
   `siglip2_tok_*.bin`, `*.npz`, venv, výstupy meraní, `H/overenie/*`, `LICENSE`/`NOTICE` váh pred H2-0.
   Smie: `A/clip2/selfcheck.bin` a dva JPEG, `TR/clip2/**`, `tools/siglip2/**` (navrh-v2 G.1). Pravidlá `.gitignore`
   pridá H2-1. Nikdy nepridávaj vzor `*.bin` (`selfcheck.bin` sa commituje). Kontrola pred každým commitom:
   ```sh
   git -C WT ls-files | grep -E '\.(onnx|sgtk|npz)$|siglip2_tok_|\.sgtk\.xz$'   # musí byť prázdne
   ```
6. **Žiadne cesty do scratchpadu v repozitári.** Kód, testy aj skripty berú cesty z premenných prostredia alebo
   argumentov. Kontrola: `git -C WT grep -n 'scratchpad\|/tmp/claude' -- app tools` je prázdne.
7. **Knižnice.** Žiadna nová knižnica do appky. `onnxruntime-android:1.20.0` ostáva v rovnakej verzii. Jediná nová
   závislosť línie je testová (nižšie, N10).
8. **NEMEŇ:** `gradle.properties` (verzia), `app/src/main/assets/changelog.html`, `app/detekt-baseline.xml`,
   `lint-baseline.xml`, `.github/`. Detekt musí prejsť úpravou kódu (riadok ≤ 120 znakov, krátke funkcie, žiadne
   magické čísla mimo konštánt). `@Suppress("…")` je prípustné len s komentárom „prečo" na tom istom mieste
   (vzor v kóde: `@Suppress("TooGenericExceptionCaught") // dôvod`), napr. na hranici natívneho ORT alebo pri čítaní
   binárneho formátu. `isMinifyEnabled` / `isShrinkResources` ostávajú false.
9. **Unit testy nemajú `isReturnDefaultValues`.** Každé volanie `android.*` (aj `android.os.Process.myPid()`,
   `SystemClock`, `Log`) v čistom JUnit teste vyhodí výnimku. Logiku oddeľ do funkcií nad `File`, `ByteArray`,
   `IntArray` a lambdami. Robolectric pre SDK 36 chce JDK 21, CI má JDK 17. Dymové testy sú v `T/ui/` a bežia len
   s `-Pui`. Mimo `T/ui/` použi Robolectric LEN tam, kde ho zadanie kroku výslovne žiada (navrh-v2 F.4, F.6, F.7:
   Room v pamäti, `clip.db` v NEW a NONE, `writeClip`). Taký test začína `assumeTrue(Runtime.version().feature() >= 21)`
   (v CI sa preskočí) a v kontajneri s JDK 21 sa preskočiť NESMIE (over v XML výsledku). Bez `-Pui` nie sú v teste
   zdroje appky (`isIncludeAndroidResources = false`); test ich nesmie potrebovať. Že Robolectric mimo `T/ui/`
   v tomto zostavení beží, je zatiaľ **neoverené** – prvý krok, ktorý ho použije (H2-4), to overí a zapíše.

## Git
- Pracuješ VÝHRADNE v pracovnej kópii `WT` = `S/wt69/h2` na vetve `h2-siglip2`. Prvý krok línie ju vytvorí:
  ```sh
  git -C /home/user/gallery fetch origin rel-0.69
  git -C /home/user/gallery worktree add -b h2-siglip2 \
    <scratchpad>/wt69/h2 origin/rel-0.69
  ```
  Ak už existuje, použi ju (`git -C WT status` a `git -C WT log -1`). Ak vetva `h2-siglip2` už existuje na
  `origin`, pokračuj na nej a nevytváraj novú.
- V /home/user/gallery NIČ nemeň (žiadny checkout, commit, stash, reset). V iných `S/wt69/*` (napr. `rel`,
  `h2proto`) nič nemeň – len čítaj. Nepushuj do `main`, `rel-0.68` ani `rel-0.69`. Neotváraj PR.
- Commituj po logických celkoch, po slovensky. Správu ukonči riadkami atribúcie, ktoré máš vo svojich pokynoch
  (Co-Authored-By… a Claude-Session…); ak žiadne nemáš, použi
  `Claude-Session: https://claude.ai/code/session_01Thkrk83GD5qsdqS5eb2nne`. Žiadne iné označenie modelu v kóde ani
  v správach.
- Po každom overenom celku `git push -u origin h2-siglip2` (pri sieťovej chybe opakuj až 4× s odstupom 15 s).

## Prostredie a overovanie
- Linux kontajner, 4 jadrá, 15 GB RAM, bez emulátora a bez telefónu. Android SDK /opt/android-sdk.
  Miestne JDK 21. JDK 17 (ako CI) je v `/usr/lib/jvm/java-17-openjdk-amd64`.
- Gradle VÝHRADNE cez `S/tools/gw.sh <WT> <úlohy…>` (drží zámok – naraz stavia len jeden agent; beh môže čakať
  desiatky minút; posledný riadok je `gw.sh: exit=<kód> log=<súbor>`). Spúšťaj ho v nástroji Bash
  s `run_in_background: true` a potom čakaj BLOKUJÚCO jedným príkazom Bash:
  `until grep -q 'gw.sh: exit=' <súbor výstupu>; do sleep 15; done; tail -30 <súbor výstupu>` (ak príkaz vyprší,
  zopakuj ho). NEPOUŽÍVAJ nástroj Monitor a NIKDY nenapíš správu bez volania nástroja, kým nie je všetko overené,
  commitnuté a pushnuté – správa bez nástroja ukončí tvoju prácu. Ten istý beh nespúšťaj druhý raz, kým prvý čaká.
- Úlohy majú meno s variantom `Foss`: `:app:compileFossDebugKotlin`, `:app:testFossDebugUnitTest`, `:app:detekt`,
  `:app:lintFossDebug`. (Navrh-v2 kap. F píše `compileDebugKotlin` / `testDebugUnitTest` – také úlohy tu nie sú.)
  Počas práce spájaj kompiláciu a cielené testy do jedného volania, napr.
  `:app:compileFossDebugKotlin :app:testFossDebugUnitTest --tests 'org.fossify.gallery.clip2.*'`.
- JDK 17 (ako CI): `S/tools/ci17.sh <WT> :app:testFossDebugUnitTest --tests 'org.fossify.gallery.clip2.*'`
  (volá `gw.sh` s JDK 17; rovnaký spôsob spúšťania a čakania).

### Súbory modelu pre testy (R29, N9a)
Testy nad skutočnými súbormi čítajú tri premenné prostredia, vždy cez jedného pomocníka `T/clip2/H2Files.kt` (H2-1):

| premenná | význam |
|---|---|
| `SIGLIP2_MODEL_DIR` | priečinok so súbormi `visual.onnx` a `textual.onnx` |
| `SIGLIP2_TOK_DIR` | priečinok so súborom `tokenizer.sgtk` |
| `SIGLIP2_REQUIRE` | `1` = chýbajúci súbor je chyba, nie preskočenie |

- Bez `SIGLIP2_REQUIRE=1` sa test pri chýbajúcom súbore preskočí (`assumeTrue`). Takto bežia vydanie, CI a cudzí stroj.
- Súbor, ktorý existuje, ale má zlú veľkosť alebo SHA-256 (podľa `SearchModelSpec`), test zhodí VŽDY.
- Pre túto prácu oba priečinky ukazujú na `H/models`. Premenné daj pred `gw.sh` (zdedí ich Gradle aj testy):
  ```sh
  SIGLIP2_REQUIRE=1 SIGLIP2_MODEL_DIR=S/h2-files/models SIGLIP2_TOK_DIR=S/h2-files/models S/tools/gw.sh WT …
  ```
  (`S/` rozpíš na plnú cestu.) Súbory v `H/models` nemeň, nekopíruj do `WT` a nič do `H/` nezapisuj.
- Všetky tri premenné sú vstupmi testovacej úlohy (`providers.environmentVariable`, H2-1). Beh bez premenných a hneď
  po ňom beh s premennými preto nesmie byť „UP-TO-DATE".

### Brána „preskočené = 0" (N9a)
Testy nad skutočnými súbormi (tokenizér, enkodér, časti modelu) a Robolectric test novej databázy sa v bráne NESMÚ
preskočiť. Po behu testov s premennými spusti z koreňa `WT`:
```sh
python3 -I - <<'EOF'
import sys, xml.etree.ElementTree as E
d = 'app/build/test-results/testFossDebugUnitTest'; bad = 0
for c in ['SiglipTokenizerTest', 'SiglipEncoderIntegrationTest', 'SearchModelsTest', 'SearchIndexRoomTest']:
    t = E.parse(f'{d}/TEST-org.fossify.gallery.clip2.{c}.xml').getroot()
    a = {k: int(t.get(k)) for k in ('tests', 'skipped', 'failures', 'errors')}
    print(c, a); bad |= a['tests'] == 0 or a['skipped'] > 0 or a['failures'] > 0 or a['errors'] > 0
sys.exit(bad)
EOF
```
Exit musí byť 0. Chýbajúci XML súbor je tiež chyba. Triedy pribúdajú postupne: `SiglipTokenizerTest` (H2-1),
`SiglipEncoderIntegrationTest` (H2-2), `SearchModelsTest` (H2-3), `SearchIndexRoomTest` (H2-4). Zo zoznamu vynechaj
len mená tried, ktoré v strome ešte nie sú. V testoch týchto tried preto nesmie byť `@Ignore` ani `assume…` mimo
`H2Files`. Jediná výnimka je `assumeTrue(Runtime.version().feature() >= 21)` v `SearchIndexRoomTest` (pravidlo 9).

### Nová testová závislosť (N10, H2-2)
- Do `app/build.gradle.kts` pribudne JEDINÝ riadok `testImplementation("com.microsoft.onnxruntime:onnxruntime:1.20.0")`
  (desktopový ORT – natívna knižnica pre Linux x64 v JAR). Je to len testová závislosť, do APK nejde.
  `implementation("com.microsoft.onnxruntime:onnxruntime-android:1.20.0")` sa nemení.
- Triedy `ai.onnxruntime.*` sú potom v testovom classpath dvakrát (AAR aj JAR, ten istý zdrojový commit 1.20.0).
  `H/` to overil len samostatným `java` s `classes.jar` z AAR prvým na classpath (`H/tools/jvm/SelfCheckJvm.java`,
  výpis `H/overenie/jvm_selfcheck.txt`). V Gradle je to **neoverené**.
- Ak test v Gradle zlyhá na načítaní ORT (`UnsatisfiedLinkError`, `NoClassDefFoundError`, `OrtException` pri
  `OrtEnvironment.getEnvironment()`): najviac dva pokusy o nápravu v `build.gradle.kts` (len v bloku testov, napr.
  poradie classpath, `systemProperty` s cestou k natívnej knižnici). Ak ani to nepomôže, závislosť ODSTRÁŇ, test
  enkodéra presuň do skriptu mimo Gradle (vzor `SelfCheckJvm.java`; skript v `tools/siglip2/jvm/` berie cesty ako
  argumenty) a do výsledku napíš dôvod, chybový výpis a že brána „preskočené = 0" sa pre
  `SiglipEncoderIntegrationTest` nahrádza exit kódom skriptu. Je to rozhodnutie pre vedúceho, uveď ho v riziku.
  Nevypínaj test tichým preskočením.

### Brána na konci behu (posledný krok behu: H2-4 pre beh A, H2-7 pre beh B)
Raz, v tomto poradí, všetko exit=0:
1. S premennými (`SIGLIP2_REQUIRE=1` …): `:app:testFossDebugUnitTest :app:detekt :app:lintFossDebug`.
2. Kontrola „preskočené = 0" (python vyššie).
3. `:app:testFossDebugUnitTest -Pui --tests 'org.fossify.gallery.ui.*'` (režim skúšobnej kópie, balík
   `sk.havrila.galeria.debug`).
4. `:app:testFossReleaseUnitTest -Pui -Pandroid.onlyEnableUnitTestForTheTestedBuildType=false --tests 'org.fossify.gallery.ui.*'`
   (režim ostrej appky; úloha existuje len s týmto prepínačom – AGP 9; výsledky v
   `app/build/test-results/testFossReleaseUnitTest/`).
5. `S/tools/ci17.sh WT :app:testFossDebugUnitTest --tests 'org.fossify.gallery.clip2.*'` bez premenných (CI: testy
   nad súbormi sa preskočia, ostatné prejdú na JDK 17).
6. Kontroly zo železných pravidiel 1, 3, 5 a 6 (prázdne výstupy).
Do výsledku napíš počty testov (spolu, preskočené, zlyhané) z krokov 1, 3, 4 a 5.

Kroky, ktoré nie sú posledné v behu, spúšťajú len to, čo uvádza ich zadanie v časti „Overenie".

## Výsledok kroku
Vráť štruktúrovaný výsledok:
- vetva, posledný commit (plné SHA, pushnuté),
- čo je hotové (po bodoch zadania) a čo nie a prečo,
- odchýlky od zmluvy mien navrh-v2 kap. A (zoznam „zmluva → skutočnosť" a dôvod); nové `internal` mená mimo zmluvy,
- výsledky overenia (príkaz → exit, počty testov, `skipped` z brány),
- `not_verified` (čo sa bez telefónu overiť nedá – nevymýšľaj, že to funguje),
- riziká,
- pole `changelog`: vety pre používateľa po slovensky. Kým je jadro vypnuté, je zvyčajne PRÁZDNE.
