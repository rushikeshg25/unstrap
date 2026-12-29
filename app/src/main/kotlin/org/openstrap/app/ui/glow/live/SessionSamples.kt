package org.openstrap.app.ui.glow.live

import androidx.compose.runtime.Immutable

/** Both lists are frozen snapshots published by the recording, never mutated in place. */
@Immutable
internal data class SessionSamples(val history: List<Pair<Long, Int>>, val recent: List<Pair<Long, Int>>)
