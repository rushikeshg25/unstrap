package org.openstrap.app.data

import org.openstrap.app.data.db.AppWorkoutSet

/** One ordered entry per set. Indices use Strength.COMMON_LIFTS in its original order in every language. */
data class Routine(val name: String, val lifts: List<Int>, val rules: List<SetPlan> = emptyList()) {
    fun plan(index: Int) = rules.getOrNull(index) ?: SetPlan()
    fun lift(index: Int): String? = lifts.getOrNull(index)?.let { Strength.COMMON_LIFTS.getOrNull(it) }

    fun encode() = name + "|" + lifts.indices.joinToString(",") { plan(it).encode(lifts[it]) }

    companion object {
        const val MAX_SETS = 40
        const val NAME_LIMIT = 36
        fun parse(text: String): Routine? {
            val name = text.substringBeforeLast('|').trim()
            val parts = text.substringAfterLast('|', "").split(',')
            val lifts = parts.mapNotNull { it.substringBefore(':').toIntOrNull()?.takeIf { id -> id in Gym.groups.indices } }
            val rules = parts.mapNotNull(SetPlan::decode)
            val complete = lifts.size == parts.size && rules.size == lifts.size
            return if (name.length in 1..NAME_LIMIT && complete && lifts.size in 1..MAX_SETS) {
                Routine(name, lifts, rules.takeUnless { all -> all.all { it == SetPlan() } }.orEmpty())
            } else null
        }
    }
}

enum class Muscle { Chest, Back, Shoulders, Arms, Core, Glutes, Legs }

object Gym {
    val groups = listOf(
        Muscle.Chest, Muscle.Legs, Muscle.Back, Muscle.Shoulders, Muscle.Back, Muscle.Back, Muscle.Back,
        Muscle.Legs, Muscle.Glutes, Muscle.Legs, Muscle.Legs, Muscle.Arms, Muscle.Arms, Muscle.Chest, Muscle.Chest, Muscle.Core,
        Muscle.Chest, Muscle.Legs, Muscle.Back, Muscle.Shoulders, Muscle.Arms, Muscle.Core, Muscle.Glutes, Muscle.Legs,
        Muscle.Back, Muscle.Legs, Muscle.Shoulders, Muscle.Arms,
    )
    val templates = listOf(listOf(0, 0, 3, 3, 12, 12), listOf(4, 4, 5, 5, 11, 11), listOf(1, 1, 7, 7, 10, 10))

    data class Volume(val muscle: Muscle?, val sets: Int, val kg: Float?)
    data class Record(val exercise: String, val weight: Float, val reps: Int, val date: Long)

    fun volumes(sets: List<AppWorkoutSet>, lookup: Map<String, Muscle>): List<Volume> =
        sets.filter { it.end != null }.groupBy { lookup[it.exercise?.lowercase()] }
            .map { (muscle, rows) -> Volume(muscle, rows.size, Strength.kgLifted(rows)) }
            .sortedByDescending { it.sets }

    fun records(sets: List<AppWorkoutSet>): List<Record> =
        sets.mapNotNull { row ->
            val exercise = row.exercise?.trim()?.takeIf { it.isNotEmpty() }
            if (row.end == null || exercise == null || (row.reps ?: 0) <= 0) null
            else Record(exercise, row.weightKg ?: 0f, requireNotNull(row.reps), row.start)
        }.groupBy { it.exercise.lowercase() }.values
            .map { rows -> rows.maxWith(compareBy<Record> { it.weight }.thenBy { it.reps }) }
            .sortedByDescending { it.date }
}
