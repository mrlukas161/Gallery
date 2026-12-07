# Línia SPRACOVANIE KNIŽNICE — krok 2 (nálezy z kontroly 0.68)
Kľúč línie: `spracovanie` · vetva: `fix068b-spracovanie` · pracovná kópia: <scratchpad>/wt/spracovanie (existuje z kroku 1;
najprv si pozri `git log origin/rel-0.68..HEAD` a diff kroku 1).

Oprav nálezy v <scratchpad>/zadania/nalezy-spracovanie.json (čísla 25, 26, 27, 29, 30):
- 25 text „Upratať presné kópie (X MB)" nadsadzuje uvoľnené miesto (activities/CompareListActivity.kt).
- 26 upratovanie OCR načíta všetok text do pamäte a číta EXIF aj zo zamknutých priečinkov skôr, než ich vyradí
  (faces/OcrIndexer.kt) — filter povolených priečinkov musí byť PRVÝ (železné pravidlo 2), čítanie po dávkach.
- 27 prepočet CLIP pri každom štarte znova číta EXIF všetkých starých vektorov (clip/ClipUprightRedo.kt) — zapamätaj
  si priebeh, aby sa to isté nečítalo dookola (diagnóza limitu to potvrdila ako zbytočnú prácu pri každom behu).
- 29 mriežka z mapy: otočenie hneď po otvorení uloží prázdny zoznam (activities/PhotoGridActivity.kt).
- 30 mapa robí celý prechod MediaStore pri každej zmene filtra (activities/MapActivity.kt).
Ku každej oprave test. Na konci: celé unit testy, detekt a `:app:lintFossDebug` (línia menila službu a oznámenia),
commit, push.
