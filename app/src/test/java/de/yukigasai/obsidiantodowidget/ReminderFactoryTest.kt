package de.yukigasai.obsidiantodowidget

import de.yukigasai.obsidiantodowidget.reminder.ReminderFactory
import de.yukigasai.obsidiantodowidget.todo.TodoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class ReminderFactoryTest {
    private fun reminder(name: String) =
        ReminderFactory().createFromTodo(TodoItem(0, name, " ", false, "", 0, null), 1)

    private fun millis(dateTime: String) =
        LocalDateTime.parse(dateTime).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test
    fun obsidianCalendarFormat_withSpaceAfterEmoji() {
        val r = reminder("Traps 📅 2099-10-24 18:20")!!
        assertEquals("Traps ", r.title)
        assertEquals(millis("2099-10-24T18:20"), r.date)
    }

    @Test
    fun atFormat_withoutSpace() {
        val r = reminder("Call mum @2099-01-02 09:30")!!
        assertEquals("Call mum ", r.title)
        assertEquals(millis("2099-01-02T09:30"), r.date)
    }

    @Test
    fun dateOnly_defaultsToNoon() {
        assertEquals(millis("2099-03-04T12:00"), reminder("Bins 📅 2099-03-04")!!.date)
    }

    @Test
    fun pastOrMissingDate_givesNoReminder() {
        assertNull(reminder("Old 📅 2000-01-01 10:00"))
        assertNull(reminder("No date here"))
    }
}
