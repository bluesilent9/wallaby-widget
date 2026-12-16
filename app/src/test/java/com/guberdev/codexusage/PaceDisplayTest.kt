package com.guberdev.codexusage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PaceDisplayTest {
    @Test fun usesLargestWholeUnit() {
        assertEquals("5 days left", PaceDisplay.countdown(5 * 86_400L + 4 * 3_600))
        assertEquals("1 day left", PaceDisplay.countdown(86_400))
        assertEquals("23 hours left", PaceDisplay.countdown(86_399))
        assertEquals("1 hour left", PaceDisplay.countdown(3_600))
        assertEquals("59 min left", PaceDisplay.countdown(3_599))
        assertEquals("0 min left", PaceDisplay.countdown(59))
    }

    private fun sample(): UsageSnapshot {
        val now = 1_800_000_000L
        return UsageSnapshot(
            planType = null, primary = UsageWindow(10, now + 1800, 18_000),
            secondary = UsageWindow(77, now + 435_456, 604_800),
            additionalLimits = emptyList(), creditBalance = null, fetchedAtEpochMillis = now * 1000
        )
    }

    @Test fun weeklyUsageAndPaceUseSameSnapshot() {
        val s = sample()
        val m = PaceDisplay.from(s, s.fetchedAtEpochMillis)
        assertEquals(23, m.used)
        assertEquals(28, m.expected)
        assertEquals("5 days left", m.reset)
        val later = PaceDisplay.from(s, s.fetchedAtEpochMillis + 4_000_000)
        assertEquals(28, later.expected)
        assertEquals("CODEX • CACHED", later.title)
    }

    @Test fun doesNotInventNewUsageAtReset() {
        val s = sample()
        val m = PaceDisplay.from(s, s.secondary!!.resetAtEpochSeconds!! * 1000L)
        assertNull(m.used)
        assertNull(m.expected)
        assertEquals("Refresh after reset", m.reset)
    }

    @Test fun noFiveHourFallback() {
        val s = sample().copy(secondary = null)
        assertNull(PaceDisplay.from(s, s.fetchedAtEpochMillis).used)
    }
}
