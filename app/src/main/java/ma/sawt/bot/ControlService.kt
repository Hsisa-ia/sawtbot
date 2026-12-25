package ma.sawt.bot

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button

class ControlService : AccessibilityService() {
    companion object { var instance: ControlService? = null }
    private var bubble: Button? = null
    var guard = false
    var blocked: String? = null
    private val risky = listOf("send", "envoyer", "ارسال", "صيفط", "commit", "merge", "delete", "remove",
        "supprimer", "حذف", "مسح", "pay", "payer", "buy", "دفع", "شراء", "confirm", "تاكيد", "publish",
        "publier", "post", "نشر", "share", "مشاركه", "call", "appel", "اتصال", "install", "تثبيت", "allow",
        "سماح", "log out", "sign out", "خروج", "transfer", "تحويل")

    override fun onServiceConnected() {
        instance = this
        val b = Button(this).apply {
            text = "🎤"
            textSize = 22f
            setOnClickListener {
                val v = VoiceService.instance
                if (v != null) v.listenOnce()
                else startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            setOnLongClickListener { VoiceService.instance?.toggleContinuous(); true }
        }
        val params = WindowManager.LayoutParams(160, 160,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT)
        params.gravity = Gravity.END or Gravity.CENTER_VERTICAL
        getSystemService(WindowManager::class.java).addView(b, params)
        bubble = b
    }

    private fun nodes(): List<AccessibilityNodeInfo> {
        val out = mutableListOf<AccessibilityNodeInfo>()
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null) return
            out.add(n)
            for (i in 0 until n.childCount) walk(n.getChild(i))
        }
        walk(rootInActiveWindow)
        return out
    }

    private fun label(n: AccessibilityNodeInfo) = Commands.norm("${n.text ?: ""} ${n.contentDescription ?: ""}".trim())

    // text of the current screen for the AI; password fields are left out
    fun screen(): String = nodes().filter { it.isVisibleToUser && !it.isPassword }
        .map { "${it.text ?: ""} ${it.contentDescription ?: ""}".trim().replace("\n", " ").take(60) }
        .filter { it.isNotEmpty() }.distinct().take(80).joinToString("\n")

    fun click(target: String, exact: Boolean = false): Boolean {
        val t = Commands.norm(target)
        if (t.isEmpty()) return false
        val visible = nodes().filter { it.isVisibleToUser }
        val found = visible.firstOrNull { label(it) == t }
            ?: (if (exact) null else visible.firstOrNull { label(it).contains(t) })
            ?: (if (exact) null else soundsLike(visible, t))
            ?: return false
        var n: AccessibilityNodeInfo? = found
        if (guard) {
            val names = label(found) + " " + (found.parent?.let { label(it) } ?: "")
            if (risky.any { names.contains(it) }) { blocked = label(found); return false }
        }
        while (n != null) {
            if (n.isClickable && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            n = n.parent
        }
        val r = Rect()
        found.getBoundsInScreen(r)
        return gesture(r.exactCenterX(), r.exactCenterY(), r.exactCenterX(), r.exactCenterY())
    }

    // Arabic speech against a French/Latin name: accept only if one single name on screen fits
    private fun soundsLike(visible: List<AccessibilityNodeInfo>, target: String): AccessibilityNodeInfo? {
        if (target.none { it in '\u0600'..'\u06FF' }) return null
        val wanted = Names.key(target)
        if (wanted.length < 2) return null
        val matches = visible.filter {
            val shown = it.text?.toString() ?: return@filter false
            shown.length <= 30 && shown.any { c -> c in 'A'..'Z' || c in 'a'..'z' } &&
                (Names.key(shown) == wanted || Names.key(shown.trim().substringBefore(' ')) == wanted)
        }
        return if (matches.map { it.text.toString() }.distinct().size == 1) matches.first() else null
    }

    fun type(value: String): Boolean {
        val field = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: nodes().firstOrNull { it.isEditable } ?: return false
        val args = Bundle()
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
        return field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun paste(): Boolean {
        val field = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: nodes().firstOrNull { it.isEditable } ?: return false
        return field.performAction(AccessibilityNodeInfo.ACTION_PASTE)
    }

    fun scroll(down: Boolean): Boolean {
        val m = resources.displayMetrics
        val x = m.widthPixels / 2f
        val low = m.heightPixels * 0.75f
        val high = m.heightPixels * 0.25f
        return if (down) gesture(x, low, x, high) else gesture(x, high, x, low)
    }

    fun tap(x: Float, y: Float): Boolean {
        if (guard) return false
        val m = resources.displayMetrics
        return gesture(m.widthPixels * x, m.heightPixels * y, m.widthPixels * x, m.heightPixels * y)
    }

    fun swipe(right: Boolean): Boolean {
        val m = resources.displayMetrics
        val y = m.heightPixels / 2f
        val a = m.widthPixels * 0.2f
        val b = m.widthPixels * 0.8f
        return if (right) gesture(a, y, b, y) else gesture(b, y, a, y)
    }

    private fun gesture(x1: Float, y1: Float, x2: Float, y2: Float): Boolean {
        val path = Path().apply { moveTo(x1, y1); lineTo(x2, y2) }
        val stroke = GestureDescription.StrokeDescription(path, 0, 250)
        return dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        bubble?.let { getSystemService(WindowManager::class.java).removeView(it) }
        bubble = null
        instance = null
        return super.onUnbind(intent)
    }
}
