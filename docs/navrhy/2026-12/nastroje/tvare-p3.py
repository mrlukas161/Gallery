#!/usr/bin/env python3
"""Drobné opravy F2–F11 a T37 v zadaniach línie „tváre a zámky“ (rozhodnutia vedúceho, oddiel 12).

Každý starý text sa musí v súbore nachádzať práve raz; inak skript skončí a nezapíše nič.
"""
import os
import sys

Z = sys.argv[1]
E = {}


def edit(name, old, new):
    E.setdefault(name, []).append((old, new))


# ---- zmluva.md -------------------------------------------------------------------------------------
edit("zmluva.md",
     "Tvár v rozsahu\n  s `detectedAt` v budúcnosti prechod doplní a prestane sa rátať. `countNewNeedingMeta` sa "
     "nemaže. Odchýlka od\n  doslovného znenia T19 (`minOf(detectedAt, now)`) – dôvod v oddiele 12.",
     "Tvár v rozsahu\n  s `detectedAt` v budúcnosti spúšťa `RUN`, kým má neúplné údaje a kým ju hodiny nedobehnú; "
     "pri nejasnom\n  rámčeku (`box_space` ostane 0) to platí ako dnes (T31). `countNewNeedingMeta` sa nemaže. "
     "Odchýlka od\n  doslovného znenia T19 (`minOf(detectedAt, now)`) – dôvod v oddiele 12.")
edit("zmluva.md",
     "`FaceMetaBackfill.isPending` (ak ho krok 1 zapísal) |",
     "`FaceMetaBackfill.isPending` (krok 1 ho zapíše vždy) |")
edit("zmluva.md",
     "- `FaceMetaBackfill.isPending` → `ScopeWork.metaWork` [`getPathsNeedingMeta`, `getPathsNeedingQuality`,\n"
     "  `getPathsNewNeedingMeta`] (T15, T19; krok 5);",
     "- `FaceMetaBackfill.isPending` → `ScopeWork.metaWork` [`getPathsNeedingMeta`, `getPathsNeedingQuality`]\n"
     "  už od kroku 1 (krok 1 ho zapíše aj do `RELIABLE` a do `KNOWN_GAPS` ako „krok 5: …\"); krok 5 pridá zdroj\n"
     "  `getPathsNewNeedingMeta` (T15, T19);")
edit("zmluva.md",
     "- `FamilyFaces.findFace` → `ScopeWork.findFacePaths` [`pathsFor`]; krok 6 presunie kľúč v `WORK`, `ENTRIES` "
     "aj\n  `KNOWN_GAPS` na `FamilyFaces.lookupFace` so zdrojmi [`pathsFor`, `aliases`] (T21) a `findFace` z "
     "`ENTRIES`\n  vymaže (už nie je v inventári);",
     "- `FamilyFaces.findFace` → `ScopeWork.findFacePaths` [`pathsFor`]; krok 6 presunie kľúč vo `WORK` a "
     "v `ENTRIES`\n  na `FamilyFaces.lookupFace` so zdrojmi [`pathsFor`, `aliases`] (T21) a `findFace` z `ENTRIES` "
     "vymaže (už nie\n  je v inventári); medzeru `FamilyFaces.findFace` z `KNOWN_GAPS` vymaže a `KNOWN_GAPS_CAP` "
     "zníži o 1\n  (`lookupFace` v `KNOWN_GAPS` nie je);")
edit("zmluva.md",
     "`FaceMetaBackfill.isPending` (krok 5), `FaceReembedV2.migrate`",
     "`FaceMetaBackfill.isPending` (od kroku 1), `FaceReembedV2.migrate`")
edit("zmluva.md",
     "- Číslo, z ktorého sa dá vyčítať počet tvárí alebo fotiek v zámku. Ukazovatele priebehu len cez "
     "`shownDone`.\n",
     "- Číslo, z ktorého sa dá vyčítať počet tvárí alebo fotiek v zámku. Ukazovatele priebehu len cez `shownDone`\n"
     "  (T13); pomer pred zamknutím a po ňom je prijaté zvyškové riziko (T32).\n")
edit("zmluva.md",
     "(`FaceDao.getPathsNewNeedingMeta` + `metaWork`, 6.2) – výsledok, ktorý T19 chcelo. Vedúci to potvrdí.",
     "(`FaceDao.getPathsNewNeedingMeta` + `metaWork`, 6.2) – výsledok, ktorý T19 chcelo. Vedúci to potvrdil "
     "(T31).")

# ---- tvare-1.md ------------------------------------------------------------------------------------
edit("tvare-1.md",
     "1. **Vetva.** Podľa dodatku: over `VERSION_NAME=0.69.0` na `origin/rel-0.69`, vytvor `tvare-zamok` a "
     "pracovnú\n   kópiu. Bez 0.69.0 skonči s výsledkom „čaká na 0.69.0\" a nič nemeň.",
     "1. **Vetva.** Podľa dodatku (oddiel „Línia\"): over, že `VERSION_NAME` na `origin/rel-0.69` je 0.69.0 alebo "
     "vyššia\n   a že commit zlúčenia línie „zámok\", ktorý vedúci uviedol v kontexte, je predkom "
     "`origin/rel-0.69`\n   (`git merge-base --is-ancestor`). Až potom vytvor `tvare-zamok` a pracovnú kópiu. Ak "
     "verzia nesedí, skonči\n   s výsledkom „čaká na 0.69.0\"; ak commit chýba, s výsledkom „čaká na líniu "
     "zámok\". V oboch prípadoch nič\n   nemeň.")
edit("tvare-1.md",
     "  (`repairPhoto`, `repairDecoded`), `FaceMetaBackfill.run` (`runAll`, `fillMeta`, `fillQuality`),\n"
     "  `FamilyFaces.findFace`, `FaceReembedV2.run` (`migrate`, `runRound`, `processPhoto`, `decode`).\n",
     "  (`repairPhoto`, `repairDecoded`), `FaceMetaBackfill.run` (`runAll`, `fillMeta`, `fillQuality`),\n"
     "  `FaceMetaBackfill.isPending` (hodnota „krok 5: …\"), `FamilyFaces.findFace`, `FaceReembedV2.run` "
     "(`migrate`,\n  `runRound`, `processPhoto`, `decode`).\n")
edit("tvare-1.md",
     "  `FaceReembedV2.runRound` a funkcia mimo inventára `FaceIndexer.maybeRepairUnembedded`.\n",
     "  `FaceReembedV2.runRound` a funkcia mimo inventára `FaceIndexer.maybeRepairUnembedded`.\n"
     "- `FaceMetaBackfill.isPending` zapíš už v tomto kroku do `WORK` (zdroje `getPathsNeedingMeta`,\n"
     "  `getPathsNeedingQuality`), do `RELIABLE` aj do `KNOWN_GAPS`; krok 5 pridá zdroj `getPathsNewNeedingMeta`\n"
     "  a medzeru zavrie (zmluva 3.7).\n")
edit("tvare-1.md",
     "- `BundleBuilder.build` (`keys.keyFor`, `takenAt` → `exifTakenAt`): brána cez `isAllowed` (volá\n"
     "  `scope.allows`); ak to pevný bod 3.4 neuzná (volanie metódy, nie `<id>.allows(`), zaraď `isAllowed` ako\n"
     "  `GATED` a `build` ako súkromne strážený, alebo `build` ako `PRIMITIVE` s dôvodom „prvý riadok\n"
     "  `isAllowed`\". Top-level `exifTakenAt` (`ExifInterface(`) – `PRIMITIVE` s dôvodom.",
     "- `BundleBuilder.build` (`keys.keyFor`, `takenAt` → `exifTakenAt`): brána cez `isAllowed` (volá\n"
     "  `scope.allows`). Rozhodnutie T37: najprv over, že `isAllowed` len deleguje na `IndexScope` alebo\n"
     "  `Visibility` (žiadne vlastné pravidlo). Ak áno, zaraď `isAllowed` ako `GATED` a `build` ako súkromne\n"
     "  strážený. Ak nie, je to medzera – zapíš ju do `found_outside` a `build` nechaj v `KNOWN_GAPS` s hodnotou\n"
     "  „mimo línie: dôvod\". Top-level `exifTakenAt` (`ExifInterface(`) – `PRIMITIVE` s dôvodom.")

# ---- tvare-3.md ------------------------------------------------------------------------------------
edit("tvare-3.md",
     "      Obnova na pôvodnú cestu = nič. Funkcia má predčasné `return@ensureBackgroundThread` (SAF dialóg); pred "
     "každým zavolaj `followMoves` s doteraz\n      zozbieranými pármi (tie fotky sú už obnovené).",
     "      Obnova na pôvodnú cestu = nič. Funkcia má predčasné `return@ensureBackgroundThread` (SAF dialóg);\n"
     "      pred každým zavolaj `followMoves` s doteraz zozbieranými pármi (tie fotky sú už obnovené).")
edit("tvare-3.md",
     "  aj do zamknutého priečinka.\" a veta z T1 (dodatok, „Známe obmedzenia línie\", bod 1): „Fotky presúvaj do\n"
     "  zamknutého priečinka v Galérii+; po presune iným správcom súborov sa osoba ukáže sivo, kým zámok "
     "nezrušíš.\"",
     "  aj do zamknutého priečinka.\" Známe obmedzenie z T1 (dodatok, „Známe obmedzenia línie\", bod 1) do "
     "zoznamu\n  zmien neprepisuj; prenesie ho vedúci.")

# ---- tvare-4.md ------------------------------------------------------------------------------------
edit("tvare-4.md",
     "     oznámení prezradilo počet fotiek v zámku; pomerné číslo nie. Použijú ju aj kroky 5 a 7.",
     "     oznámení prezradilo počet fotiek v zámku; pomerné číslo nezvýši čitateľa o počet v zámku (zvyšok rizika\n"
     "     je prijatý, T32). Použijú ju aj kroky 5 a 7.")

# ---- tvare-5.md ------------------------------------------------------------------------------------
edit("tvare-5.md",
     "   - T19: nová tvár MIMO rozsahu (aj s `detectedAt` v budúcnosti po posune hodín) tak `RUN` nespúšťa; "
     "sleduje ju\n     odtlačok. Doslovné `minOf(detectedAt, now)` z T19 nepomôže: `face_meta_pass_at` je začiatok "
     "behu, vždy pred\n     „teraz\", takže `minOf(D, now) > passAt` platí ďalej a `RUN` by sa opakoval. Vedúci to "
     "potvrdí (zmluva 12).",
     "   - T19: nová tvár MIMO rozsahu (aj s `detectedAt` v budúcnosti po posune hodín) tak `RUN` nespúšťa; "
     "sleduje ju\n     odtlačok. Tvár V ROZSAHU s `detectedAt` v budúcnosti spúšťa `RUN`, kým má neúplné údaje a "
     "kým ju hodiny\n     nedobehnú; pri nejasnom rámčeku (`box_space` ostane 0) to platí ako dnes (T31). Doslovné\n"
     "     `minOf(detectedAt, now)` z T19 nepomôže: `face_meta_pass_at` je začiatok behu, vždy pred „teraz\", "
     "takže\n     `minOf(D, now) > passAt` platí ďalej a `RUN` by sa opakoval. Vedúci to potvrdil (T31).")
edit("tvare-5.md",
     "- dve medzery vymazané, strom bez hlásenia (Z1, N4); `WORK`/`RELIABLE` pre `isPending`;",
     "- tri medzery vymazané (`run`, `runAll`, `isPending`) a `KNOWN_GAPS_CAP` o 3 nižší, strom bez hlásenia\n"
     "  (Z1, N4); `WORK`/`RELIABLE` pre `isPending`;")
edit("tvare-5.md",
     "  - priečinok zamknutý počas behu: fotky do konca rozbehnutej dávky (najviac `RESCOPE_EVERY`) sa ešte\n"
     "    prečítajú (T16, rovnako ako v krokoch 4 a 7);\n",
     "  - priečinok zamknutý počas behu: fotky do konca rozbehnutej dávky (najviac `RESCOPE_EVERY`) sa ešte\n"
     "    prečítajú (T16, rovnako ako v krokoch 4 a 7);\n"
     "  - tvár v rozsahu s `detectedAt` v budúcnosti (posun hodín) alebo s nejasným rámčekom (`box_space`\n"
     "    ostane 0) spúšťa `RUN` opakovane ako dnes (T31, vedome);\n")

# ---- tvare-7.md ------------------------------------------------------------------------------------
edit("tvare-7.md",
     "- T29, POVINNE: po prepnutí z príbehu R3 (30 tvárí v zámku má `embedding = NULL`) – osoba „Ján\" s "
     "priradenými\n  len tými tvárami v zámku.",
     "- T29, POVINNE: po prepnutí z príbehu R3 (30 tvárí v zámku má `embedding = NULL`) – osoba „Ján\" s "
     "priradenými\n  len tými tvárami v zámku. 30 súborov v zamknutom priečinku existuje (obsah ľubovoľný, ako\n"
     "  `PeopleIndexScopeTest`).")
edit("tvare-7.md",
     "  zmeny; bez súboru `faces_v2.db` → `catchUp` skončí a `FaceV2Staging.exists(app)` ostane `false`.\n",
     "  zmeny; bez súboru `faces_v2.db` → `catchUp` skončí a `FaceV2Staging.exists(app)` ostane `false`.\n"
     "  Navyše nespoľahlivý rozsah: `catchUp(unreadableScope(app), …)` po prepnutí s tvárou V ROZSAHU, ktorá má\n"
     "  riadok `FAILED`, `tries = 0` a existujúci súbor → `tries` ostane 0, `embedding` ostane NULL a staging sa\n"
     "  nezmení (s bežným kontextom by sa pokus zapísal).\n")

# ---- tvare-8.md ------------------------------------------------------------------------------------
edit("tvare-8.md",
     "poradie krokov podľa\n   oddielu 4 a zmluvy je krok 8)",
     "poradie krokov podľa\n   oddielu 5 a zmluvy je krok 8)")

texts = {}
for name, pairs in E.items():
    p = os.path.join(Z, name)
    t = open(p, encoding="utf-8").read()
    for old, new in pairs:
        n = t.count(old)
        if n != 1:
            sys.exit(f"{name}: starý text sa nachádza {n}×: {old[:90]!r}")
        t = t.replace(old, new)
    texts[p] = t

for p, t in texts.items():
    open(p, "w", encoding="utf-8").write(t)
    print("zapísané", os.path.basename(p), len(E[os.path.basename(p)]), "úprav")
