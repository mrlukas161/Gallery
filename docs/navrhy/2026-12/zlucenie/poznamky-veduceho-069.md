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
