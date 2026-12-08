Čo robí 45 ciest z audit-4 kap. A po E2a a po E1a kroku 3:
– r. 1–3, 8–10, 12–15, 18 a 43: ConfirmationDialog podľa DeletePolicy aj po hesle, „Stále preskočiť“ sa už nečíta, `tempSkip*` vracia vždy false. Pokrýva e2a-1 b. 2–4. Výnimka: text pri r. 12 a 15 o počte a zamknutých nesedí s tým, čo MainActivity naozaj presunie (nález 6).
– r. 15 (N1): opravené v DirectoryAdapter.deleteFolders; test strážiaci túto opravu chýba (nález 9).
– r. 16, 17, 25 a 5–6 (vysypanie Koša): potvrdenie ostáva, heslo sa nepýta. Je to vedome odložené (A7, 0.69.1).
– r. 19–21: OD-12 už spĺňajú.
– r. 22 (dialóg z PC): mimo rozsahu, ale v rozpore s kontrolou v e2a-3 (nález 8).
– r. 23–24 (web servera): mimo rozsahu, maže len s PIN servera.
– r. 29 a 45: ostávajú v MainActivity (e1a-1 b. 11). Kôš po 30 dňoch maže po položkách podľa dátumu, so súbehom s presunom do Koša sa nestretne.
– r. 44 (automatické zmazanie prázdneho priečinka): bez dialógu ako dnes, veta podľa A23.
– r. 39 (editor „Prepísať originál“): bez potvrdenia, mimo rozsahu.
– r. 4, 7, 11, 26–28, 30–38, 40–42: nie je to mazanie fotiek alebo sa nemení; r. 42 dostane potvrdenie (e2a-2).
Súkromie: nové čipy, počty, pás a riadky Viac som prešiel. Nálezy: 1, 2, 3, 7, 10, 13 (`special_count`).
Spracovanie knižnice: nálezy 4, 5, 12.
Životný cyklus PICK, otočenie a studený štart: nové riziko som nenašiel. Výber na Fotkách je viazaný na cestu (PPA:201-203), `updateItems` ukončí výber (PPA:117), potvrdenie v PPA si zoznam ciest zachytí vopred (PPA:358, 373).