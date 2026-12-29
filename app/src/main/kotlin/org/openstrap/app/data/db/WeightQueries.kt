package org.openstrap.app.data.db

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Local weight history, including restore markers for removed entries. */
interface WeightQueries {
    /** The weigh-ins, newest first, the removed ones left out. Two at one time go by which was changed last. */
    @Query("SELECT * FROM weigh_in WHERE deleted = 0 ORDER BY time DESC, updatedAt DESC, id")
    fun weighIns(): Flow<List<WeighIn>>

    /** [weighIns], read once. */
    @Query("SELECT * FROM weigh_in WHERE deleted = 0 ORDER BY time DESC, updatedAt DESC, id")
    suspend fun weighInsOnce(): List<WeighIn>

    /** Read only the day's effective measurement, even with years of history. */
    @Query("SELECT * FROM weigh_in WHERE deleted = 0 AND time < :end ORDER BY time DESC, updatedAt DESC, id LIMIT 1")
    suspend fun weightBefore(end: Long): WeighIn?

    @Query("SELECT * FROM weigh_in WHERE deleted = 0 ORDER BY time, updatedAt, id DESC LIMIT 1")
    suspend fun earliestWeight(): WeighIn?

    @Query("SELECT EXISTS(SELECT 1 FROM weigh_in)")
    suspend fun hasWeightLog(): Boolean

    /** Invalidate the displayed day after any edit, without materialising the entire history. */
    @Query("SELECT EXISTS(SELECT 1 FROM weigh_in)")
    fun weightChanges(): Flow<Boolean>

    /** Every weigh-in and removal marker, oldest first, for backup. */
    @Query("SELECT * FROM weigh_in ORDER BY time, id")
    suspend fun weighInsAll(): List<WeighIn>

    @Query("SELECT * FROM weigh_in WHERE id = :id")
    suspend fun weighInOnce(id: String): WeighIn?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWeighIns(entries: List<WeighIn>)
}
