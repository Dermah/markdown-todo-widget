package org.dermah.markdowntodowidget.util

object ActionsConstants {
    const val START_NOTIFICATION     = "org.dermah.markdowntodowidget.ACTION_START_NOTIFICATION"
    const val END_NOTIFICATION_CHECK = "org.dermah.markdowntodowidget.ACTION_END_NOTIFICATION_CHECK"
    const val UPDATE_WIDGET         =  "android.appwidget.action.APPWIDGET_UPDATE"
}
object ExtrasConstants {
    const val NOTIFICATION_TITLE   = "EXTRA_NOTIFICATION_TITLE"
    const val NOTIFICATION_MESSAGE = "EXTRA_NOTIFICATION_MESSAGE"
    const val NOTIFICATION_TODO    = "EXTRA_NOTIFICATION_TODO"
}

object ChannelConstants {
    const val ID = "org.dermah.markdowntodowidget.CHANNEL_REMINDER"
    const val NAME = "Markdown Todo Reminder"
}

object KeysConstants {
    const val TOGGLE_ITEM_KEY = "ToggledItemKey"
}

object PreferencesConstants {
    const val PREFIX = "todoWidget"
    const val WIDGET_CONFIG = "org.dermah.markdowntodowidget.PREFERENCES_WIDGET_CONFIG"

    const val OWN_COUNTER = "org.dermah.markdowntodowidget.PREFERENCES_WIDGET_DEBUG_OWN_COUNTER"
    const val REAL_COUNTER = "org.dermah.markdowntodowidget.PREFERENCES_WIDGET_DEBUG_REAL_COUNTER"

}
