package org.fossify.gallery.family

import android.content.Context
import org.fossify.gallery.safety.TestCopy

// Smie rodinné prepojenie niečo poslať alebo prijať? Ostrá appka vždy (TestCopy.allowsFamily), skúšobná kópia
// nikdy: zmeny osôb by sa zapísali do ostrej Galérie+ na druhom telefóne a po obnove zálohy ostrej appky by kópia
// mala jej ID zariadenia aj zoznam prepojení, takže by sa na sieti ohlasovala namiesto nej.
//
// Sieť idú len dvoma miestami a obe sa pýtajú tu:
//  - FamilyServer.acquire: server aj ohlásenie cez NSD pre všetkých vlastníkov (párovanie, otvorenie appky,
//    okno pri nabíjaní, odpoveď po /f/ack, „Poslať“) — v kópii vráti null ako bez siete, release() nič nemá;
//  - FamilyClient.pair a openSession: každé spojenie s druhým telefónom (párovanie, synchronizácia, oznámenie
//    o zrušení prepojenia) aj hľadanie cez NSD.
// Aby sa spúšťače v kópii zbytočne nebudili a ponuky neklamali, „je s kým“ odpovedá v kópii nie
// (FamilyAutoSync.hasPartners → otvorenie appky, snapshot, okno pri nabíjaní; FamilySend.isPaired → „Poslať“)
// a obrazovka párovania ukáže len vysvetlenie (PairingActivity). Lokálne dáta (osoby, op-log) fungujú ďalej.
object FamilyNet {
    fun allowed(context: Context): Boolean = TestCopy.allowsFamily(context.packageName)
}
