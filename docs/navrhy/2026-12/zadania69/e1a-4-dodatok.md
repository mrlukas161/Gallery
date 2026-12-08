# E1a – dodatok 2 vedúceho: doladenie karty Viac po snímkach

Vedúci si pozrel snímky z kroku s dodatkom S1–S3 (`diag/snimky/069/krok3`). Karta Viac funguje, ale na snímkach
sú vidno štyri drobnosti. Tento krok ich opraví. **Správanie appky sa nemení** – len texty, rozloženie, jedna
ikona a test snímok. Platia spoločné pravidlá `SPOLOCNE.md`.

## V1 – nadpis sekcie „Knižnica" (dnes dvakrát „Spracovanie knižnice" pod sebou)

- Dnes: nadpis sekcie `more_section_processing` aj názov prvého riadku pod ním používajú ten istý reťazec
  `e1a_more_processing` („Spracovanie knižnice"). Na snímke `04-hlavna-viac-1-vrch-*` sú hneď pod sebou.
- Zmena: nový reťazec `e1a_more_section_library` = „Knižnica" v `res/values/strings_e1a.xml`. Použije ho LEN
  nadpis sekcie. Názov riadku ostáva „Spracovanie knižnice" (jedno meno pre jednu vec, rovnako ako v Nastaveniach).
- Ak sa nadpis sekcie viaže na reťazec aj inde (tabuľka `MoreRows.kt`, testy, `FunctionMap`/`NavigationMap`,
  `docs/testy/poistka.md`), uprav to tam tiež.
- Test (statický, vedľa `MoreRowsSourcesTest`): v `page_more.xml` žiadny nadpis sekcie nepoužíva ten istý
  `@string/…` ako názov niektorého riadku.

## V2 – popisy riadkov sa neorezávajú

- Dnes: popisy riadkov (druhý, sivý riadok textu) majú väčšinou `android:maxLines="1"` s `ellipsize="end"`.
  Pri predvolenom písme je orezaný popis riadku „Rozpis podľa úloh" („…a ďalších úlo…"), pri písme 1,3 aj popis
  riadku „Nastavenia" (snímka `22-lista-pismo-1-3-*`).
- Zmena:
  1. Všetky POPISY riadkov v `page_more.xml` dostanú `android:maxLines="2"`. Popis stavu spracovania ostáva
     na 3 riadkoch. Názvy riadkov nemeň.
  2. `e1a_more_processing_detail_sub` = „Čo je hotové pri jednotlivých úlohách".
- Test (statický): v `page_more.xml` nemá žiadny `TextView` s id končiacim na `_summary` hodnotu `maxLines="1"`.
  Ak sa popisy volajú inak, napíš test podľa skutočných id a do výsledku uveď, podľa čoho ich rozoznáva.

## V3 – ikona riadku „Prepojený telefón"

- Dnes: `@drawable/ic_phone_vector` (slúchadlo) – vyzerá ako telefonovanie.
- Zmena: nový súbor `app/src/main/res/drawable/ic_linked_phone_vector.xml` (obrys smartfónu, 24 dp) a riadok
  `more_pairing` ho použije:

```xml
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="#FFFFFFFF"
        android:pathData="M17,1.01L7,1c-1.1,0 -2,0.9 -2,2v18c0,1.1 0.9,2 2,2h10c1.1,0 2,-0.9 2,-2V3c0,-1.1 -0.9,-1.99 -2,-1.99zM17,19H7V5h10v14z" />
</vector>
```

- Over, že sa ikona farbí rovnako ako ostatné ikony karty (rovnaký spôsob, akým `MoreTab` farbí ikony riadkov).

## V4 – snímka karty Priečinky má čierne náhľady

- Dnes: `02-hlavna-priecinky-svetla.png` aj `-tmava.png` majú namiesto náhľadov priečinkov čierne plochy.
  Snímka `05-hlavna-menu-priecinky-*` (o chvíľu neskôr) náhľady má. Snímka sa teda robí skôr, než sa náhľady
  načítajú.
- Zmena len v teste snímok (`ScreenshotsTest` a jeho pomocníci). Produkčný kód kvôli snímke nemeň.
- Predošlý krok už skúšal dlhšie čakanie, `dispatchOnPreDraw`, 3× `requestLayout` a posun hodín – nepomohlo to.
  Tieto pokusy NEOPAKUJ. Skús jedinú inú vec: snímku `02-hlavna-priecinky-*` urob až PO snímke
  `05-hlavna-menu-priecinky-*` (ponuku ⋮ otvor, odfoť, zavri a až potom odfoť kartu Priečinky), lebo na snímke
  s ponukou náhľady sú. Mená súborov snímok ostávajú rovnaké.
- Rovnako skús snímku `18-priecinok-*` (bunky priečinka sú tiež čierne). Ak ani toto nepomôže, nechaj snímky
  tak, napíš to do `not_done` a ďalej to neskúmaj – je to obmedzenie testu, nie appky (na karte Fotky a na
  snímke s ponukou sa náhľady kreslia).
- Ak sa ukáže, že náhľady nechýbajú len na snímke, ale karta Priečinky ich pri prvom zobrazení naozaj nenačíta
  (chyba appky, nie testu), NEOPRAVUJ to naslepo: napíš to do výsledku ako nález s dôkazom.

## Snímky

Po úpravách vygeneruj snímky nanovo (`-Pui -Psnimky`) a skopíruj ich do `diag/snimky/069/krok3` (prepíš staré).
Pozri si aspoň tieto (nástrojom na čítanie obrázkov) a jednou vetou napíš, čo na nich je:
`02-hlavna-priecinky-svetla`, `04-hlavna-viac-1-vrch-svetla`, `04-hlavna-viac-1-vrch-tmava`,
`22-lista-pismo-1-3-svetla`.

## Čo sa NEROBÍ

- Žiadna zmena poradia sekcií, riadkov, obsluhy ťuknutí ani Nastavení.
- Rozbalenie „Pokročilých nástrojov" pri odkaze na riadok ostáva tak, ako je (vedúci to prijal).

## Výsledok kroku

- Čo sa zmenilo pri V1–V4 (súbory), ktoré testy pribudli.
- Vety do zoznamu zmien netreba (zmeny sú súčasťou novej karty Viac).
- Záverečné overenie línie = tri behy ako v predošlom kroku (bežné testy + detekt + lint; dymové v skúšobnej
  kópii; dymové v ostrej appke) a čísla z nich.
