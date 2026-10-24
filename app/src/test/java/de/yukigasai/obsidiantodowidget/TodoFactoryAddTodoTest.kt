package de.yukigasai.obsidiantodowidget

import de.yukigasai.obsidiantodowidget.todo.TodoFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TodoFactoryAddTodoTest {
    private fun add(content: String, header: String = "") =
        TodoFactory(WidgetConfig(header = header)).addTodo(content, "New")

    @Test
    fun withoutHeader_insertsAboveFirstTodo() {
        assertEquals(
            "---\ntags: x\n---\nIntro\n- [ ] New\n- [ ] A\n- [x] B\n",
            add("---\ntags: x\n---\nIntro\n- [ ] A\n- [x] B\n")
        )
    }

    @Test
    fun withoutHeader_appendsWhenNoTodos() {
        assertEquals("Intro\n- [ ] New\n", add("Intro\n"))
        assertEquals("Intro\n- [ ] New\n", add("Intro"))
        assertEquals("- [ ] New\n", add(""))
    }

    @Test
    fun withHeader_insertsAboveFirstTodoInSection() {
        assertEquals(
            "- [ ] Other\n## Tasks\nNote\n- [ ] New\n- [ ] A\n## Done\n- [ ] B\n",
            add("- [ ] Other\n## Tasks\nNote\n- [ ] A\n## Done\n- [ ] B\n", "Tasks")
        )
    }

    @Test
    fun withHeader_insertsUnderHeaderWhenSectionHasNoTodos() {
        assertEquals(
            "## Tasks\n- [ ] New\n\n## Done\n- [ ] B\n",
            add("## Tasks\n\n## Done\n- [ ] B\n", "Tasks")
        )
        assertEquals("## Tasks\n- [ ] New", add("## Tasks", "Tasks"))
    }

    @Test
    fun withHeader_returnsNullWhenHeaderMissing() {
        assertNull(add("## Other\n- [ ] A\n", "Tasks"))
    }
}
