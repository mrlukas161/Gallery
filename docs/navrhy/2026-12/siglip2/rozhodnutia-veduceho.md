# Línia H2 (presnejšie hľadanie predmetov, SigLIP 2): rozhodnutia vedúceho

Stav 8. 12. 2026. Podklady: `navrh.md` (R1–R18, kroky H2-0…H2-8), `oponent.md` (v scratchpade `oponent/sprava.md`,
N1–N15, verdikt „opraviť"), správy prieskumu `runtime`, `tokenizer`, `hosting`, `kod`, `architekt`.

**Poradie platnosti:** tento súbor > oponentúra > `navrh.md`. Smer návrhu platí (nová `search.db` vedľa `clip.db`,
stav z databázy a súborov, prepnutie naraz, samokontrola, návrat). Oponentúra sa prijíma celá, s úpravami nižšie.

## 1. Rozhodnutia R1–R18

| # | Rozhodnutie |
|---|---|
| R1 hosting | **Čaká na Lukáša.** Súbory zverejníme až s jeho súhlasom. Cieľ: (a) prílohy nemenného vydania + (b) vetva `models/siglip2-v1` ako záloha. Kým sú Actions vypnuté, len (b). H2-0 sa bez súhlasu nezačína; jadro H2-1…H2-7 na ňom nezávisí (`ENABLED = false`). |
| R2 zdroj | (a) export immich + `LICENSE` a `NOTICE` (Google LLC, Apache-2.0, zoznam úprav). (b) z onnx-community ostáva záložná cesta; priestor vnorení je rovnaký, index by sa nemenil. |
| R3 | Orezaný text (218 MB). |
| R4 | (b) Len ponuka. Automatický beh nový model sám nestiahne. |
| R5 | (a) Starú cestu kódu odstráni línia H3 po prvej diagnostike z telefónu s výsledkom NEW. |
| R6 | **Zmena oproti návrhu:** po prepnutí zmazať hneď starý model obrazu a viacjazyčné modely (≈ 890 MB). Starý model textu a `clip.db` (≈ 295 MB) ostanú **7 dní** od prepnutia (čas v `search.db/meta`). Dovtedy sa dá jedným ťukom vrátiť k pôvodnému hľadaniu, potom sa zmažú. Používateľ ich môže uvoľniť aj skôr. |
| R7 | Prepnutie pri pokrytí s toleranciou max(20, 1 %). |
| R8 | (a) 0,05 / 0,08 / doplniť do 20, v jednej konštante. |
| R9 | (a) Len `accuracy_level` 0. Variant 4 len v skúšobnej kópii, s vlastnými zlatými vektormi, nikdy v tom istom indexe (N12). |
| R10 | (c) pole hľadania najviac 150 znakov + (b) `<eos>` na 63. mieste v kóde. |
| R11 | (b) podčiarkovník → medzera pred kanonizáciou, zlaté dáta pregenerovať. |
| R12 | Rodina: len vektory aktívneho modelu. **Dve id** podľa aktívneho indexu (N7): pôvodné id a kľúč pre OLD a TRANSITION, nové id a nový kľúč pre NEW. V TRANSITION sa nové vektory neposielajú. |
| R13 | Áno, štatistika skóre bez textu dopytu, len lokálne. |
| R14 | Samostatné vydanie po 0.69.0. Jadro (H2-1…H2-7) sa robí už teraz na vlastnej vetve, UI (H2-8) až na strome po 0.69.0. Poradie s líniou „zámok" sa určí podľa toho, čo bude skôr hotové. |
| R15 | Áno, skúšobná kópia s H2 na meranie (samokontrola, rýchlosť a pamäť prvých fotiek) pred zapnutím v ostrej appke. |
| R16 | (a) bikubické zmenšenie v čistom Kotline. |
| R17 | Rezerva 300 MB + ostávajúce bajty. |
| R18 | 3 s na fotku = len upozornenie v diagnostike. |

## 2. Rozhodnutia k oponentúre

| Nález | Rozhodnutie |
|---|---|
| N1 (P1) staré cesty žijú ďalej | Prijaté celé. Tabuľka „stav × úloha a ponuka" je súčasť zadania. V NEW a NONE sa `ClipModels.ensure` ani `ClipMlModels.download` nevolajú nikdy; obnovené `clip_ml` sa ignoruje. Test konvencie. |
| R23 (N1, N15e) nové fotky v NEW | `TASK_CLIP` v NEW a pri novej inštalácii plní `search.db` s dnešným pravidlom (nie len pri nabíjaní). Len hromadný prepočet starej knižnice (`CLIP_UPGRADE`) je viazaný na nabíjanie. |
| N2 samokontrola obrazu | (a) 1–2 malé JPEG v assets (jeden s otočením EXIF) prejdú produkčnou cestou dekódovania, prah ≥ 0,99. (b) pred prepnutím kontrola zdravosti indexu (priemerný kosínus náhodných dvojíc pod hranicou), zachytí hrubé chyby. (c) → R6. |
| N3 `clip.db` | „Starý index existuje" = súbor existuje (bez otvorenia Room) a má riadky. `ClipDatabase.closeAndForget()`, poradie upratania: zastaviť úlohu → zavrieť → zmazať. V NEW a NONE žiadna cesta `clip.db` nevytvorí (test). |
| N4 stavy | Doplniť vstup „starý model textu je" a riadky podľa oponentúry. Po návrate (R6) platí: hľadanie v `clip.db` stačí so starým modelom textu, model obrazu sa stiahne až pri potrebe a cez bežné kontroly. |
| N5 opätovné sťahovanie | Vždy cez kontrolu siete, miesta a R4. Automatický beh na mobilných dátach len odloží. |
| N6 `LoadGuard` | Rátajú sa pády za sebou, úspech počítadlo nuluje. `BROKEN` len pred prepnutím. V NEW len záznam a ponuka stiahnuť znova. Dôvod ukončenia procesu z Androidu použiť, ak je dostupný (API 30+), inak bez neho. |
| N7 `ENABLED` | Vyhodnocuje sa v `SearchTransition.state` a pri každom novom vstupe. Test „vypnuté = správanie 0.68". `.part` starých modelov sa správa ako dnes; pokračovanie cez Range len pre nové súbory (R21). |
| N8 rodina | Nová časť `FamilyInbox.CLIP2`; nový indexer preskakuje len ju. Test. |
| N9 testy | (a) v bráne línie podmienka „testy tokenizéra: preskočené = 0" (súbor cez premennú prostredia, do repozitára sa nedáva). (b) očakávané id z nezávislého zdroja. (c) statický test doplniť o `dispatch`, `taskName`, `IndexOrder.HEAVY`, `PendingCounter`. |
| N10 ORT v teste | Prijaté: `testImplementation` desktopovej knižnice 1.20.0 len pre testy, do APK nejde. Integračné testy enkodéra a samokontroly nad skutočnými súbormi; v bráne línie povinné, inde preskočené. Ak sa to v Gradle nedá spoľahlivo (duplicitné triedy), programátor to zdôvodní a ostane skript mimo Gradle. |
| N11 | Tri dopyty na ICU (veľké písmená s diakritikou, NFD, sigma), kontrola id. |
| N12 | Prah 0,999 neuvoľňovať bez zmerania kvality. |
| N13 poradie | `SearchTransition.state` a kritérium prepnutia už v H2-4. |
| N14 zámok | Prepnutie v tej istej transakcii vyčistí z nového indexu fotky mimo povoleného rozsahu. Test. |
| R19 (N15a) | „Spracovať všetko" v OLD nový model nesťahuje. |
| R20 (N15b) | Ponuka v riadku stavu hľadania, kým ju používateľ raz neodloží. Potom už len v Nastaveniach. |
| R21 (N15c) | Pozri N7. |
| R22 (N15d) | Súhrn spracovania v NONE ponúka nový model. |

## 3. Rozdelenie práce

- **Beh A (jadro bez zásahu do služby):** H2-1 čisté jadro · H2-2 enkodér, samokontrola, `LoadGuard` · H2-3 sťahovanie ·
  H2-4 nový index + `SearchTransition.state`.
- **Beh B:** H2-5 úloha prepočtu · H2-6 smerovanie podľa stavu, hľadanie, upratanie, návrat · H2-7 rodina.
- **Po 0.69.0:** H2-8 UI, texty, diagnostika, licencie, `ENABLED = true`. **Po súhlase Lukáša:** H2-0 súbory a hosting.
- Vetva `h2-siglip2` z `origin/rel-0.69`, vlastná pracovná kópia. Do `rel-0.69` sa nezlučuje pred vydaním 0.69.0.
- Každý beh má vlastnú nezávislú kontrolu, dopracovanie a kontrolu opráv.

## 4. Čo sa bez telefónu nedá overiť

Rýchlosť a pamäť na telefóne, numerická zhoda ARM, ICU Androidu 16, sťahovanie z GitHubu z telefónu, prahy na
skutočných fotkách. Rieši to samokontrola, diagnostika hľadania a skúšobná kópia (R15).
