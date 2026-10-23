package de.yukigasai.obsidiantodowidget.todo

import de.yukigasai.obsidiantodowidget.WidgetConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object TodoRepo {
    private val todosByWidget = mutableMapOf<Int, MutableStateFlow<List<TodoItem>>>()
    private val debugByWidget = mutableMapOf<Int, String>()

    fun getTodos(appWidgetId: Int): StateFlow<List<TodoItem>> =
        todosByWidget.getOrPut(appWidgetId) { MutableStateFlow(emptyList()) }

    fun getDebugInfo(appWidgetId: Int): String = debugByWidget[appWidgetId] ?: ""

    fun updateTodos(config: WidgetConfig, appWidgetId: Int) {
        if (!config.isConfigured()) {
            todosByWidget.getOrPut(appWidgetId) { MutableStateFlow(emptyList()) }.value = emptyList()
            debugByWidget[appWidgetId] = "Widget not configured.\nSet vault name, folder, and file."
            return
        }
        val result = TodoFactory(config).getTodosFromFile()
        todosByWidget.getOrPut(appWidgetId) { MutableStateFlow(emptyList()) }.value = result.todos
        debugByWidget[appWidgetId] = result.debugInfo
    }
}
