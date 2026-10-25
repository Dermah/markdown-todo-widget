package de.yukigasai.obsidiantodowidget.reminder

import android.app.AlarmManager
import android.content.Context
import androidx.core.content.edit
import de.yukigasai.obsidiantodowidget.todo.TodoItem
import de.yukigasai.obsidiantodowidget.util.AppSettings

// Schedules a notification for each task with a reminder date, separately for each widget.
// The request codes of scheduled alarms are stored in SharedPreferences, so they can be cancelled
// even after the process (and any in-memory PendingIntents) is gone, e.g. once a task is ticked
// or its date changes.
object ReminderRepo {
    private const val PREFS = "de.yukigasai.obsidiantodowidget.PREFERENCES_REMINDERS"

    fun update(context: Context, todoItems: List<TodoItem>, appWidgetId: Int) {
        val prefs = context.getSharedPreferences(PREFS, 0)
        val key = "widget_$appWidgetId"
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        for (code in prefs.getStringSet(key, emptySet()).orEmpty()) {
            Reminder.findAlarmIntent(context, code.toInt())?.let {
                alarmManager.cancel(it)
                it.cancel()
            }
        }

        val reminderFactory = ReminderFactory(AppSettings.defaultReminderTime(context))
        val codes = todoItems.mapNotNull { reminderFactory.createFromTodo(it, appWidgetId)?.register(context) }
        prefs.edit { putStringSet(key, codes.map { it.toString() }.toSet()) }
    }

    fun clear(context: Context, appWidgetId: Int) = update(context, emptyList(), appWidgetId)
}
