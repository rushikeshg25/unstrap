package org.openstrap.app.ui.root

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import org.openstrap.app.AppContainer
import org.openstrap.app.data.WeightLog
import org.openstrap.app.ui.weight.WeighIns
import org.openstrap.app.ui.weight.WeightActions
import org.openstrap.app.ui.weight.WeightPage
import java.time.LocalDate

/** Observe the log only while the page is in use. Saves survive leaving the page. */
@Composable
internal fun WeightHost(container: AppContainer, imperial: Boolean, today: LocalDate, padding: PaddingValues, close: () -> Unit) {
    val log = container.weightLog
    val scope = container.appScope
    LaunchedEffect(log) { WeightLog.begin(container.database.healthDao(), container.settings) }
    val entries by log.entries.collectAsStateWithLifecycle(initialValue = null)
    val actions = remember(log) {
        WeightActions(
            onAdd = { time, kg -> scope.launch { log.add(time, kg) } },
            onEdit = { id, time, kg -> scope.launch { log.edit(id, time, kg) } },
            onDelete = { id -> scope.launch { log.delete(id) } },
        )
    }
    WeightPage(entries?.let { WeighIns(it, imperial, today) }, padding, actions, appName = { null }, onBack = close)
}
