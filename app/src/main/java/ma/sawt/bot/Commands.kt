package ma.sawt.bot

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.Manifest
import android.content.pm.PackageManager
import android.provider.AlarmClock
import android.provider.ContactsContract
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast

object Commands {
    fun norm(s: String): String = s.lowercase()
        .replace(Regex("[\\u064B-\\u0652\\u0640]"), "")
        .replace(Regex("[أإآ]"), "ا").replace('ة', 'ه').replace('ى', 'ي')
        .replace(Regex("[.,!?؟،]"), "").trim()

    private val apps = mapOf(
        "انستغرام" to "instagram", "انستقرام" to "instagram", "انستا" to "instagram", "انستكرام" to "instagram",
        "ديسكورد" to "discord", "واتساب" to "whatsapp", "الواتساب" to "whatsapp", "واتس" to "whatsapp",
        "يوتيوب" to "youtube", "اليوتيوب" to "youtube", "فيسبوك" to "facebook", "الفيسبوك" to "facebook",
        "تيك توك" to "tiktok", "تيكتوك" to "tiktok", "تيليغرام" to "telegram", "تلغرام" to "telegram",
        "سناب" to "snapchat", "سناب شات" to "snapchat", "كروم" to "chrome", "الكاميرا" to "camera")

    fun run(s: ControlService, words: List<String>, quiet: Boolean = false): Boolean {
        val w = words.map { norm(it) }
        val all = w.joinToString(" ")
        val first = w[0]
        val rest = words.drop(1).joinToString(" ")
        fun global(a: Int) = s.performGlobalAction(a)

        // message commands come first, so words inside the message are not read as commands
        val toSomeone = first == "صيفط" && w.size > 1
        val openAndSay = first in listOf("دخل", "سير", "مشي", "امشي", "ادخل") &&
            w.indices.any { sayLength(w, it) > 0 }
        if (toSomeone || openAndSay) {
            if (!message(s, words, w)) Toast.makeText(s,
                "قول: صيفط ل [سمية مسجلة] [الميساج]", Toast.LENGTH_LONG).show()
            return true
        }

        if (all.startsWith("قرا") && all.contains("الاشعارات")) {
            val n = Notifications.instance
            say(s, n?.summary() ?: "شعل صلاحية الإشعارات من البوت")
            return true
        }
        if (all.contains("شحال فالساعه") || all.contains("شحال في الساعه")) {
            say(s, "دابا " + SimpleDateFormat("HH:mm", Locale.US).format(Date()))
            return true
        }

        val ok: Boolean = when {
            all == "رجع" || all == "ارجع" -> global(AccessibilityService.GLOBAL_ACTION_BACK)
            all.contains("الرييسيه") || all.contains("الرئيسيه") || all == "خرج" -> global(AccessibilityService.GLOBAL_ACTION_HOME)
            all.contains("الاشعارات") -> global(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
            all.contains("صور الشاشه") -> global(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
            all.contains("سد الشاشه") || all.contains("سد التيليفون") -> global(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
            all == "هبط" || all == "نزل" -> s.scroll(true)
            all == "طلع" -> s.scroll(false)
            first == "عيط" || first == "اتصل" -> call(s, w.drop(1))
            first == "فيق" || first == "فيقني" || first == "منبه" -> alarm(s, w)
            first == "مؤقت" || first == "موقت" -> timer(s, w)
            first == "سحب" && all.contains("يمين") -> s.swipe(true)
            first == "سحب" && all.contains("يسار") -> s.swipe(false)
            all == "لصق" || all == "لصقو" -> s.paste()
            first == "برك" && w.size == 2 && w[1] == "فاليمين" -> s.tap(0.85f, 0.5f)
            first == "برك" && w.size == 2 && w[1] == "فاليسار" -> s.tap(0.15f, 0.5f)
            first == "برك" && w.size == 2 && w[1] == "فالوسط" -> s.tap(0.5f, 0.5f)
            first == "برك" && w.size == 2 && w[1] == "الفوق" -> s.tap(0.5f, 0.2f)
            first == "برك" && w.size == 2 && w[1] == "التحت" -> s.tap(0.5f, 0.8f)
            all.contains("الصوت") -> volume(s, !(first.startsWith("نقص") || first.startsWith("هبط")))
            all.contains("الضو") -> torch(s, !first.startsWith("طف"))
            all == "صيفط" || all == "ارسل" -> listOf("ارسال", "send", "envoyer").any { s.click(it, true) }
            first in listOf("كتب", "اكتب", "وكتب", "كتبليه", "وكتبليه") ->
                s.type(words.drop(if (w.getOrNull(1) in listOf("ليه", "ليها", "لو", "له", "لها")) 2 else 1).joinToString(" "))
            first == "برك" || first == "ورك" || first == "اضغط" ->
                press(s, words.drop(if (w.getOrNull(1) == "علي") 2 else 1).joinToString(" "))
            first == "قلب" && all.contains("علي ") -> search(s, all.contains("يوتيوب"), all.substringAfter("علي "))
            first in listOf("دخل", "حل", "افتح", "سير", "مشي", "امشي", "ادخل") -> go(s, w.drop(1))
            else -> false
        }
        if (!ok && !quiet) Toast.makeText(s, "ما قدرتش: $all", Toast.LENGTH_SHORT).show()
        return ok
    }

    // a saved value that is not a link is the name as it appears on screen (ايمن -> Ayman)
    private fun press(s: ControlService, target: String): Boolean {
        val shown = s.getSharedPreferences("links", Context.MODE_PRIVATE).all.entries
            .firstOrNull { norm(it.key) == norm(target) }?.value?.toString()
        return s.click(if (shown != null && !shown.contains("://")) shown else target)
    }

    // number of words in the "tell him" phrase starting at i, or 0
    private fun sayLength(w: List<String>, i: Int): Int = when {
        w[i] in listOf("وقوليه", "وقولها", "وقول-ليه", "وكتب", "وكتبليه") -> 1
        w[i] == "وقول" && w.getOrNull(i + 1) in listOf("ليه", "ليها", "لو", "له", "لها") -> 2
        w[i] == "وكتب" -> 1
        else -> 0
    }

    private fun message(s: ControlService, words: List<String>, w: List<String>): Boolean {
        var start = 1
        while (w.getOrNull(start) in listOf("ميساج", "مساج", "رساله", "ل", "لعند", "عند", "محادثه", "ديال", "مع")) start++
        if (start >= w.size) return false

        val saved = s.getSharedPreferences("links", Context.MODE_PRIVATE).all
        // longest saved name first, so that two-word names win
        for (entry in saved.entries.sortedByDescending { it.key.length }) {
            val name = norm(entry.key).split(" ")
            val end = start + name.size
            if (end > w.size) continue
            val said = w.subList(start, end).joinToString(" ")
            val wanted = name.joinToString(" ")
            if (said != wanted && said != "ل$wanted") continue

            var from = end
            if (from < w.size && sayLength(w, from) > 0) from += sayLength(w, from)
            val text = words.drop(from).joinToString(" ")
            if (!open(s, Intent(Intent.ACTION_VIEW, Uri.parse(entry.value.toString())))) return false
            if (text.isNotEmpty()) typeWhenReady(s, text, 6)
            return true
        }
        return false
    }

    // the chat takes a moment to open: try several times, and never send by itself
    private fun typeWhenReady(s: ControlService, text: String, tries: Int) {
        Handler(Looper.getMainLooper()).postDelayed({
            if (s.type(text)) Toast.makeText(s, "تأكد من الميساج، وقول «صيفط»", Toast.LENGTH_LONG).show()
            else if (tries > 1) typeWhenReady(s, text, tries - 1)
            else Toast.makeText(s, "ما لقيتش فين نكتب", Toast.LENGTH_LONG).show()
        }, 1500)
    }

    private fun say(c: Context, text: String) {
        val v = VoiceService.instance
        if (v != null) v.say(text) else Toast.makeText(c, text, Toast.LENGTH_LONG).show()
    }

    private val numberWords = mapOf("وحده" to 1, "جوج" to 2, "تلاته" to 3, "ربعه" to 4, "خمسه" to 5,
        "سته" to 6, "سبعه" to 7, "تمنيه" to 8, "تسعود" to 9, "عشره" to 10)

    private fun numbers(w: List<String>): List<Int> = w.flatMap { word ->
        numberWords[word]?.let { listOf(it) }
            ?: Regex("[0-9]+").findAll(word).mapNotNull { it.value.toIntOrNull() }.toList()
    }

    private fun alarm(c: Context, w: List<String>): Boolean {
        val n = numbers(w)
        val hour = n.getOrNull(0) ?: return false
        val minute = n.getOrNull(1) ?: if (w.contains("ونص")) 30 else 0
        if (hour !in 0..23 || minute !in 0..59) return false
        val ok = open(c, Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, hour)
            .putExtra(AlarmClock.EXTRA_MINUTES, minute))
        if (ok) say(c, "المنبه مع $hour و $minute")
        return ok
    }

    private fun timer(c: Context, w: List<String>): Boolean {
        val n = numbers(w).firstOrNull() ?: return false
        val seconds = if (w.any { it.startsWith("ثاني") }) n else n * 60
        if (seconds !in 1..86400) return false
        return open(c, Intent(AlarmClock.ACTION_SET_TIMER)
            .putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true))
    }

    // opens the dialer with the number filled in: the user presses the call button
    private fun call(c: Context, words: List<String>): Boolean {
        var target = words
        while (target.size > 1 && target[0] in listOf("ل", "علي", "لعند")) target = target.drop(1)
        val name = target.joinToString(" ")
        if (name.isEmpty()) return false
        fun dial(number: String) = open(c, Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number))))
        if (name.all { it.isDigit() || it == ' ' || it == '+' }) return dial(name.replace(" ", ""))
        if (c.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return false

        val phone = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val columns = arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER)
        val all = mutableListOf<Pair<String, String>>()
        c.contentResolver.query(phone, columns, null, null, null)?.use {
            while (it.moveToNext()) {
                val shown = it.getString(0) ?: continue
                val number = it.getString(1) ?: continue
                all.add(shown to number)
            }
        }
        val wanted = listOf(name, name.removePrefix("ل"))
        var found = all.filter { norm(it.first) in wanted }
        if (found.isEmpty()) {
            val keys = wanted.map { Names.key(it) }.filter { it.length >= 2 }
            found = all.filter { Names.key(it.first) in keys }
        }
        // two different people with a similar name: do not guess
        if (found.isEmpty() || found.map { it.first }.distinct().size > 1) return false
        return dial(found.first().second)
    }

    private fun go(s: ControlService, words: List<String>): Boolean {
        var target = words
        while (target.size > 1 && target[0] in listOf("عند", "ل", "لعند", "محادثه", "المحادثه", "ديال", "مع")) target = target.drop(1)
        val name = target.joinToString(" ")
        if (name.isEmpty()) return false

        val saved = s.getSharedPreferences("links", Context.MODE_PRIVATE).all
            .entries.firstOrNull { norm(it.key) == name || "ل" + norm(it.key) == name }
        if (saved != null) return open(s, Intent(Intent.ACTION_VIEW, Uri.parse(saved.value.toString())))

        val bare = name.removePrefix("ال")
        val wanted = apps[name] ?: apps[bare] ?: apps[name.removePrefix("ل")] ?: bare
        val pm = s.packageManager
        val launchers = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        val app = launchers.firstOrNull { norm(it.loadLabel(pm).toString()) == wanted }
            ?: launchers.firstOrNull { wanted.length > 2 && norm(it.loadLabel(pm).toString()).contains(wanted) }
        if (app != null) {
            val intent = pm.getLaunchIntentForPackage(app.activityInfo.packageName) ?: return false
            return open(s, intent)
        }
        return s.click(name)
    }

    private fun open(c: Context, i: Intent): Boolean = try {
        c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    } catch (e: Exception) { false }

    private fun search(c: Context, youtube: Boolean, q: String): Boolean {
        val base = if (youtube) "https://www.youtube.com/results?search_query=" else "https://www.google.com/search?q="
        return open(c, Intent(Intent.ACTION_VIEW, Uri.parse(base + Uri.encode(q))))
    }

    private fun volume(c: Context, up: Boolean): Boolean {
        val audio = c.getSystemService(AudioManager::class.java)
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,
            if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
        return true
    }

    private fun torch(c: Context, on: Boolean): Boolean = try {
        val cm = c.getSystemService(CameraManager::class.java)
        val id = cm.cameraIdList.first { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
        cm.setTorchMode(id, on); true
    } catch (e: Exception) { false }
}
