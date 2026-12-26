package com.retrocam.app.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TallyAndPaceTest {

    @Test
    fun tally_countsWhatTheUserSaid() {
        var tally = AccuracyTally().add("Hewan", true).add("Hewan", false).add("Ruangan", true)
        assertEquals(67, tally.percent)
        assertNull("one mistake says nothing yet", tally.weakest)
        tally = tally.add("Hewan", false)
        assertEquals("Hewan", tally.weakest)
        assertEquals("changing the mind leaves no trace", tally, tally.add("Kota", false).remove("Kota", false))
        assertEquals(0, AccuracyTally().remove("Kota", true).total)
    }

    @Test
    fun pace_describesTheTimeLeft() {
        val pace = WorkPace()
        assertNull(pace.remaining(5))
        assertEquals(0L, pace.breakMillis)
        pace.record(400)
        pace.record(600)
        assertEquals(7, pace.seconds(13))
        assertEquals("sekitar 7 detik", pace.remaining(13))
        assertNull(pace.remaining(0))
        assertEquals(125L, pace.breakMillis)
        pace.record(20_000)
        assertEquals("a slow phone still gets short breaks", 250L, pace.breakMillis)
        assertEquals("sekitar 2 menit", WorkPace.describe(110))
    }
}
