# Spoločné pravidlá pre línie 0.69 (zjednotenie appky „Galéria+")

## Projekt
Android appka „Galéria+" — repo /home/user/gallery (GitHub mrlukas161/Gallery, Kotlin, fork Fossify Gallery).
Vetva `rel-0.69` vychádza z hotovej `rel-0.68` (0.68.0, opravy). Verzia 0.69.0 mení hlavnú obrazovku na štyri
karty a zjednocuje ovládanie. Používateľ Lukáš: Xiaomi 15 (HyperOS 3, Android 16, 6,3″, 1200×2670), manželka POCO F8.
Lukáš sa sťažuje: „appka je nejednotná, veľa obrazoviek a preklikov". Cieľ: každý cieľ má jedno miesto.

## Záväzné podklady (čítaj v tomto poradí; pri rozpore platí skorší)
1. <scratchpad>/plan-wt/docs/navrhy/2026-12/ux/rozhodnutia-ui.md — rozhodnutia vedúceho (OD-1…14, D1…14, poradie vydaní) a na konci oddiel „Rozhodnutia po audite kódu" (A1–A36 a A38–A41, nález N1). Kde sa oddiel po audite líši od starších rozhodnutí, platí oddiel po audite.
2. <scratchpad>/diag/ui-069/audit.md — audit kódu po zlúčení 0.68 (HOTOVÝ, commit 2c765834b; strom 796bd5fdc = 0.68.0 sa od neho líši len v changelog.html).
   Čísla riadkov v audite a zadaniach sú zo stromu 796bd5fdc. Vetva rel-0.69 má navyše zlúčenú prípravnú líniu E0′,
   preto v MainActivity a SettingsActivity presne nesedia – kód hľadaj podľa mena funkcie.
   Súhrn pre línie: kap. 2 desať zistení, kap. 3 čo sa môže stratiť (C1–C48), kap. 4 čo z plánu neplatí, kap. 5 rozpory, kap. 6 zmeny zadaní (už zapracované).
   Podrobnosti v častiach v tom istom priečinku: audit-1-mapa.md (vstupy hlavnej obrazovky, externé vstupy X1–X23, spúšťače v Nastaveniach S1–S30),
   audit-2-presun.md (funkcie MainActivity podľa kariet, zdieľaný stav, riziká B1–B16), audit-3-plan.md (plán proti kódu; kap. B kľúčové voľby, kap. C poistka),
   audit-4-mazanie-dialogy.md (všetky cesty mazania, dialógy), audit-5-texty.md (texty). Otázky Q1–Q10 z kap. 7 sú ROZHODNUTÉ v rozhodnutia-ui.md (A1–A10).
3. <scratchpad>/plan-wt/docs/navrhy/2026-12/ux/plan-kritika.md — oponentúra (Z1–Z3, D1–D14, d1–d8).
4. <scratchpad>/plan-wt/docs/navrhy/2026-12/ux/plan-etapy.md — realizačný plán (kap. 1 cieľový stav, 1.4 tabuľka „dnes → potom", 2.2 návrh kariet, etapy).
   Čísla riadkov v pláne sú spred línií 0.68 — neplatia, ber ich z auditu alebo si ich nájdi.

## Železné pravidlá (porušenie = práca sa nezlúči)
1. people.db, faces.db, extras.db a family.db sú nenahraditeľné. ŽIADNA zmena Room entít ani verzie databázy.
   `git status --short app/schemas` musí ostať prázdny. Nový stav ukladaj do SharedPreferences.
2. Zamknuté a vylúčené priečinky sa NIKDY nezobrazujú, nespracúvajú ani neposielajú. Každý nový zoznam, pás,
   počet alebo čip musí prejsť spoločným filtrom viditeľnosti (helpers/Visibility.kt, faces/FaceVisibility.kt).
3. Nič nesmie bežať trvalo na pozadí. Karty čítajú hotové dáta len pri zobrazení a s brzdou. Žiadne nové knižnice.
4. Jednotné ovládanie: dlhé podržanie = výber; mazanie cez Kôš + ConfirmationDialog; šípka späť; setupEdgeToEdge;
   updateTextColors; dialógy LEN cez getAlertDialogBuilder + setupDialogStuff. Slovník: Spracovanie knižnice,
   Ľudia / osoba / tvár, Dokumenty, Pohyblivé fotky, Spomienky, Miesta, Podobné a duplikáty, Kôš, Server pre PC,
   Sféra, Prepojený telefón. Karty: Fotky · Priečinky · Hľadať · Viac. Texty po slovensky, tykanie, úvodzovky „…".
5. android.nonTransitiveRClass=true → zdroje z commons ako org.fossify.commons.R.…; RecyclerView vo fast-scrolleri
   musí mať app:layoutManager v XML; isMinifyEnabled / isShrinkResources ostávajú false.
6. NEMEŇ: gradle.properties (verzia), app/src/main/assets/changelog.html, app/detekt-baseline.xml,
   lint-baseline.xml, .github/. Text do zoznamu zmien vráť vo výsledku (pole changelog). Detekt musí prejsť úpravou
   kódu (krátke funkcie, riadok ≤ 120 znakov, žiadne prázdne catch bez mena `ignored`), nie baseline.
7. **Nič sa nesmie stratiť.** Každý vstup a každá funkcia z dnešnej appky musí mať po zmene svoje miesto
   (tabuľka 1.4 plánu + audit). Čo presúvaš, presúvaj — nepíš nanovo. Správanie mimo zadania sa nemení.
8. Externé vstupy musia prežiť: výber pre inú appku (PICK, GET_CONTENT), SET_WALLPAPER, VIEW, EDIT, REVIEW,
   widget, odkaz na priečinok na ploche, notifikácie, dialóg z PC pri onResume, `galeriaplus://family/pair`.
9. Nové texty daj do VLASTNÉHO súboru línie app/src/main/res/values/strings_<kľúč línie>.xml (existujúce upravuj
   na mieste). Texty Galérie+ sú v `values/strings_*.xml` (slovensky ako predvolené), nie v values-sk.
   Výnimka: PREPIS textu z knižnice commons (rovnaký kľúč) patrí do `values-sk/strings_commons_sk.xml` – na slovenskom
   telefóne vyhráva `values-sk` z knižnice nad `values` appky. Do `values/` ho pridaj len vtedy, keď appka ten kľúč
   vo `values/` už má. Inak ostáva anglický text knižnice.

## Poistka (testy z 0.68, musia ostať zelené a rásť s tebou)
- Statické testy pravidiel: app/src/test/kotlin/org/fossify/gallery/conventions/ (bežia vždy).
- Dymové testy obrazoviek na Robolectricu: app/src/test/kotlin/org/fossify/gallery/ui/ (bežia len s `-Pui`).
- Popis: docs/testy/poistka.md. Ku každej zmene navigácie uprav tabuľky (LaunchTable, NavigationMap, FunctionMap)
  a pridaj dymový test. Zoznamy výnimiek v statických testoch smieš len skracovať, nie predlžovať.
- Dymové testy bežia v DVOCH režimoch. Variant `fossDebug` má balík `sk.havrila.galeria.debug` = **skúšobná kópia**
  (`safety/TestCopy`: upozornenie namiesto uvítania, bez rodinného prepojenia, bez aktualizácií, automatické
  spracovanie predvolene vypnuté). Variant `fossRelease` má balík `sk.havrila.galeria` = **ostrá appka**, tú používa Lukáš. Test, ktorého
  očakávanie závisí od režimu, rieš cez `Assume` podľa `TestCopy.isLive(packageName)` (vzor `ui/ModeSmokeTest.kt`);
  nikdy neoslabuj kontrolu len preto, aby prešla v kópii. Cesty ostrej appky musia byť pokryté.

## Git
- Pracuješ VÝHRADNE vo vlastnej pracovnej kópii <scratchpad>/wt69/<kľúč> na vetve uvedenej v zadaní.
  Prvý krok línie ju vytvorí: `git -C /home/user/gallery fetch origin rel-0.69` a
  `git -C /home/user/gallery worktree add -b <vetva> <scratchpad>/wt69/<kľúč> origin/rel-0.69` (ak už existuje, použi ju).
- V /home/user/gallery NIČ nemeň (žiadny checkout, commit, stash, reset). Nepushuj do main, rel-0.68 ani rel-0.69.
  Neotváraj PR.
- Commituj po logických celkoch, po slovensky. Správu ukonči riadkami atribúcie, ktoré máš vo svojich pokynoch
  (Co-Authored-By… a Claude-Session…); ak žiadne nemáš, použi
  `Claude-Session: https://claude.ai/code/session_01Thkrk83GD5qsdqS5eb2nne`. Žiadne iné označenie modelu v kóde
  ani v správach.
- Po každom overenom celku `git push -u origin <vetva>` (pri sieťovej chybe opakuj až 4× s odstupom).

## Prostredie a overovanie
- Linux kontajner, 4 jadrá, 15 GB RAM, bez emulátora a bez telefónu. Android SDK /opt/android-sdk.
- Gradle VÝHRADNE cez `<scratchpad>/tools/gw.sh <pracovná kópia> <úlohy…>` (drží zámok – naraz stavia len jeden agent; beh môže
  čakať aj desiatky minút; vypíše chyby a posledný riadok `gw.sh: exit=<kód> log=<súbor>`). Spúšťaj ho v nástroji
  Bash s `run_in_background: true` a potom čakaj BLOKUJÚCO jedným príkazom Bash:
  `until grep -q 'gw.sh: exit=' <súbor výstupu>; do sleep 15; done; tail -30 <súbor výstupu>` (ak príkaz vyprší,
  zopakuj ho). NEPOUŽÍVAJ nástroj Monitor a NIKDY nenapíš správu bez volania nástroja, kým nie je všetko overené,
  commitnuté a pushnuté – správa bez nástroja („čakám na výsledok") ukončí tvoju prácu a zmeny ostanú necommitnuté.
  NIKDY nespúšťaj ten istý beh druhý raz, kým prvý čaká.
  Počas práce `:app:compileFossDebugKotlin` a cielené testy, spájaj úlohy do jedného volania.
  Na konci POSLEDNÉHO kroku línie RAZ: `:app:testFossDebugUnitTest :app:detekt :app:lintFossDebug`, potom
  `:app:testFossDebugUnitTest -Pui --tests 'org.fossify.gallery.ui.*'` (režim skúšobnej kópie) a potom
  `:app:testFossReleaseUnitTest -Pui -Pandroid.onlyEnableUnitTestForTheTestedBuildType=false --tests 'org.fossify.gallery.ui.*'`
  (režim ostrej appky; úloha existuje len s týmto prepínačom – AGP 9; výsledky v
  app/build/test-results/testFossReleaseUnitTest/) — všetko exit=0. Do výsledku napíš počty testov z oboch behov.
- Ku každej zmene logiky unit test (čistá logika oddelená od Androidu). Ku každej zmene obrazovky dymový test.
- Čo sa nedá overiť bez telefónu, napíš do not_verified – nevymýšľaj si, že to funguje.

## Výsledok kroku
Vráť štruktúrovaný výsledok: vetva, posledný commit (plné SHA, pushnuté), čo je hotové (po položkách zadania),
čo si neurobil a prečo, výsledky overenia (príkaz → exit), not_verified, riziká, a pole changelog
(vety pre používateľa po slovensky, bez technických detailov).
