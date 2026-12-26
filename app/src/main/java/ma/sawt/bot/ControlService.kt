package ma.sawt.bot

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button

class ControlService : AccessibilityService() {
    companion object { var instance: ControlService? = null }
    private var bubble: Button? = null
    var guard = false
    var blocked: String? = null
    var allowed: String? = null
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
        val wm = getSystemService(WindowManager::class.java)
        var startX = 0; var startY = 0; var touchX = 0f; var touchY = 0f; var moved = false
        b.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x; startY = params.y
                    touchX = e.rawX; touchY = e.rawY; moved = false
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - touchX; val dy = e.rawY - touchY
                    if (moved || Math.abs(dx) > 20 || Math.abs(dy) > 20) {
                        moved = true
                        b.cancelLongPress()
                        params.x = startX - dx.toInt() // gravity END
                        params.y = startY + dy.toInt()
                        wm.updateViewLayout(b, params)
                    }
                    moved
                }
                MotionEvent.ACTION_UP -> { if (moved) b.isPressed = false; moved }
                else -> false
            }
        }
        wm.addView(b, params)
        bubble = b
    }

    fun pkg(): String = rootInActiveWindow?.packageName?.toString() ?: ""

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

    fun screen(): String = nodes().filter { it.isVisibleToUser && !it.isPassword }
        .map { "${it.text ?: ""} ${it.contentDescription ?: ""}".trim().replace("\n", " ").take(60) }
        .filter { it.isNotEmpty() }.distinct().take(80).joinToString("\n")

    fun readScreen(): String {
        val items = nodes().filter { it.isVisibleToUser && !it.isPassword && it.isClickable }
            .map { "${it.text ?: ""} ${it.contentDescription ?: ""}".trim().replace("\n", " ") }
            .filter { it.length in 2..40 }.distinct().take(15)
        return if (items.isEmpty()) "ما بان ليا والو في الشاشة"
        else "كاين: " + items.joinToString("، ")
    }

    fun click(target: String, exact: Boolean = false): Boolean {
        val t = Commands.norm(target)
        val visible = nodes().filter { it.isVisibleToUser }
        if (t.isEmpty()) { // رموز بحال +
            val symbol = visible.firstOrNull {
                it.text?.toString() == target || it.contentDescription?.toString() == target
            } ?: return false
            return pressNode(symbol)
        }
        val found = visible.firstOrNull { label(it) == t }
            ?: visible.firstOrNull { label(it).startsWith("$t ") || label(it).contains(" $t") }
            ?: (if (exact) null else visible.firstOrNull { label(it).contains(t) })
            ?: (if (exact) null else soundsLike(visible, t))
            ?: return false
        return pressNode(found)
    }

    // الحساب اللي كيكمل وخا هبطتي
    private val seenRows = mutableListOf<String>()
    private var lastPkg: String? = null
    fun resetNumbers() { seenRows.clear() }

    private fun rowLabel(n: AccessibilityNodeInfo): String {
        val parts = mutableListOf<String>()
        fun walk(x: AccessibilityNodeInfo?) {
            if (x == null) return
            x.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { parts.add(it) }
            x.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { parts.add(it) }
            for (i in 0 until x.childCount) walk(x.getChild(i))
        }
        walk(n)
        return Commands.norm(parts.distinct().joinToString(" "))
    }

    // السمية ديال الصف (أول نص فيه)، ما كتبدلش ملي يجي ميساج جديد
    private fun rowKey(n: AccessibilityNodeInfo): String {
        fun first(x: AccessibilityNodeInfo?): String? {
            if (x == null) return null
            x.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
            for (i in 0 until x.childCount) first(x.getChild(i))?.let { return it }
            return null
        }
        return first(n)?.let { Commands.norm(it) } ?: rowLabel(n)
    }

    private fun shortLabels(n: AccessibilityNodeInfo?): List<String> {
        if (n == null) return emptyList()
        val own = listOf(label(n)).filter { it.length in 1..25 }
        return own + (0 until n.childCount).flatMap { shortLabels(n.getChild(it)) }
    }

    private fun bounds(n: AccessibilityNodeInfo): Rect {
        val r = Rect(); n.getBoundsInScreen(r); return r
    }

    private fun visibleRows(): List<AccessibilityNodeInfo> {
        val m = resources.displayMetrics
        val minH = (64 * m.density).toInt()
        return nodes().filter { node ->
            if (!node.isVisibleToUser || !node.isClickable) return@filter false
            val r = bounds(node)
            r.width() > m.widthPixels / 2 && r.height() in minH..m.heightPixels / 4 &&
                r.top > m.heightPixels * 0.12
        }.sortedBy { bounds(it).top }
            .distinctBy { bounds(it).top / 40 }
    }

    // اللي باينين في الشاشة دابا، صفوف ولا مربعات بحال الأنمي
    private fun screenItems(): List<AccessibilityNodeInfo> {
        val m = resources.displayMetrics
        val minH = (48 * m.density).toInt()
        val items = nodes().filter { node ->
            if (!node.isVisibleToUser || !node.isClickable) return@filter false
            val r = bounds(node)
            r.width() > m.widthPixels / 5 && r.height() in minH..(m.heightPixels * 0.45).toInt() &&
                r.top > m.heightPixels * 0.08 && r.bottom < m.heightPixels * 0.97 &&
                rowLabel(node).isNotEmpty()
        }
        // نحيدو اللي داخل في واحد آخر، باش ما يتحسبش جوج مرات
        val outer = items.filter { a ->
            items.none { b -> b !== a && bounds(b).contains(bounds(a)) && bounds(b) != bounds(a) }
        }
        return outer.sortedWith(compareBy(
            { bounds(it).top / (60 * m.density).toInt().coerceAtLeast(1) },
            { bounds(it).left }
        )).distinctBy { rowLabel(it) + bounds(it).top / 40 }
    }

    fun registerRows(): Pair<List<AccessibilityNodeInfo>, List<String>> {
        val p = pkg()
        if (p.isNotEmpty() && p != lastPkg) { seenRows.clear(); lastPkg = p }
        val rows = visibleRows()
        val labels = rows.map { rowKey(it) }
        labels.forEach { if (it.isNotEmpty() && it !in seenRows) seenRows.add(it) }
        return rows to labels
    }

    // "دخل عند 2" في المحادثات: الرقم كيبقى هو هو
    fun clickNth(n: Int): Boolean {
        val (rows, labels) = registerRows()
        val wanted = seenRows.getOrNull(n - 1)
        if (wanted == null) {
            android.widget.Toast.makeText(this,
                "مازال ما شفتش رقم $n، هبط شوية وعاود", android.widget.Toast.LENGTH_LONG).show()
            return false
        }
        val i = labels.indexOf(wanted)
        if (i < 0) {
            android.widget.Toast.makeText(this,
                "رقم $n ما باينش دابا، طلع ولا هبط حتى يبان", android.widget.Toast.LENGTH_LONG).show()
            return false
        }
        return pressNode(rows[i])
    }

    // "دخل 2" في يوتيوب والأنمي والمانغا: غير اللي باينين دابا
    fun clickScreenNth(n: Int): Boolean {
        val items = screenItems()
        val target = items.getOrNull(n - 1)
        if (target == null) {
            android.widget.Toast.makeText(this,
                "باينين غير ${items.size} في الشاشة", android.widget.Toast.LENGTH_LONG).show()
            return false
        }
        return pressNode(target)
    }

    fun screenCount(): Int = screenItems().size

    private fun pressNode(found: AccessibilityNodeInfo): Boolean {
        if (guard) {
            val names = listOf(label(found), found.parent?.let { label(it) } ?: "") + shortLabels(found)
            val hit = names.firstOrNull { name -> risky.any { name.contains(it) } }
            if (hit != null) {
                if (hit != allowed) { blocked = hit; return false }
                allowed = null // التأكيد كيصلح مرة وحدة
            }
        }
        var n: AccessibilityNodeInfo? = found
        while (n != null) {
            if (n.isClickable && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            n = n.parent
        }
        val r = bounds(found)
        return gesture(r.exactCenterX(), r.exactCenterY(), r.exactCenterX(), r.exactCenterY(), 80)
    }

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

    private fun field(): AccessibilityNodeInfo? =
        rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: nodes().firstOrNull { it.isEditable && it.isVisibleToUser }

    fun type(value: String): Boolean {
        val f = field() ?: return false
        f.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        val args = Bundle()
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
        return f.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun paste(): Boolean = field()?.performAction(AccessibilityNodeInfo.ACTION_PASTE) ?: false

    fun scroll(down: Boolean): Boolean {
        registerRows()
        val m = resources.displayMetrics
        val x = m.widthPixels / 2f
        val low = m.heightPixels * 0.75f
        val high = m.heightPixels * 0.25f
        val ok = if (down) gesture(x, low, x, high, 350) else gesture(x, high, x, low, 350)
        if (ok) android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            registerRows()
        }, 800)
        return ok
    }

    // "طلع" في تيك توك والريلز: فيديو آخر
    fun nextVideo(): Boolean {
        val m = resources.displayMetrics
        return gesture(m.widthPixels / 2f, m.heightPixels * 0.75f,
            m.widthPixels / 2f, m.heightPixels * 0.25f, 250)
    }

    fun seek(minutes: Int): Boolean {
        val bar = nodes().firstOrNull {
            it.isVisibleToUser && it.rangeInfo != null && it.rangeInfo.max > 0
        } ?: return false
        val max = bar.rangeInfo.max
        val target = when {
            max > 100000 -> minutes * 60000f
            max > 1000 -> minutes * 60f
            else -> return false
        }
        val args = Bundle()
        args.putFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE, target.coerceAtMost(max))
        return bar.performAction(
            AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.id, args
        )
    }

    fun tap(x: Float, y: Float): Boolean {
        if (guard) return false
        val m = resources.displayMetrics
        return gesture(m.widthPixels * x, m.heightPixels * y, m.widthPixels * x, m.heightPixels * y, 80)
    }

    fun swipe(right: Boolean): Boolean {
        val m = resources.displayMetrics
        val y = m.heightPixels / 2f
        val a = m.widthPixels * 0.2f
        val b = m.widthPixels * 0.8f
        return if (right) gesture(a, y, b, y, 300) else gesture(b, y, a, y, 300)
    }

    private fun gesture(x1: Float, y1: Float, x2: Float, y2: Float, ms: Long): Boolean {
        val path = Path().apply { moveTo(x1, y1); lineTo(x2, y2) }
        val stroke = GestureDescription.StrokeDescription(path, 0, ms)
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
