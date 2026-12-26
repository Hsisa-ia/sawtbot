package ma.sawt.bot

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class Notifications : NotificationListenerService() {
    companion object { var instance: Notifications? = null }

    override fun onListenerConnected() { instance = this }
    override fun onListenerDisconnected() { instance = null }

    fun summary(): String {
        val items = activeNotifications
            ?.filter { it.packageName != packageName && it.isClearable }
            ?.mapNotNull { sbn ->
                val e = sbn.notification.extras
                val title = e.getCharSequence("android.title")?.toString()?.trim()
                val text = e.getCharSequence("android.text")?.toString()?.trim()
                when {
                    title.isNullOrEmpty() -> null
                    text.isNullOrEmpty() -> title
                    else -> "$title: $text"
                }
            }
            ?.distinct()?.take(8) ?: emptyList()
        return if (items.isEmpty()) "ما وصلك والو"
        else "وصلك: " + items.joinToString("، ")
    }
}
