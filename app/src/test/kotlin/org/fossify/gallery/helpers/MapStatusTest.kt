package org.fossify.gallery.helpers

import org.fossify.gallery.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MapStatusTest {
    @Test fun emptyMapWinsOverRestriction() {
        assertEquals(R.string.c4_map_empty, MapStatus.textRes(empty = true, results = true, filtered = true))
        assertEquals(R.string.c4_map_empty, MapStatus.textRes(empty = true, results = false, filtered = false))
    }

    @Test fun restrictionIsSaidInStatusNotTitle() {
        val results = MapStatus.textRes(empty = false, results = true, filtered = false)
        assertEquals(R.string.e2a_map_status_results, results)
        val filter = MapStatus.textRes(empty = false, results = false, filtered = true)
        assertEquals(R.string.e2a_map_status_filter, filter)
        assertEquals(
            R.string.e2a_map_status_results_filter,
            MapStatus.textRes(empty = false, results = true, filtered = true)
        )
    }

    @Test fun noRestrictionNoStatus() {
        assertNull(MapStatus.textRes(empty = false, results = false, filtered = false))
    }
}
