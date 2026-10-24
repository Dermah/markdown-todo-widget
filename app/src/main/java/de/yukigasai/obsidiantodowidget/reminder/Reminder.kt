package de.yukigasai.obsidiantodowidget.reminder

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.google.gson.Gson
import java.util.Objects
import de.yukigasai.obsidiantodowidget.TodoWidgetReceiver
import de.yukigasai.obsidiantodowidget.todo.TodoItem
import de.yukigasai.obsidiantodowidget.util.ActionsConstants
import de.yukigasai.obsidiantodowidget.util.ExtrasConstants

data class Reminder (val todo: TodoItem, val title: String, val date: Long, val dateText: String, val appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID) {
    // Stable per widget and task, so a re-scheduled reminder replaces its earlier alarm
    val requestCode: Int get() = Objects.hash(appWidgetId, todo.name, todo.occurrence)

    // Schedules the alarm and returns its request code
    fun register(context: Context): Int {
        val intent = alarmIntent(context)
        val gson = Gson()
        // Set the data for the intent
        intent.putExtra(ExtrasConstants.NOTIFICATION_TITLE, this.title)
        intent.putExtra(ExtrasConstants.NOTIFICATION_MESSAGE, this.dateText)
        intent.putExtra(ExtrasConstants.NOTIFICATION_TODO, gson.toJson(todo))
        intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, this.appWidgetId)

        // Create a pending intent that will be triggered when the alarm goes off
        val pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent, ALARM_FLAGS)
        // Get the alarm manager from the system
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        // Without exact-alarm access (it can be revoked in settings) fall back to an inexact alarm,
        // which may fire a few minutes late, rather than throwing and breaking the widget refresh
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, date, pendingIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, date, pendingIntent)
        }
        return requestCode
    }

    companion object {
        private const val ALARM_FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        // Extras don't take part in PendingIntent matching, so the action and target are enough
        private fun alarmIntent(context: Context) =
            Intent(context, TodoWidgetReceiver::class.java).setAction(ActionsConstants.START_NOTIFICATION)

        // The alarm scheduled with this request code, if it still exists
        fun findAlarmIntent(context: Context, requestCode: Int): PendingIntent? =
            PendingIntent.getBroadcast(context, requestCode, alarmIntent(context), ALARM_FLAGS or PendingIntent.FLAG_NO_CREATE)
    }
}
