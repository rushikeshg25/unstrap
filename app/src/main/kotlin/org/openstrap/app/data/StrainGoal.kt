package org.openstrap.app.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

/** Advisory load budget, in TRIMP until the very last step. Never feed it back into Recovery. */
data class StrainGoal(
    val start: Float,
    val low: Float,
    val high: Float,
    val rest: Float,
    val maximum: Float,
    val female: Boolean,
    val sound: Boolean,
) {
    fun forecast(minutes: Int, zone: Int): Float {
        val midpoint = (ZONE_ONE + (zone - 1) * ZONE_WIDTH) * maximum
        return Recovery.strain(start + minutes * minute(midpoint.roundToInt()))
    }

    fun minute(bpm: Int) = Recovery.trimpMinute(Recovery.hrr(bpm, rest, maximum), female)

    companion object {
        private const val ZONE_ONE = 0.55f
        private const val ZONE_WIDTH = 0.10f
        private const val LOWER = 0.85f
        private const val UPPER = 1.15f
        private const val LIGHT_DAY = 0.65f

        fun plan(result: RecoveryResult, reason: DailyCoach.Reason, female: Boolean, sound: Boolean): StrainGoal? {
            val factor = when (reason) {
                DailyCoach.Reason.Learning, DailyCoach.Reason.Rest -> return null
                DailyCoach.Reason.Easy, DailyCoach.Reason.Load -> LIGHT_DAY
                DailyCoach.Reason.Usual -> 1f
            }
            return result.chronicLoad?.takeIf { it > 0 && result.maxHr > result.restingHr }?.let {
                val target = factor * it
                StrainGoal(result.load, target * LOWER, target * UPPER, result.restingHr, result.maxHr, female, sound)
            }
        }
    }
}

/** One recording only. Integrate exactly the seconds credited to the live zones, excluding pauses and long gaps. */
class StrainProgress(val goal: StrainGoal) {
    private var load = goal.start
    private val estimate = MutableStateFlow(Recovery.strain(load))
    val current = estimate.asStateFlow()

    fun add(bpm: Int, seconds: Int): Boolean {
        val previous = load
        load += goal.minute(bpm) * seconds.coerceAtLeast(0) / SECONDS
        estimate.value = Recovery.strain(load)
        return goal.sound && previous < goal.low && load >= goal.low
    }

    private companion object {
        const val SECONDS = 60f
    }
}
