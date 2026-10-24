package de.yukigasai.obsidiantodowidget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.yukigasai.obsidiantodowidget.ui.theme.ObsidianTodoWidgetTheme
import de.yukigasai.obsidiantodowidget.util.ActionsConstants
import de.yukigasai.obsidiantodowidget.util.WidgetLogger
import java.io.File

class TodoWidgetConfigurationActivity : ComponentActivity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    public override fun onCreate(icicle: Bundle?) {
        super.onCreate(icicle)

        // Find the widget id from the intent.
        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        // If this activity was started with an intent without an app widget ID, just finish.
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        // Set the result to CANCELED.  This will cause the widget host to cancel
        // out of the widget placement if the user presses the back button.
        // Make sure we pass back the original appWidgetId.
        val resultData = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        setResult(RESULT_CANCELED, resultData)

        // Drawn edge to edge (enforced from targetSdk 35); content is padded clear of the system bars
        enableEdgeToEdge()
        val config = WidgetConfig.loadFromPrefs(this, appWidgetId)
        setContent {
            ObsidianTodoWidgetTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    ConfigScreen(config, onSave = ::onWidgetContainerClicked)
                }
            }
        }
    }

    private fun onWidgetContainerClicked(widgetConfig: WidgetConfig) {
        widgetConfig.saveToPrefs(this, appWidgetId)
        // It is the responsibility of the configuration activity to update the app widget

        // Make sure we pass back the original appWidgetId.
        val resultData = Intent(this, TodoWidgetReceiver::class.java)
        resultData.action = ActionsConstants.UPDATE_WIDGET
        resultData.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)

        setResult(RESULT_OK, resultData)

        sendBroadcast(Intent(resultData))
        finish()
    }
}

// Path of a picked document or folder relative to shared storage, e.g. "Documents/Vault/Note.md".
// The pickers return different kinds of document IDs: "primary:<path>" when browsing storage,
// "raw:<absolute path>" from Downloads, and "<type>:<MediaStore id>" from Recent.
private fun Context.storagePath(uri: Uri, isFolder: Boolean): String? {
    val docId = try {
        if (isFolder) DocumentsContract.getTreeDocumentId(uri) else DocumentsContract.getDocumentId(uri)
    } catch (e: IllegalArgumentException) {
        WidgetLogger.warn("Not a document URI: $uri")
        return null
    }
    val root = "${Environment.getExternalStorageDirectory().absolutePath}/"
    return when {
        docId.startsWith("raw:") -> docId.removePrefix("raw:").removePrefix(root)
        uri.authority == "com.android.providers.media.documents" -> {
            val id = docId.substringAfter(':').toLongOrNull() ?: return null
            val fileUri = ContentUris.withAppendedId(MediaStore.Files.getContentUri("external"), id)
            contentResolver.query(fileUri, arrayOf(MediaStore.Files.FileColumns.DATA), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0)?.removePrefix(root) else null
            }
        }
        else -> docId.substringAfter(':')
    }
}

// The vault is the nearest folder at or above the picked one that contains Obsidian's .obsidian folder
private fun findVaultName(folder: String): String? = findVaultName(folder) { path ->
    File("${Environment.getExternalStorageDirectory().absolutePath}$path").exists()
}

internal fun findVaultName(folder: String, exists: (String) -> Boolean): String? {
    var dir = folder.trimEnd('/')
    while (dir.isNotEmpty()) {
        if (exists("$dir/.obsidian")) return dir.substringAfterLast('/')
        dir = dir.substringBeforeLast('/', missingDelimiterValue = "")
    }
    return null
}

@Composable
private fun ConfigScreen(config: WidgetConfig, onSave: (WidgetConfig) -> Unit) {
    var vaultName by remember { mutableStateOf(config.vaultName) }
    var folder by remember { mutableStateOf(config.folder) }
    var fileName by remember { mutableStateOf(config.fileName) }
    var header by remember { mutableStateOf(config.header) }
    var includeSubHeader by remember { mutableStateOf(config.includeSubHeader) }
    var hideDoneTasks by remember { mutableStateOf(config.hideDoneTasks) }
    var addCompletionDate by remember { mutableStateOf(config.addCompletionDate) }
    var taskLimit by remember { mutableStateOf(config.taskLimit.toString()) }

    // Folder picker — sets folder path field
    val context = LocalContext.current
    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val path = result.data?.data?.let { context.storagePath(it, isFolder = true) }
        if (result.resultCode == Activity.RESULT_OK && path != null) {
            folder = "/$path/"
            findVaultName(folder)?.let { vaultName = it }
        } else {
            WidgetLogger.warn("Select Folder Intent resulted in ${result.resultCode}")
        }
    }

    // File picker — sets both folder path and file name fields
    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val path = result.data?.data?.let { context.storagePath(it, isFolder = false) }
        if (result.resultCode == Activity.RESULT_OK && path != null) {
            folder = "/${path.substringBeforeLast("/")}/"
            fileName = path.substringAfterLast("/").removeSuffix(".md")
            findVaultName(folder)?.let { vaultName = it }
        } else {
            WidgetLogger.warn("Select File Intent resulted in ${result.resultCode}")
        }
    }

    Column(
        modifier = Modifier
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(R.string.config_header), style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(4.dp))

        OutlinedTextField(
            value = vaultName,
            onValueChange = { vaultName = it },
            label = { Text(stringResource(R.string.config_vault_name_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        FieldWithButton(
            value = folder,
            onValueChange = { folder = it },
            label = stringResource(R.string.config_folder_path_hint),
            buttonText = stringResource(R.string.config_select_button),
            onClick = {
                folderLauncher.launch(Intent.createChooser(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), "Choose folder"))
            }
        )
        FieldWithButton(
            value = fileName,
            onValueChange = { fileName = it },
            label = stringResource(R.string.config_file_name_hint),
            buttonText = stringResource(R.string.config_browse_button),
            onClick = {
                val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                fileLauncher.launch(Intent.createChooser(i, "Choose markdown file"))
            }
        )
        OutlinedTextField(
            value = header,
            onValueChange = { header = it },
            label = { Text(stringResource(R.string.config_header_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        SwitchRow(
            text = stringResource(R.string.config_sub_header_text),
            checked = includeSubHeader,
            enabled = header.isNotBlank(),
            onCheckedChange = { includeSubHeader = it }
        )
        SwitchRow(
            text = stringResource(R.string.config_hide_done_text),
            checked = hideDoneTasks,
            onCheckedChange = { hideDoneTasks = it }
        )
        SwitchRow(
            text = stringResource(R.string.config_add_completion_date_text),
            checked = addCompletionDate,
            onCheckedChange = { addCompletionDate = it }
        )
        OutlinedTextField(
            value = taskLimit,
            onValueChange = { new -> taskLimit = new.filter { it.isDigit() }.take(3) },
            label = { Text(stringResource(R.string.config_task_limit_hint)) },
            supportingText = { Text(stringResource(R.string.config_task_limit_help)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(4.dp))
        Button(
            onClick = {
                config.vaultName = vaultName
                config.folder = folder
                config.fileName = fileName
                config.header = header
                config.includeSubHeader = includeSubHeader
                config.hideDoneTasks = hideDoneTasks
                config.addCompletionDate = addCompletionDate
                config.taskLimit = taskLimit.toIntOrNull() ?: 0
                onSave(config)
            },
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.config_create_button)) }
    }
}

@Composable
private fun FieldWithButton(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    buttonText: String,
    onClick: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        // Same width for both buttons so the fields beside them line up
        OutlinedButton(
            onClick = onClick,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.padding(start = 12.dp, top = 8.dp).width(104.dp)
        ) {
            Text(buttonText)
        }
    }
}

// The whole row toggles the switch, so the label is a tap target too
@Composable
private fun SwitchRow(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
            modifier = Modifier.weight(1f).padding(end = 16.dp)
        )
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}
