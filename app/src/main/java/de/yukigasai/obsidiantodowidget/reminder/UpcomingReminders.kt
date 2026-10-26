package de.yukigasai.obsidiantodowidget.reminder

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import de.yukigasai.obsidiantodowidget.TodoWidgetReceiver
import de.yukigasai.obsidiantodowidget.WidgetConfig
import de.yukigasai.obsidiantodowidget.todo.TodoFactory
import de.yukigasai.obsidiantodowidget.todo.TodoItem
import de.yukigasai.obsidiantodowidget.util.AppSettings
import java.time.LocalDate
import java.time.LocalTime

// An unticked task with a reminder date, from one of the widgets' notes
data class UpcomingReminder(val todo: TodoItem, val time: ReminderTime, val config: WidgetConfig) {
    val noteName: String get() = config.getArticleFileName().removeSuffix(".md")
}

object UpcomingReminders {
    // Reads every configured widget's note; the main screen lists the result
    fun load(context: Context): List<UpcomingReminder> {
        val ids = AppWidgetManager.getInstance(context)
            .getAppWidgetIds(ComponentName(context, TodoWidgetReceiver::class.java))
        val notes = ids.map { WidgetConfig.loadFromPrefs(context, it) }
            .filter { it.isConfigured() }
            .map { it to TodoFactory(it).getTodosFromFile().todos }
        return collect(notes, AppSettings.defaultReminderTime(context))
    }

    // Unticked tasks with a reminder date, soonest first. A task shown by several widgets (same note
    // and section) is listed once.
    fun collect(
        notes: List<Pair<WidgetConfig, List<TodoItem>>>,
        defaultTime: LocalTime,
        today: LocalDate = LocalDate.now()
    ): List<UpcomingReminder> {
        val seen = mutableSetOf<Triple<String, String, Int>>()
        return notes.flatMap { (config, todos) ->
            todos.filter { !it.isChecked }.mapNotNull { todo ->
                val time = ReminderTime.parse(todo.name, today, defaultTime) ?: return@mapNotNull null
                if (!seen.add(Triple(config.getFullPath(), todo.name, todo.occurrence))) return@mapNotNull null
                UpcomingReminder(todo, time, config)
            }
        }.sortedBy { it.time.dateTime }
    }
}
