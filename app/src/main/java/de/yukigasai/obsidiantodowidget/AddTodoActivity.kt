package de.yukigasai.obsidiantodowidget

import android.appwidget.AppWidgetManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import de.yukigasai.obsidiantodowidget.todo.TodoFactory
import de.yukigasai.obsidiantodowidget.util.FsHelper
import kotlinx.coroutines.runBlocking
import java.io.File

// Dialog opened from the widget's plus button; adds a todo to the top of the widget's list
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
            val context = LocalContext.current
            val dark = isSystemInDarkTheme()
            val colorScheme = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                    if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                dark -> darkColorScheme()
                else -> lightColorScheme()
            }
            MaterialTheme(colorScheme = colorScheme) {
                AddTodoDialog(onDismiss = ::finish, onAdd = { addTodo(config, it) })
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

@OptIn(ExperimentalMaterial3Api::class) // OutlinedTextField is experimental in this Material3 version
@Composable
private fun AddTodoDialog(onDismiss: () -> Unit, onAdd: (String) -> String?) {
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val focusRequester = remember { FocusRequester() }

    val submit = {
        if (text.isNotBlank()) {
            error = onAdd(text.trim())
            if (error == null) onDismiss()
        }
    }

    // Drawn directly in the activity's floating window, so the launcher's open animation zooms this card
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 6.dp) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text("New task", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { text = it; error = null },
                singleLine = true,
                isError = error != null,
                supportingText = error?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
            )
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.align(Alignment.End)) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                TextButton(onClick = submit, enabled = text.isNotBlank()) { Text("Add") }
            }
        }
    }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }
}
