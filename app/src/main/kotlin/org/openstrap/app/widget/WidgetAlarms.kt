package org.openstrap.app.widget

/** Process-local only. A fresh process always verifies each target with AlarmManager on its first refresh. */
internal class WidgetAlarms {
    private val targets = mutableMapOf<String, Pair<Long?, Boolean>>()

    @Synchronized fun change(action: String, at: Long?, wake: Boolean, apply: () -> Unit) {
        val target = at to wake
        if (targets[action] == target) return
        apply()
        targets[action] = target
    }

    @Synchronized fun delivered(action: String) {
        targets.remove(action)
    }
}
