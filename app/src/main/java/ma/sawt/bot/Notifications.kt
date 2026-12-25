package ma.sawt.bot

import android.app.Notification
import android.service.notification.NotificationListenerService

// Reads the current notifications only when asked. Nothing is saved or sent.
class Notifications : NotificationListenerService() {
    companion object { var instance: Notifications? = null }
    override fun onListenerConnected() { instance = this }
    override fun onListenerDisconnected() { instance = null }

    fun summary(): String {
        val items = activeNotifications.orEmpty()
            .filter { !it.isOngoing && it.packageName != packageName }
            .sortedByDescending { it.postTime }
            .mapNotNull {
                val e = it.notification.extras
                val title = e.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
                val text = e.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
                if (title.isEmpty() && text.isEmpty()) null else "$title. $text"
            }
            .distinct().take(5)
        return if (items.isEmpty()) "ما كاين حتى إشعار" else items.joinToString(". ")
    }
}
