package org.openstrap.app.data

/** A change reported by the strap, or a workout boundary at the latest reported level. */
internal data class BatteryPoint(
    val at: Long, val level: Int, val charging: Boolean, val training: Boolean, val newLink: Boolean = false,
)

internal data class ChargeSession(val start: BatteryPoint, val last: BatteryPoint, val finished: Boolean)

internal data class BatteryHistory(val points: List<BatteryPoint> = emptyList()) {
    fun append(p: BatteryPoint): BatteryHistory {
        val previous = points.lastOrNull()
        return when {
            p.level !in 0..FULL || p.at !in 0..LAST_TIME -> this
            previous != null && p.at < previous.at -> BatteryHistory(listOf(p))
            previous?.copy(at = p.at, newLink = false) == p && !p.newLink -> this
            else -> BatteryHistory((points.dropWhile { it.at < p.at - WINDOW } + p).takeLast(LIMIT))
        }
    }

    /** A boundary with no continuous link cannot tell us how much the workout used. */
    fun trainingDrop(): Int = points.zipWithNext().sumOf { (a, b) ->
        if (a.training && continuous(a, b) && !a.charging) (a.level - b.level).coerceAtLeast(0) else 0
    }

    fun charges(): List<ChargeSession> = buildList {
        var start: BatteryPoint? = null
        var previous: BatteryPoint? = null
        for (p in points) {
            val last = previous
            val done = last != null && continuous(last, p)
            val ended = !done || !p.charging
            if (start != null && last != null && ended) {
                add(ChargeSession(start, if (done) p else last, done))
                start = null
            }
            if (start == null && p.charging) start = p
            previous = p
        }
        if (start != null && previous != null) add(ChargeSession(start, previous, false))
    }

    fun encode(): String = points.joinToString(";") { p ->
        listOf(p.at, p.level, p.charging, p.training, p.newLink).joinToString(",")
    }

    companion object {
        private const val LIMIT = 768
        private const val WINDOW = 30L * 24 * 3600
        private const val GAP = 8L * 3600
        private const val FULL = 100
        private const val LAST_TIME = 4102444800L // 2100-01-01
        private const val FIELDS = 5
        private const val TRAINING = 3
        private const val NEW_LINK = 4

        fun continuous(a: BatteryPoint, b: BatteryPoint) = !b.newLink && b.at - a.at in 0..GAP

        fun decode(s: String): BatteryHistory {
            val records = s.split(';').takeLast(LIMIT).mapNotNull { line ->
                val parts = line.split(',')
                if (parts.size != FIELDS) return@mapNotNull null
                val (time, percent, charging) = parts
                BatteryPoint(
                    time.toLongOrNull()?.takeIf { it in 0..LAST_TIME } ?: return@mapNotNull null,
                    percent.toIntOrNull()?.takeIf { it in 0..FULL } ?: return@mapNotNull null,
                    charging.toBooleanStrictOrNull() ?: return@mapNotNull null,
                    parts[TRAINING].toBooleanStrictOrNull() ?: return@mapNotNull null,
                    parts[NEW_LINK].toBooleanStrictOrNull() ?: return@mapNotNull null,
                )
            }
            return BatteryHistory(records)
        }
    }
}
