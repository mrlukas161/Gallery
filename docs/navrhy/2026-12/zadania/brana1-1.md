# Línia „brana1", krok 1 z 2 – opravy po krížovej kontrole: Sféra v appke a skúšobná kópia

Vetva `fix068b-brana1`, pracovná kópia `<scratchpad>/wt/brana1` (základ `origin/rel-0.68`, hlava f53a47428 alebo novšia).
Záverečná krížová kontrola 0.68 (pohľady „Sféra" a „rodina") potvrdila 4 nálezy. Sú celé (scenár, dôkaz, overenie,
návrh opravy) v `<scratchpad>/zadania/nalezy-brana1.json` – PREČÍTAJ ICH CELÉ, každý si najprv over v kóde.
Tento krok rieši časť v appke (`app/src/main/...`); krok 2 rieši jadro skladača (`app/spherecore`).

Rozhodnutia vedúceho (záväzné):

## 1. Sféra 0.68 ponúka len objektívy 0,6× a 1× (nález sfera-1)
Dôvod: zložená guľa má najviac 8192 px na šírku (`SphereStitchService.outWidthForDevice`) a toľko detailu zachytí už
hlavný objektív; 2× a tele (104–238 záberov) nepridajú ostrosť, len čas, a skladač ich nemusí udržať v pamäti.
Vrátia sa s väčším výstupom („Sféra HD", po 0.68).
- V `sphere/SphereLenses.kt` pridaj konštantu (napr. `const val LONG_LENSES = false`) s komentárom, prečo, a parameter
  `longLenses: Boolean = LONG_LENSES` do `chips(...)`: čipy 2× a tele sa pridajú len pri `longLenses == true`.
  NIČ z kódu 2×/tele nemaž (teleRatio, LONG_ZOOM, text `sfera_c_plan_long`, CameraGate…) – má ostať pripravený.
- Over v `SphereCaptureActivity`, že čipy, ktoré `chips()` nevráti, sú naozaj skryté (GONE) a že zapamätaná voľba
  „2x"/„tele" v preferenciách (PREF_LENS) sa bez pádu vráti na 1× (`SphereLenses.pick`).
- Testy `SphereLensesTest`: doterajšie testy plného telefónu nech volajú `longLenses = true` (logika ostáva
  overená), nový test: predvolene vráti len „uw" + „1x"; `pick(chips, "2x")` a `pick(chips, "tele")` → 1×.

## 2. Ponuka „Rozrobená guľa" nesmie siahnuť na reláciu, ktorá sa práve skladá (nález sfera-2)
- `SphereCaptureActivity.onCreate`: keď `SphereStitchService.state is Running`, ukáž obrazovku výsledku
  (`showResult()`) aj bez `EXTRA_SHOW_RESULT` – počas skladania sa fotoaparát neotvára (nová guľa by sa po „Hotovo"
  aj tak nezačala skladať, lebo `SphereStitchService.start` pri behu ticho skončí). Text pod priebehom
  (`sfera_c_result_note`, „Skladanie pokračuje aj na pozadí.") doplň pravdivou vetou, že novú guľu možno začať,
  keď skladanie dobehne (uprav existujúci text na mieste).
- `offerResume`: zo zoznamu vylúč priečinok relácie v stave Running aj Done (Done sa nastaví skôr, než sa zapíše
  `stitched.txt`) – `SphereStore.findResumable(context, exclude)` parameter už má. Podmienku over ešte raz na hlavnom
  vlákne tesne pred zobrazením dialógu (skladanie mohlo medzitým začať) a ešte raz v obsluhe „Zahodiť" (ak sa
  relácia medzitým skladá, nemaž ju).
- Rozhodovanie daj do čistej funkcie (bez Androidu) a otestuj: Running(dir) → dir vylúčený; Done(dir) → vylúčený;
  Idle/Failed → nič vylúčené (zlyhanú reláciu ponúknuť treba).
- Poistku v skladači (nečitateľný záber pri prelínaní, prázdne plátno) rieši krok 2 – tu ju nerob.

## 3. Pravdivá hláška pri nedostatku pamäte (nález sfera-1, text)
`sphere_stitch_err_memory` („…Zatvor ostatné appky a skús to znova.") radí niečo, čo pri limite pamäte appky
nepomôže. Prepíš ho pravdivo a užitočne: zábery ostali uložené; pomôže zavrieť a znova otvoriť Galériu+ a guľu
doskladať z ponuky „Rozrobená guľa" (over si presné znenie tlačidla v dialógu a použi ho v „…"); ak nepomôže,
nasnímať guľu s menej bodmi. Over, čo sa do `Failure.MEMORY` naozaj mapuje (`SphereStitchMessages`): ak natívny
nedostatok pamäte OpenCV (CvException „Insufficient memory" / `std::bad_alloc`) padá do GENERIC, namapuj ho tiež
na MEMORY (čistá funkcia + test v `SphereStitchMessagesTest`).

## 4. Skúšobná kópia sa neprepája s iným telefónom (nález rodina-1 + rozšírenie vedúceho)
Skúšobnú kópiu (`sk.havrila.galeria.debug`, „Galéria+ skúška") dostane Lukáš na vyskúšanie vedľa ostrej appky.
Nesmie zapisovať do ostrej Galérie+ na druhom telefóne.
- `safety/TestCopy.kt`: `fun allowsFamily(packageId: String): Boolean = isLive(packageId)` + test v `TestCopyTest`
  (ostrá → true, `.debug` → false, prázdne → false).
- `family/PairingActivity`: v kópii hneď v `onCreate` ukáž vysvetlenie (dialóg podľa pravidiel:
  `getAlertDialogBuilder` + `setupDialogStuff`, nezrušiteľný, po potvrdení `finish()`), nespracuj odkaz
  (`handleLink`) a v `onResume`/`onPause` nespúšťaj server ani NSD (pozor na symetriu acquire/release).
  Text do `strings_skuska.xml`, napr.: „V skúšobnej kópii sa telefóny neprepájajú – zmeny osôb by sa zapísali
  do ostrej Galérie+ na druhom telefóne."
- ROZŠÍRENIE: over, čo sa stane, keď si Lukáš do kópie OBNOVÍ ZÁLOHU ostrej appky (family.db je v zálohe –
  `safety/DbFiles.BACKED_UP`; kľúče páru sú mimo zálohy, pozri `FamilyStore.needsRepairing` a `FamilyKeys`).
  Kópia by potom mala rovnaké ID zariadenia ako ostrá appka a zoznam prepojených telefónov. Prejdi všetky cesty,
  ktorými rodinné prepojenie niečo POŠLE alebo PRIJME (FamilyServer.acquire pre každého vlastníka, FamilyAutoSync,
  FamilySchedule, FamilySync/OpExchange/FamilyClient, FamilySend, BundleTransfer, FamilyDiscovery/NSD, tlačidlá
  synchronizácie a „Poslať" v Ľuďoch) a zabezpeč, že v kópii je sieťová časť prepojenia úplne nečinná – ideálne
  jednou podmienkou na čo najnižšom spoločnom mieste (napr. tam, kde sa zisťuje, či sú prepojené telefóny / spúšťa
  server), nie desiatimi `if` po kóde. Lokálne dáta (osoby, op-log v kópii) nechaj fungovať. Ostrá appka sa
  NESMIE zmeniť ani o riadok správania (`allowsFamily` je pre ňu vždy true) – doplň test, ktorý to drží.
- `SettingsActivity.kt` NEMEŇ (upravuje ho súbežne iná línia): položka „Prepojiť telefón" ostane a v kópii
  povedie na vysvetlenie.
- Do `skuska_notice_message` doplň krátku pravdivú vetu, že kópia sa s iným telefónom neprepája.
- `app/schemas` a entity family.db sa nemenia (železné pravidlo 1).

## Hranice
- Nemeň: `SettingsActivity.kt`, `MainActivity.kt`, `SearchActivity.kt`, `SearchScreen.kt`, `MediaActivity.kt`,
  `ViewPagerActivity.kt`, adaptéry, `app/src/main/res/values-sk/`, `activity_pairing.xml`, `app/build.gradle.kts`,
  `gradle/libs.versions.toml`, testy v balíkoch `conventions` a `ui`, nič v `app/spherecore` (to je krok 2).
- Nové texty Sféry daj do existujúcich `strings_sfera_capture.xml` / `strings_sfera_viewer.xml`, texty kópie do
  `strings_skuska.xml`.
- Overenie tohto kroku: `:app:compileFossDebugKotlin` + cielené testy
  (`--tests 'org.fossify.gallery.sphere.*' --tests 'org.fossify.gallery.safety.*' --tests 'org.fossify.gallery.family.*'`).

## Vo výsledku uveď
Pre každý nález: čo si overil, čo si zmenil, test. Pri bode 4 zoznam všetkých ciest odosielania/prijímania a kde je
podmienka. Do `not_verified` všetko, čo treba vyskúšať na telefóne. Do `changelog` vety pre používateľa.
