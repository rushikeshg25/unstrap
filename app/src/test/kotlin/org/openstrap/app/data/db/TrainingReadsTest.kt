package org.openstrap.app.data.db

import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.openstrap.app.testing.inMemoryDb
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TrainingReadsTest {
    private val db = inMemoryDb()
    private val dao = db.healthDao()

    @After fun close() = db.close()

    @Test fun recentRoutesFilterBeforeLimiting() = runTest {
        val kept = (1L..105L).map { AppWorkout(it, it + 100, 1, keepRoute = true) }
        dao.insertAppWorkouts(kept + AppWorkout(106, 206, 1) + AppWorkout(107, null, 1, keepRoute = true))
        assertEquals(kept.takeLast(100).reversed(), dao.recentRouteWorkouts())
    }

    @Test fun trainingSetsRespectWeekTrimAndCompletion() = runTest {
        dao.insertAppWorkouts(listOf(AppWorkout(100, 400, 1, shownStart = 150), AppWorkout(500, null, 1)))
        val first = AppWorkoutSet(100, 1, 150, 170)
        val last = AppWorkoutSet(100, 2, 200, 400)
        dao.upsertSets(
            listOf(
                AppWorkoutSet(100, 0, 149, 160), last, first, AppWorkoutSet(100, 3, 201, 401),
                AppWorkoutSet(100, 4, 205), AppWorkoutSet(500, 0, 510, 530), AppWorkoutSet(800, 0, 801, 802),
            ),
        )
        assertEquals(listOf(first, last), dao.trainingSets(Long.MIN_VALUE, Long.MAX_VALUE))
        assertEquals(listOf(first), dao.trainingSets(150, 200))
        assertEquals(listOf(last), dao.trainingSets(200, 300))
    }
}
