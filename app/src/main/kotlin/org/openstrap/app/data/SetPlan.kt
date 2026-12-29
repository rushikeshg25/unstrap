package org.openstrap.app.data

import java.time.ZoneId
import org.openstrap.app.R
import org.openstrap.app.data.db.AppWorkoutSet
import org.openstrap.app.data.db.DayTagRow
import org.openstrap.app.i18n.Strings

enum class SetKind(val label: Int) {
    Work(R.string.kind_work), Warm(R.string.kind_warm), Super(R.string.kind_super),
    Drop(R.string.kind_drop), Failure(R.string.kind_failure),
}

data class SetPlan(val kind: SetKind = SetKind.Work, val seconds: Long = Strength.Rest.DEFAULT.seconds) {
    fun rest() = if (kind == SetKind.Super || kind == SetKind.Drop) 0L else seconds
    fun encode(id: Int) = if (this == SetPlan()) id.toString() else "$id:${kind.name}:$seconds"

    companion object {
        private const val FIELDS = 3
        fun decode(text: String): SetPlan? {
            val fields = text.split(':')
            if (fields.size == 1) return SetPlan()
            val kind = SetKind.entries.find { it.name == fields.getOrNull(1) }
            val seconds = fields.last().toLongOrNull()?.takeIf { it in Strength.Rest.RANGE_S }
            return if (fields.size == FIELDS && kind != null && seconds != null) SetPlan(kind, seconds) else null
        }

        fun key(row: AppWorkoutSet) = "setkind.${row.workoutStart}.${row.index}.${row.start}"
        fun kind(row: AppWorkoutSet, tags: List<DayTagRow>) = tags.entry(key(row))?.let { value ->
            SetKind.entries.find { it.name == value }
        } ?: SetKind.Work
    }
}

internal fun Routine.display(index: Int, exercise: String?, strings: Strings): String? {
    val kind = plan(index).kind
    return if (kind == SetKind.Work || exercise == null) exercise else exercise + " · " + strings.get(kind.label)
}

internal fun Routine.kinds(sets: List<AppWorkoutSet>, end: Long): List<DayTagRow> =
    sets.mapNotNull { row ->
        val kind = plan(row.index).kind
        if (kind == SetKind.Work || (row.end ?: Long.MAX_VALUE) > end) null else {
            DayTagRow(Days.date(row.start, java.time.ZoneId.systemDefault()), "local.${SetPlan.key(row)}=${kind.name}")
        }
    }
