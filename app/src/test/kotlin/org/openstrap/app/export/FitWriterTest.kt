package org.openstrap.app.export

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.openstrap.app.data.Route
import org.openstrap.app.data.SportTypes
import org.openstrap.app.data.WorkoutAnalysis
import org.openstrap.app.data.WorkoutRecorder
import org.openstrap.app.data.WorkoutSummaryData
import org.openstrap.app.data.db.AppWorkoutSet
import org.openstrap.app.data.db.Workout
import java.nio.ByteBuffer
import java.nio.ByteOrder

class FitWriterTest {
    private val start = 1_800_000_000L
    private val stamp = start - 631065600L

    private fun example(sport: Int): WorkoutSummaryData {
        val w = Workout(start - 10, start + 120, sport, 100, 15, null, null, null, null, null, null, null, null)
        val a = WorkoutAnalysis(w, w.end, emptyList(), null, null, null, null, emptyList(), 190, true, shownStart = start)
        val locations = (-10..125).map { Route.Point(start + it, 12.0 + it / 40000.0, -30.0, 3f, altitude = 52.0) }
        return WorkoutSummaryData(
            a, emptyList(), w.start, w.end + 10, null, route = locations, history = locations.map { it.t to 142 },
            distanceMeters = 280f, usedGps = true, keptRoute = true, pauses = listOf(start + 25..start + 45),
            laps = listOf(WorkoutRecorder.Lap(0, start, start + 60, 142, 108.0)),
            sets = listOf(AppWorkoutSet(w.start, 0, start - 2, start + 4),
                AppWorkoutSet(w.start, 1, start + 60, start + 80, exercise = "Bench", reps = 8, weightKg = 62.5f)),
        )
    }

    private data class Definition(val id: Int, val fields: List<Pair<Int, Int>>)

    /** Independent little-endian reader for the fields used by this exporter. */
    private fun parse(bytes: ByteArray): Map<Int, List<Map<Int, Long>>> {
        val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(".FIT", String(bytes, 8, 4, Charsets.US_ASCII))
        assertEquals(bytes.size - 16, b.getInt(4))
        var crc = 0
        bytes.forEach { byte ->
            var next = byte.toInt()
            repeat(8) {
                val bit = (crc xor next) and 1
                crc = (crc ushr 1) xor (0xa001 * bit)
                next = next shr 1
            }
        }
        assertEquals(0, crc)
        b.position(14)
        val types = mutableMapOf<Int, Definition>()
        val messages = mutableMapOf<Int, MutableList<Map<Int, Long>>>()
        fun read() = b.get().toInt() and 255
        while (b.remaining() > 2) {
            val id = read()
            if (id >= 64) {
                assertEquals(0, b.short.toInt())
                types[id - 64] = Definition(b.short.toInt(), List(read()) { (read() to read()).also { read() } })
            } else {
                val def = types.getValue(id)
                val fields = def.fields.associate { (field, size) ->
                    field to (0 until size).sumOf { read().toLong() shl (8 * it) }
                }
                messages.getOrPut(def.id) { mutableListOf() }.add(fields)
            }
        }
        assertEquals(2, b.remaining())
        return messages
    }

    @Test fun runHonoursTrimLapsPausesAndRecoveryBoundary() {
        val messages = parse(FitWriter.write(example(SportTypes.OUTDOOR_RUN), FitWriter.Options(route = true, heart = true)))
        val records = messages.getValue(20)
        assertEquals(101, records.size)
        assertTrue(records.none { it.getValue(253) in stamp + 25 until stamp + 45 })
        assertEquals(stamp, records.first()[253])
        assertEquals(142L, records.first()[3])
        assertEquals(stamp + 120, records.last()[253])
        assertEquals(255L, records.last()[3])
        assertEquals(listOf(0L, 4L, 0L, 4L), messages.getValue(21).map { it[1] })
        assertEquals(listOf(40000L, 60000L), messages.getValue(19).map { it[8] })
        assertEquals(100000L, messages.getValue(18).single()[8])
        assertEquals(28000L, messages.getValue(18).single()[9])
        assertFalse(messages.containsKey(225))
    }

    @Test fun trimsInsidePausesProduceOnlyPairedTimerEvents() {
        val s = example(SportTypes.OUTDOOR_RUN).copy(pauses = listOf(
            start - 5..start + 10, start + 10..start + 20, start + 95..start + 130,
        ))
        val rows = parse(FitWriter.write(s, FitWriter.Options(route = true, heart = true)))
        assertEquals(listOf(0L, 4L), rows.getValue(21).map { it[1] })
        assertEquals(listOf(stamp + 20, stamp + 95), rows.getValue(21).map { it[253] })
        assertEquals(75_000L, rows.getValue(18).single()[8])
        assertTrue(rows.getValue(20).all { it.getValue(253) in stamp + 20 until stamp + 95 })
    }

    @Test fun locationAndHealthDetailsAreOptInAndDiscardedGpsCannotBeRecovered() {
        val s = example(SportTypes.STRENGTH_TRAINING)
        val plain = parse(FitWriter.write(s, FitWriter.Options()))
        assertFalse(plain.containsKey(225))
        assertTrue(plain.getValue(20).all { it[0] == 2147483647L && it[1] == 2147483647L && it[2] == 65535L && it[3] == 255L })
        val hr = parse(FitWriter.write(s.copy(keptRoute = false), FitWriter.Options(route = true, heart = true)))
        assertTrue(hr.getValue(20).all { it[0] == 2147483647L })
        assertTrue(hr.getValue(20).any { it[3] == 142L })
    }

    @Test fun gymContainsOnlyCompleteSetsInTheShownRange() {
        val data = FitWriter.write(example(SportTypes.STRENGTH_TRAINING), FitWriter.Options(sets = true), listOf("Bench"))
        val messages = parse(data)
        val set = messages.getValue(225).single()
        assertEquals(10L, messages.getValue(18).single()[5])
        assertEquals(20L, messages.getValue(18).single()[6])
        assertEquals(8L, set[3])
        assertEquals(1000L, set[4])
        assertEquals(0L, set[7])
        assertEquals(20000L, set[0])
    }
}
