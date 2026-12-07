# Hľadanie podľa popisu – rozhodnutia vedúceho z merania (7. 12. 2026)

Meranie: `scratchpad/diag/benchmark/` (skripty `bench.py`, `bench2.py`, `queries.py`; výsledky `results/tabulka.md`,
`results/prahy.txt`). Sady: Caltech-256 (60 slovenských dopytov na predmety typu mikroskop, kalkulačka) a
COCO val (80 kategórií + 8 fráz, 3000 fotiek). Čísla sú mAP pri slovenskom dopyte (vyššie = lepšie).

| konfigurácia | predmety | scény |
|---|---|---|
| appka 0.67: CLIP ViT-B/32 + slovník 345 hesiel | 0,15 | 0,33 |
| CLIP ViT-B/32, ten istý dopyt po anglicky (strop, kam sa dá dostať slovníkom) | 0,84 | 0,52 |
| slovenský text priamo do anglického CLIP-u (bez slovníka) | 0,04 | 0,15 |
| CLIP ViT-B/32 obraz + voliteľný viacjazyčný textový model (540 MB) | 0,41 | 0,40 |
| XLM-R ViT-B/32 (iný obrazový model, nový index) | 0,79 | 0,50 |
| **SigLIP 2 B/16 viacjazyčný** (nový index) | **0,91** | **0,60** |
| SigLIP 2, text int8 „po riadkoch" alebo s orezaným slovníkom | 0,91 | 0,60 |
| SigLIP 2, text naivne int8 | 0,43 | – |

## Rozhodnutia pre 0.68.0 (bez nového modelu a bez nového indexu)
1. **Slovník SK→EN je správna cesta** pre súčasný model: strop je 0,84 / 0,52 oproti dnešným 0,15 / 0,33.
   Slovenský text sa do anglického CLIP-u nikdy neposiela nepreložený, ak sa dá preložiť aspoň kmeň.
2. **Žiadna šablóna „a photo of …"**: holé slovo je rovnako dobré alebo lepšie (0,84 vs 0,82; 0,53 vs 0,52) a
   dáva menej falošných zhôd nad prahom (4,5 % vs 7,1 %). Appka šablónu nepoužíva, tak to ostáva.
3. **Viacjazyčný textový model (540 MB) má prednosť len vtedy, keď slovník slovo nepozná.** Keď slovník pozná
   všetky slová dopytu, ide sa cez preklad a anglický model (0,84 vs 0,41).
4. **Viac výrezov na fotku (grid4) nie**: +0,03 mAP za 5× dlhší index a 3× viac falošných zhôd.
5. **Prah 0,23 sám osebe reže priveľa**: pri scénach má polovica správnych fotiek skóre pod 0,21, nesprávne majú
   medián 0,195 a 1 % z nich je nad 0,24. Poradie podľa podobnosti je preto dôležitejšie než prah. Presné
   pravidlo (prah + doplnenie najlepších pod prahom ako „menej isté") sa určí z dát – pozri `prah-068.md`.
6. Dopyt bez diakritiky sa musí preložiť rovnako ako s diakritikou (kľúče slovníka bez diakritiky).

## Meranie nového slovníka (po kroku 1 línie hľadania) a pravidlo zobrazenia — doplnené 7. 12. 2026, 20:35
Podrobnosti: `diagnozy/hladanie-slovnik-meranie.md`, skripty a doplnky v `meranie/slovnik068/`.
- Nový slovník (3 198 riadkov) + stemmer: predmety **0,149 → 0,838** (= anglický strop), skloňované tvary
  **0,027 → 0,826**, scény 0,334 → 0,523, bez diakritiky rovnako. Výhrada: základné tvary testovacích dopytov
  boli pri písaní slovníka známe; nezávislejšie sú skloňované tvary a 523 bežných slov (9 nepreložených).
- Tým je rozhodnuté: **pre 0.68 slovník, nie viacjazyčný textový model ako predvolený** (0,84 vs 0,41).
- Krok 3 línie (`zadania/hladanie-3.md`): 116 doplnkov, kľúče s diakritikou (šteňa ≠ stena), 2. pád mn. č.
  s vloženým -ie- (slúchadiel, špagiet, oviec), `papier → paper`.
- **Pravidlo zobrazenia** (anglický model): isté = skóre ≥ 0,28; ak je ich menej než 12, doplniť do 12 so skóre
  ≥ 0,25 pod „Menej isté"; prvá dávka najviac 40; ďalšie zhody (≥ 0,23) cez „Zobraziť ďalšie (N)" po 40.
  Zmerané na 3 000 fotkách: úplnosť 0,43, presnosť 0,73, pri hľadaní veci, ktorá v knižnici nie je, 9 fotiek
  namiesto 38. Strop prvej dávky výsledok takmer neovplyvňuje (doplnkové meranie `strop.py`), preto ostáva 40 a
  úplnosť pri bežných veciach rieši „Zobraziť ďalšie". Z-skóre ani relatívny prah nie sú lepšie.
- Viacjazyčný model má inú mierku skóre a prahy preň zmerané nie sú → tam ostáva dnešné správanie.

## Rozhodnutie pre 0.69 (nový model)
- Cieľ: **SigLIP 2 B/16-224 viacjazyčný** (immich-app/ViT-B-16-SigLIP2__webli, revízia 5f3fc291) ako model
  hľadania. Slovenčinu vie priamo, slovník netreba. Predmety 0,91, scény 0,60. „Mikroskop" je na 1. mieste
  (dnes na 30., teda mimo zobrazených 40). Diakritiku v dopyte treba ponechať (bez nej 0,74).
- Do telefónu len s kvantizáciou VÁH: obraz 4-bit (61 MB), text 4-bit + vnorenia int8 po riadkoch (278 MB),
  spolu mAP 0,912 (fp32 0,914). **Dynamická int8 kvantizácia je zakázaná** (obraz 0,69, text 0,43).
  Orezanie slovníka textu na latinku by text zmenšilo na ~135 MB (len výpočet, nezmerané).
- Predspracovanie: celá fotka zmenšená na 224 (nie stredový výrez), index 768 × fp16 (31 MB na 20 000 fotiek).
  Viac výrezov na fotku nepomáha. Prah kosínusu ~0,08, vždy ukázať aspoň 20 najlepších.
- Záloha, ak bude SigLIP 2 na telefóne pomalý: XLM-R base + ViT-B/32 (0,79 / 0,50, asi 3× rýchlejší obraz).
- Treba ešte overiť NA TELEFÓNE: rýchlosť a pamäť, podpora operátora MatMulNBits v ONNX Runtime, ktorý appka
  má, a tokenizér (Gemma BPE) v Kotline oproti referencii. Hosting upravených modelov s pevnou SHA-256:
  vydanie v repozitári (treba Lukášov súhlas a zapnuté Actions alebo jeho PC). Licencia SigLIP 2 je
  Apache-2.0; právo hostovať odvodené súbory treba potvrdiť.
- Pôvodná prvá adresa modelov v appke (IacobIonut01/Gallery) vracia 401, appka reálne sťahuje zálohu
  immich ViT-B/32 fp32. Línia hľadania adresy pripína na revíziu a SHA-256.
