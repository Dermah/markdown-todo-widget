package de.yukigasai.obsidiantodowidget

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import de.yukigasai.obsidiantodowidget.util.WidgetLogger
import java.io.File

// Path of a picked document or folder relative to shared storage, e.g. "Documents/Vault/Note.md".
// The pickers return different kinds of document IDs: "primary:<path>" when browsing storage,
// "raw:<absolute path>" from Downloads, and "<type>:<MediaStore id>" from Recent.
internal fun Context.storagePath(uri: Uri, isFolder: Boolean): String? {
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
internal fun findVaultName(folder: String): String? = findVaultName(folder) { path ->
    // File(parent, child) copes with folder paths saved with or without a leading slash
    File(Environment.getExternalStorageDirectory(), path).exists()
}

internal fun findVaultName(folder: String, exists: (String) -> Boolean): String? {
    var dir = folder.trimEnd('/')
    while (dir.isNotEmpty()) {
        if (exists("$dir/.obsidian")) return dir.substringAfterLast('/')
        dir = dir.substringBeforeLast('/', missingDelimiterValue = "")
    }
    return null
}

// Document URI for a folder or file in shared storage, used as a picker's starting location
internal fun storageDocumentUri(path: String): Uri =
    DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:${path.trim('/')}")
