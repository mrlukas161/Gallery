# Línia SFÉRA – SNÍMANIE — krok 2 (zvuk, ostrenie, diagnostika, zatváranie, dialógy)
Kľúč línie: `sfera` · vetva: `sfera-snimanie` · pracovná kópia: <scratchpad>/wt/sfera (existuje z kroku 1; najprv si pozri
`git log origin/rel-0.68..HEAD` a diff kroku 1).
Podklad: <scratchpad>/plan-wt/docs/navrhy/2026-12/diagnozy/sfera-snimanie.md (časti 0, 2, 4, 5, 6). Rovnaké vlastníctvo súborov ako v kroku 1.

Urob:
1. **Zvuk**: helpers/ShutterSound.kt už rešpektuje režim zvonenia (tichý a vibračný = bez zvuku). Doplň na lištu
   Sféry prepínač zvuku (ikona reproduktora; stavy „podľa telefónu" a „vypnutý", pamätá sa v prefs `galeria_sfera`),
   zvuk načítaj už pri štarte kamery (dnes sa prvý zvuk môže stratiť) a pri vypnutom zvuku potvrď záber hmatovo
   (HapticFeedbackConstants.CONFIRM od API 30, inak VIRTUAL_KEY) a viditeľne (krátke bliknutie krúžku cieľa).
2. **Zámok ostrenia** spolu so zámkom expozície (prepínač premenuj na „Zamknúť expozíciu a ostrenie"): po prvom
   uloženom zábere zamkni ostrenie cez CameraX `startFocusAndMetering` (len AF, stred, `disableAutoCancel()`).
   Ak zámok zlyhá alebo ho kamera nepodporuje, pokračuj ako doteraz (žiadna chyba pre používateľa). Pri odomknutí
   expozície zruš aj zámok ostrenia. Po návrate z pozadia zámky obnov (nadväzuje na B2 z kroku 1).
3. **Diagnostika do relácie** (session.json cez SphereSession – len nové voliteľné polia): identifikátor kamery,
   zoznam zadných kamier (ohniská, veľkosť snímača), zvolený čip a zoom, hustota a počet cieľov; pre každý záber
   z výsledku snímania: skutočné ohnisko (LENS_FOCAL_LENGTH), zoom, výrez (SCALER_CROP_REGION), expozičný čas, ISO,
   vzdialenosť ostrenia, stav AF, ak je dostupné aj LENS_DISTORTION a LENS_INTRINSIC_CALIBRATION. Čítaj cez
   Camera2Interop (session capture callback); všetko voliteľné a v try – zlyhanie diagnostiky nesmie ovplyvniť
   snímanie. Bez zariadenia v cloude je to jediný spôsob, ako neskôr overiť skutočné zorné pole.
4. **Zatváranie rozrobenej gule** (X alebo Späť): k „Zahodiť" a „Pokračovať" pridaj „Zložiť, čo mám"
   (ak sú aspoň 2 zábery).
5. **Dialógy podľa pravidiel projektu (B9)**: všetky `AlertDialog.Builder(… Theme_DeviceDefault…)` v
   SphereCaptureActivity nahraď `getAlertDialogBuilder()` + `setupDialogStuff` (pozri, ako to robí
   pccamera/PcCameraActivity.kt). Ak je obrazovka zámerne tmavá, over čitateľnosť dialógu v kóde tém.
6. **B11** je súčasťou bodu 1.
Na konci: testy TargetLayout v :spherecore (ako v kroku 1), celé unit testy appky, detekt a `:app:lintFossDebug`
(Camera2 interop vyžaduje @OptIn – lint to stráži), commit, push.

Doplnené po diagnóze skladača:
7. **Rada proti paralaxe pri snímaní**: najviac kvalitu výslednej gule kazí, keď sa mobil otáča okolo ruky
   (natiahnutá ruka = rameno 20 cm), nie okolo vlastného objektívu. Do úvodných rád na obrazovke snímania
   (sphereTips / prvé spustenie) pridaj krátku radu: „Drž mobil blízko tela nad jedným miestom a otáčaj sa okolo
   neho – nie mobilom okolo seba. Blízke predmety (do 1 m) sa inak nespoja presne."
