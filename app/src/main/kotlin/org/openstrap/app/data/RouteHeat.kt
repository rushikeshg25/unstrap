package org.openstrap.app.data

import kotlin.math.cos
import kotlin.math.roundToInt

/** Offline route density. Each workout contributes at most one visit per cell, even when stationary. */
object RouteHeat {
    data class Cell(val column: Int, val row: Int)
    const val COLUMNS = 120
    const val ROWS = 90

    fun grid(routes: List<RaceTrack>, hideEnds: Boolean): Map<Cell, Int> {
        val visible = routes.map { route ->
            val samples = route.samples
            samples.filter { sample ->
                !hideEnds || (Route.meters(sample.point, samples.first().point) >= 200 &&
                    Route.meters(sample.point, samples.last().point) >= 200)
            }
        }
        val points = visible.flatten()
        if (points.isEmpty()) return emptyMap()
        val xScale = cos(Math.toRadians(points.first().point.lat))
        val left = points.minOf { it.point.lon }
        val top = points.maxOf { it.point.lat }
        val width = (points.maxOf { it.point.lon } - left) * xScale
        val height = top - points.minOf { it.point.lat }
        val scale = maxOf(width / (COLUMNS - 2), height / (ROWS - 2), 0.000001)
        fun cell(p: Route.Point) = Cell(
            ((COLUMNS - 1) / 2.0 + ((p.lon - left) * xScale - width / 2) / scale).roundToInt(),
            ((ROWS - 1) / 2.0 + (top - p.lat - height / 2) / scale).roundToInt(),
        )
        return visible.flatMap { line -> line.map { cell(it.point) }.distinct() }.groupingBy { it }.eachCount()
    }
}
