package de.yukigasai.obsidiantodowidget.util

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import de.yukigasai.obsidiantodowidget.TodoWidgetReceiver

// Refreshes the widgets when a note changes on disk, e.g. after editing it in Obsidian or a sync.
// A content-trigger job fires from MediaStore changes, even when the app process is not running.
// A FileObserver was tried as well, but did not reliably see writes from other apps on a real phone.
object NoteChangeWatcher {
    // Logcat only: WidgetLogger writes files, which would retrigger the job in a loop
    const val TAG = "NoteChangeWatcher"
    private const val JOB_ID = 4711

    fun scheduleJob(context: Context) {
        val job = JobInfo.Builder(JOB_ID, ComponentName(context, NoteChangeJobService::class.java))
            .addTriggerContentUri(JobInfo.TriggerContentUri(
                MediaStore.Files.getContentUri("external"),
                JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS
            ))
            .setTriggerContentUpdateDelay(500)
            .setTriggerContentMaxDelay(2000)
            .build()
        context.getSystemService(JobScheduler::class.java).schedule(job)
    }
}

class NoteChangeJobService : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        val changes = params.triggeredContentUris
        Log.i(NoteChangeWatcher.TAG, "Job triggered by ${changes?.size ?: "many"} changes")
        if (changes == null || changes.any { isNote(it) }) {
            val intent = Intent(this, TodoWidgetReceiver::class.java)
            intent.action = ActionsConstants.UPDATE_WIDGET
            sendBroadcast(intent)
        }
        // Content-trigger jobs only fire once, so schedule the next one
        NoteChangeWatcher.scheduleJob(this)
        return false
    }

    override fun onStopJob(params: JobParameters): Boolean = false

    // Ignore photos, downloads and the widget's own log files
    // A change can also be reported for a whole collection (e.g. content://media/external), which
    // can't be queried and threw, crashing the app; refresh then, as any file may have changed
    private fun isNote(uri: Uri): Boolean {
        val columns = arrayOf(MediaStore.Files.FileColumns.DATA)
        return try {
            contentResolver.query(uri, columns, null, null, null)?.use {
                it.moveToFirst() && it.getString(0)?.endsWith(".md") == true
            } ?: false
        } catch (e: Exception) {
            Log.i(NoteChangeWatcher.TAG, "Can't look up $uri (${e.message}), refreshing anyway")
            true
        }
    }
}
