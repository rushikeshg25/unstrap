package org.openstrap.app.data

private const val FAST_MS = 1_000L
private const val MEDIUM_MS = 3_000L
private const val SLOW_MS = 8_000L

enum class GpsRate(val intervalMs: Long) {
    Precision(FAST_MS), Balanced(MEDIUM_MS), Endurance(SLOW_MS), Adaptive(FAST_MS);

    companion object {
        fun read(value: String?) = entries.firstOrNull { it.name == value } ?: Precision
    }
}
