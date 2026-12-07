# brana2 – vety do zoznamu zmien (opravy po krížovej kontrole: spracovanie knižnice a hľadanie)
- Oznámenie o dennom limite Androidu už nesľubuje „ťukni a pokračuje sa", keď sa po ťuknutí nič nespustí, napríklad pri vypnutom automatickom spracovaní alebo v Ľahkom profile pri rozpoznávaní textu či hľadaní predmetov. Vtedy poradí spustiť spracovanie znova v Nastaveniach → Galéria+.
- Ťuknutie na „Zastaviť" počas sťahovania modelu už nenechá na Domove chybu „zastavené".
- Vypnutie „Automatického spracovania" v Nastaveniach zastaví práve bežiace automatické spracovanie, ručne spustené beží ďalej. Opätovné zapnutie ho hneď znova rozbehne.
- Rýchle vypnutie a zapnutie „Automatického spracovania" ani „Zastaviť" s hneď novým spustením už nepustia tú istú úlohu dvakrát. Spracovanie sa potom dá vždy zastaviť.
- Keď hľadané slovo nájdeš na fotkách (text na bločku, QR, názov súboru), nad výsledkami sa už neukáže „Slovo … nepoznám" s ponukou stiahnuť model.
- Veľkosť modelu pre hľadanie po slovensky sa všade uvádza rovnako: ~540 MB.

Neoverené bez telefónu: rýchle vypnúť → zapnúť → vypnúť počas behu tvárí na nabíjačke; oznámenie o dennom limite
(onTimeout, Android 15/16) v Ľahkom profile a pri vypnutom automatickom spracovaní; „Zastaviť" počas sťahovania modelu;
obrazovka hľadania („lidl" na bločkoch bez viacjazyčného modelu) je overená len unit testom.
Zvyškové obmedzenie (zámer): úlohy ručného behu, ktoré v čase limitu ešte čakali v reťazi a nemajú index, automatický
beh nespustí. Známy starší stav pre 0.69: zastavenie sťahovania modelu ťuknutím na riadok v Nastaveniach zapíše
„Chyba: …: zastavené" (zastavuje sa mimo služby).
Riziko: ručné spustenie hneď po „Zastaviť" (kým predošlý beh dorába fotku) služba ticho preskočí – treba ťuknúť znova.
