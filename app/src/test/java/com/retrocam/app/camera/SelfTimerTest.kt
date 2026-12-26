package com.retrocam.app.camera

import com.retrocam.app.recipe.ShootingSetup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SelfTimerTest {

    @Test
    fun withoutAnythingChosenEveryPressIsOnePhoto() {
        for (use in TimerUse.entries) {
            assertEquals(0, SelfTimer.OFF.more(use, emptyPlaces = 4))
            assertNull(SelfTimer.OFF.badge(use, places = 4))
        }
        assertNull(PhotoSeries.of(0))
    }

    @Test
    fun aSeriesOnlyRunsWhereItMakesSense() {
        val timer = SelfTimer(delay = 3, photos = 5, pause = 10, fills = true)
        assertEquals(4, timer.more(TimerUse.PHOTOS))
        assertEquals("only what is still empty", 2, timer.more(TimerUse.LAYOUT, emptyPlaces = 3))
        assertEquals(0, timer.more(TimerUse.LAYOUT, emptyPlaces = 0))
        assertEquals(0, timer.more(TimerUse.VIDEO))
        assertEquals(0, timer.more(TimerUse.EXPOSURES))
        assertEquals(listOf("5x", "4x", "3", "3"), TimerUse.entries.map { timer.badge(it, places = 4) })
    }

    @Test
    fun aSeriesCountsToItsEnd() {
        val all = generateSequence(PhotoSeries.of(4)) { it.next() }.toList()
        assertEquals(listOf(1, 2, 3, 4, 5), all.map { it.number })
        assertTrue(all.last().isLast)
        assertFalse(all[3].isLast)
    }

    @Test
    fun thePauseRunsFromOnePressToTheNext() {
        assertEquals(10, PhotoSeries.wait(10, 0))
        assertEquals(9, PhotoSeries.wait(10, 1_400))
        assertEquals("a slow photo delays the next one", 1, PhotoSeries.wait(3, 8_000))
        assertEquals(3, PhotoSeries.wait(3, -500))
    }

    @Test
    fun everythingAPackageAsksForCanBeChosen() {
        assertTrue(SelfTimer.DELAYS.containsAll(ShootingSetup.TIMERS))
    }

    @Test
    fun theWordsNameTheChosenNumbers() {
        val timer = SelfTimer(delay = 10, photos = 20, pause = 30, fills = true)
        for (number in listOf("10 detik", "20 kali", "30 detik")) assertTrue(number, number in timer.words(TimerUse.PHOTOS))
        assertTrue("semua kotak" in timer.words(TimerUse.LAYOUT))
        assertTrue("Rekaman" in timer.words(TimerUse.VIDEO))
        assertFalse("20" in timer.words(TimerUse.EXPOSURES))
    }
}
