# brana4 – vety do zoznamu zmien (opravy po krížovej kontrole: oznámenie o dennom limite, pravidlá batérie)
- Oznámenie o dennom limite Androidu povie pravdivo, kedy sa bude pokračovať: hneď po ťuknutí, keď appku otvoríš pri nabíjaní, alebo že treba spracovanie spustiť znova.
- Spracovanie, ktoré spustíš ručne, už nezastaví odpojenie nabíjačky ani slabá batéria.

Neoverené bez telefónu: skutočný onTimeout služby na Androide 15/16 (HyperOS 3) a text oznámenia, ktorý sa vtedy ukáže;
text v Ľahkom profile a pri voľbe „Nové fotky hneď…" (overené len čistou logikou); ručné spustenie úlohy po tom, čo ju
v tej istej inštancii služby zastavili pravidlá batérie (že ručný beh naozaj dobehne); lambda `allowed` v reťazi úloh je
pokrytá len statickou kontrolou zdrojáka.
Riziká: pri prázdnom zozname prerušených úloh (limit príde medzi dvoma úlohami reťaze) sa stav odhaduje ako pri tvárach;
pri voľbe „Nové fotky hneď…" s malou zvyšnou dávkou je text „pri nabíjaní" opatrnejší, než treba (na batérii by sa
pokračovalo hneď). Zastaraný záznam vo `watched` ostáva po `done` zámerne.
