package org.fossify.gallery.activities.main

import org.fossify.gallery.activities.main.MainMenuRules.Group
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// tabuľka z e1a-1 bod 4: ktoré skupiny položiek hornej lišty a ⋮ ukáže karta
class MainMenuRulesTest {

    private fun groups(tab: MainTab, emergency: Boolean = false, pick: Boolean = false) =
        MainMenuRules.groups(tab, emergency, pick)

    @Test
    fun fotky() {
        assertEquals(setOf(Group.CAMERA, Group.SHOW_ALL, Group.TEMP_HIDDEN, Group.MORE_APPS), groups(MainTab.PHOTOS))
    }

    @Test
    fun priecinkyMajuVsetkoOkremPoloziekAppky() {
        assertEquals(Group.entries.toSet() - Group.APP, groups(MainTab.FOLDERS))
    }

    @Test
    fun hladatAViacLenDalsieAplikacie() {
        assertEquals(setOf(Group.MORE_APPS), groups(MainTab.SEARCH))
        assertEquals(setOf(Group.MORE_APPS), groups(MainTab.MORE))
    }

    @Test
    fun vylucenePredvolenyAKosLenNaPriecinkoch() {
        MainTab.entries.filter { it != MainTab.FOLDERS }.forEach { tab ->
            listOf(Group.TEMP_EXCLUDED, Group.DEFAULT_FOLDER, Group.RECYCLE_BIN, Group.FOLDER_TOOLS).forEach {
                assertFalse("$tab: $it", it in groups(tab))
            }
        }
    }

    @Test
    fun sferaNastaveniaAOAplikaciiLenVNudzovomRezime() {
        MainTab.entries.forEach { tab ->
            assertFalse("$tab", Group.APP in groups(tab))
            assertTrue("$tab núdzový", Group.APP in groups(tab, emergency = true))
            assertTrue("$tab núdzový = Priečinky", groups(tab, emergency = true).containsAll(groups(MainTab.FOLDERS)))
        }
    }

    @Test
    fun vyberPreInuAppkuLenSkryteAVylucene() {
        MainTab.entries.forEach { tab ->
            listOf(true, false).forEach { emergency ->
                assertEquals(setOf(Group.TEMP_HIDDEN, Group.TEMP_EXCLUDED), groups(tab, emergency, pick = true))
            }
        }
    }
}
