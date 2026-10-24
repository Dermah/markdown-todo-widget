package de.yukigasai.obsidiantodowidget.todo

import android.os.Environment
import de.yukigasai.obsidiantodowidget.WidgetConfig
import de.yukigasai.obsidiantodowidget.util.FsHelper
import de.yukigasai.obsidiantodowidget.util.WidgetLogger
import java.io.File
import java.nio.charset.Charset

data class TodoResult(val todos: List<TodoItem>, val debugInfo: String)

private val todoRegex = Regex("^([^\\S\\r\\n]*)- \\[(.)] ([^#\\n]*#?(\\d)?.*)\$", RegexOption.MULTILINE)

data class TodoFactory(val config: WidgetConfig) {

    // Start and end offsets of the configured header's section, the whole file without a header,
    // or null if the header is not in the file
    private fun findSection(fileContent: String): Pair<Int, Int>? {
        if (config.header.isEmpty()) return 0 to fileContent.length

        val findHeader = Regex("^(#+)\\s${Regex.escape(config.header)}\$", RegexOption.MULTILINE)
        val match1 = findHeader.find(fileContent) ?: return null
        val headerLevel = match1.groupValues[1].length
        val start = match1.range.last

        val findNextHeader = if (config.includeSubHeader) {
            Regex("^#{1,${headerLevel}}\\s.*\$",
                setOf(RegexOption.MULTILINE, RegexOption.DOT_MATCHES_ALL))
        } else {
            Regex("^#+\\s.*\$",
                setOf(RegexOption.MULTILINE, RegexOption.DOT_MATCHES_ALL))
        }

        val match2 = findNextHeader.find(fileContent, start + 1) ?: return start to fileContent.length
        return start to match2.range.first
    }

    private fun toTodoItem(todo: MatchResult, index: Int, occurrence: Int) = TodoItem(
        id = index,
        name = todo.groupValues[3],
        state = todo.groupValues[2],
        isChecked = todo.groupValues[2] == "x" || todo.groupValues[2] == "X",
        offSet = todo.groupValues[1],
        count = todo.groupValues[2].toIntOrNull() ?: 0,
        repeats = todo.groupValues[4].toIntOrNull(),
        occurrence = occurrence,
    )

    // Create list of todos from the content in the file, limited to the configured header's section
    private fun parseTodos(fileContent: String): List<TodoItem>{
        val (start, end) = findSection(fileContent) ?: return emptyList()
        val seen = mutableMapOf<String, Int>()
        return todoRegex
            .findAll(fileContent.substring(start, end))
            .mapIndexed { index, todo ->
                val occurrence = seen.getOrDefault(todo.groupValues[3], 0)
                seen[todo.groupValues[3]] = occurrence + 1
                toTodoItem(todo, index, occurrence)
            }.toList()
    }

    // Toggle one task, found by its text and occurrence within the section, rewriting only its line.
    // Returns the new content, or null if that task is no longer in the section.
    fun toggleTodo(fileContent: String, name: String, occurrence: Int): String? {
        val (start, end) = findSection(fileContent) ?: return null
        val match = todoRegex.findAll(fileContent.substring(start, end))
            .filter { it.groupValues[3] == name }
            .elementAtOrNull(occurrence) ?: return null
        val line = toTodoItem(match, 0, occurrence).toggledLine(config)
        return fileContent.replaceRange(match.range.first + start, match.range.last + start + 1, line)
    }

    // Reads the note fresh, so a tap never acts on an out-of-date list
    fun toggleTodoInFile(name: String, occurrence: Int) {
        val content = FsHelper.loadTextData(config)
        val updated = toggleTodo(content, name, occurrence)
        if (updated == null) {
            WidgetLogger.warn("Toggle: task \"$name\" #$occurrence no longer in the note")
            return
        }
        FsHelper.overwriteFile(config.getFullPath(), updated)
    }

    // Insert a new open todo above the first todo in the section, or at the start of an empty section.
    // Returns null if the configured header is not in the file.
    fun addTodo(fileContent: String, text: String): String? {
        val (start, end) = findSection(fileContent) ?: return null
        val line = "- [ ] $text"
        val firstTodo = todoRegex.find(fileContent.substring(start, end))
        return when {
            firstTodo != null -> {
                val at = start + firstTodo.range.first
                fileContent.substring(0, at) + "$line\n" + fileContent.substring(at)
            }
            // start is the last character of the header line
            config.header.isNotEmpty() ->
                fileContent.substring(0, start + 1) + "\n$line" + fileContent.substring(start + 1)
            fileContent.isEmpty() || fileContent.endsWith("\n") -> "$fileContent$line\n"
            else -> "$fileContent\n$line\n"
        }
    }

    // Public function to get the Todolist with debug info
    fun getTodosFromFile(): TodoResult {
        val absPath = "${Environment.getExternalStorageDirectory().absolutePath}${config.getFullPath()}"
        val file = File(absPath)

        if (!file.exists()) {
            WidgetLogger.warn("File not found: $absPath")
            return TodoResult(emptyList(), "File not found:\n$absPath")
        }

        return try {
            val content = file.readText(Charset.defaultCharset())
            val todos = parseTodos(content)
            val headerInfo = if (config.header.isNotBlank()) " (header: \"${config.header}\")" else ""
            val debugInfo = if (todos.isEmpty()) {
                "File found (${content.length} chars)$headerInfo\nNo todos matched.\n$absPath"
            } else {
                "Loaded ${todos.size} todos"
            }
            TodoResult(todos, debugInfo)
        } catch (e: Exception) {
            WidgetLogger.error("TodoFactory read error: ${e.message}")
            TodoResult(emptyList(), "Error reading file:\n${e.message}")
        }
    }
}
