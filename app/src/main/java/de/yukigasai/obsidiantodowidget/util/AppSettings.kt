package de.yukigasai.obsidiantodowidget.util

import android.content.Context
import androidx.core.content.edit
import java.time.LocalTime

// App-wide settings from the app's main screen, shared by every widget
object AppSettings {
    private const val PREFS = "de.yukigasai.obsidiantodowidget.PREFERENCES_APP"
    private const val DEFAULT_REMINDER_TIME = "defaultReminderTime"
    private const val VAULTS = "vaults"

    // When reminders that have a date but no time go off
    fun defaultReminderTime(context: Context): LocalTime =
        prefs(context).getString(DEFAULT_REMINDER_TIME, null)?.let(LocalTime::parse) ?: LocalTime.of(9, 0)

    fun setDefaultReminderTime(context: Context, time: LocalTime) =
        prefs(context).edit { putString(DEFAULT_REMINDER_TIME, time.toString()) }

    // Vault folders relative to shared storage, e.g. "/Obsidian/obsidian-vaults/Obsidian Vault/"
    fun vaults(context: Context): List<String> =
        prefs(context).getStringSet(VAULTS, emptySet()).orEmpty().sortedBy { it.lowercase() }

    fun addVault(context: Context, folder: String) =
        prefs(context).edit { putStringSet(VAULTS, (vaults(context) + folder).toSet()) }

    fun removeVault(context: Context, folder: String) =
        prefs(context).edit { putStringSet(VAULTS, (vaults(context) - folder).toSet()) }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, 0)
}
