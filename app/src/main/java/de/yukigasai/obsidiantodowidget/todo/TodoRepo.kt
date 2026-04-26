package de.yukigasai.obsidiantodowidget.todo

import de.yukigasai.obsidiantodowidget.WidgetConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object TodoRepo {
    private val todosByWidget = mutableMapOf<Int, MutableStateFlow<List<TodoItem>>>()

    fun getTodos(appWidgetId: Int): StateFlow<List<TodoItem>> =
        todosByWidget.getOrPut(appWidgetId) { MutableStateFlow(emptyList()) }

    fun updateTodos(config: WidgetConfig, appWidgetId: Int) {
        if (!config.isConfigured()) return
        todosByWidget.getOrPut(appWidgetId) { MutableStateFlow(emptyList()) }.value =
            TodoFactory(config).getTodosFromFile()
    }
}
