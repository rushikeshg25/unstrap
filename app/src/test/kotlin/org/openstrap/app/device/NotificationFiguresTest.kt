package org.openstrap.app.device

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.openstrap.app.data.db.AppWorkout
import org.openstrap.app.testing.inMemoryDb
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationFiguresTest {
    @Test fun hiddenFiguresDoNoWorkAndReopeningReadsOnce() = runTest {
        val visible = MutableStateFlow(false)
        val ended = MutableSharedFlow<Unit>()
        var loads = 0
        backgroundScope.launch {
            figureRefreshes(visible, ended).collectLatest { if (it) loads++ }
        }
        runCurrent()
        ended.emit(Unit)
        runCurrent()
        assertEquals(0, loads)
        visible.value = true
        runCurrent()
        assertEquals(1, loads)
        ended.emit(Unit)
        runCurrent()
        assertEquals(2, loads)
        visible.value = false
        runCurrent()
        ended.emit(Unit)
        runCurrent()
        assertEquals(2, loads)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NotificationSportTest {
    @Test fun latestSportSkipsUnfinishedWorkouts() = runBlocking {
        val db = inMemoryDb()
        try {
            val dao = db.healthDao()
            assertNull(dao.lastFinishedSport())
            dao.upsertAppWorkout(AppWorkout(50, 80, 2))
            dao.upsertAppWorkout(AppWorkout(90, null, 3))
            dao.upsertAppWorkout(AppWorkout(10, 40, 1))
            assertEquals(2, dao.lastFinishedSport())
        } finally {
            db.close()
        }
    }
}
