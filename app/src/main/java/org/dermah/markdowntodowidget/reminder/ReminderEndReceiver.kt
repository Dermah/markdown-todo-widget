package org.dermah.markdowntodowidget.reminder

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import com.google.gson.Gson
import java.util.Objects
import android.appwidget.AppWidgetManager
import org.dermah.markdowntodowidget.util.ActionsConstants
import org.dermah.markdowntodowidget.util.ExtrasConstants
import org.dermah.markdowntodowidget.WidgetConfig
import org.dermah.markdowntodowidget.todo.TodoFactory
import org.dermah.markdowntodowidget.todo.TodoItem
import org.dermah.markdowntodowidget.util.WidgetLogger

object ReminderEndReceiver : SimpleReceiver {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ActionsConstants.END_NOTIFICATION_CHECK) {
            WidgetLogger.warn("ReminderEndReceiver wrong action received ${intent.action}")
            return
        }

        val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val config = WidgetConfig.loadFromPrefs(context, appWidgetId)
        val gson = Gson()

        val todo = gson.fromJson(
            intent.getStringExtra(ExtrasConstants.NOTIFICATION_TODO),
            TodoItem::class.java
        )
        TodoFactory(config).toggleTodoInFile(todo.name, todo.occurrence)
        Toast.makeText(context, "Marked ${todo.name} as done.", Toast.LENGTH_SHORT).show()

        NotificationManagerCompat.from(context).cancel(null, Objects.hash(appWidgetId, todo.name, todo.occurrence))

    }
}