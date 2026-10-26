package de.yukigasai.obsidiantodowidget

import de.yukigasai.obsidiantodowidget.reminder.UpcomingReminders
import de.yukigasai.obsidiantodowidget.todo.TodoItem
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class UpcomingRemindersTest {
    private fun todo(name: String, checked: Boolean = false, occurrence: Int = 0) =
        TodoItem(0, name, if (checked) "x" else " ", checked, "", 0, null, occurrence)

    private val shopping = WidgetConfig(folder = "/Vault/", fileName = "Shopping")
    private val work = WidgetConfig(folder = "/Vault/", fileName = "Work")

    @Test
    fun listsUntickedDatedTasksSoonestFirst() {
        val result = UpcomingReminders.collect(
            listOf(
                shopping to listOf(todo("Bins 📅 2026-10-30"), todo("Milk"), todo("Done 📅 2026-10-27", checked = true)),
                work to listOf(todo("Report 📅 2026-10-27 15:00"))
            ),
            defaultTime = LocalTime.of(9, 0),
            today = LocalDate.of(2026, 10, 26)
        )
        assertEquals(listOf("Report 📅 2026-10-27 15:00", "Bins 📅 2026-10-30"), result.map { it.todo.name })
        assertEquals(LocalTime.of(9, 0), result[1].time.dateTime.toLocalTime())
        assertEquals("Shopping", result[1].noteName)
    }

    @Test
    fun aNoteShownByTwoWidgetsIsListedOnce() {
        val tasks = listOf(todo("Bins 📅 2026-10-30"))
        val result = UpcomingReminders.collect(listOf(shopping to tasks, shopping.copy() to tasks), LocalTime.of(9, 0))
        assertEquals(1, result.size)
    }
}
