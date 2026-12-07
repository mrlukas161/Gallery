# Línia SFÉRA – SKLADAČ A PREHLIADAČ — krok 2 (skreslenie objektívu, paralaxa, diagnostika, orez)
Kľúč línie: `skladac` · vetva: `sfera-skladac` · pracovná kópia: <scratchpad>/wt/skladac (existuje z kroku 1; najprv si pozri
`git log origin/rel-0.68..HEAD` a diff kroku 1). Rovnaké podklady a vlastníctvo súborov ako v kroku 1.

Urob:
1. **K5 Radiálne skreslenie k1 v doladení polôh.** Skladač dnes pozná len ideálnu dierkovú kameru; zvyškové
   skreslenie 2 / 5 / 10 % v rohu zníži PSNR z 33,1 na 29,3 / 23,2 / 19,4 dB (zdvojené hrany pri švoch). Pridaj jeden
   spoločný parameter k1 (model r_d = r·(1 + k1·r²) v normalizovaných súradniciach; smer voľby zdokumentuj) do
   PoseRefiner (Levenberg–Marquardt) so slabou väzbou na nulu, a používaj ho konzistentne v Matching (smer lúča),
   PoseRefiner a Warp (mapy). Podmienky: (a) pri scéne bez skreslenia sa výsledok nesmie zhoršiť (k1 ostane ≈ 0,
   PSNR a chyba póz v tolerancii dnešných testov); (b) pri simulovanom skreslení 5 % musí PSNR stúpnuť výrazne
   (cieľ ≥ +6 dB oproti dnešku) — syntetické scény a nástroje už existujú (SyntheticRoom, GenSession, StitchCli,
   StitchSyntheticTest; diagnostický DiagExp v diag_zmeny_wt.diff ukazuje, ako sa skreslenie simulovalo);
   (c) pri málo zhodách alebo paralaxe sa k1 nesmie „rozbehnúť" – obmedz rozsah a pri podozrivej hodnote sa vráť
   k k1 = 0; (d) čas doladenia nesmie citeľne narásť. Pridaj testy pre (a), (b), (c).
2. **K3 Paralaxa – upozornenie po zložení.** Najviac kvalitu kazí otáčanie mobilu okolo ruky namiesto okolo
   objektívu (rameno 20 cm: chyba polôh 1,5°, ohnisko sa „rozbehne" o +13 %). Keď doladenie skončí s ohniskom
   ≥ 1,05× zadaného A zvyškovou chybou > 0,2°, pridaj do výsledku typ varovania „paralaxa" a v službe z neho sprav
   radu: „Zábery sa presne nekryjú. Nabudúce drž mobil nad jedným miestom a otáčaj sa okolo neho, nie mobilom
   okolo seba."
3. **Diagnostika do výsledku**: do XMP výslednej fotky pridaj vlastný menný priestor Galérie+ s krátkym zhrnutím
   (verzia appky, objektív a zoom, zadané a doladené zorné pole, k1, počet záberov, koľko ostalo podľa senzorov,
   zvyšková chyba, počet dvojíc, šírka výstupu, časy fáz) — jediný spôsob, ako z Lukášovej fotky spätne zistiť,
   čo sa dialo. Prehliadače tretích strán to musia ignorovať (platné XMP, GPano polia bez zmeny). Test zápisu a
   čítania. To isté v čitateľnej podobe do stitch_log.txt.
4. **K8 Vodorovné orezanie nekompletnej gule**: ak nasnímaná časť nepokrýva celých 360°, orež aj stĺpce
   (CroppedAreaLeftPixels / CroppedAreaImageWidthPixels), s ohľadom na prechod cez ±180°. Prehliadač už výrez
   kreslí správne (overené), ale over to testom pre výrez so všetkými štyrmi okrajmi. Ak by to znamenalo veľký
   zásah do prelínania, sprav len orez hotového plátna.
Na konci (posledný krok línie): `:spherecore:test` celé 3× za sebou bez pádu, celé unit testy appky, detekt,
`:app:lintFossDebug`, commit, push.
