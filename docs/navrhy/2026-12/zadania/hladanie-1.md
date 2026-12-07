# Línia HĽADANIE — krok 1 (jadro: aby „mikroskop" našiel mikroskop)
Kľúč línie: `hladanie` · vetva: `fix068b-hladanie` · pracovná kópia: <scratchpad>/wt/hladanie (tento krok ju vytvorí).

Podklad (prečítaj celý): <scratchpad>/plan-wt/docs/navrhy/2026-12/diagnozy/hladanie-cesta.md. Prvé merania: <scratchpad>/diag/benchmark/vysledky.md a
<scratchpad>/diag/benchmark/results/*.json (meranie ešte beží; čo tam je, je zmerané na Caltech-256 so slovenskými dopytmi:
dnešná appka pre „mikroskop" R@10 = 0, správna fotka až na 30. mieste; viacjazyčný textový model nad TÝMI ISTÝMI
vektormi R@10 = 0,8). Nález 7 z kontroly: <scratchpad>/zadania/nalezy-hladanie.json.
Tvoje súbory: helpers/SmartSearch.kt, helpers/SearchTerms.kt, clip/ClipSearch.kt, clip/SkEnDict.kt, clip/ClipEncoder.kt
(len textová časť), clip/ClipModels.kt, clip/ClipMlModels.kt, testy. SearchActivity.kt a MediaActivity.kt uprav len
tak, aby fungovali s novým výsledkom (obrazovku dorobí krok 2). IndexingService a indexery patria línii spracovanie.

Lukáš: „vyhľadávanie podľa predmetu veľmi nefunguje… hľadal som fotky s mikroskopom a nenašiel som".

Urob:
1. **Výsledok hľadania po častiach.** SmartSearch dnes vráti jednu množinu ciest a akákoľvek presná zhoda (meno
   osoby, text na fotke, QR) hľadanie podľa popisu úplne vypne. Nový výsledok: presné zhody (s druhom: osoba / text
   na fotke / QR) a ZVLÁŠŤ zhody podľa popisu ako zoradený zoznam (cesta + podobnosť), plus stav
   (pozri bod 6). Podľa popisu sa hľadá vždy, keď je to možné — aj keď existujú presné zhody.
2. **Poradie a výber.** Zhody podľa popisu ostávajú zoradené podľa podobnosti (dnes sa poradie zahodí). Prvých N
   (40) sa vyberá až PO filtri viditeľnosti a — pri hľadaní v otvorenom priečinku — po zúžení na priečinok.
3. **Slovník SK → EN** (clip/SkEnDict.kt má 345 hesiel; 85 % bežných predmetov nepreloží). Rozšír ho na aspoň
   3 000 bežných podstatných mien a slovných spojení (predmety v domácnosti, náradie, prístroje, oblečenie, jedlo,
   zvieratá, rastliny, doprava, stavby, príroda, šport, hudba, škola, práca, zdravie, deti, počasie, farby,
   činnosti ako „bicyklovanie", „plávanie"), vrátane mikroskop, ďalekohľad, kalkulačka, lyžica, žiarovka…
   Ulož ako textový súbor v assets (napr. assets/clip/sk_en.tsv: kľúč bez diakritiky malými písmenami → anglicky),
   načítaj lenivo. Kvalita: žiadne duplicitné kľúče s rôznym významom bez rozmyslu, viacvýznamové slová preklad
   najbežnejším obrazovým významom. Predložky a spojky prelož (na → on, pri → near, s/so → with, v/vo → in,
   pod → under, pred → in front of, za → behind, a → and) namiesto zahodenia alebo ponechania slovenského slova.
4. **Skloňovanie.** „s mikroskopom", „mikroskopy", „kalkulačkou", „lyžice", „psa" musia nájsť heslo. Sprav ľahký
   slovenský stemmer (presná zhoda → odtrhnutie pádových koncoviek a skúšanie základných tvarov), nepravidelné tvary
   daj priamo do slovníka. Pokry testami aspoň 60 tvarov vrátane dopytov z <scratchpad>/diag/benchmark/queries.py.
5. **Diakritika a nepreložené slová.** Text pre anglický CLIP sa dnes čistí `[^a-z0-9 ]` → medzera, čo zo
   slovenského slova spraví trosky („ďalekohľad" → „ale koh ad"). Diakritiku najprv odstráň (NFD), až potom čisti.
   Vráť zoznam slov dopytu, ktoré slovník nepozná (pre stav v bode 6).
6. **Stav hľadania podľa popisu** ako hodnota vo výsledku (obrazovku spraví krok 2): model chýba · index prázdny ·
   spracovaných X z N povolených fotiek · nepreložené slová · použitý slovenský (viacjazyčný) model áno/nie.
   ClipSearch dnes pri chýbajúcom modeli ticho vráti prázdny zoznam a výnimky pohltí — rozlíš dôvody.
   Celok N počítaj len z povolených priečinkov (IndexScope / Visibility), nie z celého MediaStore.
7. **Kedy ktorý textový model.** Ak sú všetky významové slová v slovníku → anglický text do pôvodného modelu.
   Ak nie a je stiahnutý viacjazyčný model (clip_ml) → použi ten (aj keď prepínač nebol ručne zapnutý).
   Ak nie je → použi, čo je, a nepreložené slová oznám v stave.
8. **Nález 7**: dopyt sa nesmie deliť na bodkách a pomlčkách („alza.sk", dátumy, čísla faktúr vracajú kopu
   nesúvisiacich fotiek s QR) — podľa poľa `fix`.
9. **Adresy modelov** (clip/ClipModels.kt): prvá adresa (IacobIonut01/Gallery) už vracia 401; ostala záloha
   immich-app/ViT-B-32__openai. Over dostupnosť oboch (curl -sI; huggingface.co je v tomto kontajneri povolený),
   mŕtvu adresu vyraď alebo daj až za funkčnú, pripni adresy na konkrétnu revíziu (commit) a doplň kontrolu
   SHA-256 stiahnutého súboru. Existujúce nainštalované modely sa nesmú zahodiť ani sťahovať znova.
   Pozor na kompatibilitu: vektory fotiek v clip.db vznikli obrazovým modelom, ktorý je v telefóne; textový model
   musí byť z toho istého páru (OpenAI ViT-B/32).
Šablónu vety pre model („a photo of …") a zmenu prahu 0,23 zatiaľ NErob — rozhodne sa podľa merania v kroku 2.

Overenie: testy čistej logiky (stemmer, slovník, delenie dopytu, výber modelu, zoradenie a výber po filtri),
kompilácia a cielené testy (celé testy, detekt a lint až v kroku 2), commit, push.
