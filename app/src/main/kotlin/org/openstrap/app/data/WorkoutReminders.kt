package org.openstrap.app.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class WorkoutReminders(val drink: Int = 0, val fuel: Int = 0) {
    val enabled get() = drink > 0 || fuel > 0
    fun encode() = "$drink,$fuel"

    companion object {
        val choices = listOf(0, 15, 20, 30, 45, 60)

        fun parse(text: String?): WorkoutReminders {
            val fields = text.orEmpty().split(',')
            fun read(index: Int) = fields.getOrNull(index)?.toIntOrNull()?.takeIf { it in choices } ?: 0
            return WorkoutReminders(read(0), read(1))
        }
    }
}

/** Active seconds from the existing recorder. Restores start at the current bucket and never replay old cues. */
class ReminderClock(private val intervals: WorkoutReminders, initial: Long) {
    enum class Cue { Drink, Fuel, Both }

    private var previous = initial
    private var until = 0L
    private val current = MutableStateFlow<Cue?>(null)
    val notice = current.asStateFlow()

    fun advance(active: Long): Boolean {
        fun crossed(minutes: Int): Boolean {
            val period = minutes * SECONDS
            return period > 0 && active / period > previous / period
        }
        val water = crossed(intervals.drink)
        val food = crossed(intervals.fuel)
        previous = maxOf(previous, active)
        if (water || food) {
            current.value = when {
                water && food -> Cue.Both
                water -> Cue.Drink
                else -> Cue.Fuel
            }
            until = active + SHOW_SECONDS
        } else if (active >= until) current.value = null
        return water || food
    }

    private companion object {
        const val SECONDS = 60L
        const val SHOW_SECONDS = 30L
    }
}
