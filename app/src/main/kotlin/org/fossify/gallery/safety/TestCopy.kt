package org.fossify.gallery.safety

// Skúšobná kópia appky: ladiaca zostava s iným ID balíka (napr. sk.havrila.galeria.debug), ktorá sa
// nainštaluje vedľa ostrej appky. Má vlastné databázy, preferencie a priečinok záloh (AutoBackupNames);
// pri prvom otvorení ukáže upozornenie (TestCopyNotice). Čistá logika bez Androidu (TestCopyTest).
object TestCopy {
    const val LIVE_PACKAGE = "sk.havrila.galeria"

    // ostrá appka = ID balíka presne sk.havrila.galeria; všetko ostatné je skúšobná kópia
    fun isLive(packageId: String): Boolean = packageId == LIVE_PACKAGE

    // upozornenie len v skúšobnej kópii a len raz; ostrá appka sa na preferencie ani nepýta
    fun shouldShowNotice(packageId: String, alreadyShown: () -> Boolean): Boolean =
        !isLive(packageId) && !alreadyShown()

    // Uvítanie pri prvom spustení ponúka „Spustiť spracovanie“ celej knižnice — v skúšobnej kópii sa vynechá,
    // aby neodporovalo jej upozorneniu. Ostrá appka ho ukazuje ako doteraz.
    fun showsIntro(packageId: String): Boolean = isLive(packageId)

    // Rodinné prepojenie (server, NSD, klient, plánovač, „Poslať“) beží len v ostrej appke — tam vždy, ako doteraz.
    // Skúšobná kópia by zmeny osôb zapísala do ostrej Galérie+ na druhom telefóne; po obnove zálohy ostrej appky
    // by mala aj jej ID zariadenia a zoznam prepojení a ohlasovala by sa namiesto nej (family.FamilyNet).
    fun allowsFamily(packageId: String): Boolean = isLive(packageId)

    // Aktualizáciu z GitHubu ponúka len ostrá appka (AppUpdater). Vydávaný APK má balík ostrej appky, takže
    // „aktualizácia“ zo skúšobnej kópie by nainštalovala novú verziu do OSTREJ appky a kópia by ju ponúkala
    // každý deň znova. Kópia sa preto kvôli aktualizácii na GitHub vôbec nepripája.
    fun allowsSelfUpdate(packageId: String): Boolean = isLive(packageId)

    // Automatické spracovanie knižnice je v skúšobnej kópii predvolene vypnuté (prázdne DB = celá knižnica
    // by bola „nová“). Zapíše sa len raz, keď ho používateľ ešte nenastavil — v Nastaveniach si ho môže zapnúť.
    // Ostrá appka sa na preferencie ani nepýta.
    fun shouldDisableAutoIndex(packageId: String, hasSetting: () -> Boolean): Boolean =
        !isLive(packageId) && !hasSetting()
}
