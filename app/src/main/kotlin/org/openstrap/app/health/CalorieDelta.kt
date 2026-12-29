package org.openstrap.app.health

import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord

/** Compare only ranges Health Connect already let us read. A missing permission, changed version or
 * changed end of the current hour must go through the normal write path. */
internal fun Record.matchesCalories(other: Record?): Boolean {
    if (metadata.clientRecordId == null || other?.metadata?.clientRecordId != metadata.clientRecordId) return false
    val saved = requireNotNull(other).metadata
    val same = saved.clientRecordVersion == metadata.clientRecordVersion &&
        saved.device == metadata.device && saved.recordingMethod == metadata.recordingMethod
    return same && when {
        this is ActiveCaloriesBurnedRecord && other is ActiveCaloriesBurnedRecord ->
            startTime == other.startTime && endTime == other.endTime && energy == other.energy &&
                startZoneOffset == other.startZoneOffset && endZoneOffset == other.endZoneOffset
        this is TotalCaloriesBurnedRecord && other is TotalCaloriesBurnedRecord ->
            startTime == other.startTime && endTime == other.endTime && energy == other.energy &&
                startZoneOffset == other.startZoneOffset && endZoneOffset == other.endZoneOffset
        else -> false
    }
}
