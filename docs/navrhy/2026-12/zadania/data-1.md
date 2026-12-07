# Línia DÁTA A SÚKROMIE — krok 1
Kľúč línie: `data` · vetva: `fix068b-data` · pracovná kópia: <scratchpad>/wt/data (tento krok ju vytvorí).

Oprav nálezy v <scratchpad>/zadania/nalezy-data.json (čísla 1, 2, 3, 11, 12, 13).
- 1 (P2, súkromie): záloha obľúbených vynecháva len presne zamknutý priečinok; podpriečinky zamknutých a vylúčené
  priečinky odchádzajú do Dokumentov. Použi spoločný filter viditeľnosti (helpers/Visibility.kt, VisibilityRules.kt),
  nie vlastné porovnanie ciest.
- 2 (P2, bezpečnosť dát): po vymazaní dát appky alebo preinštalovaní sa prázdna záloha počíta ako „zdravá" a rotácia
  do 4 týždňov zmaže dobré zálohy pomenovaných tvárí. Prázdna alebo výrazne menšia záloha nesmie vytlačiť dobrú.
  Toto je ochrana nenahraditeľných dát — pokry testami všetky vetvy (prázdna DB, čerstvá inštalácia, poškodená DB,
  normálny rast, legitímne zmazanie osôb).
- 3 (P2): prehliadač — po zrušení PIN-u alebo tichom zatvorení ostane nastavený PathTransfer.forViewer a ďalšia
  fotka z bežného priečinka ukáže nesprávny zoznam.
- 11, 12: text a spoločný filter pre „Posledné" na Domove (activities/MainActivity.kt — meň len nevyhnutné riadky,
  súbor upravujú aj iné línie).
- 13 je „neisté": najprv over; ak platí, oprav, inak napíš dôkaz.
Ku každej oprave test. Na konci: celé unit testy + detekt, commit, push.
