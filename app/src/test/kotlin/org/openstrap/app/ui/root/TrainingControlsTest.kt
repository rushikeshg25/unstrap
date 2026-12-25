package org.openstrap.app.ui.root

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.openstrap.app.data.Habit
import org.openstrap.app.data.RaceTrack
import org.openstrap.app.data.Route
import org.openstrap.app.data.SportTypes
import org.openstrap.app.data.TrainingHistory
import org.openstrap.app.data.WorkoutPlan
import org.openstrap.app.data.db.AppWorkout
import org.openstrap.app.testing.ComposeRules
import org.openstrap.app.ui.glow.HaloPageColumn
import org.openstrap.app.ui.theme.OpenStrapTheme
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.coroutines.EmptyCoroutineContext

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rUS")
class TrainingControlsTest {
    @get:Rule val rules = ComposeRules()
    private val compose get() = rules.compose

    @Test fun morningJournalEditsYesterdayAndCanMoveToToday() {
        val today = LocalDate.of(2026, 12, 22)
        val history = TrainingHistory(today, emptyMap(), emptyMap(), emptyList(), ZoneOffset.UTC)
        val answers = mutableListOf<Triple<LocalDate, Habit, Boolean?>>()
        compose.setContent {
            OpenStrapTheme {
                HaloPageColumn(PaddingValues()) {
                    JournalContent(history, TrainingRows(emptyList()), false) { day, habit, value -> answers.add(Triple(day, habit, value)) }
                }
            }
        }
        compose.onAllNodesWithText("Yes")[0].performClick()
        compose.onNodeWithText("Later").performClick()
        compose.onAllNodesWithText("No")[0].performClick()
        compose.onAllNodesWithText("Skip")[0].performClick()
        assertEquals(Triple(today.minusDays(1), Habit.Caffeine, true), answers[0])
        assertEquals(Triple(today, Habit.Caffeine, false), answers[1])
        assertEquals(Triple(today, Habit.Caffeine, null), answers[2])
    }

    @Test fun racingTheSelectedEffortRequestsGpsAndKeepsNewRoutePrivate() {
        val points = (0L..150L).map { t -> Route.Point(100 + t, 18.0, 73.0 + t * 0.00004, 3f, 4f) }
        val w = AppWorkout(100, 250, SportTypes.OUTDOOR_RUN, useGps = true, keepRoute = true)
        val course = requireNotNull(RaceTrack.from(w, points))
        var plan: WorkoutPlan? = null
        compose.setContent {
            OpenStrapTheme {
                HaloPageColumn(PaddingValues()) {
                    Courses(TrainingRows(listOf(course)), true, { plan = it }, EmptyCoroutineContext)
                }
            }
        }
        compose.onNodeWithText("Race this effort").performScrollTo().performClick()
        val result = requireNotNull(plan)
        assertEquals(w.start, result.raceStart)
        assertTrue(result.useGps)
        assertFalse(result.keepRoute)
    }
}
