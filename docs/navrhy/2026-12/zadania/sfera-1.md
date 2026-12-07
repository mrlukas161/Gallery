# Línia SFÉRA – SNÍMANIE — krok 1 (body, objektívy, chyby snímania)
Kľúč línie: `sfera` · vetva: `sfera-snimanie` · pracovná kópia: <scratchpad>/wt/sfera (tento krok ju vytvorí).

Podklad (prečítaj celý): <scratchpad>/plan-wt/docs/navrhy/2026-12/diagnozy/sfera-snimanie.md; merania rozložení: <scratchpad>/diag/sfera-snimanie/layout_diag.txt,
layout_diag2.txt a test LayoutDiagTest.kt tamže.
Tvoje súbory: sphere/SphereCaptureActivity.kt, CaptureGuide.kt, SphereGuideView.kt, SphereOrientation.kt,
SphereProjection.kt, res/layout/activity_sphere_capture.xml, res/values/strings_sfera_capture.xml,
app/spherecore/…/TargetLayout.kt (+ testy TargetLayoutTest, TargetLayoutSpeedTest), SphereSession.kt (len PRIDÁVAŤ
voliteľné polia so spätnou kompatibilitou čítania starých relácií). Skladač (PanoStitcher*, Matching, PoseRefiner,
Warp, Blend…), SphereStitchService.kt a prehliadač (SphereViewer*, SphereRenderer) patria inej línii — nemeň ich.

Lukáš (Xiaomi 15) po prvom pokuse doma: „Google keď to robil, malo to viacero bodov a nevyzerali také tie fotky
roztiahnuté… chcelo by to mať možnosť použiť aj inú kameru, aj hlavnú alebo priblížené."
Príčina: predvolený je ultraširoký objektív (19 bodov, prekryv 37–39 %, okraje záberov natiahnuté 1,9–2,5×).

Urob:
1. **Hustota bodov s pevnými radmi** (TargetLayout.build už existuje). Dve hustoty: „Štandard" a „Detailná":
   | objektív | Štandard | Detailná |
   |---|---|---|
   | ultraširoký (FOV ~86×102°) | prekryv 50 %, 1 rad ±40° → 27 bodov | prekryv 50 %, 2 rady po ±60° → 39 |
   | hlavný 1× (FOV ~59×74°) | prekryv 50 %, 1 rad ±45° → 35 | prekryv 50 %, 2 rady po ±60° → 53 |
   | užší (2×, tele) | prekryv 40 %, počet radov a výška podľa zvislého FOV tak, aby susedné rady zdieľali ≥ 35 % a póly sa dali pripojiť | hustejšie |
   Parametre neodvodzuj z názvu objektívu, ale zo skutočného FOV (pravidlo, ktoré pre uvedené FOV dá uvedené počty
   ±2 a pre iné FOV rozumne interpoluje). Zruš orez FOV na 30° a limit MAX_TARGETS pre tieto rozloženia; žiadne diery
   v pokrytí pre FOV od 20° do 110°. Starý `generate` (hľadanie minima) môže ostať pre spätnú kompatibilitu testov,
   ale appka ho už nepoužíva. Test: prekryv SO SUSEDOM (vodorovne aj medzi radmi a s pólom) ≥ dohodnuté minimum pre
   UW, 1×, 2× (31,5×41,2°) a tele (24,4×32,2°); úplné pokrytie; rýchlosť generovania.
2. **Objektívy**: čipy podľa toho, čo telefón naozaj má — „0,6×" (ak logická kamera dovolí zoom < 0,95), „1×" (vždy),
   „2×" (ak maxZoom ≥ 2), „3×" (ak maxZoom ≥ 3 A existuje zadná fyzická kamera s ohniskom ≥ 2,2× hlavného;
   popisok podľa skutočného pomeru, napr. „2,6×"). **Predvolený je 1×.** Voľba objektívu aj hustoty sa pamätá
   (prefs `galeria_sfera`). Pod čipmi riadok „35 bodov · asi 2 min". Pri 2× a viac jasne ukáž počet záberov
   (bude ich 100+) — bez zákazu. Výber objektívu a FOV daj do čistej testovateľnej triedy (vstup: minZoom, maxZoom,
   zoznam zadných kamier s ohniskom a veľkosťou snímača; výstup: čipy, zoom, FOV).
3. **Správne základné FOV (B5)**: neber `LENS_INFO_AVAILABLE_FOCAL_LENGTHS.firstOrNull()` naslepo — na logickej
   multikamere nemusí patriť objektívu 1×. Urči ohnisko a snímač objektívu, ktorý je aktívny pri zoome 1,0
   (aktívna fyzická kamera, resp. ohnisko z výsledku snímania), so zálohou na dnešný výpočet a potom na odhad.
4. **B2 (vážne)**: po návrate z pozadia CameraX zoom vynuluje a appka ho neobnoví → ďalšie zábery idú iným
   objektívom, než tvrdí relácia. Po každom pripojení kamery znovu nastav zvolený zoom a zámky; kým zoom nie je
   potvrdený, nefoť.
5. **B3**: falošné „Pohol si sa" — pohyb sa má merať len počas expozície (od spustenia po zachytenie snímky),
   nie počas kódovania a zápisu JPEG. **B7**: prah pokoja pred záberom sprísni (dnes 8,6 °/s ≈ 15 px rozmazania pri
   1/30 s): cieľ ≤ ~2 px rozmazania; ak nepoznáš expozičný čas, použi 0,05 rad/s. Nesmie to viesť k tomu, že sa
   záber v ruke nedá spraviť — pri dlhom čakaní (> 3 s na cieli) prah postupne uvoľni.
6. **B6**: `bindCamera` mimo try pri opakovaní → pád; ošetri. **B8**: miniatúra nasnímaného záberu nesmie zmiznúť
   celá, keď je jeden jej roh za kamerou (orež alebo kresli po dlaždiciach). **B10**: test prekryvu (bod 1).
   **B12**: voľba sa pamätá (bod 2).
Na konci: `<scratchpad>/tools/gw.sh <scratchpad>/wt/sfera :spherecore:test --tests '*TargetLayout*'` (celé :spherecore:test NEspúšťaj –
testy skladača občas zhodia JVM v natívnom SIFT, rieši to iná línia), kompilácia appky a testy balíka sphere (celé testy, detekt a lint až v kroku 2), commit, push.
