package org.openstrap.app.data

import kotlin.math.abs
import kotlin.math.roundToInt

internal data class RunOptions(
    val km: Int, val seconds: Int, val finishFast: Boolean, val alerts: Boolean, val pauseAfter: Int, val audio: Boolean,
) {
    /** Symmetric 4% ramp preserves the requested total time. */
    fun target(index: Int): Int {
        val shift = if (finishFast && km > 1) CHANGE * (1 - 2.0 * index.coerceIn(0, km - 1) / (km - 1)) else 0.0
        return (seconds * (1 + shift)).roundToInt()
    }

    companion object {
        private const val CHANGE = 0.04
        val distances = 1..100
        val range = 120..1200
        val pauses = listOf(0, 12, 20, 30)
    }
}

/** A real speed observation can trigger a stop. Missing GPS never does. */
internal class RunGuide(val plan: RunOptions) {
    private var stopped: Long? = null
    private var seen = 0L
    private var sample = 0f
    private var at = 0L
    private var lastAlert = 0L
    private var announced = 0
    private var origin: Pair<Long, Int>? = null
    @Volatile var automatic = false
        private set

    @Synchronized
    fun stationary(fix: Route.Point): Boolean {
        val valid = fix.accuracy in 0f..Route.SETTLED_ACCURACY_M && (fix.speed ?: Float.MAX_VALUE) in 0f..STILL
        if (fix.t - seen !in 1..MAX_GAP || !valid) stopped = null
        seen = fix.t
        if (valid && stopped == null) stopped = seen
        return plan.pauseAfter > 0 && seen - (stopped ?: seen) >= plan.pauseAfter
    }

    @Synchronized
    fun transition(auto: Boolean) {
        automatic = auto
        origin = null
        stopped = null
        at = 0
    }

    @Synchronized
    fun moving(t: Long, total: Int): Boolean {
        val base = origin
        if (base == null || t - base.first !in 0..RESUME_WINDOW || total < base.second) origin = t to total
        return automatic && total - (origin?.second ?: total) in MIN_STEPS..MAX_STEPS
    }

    data class Cue(val slow: Boolean?, val km: Int?)

    @Synchronized
    fun check(t: Long, metres: Float): Cue {
        val whole = (metres / KM).toInt()
        val say = whole.takeIf { plan.audio && it > announced }
        announced = maxOf(announced, whole)
        val seconds = t - at
        val delta = metres - sample
        val eligible = at != 0L && seconds in WINDOW..MAX_WINDOW && delta >= MIN_MOVEMENT
        val target = plan.target(whole)
        val pace = if (eligible) seconds * KM / delta else 0f
        val alert = plan.alerts && eligible && whole < plan.km && t - lastAlert >= COOLDOWN
        val slow = if (alert && abs(pace - target) > target * BAND) pace > target else null
        if (slow != null) lastAlert = t
        if (at == 0L || seconds >= WINDOW) {
            sample = metres
            at = t
        }
        return Cue(slow, say)
    }

    private companion object {
        const val KM = 1000f
        const val BAND = 0.08
        const val STILL = 0.4f
        const val MAX_GAP = 5L
        const val WINDOW = 30L
        const val MAX_WINDOW = 50L
        const val MIN_MOVEMENT = 20
        const val COOLDOWN = 60L
        const val RESUME_WINDOW = 12L
        const val MIN_STEPS = 6
        const val MAX_STEPS = 50
    }
}
