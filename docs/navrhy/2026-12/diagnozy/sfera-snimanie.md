# Sféra – snímanie a navádzanie: diagnóza (kľúč sfera-snimanie)

Vetva rel-0.68 (f5b23b4e3). V /home/user/gallery sa nič nemenilo. Merania: vlastná pracovná kópia
`…/scratchpad/diag/sfera-snimanie-wt`, test `LayoutDiagTest.kt` (kópia v tomto priečinku), výstupy
`layout_diag.txt` a `layout_diag2.txt`. Bytecode CameraX 1.6.2 (camera-camera2, camera-lifecycle) bol
pozretý cez javap (`cx/`).

Zorné polia objektívov Xiaomi 15 sú prepočítané z ekvivalentu 35 mm pre obraz 4:3 na výšku
(uhlopriečka 43,27 mm → 34,62 × 25,96 mm): 14 mm → 85,7° × 102,1°, 23 mm → 58,9° × 73,9°,
2× výrez (46 mm) → 31,5° × 41,2°, 60 mm → 24,4° × 32,2°. Pre 14 mm a 23 mm to sedí s hodnotami
v TargetLayoutTest.kt:373-374. Skutočné FOV na telefóne treba ešte overiť (pozri S8).

---

## 0. Zvuk pri vypnutom zvuku (bod d) – príčina je potvrdená

* `SphereCaptureActivity.feedback()` (r. 564-571) pri každom zábere, aj automatickom, vždy zavolá
  `MediaActionSound.play(SHUTTER_CLICK)` (r. 567-568). Nevolá ho cez `onCaptureStarted` (r. 543-548). Nikde v kóde sa nečíta
  `AudioManager.ringerMode` ani `MediaActionSound.mustPlayShutterSound()`. V celom app/src/main/kotlin nie je
  `ringerMode` ani `RINGER_MODE` (grep).
* `PcCameraActivity`: zvuk sa načíta v r. 217 a v `onShutter()` (r. 383-387) sa prehrá bez podmienky.
* Či ho systém stíši, záleží od výrobcu. `MediaActionSound` hrá cez „vynútený“ systémový stream
  (audibility enforced). Na čistom Androide v tichom režime zvyčajne stíchne, na HyperOS podľa Lukášovho
  hlásenia nestíchol (to je odhad mechanizmu; samotné správanie je potvrdené hlásením a kódom).
  API `MediaActionSound.mustPlayShutterSound()` existuje od API 33 (overené javapom v android-36/android.jar).
* Haptika: `performHapticFeedback(VIRTUAL_KEY)` (r. 566). Rešpektuje systémové nastavenie hmatovej
  odozvy, nepotrebuje povolenie VIBRATE (v manifeste ho appka nemá).

**Navrhované správanie (spoločný pomocník napr. `ShutterFeedback` pre Sféru aj PC kameru):**
```kotlin
fun soundAllowed(ctx: Context, userOn: Boolean): Boolean {
    if (Build.VERSION.SDK_INT >= 33 && MediaActionSound.mustPlayShutterSound()) return true // JP/KR
    val am = ctx.getSystemService(AudioManager::class.java)
    return userOn && am.ringerMode == AudioManager.RINGER_MODE_NORMAL
}
```
* V tichom režime alebo pri vibrovaní sa použije len haptika (`HapticFeedbackConstants.CONFIRM`
  od API 30, inak `VIRTUAL_KEY`), plus vizuálny záblesk alebo zelené zablikanie krúžku (PC kamera už bliká displejom, r. 388-392).
* Na lište Sféry pribudne ikona reproduktora (zapnutý / vypnutý, uložená v prefs `galeria_sfera`).
  Predvolené je „podľa telefónu“. Pre Sféru odporúčam namiesto zvuku uzávierky jemný „tik“
  (`MediaActionSound.FOCUS_COMPLETE`), lebo pri 30 až 50 automatických záberoch za sebou cvakanie uzávierky ruší.
* `MediaActionSound` treba načítať pri štarte kamery, nie až pri prvom zábere: dnes sa volá `load()` a hneď `play()` (r. 567),
  takže prvý zvuk môže vypadnúť.
* PC kamera: rovnaké pravidlo. Zvuk tam slúži ako signál, že PC práve fotí, a ten zostáva ako záblesk na displeji.

---

## 1. Body (ciele) – merania spustením TargetLayout

### Ako algoritmus hľadá rozloženie
`TargetLayout.generate` (TargetLayout.kt:44-52) → `search` (r. 137-199):
kandidáti = horizont + 1 až 4 rady nad aj pod ním + 2 póly, prekryv v rade 30 až 60 % (počet v rade
`ringCount`, r. 202-207), výška najvyššieho radu 30 až 78°. Vyberie sa rozloženie
**s NAJMENŠÍM počtom cieľov**, ktoré v strednom 92 % záberu pokryje ≥ 95,5 % smerov aspoň dvakrát (r. 164-180).
Limit je `MAX_TARGETS = 46` (r. 34). FOV sa oreže na 30…130° (r. 45-46).
Kritérium teda chce len to, aby bolo čo skladať, nie veľký prekryv. Výsledok je minimum.

### Dnešné výsledky (layout_diag.txt)
| objektív | FOV š×v | cieľov | rady (výška: počet) | prekryv vodorovne (plocha so susedom) | zvisle (plocha zdieľaná s vyšším radom) | pól | odhad času |
|---|---|---|---|---|---|---|---|
| UW 0,6× (14 mm) | 85,7×102,1 | **19** | 0°:7, ±45°:5, póly 2 | horizont 39 %, ±45° 37 % (na strednej čiare 40 % / 31,7 %) | 54 % | pól ↔ rad 48 % | ~1,0 min |
| 1× (23 mm) | 58,9×73,9 | **33** | 0°:13, ±54°:9, póly 2 | 51 % / 56 % | **29 %** | 46 % | ~1,4 min |
| 2× výrez (46 mm) | 31,5×41,2 | 60 (nad limitom 46 → núdzová vetva) | 0°:18, ±39°:14, ±78°:6 | 36-37 % | **5,6 %** | 70 % | ~2,3 min |
| tele 2,6× (60 mm) | 24,4×32,2 | 51 (FOV orezané na 30°) | 0°:21, ±50°:14 | 29-32 % | **0 %** | 0 % | **3886 nepokrytých smerov** |

* Pre UW aj 1× nezostali diery a dvojité pokrytie je 99,5 % / 97 %. Pre 2× zostalo 72 nepokrytých smerov
  (v 92 % strede) a dvojité pokrytie len 44 %. Tele by bol úplne rozbitý.
* Rýchlosť generovania je 6 až 56 ms na PC (TargetLayoutSpeedTest prešiel: 33/19/46/28/40).
* Čas je odhad modelu: mierenie 35 °/s po najkratšej ďalšej ceste, k tomu na každý záber 0,6 s ustálenie, 0,4 s držanie
  (HOLD_MS, CaptureGuide.kt:196) a 0,7 s záber (MAXIMIZE_QUALITY, odhad).
* Existujúci test `TargetLayoutTest` meria „minPrekryv“ ako podiel záberu pokrytý AKÝMKOĽVEK iným záberom
  (r. 415-428). Vychádza ~0,99-1,0, takže o prekryve so susedom nič nehovorí.

### Prečo je bodov menej než pri Google Photo Sphere
1. **Predvolený je ultraširoký**: ak kamera dovolí zoom < 0,95, `onZoomReady` nastaví
   `wideChosen = hasWide` a `applyLens(hasWide)` (SphereCaptureActivity.kt:452-457). Ultraširoký dá len 19 bodov:
   horizont 7, rady ±45° po 5 a 2 póly. Google snímal hlavným objektívom (1×), takže mal viac bodov. Presný počet
   bodov u Google je odhad, neoverené: rad na horizonte, rady nad a pod ním a póly, spolu desiatky.
2. **Hľadá sa minimum** pri dvojitom pokrytí (pozri vyššie), nie pevný prekryv okolo 50 %.
3. Pri 1× sú len 3 rady (0°, ±54°) a medzi horizontom a radom ±54° sa zdieľa len **29 %** plochy.

### Návrh: pevné rady a voľba hustoty (merané, layout_diag.txt a layout_diag2.txt)
| objektív | Rýchla | Štandard | Detailná |
|---|---|---|---|
| UW 0,6× | 19 (dnes), ~1,0 min | **27** (prekryv š 50 %, rady ±40°; vodorovne 49-54 %, zvisle 59 %, pól 46 %), ~1,3 min | **39** (±30°, ±60°; vodorovne 49-57 %, zvisle 65-67 %, pól 61 %), ~1,7 min |
| 1× | 33 (dnes), ~1,4 min | **35** (š 50 %, ±45°; vodorovne 51-54 %, zvisle 40 %), ~1,5 min | **53** (š 50 %, ±30°, ±60°; vodorovne 50-57 %, zvisle 57-58 %, pól 55 %), ~2,2 min |
| 2× | 108 (40 %, ±21/42/63°), ~4 min | 125, ~4,5 min | 197, ~6,8 min |
| tele 2,6× | 169, ~6 min | 198, ~6,8 min | 295, ~9,8 min |
| 2× len pás −40…+40° | 56 záberov, ~2,2 min | | |
| tele len pás | 73 záberov, ~2,6 min | | |

Odporúčanie: **predvolene 1× Štandard (35) alebo 1× Detailná (53)**. Ultraširoký ponechať ako „Rýchla guľa“.
Pre 2× a tele ponúknuť len pás okolo horizontu alebo výslovné varovanie „~110 záberov, 4-5 min“.

Čo to dá skladaču:
* pri prekryve ≥ 50 % je spoločná plocha dvoch záberov približne o 30 % väčšia než pri 37-39 %, takže je viac zhôd SIFT a menej chybne nájdených polôh;
* šev pri 50 % prekryve leží v ~25 % šírky od okraja, nie v 16 %, takže je bližšie k stredu záberu;
* pri ultraširokom je natiahnutie pixelov (1/cos²) na okraji záberu 1,86× vodorovne a 2,5× zvisle; šev pri strede
  záberu toto skreslenie a nepresnosť ohniska alebo skreslenia objektívu v skladači (pinhole bez k1,
  PanoStitcherImpl.kt:137-138, 233) do výsledku prenáša menej;
* zvislý prekryv pri 1× stúpne z 29 % na 40 % (Štandard) alebo 57 % (Detailná). To je dnes najslabšie miesto 1×.

Implementácia: `TargetLayout.build(h, v, overlapH, rings, topPitch)` už existuje (r. 55-73), takže hustota
môže byť pevná tabuľka parametrov namiesto `search`. Treba zrušiť orez 30° (r. 45-46) a limit
`MAX_TARGETS` (r. 34) pre zvolenú hustotu. Test treba prepísať na meranie prekryvu so susedom.

---

## 2. Objektívy

### Ako to funguje dnes
* `bindCamera` volá vždy `CameraSelector.DEFAULT_BACK_CAMERA` (SphereCaptureActivity.kt:414).
* `onZoomReady` (r. 448-464): ak `minZoomRatio < 0,95`, zobrazia sa čipy „Široký“ a „Hlavný“, inak sa
  **oba čipy skryjú** (r. 452-454) a sníma sa len hlavným objektívom. Objektív sa mení len zoomom (r. 494-500),
  `setZoomRatio(minZoom)` pre široký, 1,0 pre hlavný. Tele ani 2× nie sú.
* FOV: `readBaseFov` (r. 467-492) berie `LENS_INFO_AVAILABLE_FOCAL_LENGTHS.firstOrNull()` a
  `SENSOR_INFO_PHYSICAL_SIZE` × (aktívna oblasť / pixel array), oreže na 4:3 (`LensFov.fromSensor`,
  SphereProjection.kt:42-51). Ultraširoký sa počíta ako `tan(pol)/zoom` (`withZoom`, r. 54-58). To je v súlade
  s definíciou CONTROL_ZOOM_RATIO. Skladač ohnisko doladí (PoseRefiner FOCAL_SIGMA 8 %).
* Voľba objektívu sa nepamätá: pri každej novej relácii platí znova `wideChosen = hasWide`.

### Xiaomi 15 / HyperOS
* Ak logická zadná kamera nedovolí zoom < 1, vidno len hlavný objektív a čipy chýbajú. Ak ho dovolí,
  predvolený je ultraširoký, teda 19 bodov. Ktorý prípad nastal u Lukáša, sa z kódu nedá zistiť. Hlásenie
  „málo bodov“ a „chcelo by to aj hlavnú“ ukazuje skôr na druhý prípad (odhad).
* Xiaomi niektoré fyzické kamery pred appkami tretích strán skrýva (zoznam povolených balíkov), takže tele môže
  byť dostupný len cez zoom logickej kamery alebo vôbec. **Neoverené, treba diagnostický výpis (S8).**
* `firstOrNull()` ohniska na logickej multikamere: pole môže mať viac hodnôt, prvá nemusí patriť
  1× (odhad). Je to riziko chybného základného FOV.

### Ako to v CameraX 1.6.2 spraviť spoľahlivo (API overené javapom)
* `ProcessCameraProvider.availableCameraInfos.filter { it.lensFacing == BACK }`. Pri každej:
  `CameraInfo.getIntrinsicZoomRatio()` (pomer FOV voči predvolenej zadnej kamere, napr. 0,6 / 1 / 2,6),
  `getPhysicalCameraInfos()`, `Camera2CameraInfo.from(info).cameraId`, `getCameraCharacteristic(…)`.
* Pre fyzické kamery logickej multikamery: `LOGICAL_MULTI_CAMERA_PHYSICAL_IDS` a
  `CameraManager.getCameraCharacteristics(physId)` dajú ich ohnisko a veľkosť snímača.
* Výber konkrétnej kamery: `CameraSelector.Builder().addCameraFilter { l -> l.filter { Camera2CameraInfo.from(it).cameraId == id } }`.
  `Camera2Interop.Extender.setPhysicalCameraId()` existuje, ale Xiaomi ho pre JPEG nemusí podporovať (overiť).
* Tele na logickej kamere: `setZoomRatio(2,6…3)`. Fyzický tele sa zapne podľa výrobcu, v šere môže
  ostať výrez hlavného. FOV je však vždy `tan(pol₁ₓ)/zoom`, mení sa len kvalita.
* „Priblížené“ bez tele: `setZoomRatio(2,0)` na hlavnom (Xiaomi 50 Mpx často robí výrez na snímači).
* **Skutočné FOV každého záberu:** cez `Camera2Interop.Extender.setSessionCaptureCallback` na ImageCapture alebo Preview čítať
  `CaptureResult.LENS_FOCAL_LENGTH` (ohnisko práve použitého fyzického objektívu), `CONTROL_ZOOM_RATIO`,
  `SCALER_CROP_REGION`, `LENS_DISTORTION` a `DISTORTION_CORRECTION_MODE`, a uložiť ich do session.json.
  K tomu treba počítať s aktívnou oblasťou oproti výrezu 4:3 (už sa robí), so zoomom, s EIS (pri ImageCapture zvyčajne vypnutá,
  náhľad môže mať výrez, odhad) a s korekciou skreslenia ultraširokého: nastaviť `DISTORTION_CORRECTION_MODE_HIGH_QUALITY`, ak je
  v `DISTORTION_CORRECTION_AVAILABLE_MODES`, inak skladač dostane neopravené okraje.

### UI výberu
Rad čipov `0,6×  1×  2×  3×` (popisok podľa `intrinsicZoomRatio` alebo rozsahu zoomu). Zobraziť len tie, ktoré telefón naozaj má:
0,6× ak minZoom < 0,95 alebo existuje zadná kamera s intrinsic < 0,95; 1× vždy; 2× vždy (tele alebo výrez);
3× (2,6×) ak je zoom ≥ 2,5 a existuje fyzická kamera s ohniskom ≥ 2× hlavného. Pod čipmi ukázať „35 bodov · ~2 min“.
Záložné správanie: keď kamera nastavenie zoomu odmietne (future zlyhá), vrátiť sa na 1× a ukázať Toast. Voľbu si zapamätať v prefs.
Predvolene 1×.

---

## 3. „Roztiahnuté“ už pri snímaní?

* `SphereGuideView.drawThumbs` (r. 157-193) premieta 4 rohy nasnímaného záberu cez `SphereProjection.project`
  (dierková kamera s FOV aktuálneho objektívu, SphereProjection.kt:13-25) a kreslí bitmapu cez
  `Matrix.setPolyToPoly` (homografia). Pri čistom otáčaní je to presná perspektíva, sama osebe neskresľuje.
* Skresliť môže:
  1. **chybné FOV** (firstOrNull ohniska, zoom resetnutý po pozadí, B2): miniatúry aj body sú potom
     zväčšené alebo zmenšené voči živému obrazu;
  2. výrez náhľadu (EIS alebo iný pomer strán) oproti FOV zo snímača. Náhľad je FIT_CENTER 4:3 (r. 391-397) a obdĺžnik
     sa berie z rozlíšenia náhľadu (r. 440-446), ale prípadný výrez EIS sa neráta (odhad);
  3. ultraširoký objektív: okraje živého obrazu sú prirodzene natiahnuté (1,86×/2,5×, pozri 1.). Bez korekcie skreslenia
     v ISP sa miniatúra na okrajoch nekryje so živým obrazom;
  4. miniatúra sa nezobrazí celá, ak je jej jediný roh za kamerou (r. 176-179). Pri póloch preto zábery „miznú“.
* Obrazovka snímania ukazuje len to, čo vidí kamera (overlay má FOV objektívu). Google ukazoval
  **širší virtuálny pohľad**: živý obraz ako okno v strede a okolo neho na guli „nalepené“ hotové zábery
  v správnej perspektíve a bodky v priestore (popis Google je odhad z pamäti, neoverené).
* Zmena: virtuálna kamera s FOV ≈ 1,5-1,8× objektívu (zmenšený živý obraz ako okno so žltým rámom), zábery
  kresliť plne nepriehľadné okolo a polopriehľadné v okne. Pri rohoch za kamerou orezať polygón (rozdeliť
  záber na 4×4 dlaždice a kresliť len tie viditeľné) namiesto skrytia. Netreba GL, stačí Canvas + drawBitmapMesh.
* Roztiahnutie v hotovej guli patrí skladaču a prehliadaču (iná časť diagnózy). Snímanie k nemu prispieva
  ultraširokým objektívom, malým prekryvom a švami blízko okrajov (pozri 1.).

---

## 4. Kvalita vstupu

* **Formát:** `ImageCapture` JPEG, `CAPTURE_MODE_MAXIMIZE_QUALITY`, kvalita 95, cieľ 4000×3000 („najbližšie nižšie,
  potom vyššie“), pomer 4:3 (r. 399-411). ImageAnalysis sa nepoužíva. Na disku približne 4-6 MB na záber (odhad), pri 35 záberoch
  ~150-200 MB v `Android/data/…/files/sfera/<id>/` (SphereStore.kt:19-23). Do pamäte sa ukladajú len miniatúry 256 px
  (r. 691-710), ~200 KB na záber, pri 53 záberoch ~10 MB. To je v poriadku.
* **Expozícia a biela:** prepínač „Zamknúť expozíciu“ je predvolene zapnutý (layout r. 118-123). AE a AWB lock cez
  `Camera2CameraControl.setCaptureRequestOptions` sa zapne až po uložení prvého záberu (r. 591, 644-671).
* **Ostrenie sa nezamyká:** každý záber znovu ostrí (MAXIMIZE_QUALITY), takže môže meniť ohnisko (focus breathing) aj
  ostrosť medzi zábermi. Návrh: po prvom zábere prečítať `LENS_FOCUS_DISTANCE` a nastaviť
  `CONTROL_AF_MODE_OFF` s touto vzdialenosťou, prípadne hyperfokálnu vzdialenosť.
* **Pokoj pred záberom:** `STILL_RAD_S = 0,15 rad/s` (8,6 °/s), držanie 400 ms, presnosť 3° (CaptureGuide.kt:193-196).
  Pri 1/30 s doma to znamená 0,29° rozmazania ≈ **15 px** pri 1× (3000 px / 58,9° = 51 px/°) a ~10 px pri UW.
  Návrh: prah podľa expozičného času z `CaptureResult.SENSOR_EXPOSURE_TIME`, max. ~1,5 px rozmazania, typicky 0,03-0,05 rad/s.
* **Kontrola pohybu je posunutá:** `onCaptureFinished` meria pohyb od `onCaptureStarted` až po `onImageSaved`
  (r. 543-551, 573-581; CaptureGuide.kt:156-161), teda aj počas kódovania JPEG a zápisu. Zvuk a haptika však zaznejú
  už pri štarte (r. 547). Používateľ sa potom pohne a záber sa zahodí s hláškou „Pohol si sa“ (B3).
* **Orientácia:** `GAME_ROTATION_VECTOR` (gyro + akcelerometer, bez kompasu), záloha `ROTATION_VECTOR`, rýchlosť
  z gyroskopu, `SENSOR_DELAY_GAME` (SphereOrientation.kt:34-121). Kompas sa používa len na azimut prvého záberu (`headingDeg`).
  Drift v azimute je počas 1-3 minút pár stupňov (odhad). Skladač polohy dolaďuje.
* **Relácia (SphereSession.kt:12-58):** zariadenie, objektív (zoom, h/vFOV, rozmery, zdroj FOV), senzor, azimut, zámok
  expozície, zábery (súbor, cieľ, čas, R_cw, pohyb) a `finished`. Chýba: cameraId, fyzické ohnisko z
  CaptureResult, expozičný čas a ISO, vzdialenosť ostrenia, skreslenie a hustota alebo rozloženie cieľov.

---

## 5. Priebeh

* Počty záberov a časy sú v tabuľkách v časti 1 (odhad času modelom).
* **Skončenie skôr:** „Hotovo“ funguje od 2 záberov (r. 294-306). Ak nie je celý horizont, ukáže sa dialóg „Guľa nie je celá“
  a „Zložiť aj tak“ potom spustí skladanie (`finishSession`, r. 778-784). Zloží sa to, čo je, a uloží sa
  session.json s `finished=true`.
* **Relácia sa zapisuje po každom zábere** (r. 596). Ak appku zabije systém, pri ďalšom otvorení `offerResume` (r. 348-373)
  ponúkne len „Zložiť rozrobenú“, „Zahodiť“ alebo „Začať novú“. **Pokračovať v snímaní sa nedá**: rám panorámy je
  v pamäti a GAME_ROTATION_VECTOR má po reštarte iný azimut. Pokračovať by šlo len s registráciou
  podľa obrazu.
* **Zavrieť (X alebo Späť)** pri rozrobenej guli ponúkne len „Zahodiť“ alebo „Pokračovať“ (r. 241-260). Chýba „Zložiť, čo mám“
  a „Nechať na neskôr“.
* **Späť o záber** (r. 276-292) vráti aj ručný záber. Po vrátení prvého záberu sa zmaže relácia aj rám. To je v poriadku.

---

## 6. Chyby a krehké miesta

| # | závažnosť | miesto | popis |
|---|---|---|---|
| B1 | P2 | SphereCaptureActivity.kt:564-571; PcCameraActivity.kt:217, 383-387 | zvuk ignoruje tichý režim (bod d) |
| B2 | P1 | SphereCaptureActivity.kt:88-90, 448-464 | po onStop CameraX zoom resetne (overené v bytecode: LifecycleCamera.onStop → detachUseCases → UseCaseManager.refreshAttachedUseCases(∅) → ZoomControl.reset → predvolený zoom). Pri návrate sa `onZoomReady` nezavolá (`zoomInit` ostáva true), takže pri UW ďalšie zábery idú cez 1×, kým relácia tvrdí 0,6×. Či zostane aj AE lock, neoverené. |
| B3 | P2 | CaptureGuide.kt:156-161; SphereCaptureActivity.kt:543-551, 573-581 | falošné „Pohol si sa“: pohyb sa meria až po uložení JPEG, kým spätná väzba zaznie pri štarte |
| B4 | P2 (latentné) | TargetLayout.kt:34, 45-46, 166, 182-198 | orez FOV na 30° a limit 46 cieľov: pri 2× 72 dier a zvislý prekryv 5,6 %, pri tele 3886 dier. Dnes sa to nedá vyvolať, ale pri pridaní objektívov to treba opraviť |
| B5 | P2 (odhad) | SphereCaptureActivity.kt:472 | `LENS_INFO_AVAILABLE_FOCAL_LENGTHS.firstOrNull()` na logickej multikamere nemusí byť 1× |
| B6 | P3 | SphereCaptureActivity.kt:419-424, 948-949 | `bindCamera` mimo try (opakovanie po 9 s, „Nová guľa“): výnimka z `bindToLifecycle` = pád |
| B7 | P3 | CaptureGuide.kt:195 | prah pokoja 8,6 °/s, pri 1/30 s ~15 px rozmazania |
| B8 | P3 | SphereGuideView.kt:176-179 | miniatúra zmizne celá, keď je jeden roh za kamerou |
| B9 | P3 | SphereCaptureActivity.kt:247, 297, 319, 355, 964, 977 | dialógy `AlertDialog.Builder(… Theme_DeviceDefault…)` namiesto `getAlertDialogBuilder` + `setupDialogStuff` (pravidlo projektu) |
| B10 | P3 | TargetLayoutTest.kt:415-432 | „minPrekryv“ meria pokrytie ľubovoľným záberom (≈1,0), nie prekryv so susedom |
| B11 | P3 | SphereCaptureActivity.kt:567 | `MediaActionSound.load` a hneď `play` pri prvom zábere: prvý zvuk môže vypadnúť alebo sa oneskoriť |
| B12 | P3 | SphereCaptureActivity.kt:452-457, 934 | voľba objektívu sa nepamätá, predvolený je vždy UW |

Životný cyklus inak: senzory sa vypínajú v onStop (r. 185-189), kamera je viazaná na lifecycle, `FLAG_KEEP_SCREEN_ON`
platí len počas aktivity, aktivita je zamknutá na výšku (manifest r. 750-754) a configChanges zabránia prestavbe.
Úniky som nenašiel. Zahrievanie pri 1-3 min snímania nie je problém (odhad).

---

## Návrhy (zoradené podľa prínosu pre Lukáša)
S1 zvuk podľa telefónu · S2 predvolene 1× + hustota · S3 oprava zoomu a zámkov po pozadí · S4 objektívy 0,6/1/2/3× ·
S5 ostrosť (prah podľa expozície, pohyb len počas expozície, zámok AF, korekcia skreslenia UW) ·
S6 Google-like náhľad · S7 TargetLayout bez orezu a limitu, test prekryvu · S8 diagnostika fotoaparátu do relácie ·
S9 „Zložiť, čo mám / nechať na neskôr“ pri zatváraní · S10 dialógy podľa pravidiel projektu.
Podrobnosti sú v štruktúrovanom výstupe.
