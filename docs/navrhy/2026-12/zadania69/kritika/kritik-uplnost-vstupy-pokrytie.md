VSTUP → PO KROKU 1 | PO KROKU 2 | PO KROKU 3 (po zlúčení E2a). Rozpor alebo medzera = [nález].
r1 pole v lište → Priečinky: filter; Fotky/Hľadať/Viac: SearchActivity bez prepnutia; PICK: len filter | = | = [1: dve miesta; 4: bez riadku NavigationMap]
r2 odkaz pod filtrom → Priečinky, hneď po otvorení poľa, v PICK skrytý | = (nad Zbierkami) | = (text „Hľadať v celej knižnici“ z E2a) [4]
r3 fotoaparát → ikona Fotky + Priečinky (z Hľadať a Viac zmizne – plán r3) | = | = [1]
r4 show_all → ikona Fotky + Priečinky (A4), správanie OD-5 | = | = [1]
r5–9 Zoradiť, Filter, Typ, Stĺpce, Nový priečinok → Priečinky ako dnes | = | =
r10 ⋮ Sféra → Viac | Viac | Viac → Fotenie
r11–12 dočasne skryté → ⋮ Fotky + Priečinky (podmienka neuvedená) | = | = [1, 8, 10]
r13–14 dočasne vylúčené → ⋮ Priečinky (aj v PICK cez menu_main_intent) | = | = [8]
r15 zrušiť predvolený → ⋮ Priečinky, titulok unset_as_default_folder | = | =
r16 ⋮ Kôš → ⋮ Priečinky (useRecycleBin ∧ !showRecycleBinAtFolders) | čip Kôš (useRecycleBin ∧ Kôš nie v mriežke, aj prázdny – A25), z ⋮ preč | = [3]
r17–18 ⋮ Nastavenia, O aplikácii → Viac | Viac | Viac → Aplikácia; v stave poistky bez miesta [9]
r19 ⋮ Ďalšie aplikácie → ⋮ všetky karty (foss nikdy) | = | Viac → Aplikácia, z ⋮ preč
r20–21 lišta, opätovný ťuk → 4 karty, onReselected | = | =
r22 potiahnutie → ostáva, v PICK vypnuté | na riadku Zbierok neprepne | =
r23 Späť → hľadanie → podpriečinky → úvodná karta → zavrieť | = (riadok Zbierok sa musí vrátiť [3]) | =
r24 Domov pole → zaniká → r1 | = | =
r25 Na upratanie → Viac → Podobné a duplikáty (bez indexu TASK_PHASH ako dnes) | = | bez indexu cez IndexStartFlow
r26 karta Spomienka → Fotky, nad mriežkou | = | = [10]
r27/48 Ľudia → Hľadať → Ľudia (počet cez FaceVisibility) | = | =
r28/50 Dokumenty → Hľadať (dočasne) | čip Dokumenty | =
r29/49 Miesta → Hľadať (bez počtu) | = | =
r30/47 Spomienky → Fotky „Všetky spomienky ›“ vždy | = | =
r31 dlaždica fotoaparát → ikona r3 | = | =
r32 Obľúbené → len virtuálny priečinok v mriežke, inak dočasne bez vstupu (dodatok to pripúšťa) | čip Obľúbené, keď nie je v mriežke | = [3]
r33 riadok stavu → Viac, obe vetvy ako dnes, bodka na Viac | = | cez IndexStartFlow, počas behu Rozpis + Zastaviť [11a]
r34–36 zoznam priečinkov na Domove → zaniká (karta Priečinky) | = | =
r37–42 Priečinky → bez zmeny | + riadok Zbierky | =
r43–46 Posledné → Fotky 1:1 + veta o strope 3000 | = | =
r51 Špeciálne → Hľadať (dočasne) | čip Špeciálne fotky | =
r52 Podobné z Preskúmať → Viac (r25) | = | =
r53 Hľadať čokoľvek → pole r1 | = | =
r54–62 dialógy a automatické akcie → MainActivity, na každej karte | = | = [5: tryLoadGallery chýba v zozname; 6: bez testu]
NOVÉ VSTUPY: Viac → Čo je nové (k1); čip Sféry (k2) = druhé miesto popri priečinku v mriežke [2, 11b]; Viac → Server pre PC, Fotoaparát pre PC, Prepojený telefón, batéria, Zálohy ×5, Export nastavení [12], Aktualizácie, Rozpis, Zastaviť (k3).
X1–X4 (PICK, GET_CONTENT, viacnásobný výber, tapeta) → len Priečinky, bez lišty, pole bez SearchActivity, odkaz skrytý | + Zbierky skryté | = [8: prepareMenu nad menu_main_intent]
X5 VIEW bez dát, X19 ikona appky, X11/X12 notifikácie → úvodná karta podľa start_tab; autoScanIfStale v onResume (staticky strážené) | = | =
X6, X7, X10, X13–X17, X20–X22 → bez zmeny (X20 Nastavenia: riadok search_all_files skrytý, čítanie úvodnej karty [7])
X8 widget, X9 odkaz na priečinok → MediaActivity bez zmeny (žiadna trieda nezaniká)
X18 dialóg z PC → MainActivity.onResume [6]
X23 návrat zo „Zobraziť všetko“ → nová MainActivity na úvodnej karte
S1 → Nastavenia ťuk (E2a: cez IndexStartFlow) + od k1 Viac. S2 → podržanie ostáva + k3 Viac Rozpis. S3–S5, S7–S15 → Nastavenia (E2a potvrdenie pri S4, S9, S11–S14). S6, S21–S24 → Nastavenia + k3 odkaz z Viac. S16 → Nastavenia + k3 odkaz. S17 → podržanie + E2a „Kopírovať adresu“ [11c]. S18–S20 → Nastavenia + k3 Viac. S25, S26 → Nastavenia + Viac (S26 už od k1, S25 v k3). S27, S29 → Nastavenia. S28 → Nastavenia s potvrdením (E2a). S30 → Nastavenia + k3 odkaz [12].
Plán 1.4 (0.69.0): r1–r3, r5–r7, r9–r13, r15–r23, r28, r30–r36, r66, r67, r69–r75, r77 majú vykonávateľa. r4 a r39 sú podľa OD-5, A4 a A24 posunuté do E1c (0.69.2). r8: E1a (Fotky, Priečinky) + E2a b. 4 (album). r14: E6 zrušené (D12). r25: navyše v Zbierkach len podľa D2/A25. r26, r27, r41, r42: E2a. r29: E3. r62, r63: E2a-3. r48 šípka: A8 (neskôr). r61 rodičia: E1c, šípka hornej lišty volá finish(). r79: žiadna trieda nezaniká. r86 test: chýba vykonávateľ [6].