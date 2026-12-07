# Spoločné pravidlá pre všetky línie (Galéria+ 0.68)

## Projekt
Android appka „Galéria+" — repo /home/user/gallery (GitHub mrlukas161/Gallery, Kotlin, fork Fossify Gallery).
Vetva `rel-0.68` = verzia 0.68.0 (kód 94), ešte nevydaná. Používateľ Lukáš: Xiaomi 15 (Snapdragon 8 Elite,
HyperOS 3, Android 16; fotoaparáty 14 mm ultraširoký, 23 mm hlavný, 60 mm tele), manželka POCO F8.
Kód: app/src/main/kotlin/org/fossify/gallery/<balík>/ · jadro Sféry: app/spherecore (čistý JVM modul)
· testy: app/src/test/kotlin, app/src/test/js, app/spherecore/src/test · web servera: app/src/main/assets/gallery.html.

## Železné pravidlá (porušenie = práca sa nezlúči)
1. people.db, faces.db, extras.db a family.db sú nenahraditeľné. ŽIADNA zmena Room entít ani verzie databázy
   (ani pridanie stĺpca). `git status --short app/schemas` musí ostať prázdny. Stav navyše ukladaj do SharedPreferences,
   súboru alebo existujúcej tabuľky meta/kľúč–hodnota. Prestaviteľné indexy (clip, ocr, geo, phash, qr) meniť smieš,
   ale v tejto línii len ak to zadanie výslovne žiada.
2. Zamknuté a vylúčené priečinky sa NIKDY nespracúvajú, nezobrazujú ani neposielajú (helpers/Visibility.kt,
   VisibilityRules.kt, IndexScope). Každý nový zoznam fotiek musí prejsť spoločným filtrom viditeľnosti.
3. Nič nesmie bežať trvalo na pozadí. Všetko lokálne, žiadny cloud, žiadne nové knižnice.
4. Jednotné ovládanie: dlhé podržanie = výber; mazanie cez Kôš + ConfirmationDialog; šípka späť; setupEdgeToEdge;
   updateTextColors; dialógy LEN cez getAlertDialogBuilder + setupDialogStuff. Slovník: spracovanie knižnice,
   Ľudia / osoba / tvár, Dokumenty, Pohyblivé fotky, Spomienky, Miesta, Preskúmať, Podobné a duplikáty, Kôš,
   Server pre PC, Sféra. Texty po slovensky, tykanie, úvodzovky „…".
5. android.nonTransitiveRClass=true → zdroje z commons ako org.fossify.commons.R.…; RecyclerView vo fast-scrolleri
   musí mať app:layoutManager v XML; isMinifyEnabled / isShrinkResources ostávajú false.
6. NEMEŇ: gradle.properties (verzia), app/src/main/assets/changelog.html, app/detekt-baseline.xml, lint-baseline.xml,
   .github/. Text do zoznamu zmien vráť vo výsledku (pole changelog), zapíše ho vedúci. Detekt musí prejsť
   úpravou kódu (krátke funkcie, riadok ≤ 120 znakov, žiadne prázdne catch bez mena `ignored`), nie baseline.
7. Nové texty daj do VLASTNÉHO súboru línie app/src/main/res/values/strings_<kľúč línie>.xml (existujúce texty
   upravuj na mieste). Súbory mimo svojej línie meň len v nevyhnutnom rozsahu (iné línie pracujú súbežne).

## Git
- Pracuješ VÝHRADNE vo vlastnej pracovnej kópii <scratchpad>/wt/<kľúč> na vetve uvedenej v zadaní.
  Prvý krok línie ju vytvorí: `git -C /home/user/gallery worktree add -b <vetva> <scratchpad>/wt/<kľúč> origin/rel-0.68`
  (ak už existuje, použi ju; ak existuje len vetva na origin: `git -C /home/user/gallery fetch origin <vetva>` a
  `git -C /home/user/gallery worktree add <scratchpad>/wt/<kľúč> <vetva>`).
- V /home/user/gallery NIČ nemeň (žiadny checkout, commit, stash, reset). Nepushuj do main ani rel-0.68. Neotváraj PR.
- Commituj po logických celkoch, po slovensky (prvý riadok stručný, vecný). Správu ukonči riadkami atribúcie, ktoré máš
  vo svojich pokynoch (Co-Authored-By… a Claude-Session…); ak žiadne nemáš, použi
  `Claude-Session: https://claude.ai/code/session_01Thkrk83GD5qsdqS5eb2nne`. Žiadne iné označenie modelu v kóde ani v správach.
- Po každom overenom celku `git push -u origin <vetva>` (pri sieťovej chybe opakuj až 4× s odstupom).

## Prostredie a overovanie
- Linux kontajner, 4 jadrá, 15 GB RAM, bez emulátora a bez telefónu. Android SDK /opt/android-sdk.
- Gradle VÝHRADNE cez `<scratchpad>/tools/gw.sh <pracovná kópia> <úlohy…>` (drží zámok – naraz stavia len jeden agent a línií
  beží šesť, takže beh môže čakať aj desiatky minút; výstup je v logu, vypíše len chyby a posledný riadok
  `gw.sh: exit=<kód> log=<súbor>`). Spúšťaj ho v nástroji Bash s `run_in_background: true` a počkaj na oznámenie
  o dokončení (alebo s timeoutom 600000 ms; ak sa príkaz presunie na pozadie, tiež len počkaj). NIKDY nespúšťaj ten
  istý beh druhý raz, kým prvý čaká, a medzitým pokračuj v čítaní a písaní kódu.
  Šetri spoločný čas: počas práce `:app:compileFossDebugKotlin` a cielené testy
  (`:app:testFossDebugUnitTest --tests 'org.fossify.gallery.<balík>.*'`), spájaj úlohy do jedného volania
  (napr. kompilácia + cielené testy naraz). Celé `:app:testFossDebugUnitTest` a `:app:detekt` spusti RAZ na konci
  POSLEDNÉHO kroku línie (v skorších krokoch stačí kompilácia a cielené testy). `:app:lintFossDebug` len ak to
  zadanie žiada. Vedúci po zlúčení spúšťa celú bránu ešte raz.
- JS testy webu: `cd <pracovná kópia> && node --test app/src/test/js/` (ak meníš gallery.html).
- Ku každej oprave logiky pridaj alebo uprav unit test (čistá logika oddelená od Androidu, ako to robí zvyšok kódu).
- Čo sa nedá overiť bez telefónu, napíš do not_verified – nevymýšľaj si, že to funguje.

## Výsledok kroku
Vráť štruktúrovaný výsledok: vetva, posledný commit (plné SHA, pushnuté), čo je hotové (po položkách zadania),
čo si neurobil a prečo, výsledky overenia (príkaz → exit), not_verified, riziká, a pole changelog
(vety pre používateľa po slovensky, bez technických detailov).
