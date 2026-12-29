package org.openstrap.app.data

import org.openstrap.app.data.db.AppWorkout
import org.openstrap.app.data.db.AppWorkoutHeartRate
import org.openstrap.app.data.db.HealthDao
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

internal data class RunReview(
    val start: Long, val best: Map<Int, Long>, val drift: Double?, val split: Long?, val pace: Double?, val efficiency: Double?,
    val meanBpm: Double? = null, val partial: Boolean = false,
) {
    fun near(reference: Int) = meanBpm?.let { abs(it - reference) <= BAND } == true

    companion object {
        private const val MIN_DURATION = 1200L
        private const val MAX_GAP = 12L
        private const val COVERAGE = 0.85
        private const val STEADY = 0.10
        private const val PERCENT = 100.0
        private const val MINUTE = 60.0
        private const val KM = 1000
        private const val MIN_REFERENCE_RUNS = 3
        private const val BAND = 3
        private const val EXPONENT = 1.06
        val targets = listOf(1, 3, 5, 10)
        // Preserve the original kilometre keys. Extra efforts use metre keys.
        @Suppress("MagicNumber") // Common race distances in metres.
        val extra = listOf(400, 800, 1609, 15000, 21098, 42195)
        private val efforts = targets.associateWith { it * KM } + extra.associateWith { it }

        suspend fun recent(dao: HealthDao, from: Long, to: Long): List<RunReview> {
            val runs = dao.appWorkoutsOnce(from, to).filter {
                it.sportType in SportTypes.RUNS && it.keepRoute && it.end != null && it.from >= from
            }
            return runs.asReversed().mapNotNull { w ->
                val raw = dao.routeOnce(w.start).map { it.point }.filter { it.t in w.from..requireNotNull(w.end) }
                val route = Route.track(raw.filter { it.lat in -90.0..90.0 && it.lon in -180.0..180.0 })
                review(w, route, dao.appWorkoutHeartRateOnce(w.start))
            }
        }

        /** Use one reference for both windows. A short history has no learned reference yet. */
        fun reference(runs: List<RunReview>): Int? {
            val bpm = runs.mapNotNull { it.meanBpm }.sorted()
            if (bpm.size < MIN_REFERENCE_RUNS) return null
            return ((bpm[(bpm.size - 1) / 2] + bpm[bpm.size / 2]) / 2).roundToLong().toInt()
        }

        /** Analyze continuous sections separately. No split, drift or personal best may bridge a break. */
        fun review(w: AppWorkout, route: List<Route.Point>, readings: List<AppWorkoutHeartRate>): RunReview? {
            val end = w.end ?: return null
            val pauses = w.pauseRanges
            val points = route.filter { it.t in w.from..end && pauses.none { pause -> it.t >= pause.first && it.t < pause.last } }
            val cuts = (1..points.lastIndex).filter { i ->
                SignalQuality.breaks(points, i) || pauses.any { it.first < points[i].t && it.last > points[i - 1].t }
            }
            val whole = if (cuts.isEmpty()) analyze(w, points, readings) else null
            return whole ?: sections(w.start, points, cuts)
        }

        private fun sections(start: Long, points: List<Route.Point>, cuts: List<Int>): RunReview? {
            val best = mutableMapOf<Int, Long>()
            (listOf(0) + cuts + points.size).zipWithNext { from, to ->
                val piece = points.subList(from, to)
                val d = distances(piece)
                if (d != null && piece.size >= 2) {
                    for ((n, metres) in efforts) {
                        fastest(piece, d, metres)?.let { best[n] = minOf(it, best[n] ?: Long.MAX_VALUE) }
                    }
                }
            }
            return if (best.isEmpty()) null else RunReview(start, best, null, null, null, null, partial = true)
        }

        /** A continuous run only. Withhold drift for intervals and uneven effort, even if a split is available. */
        fun analyze(w: AppWorkout, route: List<Route.Point>, readings: List<AppWorkoutHeartRate>): RunReview? {
            val end = w.end ?: w.from
            val duration = end - w.from
            val continuous = route.size >= 2 && w.pauseRanges.isEmpty() && duration > 0
            if (!continuous || route.first().t - w.from > MAX_GAP || end - route.last().t > MAX_GAP) return null
            return distances(route)?.let { report(w, route, it, duration, readings) }
        }

        private fun distances(route: List<Route.Point>): DoubleArray? {
            val distance = DoubleArray(route.size)
            for (index in 1..route.lastIndex) {
                val a = route[index - 1]
                val b = route[index]
                val gap = b.t - a.t
                val delta = Route.meters(a, b)
                if (gap !in 1..MAX_GAP || !delta.isFinite() || delta > Route.MAX_SPEED_MS * gap) return null
                distance[index] = distance[index - 1] + delta
            }
            return distance
        }

        private fun report(
            w: AppWorkout, route: List<Route.Point>, d: DoubleArray, duration: Long, readings: List<AppWorkoutHeartRate>,
        ): RunReview {
            val best = efforts.mapNotNull { (n, metres) -> fastest(route, d, metres)?.let { n to it } }.toMap()
            val middle = w.from + duration / 2
            val total = d.last()
            val split = if (total >= KM) {
                val half = crossing(route, d, d.indexOfFirst { it >= total / 2 }, total / 2, w.from)
                (duration - 2 * half).roundToLong()
            } else null
            val live = readings.filter {
                !it.fromHistory && WorkoutRecorder.isValid(it.bpm) && it.timestamp in w.from until w.from + duration
            }.distinctBy { it.timestamp }.sortedBy { it.timestamp }
            val spikes = SignalQuality.spikes(live.map { it.timestamp to it.bpm })
            val (a, b) = live.filterNot { it.timestamp in spikes }.partition { it.timestamp < middle }
            val steady = duration >= MIN_DURATION && w.structure == null && evenPace(route, d, duration)
            val coverage = minOf(a.size, b.size) >= duration * COVERAGE / 2
            val at = route.indexOfFirst { it.t >= middle }
            val halfway = if (at > 0) {
                val fraction = (middle - route[at - 1].t).toDouble() / (route[at].t - route[at - 1].t)
                d[at - 1] + fraction * (d[at] - d[at - 1])
            } else 0.0
            val valid = steady && coverage && halfway in 1.0..<total
            if (!valid) return RunReview(w.start, best, null, split, null, null)
            val first = halfway / (middle - w.from) / a.map { it.bpm }.average()
            val second = (total - halfway) / (w.from + duration - middle) / b.map { it.bpm }.average()
            val bpm = (a.sumOf { it.bpm.toLong() } + b.sumOf { it.bpm.toLong() }).toDouble() / (a.size + b.size)
            val pace = duration * KM.toDouble() / total
            return RunReview(w.start, best, PERCENT * (1 - second / first), split, pace, total * MINUTE / duration / bpm, bpm)
        }

        private fun evenPace(route: List<Route.Point>, d: DoubleArray, duration: Long): Boolean {
            val speed = d.last() / duration
            var prior = 0
            for (i in 1..route.lastIndex) {
                val seconds = route[i].t - route[prior].t
                if (seconds < PACE_WINDOW) continue
                if (abs((d[i] - d[prior]) / seconds - speed) > speed * STEADY) return false
                prior = i
            }
            return speed > 0
        }

        /** Sliding windows start on observed fixes and interpolate only the crossing between adjacent good fixes. */
        private fun fastest(route: List<Route.Point>, d: DoubleArray, meters: Int): Long? {
            var best = Double.POSITIVE_INFINITY
            var right = 1
            for (left in d.indices) {
                val target = d[left] + meters
                while (right < d.size && d[right] < target) right++
                if (right == d.size) break
                val seconds = crossing(route, d, right, target, route[left].t)
                best = minOf(best, seconds)
            }
            return best.takeIf { it.isFinite() }?.roundToLong()
        }

        private fun crossing(route: List<Route.Point>, d: DoubleArray, right: Int, target: Double, start: Long): Double {
            val fraction = (target - d[right - 1]) / (d[right] - d[right - 1])
            return route[right - 1].t - start + fraction * (route[right].t - route[right - 1].t)
        }

        fun prediction(fiveKm: Long) = (fiveKm * 2.0.pow(EXPONENT)).roundToLong()
        private const val PACE_WINDOW = 120L
    }
}
