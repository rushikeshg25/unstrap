package org.openstrap.app.ui.root

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import org.openstrap.app.R
import org.openstrap.app.data.Routine
import org.openstrap.app.data.SetKind
import org.openstrap.app.data.SetPlan
import org.openstrap.app.data.Strength
import org.openstrap.app.ui.glow.ChipVariant
import org.openstrap.app.ui.glow.HaloChip

/** A draft lives in saveable strings so rotation preserves all per-set choices. */
@Composable
internal fun SetBuilder(encoded: String, update: (String) -> Unit) {
    val entries = encoded.split(',').filter { it.isNotBlank() }
    val lifts = Strength.COMMON_LIFTS
    var chosen by rememberSaveable { mutableIntStateOf(0) }
    val index = chosen.coerceIn(0, entries.lastIndex.coerceAtLeast(0))
    fun change(rows: List<String>) = update(rows.joinToString(","))
    Choices {
        entries.forEachIndexed { i, row ->
            val name = lifts[row.substringBefore(':').toInt()]
            HaloChip("${i + 1} · $name", { chosen = i }, variant = ChipVariant.Choice, selected = i == index)
        }
    }
    if (entries.isNotEmpty()) {
        val row = entries[index]
        val id = row.substringBefore(':').toInt()
        val rule = requireNotNull(SetPlan.decode(row))
        Choices {
            HaloChip(stringResource(R.string.set_up), {
                change(entries.toMutableList().apply { add(index - 1, removeAt(index)) })
                chosen = index - 1
            }, enabled = index > 0)
            HaloChip(stringResource(R.string.set_repeat), {
                change(entries.toMutableList().apply { add(index, row) })
                chosen = index + 1
            }, enabled = entries.size < Routine.MAX_SETS)
            HaloChip(stringResource(R.string.training_remove), { change(entries.filterIndexed { i, _ -> i != index }) })
        }
        SetRules(rule) { plan -> change(entries.toMutableList().apply { set(index, plan.encode(id)) }) }
    }
    TrainingNote(stringResource(R.string.set_add))
    Choices {
        lifts.forEachIndexed { id, label ->
            HaloChip(label, {
                change(entries + id.toString())
                chosen = entries.size
            }, enabled = entries.size < Routine.MAX_SETS)
        }
    }
}

@Composable
private fun SetRules(rule: SetPlan, edit: (SetPlan) -> Unit) {
    Choices {
        SetKind.entries.forEach { kind ->
            HaloChip(stringResource(kind.label), { edit(rule.copy(kind = kind)) },
                variant = ChipVariant.Choice, selected = rule.kind == kind)
        }
    }
    if (rule.rest() == 0L) TrainingNote(stringResource(R.string.set_no_rest))
    else {
        TrainingNote(stringResource(R.string.set_rest))
        Choices {
            Strength.Rest.TIMES.forEach { duration ->
                HaloChip(duration.toString(), { edit(rule.copy(seconds = duration)) },
                    variant = ChipVariant.Choice, selected = rule.seconds == duration)
            }
        }
    }
}
