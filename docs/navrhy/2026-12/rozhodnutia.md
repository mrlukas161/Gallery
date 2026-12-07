# Rozhodnutia vedenia vývoja — december 2026

Podklady: `docs/navrhy/2026-12/diagnozy/` (Sféra – snímanie, hľadanie, limit spracovania),
`docs/navrhy/2026-12/ux/` (mapa obrazoviek a tri koncepty), `docs/revizia/2026-12/revizia-0.68.json`
(kontrola rozdielu main..rel-0.68: 39 nálezov).

Železné pravidlá projektu platia bez výnimky (people.db, faces.db, extras.db, family.db len s migráciou
a exportovanou schémou; zamknuté a vylúčené priečinky sa nespracúvajú, nezobrazujú ani neposielajú; nič
nebeží trvalo na pozadí; všetko lokálne; jednotné ovládanie a slovník).

## 1. Vydania

| vydanie | obsah | stav |
|---|---|---|
| 0.68.0 | opravy z revízie 11/2026, Fotoaparát pre PC, opravy z kontroly 0.68 (R), zvuk spúšte, rýchle opravy spracovania (L1–L6), hľadania (H-rýchle) a snímania Sféry (S-snímanie) | vo vývoji na `rel-0.68` |
| 0.69.0 | zjednotenie appky (koncept B „štyri karty dole"), nový model hľadania (ak ho meranie potvrdí), skladač Sféry – väčšie zmeny | plán |

Do `main` sa nič nedostane bez Lukášovho výslovného súhlasu s konkrétnym vydaním.

## 2. Kontrola 0.68 (R) — opravuje sa všetko potvrdené

Blokuje vydanie: nález 4 (osoby spred 0.68 sa berú ako zverejnené, mená zo zamknutých priečinkov odchádzajú).
P2: 1, 2, 3, 5, 6, 7, 8, 9, 10. P3: 11–39 (neisté 13, 23, 24 najprv overiť; ak sa nepotvrdia, zapísať prečo).
Rozdelenie: rodina (4, 5, 6, 14–24, 39) · dáta a súkromie (1, 2, 3, 11, 12, 13) · spracovanie (25–30)
· server a web (8, 31–38) · hľadanie (7) ide spolu s úpravami hľadania.

## 3. Sféra — snímanie (S)

1. **Predvolený objektív je hlavný (1×)**, voľba sa pamätá. Čipy objektívov `0,6× · 1× · 2×` (+ `3×`, ak telefón
   má teleobjektív); zobrazujú sa len tie, ktoré telefón naozaj má. Pod čipmi počet bodov a odhad času.
2. **Hustota bodov** „Štandard" / „Detailná" (pevné rady, prekryv ~50 %): 0,6× 27 / 39 · 1× 35 / 53 bodov.
   Pri 2× a 3× celá guľa s jasným údajom o počte záberov (≈ 110–170); pás okolo horizontu neskôr.
   TargetLayout bez orezu FOV na 30° a bez limitu 46 cieľov; test meria prekryv so susedom.
3. **Zvuk**: podľa režimu zvonenia telefónu; v tichom režime len hmatová odozva a vizuálne potvrdenie.
   Prepínač zvuku na lište Sféry. Zvuk sa načíta pri štarte kamery.
4. **Chyby**: zoom a zámky po návrate z pozadia (B2), falošné „Pohol si sa" (B3), základné FOV z nesprávneho
   ohniska (B5), pád pri `bindCamera` (B6), prah pokoja podľa expozičného času (B7), miznúce miniatúry (B8),
   dialógy podľa pravidiel projektu (B9), test prekryvu (B10).
5. **Ostrenie** sa po prvom zábere zamkne spolu s expozíciou (CameraX `FocusMeteringAction` bez automatického
   zrušenia); ak zámok zlyhá, pokračuje sa ako doteraz.
6. **Diagnostika do relácie a do výslednej fotky** (identifikátor kamery, skutočné ohnisko, zoom, výrez,
   expozičný čas, ISO, vzdialenosť ostrenia, skreslenie, hustota) — bez zariadenia v cloude je to jediný
   spôsob, ako overiť skutočné zorné pole.
7. Zatváranie rozrobenej gule ponúkne aj „Zložiť, čo mám".

## 4. Hľadanie podľa popisu (H)

Príčiny, prečo sa „mikroskop" nenašiel (podľa pravdepodobnosti): slovo sa nepreloží a anglický CLIP ho
nepochopí; model mohol byť zmazaný chybou Koša v 0.67.4; index je neúplný (CLIP čaká za OCR); zhoda textu
na fotke zablokuje hľadanie podľa popisu; poradie výsledkov podľa dátumu, nie podľa podobnosti.

Rýchle opravy do 0.68.0:
1. Riadok stavu priamo v hľadaní (chýba model · spracovaných X z N · slovo nepoznám).
2. Zhoda textu (OCR, QR, meno) už neblokuje hľadanie podľa popisu; výsledky podľa popisu sú zoradené
   podľa podobnosti a výber prvých N sa robí až po filtri priečinka a viditeľnosti.
3. Väčší slovník SK → EN (bežné predmety vrátane skloňovania) a oprava diakritiky; šablóna vety pre model.
4. Zmazaný model sa na Wi-Fi sám obnoví; adresy modelov s pevnou revíziou a kontrolným súčtom.
5. Dopyt sa nedelí na bodkách a pomlčkách (nález 7).
6. „Nájsť podobné fotky" z prehliadača (podobnosť obrázkov z existujúcich vektorov).

Model (0.69.0): rozhodne meranie (`diagnozy/benchmark`). Jazykový model na popisovanie fotiek (VLM) na
telefóne nie: 1–4 s na fotku = 6–20 h na 20 000 fotiek, čo naráža na limit Androidu.

## 5. Spracovanie knižnice (L)

Limit je 6 h bdelého času za 24 h pre služby typu dataSync; počíta sa od posledného otvorenia appky.
Služba dnes nedrží wake lock, takže pri zhasnutej obrazovke stojí a limit sa míňa počas bežného používania.

Do 0.68.0: L1 poradie tváre → CLIP → OCR · L2 novšie fotky prvé · L3 pri limite príznak + oznámenie
„ťukni a pokračuje" (pokračuje hneď pri otvorení, nie až o 6 h) · L4 ošetrené zlyhanie `startForeground`
· L5 Tesseract na jednom vlákne · L6 čiastočný wake lock len počas nabíjania (spracovanie cez noc).
Neskôr: brána detektora textu pred OCR, jeden dekód pre všetky indexery, typ `mediaProcessing`.

## 6. Zjednotenie appky (U) — koncept B

Štyri karty dole: **Fotky · Priečinky · Hľadať · Viac**. Každý cieľ má jedno miesto; funkcie z Nastavení
idú do „Viac". Jedna mriežka výsledkov so spoločným výberovým menu; mazanie vždy cez Kôš s potvrdením
(aj priečinky); jedno hľadanie s čipmi. Postupne, v jednej línii úprav (MainActivity, SettingsActivity,
SearchActivity), s kontrolou snímkami obrazoviek.
