**Nezlučovať bez výslovného súhlasu Lukáša** – zlúčenie do `main` spúšťa vydanie (build-apk.yml).

## Čo je vo vetve
Verzia 0.68.0 (kód 94) nad 0.67.4:
- **Sféra:** hlavný objektív a viac bodov (výber 0,6× / 1×, hustota Štandard / Detailná), prehliadač s oveľa menším roztiahnutím okrajov, presnejšie skladanie s menšou spotrebou pamäte, oznámenie pri zlyhaní skladania, prepínač zvuku spúšte. Objektívy 2× a tele sú naprogramované, ale skryté do väčšieho výstupu (0.69).
- **Hľadanie predmetov po slovensky:** slovník 3 325 hesiel so skloňovanými tvarmi, isté výsledky / „Menej isté" / „Zobraziť ďalšie", „Nájsť podobné fotky".
- **Spracovanie knižnice:** najnovšie fotky prvé, denný limit Androidu (6 h) ako pokojné oznámenie s pravdivým pokračovaním, bežiace spracovanie pokračuje na nabíjačke aj so zhasnutou obrazovkou, „Zastaviť" a vypnutie automatického spracovania naozaj zastavia.
- **Opravy z celkovej revízie:** súkromie (zamknuté a vylúčené priečinky), zálohy, rodinné prepojenie, Server pre PC a web, Fotoaparát pre PC.
- **Texty:** tykanie, jednotný slovník, úvodzovky „…".
- **Skúšobná kópia** (`sk.havrila.galeria.debug`, „Galéria+ skúška"): vlastné dáta, nespúšťa spracovanie, neprepája sa a neaktualizuje sa.
- **Poistka:** statické testy zvyklostí a dymové testy obrazoviek (Robolectric, `-Pui`) v režime skúšobnej kópie aj ostrej appky – návod v `docs/testy/poistka.md`.

## Ako sa to overovalo
- 10 okruhov opráv, každý s nezávislou kontrolou rozdielu; zlúčený strom prešla v šiestich kolách krížová kontrola (každý nález potvrdil druhý overovateľ): 15 nálezov v kóde opravili 4 kolá opráv (brana1–brana4), posledné kolo už v kóde nenašlo nič a 6 nepresných viet v zozname zmien je prepísaných.
- Finálny strom `796bd5fdc`: kompilácia, 1 020 unit testov appky a 61 testov skladača Sféry (0 zlyhaní), dymové testy obrazoviek v režime skúšobnej kópie aj ostrej appky (v každom 118 prípadov: 72 vykonaných, 0 zlyhaní, 46 zámerne preskočených – 42 opakovaní jednorazovej kontroly zoznamu aktivít, `EditActivity` a 3 testy druhého režimu), detekt, lint.
- S JDK 17 (ako CI): `assembleFossRelease` a `assembleFossDebug` na `796bd5fdc`; `testFossDebugUnitTest` (1 020 / 0), `detekt`, `lintFossDebug` a `kspFossDebugKotlin` na predchodcovi `2c765834b`, od ktorého sa finálny strom líši len textom v `changelog.html`.
- Room: `app/schemas` bez zmeny, žiadna zmena entít ani verzií databáz.
- Bez telefónu sa nedalo overiť správanie na zariadení (fotoaparát, oznámenia, limit služby na pozadí) – zoznam je v podkladoch na vetve `plan-0.69` (`docs/navrhy/2026-12/zlucenie/neoverene.md`).

## Poznámky k vydaniu
- GitHub Actions sú v repozitári momentálne vypnuté (posledný beh 14. 11. 2026) – bez nich zlúčenie do `main` nič nepostaví. Vydanie 0.67.4 z 26. 11. vytvoril priamo účet vlastníka, nie Actions.
- Zostavenie vydania je nacvičené lokálne s JDK 17 (`assembleFossRelease`).

🤖 Generated with [Claude Code](https://claude.com/claude-code)

https://claude.ai/code/session_01Thkrk83GD5qsdqS5eb2nne
