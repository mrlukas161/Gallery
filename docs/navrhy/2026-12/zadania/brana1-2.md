# Línia „brana1", krok 2 z 2 – jadro skladača Sféry: pamäť príznakov, poistka pri prelínaní, testy s rozložením appky

Vetva `fix068b-brana1`, pracovná kópia `<scratchpad>/wt/brana1` (nadväzuješ na krok 1). Nálezy sú celé v
`<scratchpad>/zadania/nalezy-brana1.json` (sfera-1, sfera-2, sfera-3) – PREČÍTAJ ICH a over v kóde.
Tento krok mení len modul `app/spherecore` (čistý JVM + OpenCV) a jeho testy.

## 1. Deskriptory príznakov 4× menšie, bitovo rovnaké zhody (nález sfera-1)
`Matching.detect` ukladá SIFT deskriptory do `FloatArray(n * 128)` na Java halde a `PanoStitcherImpl` drží príznaky
všetkých záberov naraz (≈ 1,56 MB na záber pri 3000 príznakoch; pri 53 záberoch hustoty „Detailná" ≈ 83 MB – viac,
než mala 0.67.4 pri 46).
- Najprv OVER tvrdenie overovateľa: OpenCV SIFT pri CV_32F vracia celé čísla 0..255 (v zdrojáku
  `saturate_cast<uchar>`). Over to testom na skutočnom výstupe (každá hodnota deskriptora == jej zaokrúhlenie a je
  v rozsahu 0..255) – ak to NEPLATÍ, bajty nepoužívaj, nechaj FloatArray a spoľahni sa na rozpočet z bodu 2 (a napíš to).
- Ak platí: `FrameFeat.desc` ako `ByteArray`, v `detect()` previesť (pozor na uvoľnenie každého pomocného `Mat`
  vo `finally` a na `Native.keepAlive`, pozri komentár o finalizéri), v `descMat()` rozbaliť späť
  (`toInt() and 0xFF`). Prázdny `FrameFeat` dostane `ByteArray(0)`.
- Test: round-trip na syntetickom zábere – `descMat` dá rovnakú maticu ako pôvodný float deskriptor; a existujúce
  testy skladania (`StitchSyntheticTest`) musia dať ROVNAKÉ výsledky ako pred zmenou (PSNR, počty zhôd/dvojíc
  v diagnostike) – porovnaj beh pred a po a čísla uveď.

## 2. Rozpočet príznakov podľa počtu záberov (poistka)
Čistá funkcia `maxFeaturesFor(n)` (napr. v `Matching`): do 60 záberov plných 3000, potom plynulo menej tak, aby
súčet deskriptorov neprekročil rozpočet (navrhni a zdôvodni čísla; dolná hranica ≥ 1000 príznakov na záber).
Pre počty, ktoré appka v 0.68 naozaj sníma (0,6× a 1×: do ~60 záberov), sa NIČ nemení – over testom
(`maxFeaturesFor(35) == 3000`, `maxFeaturesFor(53) == 3000`, monotónnosť, hranice). `PanoStitcherImpl` ju použije
pri volaní `Matching.detect`; hodnotu zapíš do diagnostiky/poznámky behu (`note(...)`), nech je v `stitch_log.txt`.

## 3. Poistka pri prelínaní (nález sfera-2, časť skladača)
V slučke prelínania `val full = loadFull(frames[i]) ?: continue` ticho preskočí záber, ktorý zmizol z disku.
- Pridaj varovanie `FRAME_UNREADABLE` (ako vo fáze načítania) a počítaj prelínané zábery.
- Ak sa neprelínal ANI JEDEN záber, hoď `StitchFailedException(NO_FRAMES, …)` skôr, než sa zapíše výstupný súbor –
  nesmie vzniknúť čierna guľa označená ako hotová. Over, že služba (`SphereStitchService`) túto výnimku spracuje
  ako chybu (nezverejní súbor, nezapíše `stitched.txt`) – službu nemeň, ak to už robí; ak nie, napíš to do rizík.
- Test v `:spherecore`: relácia, ktorej zábery sa po fáze načítania zmažú (napr. cez háčik priebehu/`progress`
  alebo zmazaním súborov v callbacku fázy) → výsledok je výnimka NO_FRAMES a výstupný súbor neexistuje; a relácia,
  kde zmizne len časť záberov → dobehne s varovaním FRAME_UNREADABLE.

## 4. Testy skladača s rozložením bodov, aké sníma appka (nález sfera-3)
- `SyntheticRoom.SynthParams`: nová voľba rozloženia `layout: (Double, Double) -> List<…>`; predvolená ostáva
  `TargetLayout.generate` (prahy existujúcich testov a_ až k_ sa nesmú pohnúť).
- Nové testy v `StitchSyntheticTest`:
  - hlavný objektív s `TargetLayout.forDensity(h, v, STANDARD)` (35 bodov) a s `DETAILED` (53 bodov): dobehne,
    všetky zábery použité, pokrytie a PSNR nad rozumným prahom (nastav podľa nameraného výsledku s rezervou);
  - ultraširoký objektív s `forDensity(…, STANDARD)`;
  - jeden test s úzkym zorným poľom (výrez 2×, ≈ 31,5×41,2°) a 100+ zábermi pri zmenšených obrázkoch
    (napr. 600×800): dobehne, použije `maxFeaturesFor`, vypíše čas a počet dvojíc. Ak by celé `:spherecore:test`
    predĺžil o viac než ~3 minúty, označ ho, aby bežal len na požiadanie (napr. systémová vlastnosť
    `-Dsfera.dlhe=1` cez `assumeTrue`), a napíš, ako sa spúšťa.
- `maxHeapSize` testov nemeň (OpenCV Mat je mimo haldy JVM).

## Hranice
- Nemeň nič mimo `app/spherecore` (appku riešil krok 1), nemeň verejné rozhranie `PanoStitcher`, formát
  `session.json` ani XMP.
- Toto je POSLEDNÝ krok línie: na konci celé `:app:testFossDebugUnitTest`, `:spherecore:test`, `:app:detekt` a
  `:app:lintFossDebug` – všetko exit=0; `git status --short app/schemas` prázdny.

## Vo výsledku uveď
Čísla pred/po (halda príznakov na záber, PSNR a počty zhôd v syntetických testoch, čas `:spherecore:test`),
zvolený rozpočet a prečo, čo ostáva neoverené na telefóne. Do `changelog` vety pre používateľa.
