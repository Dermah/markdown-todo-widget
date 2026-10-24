package de.yukigasai.obsidiantodowidget.reminder

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.google.gson.Gson
import de.yukigasai.obsidiantodowidget.TodoWidgetReceiver
import de.yukigasai.obsidiantodowidget.todo.TodoItem
import de.yukigasai.obsidiantodowidget.util.ActionsConstants
import de.yukigasai.obsidiantodowidget.util.ExtrasConstants

data class Reminder (val todo: TodoItem, val title: String, val date: Long, val dateText: String, val appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID, var pendingIntent: PendingIntent? = null) {

    @SuppressLint("ScheduleExactAlarm")
    fun register(context: Context) {

        val intent = Intent(context, TodoWidgetReceiver::class.java)
        val gson = Gson()
        // Set the action and the data for the intent
        intent.action = ActionsConstants.START_NOTIFICATION
        intent.putExtra(ExtrasConstants.NOTIFICATION_TITLE, this.title)
        intent.putExtra(ExtrasConstants.NOTIFICATION_MESSAGE, this.dateText)
        intent.putExtra(ExtrasConstants.NOTIFICATION_TODO, gson.toJson(todo))
        intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, this.appWidgetId)

        // Create a pending intent that will be triggered when the alarm goes off
        val pendingIntent =
            PendingIntent.getBroadcast(context, todo.hashCode(), intent, PendingIntent.FLAG_MUTABLE)
        // Get the alarm manager from the system
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        // Set alarm for task: will not set a new one if one with same todoId is already set.
        // Without exact-alarm access (it can be revoked in settings) fall back to an inexact alarm,
        // which may fire a few minutes late, rather than throwing and breaking the widget refresh
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, date, pendingIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, date, pendingIntent)
        }
    }

}