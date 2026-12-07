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
}
