# Poznámky vedúceho k 0.69 (priebežne; podklad pre bránu a zoznam zmien)

## E2a krok 1 (469f0b2ce) – mazanie
- Riziko z výsledku kroku: „smart albumy" (helpers/SmartAlbums.kt, predvolene vypnuté) berie DeletePolicy v Priečinkoch
  ako skutočné priečinky – potvrdenie povie „Fotky a videá priamo v priečinku … pôjdu do Koša", ale
  MainActivity.deleteFolders ich vyfiltruje (nie sú adresáre) a nič sa nestane. Overiť v bráne (pohľad „mazanie");
  oprava: pre smart album výsledok NOTHING s krátkou hláškou, alebo položku Zmazať pri ňom neponúkať.
- Veta o prázdnom priečinku (A23) sa ukazuje len tam, kde sa to vie lacno; v albume s filtrom médií môže sľúbiť
  zmazanie priečinka, ktorý ostane (deleteDirectoryIfEmpty to overí). Overiť znenie v bráne (pohľad „texty").
- Popisy tlačidiel potvrdenia („Do Koša", „Vymazať natrvalo", „Vysypať Kôš", Áno/Nie pri Obľúbených) zvolil
  programátor – pozrieť na snímkach.
- Kto mal zapnuté „Stále preskočiť potvrdenie", uvidí potvrdenie znova (zámer OD-12) – patrí do zoznamu zmien.

## Známe veci mimo 0.69.0 (do poznámky pre bránu, aby ich nehlásila ako regresiu)

Tieto medzery existujú už v 0.67.4 aj 0.68.0 a majú vlastnú líniu. Brána ich má hlásiť len vtedy, keď ich 0.69.0
**zhoršila** (nový povrch, ktorý ukáže viac ako doteraz).

- **Zamknutý priečinok nechráni podpriečinky** v zdedených častiach (mriežka Priečinkov, otvorenie albumu a fotky,
  widget, skratky, výber pre inú appku, výber priečinka z knižnice). Línia „zámok", rozhodnutia v
  `diag/zamok-podpriecinky/rozhodnutia-veduceho.md`. Nové karty musia brať zoznamy cez `Visibility`.
- **Päť úloh spracovania tvárí** číta aj zamknuté súbory (samostatná línia po „zámku").
- **`skip_authentication` z cudzej appky** (krok 3 línie „zámok").
- **Premenovanie** zamknutého priečinka alebo jeho nadradeného priečinka zámok stratí (krok 2 línie „zámok").

## Zoznam vedúceho po 0.69.0 (doplnené 8. 12.)

- Línia „zámok" (4 kroky) a po nej tváre. Zadania až nad stromom so zlúčenými E1a + E2a
  (`workflows/zadania-zamok.js`, args `{tree, treeDesc, base}`).
- Línia H2 (SigLIP 2): jadro na vetve `h2-siglip2` už teraz, UI (H2-8) po 0.69.0, súbory (H2-0) po súhlase Lukáša.
- Línia „heslo-mazanie": texty `fingerprint_setup_successfully` a `protection_setup_successfully` radia
  „preinštaluj appku". Doplniť, že mená osôb vráti záloha v `Documents/Galeria+/zalohy`, alebo radu zmeniť.
- Otázky na Lukáša (nie sú blokujúce): má on alebo manželka zamknutý priečinok a pamätajú si zámok; chce cestu
  „zabudnutý zámok" cez zámok obrazovky telefónu.

## Dodatok E2a-D1 (8. 12., po kroku 2)

Krok 2 línie E2a sám uviedol riziko: po voľbe „Spustiť bez hľadania predmetov" služba zapíše chybu
`a3_clip_metered_skipped`. Rozhodnutie vedúceho: vedomá voľba nie je chyba. Zadanie je v
`zadania69/e2a-d1.md`. Krok 3 už bežal, keď sa na to prišlo, preto ide dodatok ako samostatný malý krok
na vetve `ui069-e2a` po skončení línie (s nezávislou kontrolou), pred zlúčením do `rel-0.69`.

Skúšobné zlúčenie E1a (a9d78661b) + E2a (1f78c2485) nanečisto: jediný konflikt je poznámka v jednom riadku
`ui/FunctionMap.kt` (riadok o stiahnutí modelu) – berie sa znenie z E2a.
