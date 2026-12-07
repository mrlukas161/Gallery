# Línia SFÉRA – SKLADAČ A PREHLIADAČ — krok 1 (prehliadač, pád SIFT, služba)
Kľúč línie: `skladac` · vetva: `sfera-skladac` · pracovná kópia: <scratchpad>/wt/skladac (tento krok ju vytvorí).

Podklad (prečítaj celý): <scratchpad>/plan-wt/docs/navrhy/2026-12/diagnozy/sfera-skladac.md; chyby a návrhy: <scratchpad>/zadania/nalezy-skladac.json (bugs, proposals K1–K11);
merania a pomocné skripty: <scratchpad>/diag/sfera-skladac/ (meranie_kvalita.csv, viewer_check.txt, sift_ab.txt,
diag_zmeny_wt.diff = diagnostické prepínače, ktorými sa dal pád SIFT reprodukovať a odstrániť).
Tvoje súbory: app/spherecore (všetko OKREM TargetLayout*.kt a SphereSession.kt – tie patria línii snímania),
sphere/SphereStitchService.kt, SphereViewerActivity.kt, SphereViewerLoader.kt, SphereRenderer.kt, SphereStore.kt,
res/values/strings_sfera_viewer.xml. sphere/SphereCaptureActivity.kt, CaptureGuide.kt, SphereGuideView.kt a layout
snímania patria línii snímania — NEMEŇ ich (ak potrebuješ niečo ukázať na obrazovke výsledku, pošli to cez
existujúce polia stavu služby). services/IndexingService.kt patrí línii spracovanie — nemeň.

Lukáš: „nevyzerali také tie fotky roztiahnuté" (porovnanie s Google Photo Sphere).

Urob:
1. **K1 Prehliadač – zorné pole (hlavná príčina „roztiahnutého" vzhľadu).** Dnes sa 75° berie pozdĺž KRATŠEJ strany
   obrazovky, takže na výšku je zvislé zorné pole 119° (pri maximálnom oddialení 145°) a okraje sú natiahnuté 3,9×
   (11×). Zorné pole definuj pozdĺž DLHŠEJ strany: predvolené ~95°, rozsah priblíženia ~25° až ~110° (dlhšia strana);
   to isté pre otáčanie displeja. Čistú funkciu (rozmery obrazovky + zorné pole → projekčná matica / zvislé FOV)
   pokry testom vrátane pomerov strán Xiaomi 15 (1200×2670) na výšku aj na šírku. Citlivosť ťahania prstom prispôsob
   zornému poľu, aby sa obraz hýbal s prstom.
2. **Presnosť súradníc textúry**: vo fragment shaderi `precision highp float` (s `#ifdef GL_FRAGMENT_PRECISION_HIGH`
   a zálohou mediump) — pri textúre 8192 px robí mediump kroky až 4 texely.
3. **K4 Úvodný smer = prvý záber**: prehliadač dnes otvára guľu otočenú na sever, nekompletná guľa sa otvorí do čiernej.
   Úvodný pohľad má smerovať na stred prvého záberu (aj zvislo, ak prvý záber nebol na horizonte, tak na horizont v jeho
   azimute). Oprav zápis GPano (InitialViewHeadingDegrees) aj čítanie v prehliadači tak, aby už zložené gule
   (InitialViewHeading = 0, PoseHeading = kompas) dávali rozumný výsledok; pokry testom XmpGPano.
4. **K2 Pád v natívnom SIFT (P1)**: finalizér uvoľní objekt SIFT alebo dočasnú masku `Mat()`, kým nad ním beží
   natívne volanie (reprodukované: pôvodný kód padol 2/4, s udržaním referencií 0/10). Oprav udržaním silných
   referencií počas volania a výslovným `release()` dočasných Mat-ov vo všetkých miestach, kde sa OpenCV objekty
   vytvárajú v cykle alebo vo viacerých vláknach (Matching, PanoStitcherImpl, Warp, Blend, LowRes). Pozor: appka má
   OpenCV 4.12 pre Android, testy desktop 4.9 — nepoužívaj API, ktoré na Androide (minSdk projektu) nie je;
   `java.lang.ref.Reference.reachabilityFence` je na Androide až od API 28 — over minSdk a prípadne použi iný
   spôsob udržania referencie. Potom musí `:spherecore:test` prejsť s predvoleným počtom vlákien 3× za sebou.
5. **K6 Uvoľnenie natívnej pamäte** pri zrušení aj pri chybe (pyramídy prelínania, pracovné Mat-y) cez try/finally.
6. **Služba skladania**: doplň `onTimeout` (Android 15+: zastaviť skladanie, zapísať zrozumiteľný stav, stopSelf)
   a ošetri zlyhanie `startForeground` (dnes sa výnimka ticho prehltne a systém appku zhodí): pri zlyhaní skladanie
   nezačínaj a vráť stav „nepodarilo sa spustiť – otvor appku a skús znova". DATE_TAKEN výslednej fotky = čas prvého
   záberu, nie čas uloženia.
7. **Zrozumiteľné hlásenia**: používateľ nesmie vidieť surový text výnimky ani technické varovania s názvami
   súborov. Varovania skladača premeň na kódy/typy a v službe ich prelož do krátkych slovenských viet (tykanie),
   technický detail nechaj len v stitch_log.txt v priečinku relácie.
Na konci kroku: `:spherecore:test` (celé), kompilácia appky a testy balíka sphere, commit, push.
