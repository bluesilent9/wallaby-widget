package com.guberdev.codexusage

internal enum class RingMode { EMPTY, RESERVE, USED, COUNTDOWN, BANKED }

internal data class ReserveDisplay(
    val text: String,
    val percent: Int,
    val mode: RingMode,
    val description: String,
    val repaintAtMillis: Long? = null,
) {
    companion object {
        private const val DAY = 86_400_000L
        private const val WEEK_SECONDS = 604_800L

        fun from(snapshot: UsageSnapshot?, nowMillis: Long): ReserveDisplay {
            val weekly = snapshot?.let {
                listOfNotNull(it.primary, it.secondary).firstOrNull { w -> w.windowSeconds == WEEK_SECONDS }
                    ?: it.secondary?.takeIf { w -> w.windowSeconds == null }
            } ?: return empty(if (snapshot == null) "Tap to open Codex Pace" else "Weekly usage unavailable")
            val used = 100 - weekly.remainingPercent.coerceIn(0, 100)
            // A banked reset is only displayed; the widget never redeems it.
            val banked = snapshot.availableResetCount
            if (banked != null && banked > 0) return ReserveDisplay(
                "+$banked", used, RingMode.BANKED,
                "$banked banked Codex reset${if (banked == 1) "" else "s"}. Weekly usage: $used% used.",
            )
            val resetMillis = weekly.resetAtEpochSeconds?.takeIf { it in 1..Long.MAX_VALUE / 1_000L }
                ?.times(1_000L) ?: return empty("Reset time unavailable")
            val left = resetMillis - nowMillis
            if (left <= 0) return empty("Waiting for refreshed weekly usage")
            if (left < DAY) {
                return if (used < 100) usage(used, "", resetMillis) else countdown(left, nowMillis)
            }
            val pace = PaceDisplay.from(snapshot, nowMillis)
            val expected = pace.expected ?: return empty("Weekly reserve unavailable", resetMillis - DAY + 1)
            val reserve = expected - used
            val label = if (reserve > 0) "+${reserve}%" else "${reserve}%"
            return ReserveDisplay(label, reserve, RingMode.RESERVE,
                when {
                    reserve > 0 -> "$reserve percentage points ahead of pace"
                    reserve < 0 -> "${-reserve} percentage points behind pace"
                    else -> "On pace"
                }, resetMillis - DAY + 1)
        }

        private fun usage(used: Int, note: String, next: Long? = null) =
            ReserveDisplay("$used%", used, RingMode.USED, "Weekly usage: $used% used. $note".trim(), next)

        private fun empty(reason: String, next: Long? = null) = ReserveDisplay("—", 0, RingMode.EMPTY, reason, next)

        private fun countdown(left: Long, now: Long): ReserveDisplay {
            val (unit, suffix, name) = when {
                left >= 3_600_000 -> Triple(3_600_000L, "h", "hour")
                left >= 60_000 -> Triple(60_000L, "m", "minute")
                else -> Triple(1_000L, "s", "second")
            }
            val value = (left + unit - 1) / unit
            val next = (left - (value - 1) * unit).let { remainingInUnit ->
                if (unit > 1_000 && value == 1L) minOf(remainingInUnit, 1L) else remainingInUnit
            }
            return ReserveDisplay("$value$suffix", 100, RingMode.COUNTDOWN,
                "Weekly reset in $value $name${if (value == 1L) "" else "s"}", now + next)
        }
    }
}

