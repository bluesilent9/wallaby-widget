package com.guberdev.codexusage

import kotlin.math.roundToInt

internal data class PaceDisplay(val used: Int?, val expected: Int?, val reset: String, val title: String) {
    companion object {
        private const val WEEK = 604_800L
        fun from(snapshot: UsageSnapshot?, nowMillis: Long): PaceDisplay {
            if (snapshot == null) return PaceDisplay(null, null, "Tap to sign in", "CODEX • WEEKLY")
            val weekly = listOfNotNull(snapshot.primary, snapshot.secondary)
                .firstOrNull { it.windowSeconds == WEEK }
                ?: snapshot.secondary?.takeIf { it.windowSeconds == null }
                ?: return PaceDisplay(null, null, "No weekly limit", "CODEX • WEEKLY")
            val resetAt = weekly.resetAtEpochSeconds?.takeIf { it > 0 }
                ?: return PaceDisplay(100 - weekly.remainingPercent.coerceIn(0, 100), null, "Reset unavailable", "CODEX • WEEKLY")
            val now = nowMillis / 1000L
            if (resetAt <= now) return PaceDisplay(null, null, "Refresh after reset", "CODEX • WEEKLY")
            val duration = weekly.windowSeconds ?: WEEK
            val fetchedMillis = snapshot.fetchedAtEpochMillis
            val sampledAt = fetchedMillis / 1000.0
            val expected = if (fetchedMillis > 0 && sampledAt <= nowMillis / 1000.0 && sampledAt < resetAt &&
                resetAt - sampledAt <= duration)
                (100 * (1 - (resetAt - sampledAt) / duration)).roundToInt().coerceIn(0, 100)
                else null
            val title = if (fetchedMillis <= 0 || nowMillis - fetchedMillis > 3_600_000L) "CODEX • CACHED" else "CODEX • WEEKLY"
            return PaceDisplay(100 - weekly.remainingPercent.coerceIn(0, 100), expected, countdown(resetAt - now), title)
        }

        fun countdown(seconds: Long): String {
            val (value, unit) = when {
                seconds >= 86_400 -> seconds / 86_400 to "day"
                seconds >= 3_600 -> seconds / 3_600 to "hour"
                else -> seconds.coerceAtLeast(0) / 60 to "min"
            }
            return "$value $unit${if (value == 1L || unit == "min") "" else "s"} left"
        }
    }
}
