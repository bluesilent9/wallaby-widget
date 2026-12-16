package com.guberdev.codexusage

import org.junit.Assert.assertEquals
import org.junit.Test

class ReserveDisplayTest {
    private val reset = 1_800_000_000L
    private val week = 604_800L

    private fun show(leftMillis: Long, used: Int, credits: Int? = 0, asSecondary: Boolean = false): ReserveDisplay {
        val window = UsageWindow(100 - used, reset, week)
        val snapshot = UsageSnapshot("pro", if (asSecondary) UsageWindow(15, reset, 18_000) else window,
            emptyList(), null, credits, (reset - 432_000) * 1_000,
            if (asSecondary) window else null)
        return ReserveDisplay.from(snapshot, reset * 1_000 - leftMillis)
    }

    @Test fun reservePolarityAndExactDayBoundary() {
        val day = 86_400_000L
        assertEquals("+6%", show(day + 1, 23).text)
        assertEquals(-12, show(day, 41).percent)
        assertEquals("0%", show(day, 29).text)
        assertEquals(RingMode.RESERVE, show(day, 29).mode)
        assertEquals(reset * 1_000 - day + 1, show(day, 29).repaintAtMillis)
    }

    @Test fun finalDayUsesUnsignedWeeklyUsage() {
        val d = show(86_399_999, 92, asSecondary = true)
        assertEquals("92%", d.text)
        assertEquals(92, d.percent)
        assertEquals(RingMode.USED, d.mode)
        assertEquals("0%", show(50_000, 0).text)
    }

    @Test fun exhaustedCountsDownWithCeilingAndLargestUnit() {
        assertEquals("5h", show(4 * 3_600_000L + 1, 100).text)
        assertEquals("43m", show(42 * 60_000L + 1, 100).text)
        assertEquals("45s", show(44_001, 100).text)
        assertEquals("1s", show(1, 100).text)
        assertEquals("1h", show(3_600_000, 100).text)
        assertEquals("60m", show(3_599_999, 100).text)
        assertEquals("1m", show(60_000, 100).text)
        assertEquals("60s", show(59_999, 100).text)
        assertEquals(RingMode.EMPTY, show(0, 100).mode)
        assertEquals(reset * 1_000 - 44_000, show(44_001, 100).repaintAtMillis)
    }

    @Test fun bankedResetOverridesBothPaceAndCountdown() {
        assertEquals("+1", show(500_000_000, 95, 1).text)
        assertEquals("+2", show(800_000, 95, 2).text)
        assertEquals("+1", show(45_000, 100, 1).text)
        assertEquals(RingMode.BANKED, show(45_000, 100, 1).mode)
        assertEquals(50, show(45_000, 50, 2).percent)
        assertEquals(null, show(45_000, 100, 1).repaintAtMillis)
        assertEquals("45s", show(44_001, 100, null).text)
        assertEquals("45s", show(44_001, 100, 0).text)
    }
}
