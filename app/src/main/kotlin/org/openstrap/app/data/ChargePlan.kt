package org.openstrap.app.data

import java.time.LocalTime
import java.time.ZonedDateTime

/** A daily local bedtime and one planned workout at a precise instant, both opt-in. */
internal data class ChargePlan(
    val bedtime: Int? = null, val workout: Long? = null, val checkedBed: Long? = null,
) {
    data class Check(val target: Long, val sleep: Boolean) {
        val due: Long get() = target - HOUR

        fun lowBattery(history: BatteryHistory, now: Long): Boolean {
            val last = ChargeForecast.latestReading(history, now)?.takeIf { now in due until target } ?: return false
            val forecast = ChargeForecast.estimate(history, now)
            val protectedUntil = target + if (sleep) NIGHT else SESSION
            return last.level <= ChargeForecast.RESERVE || (forecast != null && forecast.reserveAt <= protectedUntil)
        }
    }

    fun next(now: ZonedDateTime): Check? {
        val bed = bedtime?.let {
            val target = upcoming(it, now)
            val date = if (target.toEpochSecond() == checkedBed) target.plusDays(1) else target
            Check(date.toEpochSecond(), true)
        }
        val session = workout?.takeIf { it > now.toEpochSecond() }?.let { Check(it, false) }
        return listOfNotNull(bed, session).minByOrNull { it.target }
    }

    fun checked(check: Check) = if (check.sleep) copy(checkedBed = check.target) else copy(workout = null)

    fun encode() = listOf(bedtime, workout, checkedBed).joinToString(",")

    companion object {
        private const val LAST_TARGET = 4102444800L // 2100-01-01
        private const val HOUR = 3600L
        private const val SESSION = 2 * HOUR
        private const val NIGHT = 8 * HOUR
        private const val MINUTES = 1440
        private const val MINUTE = 60L

        fun upcoming(minutes: Int, now: ZonedDateTime): ZonedDateTime {
            val time = LocalTime.ofSecondOfDay(minutes * MINUTE)
            val today = now.toLocalDate().atTime(time).atZone(now.zone)
            return if (today.isAfter(now)) today else now.toLocalDate().plusDays(1).atTime(time).atZone(now.zone)
        }

        fun decode(value: String?): ChargePlan {
            val parts = value.orEmpty().split(',')
            val bed = parts.first().toIntOrNull()?.takeIf { it in 0 until MINUTES }
            val session = parts.getOrNull(1)?.toLongOrNull()?.takeIf { it in 1..LAST_TARGET }
            return ChargePlan(bed, session, parts.getOrNull(2)?.toLongOrNull())
        }
    }
}
