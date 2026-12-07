# Slovník SK→EN po kroku 1 (46ff2fd94) a pravidlo zobrazenia – meranie 7. 12. 2026

## Záver (10 riadkov)
1. ZMERANÉ, predmety (Caltech, 60 dopytov, mAP): starý slovník 0.67 **0,149** → nový **0,838** = anglický strop **0,838**; bez diakritiky rovnako 0,838 (starý 0,183).
2. ZMERANÉ, scény (COCO, 79 dopytov): starý **0,334** → nový **0,523** = strop **0,523**; frázy (8): 0,298 → 0,432 (strop 0,417).
3. ZMERANÉ, skloňované tvary (199 tvarov + to isté bez diakritiky): predmety 0,027 → **0,826** (strop 0,843), scény 0,113 → **0,510** (strop 0,516); s doplnkami 0,844 / 0,519 = strop.
4. Pozor: základné tvary testovacích dopytov sú v SkEnDictTest (slovník bol na ne ladený), preto „nový = strop" nie je nezávislý dôkaz; nezávislejšie sú tvary a zoznam 523 bežných slov.
5. Zlyháva úplne (slovo nepreložené, AP < 0,01): **3 tvary** (slúchadiel, špagiet, oviec) = 6 z 538 rôznych dopytov; žiadny základný tvar. Ďalších 26 tvarov (52 dopytov) je mierne pod stropom (−0,01 až −0,16; predložka alebo synonymum).
6. Bežné slová (523 rôznych): **9 nepreložených (1,7 %)**, ~15 s iným významom (šteňa→„wall", zámok→castle, myš→vždy počítačová, pracovné rukavice→„study room gloves", „X na Y"→„on"…). Doplnkové sondy (88 menej bežných slov): 65 nepreložených.
7. `sk_en_doplnky.tsv`: **116 hesiel**, po ich pridaní dump test (kód appky): 0 nepreložených v testoch, v 523 slovách aj v 88 sondách.
8. ZMERANÉ: dnešné pravidlo (≥ 0,23, top 40) pri dobrom preklade nefiltruje nič – pri hľadaní predmetu, ktorý v knižnici nie je, ukáže 38 z 40 (3 000 fotiek); celý rozsah T 0,21–0,25 / F 0,19–0,22 zo zadania je ako prah nepoužiteľný.
9. **Odporúčané pravidlo:** isté = skóre ≥ **0,28**; ak ich je < **12**, doplniť najlepšie ďalšie so skóre ≥ **0,25** pod „Menej isté"; spolu najviac **40**. Zmerané (3 000): úplnosť 0,43, presnosť 0,73, 13,8 zobrazených, 1,4 % dopytov bez správnej, odpad 9,2 (z toho isté 1,3). Odhad 30 000: odpad 16 (isté 9).
10. **Záloha:** jediná konštanta CLIP_MIN_COS 0,23 → **0,27**, top 40 bez doplnenia (úplnosť 0,44, presnosť 0,76, 5,4 % bez správnej; odpad 3,5, odhad 30 000: 18). Z-skóre nie je výrazne lepšie (rovnaká úplnosť pri rovnakom odpade), neodporúčam ho.

## Ako sa meralo
- **Preklad = skutočný kód appky.** Dočasný JVM test `MeranieDumpTest.kt` (kópia tu; v odpojenej pracovnej kópii 46ff2fd94, spustený
  `gw.sh … :app:testFossDebugUnitTest --tests '*MeranieDumpTest*'`, BUILD SUCCESSFUL; pracovná kópia potom odstránená, nič necommitnuté)
  volá to isté ako `ClipSearch.searchIn`: `SkEnDictionary(parse(sk_en.tsv)).translate(q) { slovo celé v CLIP vocab }` a potom
  `cleanClipText` z `ClipEncoder.tokenize`. Výstup: `preklady.tsv` (dopyt, text pre CLIP, nepreložené slová, text pred čistením),
  `preklady_s_doplnkami.tsv` (to isté so slovníkom = doplnky + sk_en.tsv).
- Pomocný Python port (`port068.py`) slúžil len na rýchle iterovanie; s výstupom dump testu sa zhoduje na všetkých 1 097 dopytoch (0 rozdielov).
- Dopyty (`gen_dopyty.py`, `tvary.py`, `slova400.py` → `dopyty.txt`, `dopyty_meta.tsv`): 148 dopytov z queries.py (60 + 80 + 8 fráz; v COCO
  meta je 79 kategórií), každý aj bez diakritiky; **203 skloňovaných tvarov** (ručne, napr. „s mikroskopom", „psa", „na pláži", „slúchadiel")
  + to isté bez diakritiky; 526 bežných slov (523 rôznych) v 17 kategóriách s očakávaným anglickým výrazom; 88 doplnkových sond.
- Metriky (`eval_slovnik.py`): ako bench2.py (AP, R@10, P@10, R@50), vektory `results/vec_vitb32_{caltech,coco}_app.npy`, textový model
  `models/vitb32/textual/model.onnx` (2 vlákna), tokenizácia clip_tok/clip_ref. Starý slovník = `clip_ref.translate` nad SkEnDict.kt
  z v0.67.4 (345 hesiel; zhodný s tým, čo meral bench2 ako sk_appka_SkEnDict – 0,149 / 0,334 sedí).

## Úloha 1 – tabuľka (ZMERANÉ, mAP a R@10/P@10/R@50)

| sada | podoba dopytu | n | starý 0.67 mAP | nový mAP | nový+doplnky mAP | strop EN mAP | starý R@10 | nový R@10 | nový P@10 | nový R@50 | strop R@10 | strop P@10 | strop R@50 |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| caltech | s diakritikou | 60 | 0.149 | 0.838 | 0.838 | 0.838 | 0.145 | 0.858 | 0.788 | 0.938 | 0.856 | 0.787 | 0.938 |
| caltech | bez diakritiky | 60 | 0.183 | 0.838 | 0.838 | 0.838 | 0.178 | 0.858 | 0.788 | 0.938 | 0.856 | 0.787 | 0.938 |
| caltech | skloňované | 105 | 0.027 | 0.826 | 0.844 | 0.843 | 0.026 | 0.841 | 0.778 | 0.918 | 0.861 | 0.797 | 0.936 |
| caltech | skloňované bez diakr. | 105 | 0.060 | 0.826 | 0.844 | 0.843 | 0.058 | 0.841 | 0.778 | 0.918 | 0.861 | 0.797 | 0.936 |
| coco | s diakritikou | 79 | 0.334 | 0.523 | 0.523 | 0.523 | 0.447 | 0.762 | 0.761 | 0.629 | 0.766 | 0.765 | 0.629 |
| coco | bez diakritiky | 79 | 0.334 | 0.523 | 0.523 | 0.523 | 0.446 | 0.762 | 0.761 | 0.629 | 0.766 | 0.765 | 0.629 |
| coco | skloňované | 94 | 0.113 | 0.510 | 0.519 | 0.516 | 0.157 | 0.763 | 0.762 | 0.626 | 0.772 | 0.770 | 0.634 |
| coco | skloňované bez diakr. | 94 | 0.110 | 0.510 | 0.519 | 0.516 | 0.145 | 0.763 | 0.762 | 0.626 | 0.772 | 0.770 | 0.634 |
| coco frázy | s diakritikou | 8 | 0.298 | 0.432 | 0.432 | 0.417 | 0.363 | 0.565 | 0.562 | 0.530 | 0.540 | 0.537 | 0.518 |
| coco frázy | bez diakritiky | 8 | 0.292 | 0.432 | 0.432 | 0.417 | 0.325 | 0.565 | 0.562 | 0.530 | 0.540 | 0.537 | 0.518 |
| coco frázy | skloňované | 4 | 0.188 | 0.461 | 0.461 | 0.454 | 0.250 | 0.600 | 0.600 | 0.572 | 0.550 | 0.550 | 0.563 |
| coco frázy | skloňované bez diakr. | 4 | 0.193 | 0.461 | 0.461 | 0.454 | 0.275 | 0.600 | 0.600 | 0.572 | 0.550 | 0.550 | 0.563 |

(„strop EN" pri tvaroch = anglický ekvivalent pôvodného dopytu; „mAP" predmetov/scén je bez fráz ako v bench2.)

**Predložky (ZMERANÉ, `predlozky.py`):** 52 tvarov začínajúcich predložkou („s mikroskopom" → „with microscope"): mAP 0,699 s predložkou
vs 0,700 bez nej; 16 lepších, 20 horších. Vyhadzovať úvodnú predložku sa neoplatí – nechať, ako je.

## Úloha 1 – dopyty horšie než strop alebo nepreložené (ZMERANÉ, úplný zoznam `horsie.tsv`, 58 riadkov = 29 tvarov × s/bez diakritiky)

| dopyt | text pre CLIP | AP nový | AP strop | príčina | oprava |
|---|---|---|---|---|---|
| slúchadiel / sluchadiel | sluchadiel | 0,003 | 0,989 | 2. p. mn. č. s vloženým -ie- (slúchadlo) | `sluchadiel⇥headphones` (v doplnkoch) + pravidlo A nižšie |
| špagiet / spagiet | spagiet | 0,008 | 0,882 | to isté (špagety) | `spagiet⇥spaghetti` + pravidlo A |
| oviec | oviec | 0,009 | 0,834 | to isté (ovca) | `oviec⇥sheep` + pravidlo A |
| v chladničke | in refrigerator | 0,686 / 0,369 | 0,844 / 0,488 | predložka „in" (CLIP hľadá vnútro chladničky) | nič; predložky v priemere neškodia (viď vyššie) |
| so šarkanom | with kite | 0,715 | 0,811 | predložka | nič |
| na klávesnici (Caltech) | on keyboard | 0,671 | 0,753 | predložka | nič (základný tvar „keyboard" má 0,778, na COCO „on keyboard" 0,527 ≥ strop 0,522) |
| v autobuse | in bus | 0,669 | 0,748 | predložka (interiér autobusu) | nič |
| so psom | with dog | 0,664 | 0,733 | predložka | nič |
| kone | horses | 0,710 | 0,771 | množné číslo | nič (mačky/knihy sú v mn. č. naopak lepšie) |
| gauč, na gauči | sofa | 0,445 | 0,501 | synonymum (COCO má „couch") | voliteľne `gauc⇥couch` – nie je chyba, len zhoda s názvom triedy COCO |
| deti s loptou | children with ball | 0,145 | 0,195 | mn. č. | nič |
| mobil, s mobilom | mobile phone | 0,343 | 0,376 | synonymum | voliteľne `mobil⇥cell phone` (−0,03, malé) |
| v mikrovlnke, v hojdacej sieti, pod palmou, pri majáku, na lodi, s baterkou, na stoličke, s mačkou, na bicykli | predložka + … | −0,01 až −0,04 | | predložka | nič |
| bicykel pri lavičke, vlak na stanici, pizza na stole, psy na pláži | … near/on … | −0,01 až −0,02 | | „near" vs „next to", „on" vs „at the" | nič |

Opačne: 74 dopytov (37 tvarov) je o > 0,01 **lepších** než strop (napr. „mačka na posteli" → „cat on bed" +0,12, „s dáždnikom" +0,09).

### Chyby prekladu a stemmera mimo testovacích sád (dump test, 523 bežných slov + 88 sond)
1. **šteňa → „wall"**: bez diakritiky „šteňa" = „stena". Cez TSV sa to opraviť nedá (jeden kľúč). Oprava v kóde: povoliť v TSV kľúče
   s diakritikou a skúšať ich pred kľúčom bez diakritiky (`šteňa⇥puppy`, `laň⇥doe`, `luk⇥bow`, `pás⇥belt`); dopyt bez diakritiky ostane na
   kľúči bez diakritiky. Rovnaká trieda kolízií: **laň → rope** (lano), **luk → meadow** (lúka), **pás → passport** (pas), kúra → chicken.
2. **Pravidlo A pre stemmer (2. pád mn. č. s vloženým -ie-/-e-):** ak slovo končí na „ie"+spoluhláska, pridať kandidátov
   `slovo[:-3] + spoluhláska + {a, o, y, e}`: slúchadiel → sluchadl+a = sluchadla ✓, špagiet → spaget+y = spagety ✓, oviec → ovc+a = ovca ✓.
   Kandidáti idú za samotné slovo, takže existujúce heslo vyhrá. (Návrh, nezmerané v Kotline.)
3. **pracovné rukavice → „study room gloves"**: stemmer pracovne → pracovna (= pracovňa, study room). Doplnky: `pracovny⇥work`,
   `pracovne rukavice⇥work gloves`. Rovnako ostatné prídavné mená na -ná/-né, ktorých kmeň je zhodou podstatné meno.
4. **„X na Y" v zmysle účelu → „on"**: kôš na prádlo → „basket on laundry", mlynček na kávu → „mlyncek on coffee", okuliare na plávanie →
   „eyeglasses on swimming", fľaša na vodu → „bottle on water", krabica na topánky, vešiak na kabáty, kefa na vlasy. Doplnky obsahujú
   časté frázy. Všeobecné pravidlo (návrh, nezmerané): „na" + slovo v tvare 4. pádu, ktorý nie je zároveň 6. pádom (-u pri ž. r., nezmenený
   neživotný m. r. s predchádzajúcim predmetom) → „for"; riskantné, frázy sú bezpečnejšie.
5. **pohár víťaza → „glass winner"** → `pohar vitaza⇥trophy`, `vitazny pohar⇥trophy`.
6. **zámok → castle** (zámok na dverách sa nedá nájsť) → `zamok na dverach⇥door lock`, `dverovy zamok⇥door lock` (visiaci zámok už je).
7. **myš → vždy „computer mouse"**, poľná myš → „polna computer mouse" → `polna mys⇥field mouse`, `domaca mys⇥house mouse`, `biela mys⇥white mouse`
   (myška = mouse už je).
8. **šiška → donut** (kvôli COCO), borovicová šiška → „borovicova donut" → `borovicova siska`, `smrekova siska`, `jedlova siska ⇥ pine cone`.
9. **list → leaf**, list papiera → „leaf paper document" → `list papiera⇥sheet of paper`, `list zo stromu⇥leaf`.
10. **kocky → dice**, drevené/lego kocky → „wooden dice"/„lego dice" → `drevene kocky⇥wooden toy blocks`, `lego kocky⇥lego bricks`.
11. **papier → „paper document"** (existujúce heslo) kazí frázy: nožnice na papier → „scissors on paper document", stoh papiera. Návrh opravy
    existujúceho riadku `papier⇥paper` (nie je v doplnkoch, lebo mení existujúci kľúč; vplyv na hľadanie dokladov nezmeraný).
12. **maškarný ples → „maskarny ball dance"** → `maskarny ples⇥costume party`, `maskarny⇥costume`.
13. Nepreložené z 523 bežných slov: vareška, krájacia (doska), páčidlo, rybička, sneženka, stoh, šmykľavka, kemping, maškarný – všetky v doplnkoch.
14. Viacvýznamové heslá ponechané s najbežnejším obrazovým významom, doplnené jednoznačné frázy: žeriav → crane (v angličtine tiež
    dvojznačné: `stavebny zeriav⇥construction crane`, `vtak zeriav⇥crane bird`), koruna → crown (`koruna stromu⇥tree crown`, `zubna koruna`),
    pero → pen (`vtacie pero⇥feather`), banka → bank (`laboratorna banka⇥laboratory flask`), raketa → rocket (`vesmirna raketa`; tenisová raketa už je).
    Ďalšie dvojznačné bez opravy: lodičky → high heels (aj „malé lode"), aktovka → briefcase (deti: školská taška – fráza už je),
    bránka → gate (šport: goal), farba → color (paint), zajac → rabbit.
15. Nič z toho nie je chyba skloňovania pri bežných tvaroch: 60+ ďalších tvarov (domy, horách, rukami, kvetmi, mestách, svadby, narodeninách…)
    sa preložilo správne.

## Úloha 1 – doplnky slovníka
`sk_en_doplnky.tsv`: **116 hesiel** (+ 4 riadky komentárov) v rovnakom formáte ako sk_en.tsv (kľúč malými bez diakritiky ⇥ anglický výraz),
skontrolované: žiadny kľúč nie je v sk_en.tsv 46ff2fd94, žiadny duplicitný, kľúče `[a-z0-9 ]+`. Dump test so slovníkom „doplnky + sk_en.tsv":
0 nepreložených slov v testoch, v 523 bežných slovách aj v 88 sondách (ZMERANÉ). Vplyv na mAP: tvary predmetov 0,826 → 0,844, scén 0,510 → 0,519
(ZMERANÉ); pri bežných slovách mimo sád nie sú fotky, kvalita vyhľadania pre ne NEZMERANÁ (iba pokrytie).

## Úloha 2 – pravidlo zobrazenia (ZMERANÉ na 3 000 + 3 061 fotkách, vektory „app", text po preklade novým slovníkom, 147 dopytov vrátane fráz)
Metodika (`prah.py`, `prah2.py`, `prah3.py`): zobrazí sa horných `min(C, max(n≥T, min(K, n≥F)))` fotiek. *Odpad* = koľko fotiek sa zobrazí,
keď sa z knižnice vyhodia všetky správne fotky dopytu (hľadá sa niečo, čo používateľ nemá). **10× = ODHAD** pre ~30 000 fotiek: každá
nesprávna fotka má váhu 10 (rozdelenie skóre nesprávnych sa zachová, správnych je toľko isto). Úplnosť pri COCO je nízka aj preto, že triedy
majú stovky fotiek a strop je 40. Úplná mriežka: `prah_mriezka_novy.tsv` (724 riadkov), kandidáti po sadách: `prah_kandidati_novy.txt`,
kontrola s anglickým dopytom: `prah_kandidati_en_strop.txt` (čísla do ±0,002 rovnaké).

| pravidlo | mierka | úplnosť | presnosť | zobrazených | dopytov bez správnej | odpad (priem./med./p90) | z toho „isté" |
|---|---|---|---|---|---|---|---|
| dnes: ≥ 0,23, top 40 | 3 000 | 0,592 | 0,479 | 39,9 | 0 % | 37,9 / 40 / 40 | 37,9 |
| dnes: ≥ 0,23, top 40 | 30 000 odhad | 0,462 | 0,324 | 40 | 2,7 % | 40 / 40 / 40 | 40 |
| ≥ 0,23 bez stropu | 3 000 | 0,747 | 0,275 | 133 | 0 % | 103 / 76 / 204 | |
| **T 0,28, K 12, F 0,25, C 40 (odporúčané)** | 3 000 | 0,430 | 0,727 | 13,8 | 1,4 % | 9,2 / 12 / 12 | 1,3 |
| ― | 30 000 odhad | 0,366 | 0,483 | 19,3 | 4,1 % | 16,0 / 12 / 40 | 9,0 |
| T 0,27, C 40 (záloha) | 3 000 | 0,444 | 0,763 | 14,3 | 5,4 % | 3,5 / 1 / 10 | 3,5 |
| ― | 30 000 odhad | 0,414 | 0,511 | 25,0 | 5,4 % | 17,9 / 10 / 40 | 17,9 |
| T 0,28, C 40 | 3 000 | 0,343 | 0,865 | 8,9 | 10,9 % | 1,3 / 0 / 4 | 1,3 |
| T 0,27, K 24, F 0,25, C 40 | 3 000 | 0,522 | 0,607 | 23,0 | 1,4 % | 13,9 / 12 / 24 | 3,5 |
| z ≥ 4,5, K 12 (doplnok z ≥ 3,5), C 40 | 3 000 | 0,403 | 0,751 | 11,5 | 4,1 % | 6,5 / 6 / 12 | 0,9 |
| ― | 30 000 odhad | 0,375 | 0,509 | 18,9 | 4,1 % | 14,4 / 12 / 20 | 8,6 |
| z ≥ 4,0, C 40 | 3 000 | 0,390 | 0,826 | 10,5 | 5,4 % | 2,8 / 2 / 6 | 2,8 |
| skóre ≥ najlepšie − 0,02 | 3 000 | 0,259 | 0,879 | 9,2 | 1,4 % | 9,7 / 7 / 21 | |

Po sadách (odporúčané, 3 000): predmety úplnosť 0,79, presnosť 0,72, 0 % bez správnej; scény úplnosť 0,18, presnosť 0,74, 2,3 % bez správnej.

Zistenia:
- Celá mriežka zo zadania (T 0,21–0,25, K 0/12/24/48, F 0,19–0,22) dáva prakticky to isté ako dnes: nad 0,23 je pri dobrom preklade
  v priemere 133 fotiek z 3 000, takže rozhoduje len strop 40; doplnenie K/F sa nikdy neuplatní a odpad je 38–40 z 40. Po preklade
  slovníkom sú skóre vyššie, než ukazovalo `prahy.txt` (tam bol starý slovník: nesprávne p99 0,239).
- Užitočné absolútne prahy sú 0,27–0,28 (ZMERANÉ: z nesprávnych párov dopyt–fotka je pri novom preklade 0,69 % ≥ 0,25, 0,12 % ≥ 0,27, 0,04 % ≥ 0,28; p99 = 0,245).
- **z-skóre** (`z = (s − μ)/σ`, μ a σ zo skóre dopytu voči celej knižnici) pri rovnakom odpade dáva rovnakú úplnosť ako absolútny prah
  (napr. z ≥ 4,25: 0,333 / odpad 1,7 vs T 0,28: 0,343 / 1,3) – nie výrazne lepšie, len o niečo rovnomernejší odpad (p90 20 vs 40 pri 30 000).
  Ak by ho appka predsa chcela: jedným prechodom počítať popri skóre `sum += s; sumSq += s*s`, potom `μ = sum/n`, `σ = sqrt(sumSq/n − μ²)`,
  isté = `s ≥ μ + 4,5·σ`, doplnok do 12 = `s ≥ μ + 3,5·σ`, strop 40.
- **Relatívne pravidlo** (≥ najlepšie − Δ) je horšie: vždy niečo ukáže aj pri chýbajúcom predmete a úplnosť je nízka.

**Odporúčanie (presne):**
```
CLIP_SURE_COS  = 0.28f   // „isté" – zobraziť vždy (najviac CLIP_TOP_N)
CLIP_FILL_MIN  = 12      // ak je istých menej, doplniť do 12
CLIP_FILL_COS  = 0.25f   // doplnok len so skóre ≥ 0,25, pod oddeľovačom „Menej isté"
CLIP_TOP_N     = 40      // strop spolu (už dnes)
zobrazených = min(40, max(#{s ≥ 0,28}, min(12, #{s ≥ 0,25})))   // poradie podľa s
```
Záloha (jedna konštanta): `CLIP_MIN_COS = 0.27f`, `CLIP_TOP_N = 40`, bez doplnenia.
Pri 30 000 fotkách (odhad) ukáže odporúčané pravidlo pri hľadaní chýbajúceho predmetu v priemere ~16 fotiek (9 „istých" + 7 „menej istých",
v 10 % dopytov až 40); strop 40 netreba zvyšovať. Prahy platia len pre anglický CLIP ViT-B/32 po preklade; pre viacjazyčný model (iná mierka skóre)
NEZMERANÉ – treba vlastné konštanty alebo z-skóre.

## Čo sa nezmeralo
- Viacjazyčný textový model (cesta pri nepreložených slovách) – ani kvalita, ani prahy.
- 30 000 fotiek – iba odhad váhovaním nesprávnych fotiek ×10 (predpokladá rovnaké rozdelenie skóre ako v Caltech/COCO).
- Kvalita vyhľadania pre 523 bežných slov a doplnky mimo testovacích sád (nie sú k nim označené fotky) – zmerané iba pokrytie/preklad.
- Pravidlo A pre stemmer, kľúče s diakritikou a pravidlo „na + 4. pád" sú návrhy, v Kotline neimplementované a nespustené.
- Oprava `papier⇥paper` a voliteľné `gauc⇥couch`, `mobil⇥cell phone` – vplyv na iné dopyty nezmeraný.

## Súbory (všetko v tomto priečinku)
`sprava.md`, `sk_en_doplnky.tsv`, `preklady.tsv`, `preklady_s_doplnkami.tsv`, `tabulka_slovnik.md`, `horsie.tsv`, `eval_rows.json`,
`prah_mriezka_novy.tsv`, `prah_mriezka_en_strop.tsv`, `prah_kandidati_novy.txt`, `prah_kandidati_en_strop.txt`, `skore_{caltech,coco}.npz`;
skripty `MeranieDumpTest.kt` (dočasný test, necommitovaný), `gen_dopyty.py`, `tvary.py`, `slova400.py`, `eval_slovnik.py`, `horsie.py`,
`predlozky.py`, `prah.py`, `prah2.py`, `prah3.py`, `port068.py`; vstupy `dopyty.txt`, `dopyty_meta.tsv`, `clip_slova.txt`, `SkEnDict_067.kt`,
`sk_en_46ff2fd94.tsv`.
