package de.yukigasai.obsidiantodowidget.todo

import android.os.Environment
import de.yukigasai.obsidiantodowidget.WidgetConfig
import de.yukigasai.obsidiantodowidget.util.WidgetLogger
import java.io.File
import java.nio.charset.Charset

data class TodoResult(val todos: List<TodoItem>, val debugInfo: String)

data class TodoFactory(val config: WidgetConfig) {

    // Optionally reduce the content of the file to the selected heading
    private fun filterFileContentForHeader(fileContent: String): String {
        if (config.header.isEmpty()) return fileContent

        val findHeader = Regex("^(#+)\\s${Regex.escape(config.header)}\$", RegexOption.MULTILINE)
        val match1 = findHeader.find(fileContent) ?: return ""
        val headerLevel = match1.groupValues[1].length
        var updatedFileContent = fileContent.drop(match1.range.last)

        val findNextHeader = if (config.includeSubHeader) {
            Regex("^#{1,${headerLevel}}\\s.*\$",
                setOf(RegexOption.MULTILINE, RegexOption.DOT_MATCHES_ALL))
        } else {
            Regex("^#+\\s.*\$",
                setOf(RegexOption.MULTILINE, RegexOption.DOT_MATCHES_ALL))
        }

        val match2 = findNextHeader.find(updatedFileContent) ?: return updatedFileContent
        updatedFileContent = updatedFileContent.substring(0, match2.range.first)
        return updatedFileContent
    }

    // Create list of todos from the content in the file
    private fun parseTodos(fileContent: String): List<TodoItem>{
        val filteredFileContent = filterFileContentForHeader(fileContent)
        return Regex("^([^\\S\\r\\n]*)- \\[(.)] ([^#\\n]*#?(\\d)?.*)\$", RegexOption.MULTILINE)
            .findAll(filteredFileContent)
            .mapIndexed  {
                    index, todo ->  TodoItem(
                        id = index,
                        name = todo.groupValues[3],
                        state = todo.groupValues[2],
                        isChecked = todo.groupValues[2] == "x" || todo.groupValues[2] == "X",
                        offSet = todo.groupValues[1],
                        count = todo.groupValues[2].toIntOrNull() ?: 0,
                        repeats = todo.groupValues[4].toIntOrNull(),
                    )
            }.toList()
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
