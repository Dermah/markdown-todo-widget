package de.yukigasai.obsidiantodowidget

import de.yukigasai.obsidiantodowidget.reminder.ReminderFactory
import de.yukigasai.obsidiantodowidget.reminder.ReminderTime
import de.yukigasai.obsidiantodowidget.todo.TodoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class ReminderFactoryTest {
    private fun reminder(name: String) =
        ReminderFactory().createFromTodo(TodoItem(0, name, " ", false, "", 0, null), 1)

    private fun millis(dateTime: String) =
        LocalDateTime.parse(dateTime).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test
    fun obsidianCalendarFormat_withSpaceAfterEmoji() {
        val r = reminder("Traps 📅 2099-10-24 18:20")!!
        assertEquals("Traps", r.title)
        assertEquals(millis("2099-10-24T18:20"), r.date)
    }

    @Test
    fun atFormat_withoutSpace() {
        val r = reminder("Call mum @2099-01-02 09:30")!!
        assertEquals("Call mum", r.title)
        assertEquals(millis("2099-01-02T09:30"), r.date)
    }

    @Test
    fun dateOnly_usesTheDefaultTime() {
        assertEquals(millis("2099-03-04T09:00"), reminder("Bins 📅 2099-03-04")!!.date)
        val r = ReminderFactory(LocalTime.of(7, 30)).createFromTodo(TodoItem(0, "Bins 📅 2099-03-04", " ", false, "", 0, null), 1)!!
        assertEquals(millis("2099-03-04T07:30"), r.date)
    }

    @Test
    fun atSignWithoutDateOrTime_isNotAReminder() {
        assertNull(reminder("Email bob@example.com"))
    }

    @Test
    fun friendlyDates() {
        val today = LocalDate.of(2026, 10, 24)
        fun friendly(name: String) = ReminderTime.parse(name, today)!!.friendly(today)
        assertEquals("Today, 23:30", friendly("Gas 📅 2026-10-24 23:30"))
        assertEquals("Tomorrow, 09:00", friendly("Gas 📅 2026-10-25 09:00"))
        assertEquals("Mon, 26 Oct, 10:00", friendly("Gas 📅 2026-10-26 10:00"))
        assertEquals("Mon, 26 Oct", friendly("Gas 📅 2026-10-26"))
        assertEquals("3 Jan 2027", friendly("Gas 📅 2027-01-03"))
        assertEquals("Today, 18:20", friendly("Gas @18:20"))
    }

    @Test
    fun pastOrMissingDate_givesNoReminder() {
        assertNull(reminder("Old 📅 2000-01-01 10:00"))
        assertNull(reminder("No date here"))
    }
}
