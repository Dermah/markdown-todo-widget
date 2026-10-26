package de.yukigasai.obsidiantodowidget.ui

import android.app.Activity
import android.content.Intent
import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.compose.material3.Checkbox
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import de.yukigasai.obsidiantodowidget.reminder.ReminderTime
import de.yukigasai.obsidiantodowidget.reminder.UpcomingReminder
import de.yukigasai.obsidiantodowidget.reminder.UpcomingReminders
import de.yukigasai.obsidiantodowidget.todo.TodoFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import de.yukigasai.obsidiantodowidget.R
import de.yukigasai.obsidiantodowidget.findVaultName
import de.yukigasai.obsidiantodowidget.storagePath
import de.yukigasai.obsidiantodowidget.updateAllWidgets
import de.yukigasai.obsidiantodowidget.util.AppSettings
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

// The app's main screen: file access, when date-only reminders go off, and the vault folders that
// the widget settings screen offers to pick from
@Composable
fun AppSettingsScreen(hasFileAccess: Boolean, refreshKey: Int, onGrantFileAccess: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var reminderTime by remember { mutableStateOf(AppSettings.defaultReminderTime(context)) }
    var vaults by remember { mutableStateOf(AppSettings.vaults(context)) }
    var pickingTime by remember { mutableStateOf(false) }
    // Reloaded when the app comes back to the front (refreshKey) and after ticking one off
    var upcoming by remember { mutableStateOf<List<UpcomingReminder>?>(null) }
    var reloads by remember { mutableIntStateOf(0) }
    LaunchedEffect(refreshKey, hasFileAccess, reloads) {
        if (hasFileAccess) upcoming = withContext(Dispatchers.IO) { UpcomingReminders.load(context) }
    }

    val vaultLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val path = result.data?.data?.let { context.storagePath(it, isFolder = true) }
        if (result.resultCode == Activity.RESULT_OK && path != null) {
            AppSettings.addVault(context, "/$path/")
            vaults = AppSettings.vaults(context)
        }
    }

    if (pickingTime) {
        TimeDialog(
            title = "Default Reminder Time",
            initial = reminderTime,
            onPicked = {
                AppSettings.setDefaultReminderTime(context, it)
                reminderTime = it
                pickingTime = false
                // Re-schedule existing date-only reminders for the new time
                scope.launch { updateAllWidgets(context) }
            },
            onDismiss = { pickingTime = false }
        )
    }

    Column(
        modifier = Modifier
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Obsidian Todo Widget", style = MaterialTheme.typography.headlineSmall)

        if (!hasFileAccess) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("The widget needs access to all files to read and update your notes.")
                    Button(onClick = onGrantFileAccess, shapes = ButtonDefaults.shapes()) { Text("Grant file access") }
                }
            }
        }

        if (hasFileAccess) {
            SectionTitle("Upcoming reminders")
            val list = upcoming
            when {
                list == null -> {}
                list.isEmpty() -> Text(
                    "No reminders in your widgets' notes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                else -> UpcomingReminderList(
                    reminders = list,
                    onTick = { reminder ->
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                TodoFactory(reminder.config).toggleTodoInFile(reminder.todo.name, reminder.todo.occurrence)
                            }
                            // Redraws the widgets and re-schedules reminders, cancelling this one
                            updateAllWidgets(context)
                            reloads++
                        }
                    }
                )
            }
        }

        SectionTitle("Reminders")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { pickingTime = true }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                Text("Default Reminder Time", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "For task reminders with a date only",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                reminderTime.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        SectionTitle("Vaults")
        Text(
            "Vault folders you add here can be picked in each widget's settings.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        vaults.forEach { folder ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(folder.trimEnd('/').substringAfterLast('/'), style = MaterialTheme.typography.bodyLarge)
                    Text(folder, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (findVaultName(folder) == null) {
                        Text(
                            "No .obsidian folder found here",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                IconButton(onClick = {
                    AppSettings.removeVault(context, folder)
                    vaults = AppSettings.vaults(context)
                }) {
                    Icon(painterResource(R.drawable.close), contentDescription = "Remove vault")
                }
            }
        }
        OutlinedButton(
            onClick = { vaultLauncher.launch(Intent.createChooser(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), "Choose vault folder")) },
            shapes = ButtonDefaults.shapes()
        ) { Text("Add vault") }
    }
}

// Overdue first, then grouped by day ("Today", "Tomorrow", "Fri, 30 Oct")
@Composable
private fun UpcomingReminderList(reminders: List<UpcomingReminder>, onTick: (UpcomingReminder) -> Unit) {
    val context = LocalContext.current
    val now = LocalDateTime.now()
    val groups = reminders.groupBy { reminder ->
        if (reminder.time.dateTime.isBefore(now)) "Overdue"
        else ReminderTime("", reminder.time.dateTime.toLocalDate().atStartOfDay(), hasTime = false).friendly()
    }
    groups.forEach { (day, items) ->
        Text(
            day,
            style = MaterialTheme.typography.labelLarge,
            color = if (day == "Overdue") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
        items.forEach { reminder ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Checkbox(checked = false, onCheckedChange = { onTick(reminder) })
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { openNote(context, reminder) }
                        .padding(vertical = 6.dp)
                ) {
                    Text(reminder.todo.getTodoText(), style = MaterialTheme.typography.bodyLarge)
                    val time = when {
                        day == "Overdue" -> reminder.time.friendly()
                        reminder.time.hasTime -> reminder.time.dateTime.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
                        else -> null
                    }
                    Text(
                        listOfNotNull(time, reminder.noteName).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun openNote(context: Context, reminder: UpcomingReminder) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(reminder.config.getFullObsidianURL())))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "Obsidian isn't installed", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp)
    )
}
