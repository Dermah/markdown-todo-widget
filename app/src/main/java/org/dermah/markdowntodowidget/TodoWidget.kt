package org.dermah.markdowntodowidget

import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.Intent.FLAG_ACTIVITY_NEW_TASK
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat.RECEIVER_EXPORTED
import androidx.core.content.ContextCompat.registerReceiver
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.CheckBox
import androidx.glance.appwidget.CheckboxDefaults
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.ToggleableStateKey
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import org.dermah.markdowntodowidget.reminder.ReminderEndReceiver
import org.dermah.markdowntodowidget.reminder.ReminderRepo
import org.dermah.markdowntodowidget.reminder.ReminderTime
import org.dermah.markdowntodowidget.reminder.ReminderStartReceiver
import org.dermah.markdowntodowidget.todo.TodoFactory
import org.dermah.markdowntodowidget.todo.TodoItem
import org.dermah.markdowntodowidget.todo.TodoRepo
import org.dermah.markdowntodowidget.util.ActionsConstants
import org.dermah.markdowntodowidget.util.Counter
import org.dermah.markdowntodowidget.util.KeysConstants
import org.dermah.markdowntodowidget.util.NoteChangeWatcher
import org.dermah.markdowntodowidget.util.OnScreenReceiver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.dermah.markdowntodowidget.util.WidgetLogger

private val widgetIdKey = intPreferencesKey("appWidgetId")
// Changed on every refresh so the widget recomposes and re-reads its config,
// even when the task list itself is unchanged (e.g. only a setting changed)
private val refreshedAtKey = longPreferencesKey("refreshedAt")
private val addTodoWidgetIdKey = ActionParameters.Key<Int>(AppWidgetManager.EXTRA_APPWIDGET_ID)

// Extract the underlying appWidgetId integer from GlanceId via reflection.
// GlanceId is internally AppWidgetId(val appWidgetId: Int) — stable across Glance versions.
private fun GlanceId.appWidgetId(): Int = try {
    javaClass.getDeclaredField("appWidgetId").apply { isAccessible = true }.getInt(this)
} catch (e: Exception) {
    AppWidgetManager.INVALID_APPWIDGET_ID
}

class TodoWidget : GlanceAppWidget() {

    private var onScreenReceiver: OnScreenReceiver? = null

    fun removeOnScreenReceiver(context: Context) {
        println("removeOnScreenReceiver")
        if (onScreenReceiver != null) {
            context.unregisterReceiver(onScreenReceiver)
            onScreenReceiver = null
        }
    }

    fun registerOnScreenReceiver(context: Context) {
        Counter(context, false).increment()
        removeOnScreenReceiver(context)

        val filter = IntentFilter()
        filter.addAction(Intent.ACTION_USER_PRESENT)

        onScreenReceiver = OnScreenReceiver()
        println("registerOnScreenReceiver")
        registerReceiver(context, onScreenReceiver, filter, RECEIVER_EXPORTED)
    }


    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = id.appWidgetId()
        updateAppWidgetState(context, id) { prefs ->
            prefs[widgetIdKey] = appWidgetId
        }
        refreshLock.withLock { refreshTodos(context, id) }
        NoteChangeWatcher.scheduleJob(context)
        provideContent { Content() }
    }

    private fun GlanceModifier.appWidgetBackgroundCornerRadius(): GlanceModifier {
        if (Build.VERSION.SDK_INT >= 31) {
            return cornerRadius(android.R.dimen.system_app_widget_background_radius)
        }

        return background(ImageProvider(R.drawable.background_widget), ContentScale.Fit)
    }

    @Composable
    fun Content() {
        val prefs = currentState<Preferences>()
        val appWidgetId = prefs[widgetIdKey] ?: AppWidgetManager.INVALID_APPWIDGET_ID
        prefs[refreshedAtKey] // read so a refresh recomposes this, and the config below is re-read
        val todos by TodoRepo.getTodos(appWidgetId).collectAsState()
        val context = LocalContext.current
        val config = WidgetConfig.loadFromPrefs(context, appWidgetId)

        GlanceTheme {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    // No padding: the list runs to the rounded edges and tap highlights span the full
                    // width, like Keep and Calendar; rows and the header inset their own content
                    .appWidgetBackground()
                    .background(R.color.widget_background)
                    .appWidgetBackgroundCornerRadius()
            ) {
                if (todos.isEmpty()) {
                    Header(config, appWidgetId)
                    Text(
                        text = TodoRepo.getDebugInfo(appWidgetId).ifEmpty { "No todos" },
                        // Same start/end inset as the header text
                        modifier = GlanceModifier.padding(start = 12.dp, top = 4.dp, end = 8.dp),
                        style = TextStyle(
                            fontSize = 12.sp,
                            color = GlanceTheme.colors.onBackground
                        )
                    )
                } else {
                    // The header is the first list item so it scrolls away with the tasks, like the Calendar widget
                    val visible = todos.filter { !it.isChecked || !config.hideDoneTasks }
                    val shown = if (config.taskLimit > 0) visible.take(config.taskLimit) else visible
                    LazyColumn {
                        item { Header(config, appWidgetId) }
                        items(shown) { todoItem -> CheckBoxItem(todoItem, config) }
                        item { Footer(hiddenCount = visible.size - shown.size) }
                    }
                }
            }
        }
    }
}

// "See more" opens the note (or "Open note" when nothing is hidden); "Refresh" re-reads it
@Composable
private fun Footer(hiddenCount: Int) {
    val style = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        color = GlanceTheme.colors.primary
    )
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        Text(
            text = if (hiddenCount > 0) "See $hiddenCount more" else "Open note",
            style = style,
            modifier = GlanceModifier
                .defaultWeight()
                .clickable(actionRunCallback<OpenObsidianAction>())
                .padding(start = 12.dp, top = 12.dp, end = 8.dp, bottom = 12.dp)
        )
        Text(
            text = "Refresh",
            style = style,
            modifier = GlanceModifier
                .clickable(actionRunCallback<RefreshAction>())
                .padding(start = 8.dp, top = 12.dp, end = 12.dp, bottom = 12.dp)
        )
    }
}

@Composable
private fun Header(config: WidgetConfig, appWidgetId: Int) {
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(start = 12.dp, top = 8.dp, end = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        Text(
            text = config.getArticleFileName().dropLast(3),
            modifier = GlanceModifier.defaultWeight().clickable(actionRunCallback<OpenObsidianAction>()),
            maxLines = 1,
            style = TextStyle(
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = GlanceTheme.colors.primary
            )
        )
        Box(
            modifier = GlanceModifier
                // Pill shaped like the Google Calendar widget's add button
                .width(52.dp)
                .height(32.dp)
                .cornerRadius(16.dp)
                .background(GlanceTheme.colors.primary)
                .clickable(actionRunCallback<OpenAddTodoAction>(
                    actionParametersOf(addTodoWidgetIdKey to appWidgetId)
                )),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(R.drawable.add),
                contentDescription = "Add task",
                colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimary),
                modifier = GlanceModifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun CheckBoxItem(item: TodoItem, config: WidgetConfig) {

    // Top-level tasks start 6dp in, which with the checkbox's own inset puts it about 12dp from the
    // widget's edge, like the Google Calendar widget's event blocks; each indent level adds 12dp
    fun GlanceModifier.leftPad(config: WidgetConfig, item: TodoItem): GlanceModifier {
        if (!config.hideDoneTasks) {
            return this.then(GlanceModifier.padding(
                start = (12 * (item.offSet.length - 1) + 18).dp,
                top = 4.dp,
                end = 8.dp,
                bottom = 4.dp,
            ))
        }
        return this.then(GlanceModifier.padding(start = 6.dp, top = 4.dp, end = 8.dp, bottom = 4.dp))
    }

    // Tapping a task's row opens its link, otherwise it toggles the task.
    // The whole row is clickable so the tap highlight spans the widget's width, like Keep.
    val linkUri = item.getLinkUri(config.vaultName)
    val linkStyle = TextStyle(
        color = GlanceTheme.colors.primary,
        textDecoration = TextDecoration.Underline,
    )
    val toggleAction = actionRunCallback<CheckboxClickAction>(
        actionParametersOf(
            toggledItemKey to item.id.toString(),
            todoNameKey to item.name,
            todoOccurrenceKey to item.occurrence,
        ),
    )
    val rowAction = linkUri?.let { openLinkAction(it) } ?: toggleAction

    if(item.getStateEmoji() == "") {

        val prefs = currentState<Preferences>()
        val checked = prefs[booleanPreferencesKey(item.id.toString())] ?: item.isChecked
        // Text sits beside the checkbox instead of inside it, so wrapped text keeps the box at the top
        Row(
            verticalAlignment = Alignment.Vertical.Top,
            modifier = GlanceModifier.fillMaxWidth().clickable(rowAction).leftPad(config, item)
        ) {
            CheckBox(
                checked = checked,
                colors = CheckboxDefaults.colors(),
                onCheckedChange = toggleAction,
            )
            Column(modifier = GlanceModifier.padding(top = checkboxTextTopPadding)) {
                Text(
                    text = item.getTodoText(),
                    style = linkUri?.let { linkStyle } ?: TextStyle(GlanceTheme.colors.onBackground),
                )
                ReminderLine(item)
            }
        }
    } else {
        Row (
            verticalAlignment = Alignment.Vertical.Top,
            modifier = GlanceModifier.fillMaxWidth().clickable(rowAction)
        ){
            Text(
                text = item.getStateEmoji(),
                style = TextStyle(
                    fontSize = 18.sp,
                    textAlign = TextAlign.Right,
                    textDecoration = TextDecoration.None,
                    color = GlanceTheme.colors.onSurface,
                ),
                modifier = GlanceModifier.leftPad(config, item).then(
                GlanceModifier.clickable(toggleAction)).then(GlanceModifier.width(30.dp))
            )
            Text(
                text = item.getTodoText(),
                style = linkUri?.let { linkStyle.copy(fontSize = 15.sp) } ?: TextStyle(
                    fontSize = 15.sp,
                    color = GlanceTheme.colors.onSurface,
                ),
                // Matches the top padding of the emoji so both start on the same line
                modifier = GlanceModifier.padding(top = 4.dp)
            )
        }
    }
}

// The task's reminder date under its text, with a clock icon, like the Google Tasks widget
@Composable
private fun ReminderLine(item: TodoItem) {
    val reminder = ReminderTime.parse(item.name) ?: return
    Row(
        modifier = GlanceModifier.padding(top = 2.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        Image(
            provider = ImageProvider(R.drawable.schedule),
            contentDescription = null,
            colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurfaceVariant),
            modifier = GlanceModifier.size(14.dp)
        )
        Text(
            text = reminder.friendly(),
            style = TextStyle(fontSize = 12.sp, color = GlanceTheme.colors.onSurfaceVariant),
            modifier = GlanceModifier.padding(start = 4.dp)
        )
    }
}

// Nudges the first line of text down to line up with the checkbox box; tune on a device if it looks off
private val checkboxTextTopPadding = 6.dp

private fun openLinkAction(uri: String): Action {
    return actionStartActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))
}

private val toggledItemKey = ActionParameters.Key<String>(KeysConstants.TOGGLE_ITEM_KEY)
// Identify the tapped task by its text and occurrence, not its list position, which can be stale
private val todoNameKey = ActionParameters.Key<String>("todoName")
private val todoOccurrenceKey = ActionParameters.Key<Int>("todoOccurrence")

class OpenObsidianAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val appWidgetId = glanceId.appWidgetId()
        val config = WidgetConfig.loadFromPrefs(context, appWidgetId)

        Intent(Intent.ACTION_VIEW, Uri.parse(config.getFullObsidianURL())).apply {
            flags = FLAG_ACTIVITY_NEW_TASK
            context.startActivity(this)
        }
    }
}

class CheckboxClickAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val appWidgetId = glanceId.appWidgetId()
        val config = WidgetConfig.loadFromPrefs(context, appWidgetId)
        val toggledItemKey = requireNotNull(parameters[toggledItemKey])
        val checked = parameters[ToggleableStateKey]

        if (checked != null) {
            updateAppWidgetState(context, glanceId) { state ->
                state[booleanPreferencesKey(toggledItemKey)] = checked
            }
        }

        val name = parameters[todoNameKey]
        if (name != null) {
            TodoFactory(config).toggleTodoInFile(name, parameters[todoOccurrenceKey] ?: 0)
        }
        refreshLock.withLock { refreshTodos(context, glanceId) }
    }
}

// Opens the add sheet from the app rather than letting the widget start it directly, so the
// launch can turn off the window's zoom-in animation (a direct start from the widget always zooms)
class OpenAddTodoAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val intent = Intent(context, AddTodoActivity::class.java)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, parameters[addTodoWidgetIdKey])
            .addFlags(FLAG_ACTIVITY_NEW_TASK)
        // No window open animation; the sheet slides up by itself
        context.startActivity(intent, ActivityOptions.makeCustomAnimation(context, 0, 0).toBundle())
    }
}

class RefreshAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        refreshLock.withLock { refreshTodos(context, glanceId) }
    }
}

// Refreshes run in the background and could overlap, interleaving reminder alarms and widget state
private val refreshLock = Mutex()

/**
 * Force update the todo info after user click
 */
@SuppressLint("ScheduleExactAlarm")
suspend fun refreshTodos(context: Context, glanceId: GlanceId) {
    val appWidgetId = glanceId.appWidgetId()
    val config = WidgetConfig.loadFromPrefs(context, appWidgetId)

    // Update the todos from the file
    TodoRepo.updateTodos(config, appWidgetId)

    // Update the reminder from the todos
    ReminderRepo.update(context, TodoRepo.getTodos(appWidgetId).value, appWidgetId)

    updateAppWidgetState(context, glanceId) { state ->
        for(todo in TodoRepo.getTodos(appWidgetId).value) {
            state[booleanPreferencesKey(todo.id.toString())] = todo.isChecked
        }
        state[refreshedAtKey] = System.currentTimeMillis()
    }

    // Redraw widget
    TodoWidget().update(context, glanceId)
}

suspend fun updateAllWidgets(context: Context) = refreshLock.withLock {
    val manager = GlanceAppWidgetManager(context)
    val widget = TodoWidget()
    val glanceIds = manager.getGlanceIds(widget.javaClass)
    glanceIds.forEach { glanceId ->
        refreshTodos(context, glanceId)
    }
}

class TodoWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodoWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        appWidgetIds.forEach { ReminderRepo.clear(context, it) }
        TodoWidget().removeOnScreenReceiver(context)
        Counter(context, true).reset()
        Counter(context, false).reset()
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)

        when (intent.action) {
            ActionsConstants.START_NOTIFICATION -> ReminderStartReceiver.onReceive(context, intent)
            ActionsConstants.END_NOTIFICATION_CHECK -> {
                ReminderEndReceiver.onReceive(context, intent)
                refreshAsync { updateAllWidgets(context) }
            }
            // The app's own update broadcasts carry no widget ids, so super doesn't route them to onUpdate
            ActionsConstants.UPDATE_WIDGET -> if (!intent.hasExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS)) {
                refreshAsync { updateAllWidgets(context) }
            }
            // Alarms don't survive a reboot; refreshing re-schedules the reminders
            Intent.ACTION_BOOT_COMPLETED -> refreshAsync { updateAllWidgets(context) }
        }
    }

    // Never block the main thread: Glance runs its sessions on it, so runBlocking here deadlocked
    private fun refreshAsync(block: suspend () -> Unit) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                WidgetLogger.error("Widget refresh failed: $e")
            } finally {
                pendingResult.finish()
            }
        }
    }


    // No super: it claims the only goAsync() handle, which refreshAsync needs
    @SuppressLint("MissingSuperCall")
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        TodoWidget().registerOnScreenReceiver(context)
        refreshAsync { updateAllWidgets(context) }
    }

}
