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

    private val handler = Handler(Looper.getMainLooper())
    private var scrolling = false
    fun stopScroll() { scrolling = false }

    private val enter = listOf("دخل", "ادخل", "حل", "افتح", "شغل", "سير", "مشي", "امشي", "روح",
        "زيد", "كمل", "وري", "بين", "جيب", "طلع", "دخلي", "حلي", "شغلي", "سيري")
    private val exit = listOf("خرج", "سد", "حيد", "سكر", "قفل", "خرجي", "سدي")
    private val down = listOf("هبط", "نزل", "كمل", "زيد", "دفع", "هبطي", "دوري")
    private val up = listOf("طلع", "صعد", "رجع لفوق", "زيد لفوق", "دور لفوق")
    private val pressVerbs = listOf("برك", "ضغط", "اضغط", "دوس", "كليكي", "ورك", "ضرب", "خبط",
        "لمس", "اختار", "ختار", "بركي", "دوسي")
    private val searchVerbs = listOf("قلب", "بحث", "حوس", "دور", "فتش", "شوف", "لقى", "لقي")
    private val sendVerbs = listOf("صيفط", "سيفط", "ارسل", "بعث", "دوز", "وصل", "صيفطليه", "صيفطليها")
    private val writeVerbs = listOf("كتب", "اكتب", "وكتب", "كتبليه", "وكتبليه", "كتبليها", "سجل", "دون", "حط")
    private val callVerbs = listOf("عيط", "اتصل", "صوني", "دق", "كلم", "عيطليه", "عيطليها")
    private val backPhrases = listOf("رجع لور", "رجع للوراء", "ولي لور", "عاود رجع", "رجع كيفما كنت",
        "حيد هاد الصفحه", "خرج من هنا", "خرج من هاد البلاصه", "رجعني لور")
    private val homePhrases = listOf("سد هاد التطبيق", "سد هادا", "خرج من هاد التطبيق", "سكر هادا",
        "قفل هاد التطبيق", "حيد هادا", "صافي سد", "سد التطبيق", "خرج من التطبيق", "سير للرييسيه",
        "رجع للرييسيه", "حل الرييسيه")
    private val herePhrases = listOf("دخل هنا", "دخل لهنا", "حل هادا", "افتح هادا", "برك هنا",
        "دخل لهاد البلاصه", "حل هنا", "برك على هادا", "دوس هنا", "كليكي هنا", "اختار هادا", "ختار هادا")
    private val stopPhrases = listOf("حبس", "وقف", "سكت", "صافي", "باراكا", "سالي", "حبس دابا", "وقف هنا")

    private val apps = mapOf(
        "انستغرام" to "instagram", "انستقرام" to "instagram", "انستا" to "instagram", "انستكرام" to "instagram",
        "ديسكورد" to "discord", "واتساب" to "whatsapp", "الواتساب" to "whatsapp", "واتس" to "whatsapp",
        "يوتيوب" to "youtube", "اليوتيوب" to "youtube", "فيسبوك" to "facebook", "الفيسبوك" to "facebook",
        "تيك توك" to "tiktok", "تيكتوك" to "tiktok", "تيليغرام" to "telegram", "تلغرام" to "telegram",
        "سناب" to "snapchat", "سناب شات" to "snapchat", "كروم" to "chrome", "الكاميرا" to "camera",
        "الكاميره" to "camera", "التصاور" to "photos", "الصور" to "photos", "الموسيقى" to "music",
        "الاغاني" to "music", "الخرايط" to "maps", "الخريطه" to "maps", "الاعدادات" to "settings",
        "الضبط" to "settings", "الساعه" to "clock", "المنبه" to "clock", "الحاسبه" to "calculator")

    private val ordinals = mapOf("الاول" to 1, "الثاني" to 2, "التاني" to 2, "الثالث" to 3, "التالت" to 3,
        "الرابع" to 4, "الخامس" to 5, "السادس" to 6, "السابع" to 7, "الثامن" to 8, "التاسع" to 9, "العاشر" to 10,
        "1" to 1, "2" to 2, "3" to 3, "4" to 4, "5" to 5, "6" to 6, "7" to 7, "8" to 8, "9" to 9, "10" to 10,
        "11" to 11, "12" to 12, "13" to 13, "14" to 14, "15" to 15, "16" to 16, "17" to 17, "18" to 18, "19" to 19, "20" to 20,
        "واحد" to 1, "وحده" to 1, "جوج" to 2, "تلاته" to 3, "ثلاثه" to 3, "ربعه" to 4, "اربعه" to 4,
        "خمسه" to 5, "سته" to 6, "سبعه" to 7, "تمنيه" to 8, "ثمانيه" to 8, "تسعود" to 9, "تسعه" to 9, "عشره" to 10)

    private val numberWords = mapOf("وحده" to 1, "جوج" to 2, "تلاته" to 3, "ربعه" to 4, "خمسه" to 5,
        "سته" to 6, "سبعه" to 7, "تمنيه" to 8, "تسعود" to 9, "عشره" to 10, "حداش" to 11, "طناش" to 12,
        "تلطاش" to 13, "ربعطاش" to 14, "خمسطاش" to 15, "سطاش" to 16, "سبعطاش" to 17, "تمنطاش" to 18,
        "تسعطاش" to 19, "عشرين" to 20, "تلاتين" to 30, "ربعين" to 40, "خمسين" to 50, "ستين" to 60)

    private fun numbers(w: List<String>): List<Int> = w.flatMap { word ->
        numberWords[word]?.let { listOf(it) }
            ?: Regex("[0-9]+").findAll(word).mapNotNull { it.value.toIntOrNull() }.toList()
    }

    fun run(s: ControlService, words: List<String>, quiet: Boolean = false): Boolean {
        val w = words.map { norm(it) }
        val all = w.joinToString(" ")
        val first = w[0]
        fun global(a: Int) = s.performGlobalAction(a)

        if (all == "عاود الحساب" || all == "بدا الحساب" || all == "عاود من الاول" || all == "حسب من الاول") {
            s.resetNumbers(); s.registerRows()
            Toast.makeText(s, "بديت الحساب من الأول", Toast.LENGTH_SHORT).show()
            return true
        }

        // "صيفط ليه فين هاد الغبرة": يكتب ويتسنى تقول "صيفط"
        if (first in sendVerbs && w.getOrNull(1) in listOf("ليه", "ليها", "لو", "له", "لها") && w.size > 2) {
            val text = words.drop(2).joinToString(" ")
            if (s.type(text)) Toast.makeText(s, "تأكد من الميساج، وقول «حسيسة صيفط»", Toast.LENGTH_LONG).show()
            else Toast.makeText(s, "ما لقيتش فين نكتب", Toast.LENGTH_LONG).show()
            return true
        }

        val toSomeone = first in sendVerbs && w.size > 1
        val openAndSay = first in enter && w.indices.any { sayLength(w, it) > 0 }
        if (toSomeone || openAndSay) {
            if (!message(s, words, w)) Toast.makeText(s,
                "قول: صيفط ل [سمية مسجلة] [الميساج]", Toast.LENGTH_LONG).show()
            return true
        }

        if (all in stopPhrases) { stopScroll(); return true }
        if (all in backPhrases) return global(AccessibilityService.GLOBAL_ACTION_BACK)
        if (all in homePhrases) return global(AccessibilityService.GLOBAL_ACTION_HOME)
        if (all in herePhrases) return s.tap(0.5f, 0.5f)

        if (all.contains("كبر الشاشه") || all.contains("كبر الفيديو") || all == "الشاشه كامله") {
            val done = listOf("ملء الشاشة", "Fullscreen", "Plein écran", "تكبير").any { s.click(it, true) }
            if (!done) s.tap(0.93f, 0.30f)
            return true
        }
        if (all.contains("صغر الشاشه") || all.contains("صغر الفيديو")) {
            val done = listOf("الخروج من ملء الشاشة", "Exit fullscreen", "تصغير").any { s.click(it, true) }
            if (!done) global(AccessibilityService.GLOBAL_ACTION_BACK)
            return true
        }
        if (all.contains("دقيقه") && (first in enter || first == "دير" || first == "حط")) {
            val m = numbers(w).firstOrNull()
            if (m != null) {
                if (!s.seek(m)) Toast.makeText(s,
                    "ما لقيتش شريط الفيديو، برك على الفيديو هو الأول", Toast.LENGTH_LONG).show()
                return true
            }
        }

        if (all.contains("شنو كاين") || all.contains("شنو بان") || all == "قرا الشاشه") {
            say(s, s.readScreen())
            return true
        }
        if ((all.startsWith("قرا") && all.contains("الاشعارات")) || all == "شنو وصلني") {
            val n = Notifications.instance
            say(s, n?.summary() ?: "شعل صلاحية الإشعارات من البوت")
            return true
        }
        if (all.contains("شحال فالساعه") || all.contains("شحال في الساعه") || all.contains("شحال الوقت")) {
            say(s, "دابا " + SimpleDateFormat("HH:mm", Locale.US).format(Date()))
            return true
        }

        val ok: Boolean = when {
            all == "رجع" || all == "ارجع" || all == "ولي" -> global(AccessibilityService.GLOBAL_ACTION_BACK)
            all.contains("الرييسيه") || all.contains("الرئيسيه") || all in exit -> global(AccessibilityService.GLOBAL_ACTION_HOME)
            all.contains("صور الشاشه") || all.contains("سكرين") -> global(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
            all.contains("سد الشاشه") || all.contains("سد التيليفون") || all.contains("قفل الشاشه") ||
                all.contains("قفل التيليفون") -> global(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
            all.contains("الاشعارات") -> global(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)

            (first == "بقي" || first == "بقا" || first == "خليك") && w.any { it in up } -> autoScroll(s, false)
            (first == "بقي" || first == "بقا" || first == "خليك") && w.any { it in down } -> autoScroll(s, true)
            all in down || all == "هبط شويه" || all == "زيد لتحت" || all == "كمل لتحت" || all == "دفع لتحت" || all == "دور لتحت" -> s.scroll(true)
            all in up || all == "طلع شويه" || all == "زيد لفوق" || all == "دور لفوق" -> s.scroll(false)

            first in callVerbs -> call(s, w.drop(1))
            first == "فيق" || first == "فيقني" || first == "منبه" || first == "صحيني" -> alarm(s, w)
            first == "مؤقت" || first == "موقت" || first == "عداد" -> timer(s, w)
            (first == "سحب" || first == "دور") && all.contains("يمين") -> s.swipe(true)
            (first == "سحب" || first == "دور") && all.contains("يسار") -> s.swipe(false)
            all == "لصق" || all == "لصقو" || all == "حطو" || all == "لصق هنا" -> s.paste()

            all.contains("فيديو") || all.contains("ريلز") || all.contains("ريل") -> reels(s)
            all == "دخل ميساج" || all == "حل ميساج" || all == "دخل الميساجات" || all == "حل الميساجات" -> messages(s)
            all.contains("ستريم") || all.contains("مشاركه الشاشه") -> stream(s)
            all.contains("سيرفر") || all.contains("السيرفر") -> server(s, w)
            all.contains("فويس") -> voice(s, w)

            first in pressVerbs && w.size == 2 && w[1] == "فاليمين" -> s.tap(0.85f, 0.5f)
            first in pressVerbs && w.size == 2 && w[1] == "فاليسار" -> s.tap(0.15f, 0.5f)
            first in pressVerbs && w.size == 2 && w[1] == "فالوسط" -> s.tap(0.5f, 0.5f)
            first in pressVerbs && w.size == 2 && w[1] == "الفوق" -> s.tap(0.5f, 0.2f)
            first in pressVerbs && w.size == 2 && w[1] == "التحت" -> s.tap(0.5f, 0.8f)

            all.contains("الصوت") -> volume(s, !(first.startsWith("نقص") || first.startsWith("هبط") || first.startsWith("صغر") || first.startsWith("سكت")))
            all.contains("الضو") || all.contains("الفلاش") -> torch(s, !(first.startsWith("طف") || first.startsWith("سد") || first.startsWith("حبس")))
            all in sendVerbs -> listOf("ارسال", "send", "envoyer", "إرسال").any { s.click(it, true) }
            first in writeVerbs ->
                s.type(words.drop(if (w.getOrNull(1) in listOf("ليه", "ليها", "لو", "له", "لها", "هنا")) 2 else 1).joinToString(" "))
            first in pressVerbs ->
                press(s, words.drop(if (w.getOrNull(1) in listOf("علي", "على")) 2 else 1).joinToString(" "))
            first in searchVerbs && all.contains("علي ") -> searchIn(s, all)
            first in enter -> go(s, w.drop(1))
            else -> false
        }
        if (!ok && !quiet) Toast.makeText(s, "ما قدرتش: $all", Toast.LENGTH_SHORT).show()
        return ok
    }

    private fun autoScroll(s: ControlService, down: Boolean): Boolean {
        scrolling = true
        fun step() {
            if (!scrolling) return
            s.scroll(down)
            handler.postDelayed({ step() }, 3000)
        }
        step()
        return true
    }

    private fun reels(s: ControlService): Boolean =
        listOf("Reels", "ريلز", "المقاطع").any { s.click(it, true) } || s.tap(0.5f, 0.93f)

    private fun messages(s: ControlService): Boolean =
        listOf("الرسائل", "Messages", "Direct", "الميساجات").any { s.click(it, true) } || s.tap(0.92f, 0.07f)

    private fun stream(s: ControlService): Boolean {
        val ok = listOf("مشاركة الشاشة", "Share screen", "Stream", "Go Live", "بدء البث", "Share Your Screen")
            .any { s.click(it, true) }
        if (ok) handler.postDelayed({
            listOf("Start now", "ابدأ الآن", "Start streaming", "Go live", "بدء")
                .any { s.click(it, true) }
        }, 1500)
        return ok
    }

    private fun server(s: ControlService, w: List<String>): Boolean {
        val i = w.indexOfFirst { it == "سيرفر" || it == "السيرفر" || it == "لسيرفر" || it == "للسيرفر" }
        val name = if (i >= 0) w.drop(i + 1).joinToString(" ") else ""
        if (name.isEmpty()) {
            Toast.makeText(s, "قول سمية السيرفر", Toast.LENGTH_SHORT).show()
            return true
        }
        if (!s.click(name)) Toast.makeText(s, "ما لقيتش سيرفر: $name", Toast.LENGTH_LONG).show()
        return true
    }

    private fun voice(s: ControlService, w: List<String>): Boolean {
        val name = w.dropWhile { it in enter || it == "فويس" || it == "ل" || it == "عند" }.joinToString(" ")
        if (name.isEmpty() || name == "الاول" || name == "شي") return s.click("فويس", true) || s.click("Voice", true)
        return s.click(name)
    }

    private fun searchIn(s: ControlService, all: String): Boolean {
        var q = all.substringAfter("علي ").trim()
        val where = when {
            q.endsWith(" في يوتيوب") || q.endsWith(" فاليوتيوب") -> "youtube"
            q.endsWith(" في انستغرام") || q.endsWith(" فالانستغرام") -> "instagram"
            q.endsWith(" في تيك توك") || q.endsWith(" فالتيك توك") -> "tiktok"
            else -> "google"
        }
        q = q.replace(Regex(" (في|فال|في ال)(يوتيوب|انستغرام|تيك توك)$"), "").trim()
        if (q.isEmpty()) return false
        if (where == "youtube")
            return open(s, Intent(Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(q))))
        if (where == "google")
            return open(s, Intent(Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/search?q=" + Uri.encode(q))))
        if (!go(s, listOf(if (where == "instagram") "انستغرام" else "تيكتوك"))) return false
        handler.postDelayed({
            val found = listOf("بحث", "Search", "Rechercher").any { s.click(it, true) }
            if (!found) s.tap(if (where == "instagram") 0.3f else 0.9f, if (where == "instagram") 0.93f else 0.07f)
            handler.postDelayed({ s.type(q) }, 1200)
        }, 2000)
        return true
    }

    private fun press(s: ControlService, target: String): Boolean {
        val n = norm(target)
        ordinals[n]?.let { return s.clickNth(it) }
        val shown = s.getSharedPreferences("links", Context.MODE_PRIVATE).all.entries
            .firstOrNull { norm(it.key) == n }?.value?.toString()
        return s.click(if (shown != null && !shown.contains("://")) shown else target)
    }

    private fun sayLength(w: List<String>, i: Int): Int = when {
        w[i] in listOf("وقوليه", "وقولها", "وقول-ليه", "وكتب", "وكتبليه") -> 1
        w[i] == "وقول" && w.getOrNull(i + 1) in listOf("ليه", "ليها", "لو", "له", "لها") -> 2
        else -> 0
    }

    private fun message(s: ControlService, words: List<String>, w: List<String>): Boolean {
        var start = 1
        while (w.getOrNull(start) in listOf("ميساج", "مساج", "رساله", "ل", "لعند", "عند", "محادثه", "ديال", "مع")) start++
        if (start >= w.size) return false
        val saved = s.getSharedPreferences("links", Context.MODE_PRIVATE).all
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

    private fun typeWhenReady(s: ControlService, text: String, tries: Int) {
        handler.postDelayed({
            if (s.type(text)) Toast.makeText(s, "تأكد من الميساج، وقول «حسيسة صيفط»", Toast.LENGTH_LONG).show()
            else if (tries > 1) typeWhenReady(s, text, tries - 1)
            else Toast.makeText(s, "ما لقيتش فين نكتب", Toast.LENGTH_LONG).show()
        }, 1500)
    }

    private fun say(c: Context, text: String) {
        val v = VoiceService.instance
        if (v != null) v.say(text) else Toast.makeText(c, text, Toast.LENGTH_LONG).show()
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
        if (found.isEmpty() || found.map { it.first }.distinct().size > 1) return false
        return dial(found.first().second)
    }

    private fun go(s: ControlService, words: List<String>): Boolean {
        var target = words
        while (target.size > 1 && target[0] in listOf("عند", "ل", "لعند", "محادثه", "المحادثه", "ديال", "مع", "لينا", "ليا")) target = target.drop(1)
        val name = target.joinToString(" ")
        if (name.isEmpty()) return false
        ordinals[name]?.let { return s.clickNth(it) }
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
