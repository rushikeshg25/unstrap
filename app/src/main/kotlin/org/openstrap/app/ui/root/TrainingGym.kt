package org.openstrap.app.ui.root

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import org.openstrap.app.R
import org.openstrap.app.data.Days
import org.openstrap.app.data.Gym
import org.openstrap.app.data.Muscle
import org.openstrap.app.data.Routine
import org.openstrap.app.data.SportTypes
import org.openstrap.app.data.Strength
import org.openstrap.app.data.TrainingHistory
import org.openstrap.app.data.WorkoutPlan
import org.openstrap.app.data.catching
import org.openstrap.app.data.db.AppWorkoutSet
import org.openstrap.app.data.settings.UnitSetting
import org.openstrap.app.data.settings.UnitSystem
import org.openstrap.app.presentation.DayWords
import org.openstrap.app.presentation.RewardsCopy
import org.openstrap.app.ui.glow.ChipVariant
import org.openstrap.app.ui.glow.FactRow
import org.openstrap.app.ui.glow.HaloButton
import org.openstrap.app.ui.glow.HaloButtonVariant
import org.openstrap.app.ui.glow.HaloCard
import org.openstrap.app.ui.glow.HaloChip
import org.openstrap.app.ui.glow.PageField
import org.openstrap.app.ui.theme.Ink
import org.openstrap.app.ui.theme.SportColors
import org.openstrap.app.data.settings.Units as Weight

@Composable
internal fun Routines(hooks: PageHooks, sets: TrainingRows<AppWorkoutSet>, idle: Boolean, today: java.time.LocalDate) {
    val settings = hooks.container.settings
    val saved by settings.routines.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var order by rememberSaveable { mutableStateOf(intArrayOf()) }
    val names = listOf(R.string.training_push, R.string.training_pull, R.string.training_legs).map { stringResource(it) }
    val lifts = Strength.COMMON_LIFTS
    val routines = names.mapIndexed { i, title -> Routine(title, Gym.templates[i]) } + saved
    Choices {
        routines.forEach { routine ->
            HaloChip(routine.name, { order = routine.lifts.toIntArray(); name = routine.name })
        }
    }
    HaloCard {
        PageField(
            name, { name = it.lineSequence().first().take(Routine.NAME_LIMIT) }, null, placeholder = stringResource(R.string.training_name),
        )
        TrainingNote(stringResource(R.string.training_order))
        if (order.isNotEmpty()) TrainingTitle(order.joinToString(" → ") { lifts[it] })
        Choices {
            HaloChip(stringResource(R.string.training_undo), { order = order.dropLast(1).toIntArray() }, enabled = order.isNotEmpty())
            HaloChip(stringResource(R.string.training_clear), { order = intArrayOf(); name = "" })
        }
        Choices {
            lifts.forEachIndexed { index, lift ->
                HaloChip(lift, { order += index }, enabled = order.size < Routine.MAX_SETS)
            }
        }
        val routine = Routine(name.trim().ifEmpty { stringResource(R.string.training_gym) }, order.toList())
        val exists = saved.any { it.name.equals(name.trim(), ignoreCase = true) }
        Choices {
            HaloChip(
                stringResource(if (exists) R.string.training_replace else R.string.glow_save),
                { scope.launch { error = catching { settings.saveRoutine(routine.name, routine) }.isFailure } },
                enabled = name.isNotBlank() && order.isNotEmpty(),
            )
            if (exists) HaloChip(stringResource(R.string.training_remove), {
                scope.launch { error = catching { settings.saveRoutine(routine.name, null) }.isFailure }
            })
        }
        if (error) TrainingNote(stringResource(R.string.training_write_error))
        HaloButton(
            stringResource(R.string.training_start), {
                hooks.startTraining(
                    WorkoutPlan(
                        SportTypes.STRENGTH_TRAINING, rest = Strength.Rest.DEFAULT, setsTarget = order.size,
                        logSets = true, routine = routine,
                    ),
                )
            }, Modifier.fillMaxWidth(), variant = HaloButtonVariant.Primary, enabled = idle && order.isNotEmpty(),
        )
    }
    MuscleMap(sets, today)
}

private val muscles = listOf(
    R.string.training_chest, R.string.training_back, R.string.training_shoulders, R.string.training_arms,
    R.string.training_core, R.string.training_glutes, R.string.training_legs,
)

// This APK includes all three translations. We read old lift names in isolated contexts without switching the UI locale.
@android.annotation.SuppressLint("AppBundleLocaleChanges")
@Composable
private fun MuscleMap(sets: TrainingRows<AppWorkoutSet>, today: java.time.LocalDate) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val lookup = remember(context, configuration) {
        buildMap {
            for (language in listOf("en", "es", "zh-CN")) {
                val config = android.content.res.Configuration(configuration)
                config.setLocale(java.util.Locale.forLanguageTag(language))
                val localized = context.createConfigurationContext(config)
                Strength.LIFT_IDS.forEachIndexed { i, id -> put(localized.getString(id).lowercase(), Gym.groups[i]) }
            }
        }
    }
    val zone = java.time.ZoneId.systemDefault()
    val volumes = remember(sets, today, lookup) {
        Gym.volumes(sets.filter { Days.date(it.start, zone) in today.minusDays(6)..today }, lookup)
    }
    TrainingTitle(stringResource(R.string.training_muscles))
    TrainingNote(stringResource(R.string.training_volume_note))
    var picked by rememberSaveable { mutableStateOf<Muscle?>(null) }
    val counts = volumes.associate { it.muscle to it.sets }
    Canvas(Modifier.fillMaxWidth().height(230.dp)) {
        val factor = minOf(size.height / 220, size.width / 255)
        for (front in listOf(true, false)) {
            translate(size.width / 2 + (if (front) -BODY_OFFSET else BODY_OFFSET) * factor, 0f) {
                scale(factor, Offset.Zero) { body(front, counts, picked) }
            }
        }
    }
    if (volumes.isEmpty()) TrainingNote(stringResource(R.string.training_no_sets))
    Choices {
        volumes.forEach { row ->
            val label = row.muscle?.let { muscles[it.ordinal] } ?: R.string.training_other
            HaloChip(
                stringResource(label), { picked = row.muscle?.takeUnless { it == picked } },
                variant = ChipVariant.Choice, selected = row.muscle != null && picked == row.muscle,
            )
        }
    }
    volumes.filter { picked == null || it.muscle == picked }.forEach { row ->
        val kg = row.kg?.let { Weight.formatWeight(it, UnitSetting.system == UnitSystem.Imperial) }.orEmpty()
        val label = row.muscle?.let { muscles[it.ordinal] } ?: R.string.training_other
        FactRow(stringResource(label), pluralStringResource(R.plurals.training_volume, row.sets, row.sets, kg))
    }
}

private const val BODY_OFFSET = 64

// These are literal drawing coordinates on a 255 by 220 canvas, like the strap and medal artwork.
@Suppress("MagicNumber")
private fun DrawScope.body(front: Boolean, counts: Map<Muscle?, Int>, picked: Muscle?) {
    val base = Ink.Line
    fun tint(group: Muscle): Color {
        val n = counts[group] ?: 0
        val active = n > 0 && (picked == null || picked == group)
        return if (active) SportColors.strength.copy(alpha = (0.38f + n * 0.07f).coerceAtMost(1f)) else base
    }
    drawOval(base, Offset(-13f, 1f), Size(26f, 33f))
    drawLine(base, Offset(0f, 34f), Offset(0f, 42f), 14f)
    for (side in listOf(-1f, 1f)) {
        fun line(group: Muscle, x: Float, y: Float, x2: Float, y2: Float, width: Float) =
            drawLine(tint(group), Offset(side * x, y), Offset(side * x2, y2), width, StrokeCap.Round)
        line(Muscle.Arms, 36f, 60f, 41f, 84f, 14f)
        line(Muscle.Arms, 42f, 89f, 50f, 118f, 11f)
        line(Muscle.Shoulders, 18f, 45f, 31f, 51f, 17f)
        line(if (front) Muscle.Chest else Muscle.Back, 12f, 51f, 14f, 66f, 23f)
        line(if (front) Muscle.Core else Muscle.Back, 11f, 80f, 9f, 101f, 18f)
        line(Muscle.Legs, 14f, 118f, 17f, 161f, 21f)
        line(Muscle.Legs, 17f, 170f, 16f, 205f, 14f)
        if (!front) line(Muscle.Glutes, 11f, 111f, 14f, 123f, 22f)
    }
}

@Composable
internal fun Records(hooks: PageHooks, sets: TrainingRows<AppWorkoutSet>, history: TrainingHistory) {
    val rewards by hooks.rootVm.rewardsView.collectAsStateWithLifecycle()
    val records = remember(sets) { Gym.records(sets) }
    if (records.isEmpty() && rewards?.bests.isNullOrEmpty()) TrainingNote(stringResource(R.string.training_empty))
    rewards?.bests?.forEach { best ->
        FactRow(RewardsCopy.bestTitle(best.kind), RewardsCopy.bestValue(best.kind, best.value))
        TrainingNote(DayWords.dayMonthYear(Days.date(best.date, history.zone)))
    }
    if (records.isNotEmpty()) TrainingTitle(stringResource(R.string.training_lift_records))
    records.forEach { best ->
        val kg = Weight.formatWeight(best.weight, UnitSetting.system == UnitSystem.Imperial)
        FactRow(best.exercise, stringResource(R.string.training_reps, best.reps, kg))
        TrainingNote(DayWords.dayMonthYear(Days.date(best.date, history.zone)))
    }
}
