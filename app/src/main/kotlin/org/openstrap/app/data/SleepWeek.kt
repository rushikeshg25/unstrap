package org.openstrap.app.data

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs

data class SleepWeek(val weekday: Int = DEFAULT_WAKE, val weekend: Int = DEFAULT_WAKE, val latency: Int = 0) {
    fun wake(day: LocalDate): LocalTime {
        val minutes = if (day.dayOfWeek.value >= SATURDAY) weekend else weekday
        return LocalTime.MIDNIGHT.plusMinutes(minutes.toLong())
    }

    /** Resolve the actual morning first. Subtract elapsed minutes so DST does not steal an hour. */
    fun bed(day: LocalDate, zone: ZoneId, need: Int, debt: Int, busy: Boolean): Instant {
        val target = wake(day)
        val onset = DailyCoach.bedtime(target, need, debt, busy)
        val window = Math.floorMod(Duration.between(onset, target).toMinutes(), DAY_MINUTES.toLong())
        return day.atTime(target).atZone(zone).minusMinutes(window + latency).toInstant()
    }

    fun consistency(history: TrainingHistory): Pair<Int, Int> {
        val nights = history.nights.filterKeys { it in history.today.minusDays(6)..history.today }
        val close = nights.count { (day, night) ->
            val actual = Instant.ofEpochSecond(night.end).atZone(history.zone).toLocalTime()
            val delta = abs(Duration.between(wake(day), actual).seconds)
            minOf(delta, DAY_SECONDS - delta) <= WINDOW_SECONDS
        }
        return close to nights.size
    }

    fun encode() = "$weekday,$weekend,$latency"

    companion object {
        const val DEFAULT_WAKE = 420
        const val NAP_DEBT = 60
        private const val SATURDAY = 6
        private const val DAY_MINUTES = 1440
        private const val DAY_SECONDS = 86400L
        private const val WINDOW_SECONDS = 1800L
        private const val MAX_LATENCY = 60
        val latencyChoices = listOf(0, 10, 15, 20, 30)

        fun parse(raw: String?): SleepWeek {
            val parts = raw.orEmpty().split(',').map { it.toIntOrNull() }
            val week = parts.getOrNull(0)?.takeIf { it in 0 until DAY_MINUTES } ?: DEFAULT_WAKE
            val off = parts.getOrNull(1)?.takeIf { it in 0 until DAY_MINUTES } ?: DEFAULT_WAKE
            return SleepWeek(week, off, parts.getOrNull(2)?.takeIf { it in 0..MAX_LATENCY } ?: 0)
        }
    }
}
