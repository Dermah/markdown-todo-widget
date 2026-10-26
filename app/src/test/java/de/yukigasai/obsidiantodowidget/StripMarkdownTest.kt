package de.yukigasai.obsidiantodowidget

import de.yukigasai.obsidiantodowidget.todo.TodoItem
import de.yukigasai.obsidiantodowidget.todo.stripInlineMarkdown
import org.junit.Assert.assertEquals
import org.junit.Test

class StripMarkdownTest {
    @Test
    fun stripsInlineFormatting() {
        assertEquals("Buy milk now", stripInlineMarkdown("Buy **milk** *now*"))
        assertEquals("Buy milk now", stripInlineMarkdown("Buy __milk__ _now_"))
        assertEquals("old new code", stripInlineMarkdown("~~old~~ ==new== `code`"))
    }

    @Test
    fun leavesNonFormattingAlone() {
        assertEquals("rename snake_case_name", stripInlineMarkdown("rename snake_case_name"))
        assertEquals("2 * 3 = 6", stripInlineMarkdown("2 * 3 = 6"))
    }

    @Test
    fun todoTextIsPlainForNotifications() {
        val item = TodoItem(0, "Call **mum** about [[Plans|the trip]] 📅 2099-01-02 09:30", " ", false, "", 0, null)
        assertEquals("Call mum about the trip", item.getTodoText())
    }
}
