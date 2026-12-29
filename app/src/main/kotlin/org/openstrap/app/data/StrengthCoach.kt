package org.openstrap.app.data

import org.openstrap.app.data.db.AppWorkoutSet
import org.openstrap.app.data.db.DayTagRow

/** Descriptive training volume only. Secondary muscle credit is half a set. */
internal object StrengthCoach {
    enum class Advice { Increase, Repeat, AddRep, Plateau, Ease }
    enum class Load { Light, Recent, High, Sore }
    data class Volume(val weekly: Double, val recent: Double, val kg: Double, val load: Load)
    data class Progress(val advice: Advice, val kg: Float, val records: Map<IntRange, Float>)

    private val bands = listOf(1..3, 4..6, 7..10, 11..15, 16..100)
    private const val HALF = 0.5
    private const val NEAR_LIMIT = 1.25
    private const val HIGH = 6.0
    private const val REPEATS = 3
    private const val TARGET = 12
    private const val MIN_REPS = 8
    private const val RECENT = 2
    private const val WEEK = 7

    /** Keep the indices in Strength.LIFT_IDS order. */
    val secondary = listOf(
        Muscle.Arms, Muscle.Glutes, Muscle.Legs, Muscle.Arms, Muscle.Arms, Muscle.Arms, Muscle.Arms, Muscle.Glutes,
        Muscle.Legs, Muscle.Glutes, Muscle.Glutes, null, null, Muscle.Arms, Muscle.Arms, null,
        Muscle.Arms, Muscle.Glutes, Muscle.Arms, null, null, null, Muscle.Legs, null,
        Muscle.Arms, Muscle.Glutes, Muscle.Back, null,
    )

    private fun contribution(id: Int?, muscle: Muscle, age: Long) = when {
        id == null || age !in 0 until WEEK -> 0.0
        Gym.groups[id] == muscle -> 1.0
        secondary[id] == muscle -> HALF
        else -> 0.0
    }

    fun volume(
        muscle: Muscle, history: TrainingHistory, rows: List<AppWorkoutSet>, tags: List<DayTagRow>, library: Map<String, Int>,
    ): Volume {
        var week = 0.0
        var recent = 0.0
        var kg = 0.0
        for (row in rows) {
            val age = history.today.toEpochDay() - Days.date(row.start, history.zone).toEpochDay()
            val id = library[row.exercise?.trim()?.lowercase()]
            val share = contribution(id, muscle, age)
            if (share == 0.0 || row.end == null) continue
            val kind = SetPlan.kind(row, tags)
            if (kind != SetKind.Warm) {
                week += share
                kg += share * (row.weightKg ?: 0f) * (row.reps ?: 0)
                val hard = kind == SetKind.Failure || LiftProgress.reserve(row, tags) == 0
                if (age < RECENT) recent += share * if (hard) NEAR_LIMIT else 1.0
            }
        }
        val sore = tags.any { it.day == history.today && it.tag == "local.sore.${muscle.name}=1" }
        val load = when {
            sore -> Load.Sore
            recent >= HIGH -> Load.High
            recent > 0 -> Load.Recent
            else -> Load.Light
        }
        return Volume(week, recent, kg, load)
    }

    /** Compare the best reps at the same working weight over consecutive sessions. */
    fun progress(rows: List<AppWorkoutSet>, tags: List<DayTagRow>): Progress? {
        val work = rows.filter { it.end != null && (it.reps ?: 0) > 0 && (it.weightKg ?: 0f) > 0 }
            .filter { SetPlan.kind(it, tags) !in setOf(SetKind.Warm, SetKind.Drop) }.sortedByDescending { it.start }
        val sessions = work.groupBy { it.workoutStart }.values
        val latest = sessions.firstOrNull() ?: return null
        val kg = latest.maxOf { requireNotNull(it.weightKg) }
        val top = latest.filter { it.weightKg == kg }
        val bests = sessions.take(REPEATS).map { session ->
            session.filter { it.weightKg == kg }.maxOfOrNull { requireNotNull(it.reps) }
        }
        val flat = bests.size == REPEATS && bests.distinct().size == 1
        val failure = top.any { SetPlan.kind(it, tags) == SetKind.Failure || LiftProgress.reserve(it, tags) == 0 }
        val advice = when {
            flat && (bests.first() ?: 0) < MIN_REPS -> Advice.Ease
            failure -> Advice.Repeat
            top.size >= 2 && top.all { requireNotNull(it.reps) >= TARGET } -> Advice.Increase
            flat -> Advice.Plateau
            else -> Advice.AddRep
        }
        val records = bands.mapNotNull { band ->
            work.filter { (it.reps ?: 0) in band }.maxOfOrNull { requireNotNull(it.weightKg) }?.let { band to it }
        }.toMap()
        return Progress(advice, kg, records)
    }

    private val plates = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25)
    private val steps = listOf(0.4, 0.6, 0.8)
    private const val PAIR = 2.5
    private const val EPSILON = 0.00001

    fun perSide(total: Double, bar: Double): List<Double>? {
        if (total !in bar..Strength.KG_MAX.toDouble() || bar <= 0 || !bar.isFinite()) return null
        var left = (total - bar) / 2
        val result = mutableListOf<Double>()
        for (plate in plates) while (left >= plate) {
            result.add(plate)
            left -= plate
        }
        return result.takeIf { left < EPSILON }
    }

    fun warmup(total: Double, bar: Double) = steps.map { bar + kotlin.math.floor(((total * it - bar) / PAIR).coerceAtLeast(0.0)) * PAIR }
        .distinct().filter { it < total }
}
