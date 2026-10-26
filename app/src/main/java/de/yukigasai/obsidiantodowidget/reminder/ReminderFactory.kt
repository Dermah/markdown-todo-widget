package de.yukigasai.obsidiantodowidget.reminder

import de.yukigasai.obsidiantodowidget.todo.TodoItem
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

// A reminder date written in a task, e.g. "📅 2026-10-24 18:20" or "@18:20"
data class ReminderTime(val text: String, val dateTime: LocalDateTime, val hasTime: Boolean) {
    // "Today, 18:20", "Tomorrow", "Mon, 26 Oct, 10:00" or "3 Jan 2027", like the Google Tasks widget
    fun friendly(today: LocalDate = LocalDate.now()): String {
        val date = dateTime.toLocalDate()
        val day = when {
            date == today -> "Today"
            date == today.plusDays(1) -> "Tomorrow"
            date == today.minusDays(1) -> "Yesterday"
            date.year == today.year -> date.format(DateTimeFormatter.ofPattern("EEE, d MMM"))
            else -> date.format(DateTimeFormatter.ofPattern("d MMM yyyy"))
        }
        return if (hasTime) "$day, ${dateTime.format(DateTimeFormatter.ofPattern("HH:mm"))}" else day
    }

    companion object {
        // "@" or "📅" (a two-char surrogate pair, so not usable in a character class), an optional
        // space as in Obsidian's "📅 2026-10-24", then an optional date and optional time
        private val dateRegex =
            Regex("(?:@|📅)\\s?\\{?((\\d{4}-\\d{2}-\\d{2})?(\\s?\\d{2}:\\d{2})?)\\}?")

        // Needs a date or a time, so an "@" in an email address isn't a reminder.
        // A date without a time uses defaultTime (set on the app's main screen); a time without a
        // date means today.
        fun parse(
            name: String,
            today: LocalDate = LocalDate.now(),
            defaultTime: LocalTime = LocalTime.of(9, 0)
        ): ReminderTime? {
            val match = dateRegex.findAll(name).firstOrNull { it.groups[2] != null || it.groups[3] != null }
                ?: return null
            return try {
                val date = match.groups[2]?.let { LocalDate.parse(it.value) } ?: today
                val time = match.groups[3]?.let { LocalTime.parse(it.value.trim()) } ?: defaultTime
                ReminderTime(match.value.trim(), LocalDateTime.of(date, time), match.groups[3] != null)
            } catch (error: DateTimeParseException) {
                null
            }
        }
    }
}

class ReminderFactory(private val defaultTime: LocalTime = LocalTime.of(9, 0)) {
    fun createFromTodo(todo: TodoItem, appWidgetId: Int): Reminder? {
        if (todo.isChecked) return null
        val reminderTime = ReminderTime.parse(todo.name, defaultTime = defaultTime) ?: return null

        // Convert in the device's time zone, so a daylight saving change before the reminder
        // doesn't shift it by an hour
        val reminderMillis = reminderTime.dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        // Event already happened
        if (reminderMillis <= System.currentTimeMillis()) return null

        return Reminder(
            todo = todo,
            // Same plain text as the widget shows: no reminder date, links or Markdown formatting
            title = todo.getTodoText(),
            // Epoch millis when the reminder fires
            date = reminderMillis,
            dateText = reminderTime.text,
            appWidgetId = appWidgetId
        )
    }
}
