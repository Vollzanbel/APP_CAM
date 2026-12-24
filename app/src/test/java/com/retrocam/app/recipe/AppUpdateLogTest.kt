package com.retrocam.app.recipe

import com.retrocam.app.camera.SelfTimer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AppUpdateLogTest {

    @Test
    fun newestEntryMatchesTheReleasedVersion() {
        val script = listOf(File("app/build.gradle.kts"), File("build.gradle.kts"))
            .first { it.isFile && "versionName" in it.readText() }
        val released = Regex("versionName = \"([^\"]+)\"").find(script.readText())!!.groupValues[1]
        assertEquals(released, AppUpdateLog.entries.first().version)
    }

    @Test
    fun entriesAreUniqueAndSaySomething() {
        val versions = AppUpdateLog.entries.map { it.version }
        assertEquals(versions, versions.distinct())
        for (entry in AppUpdateLog.entries) {
            val lines = entry.added + entry.changed + entry.fixed
            assertTrue(entry.version, lines.isNotEmpty() && lines.all { it.isNotBlank() })
        }
    }

    @Test
    fun selfTimerCyclesThroughOffThreeAndTenSeconds() {
        assertEquals(listOf(0, 3, 10), SelfTimer.entries.map { it.seconds })
        assertEquals(SelfTimer.OFF, SelfTimer.OFF.next().next().next())
    }
}
