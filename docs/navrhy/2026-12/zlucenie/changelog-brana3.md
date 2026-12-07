# brana3 – vety do zoznamu zmien (opravy po krížovej kontrole: Sféra a skúšobná kópia)
- Keď sa guľa na pozadí nepodarí zložiť, príde o tom oznámenie aj s dôvodom a ťuknutím sa dostaneš k možnosti skúsiť to znova.
- Ťuknutie na staré oznámenie o zlyhaní skladania už nepreruší snímanie novej gule.
- Počas ukladania prvého záberu Sféry sa už nedá prepnúť objektív ani hustota bodov, takže sa prvý záber nezapíše s nesprávnym objektívom.
- Skúšobná kópia neponúka aktualizácie, aby nechtiac neaktualizovala ostrú Galériu+. (Do zoznamu zmien ostrej appky nepatrí – len na stránku výsledku.)

Neoverené bez telefónu: oznámenie „Skladanie zlyhalo" na Androide 16 / HyperOS 3 (zobrazenie, ťuk otvorí výsledok s chybou;
pri zamietnutých oznámeniach sa neukáže); ťuk na staré oznámenie počas snímania novej gule (snímanie má pokračovať);
skutočné zlyhanie pre pamäť a časový limit; zrušenie oznámenia o zlyhaní pri „Zložiť rozrobenú" / „Skúsiť znova", keď proces
medzitým zanikol; zošednutie čipov objektívu a hustoty pri skutočnej spúšti; skúšobná kópia na telefóne (Nastavenia bez
prepínača automatickej kontroly, riadok s verziou sa nedá ťuknúť, žiadne spojenie na api.github.com).
Riziko: keď sa ťuk na oznámenie o zlyhaní počas snímania ignoruje, oznámenie zmizne (autoCancel) – rozrobená guľa sa dá
zložiť z ponuky „Rozrobená guľa", nič sa nestratí. V kópii ostáva riadok „Skontrolovať aktualizácie" viditeľný (nedá sa
ťuknúť, súhrn „Verzia X · skúšobná kópia sa neaktualizuje"), lebo verziu v Nastaveniach ukazuje len on.
