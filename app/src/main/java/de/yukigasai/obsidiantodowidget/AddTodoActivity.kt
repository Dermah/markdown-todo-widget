package de.yukigasai.obsidiantodowidget

import android.appwidget.AppWidgetManager
import android.os.Bundle
import android.view.WindowManager
import android.os.Environment
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.core.view.WindowCompat
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import de.yukigasai.obsidiantodowidget.todo.TodoFactory
import de.yukigasai.obsidiantodowidget.ui.theme.ObsidianTodoWidgetTheme
import de.yukigasai.obsidiantodowidget.util.AppSettings
import de.yukigasai.obsidiantodowidget.util.FsHelper
import kotlinx.coroutines.runBlocking
import java.io.File
import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import de.yukigasai.obsidiantodowidget.reminder.ReminderTime
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

// Panel opened from the widget's plus button; adds a todo to the top of the widget's list
class AddTodoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val config = WidgetConfig.loadFromPrefs(this, appWidgetId)

        // The window covers the screen and draws edge to edge, so the panel can follow the keyboard's
        // animation frame by frame with imePadding; moving a bottom-sized window instead lagged behind
        // the keyboard and left a gap while it rose
        WindowCompat.setDecorFitsSystemWindows(window, false)

        setContent {
            ObsidianTodoWidgetTheme {
                // Taps above the panel close it, like tapping outside a dialog
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) { detectTapGestures { finish() } },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    AddTodoPanel(onDismiss = ::finish, onAdd = { addTodo(config, it) })
                }
            }
        }
        // Set after setContent, which would otherwise reapply the dialog theme's size and margins
        window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
        window.decorView.setPadding(0, 0, 0, 0)
    }

    // Returns an error message, or null when the todo was saved
    private fun addTodo(config: WidgetConfig, text: String): String? {
        val file = File("${Environment.getExternalStorageDirectory().absolutePath}${config.getFullPath()}")
        if (!file.exists()) return "Note not found:\n${file.absolutePath}"

        return try {
            val updated = TodoFactory(config).addTodo(file.readText(), text)
                ?: return "Heading \"${config.header}\" not found in the note"
            FsHelper.overwriteFile(config.getFullPath(), updated)
            // Refresh here rather than by broadcast: the process can be frozen as soon as this
            // activity finishes, which delays a queued broadcast until the app wakes again
            runBlocking { updateAllWidgets(this@AddTodoActivity) }
            null
        } catch (e: Exception) {
            "Could not save the task: ${e.message}"
        }
    }
}

// Adding keeps the panel open: the filled field slides down and away and a fresh one slides in,
// so several tasks can be added in a row. Tapping outside or back closes it.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTodoPanel(onDismiss: () -> Unit, onAdd: (String) -> String?) {
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    // Bumped after each add; each value gets its own text field in AnimatedContent
    var entry by remember { mutableIntStateOf(0) }
    var lastAdded by remember { mutableStateOf("") }
    var lastReminder by remember { mutableStateOf<ReminderTime?>(null) }
    val focusRequester = remember { FocusRequester() }
    // Optional reminder for the next task, picked with the clock button
    var reminder by remember { mutableStateOf<ReminderTime?>(null) }
    var pickingReminder by remember { mutableStateOf(false) }

    val submit = {
        if (text.isNotBlank()) {
            // Written in Obsidian's format, which the reminder code schedules and the widget shows
            // A date without a time reminds at the default reminder time from the app's main screen
            val reminderText = reminder?.let {
                " 📅 ${it.dateTime.format(DateTimeFormatter.ofPattern(if (it.hasTime) "yyyy-MM-dd HH:mm" else "yyyy-MM-dd"))}"
            } ?: ""
            error = onAdd(text.trim() + reminderText)
            if (error == null) {
                lastAdded = text
                lastReminder = reminder
                text = ""
                reminder = null
                entry++
            }
        }
    }

    if (pickingReminder) {
        ReminderPicker(
            initial = reminder,
            onPicked = { reminder = it; pickingReminder = false; focusRequester.requestFocus() },
            onDismiss = { pickingReminder = false; focusRequester.requestFocus() }
        )
    }

    // The theme dims the screen behind the panel. The panel swallows taps so only taps above it
    // close it, and it sits on the keyboard (or the navigation bar while the keyboard is hidden)
    Surface(
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().pointerInput(Unit) { detectTapGestures { } }
    ) { Column(
        modifier = Modifier
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .padding(top = 24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, bottom = 24.dp),
            verticalAlignment = Alignment.Top
        ) {
            AnimatedContent(
                targetState = entry,
                transitionSpec = {
                    // Slides down: the added task drops away and a fresh field comes in from above
                    (slideInVertically { height -> -height } + fadeIn()) togetherWith
                        (slideOutVertically { height -> height } + fadeOut())
                },
                modifier = Modifier.weight(1f),
                label = "task field"
            ) { key ->
                val current = key == entry
                // The reminder chip is part of the sliding entry, so it leaves with its task
                Column {
                    // Material 3 Expressive's rounded, tonally filled text field
                    TextField(
                        value = if (current) text else lastAdded,
                        onValueChange = { if (current) { text = it; error = null } },
                        placeholder = { Text("New task") },
                        singleLine = true,
                        isError = current && error != null,
                        supportingText = error?.takeIf { current }?.let { { Text(it) } },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done
                        ),
                        // Handling Done keeps the keyboard open for the next task
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        shape = TextFieldDefaults.roundedShape,
                        colors = TextFieldDefaults.tonalColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (current) Modifier.focusRequester(focusRequester) else Modifier)
                    )
                    (if (current) reminder else lastReminder)?.let { picked ->
                        InputChip(
                            selected = true,
                            onClick = { if (current) pickingReminder = true },
                            label = { Text(picked.friendly()) },
                            leadingIcon = { Icon(painterResource(R.drawable.schedule), null, Modifier.size(18.dp)) },
                            trailingIcon = {
                                Icon(
                                    painterResource(R.drawable.close), contentDescription = "Remove reminder",
                                    modifier = Modifier.size(18.dp).clickable { if (current) reminder = null }
                                )
                            },
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
                if (current) LaunchedEffect(key) { focusRequester.requestFocus() }
            }
            IconButton(
                onClick = { pickingReminder = true },
                shapes = IconButtonDefaults.shapes(),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Icon(painterResource(R.drawable.schedule), contentDescription = "Set reminder")
            }
            Button(
                onClick = submit,
                shapes = ButtonDefaults.shapes(),
                enabled = text.isNotBlank(),
                modifier = Modifier.padding(top = 4.dp)
            ) { Text("Add") }
        }
    } }
}

// Like the Google Tasks date picker: a compact calendar with an optional "Set time" row. Done without
// a time gives a date-only reminder, which uses the default reminder time.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderPicker(initial: ReminderTime?, onPicked: (ReminderTime) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    // The date picker works in UTC midnight millis
    val dateState = rememberDatePickerState(
        initialSelectedDateMillis = (initial?.dateTime?.toLocalDate() ?: LocalDate.now())
            .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    )
    var time by remember { mutableStateOf(initial?.takeIf { it.hasTime }?.dateTime?.toLocalTime()) }
    var pickingTime by remember { mutableStateOf(false) }

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = dateState.selectedDateMillis != null,
                onClick = {
                    val date = Instant.ofEpochMilli(dateState.selectedDateMillis!!).atZone(ZoneOffset.UTC).toLocalDate()
                    val at = time ?: AppSettings.defaultReminderTime(context)
                    onPicked(ReminderTime("", date.atTime(at), hasTime = time != null))
                }
            ) { Text("Done") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        // DatePickerDialog stacks its content, so lay the picker and the time row out in a column
        Column {
            DatePicker(state = dateState, title = null, headline = null, showModeToggle = false)
            HorizontalDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { pickingTime = true }
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(painterResource(R.drawable.schedule), contentDescription = null)
                val picked = time
                if (picked == null) {
                    Text("Set time", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 16.dp))
                } else {
                    InputChip(
                        selected = false,
                        onClick = { pickingTime = true },
                        label = { Text(picked.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))) },
                        trailingIcon = {
                            Icon(
                                painterResource(R.drawable.close), contentDescription = "Remove time",
                                modifier = Modifier.size(18.dp).clickable { time = null }
                            )
                        },
                        modifier = Modifier.padding(start = 16.dp)
                    )
                }
            }
        }
    }

    if (pickingTime) {
        ReminderTimeDialog(
            initial = time ?: LocalTime.now().plusHours(1).withMinute(0),
            onPicked = { time = it; pickingTime = false },
            onDismiss = { pickingTime = false }
        )
    }
}

// Clock with a keyboard toggle for typing the time instead
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderTimeDialog(initial: LocalTime, onPicked: (LocalTime) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(
        initialHour = initial.hour,
        initialMinute = initial.minute,
        is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    )
    var typing by remember { mutableStateOf(false) }
    TimePickerDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select time") },
        confirmButton = { TextButton(onClick = { onPicked(LocalTime.of(state.hour, state.minute)) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        modeToggleButton = {
            IconButton(onClick = { typing = !typing }) {
                Icon(
                    painterResource(if (typing) R.drawable.schedule else R.drawable.keyboard),
                    contentDescription = if (typing) "Pick on a clock" else "Type the time"
                )
            }
        }
    ) {
        if (typing) TimeInput(state = state) else TimePicker(state = state)
    }
}
