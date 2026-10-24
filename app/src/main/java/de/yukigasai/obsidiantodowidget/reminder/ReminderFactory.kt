package de.yukigasai.obsidiantodowidget.reminder

import de.yukigasai.obsidiantodowidget.todo.TodoItem
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

class ReminderFactory () {
    fun createFromTodo(todo: TodoItem, appWidgetId: Int): Reminder? {
        if (todo.isChecked) return null

        val nowDateTime = LocalDateTime.now()

        // Get The dateTime from the name
        // "@" or "📅" (a two-char surrogate pair, so not usable in a character class), an optional
        // space as in Obsidian's "📅 2026-10-24", then an optional date and optional time
        val getDateRegex =
            Regex("(?:@|\uD83D\uDCC5)\\s?\\{?((\\d{4}-\\d{2}-\\d{2})?(\\s?\\d{2}:\\d{2})?)\\}?")
        // Find date match or return
        val match: MatchResult = getDateRegex.find(todo.name) ?: return null

        var dateString =
            match.groups[2]?.value ?: nowDateTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))

        dateString += if (match.groups[3] == null) {
            " 12:00"
        } else {
            " ${match.groups[3]?.value?.trim()}"
        }

        // Calculate the milliseconds  until reminder should fire
        val reminderDateTime: LocalDateTime
        try {
            reminderDateTime =
                LocalDateTime.parse(dateString, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
        } catch (error: DateTimeParseException) {
            System.err.println(error.cause)
            return null
        }

        // Convert in the device's time zone, so a daylight saving change before the reminder
        // doesn't shift it by an hour
        val reminderMillis = reminderDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        // Event already happened
        if (reminderMillis <= System.currentTimeMillis()) return null

        val todoTileWithoutDate = todo.name.replace(match.groupValues[0], "")

        return Reminder(
            todo = todo,
            title = todoTileWithoutDate,
            // Epoch millis when the reminder fires
            date = reminderMillis,
            dateText = match.groupValues[0],
            appWidgetId = appWidgetId
        )
    }
}