# Línia RODINA — krok 2 (synchronizácia, sieť, texty)
Kľúč línie: `rodina` · vetva: `fix068b-rodina` · pracovná kópia: <scratchpad>/wt/rodina (už existuje z kroku 1; pokračuj na nej,
najprv si pozri `git log origin/rel-0.68..HEAD` a diff kroku 1, aby si nadviazal).

Oprav nálezy v <scratchpad>/zadania/nalezy-rodina-b.json (čísla 6, 14, 16, 20, 21, 22, 23, 24, 28, 39).
- 23 a 24 sú „neisté": najprv over čítaním kódu (a dokumentácie Androidu, ak treba). Ak sa potvrdia, oprav;
  ak nie, nemeň nič a napíš dôkaz.
- 6 a 21 sú texty (res/values/strings_family*.xml): musia hovoriť pravdu o tom, čo treba urobiť. Tykanie.
- 28: family/BundleApplier.kt — vektory z balíka od partnera na 0.67 obchádzajú prepočet otočených fotiek.
- 39: PairingActivity — po zamietnutí povolenia fotoaparátu musí „Naskenovať QR" používateľovi povedať, čo sa stalo
  a ako to napraviť (nie ticho nič).
Ku každej oprave logiky test. Na konci: celé unit testy + detekt, commit, push.
