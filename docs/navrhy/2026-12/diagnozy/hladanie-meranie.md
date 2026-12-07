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

## Rozhodnutie pre 0.69 (nový model)
- Cieľ: **SigLIP 2 B/16 viacjazyčný** ako model hľadania. Slovenčinu vie priamo (bez slovníka), predmety 0,91.
- Textový model musí byť kvantovaný „po riadkoch" (265 MB) alebo s orezaným slovníkom; naivné int8 slovenčinu
  rozbije. Obrazový model int8 má 91 MB a beží približne tak rýchlo ako dnešný B/32 fp32; vplyv na kvalitu
  treba domerať.
- Vyžaduje nový index (prestaviteľný, smie sa) a hosting upravených modelov (vydanie v repozitári – treba
  Lukášov súhlas a zapnuté Actions alebo jeho PC).
