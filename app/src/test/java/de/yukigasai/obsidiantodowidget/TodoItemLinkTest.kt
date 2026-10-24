package de.yukigasai.obsidiantodowidget

import de.yukigasai.obsidiantodowidget.todo.TodoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TodoItemLinkTest {
    private fun item(name: String) = TodoItem(0, name, " ", false, "", 0, null)

    @Test
    fun todoText_replacesLinksWithTheirLabel() {
        assertEquals("Read Note", item("Read [[Note]]").getTodoText())
        assertEquals("Read Note", item("Read [[Note#Heading]]").getTodoText())
        assertEquals("Read this", item("Read [[Folder/Note|this]]").getTodoText())
        assertEquals("Read docs", item("Read [docs](https://example.com)").getTodoText())
    }

    @Test
    fun linkUri_opensWebLinksDirectly() {
        assertEquals("https://example.com/a?b=1", item("Read [docs](https://example.com/a?b=1)").getLinkUri("Vault"))
        assertEquals("https://example.com", item("See https://example.com.").getLinkUri("Vault"))
    }

    @Test
    fun linkUri_opensVaultLinksInObsidian() {
        assertEquals("obsidian://open?vault=My%20Vault&file=Folder%2FMy%20Note",
            item("Read [[Folder/My Note|alias]]").getLinkUri("My Vault"))
        assertEquals("obsidian://open?vault=Vault&file=My%20Note.md",
            item("Read [note](My%20Note.md#Heading)").getLinkUri("Vault"))
    }

    @Test
    fun linkUri_usesFirstLinkAndIsNullWithoutOne() {
        assertEquals("obsidian://open?vault=V&file=A", item("[[A]] then https://b.com").getLinkUri("V"))
        assertNull(item("Plain task #3").getLinkUri("V"))
    }
}
