# Sféra – skladač, služba skladania a prehliadač: diagnóza (kľúč sfera-skladac)

Stav kódu: `origin/rel-0.68` = f5b23b4e3. V `/home/user/gallery` som nič nemenil (môj beh `:spherecore:test` tam nechal
`app/spherecore/hs_err_pid2621.log`, ten som presunul sem ako `hs_err_run1.log`; súbor `app/spherecore/hs_err_pid16050.log`
z 17:50 nie je môj – vznikol behom iného agenta a ukazuje ten istý pád).
Pokusy: pracovná kópia `…/diag/sfera-skladac-wt` (diagnostické zmeny sú v `diag_zmeny_wt.diff`, nič necommitnuté).
Všetky súbory nižšie sú v `/tmp/claude-0/-home-user-gallery/6d7318b2-1902-5f16-a88a-0102b2846012/scratchpad/diag/sfera-skladac/`.

## 0. Súhrn

* **Najväčšie zhoršenie kvality v meraniach spôsobuje paralaxa**: mobil sa otáča okolo ruky, nie okolo objektívu.
  V izbe 4,2 × 5 m pri ramene 5/10/20 cm je chyba póz 0,39/0,80/1,48° (pri 0 cm 0,02°), ohnisko sa „rozbehne“ o +3/+6/+13 %
  a nesúlad švov stúpne z 2,0 na 3,5/4,6/6,7. Hustejšie body ani pevné ohnisko paralaxe nepomôžu (namerané).
* **Prehliadač sám „naťahuje“ obraz**: zorné pole 75° sa berie pozdĺž KRATŠEJ strany obrazovky, takže na výšku
  (Xiaomi 15, 1200×2670) má pohľad zvisle 119° (pri maxime 110° až 145°). Na hornom a dolnom okraji je to 3,9× (11×) radiálne natiahnutie.
  Pravdepodobne práve toto Lukáš videl ako „roztiahnuté fotky“. Okrem toho fragment shader používa `mediump`
  súradnice textúry: pri textúre 8192 px to dáva kroky 4 texely v pravej polovici panorámy (odhad: závisí od GPU).
* Projekcia skladač ↔ prehliadač je pre úplnú aj orezanú (nekompletnú) guľu matematicky zhodná (rozdiel 3·10⁻¹⁴°).
* Model objektívu je ideálna dierková kamera bez skreslenia. Zvyškové súdkovité skreslenie ultraširokého objektívu
  2 / 5 / 10 % v rohu zníži PSNR z 33,1 na 29,3 / 23,2 / 19,4 dB (SSIM z 0,97 na 0,88 / 0,57 / 0,32).
* Limit veľkosti: Java halda nie je problém (16384 px prešlo s `-Xmx256m`). Natívna pamäť (OpenCV) mala na PC špičku procesu
  1,7 / 2,1 / 3,2 / 4,5 GB pri šírke 4096 / 8192 / 12288 / 16384 px a čas 29 / 42 / 97 / 148 s. Prehliadač však aj tak dekóduje
  najviac 8192 px na šírku.
* **Chyba P1**: `:spherecore:test` padá na SIGSEGV v `SIFT.detectAndCompute` (3/3 behy s 3 vláknami). Príčina: natívny objekt
  SIFT (a dočasná maska `Mat()`) uvoľní finalizér, kým nad ním ešte beží natívne volanie. A/B: pôvodný kód padol 2/4,
  so zámkom (sériovo) 2/4, s `reachabilityFence` 0/10.
* Chyba P2: prehliadač otvára nekompletnú guľu otočenú na sever, nie na prvý záber
  (`InitialViewHeadingDegrees` = 0 a `PoseHeadingDegrees` = kompas) → otvorí sa často v čiernej, nenasnímanej časti.

## 1. Model objektívu

* **Len ideálna dierková kamera, stred = stred obrázka, bez k1/k2/tangenciálneho skreslenia.**
  `Matching.bearing` (Matching.kt:54-59), `PoseRefiner.bearingAndDeriv` (PoseRefiner.kt:72-83) a `Warp.coarseMaps`
  (Warp.kt:34-36, 57-58: `px = f·c0/c2 + w/2`) to robia rovnako. Dohoda je opísaná v SphereMath.kt:20.
* **Ohnisko sa berie zo zorného poľa** v relácii: `focalPx(hFov, šírka)` a `focalPx(vFov, výška)` (PanoStitcherImpl.kt:137-142).
  Ak sa h a v líšia o viac ako 12 %, berie sa vodorovné, inak ich geometrický priemer.
  Zorné pole zapisuje snímanie z charakteristík LOGICKEJ zadnej kamery (`LENS_INFO_AVAILABLE_FOCAL_LENGTHS.firstOrNull()`
  a fyzická veľkosť snímača, SphereCaptureActivity.kt:467-491). Pre ultraširoký sa prepočíta cez `withZoom(minZoom)`
  (SphereProjection.kt:320-324), čo platí, len ak je výstup ultraširokého objektívu rektilineárny (odhad: Xiaomi ho v ISP
  zvyčajne koriguje, overené to nie je).
* **PoseRefiner** (Levenberg–Marquardt, husté normálové rovnice, najviac 60 iterácií, PoseRefiner.kt:206):
  * pre každý záber okrem prvého ladí 3 parametre rotácie (exp mapa sprava),
  * ladí 1 spoločný log-násobok ohniska,
  * rezíduum zhody je `R_i·b_i − R_j·b_j` so σ 0,2° a Huberovou stratou od 0,3°,
  * slabá väzba na senzory má σ 3° a väzba na počiatočné ohnisko σ 8 % (PoseRefiner.kt:23-26).
  * **Nedolaďuje** k1, k2, hlavný bod ani ohnisko po záberoch.
* **Kedy doladenie zlyhá a ostane sa pri senzoroch:**
  * Dvojica sa vôbec neskúša, ak sú osi záberov podľa senzorov ďalej ako 0,95 × uhlopriečka zorného poľa (PanoStitcherImpl.kt:179).
  * Dvojica sa zahodí pri < 12 inlieroch. Zhody musia prejsť: Loweho pomerom 0,75, bránou 8° okolo polohy zo senzorov
    a RANSAC-om rotácie s prahom 0,5° (Matching.kt:29-33).
  * Bez jedinej dvojice platí `žiadne dvojice zhôd, ostávam pri orientáciách zo senzorov` (r.225).
  * Záber bez dvojíc ostane na senzore.
  * Ak sa záber po doladení pohne o viac ako 12°, vráti sa na senzor (r.213).
  * Hladká stena znamená málo príznakov SIFT, teda < 12 inlierov, teda senzor (chyba ~1–3°, pozri S05).
* **Dopad na ultraširoký objektív (merané, vzdialená scéna, ideálne senzory ±1,5°):**

| skreslenie v rohu | rms° | chyba póz° | f/f | PSNR dB | SSIM | nesúlad švov |
|---|---|---|---|---|---|---|
| 0 % (S06) | 0,047 | 0,027 | 1,002 | 33,1 | 0,968 | 2,5 |
| 2 % (S07) | 0,118 | 0,038 | 0,996 | 29,3 | 0,879 | 2,7 |
| 5 % (S08) | 0,288 | 0,066 | 0,986 | 23,2 | 0,571 | 6,1 |
| 10 % (S09) | 0,527 | 0,135 | 0,972 | 19,4 | 0,325 | 8,1 |
| 5 %, hustejšie body (S10) | 0,265 | 0,044 | 0,987 | 24,9 | 0,685 | 4,3 |
| hlavný objektív, 2 % (S18) | 0,115 | 0,024 | 0,993 | 27,6 | 0,800 | 3,3 |

  Skreslenie sa prejaví ako zdvojené hrany pri švoch (okraje záberov sa nekryjú), nie ako roztiahnutie celej scény.
  Chyba rms nad ~0,1° pri vzdialenej scéne je indikátor neopraveného skreslenia; stojí za to pozrieť `stitch_log.txt`
  z Lukášovej relácie.
* **Nesprávne zorné pole o 10 %** (S11) doladenie úplne opraví (f/f = 1,002, PSNR 33,7 dB). S pevným ohniskom (F11) by to bola
  katastrofa: chyba póz 2,8°, PSNR 13,8 dB. Voľné ohnisko je preto správne.

## 2. Limit veľkosti (bod c)

* Predvolená šírka je 8192 px (PanoStitcher.kt:8). Služba posiela 8192 pri ≥ 10 GB RAM, 6144 pri ≥ 6 GB a inak 4096
  (SphereStitchService.kt:214-223). Xiaomi 15 aj POCO F8 teda dostanú 8192.
* Natívne rozlíšenie záberu 3000×4000 (na výšku) pri 360° je **2π·f**:
  * ultraširoký 14 mm: f = 1618 px → **10 165 px**,
  * hlavný 23 mm: f = 2658 px → **16 700 px**,
  * tele 60 mm: f = 6934 px → **43 566 px** (viewer_check.txt).
  * Šírka 8192 px teda pri hlavnom objektíve zahodí ~51 % lineárneho detailu a pri tele ~81 %.
  * Skladač nikdy nezväčšuje viac ako natívne (`s = min(1, W/2π / f)`, PanoStitcherImpl.kt:308).
* Fázy a pamäť (výpočet z kódu, viewer_check.txt, časť 5):
  * načítanie: pracovná kópia ≤ 1280 px na záber,
  * SIFT a zhody: nezávislé od výstupu,
  * nízke rozlíšenie, zisky a švy: plátno W/4 pri W ≤ 4096, inak W/8. Pre 4096 aj 8192 je to rovnakých 1024×512, rez grafom
    je v Java halde (MaxFlow, polia `IntArray` a `ByteArray`),
  * prelínanie: pyramída `num CV_16SC3` + `den CV_16SC1` (6 úrovní) na plátne s okrajom 256 px má 96 / 363 / 800 / 1408 MB
    pri šírke 4096 / 8192 / 12288 / 16384 px, vo `finish()` pribudne ~0,34 / 0,75 / 1,3 GB, výstup 8UC3 má 96 / 216 / 384 MB.
* **Merania (PC, 4 jadrá, 3 vlákna, iní agenti súčasne bežali, preto je čas orientačný; relácia W1 = 33 záberov 3000×4000,
  hlavný objektív, results_width.txt):**

| šírka | celkom s | SIFT s | zhody s | švy s | prelínanie s | VmHWM procesu MB | Java halda MB | JPEG kB | SSIM* |
|---|---|---|---|---|---|---|---|---|---|
| 4096 | 28,9 | 6,1 | 2,5 | 6,9 | 7,8 | 1666 | 275 | 4 055 | 0,913 |
| 8192 | 41,6 | 6,3 | 2,4 | 6,8 | 20,3 | 2120 | 247 | 13 728 | 0,942 |
| 12288 | 96,8 | 10,6 | 4,0 | 22,7 | 51,2 | 3150 | 294 | 26 129 | 0,979 |
| 16384 | 147,7 | 8,9 | 3,6 | 37,1 | ~90 | 4462 | 411 | 42 468 | – |

  \*SSIM voči pravdivej panoráme po zmenšení na 2048 px. Vyššie číslo znamená, že sa zachovalo viac skutočného detailu.
  Pri ultraširokom (W2, 19 záberov) trvala šírka 8192 32,7 s pri 2209 MB a šírka 12288 74,5 s pri 3382 MB.
  VmHWM obsahuje aj JVM (s `-Xmx6g`); prírastok oproti 4096 (+0,45 / +1,5 / +2,8 GB) sedí s výpočtom pyramídy.
* **Java halda**: StitchCli s `-Xmx256m` zložil 8192 aj 16384 (použitých 115 / 139 MB, results_heap.txt).
  Limit haldy Androidu (bez `largeHeap`) teda nevadí, lebo dáta Mat sú natívne. Natívnu pamäť nič neobmedzuje okrem LMK.
  Odhad pre telefón s 12–16 GB: 8192 (~1 GB natívne) je bezpečné, 12288 (~2–2,5 GB) je rozumné,
  16384 (~3,5–4 GB natívne) je riskantné pri súbehu so spracovaním knižnice v tom istom procese.
* **Tvrdé limity:**
  * JPEG má 65 535 px na stranu.
  * Prehliadač dekóduje najviac `min(GL_MAX_TEXTURE_SIZE, 8192)` px na šírku a 34 Mpx (pri < 7,5 GB RAM 4096 px a 17 Mpx;
    SphereViewerLoader.kt:110-111). Väčší súbor sa podvzorkuje mocninou 2, takže 16384×8192 sa zobrazí ako 8192×4096.
  * Textúra je NPOT, preto nemá mipmapy (SphereRenderer.kt:169-172).
  * GL_MAX_TEXTURE_SIZE na Adreno 830 je pravdepodobne 16384 (odhad).
  * XMP zápis číta celý JPEG do haldy 2× (XmpGPanoImpl.write); pri 42 MB je to OK.
* Návrh: voľba kvality (K7), pri väčšom výstupe prehliadač po dlaždiciach alebo aspoň ostrejší výrez, prelínanie po pásoch (K7, L).

## 3. Nekompletná sféra

* Orezávajú sa len riadky s nulovým pokrytím, hore a dole (PanoStitcherImpl.kt:336-342). Stĺpce sa neorezávajú nikdy:
  `croppedLeft = 0, croppedWidth = W` (r.366-367, 377). Nenasnímané miesta v páse ostanú čierne.
* GPano (XmpGPanoImpl.kt:22-41):
  * UsePanoramaViewer=True, ProjectionType=equirectangular,
  * CroppedAreaLeft=0, CroppedAreaTop=top, CroppedAreaWidth=W, CroppedAreaHeight=cropH, FullPano W×W/2,
  * PoseHeadingDegrees = kompas prvého záberu (ak je), **InitialViewHeadingDegrees = 0**, InitialHorizontalFOV = 75,
  * First/LastPhotoDate, SourcePhotosCount, ExposureLockUsed.
  * SphereStitchService.writeMetadata to po EXIF zapíše znova s tými istými hodnotami (r.155-170).
* **Prehliadač, matematika krok za krokom:**
  1. `readMeta` (SphereViewerLoader.kt:81-93) vypočíta oblasť `lonStart = (L/FW − 0,5)·360` a `latTop = (0,5 − T/FH)·180`
     (koniec analogicky).
  2. `buildMesh` (SphereRenderer.kt:198-219) vytvorí sieť len nad touto oblasťou. Vrchol s UV (u, v) leží na
     `lon = lonStart + u·Δlon`, `lat = latTop − v·Δlat` a jeho smer je `(cos lat·sin lon, sin lat, cos lat·cos lon)`.
  3. Skladač zapisuje pixel (x, y) orezaného obrázka do smeru `lon = (x/W − 0,5)·360`, `lat = (0,5 − (top + y)/H)·180`
     s tou istou trojicou osí (Warp.kt:40-52).
  4. Overenie na 2000 náhodných bodoch troch výrezov: najväčší rozdiel uhla je 2,8·10⁻¹⁴°.
  * **Čiastočný obraz sa teda NEnaťahuje na celú guľu, pomer strán sedí a póly mimo výrezu sú čierne (bez siete).**
  * Pomocné body na pixeloch sú tiež konzistentné (stred pixela +0,5).
* **Čo skresľuje:**
  1. Zorné pole pozdĺž kratšej strany (SphereRenderer.kt:130-139, SphereViewerActivity.kt:541-543). Na výšku pri 75° je zvisle
     119,3° (Xiaomi 15) a 117,9° (POCO F8, odhad displeja). Pri maxime 110° je zvisle 145°. Rektilineárne natiahnutie na okraji
     je 1/cos² = 3,9× (pri 110°: 11,1×) a priečne 2,0× (3,3×). Ak by 90–100° platilo pre DLHŠIU stranu, natiahnutie by bolo
     2,0–2,4× (krátka strana 48–56°).
  2. `precision mediump float` vo fragment shaderi (SphereRenderer.kt:264). fp16 krok súradnice u je pri textúre 8192 px
     0,5 texelu pri u < 0,125, 2 texely pri u ~ 0,3 a 4 texely pri u ≥ 0,5. Riadok 1200 px pri 75° okolo u = 0,75 dostane 427
     rôznych texelov namiesto 1200; pri 30° sú to bloky ~7 px obrazovky. Prejaví sa to len ak GPU naozaj interpoluje varying
     v fp16 (Mali áno, Adreno pravdepodobne; odhad).
  3. Úvodný smer: `yaw = wrap180(InitialViewHeading − PoseHeading)` (SphereViewerLoader.kt:91) = −kompas, teda na sever.
     Nekompletná guľa sa preto môže otvoriť do čiernej.
* **Bežný prehliadač a mriežka:**
  * PhotoFragment zobrazí guľu ako plochý ekvidištančný obrázok (napr. 8192×~3000). Póly sú v ňom vodorovne natiahnuté
    1/cos(lat), napríklad 2× pri 60° a 2,9× pri 70°. Zobrazí aj tlačidlo 360° (`panoramaOutline`), ak je GPano v prvých
    512 kB (PhotoFragment.kt:835-861). Otvorí sa až ťuknutím na tlačidlo.
  * Mriežka ukazuje bežný výrez plochého obrázka.
  * „Špeciálne fotky“ ju zaradia ako PANORÁMU (SpecialPhoto.kt:29).
  * Ak Lukáš videl plochý obrázok, „roztiahnutý“ vzhľad je prirodzený pre ekvidištančnú projekciu.

## 4. Robustnosť

* Hladké steny: málo SIFT príznakov (max 3000 na záber, prah kontrastu 0,04) → < 12 inlierov → záber ostane na senzore.
  Výsledok potom zodpovedá S05 (chyba póz 2,1°, max 6,4°, PSNR 14,3 dB, nesúlad švov 11,3) lokálne pre tieto zábery.
  Varovanie „N záberov ostalo podľa senzorov“ používateľ vidí ako surový text.
* Šum senzorov 1–3° doladenie úplne odstráni (S03/S04 = S01). Brána 8° pri 3° stačí.
* **Paralaxa (najdôležitejšie):**

| rameno | chyba póz° (max) | f/f | rms° | nesúlad švov |
|---|---|---|---|---|
| 0 cm (S12) | 0,02 (0,03) | 1,000 | 0,03 | 2,0 |
| 5 cm (F20) | 0,39 (0,83) | 1,031 | 0,18 | 3,5 |
| 10 cm (S13) | 0,80 (1,69) | 1,064 | 0,35 | 4,6 |
| 20 cm (S14) | 1,48 (3,22) | 1,131 | 0,51 | 6,7 |
| 20 cm, hustejšie (F15) | 1,47 (3,18) | 1,130 | 0,51 | 6,2 |
| 20 cm, bez doladenia (S17) | 1,03 (3,19) | 1,000 | – | 14,9 |
| 20 cm, ohnisko σ 1 % (F14) | 1,48 | 1,131 | 0,51 | 6,7 |
| 20 cm, ohnisko pevné (F14 fs0) | 5,51 (12,97), 8 záberov vrátených | 1,033 | 0,44 | 9,2 |
| 20 cm ultraširoký (S16) | 1,01 (2,66) | 1,116 | 0,56 | 7,4 |

  Model „čistá rotácia“ paralaxu nevie vysvetliť, takže ju optimalizátor schová do ohniska (+13 %) a rotácií.
  Výsledkom sú švy so zdvojením a geometria rozťahaná o desiatky pixelov.
  Indikátor v logu: `ohnisko ×1,05+` spolu s rms > 0,2°. To dovoľuje upozorniť používateľa (K3).
* Pohyb v scéne a rôzna expozícia: rez grafom švov (LowRes.kt) a kompenzácia zisku (test c: MAE 13,4 vs 17,2,
  nesúlad 7,5 vs 16,9). Pohybujúci sa človek prejde, ak je v prekryve; inak je zdvojený alebo orezaný.
* **Služba:**
  * Typ `dataSync` (AndroidManifest.xml:770-773), `START_NOT_STICKY`, wake lock na 60 min.
  * **Nemá `onTimeout`.** Android 15+ dáva dataSync 6 h / 24 h spoločne pre celú appku (aj IndexingService).
    Pri vyčerpaní budget-u `startForeground` vyhodí výnimku, oba pokusy sa ticho prehltnú (SphereStitchService.kt:284-296)
    a systém appku zhodí (ForegroundServiceDidNotStartInTime).
    Riziko je nízke, lebo skladanie sa spúšťa z popredia a to budget obnovuje (odhad podľa dokumentácie Android 15).
  * Pri zabití procesu sa stav (statický `state`) stratí, `pano_tmp.jpg` ostane v priečinku relácie a značka `stitched.txt` chýba.
    `SphereStore.findResumable` reláciu ponúkne znova, takže pokračovanie je ručné (nové skladanie od začiatku).
  * Zrušenie: `isCancelled` sa kontroluje medzi fázami a výrezmi. Natívne pyramídy Blendera a pracovné Mat-y sa pri zrušení
    ani pri chybe neuvoľnia, čaká sa na finalizéry (~0,4 GB pri 8192).
  * Používateľ vidí v oznámení fázu („Hľadám zhody…“ atď.), po chybe surový `e.message` (napr. anglický text výnimky OpenCV)
    a varovania ako technické vety s menami súborov.

## 5. Merania – čo najviac pomôže proti „roztiahnutému“ vzhľadu

1. **Prehliadač: zorné pole pozdĺž dlhšej strany a highp UV.** Výpočet: zo 119° na 90–100° zvisle klesne natiahnutie okrajov
   z 3,9× na 2,0–2,4×. Je to najlacnejšia zmena a zasiahne každú guľu.
2. **Paralaxa**: rameno 20 → 5 cm zlepší chybu póz 1,48 → 0,39° a nesúlad švov 6,7 → 3,5. Treba návod a detekciu pri snímaní
   (presun v snímaní) a upozornenie po zložení (K3).
3. **Skreslenie ultraširokého objektívu**: ak je zvyškové 5 %, model k1 by vrátil ~10 dB PSNR (23,2 → ~33). Hustejšie body dajú
   len +1,7 dB, takže sú až sekundárne.
4. Hustejšie body (+45 % záberov, +67 % času): pri ideálnej geometrii nič (33,70 → 33,85 dB), pri paralaxe nič, pri skreslení trochu.
   „Viac bodov“ ako v Google teda samo osebe nepomôže. Google pravdepodobne pomáha aj tým, že berie len stred záberov
   a navádza otáčať sa okolo mobilu (odhad).

Testy jadra (`gw.sh /home/user/gallery :spherecore:test`): **pád SIGSEGV** v SIFT (test_run.txt, hs_err_run1.log).
V pracovnej kópii 2/2 behy padli rovnako. S `sfera.threads=1` prešlo všetkých 17 testov za 180 s
(a_far_main 31,7 dB / chyba póz 0,025°, b_far_ultrawide 33,6 dB, gain MAE 13,4 vs 17,2, near švy 6,29 vs 11,18).

## 6. Chyby – pozri štruktúrovaný výstup (bugs)

## Bod (d) – zvuk (hlas používateľa, mimo mojej časti, len potvrdenie)
`SphereCaptureActivity.feedback()` (r.565-571) prehrá `MediaActionSound.SHUTTER_CLICK` pri každom zábere bez ohľadu na tichý režim.
Rovnako to robí `PcCameraActivity.kt:217, 386`. MediaActionSound ide cez systémový zvukový prúd, ktorý vypnutý zvonček
nemusí stlmiť. Oprava: hrať len ak `MediaActionSound.mustPlayShutterSound()` (API 33+) alebo
`AudioManager.ringerMode == RINGER_MODE_NORMAL`; inak len vibrácia.

## Súbory
* `meranie_kvalita.csv` (scenáre S01–S19, F08–F20), `results.txt` (surové + časy fáz), `results_width.txt`, `results_heap.txt`
* `viewer_check.txt` a `py/viewer_check.py` (projekcia, zorné pole, fp16, natívne rozlíšenie, pamäť Blendera)
* `sift_crash.txt`, `sift_ab.txt`, `hs_err_*.log` (pád SIFT)
* `diag_zmeny_wt.diff` (diagnostické prepínače v pracovnej kópii: warmup, siftLock, siftFence, focalSigma, renderViewDist, DiagExp)
