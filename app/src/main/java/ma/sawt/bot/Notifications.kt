package ma.sawt.bot

import android.app.Notification
import android.service.notification.NotificationListenerService

class Notifications : NotificationListenerService() {
    companion object { var instance: Notifications? = null }

    override fun onListenerConnected() { instance = this }
    override fun onListenerDisconnected() { instance = null }

    private val codeWords = Regex("code|otp|verification|رمز|كود", RegexOption.IGNORE_CASE)
    private val digits = Regex("\\d{4,8}|\\d{3}[- ]\\d{3}")

    fun summary(): String {
        val items = activeNotifications
            ?.filter { it.packageName != packageName && it.isClearable &&
                it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 }
            ?.mapNotNull { sbn ->
                val e = sbn.notification.extras
                val title = e.getCharSequence("android.title")?.toString()?.trim()
                val text = e.getCharSequence("android.text")?.toString()?.trim()
                val all = "$title $text"
                when {
                    title.isNullOrEmpty() -> null
                    codeWords.containsMatchIn(all) && digits.containsMatchIn(all) -> "وصلك كود"
                    text.isNullOrEmpty() -> title
                    else -> "$title: $text"
                }
            }
            ?.distinct()?.take(8) ?: emptyList()
        return if (items.isEmpty()) "ما وصلك والو" else "وصلك: " + items.joinToString("، ")
    }
}
