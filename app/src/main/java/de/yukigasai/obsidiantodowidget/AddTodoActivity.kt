package de.yukigasai.obsidiantodowidget

import android.appwidget.AppWidgetManager
import android.os.Bundle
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import de.yukigasai.obsidiantodowidget.todo.TodoFactory
import de.yukigasai.obsidiantodowidget.ui.theme.ObsidianTodoWidgetTheme
import de.yukigasai.obsidiantodowidget.util.FsHelper
import kotlinx.coroutines.runBlocking
import java.io.File

// Bottom sheet opened from the widget's plus button; adds a todo to the top of the widget's list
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

        setContent {
            ObsidianTodoWidgetTheme {
                AddTodoSheet(onDismiss = ::finish, onAdd = { addTodo(config, it) })
            }
        }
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

// A Material 3 modal bottom sheet in its own window; the activity's own window stays empty,
// so the launcher's open animation has nothing to show but the sheet sliding up.
// Adding keeps the sheet open: the filled field slides down and away and a fresh one slides in,
// so several tasks can be added in a row. Tapping outside, back or dragging down closes it.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTodoSheet(onDismiss: () -> Unit, onAdd: (String) -> String?) {
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    // Bumped after each add; each value gets its own text field in AnimatedContent
    var entry by remember { mutableIntStateOf(0) }
    var lastAdded by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val submit = {
        if (text.isNotBlank()) {
            error = onAdd(text.trim())
            if (error == null) {
                lastAdded = text
                text = ""
                entry++
            }
        }
    }

    // The screen is dimmed by the activity window's system dim (see the theme) rather than the
    // sheet's scrim, which belongs to the sheet's window and slid in with it
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        scrimColor = Color.Transparent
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
                OutlinedTextField(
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (current) Modifier.focusRequester(focusRequester) else Modifier)
                )
                if (current) LaunchedEffect(key) { focusRequester.requestFocus() }
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = submit,
                enabled = text.isNotBlank(),
                modifier = Modifier.padding(top = 4.dp)
            ) { Text("Add") }
        }
    }
}
