package de.yukigasai.obsidiantodowidget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import de.yukigasai.obsidiantodowidget.databinding.ActivityWidgetConfigureBinding
import de.yukigasai.obsidiantodowidget.util.ActionsConstants
import de.yukigasai.obsidiantodowidget.util.WidgetLogger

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

        // Drawn edge to edge (enforced from targetSdk 35); the layout's fitsSystemWindows keeps it clear of the bars
        enableEdgeToEdge()
        val binding = ActivityWidgetConfigureBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val config = WidgetConfig.loadFromPrefs(this, appWidgetId)

        binding.etConfigVaultName.setText(config.vaultName)
        binding.etConfigFolderPath.setText(config.folder)
        binding.etConfigFileName.setText(config.fileName)
        binding.switchConfigHideDone.isChecked = config.hideDoneTasks
        binding.switchConfigAddCompletionDate.isChecked = config.addCompletionDate
        binding.etConfigHeader.setText(config.header)
        binding.switchConfigIncludeSubHeader.isClickable = binding.etConfigHeader.text.isNotBlank()
        binding.switchConfigIncludeSubHeader.isActivated = binding.etConfigHeader.text.isNotBlank()
        binding.switchConfigIncludeSubHeader.isEnabled = binding.etConfigHeader.text.isNotBlank()
        binding.switchConfigIncludeSubHeader.isChecked = config.includeSubHeader

        // Folder picker — sets folder path field
        val folderLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val url = "/${result.data?.data?.path?.split(":")?.last()?.replace("/storage/emulated/0/", "")}/"
                binding.etConfigFolderPath.setText(url)
            } else {
                WidgetLogger.warn("Select Folder Intent resulted in ${result.resultCode}")
            }
        }

        // File picker — sets both folder path and file name fields
        val fileLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val path = result.data?.data?.path?.split(":")?.last()
                    ?: return@registerForActivityResult
                val folderPath = "/${path.substringBeforeLast("/")}/"
                val fileName = path.substringAfterLast("/").removeSuffix(".md")
                binding.etConfigFolderPath.setText(folderPath)
                binding.etConfigFileName.setText(fileName)
            } else {
                WidgetLogger.warn("Select File Intent resulted in ${result.resultCode}")
            }
        }

        binding.btnConfigSelectFolder.setOnClickListener {
            val i = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
            folderLauncher.launch(Intent.createChooser(i, "Choose folder"))
        }

        binding.btnConfigSelectFile.setOnClickListener {
            val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
            fileLauncher.launch(Intent.createChooser(i, "Choose markdown file"))
        }

        binding.etConfigHeader.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable) {
                binding.switchConfigIncludeSubHeader.isClickable = s.isNotBlank()
                binding.switchConfigIncludeSubHeader.isActivated = s.isNotBlank()
                binding.switchConfigIncludeSubHeader.isEnabled = s.isNotBlank()
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        binding.btnConfigCreate.setOnClickListener {
            config.vaultName = binding.etConfigVaultName.text.toString()
            config.folder = binding.etConfigFolderPath.text.toString()
            config.fileName = binding.etConfigFileName.text.toString()
            config.hideDoneTasks = binding.switchConfigHideDone.isChecked
            config.addCompletionDate = binding.switchConfigAddCompletionDate.isChecked
            config.header = binding.etConfigHeader.text.toString()
            config.includeSubHeader = binding.switchConfigIncludeSubHeader.isChecked
            onWidgetContainerClicked(config)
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
