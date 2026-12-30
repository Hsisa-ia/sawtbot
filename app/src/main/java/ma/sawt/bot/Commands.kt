package ma.sawt.bot

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.accessibilityservice.AccessibilityService
import android.widget.Toast

object Commands {
    private val handler = Handler(Looper.getMainLooper())

    fun norm(text: String): String {
        var s = text.lowercase()
        val digits = mapOf('٠' to '0', '١' to '1', '٢' to '2', '٣' to '3', '٤' to '4',
            '٥' to '5', '٦' to '6', '٧' to '7', '٨' to '8', '٩' to '9')
        s = s.map { digits[it] ?: it }.joinToString("")
        s = s.replace(Regex("[ًٌٍَُِّْٰ]"), "")
        s = s.replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
            .replace('ة', 'ه').replace('ى', 'ي').replace('ؤ', 'و').replace('ئ', 'ي')
        s = s.replace(Regex("[^\\p{L}\\p{N} ]"), " ")
        return s.replace(Regex("\\s+"), " ").trim()
    }

    private val numberWords = mapOf(
        "واحد" to 1, "جوج" to 2, "ثلاثه" to 3, "تلاته" to 3, "ربعه" to 4, "اربعه" to 4,
        "خمسه" to 5, "سته" to 6, "سبعه" to 7, "ثمانيه" to 8, "تمنيه" to 8, "تسعه" to 9,
        "عشره" to 10, "حداش" to 11, "طناش" to 12
    )

    private fun number(w: List<String>): Int? =
        w.firstNotNullOfOrNull { it.toIntOrNull() ?: numberWords[it] }

    // السمية كيفما كتقولها، والسمية كيفما باينة في الشاشة
    private val apps = mapOf(
        "انستغرام" to listOf("Instagram"), "انستا" to listOf("Instagram"),
        "واتساب" to listOf("WhatsApp"), "واتس" to listOf("WhatsApp"),
        "تيك توك" to listOf("TikTok"), "تيكتوك" to listOf("TikTok"),
        "كاب كات" to listOf("CapCut"), "كابكات" to listOf("CapCut"),
        "لارك" to listOf("Lark Player", "LarkPlayer"),
        "يوتيوب" to listOf("YouTube"),
        "فيسبوك" to listOf("Facebook"), "فايسبوك" to listOf("Facebook"),
        "شاريتا" to listOf("SHAREit", "Shareta"),
        "تيليغرام" to listOf("Telegram"), "تليغرام" to listOf("Telegram"),
        "زارشيفر" to listOf("ZArchiver"), "ارشيفر" to listOf("ZArchiver"),
        "بلاي غيمز" to listOf("Play Games"),
        "فري فاير" to listOf("Free Fire MAX", "Free Fire"),
        "اوكسيد" to listOf("Oxide"),
        "امونغ اس" to listOf("Among Us"), "امونج اس" to listOf("Among Us"),
        "من المحتال" to listOf("من المحتال"),
        "انمي سلاير" to listOf("Anime Slayer"),
        "انمي ويتشر" to listOf("Anime Witcher"),
        "مانغا" to listOf("Mangamello", "MangaMello"), "مانغاميلو" to listOf("Mangamello"),
        "حسيسه" to listOf("حسيسة"), "حسيسه اي اي" to listOf("حسيسة IA"),
        "حسيسه ترجمه" to listOf("حسيسة ترجمة"),
        "فيا" to listOf("Via"), "سناب تيوب" to listOf("SnapTube"),
        "ديسكورد" to listOf("Discord"), "شطرنج" to listOf("Chess"),
        "شازام" to listOf("Shazam"), "كاميرا" to listOf("Camera", "الكاميرا"),
        "بلاي ستور" to listOf("Play Store", "متجر Play"),
        "كروم" to listOf("Chrome"), "كروم بيتا" to listOf("Chrome Beta"),
        "جيميل" to listOf("Gmail"), "تصاور" to listOf("Gallery", "المعرض", "Photos"),
        "اعدادات" to listOf("Settings", "الإعدادات")
    )

    // التطبيقات اللي الحساب فيهم غير ديال الشاشة
    private val screenApps = listOf("youtube", "anime", "manga", "vending", "chrome", "via", "snaptube", "googlequicksearchbox")

    private val callVerbs = listOf("عيط", "اتصل", "صوني", "عيطي", "اتصلي")

    // كنخليو الكلمات كيفما تقالو، وما كنقسموش النص ديال الميساج ولا البحث
    fun splitSteps(text: String): List<String> {
        val starters = listOf("سير", "دخل", "صيفط", "عيط", "صوني", "قلب", "كتب", "هبط", "طلع", "خرج", "رجع")
        val freeText = listOf("كتب", "صيفط", "قلب")
        val steps = mutableListOf<MutableList<String>>()
        for (word in text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }) {
            val current = steps.lastOrNull()
            val locked = current != null && norm(current.first()) in freeText
            if (current == null || (!locked && norm(word) in starters && current.size > 1))
                steps.add(mutableListOf(word))
            else current.add(word)
        }
        return steps.map { it.joinToString(" ") }
    }

    fun run(s: ControlService, text: String): Boolean {
        val t = norm(text)
        val w = t.split(" ").filter { it.isNotEmpty() }
        if (w.isEmpty()) return true
        val first = w[0]
        var raw = text.trim().split(Regex("\\s+")).drop(1)
        if (raw.isNotEmpty() && norm(raw[0]) in listOf("ليه", "ليها", "عليه")) raw = raw.drop(1)
        val message = raw.joinToString(" ")
        val rest = w.drop(1).joinToString(" ")
        val pkg = s.pkg().lowercase()

        when {
            // الميساج والكتابة هوما الأولين، باش الكلام اللي وسطهم ما يتنفذش
            first == "كتب" -> s.type(message)
            first == "صيفط" -> {
                if (message.isEmpty()) clickAny(s, listOf("إرسال", "Send", "Envoyer"))
                else if (s.type(message))
                    VoiceService.instance?.say("كتبتها. إلا كانت مزيانة قول حسيسة صيفط")
            }
            first == "قلب" -> search(s, message.removePrefix("على ").removePrefix("علي "))

            // الخروج والرجوع، في كل تطبيق
            t.startsWith("خرج") -> {
                s.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            t.startsWith("رجع") -> s.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)

            // طلع: في تيك توك والريلز يعني فيديو آخر
            t == "طلع" || t == "طلعي" -> {
                val scr = norm(s.screen())
                if (pkg.contains("tiktok") || pkg.contains("musically") ||
                    scr.contains("ريلز") || scr.contains("reels")) s.nextVideo()
                else s.scroll(false)
            }
            t == "هبط" || t == "هبطي" -> s.scroll(true)
            t == "يمين" -> s.swipe(true)
            t == "يسار" || t == "شمال" -> s.swipe(false)

            // الحلقات والفصول بالأرقام المكتوبين
            t.contains("حلقه") && number(w) != null -> episode(s, number(w)!!)
            t.contains("فصل") && number(w) != null -> chapter(s, number(w)!!, 0)
            t.contains("الحلقات") || t == "سير حلقات" -> clickAny(s, listOf("الحلقات", "Episodes"))
            t.contains("الفصول") || t == "سير فصول" -> clickAny(s, listOf("الفصول", "Chapters"))

            // يوتيوب: سير لدقيقة 15
            t.contains("دقيقه") && number(w) != null -> {
                if (!s.seek(number(w)!!))
                    Toast.makeText(s, "ما لقيتش شريط الفيديو", Toast.LENGTH_LONG).show()
            }

            // الاتصال من داخل المحادثة
            (first in callVerbs || t.contains("ابل") || t.contains("مكالمه")) && t.contains("فيديو") ->
                videoCall(s)
            (first in callVerbs || t.contains("ابل") || t.contains("مكالمه")) &&
                (t.contains("كاميرا") || t.contains("كام")) -> videoCall(s)
            (first in callVerbs || t.contains("ابل") || t.contains("مكالمه")) &&
                w.none { it.length > 2 && it !in callVerbs &&
                    it !in listOf("عليه", "ليها", "ليه", "عادي", "عاديه", "ابل", "مكالمه", "صوتيه") } ->
                voiceCall(s)
            first in callVerbs -> call(s, w.drop(1))

            // الريلز والميساج
            t.contains("ريلز") || t.contains("ريل") ||
                (t.contains("فيديو") && !t.contains("ابل") && !t.contains("مكالمه")) -> reels(s)
            t.contains("ميساج") || t.contains("رسائل") || t.contains("محادثات") ->
                clickAny(s, listOf("الرسائل", "Messages", "Chats", "المحادثات", "Messenger"))

            // ZArchiver
            (first == "نزل" || first == "نسخ" || first == "حذف" || first == "مسح") && number(w) != null -> {
                s.clickNth(number(w)!!)
                val action = when (first) {
                    "نزل" -> listOf("استخراج", "Extract", "فك الضغط")
                    "نسخ" -> listOf("نسخ", "Copy")
                    else -> listOf("حذف", "Delete")
                }
                handler.postDelayed({ clickAny(s, action) }, 900)
            }

            // Discord
            t.contains("ستريم") -> clickAny(s, listOf("بدء البث", "Go Live", "Stream", "مشاركة الشاشة"))
            t.contains("فويس") -> clickAny(s, listOf("Voice", "صوتي", "الانضمام إلى الصوت", "Join Voice"))

            // من المحتال
            ("روم" in w || "الروم" in w) -> room(s, t.contains("اوفلاين") || t.contains("بدون"))

            // CapCut
            t.contains("مشروع جديد") -> clickAny(s, listOf("مشروع جديد", "New project"))
            t.contains("زيد فيديو") || t.contains("اضف فيديو") ->
                clickAny(s, listOf("إضافة", "Add", "الوسائط", "Media"))
            t == "قص" -> clickAny(s, listOf("تقسيم", "Split", "قص"))
            t.contains("زيد نص") -> clickAny(s, listOf("نص", "Text"))
            t.contains("زيد موسيقي") || t.contains("زيد موسيقى") -> clickAny(s, listOf("الصوت", "Audio"))
            t.contains("صدر") || t.contains("حفظ الفيديو") -> clickAny(s, listOf("تصدير", "Export"))

            // الدخول برقم
            t.contains("عند") && number(w) != null -> s.clickNth(number(w)!!)
            first == "دخل" && number(w) != null -> {
                if (screenApps.any { pkg.contains(it) }) s.clickScreenNth(number(w)!!)
                else s.clickNth(number(w)!!)
            }

            // فتح تطبيق
            first == "سير" || first == "دخل" || first == "حل" -> go(s, rest)
            apps.containsKey(t) -> go(s, t)

            else -> return false
        }
        return true
    }

    private fun clickAny(s: ControlService, labels: List<String>): Boolean =
        labels.any { s.click(it, true) } || labels.any { s.click(it) }

    // كيحل التطبيق ديريكت، بلا ما يقلب على الأيقونة
    private fun launch(s: ControlService, labels: List<String>): Boolean {
        val pm = s.packageManager
        val all = pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        for (label in labels) {
            val app = all.firstOrNull { norm(it.loadLabel(pm).toString()) == norm(label) } ?: continue
            val intent = pm.getLaunchIntentForPackage(app.activityInfo.packageName) ?: continue
            s.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return true
        }
        return false
    }

    private fun go(s: ControlService, spoken: String) {
        var name = spoken.replace("واتس اب", "واتساب").replace("وات ساب", "واتساب")
        if (name.startsWith("ال") && apps.containsKey(name.removePrefix("ال")))
            name = name.removePrefix("ال")
        // السميات اللي سجلتي في التطبيق
        val wanted = name.removePrefix("عند ")
        val saved = s.getSharedPreferences("links", Context.MODE_PRIVATE).all
            .entries.firstOrNull { norm(it.key) == wanted }?.value as? String
        if (saved != null) {
            if (saved.startsWith("http")) s.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(saved)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            else s.click(saved)
            return
        }
        val key = apps.keys.filter { name == it || name.startsWith("$it ") }.maxByOrNull { it.length }
        val labels = if (key != null) apps[key]!! else listOf(name)
        if (launch(s, labels) || labels.any { s.click(it) }) return
        // إلا ما بانش في الشاشة، نمشيو للرئيسية ونقلبو
        s.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        handler.postDelayed({
            if (!labels.any { s.click(it) }) {
                s.swipe(false)
                handler.postDelayed({
                    if (!labels.any { s.click(it) })
                        Toast.makeText(s, "ما لقيتش $name", Toast.LENGTH_LONG).show()
                }, 900)
            }
        }, 900)
    }

    private fun search(s: ControlService, query: String) {
        if (query.isEmpty()) return
        clickAny(s, listOf("بحث", "Search", "Rechercher", "قلب"))
        handler.postDelayed({
            // من بعد الكتابة كنبركو على Enter باش يبانو النتائج
            if (s.type(query)) handler.postDelayed({ s.enter() }, 500)
        }, 800)
    }

    private fun reels(s: ControlService) {
        if (!clickAny(s, listOf("Reels", "ريلز", "الفيديوهات", "Watch", "مشاهدة")))
            Toast.makeText(s, "ما لقيتش بلاصة الفيديوهات", Toast.LENGTH_LONG).show()
    }

    private fun videoCall(s: ControlService) {
        if (!clickAny(s, listOf("مكالمة فيديو", "Video call", "Appel vidéo")))
            Toast.makeText(s, "ما لقيتش أيقونة الكاميرا، واش نتا داخل محادثة؟", Toast.LENGTH_LONG).show()
    }

    private fun voiceCall(s: ControlService) {
        if (!clickAny(s, listOf("مكالمة صوتية", "Voice call", "Appel vocal")))
            Toast.makeText(s, "ما لقيتش أيقونة الاتصال، واش نتا داخل محادثة؟", Toast.LENGTH_LONG).show()
    }

    private fun episode(s: ControlService, n: Int) {
        val ok = listOf("الحلقة $n", "حلقة $n", "Episode $n", "الحلقه $n").any { s.click(it, true) } ||
            s.click(n.toString(), true)
        if (!ok) Toast.makeText(s, "ما لقيتش الحلقة $n، هبط شوية", Toast.LENGTH_LONG).show()
    }

    private fun chapter(s: ControlService, n: Int, tries: Int) {
        val ok = listOf("الفصل $n", "فصل $n", "Chapter $n").any { s.click(it, true) }
        if (ok) return
        if (tries >= 25) {
            Toast.makeText(s, "ما وصلتش للفصل $n", Toast.LENGTH_LONG).show()
            return
        }
        s.scroll(true)
        handler.postDelayed({ chapter(s, n, tries + 1) }, 900)
    }

    private fun room(s: ControlService, offline: Boolean) {
        clickAny(s, listOf("إنشاء غرفة", "انشاء غرفة", "Create Room", "غرفة جديدة"))
        handler.postDelayed({
            clickAny(s, if (offline) listOf("بدون إنترنت", "Offline", "أوفلاين")
            else listOf("عبر الإنترنت", "Online", "أونلاين"))
            handler.postDelayed({
                addName(s, listOf("محمد", "سارة", "حسيسة", "حسام", "طه"), 0)
            }, 900)
        }, 900)
    }

    private fun addName(s: ControlService, names: List<String>, at: Int) {
        if (at >= names.size || !s.type(names[at])) return
        handler.postDelayed({
            if (clickAny(s, listOf("إضافة", "Add", "+")))
                handler.postDelayed({ addName(s, names, at + 1) }, 700)
        }, 600)
    }

    private fun call(s: ControlService, words: List<String>) {
        val name = words.joinToString(" ")
        val number = findContact(s, name)
        if (number == null) {
            Toast.makeText(s, "ما لقيتش $name في الجهات", Toast.LENGTH_LONG).show()
            return
        }
        s.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun findContact(s: Context, name: String): String? {
        val wanted = Names.key(name)
        val exact = linkedMapOf<String, String>()
        val close = linkedMapOf<String, String>()
        try {
            s.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER),
                null, null, null
            )?.use {
                while (it.moveToNext()) {
                    val shown = it.getString(0) ?: continue
                    val number = it.getString(1) ?: continue
                    if (norm(shown) == norm(name)) exact[shown] = number
                    else if (wanted.isNotEmpty() && (Names.key(shown) == wanted ||
                            Names.key(shown.trim().substringBefore(' ')) == wanted))
                        close[shown] = number
                }
            }
        } catch (e: Exception) { return null }
        val found = if (exact.isNotEmpty()) exact else close
        if (found.size > 1) {
            VoiceService.instance?.say("كاين كثر من واحد: " + found.keys.take(5).joinToString("، ") +
                ". عاود قول السمية كاملة")
            return null
        }
        return found.values.firstOrNull()
    }
}
