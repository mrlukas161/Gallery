# Línia RODINA — krok 1 (jadro: zverejnenie osôb, návrhy, skupiny)
Kľúč línie: `rodina` · vetva: `fix068b-rodina` · pracovná kópia: <scratchpad>/wt/rodina (tento krok ju vytvorí).

Oprav nálezy z kontroly 0.68 v súbore <scratchpad>/zadania/nalezy-rodina-a.json (čísla 4, 5, 15, 17, 18, 19). Každý nález má
`scenario` (čo sa pokazí), `evidence`, `fix` (overené odporúčanie recenzentov) a `note`.

Postup:
1. Prečítaj celé family/FamilyRecorder.kt, PublishRules.kt, FamilyStore.kt, FamilyProposals.kt, FamilyLocalState.kt,
   FamilySync.kt, OpLog*.kt, OpApplier.kt, MetaDao.kt, PeopleBackup*.kt a testy v app/src/test/kotlin/…/family.
2. **Nález 4 blokuje vydanie**: osoby, ktoré existovali pred 0.68, sa dnes berú ako zverejnené (0.67 zapisovala
   PersonCreate pri každej zálohe), takže mená osôb, ktoré majú tváre LEN v zamknutých alebo vylúčených priečinkoch,
   ďalej odchádzajú na druhý telefón. Urob jednorazovú migráciu stavu bez zmeny schémy family.db (značky v tabuľke
   meta / kľúč–hodnota) podľa poľa `fix`, vrátane poradia (musí prebehnúť skôr, než sa prvýkrát vyhodnotí
   zverejnenie) a správania pri novom spárovaní (staré PersonCreate zadržaných osôb nesmú odísť z op-logu).
   Cieľ: po aktualizácii na 0.68 neodíde meno, premenovanie, zlúčenie, zmazanie ani členstvo v skupine osoby,
   ktorá nemá ani jednu tvár v povolenom priečinku; osoba sa zverejní až vtedy, keď takú tvár dostane.
   Pokry testami: stará osoba len v zamknutom priečinku, stará osoba s povolenou tvárou, nové spárovanie (have = 0),
   opakované spustenie migrácie, osoba, ktorá povolenú tvár získa neskôr.
3. Nálezy 5, 15, 17, 18, 19: oprav podľa `fix`; ak po prečítaní kódu nález neplatí, nič nemeň a napíš dôkaz.
4. Na konci kroku: kompilácia a testy balíka family (celé testy a detekt až v poslednom kroku línie), commit, push.

Pozor: family.db má verziu 1 a exportovanú schému — žiadna zmena entít. Op-log je zdieľaný s druhým telefónom,
ktorý môže bežať na 0.67.x: formát operácií na drôte sa nesmie zmeniť nekompatibilne.
