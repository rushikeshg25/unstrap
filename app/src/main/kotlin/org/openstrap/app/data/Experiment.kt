package org.openstrap.app.data

import androidx.room.withTransaction
import org.openstrap.app.data.db.DayTagRow
import org.openstrap.app.data.db.OpenStrapDatabase
import java.time.LocalDate
import kotlin.math.roundToInt

/** Update only our own field, including conflicting rows restored from different backups. */
internal suspend fun OpenStrapDatabase.writeEntry(day: LocalDate, key: String, value: String?) = withTransaction {
    val prefix = "local.$key="
    val dao = healthDao()
    dao.dayTagsOnce(day, day).filter { it.tag.startsWith(prefix) }.forEach { dao.deleteDayTag(day, it.tag) }
    if (value != null) dao.insertDayTags(listOf(DayTagRow(day, prefix + value)))
}

internal fun List<DayTagRow>.entry(key: String): String? {
    val prefix = "local.$key="
    return singleOrNull { it.tag.startsWith(prefix) }?.tag?.removePrefix(prefix)
}

internal data class Contrast(val yes: Int, val no: Int, val delta: Int?)

internal data class Experiment(val start: LocalDate, val name: String) {
    val end: LocalDate = start.plusDays(13)
    val key = "trial.${start.toEpochDay()}.$name"
    fun answer(rows: List<DayTagRow>) = rows.entry(key)?.toBooleanStrictOrNull()

    /** Compare only within rest or training days. Missing outcomes never become zero. */
    fun compare(
        rows: List<DayTagRow>, training: Set<LocalDate>, outcomes: Map<LocalDate, Number?>,
    ): Contrast {
        val samples = rows.filter { it.day in start..end }.groupBy { it.day }.mapNotNull { (day, tags) ->
            val response = answer(tags) ?: return@mapNotNull null
            val value = outcomes[day.plusDays(1)]?.toDouble() ?: return@mapNotNull null
            Triple(day in training, response, value)
        }
        val groups = samples.groupBy { it.first }.values.map { group -> group.partition { it.second } }
        val count = groups.sumOf { (yes, no) -> minOf(yes.size, no.size) }
        val delta = if (count < MIN_MATCHES) null else groups.sumOf { (yes, no) ->
            if (yes.isEmpty() || no.isEmpty()) 0.0
            else (yes.map { it.third }.average() - no.map { it.third }.average()) * minOf(yes.size, no.size)
        } / count
        return Contrast(samples.count { it.second }, samples.count { !it.second }, delta?.roundToInt())
    }

    companion object {
        const val LIMIT = 32
        const val MIN_MATCHES = 5
        const val MARKER = "local.experiment="
        fun valid(name: String) = name.length in 1..LIMIT && name.isNotBlank() && name.none { it.isISOControl() || it == '=' }

        fun trials(rows: List<DayTagRow>) = rows.mapNotNull { row ->
            if (!row.tag.startsWith(MARKER)) null
            else row.tag.removePrefix(MARKER).takeIf(::valid)?.let { Experiment(row.day, it) }
        }.sortedByDescending { it.start }
    }
}
