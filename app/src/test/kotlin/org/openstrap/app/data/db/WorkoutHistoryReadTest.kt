package org.openstrap.app.data.db

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.openstrap.app.testing.inMemoryDb
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WorkoutHistoryReadTest {
    @Test fun onlyGapFillsForThisWorkoutReachLiveCalories() = runTest {
        val db = inMemoryDb()
        try {
            val dao = db.healthDao()
            val samples = (0L until 3600L).map { AppWorkoutHeartRate(1, it, 130, fromHistory = it % 60L == 0L) }
            dao.insertAppWorkoutHeartRate(samples.reversed() + AppWorkoutHeartRate(2, 60, 120, fromHistory = true))
            val expected = dao.appWorkoutHeartRateOnce(1).filter { it.fromHistory }
            assertEquals(60, expected.size)
            assertEquals(expected, dao.appWorkoutHistoryOnce(1))
            assertEquals(emptyList<AppWorkoutHeartRate>(), dao.appWorkoutHistoryOnce(3))
        } finally {
            db.close()
        }
    }
}
