# Podklady k zoznamu zmien 0.69.0 (vety z krokov línií)

Zbiera vedúci počas behu línií. Výsledný zoznam zmien píše vedúci po bráne; vety sa ešte skrátia,
zjednotia a anglické sa preložia.

## E1a krok 1 (a9d78661b) – štyri karty

- Hlavná obrazovka má štyri karty: Fotky, Priečinky, Hľadať a Viac. Domov, Posledné a Preskúmať sú rozdelené medzi ne.
- Na karte Fotky sú najnovšie fotky a videá celej knižnice a nad nimi spomienka dňa s odkazom „Všetky ›".
- Karta Hľadať zoskupuje Ľudí, Miesta, Dokumenty, Špeciálne fotky a Obľúbené.
- Karta Viac obsahuje Nastavenia, Spracovanie knižnice, Podobné a duplikáty, Sféru, O aplikácii a Čo je nové. Kým beží spracovanie, na „Viac" svieti bodka.
- Pole hľadania hore na Fotkách, Hľadať a Viac vždy otvorí Hľadanie a nechá ťa na tej istej karte.
- Pri výbere fotky pre inú aplikáciu pole hore len filtruje priečinky.
- Späť z inej karty ťa najprv vráti na úvodnú kartu, až potom aplikácia skončí.
- V Nastaveniach si vyberieš úvodnú kartu: Fotky, Priečinky, Hľadať alebo Viac.
- Po otočení telefónu ostane otvorená tá istá karta a predvolený priečinok sa znova neotvorí.
- Položka, ktorá ruší predvolený priečinok, sa volá „Odobrať predvolený priečinok".
- Po aktualizácii sa raz nad spodnou lištou ukáže krátke vysvetlenie nových kariet s tlačidlom „Čo je nové".

## E2a krok 1 (469f0b2ce) – mazanie

- Mazanie fotiek a videí sa vždy potvrdí jedným jasným dialógom: pri zapnutom Koši „Naozaj chceš presunúť … do Koša?", natrvalo sa maže len v Koši alebo pri vypnutom Koši a dialóg to povie slovom „natrvalo".
- Z dialógu mazania zmizli začiarknutia „Nepýtať sa už v tomto spustení" a „Vynechať Kôš a vymazať natrvalo"; staré nastavenie „Stále preskočiť potvrdenie vymazania súborov" už mazanie neobchádza.
- Potvrdenie sa ukáže aj po zadaní hesla na mazanie.
- Mazanie priečinka presne povie, čo sa stane: fotky a videá priamo v priečinku pôjdu do Koša, podpriečinky ostanú, zamknuté priečinky sa pri hromadnom mazaní vynechajú, prázdny priečinok sa potom vymaže (ak je to zapnuté).
- „Zmazať" na priečinku Obľúbené teraz pravdivo ponúkne „Zrušiť označenie Obľúbené pri všetkých fotkách a videách? Súbory ostanú na mieste."
- Oprava: keď je vybraný Kôš spolu s bežnými priečinkami, Kôš sa už nevysype (mohli sa stratiť aj práve presunuté fotky); Kôš a Obľúbené sa pri hromadnom mazaní vynechajú.
- Dočasné zobrazenie skrytých a vylúčených priečinkov sa po reštarte appky už nikdy neobnoví zapnuté.

## E2a krok 2 (1f78c2485) – potvrdenie pred spracovaním, Nastavenia (agent vrátil po anglicky, preložené)

- Pred ručným spustením spracovania knižnice sa appka raz spýta: čo sa spracuje, či sa stiahne model a aký je veľký, a že spracovanie beží na pozadí a dá sa zastaviť.
- Na mobilných dátach si môžeš vybrať spracovanie bez hľadania predmetov a model stiahnuť neskôr na Wi-Fi.
- Kým spracovanie beží, ťuknutie na Spracovanie knižnice ukáže, čo je už hotové, s tlačidlom „Spracovať všetko".
- „Vymazať cache" sa najprv spýta.
- Server pre PC má nový riadok „Kopírovať adresu", ktorý je vidieť, kým server beží.
- V albume so zapnutým „Zobraziť obsah všetkých priečinkov" sa dajú v ponuke ⋮ dočasne zobraziť vylúčené priečinky (po hesle na vylúčené priečinky); po zavretí albumu sa to samo vypne. Zamknuté priečinky sa nezobrazia nikdy.

## Dodatok vedúceho E2a-D1 (f37a07281) – hotové

- Keď na mobilných dátach spustíš spracovanie bez hľadania predmetov, appka to už neohlási ako chybu.

## E1a krok 2 (ddde311bd) – riadok Zbierky (agent vrátil vety za celú líniu po kroku 2)

- Dole sú štyri karty: Fotky, Priečinky, Hľadať a Viac. Domov a Preskúmať sme do nich rozdelili.
- Fotky ukazujú najnovšie fotky a videá a nad nimi kompaktnú Spomienku s odkazom na všetky spomienky.
- Pole Hľadať hore otvorí hľadanie v celej knižnici z každej karty a už ťa neprepne na Priečinky.
- Karta Hľadať má Ľudí a Miesta, karta Viac Nastavenia, Spracovanie knižnice a Podobné a duplikáty.
- V Nastaveniach si vyberieš, na ktorej karte sa appka otvorí.
- Ponuka ⋮ ukazuje len položky, ktoré na danej karte dávajú zmysel.
- Na karte Priečinky je nad mriežkou riadok Zbierky: Obľúbené, Dokumenty, Špeciálne fotky, Sféry a Kôš.
- Obľúbené a Kôš ostávajú ako priečinky v mriežke; v riadku Zbierky ich nájdeš vtedy, keď v mriežke nie sú (napr. prázdny Kôš).
- Kôš sa už neotvára z ponuky ⋮, ale z riadku Zbierky alebo z mriežky.
- Riadok Zbierky môžeš posúvať prstom do strán – karta sa pritom neprepne.

## E2a krok 3 (ea6962ed7) – mená, šípka Sféry, lišta Späť (agent vrátil 13 viet za celú líniu E2a)

- Mazanie je všade rovnaké: súbory idú do Koša s jedným potvrdením, natrvalo sa maže len v Koši a pri vypnutom Koši.
- Z dialógu mazania zmizli voľby „Vynechať Kôš a vymazať natrvalo“ a „Nepýtať sa už v tomto spustení“ a z Nastavení prepínač „Stále preskočiť potvrdenie vymazania súborov“.
- Hromadné mazanie priečinkov vynecháva Kôš a Obľúbené, takže Kôš sa pri ňom už nevysype.
- Automatické albumy (Videá, GIFy, RAW) sa nedajú zmazať ako priečinok – appka povie, že fotky treba zmazať priamo v albume.
- Ručné spustenie spracovania v Nastaveniach (riadok Spracovanie knižnice aj spúšťače jednotlivých úloh) sa najprv opýta, čo sa spustí.
- Počas behu ukáže ťuk na riadok Spracovanie knižnice rozpis podľa úloh s tlačidlom „Spracovať všetko“.
- „Vymazať cache“ sa pred vymazaním opýta.
- Pri Serveri pre PC je riadok „Kopírovať adresu“, keď server beží.
- V režime „Zobraziť obsah všetkých priečinkov“ má ⋮ albumu položku „Dočasne zobraziť vylúčené“.
- Zjednotené názvy: Miesta, Prepojený telefón, Hľadať, Hľadať v knižnici (po A43; pôvodne „v celej knižnici“), Server pre PC, hľadanie predmetov a Galéria+; filtre hovoria, čo filtrujú (Druh dokumentu, Druh fotky, Čo ukázať na mape).
- Mapa sa vždy volá Miesta; že ukazuje len výsledky hľadania alebo má zapnutý filter, povie text na jej spodku.
- Sféra má šípku späť ako ostatné obrazovky.
- Lišta „Späť“ po akcii v Podobných a duplikátoch ostane všade 10 sekúnd.

## Rozhodnutia vedúceho po snímkach kroku 2 (A42, A43) – premietnu sa do viet

- Popisy kariet v spodnej lište sú vidno stále (Fotky, Priečinky, Hľadať, Viac), nielen pod vybranou kartou.
- Hľadanie v celej knižnici sa volá „Hľadať v knižnici" (kratšie, zmestí sa do poľa). Vety vyššie, ktoré hovoria
  „Hľadať v celej knižnici", treba pri písaní zoznamu zmien prepísať.

## Rozhodnutia vedúceho po nezávislej kontrole celej línie E2a (8. 12., verdikt ok, v kóde bez nálezu)

- Veta „Automatické albumy (Videá, GIFy, RAW) sa nedajú zmazať ako priečinok…" do zoznamu zmien NEJDE. Je to
  poistka bez viditeľného účinku: dlaždicu automatického albumu v 0.69 nič nevytvára, Lukáš by čítal o funkcii,
  ktorú nemá ako vyvolať.
- Anglické vety kroku 2 sa nepoužijú (slovenský preklad je vyššie). Základ pre časť E2a = 13 viet kroku 3 bez vety
  o automatických albumoch + veta D1.
- Známe drobnosti pod prahom nálezu (do zoznamu zmien nejdú, ostávajú v poznámkach): riadok „Kopírovať adresu" sa
  po zastavení servera môže pri otvorenom hľadaní v Nastaveniach ukázať ešte najviac 1,5 s; stará chyba hľadania
  predmetov z predošlého behu ostane vidno aj po „Spustiť bez hľadania predmetov", kým sa hľadanie predmetov znova
  nespustí.

## E1a opravy po kontrole (673f6cb08) – nová veta oproti kroku 2

- Po zamknutí priečinka alebo vypnutí skrytých sa na kartách nikdy neukáže starý zoznam, ani keď sa ešte načítavali.
- (Veta o poli hore sa prepíše podľa A43: „Pole Hľadať hore otvorí hľadanie v knižnici z každej karty a nechá ťa
  na tej istej karte.")
