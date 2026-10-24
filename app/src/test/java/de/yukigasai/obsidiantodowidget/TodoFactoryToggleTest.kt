package de.yukigasai.obsidiantodowidget

import de.yukigasai.obsidiantodowidget.todo.TodoFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TodoFactoryToggleTest {
    private fun toggle(content: String, name: String, occurrence: Int = 0, config: WidgetConfig = WidgetConfig()) =
        TodoFactory(config).toggleTodo(content, name, occurrence)

    @Test
    fun identicalTasks_onlyTheTappedOneChanges() {
        val note = "- [ ] Buy milk\n- [ ] Bread\n- [ ] Buy milk\n"
        assertEquals("- [ ] Buy milk\n- [ ] Bread\n- [x] Buy milk\n", toggle(note, "Buy milk", 1))
        assertEquals("- [x] Buy milk\n- [ ] Bread\n- [ ] Buy milk\n", toggle(note, "Buy milk", 0))
    }

    @Test
    fun uncheck_stripsCompletionDate() {
        assertEquals("- [ ] Pay rent\n", toggle("- [x] Pay rent ✅ 2026-10-24\n", "Pay rent ✅ 2026-10-24"))
    }

    @Test
    fun check_addsCompletionDateWhenConfigured() {
        val result = toggle("- [ ] Pay rent\n", "Pay rent", config = WidgetConfig(addCompletionDate = true))!!
        assertTrue(result, Regex("- \\[x] Pay rent ✅ \\d{4}-\\d{2}-\\d{2}\n").matches(result))
    }

    @Test
    fun indentationIsKept() {
        assertEquals("- [ ] Parent\n\t- [x] Child\n", toggle("- [ ] Parent\n\t- [ ] Child\n", "Child"))
    }

    @Test
    fun repeatingTask_countsUpThenChecks() {
        assertEquals("- [1] Water #2\n", toggle("- [ ] Water #2\n", "Water #2"))
        assertEquals("- [x] Water #2\n", toggle("- [1] Water #2\n", "Water #2"))
    }

    @Test
    fun withHeader_occurrenceCountsWithinTheSectionOnly() {
        val note = "- [ ] Buy milk\n## Shop\n- [ ] Buy milk\n- [ ] Buy milk\n"
        val config = WidgetConfig(header = "Shop")
        assertEquals("- [ ] Buy milk\n## Shop\n- [x] Buy milk\n- [ ] Buy milk\n", toggle(note, "Buy milk", 0, config))
    }

    @Test
    fun missingTask_returnsNull() {
        assertNull(toggle("- [ ] Bread\n", "Buy milk"))
        assertNull(toggle("- [ ] Buy milk\n", "Buy milk", 1))
    }
}
