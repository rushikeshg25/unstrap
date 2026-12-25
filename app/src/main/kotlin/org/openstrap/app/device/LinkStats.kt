package org.openstrap.app.device

/** This app session only. No addresses or protocol messages. Elapsed time includes phone sleep. */
data class LinkStats(
    val firstConnection: Long? = null,
    val lostAt: Long? = null,
    val losses: Int = 0,
    val lastDuration: Long? = null,
    val totalDuration: Long = 0,
) {
    val averageDuration: Long? get() {
        val completed = losses - if (lostAt != null) 1 else 0
        return if (completed > 0) totalDuration / completed else null
    }

    fun next(state: ConnectionState, elapsedSeconds: Long, epoch: Long): LinkStats = when {
        state is ConnectionState.NotPaired -> LinkStats()
        state is ConnectionState.Connected && firstConnection == null -> copy(firstConnection = epoch)
        state is ConnectionState.Connected && lostAt != null -> {
            val duration = (elapsedSeconds - lostAt).coerceAtLeast(0)
            copy(lostAt = null, lastDuration = duration, totalDuration = totalDuration + duration)
        }
        state !is ConnectionState.Connected && firstConnection != null && lostAt == null ->
            copy(lostAt = elapsedSeconds, losses = losses + 1)
        else -> this
    }
}
