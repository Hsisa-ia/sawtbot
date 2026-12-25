package ma.sawt.bot

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.*

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(40, 80, 40, 80) }
        setContentView(ScrollView(this).apply { addView(box) })
        fun text(s: String) = box.addView(TextView(this).apply { text = s; textSize = 16f; setPadding(0, 24, 0, 8) })
        fun button(s: String, f: () -> Unit) = box.addView(Button(this).apply { text = s; setOnClickListener { f() } })

        button("1. عطي صلاحية الميكرو وجهات الاتصال") {
            val p = mutableListOf(Manifest.permission.RECORD_AUDIO)
            p.add(Manifest.permission.READ_CONTACTS)
            if (Build.VERSION.SDK_INT >= 33) p.add(Manifest.permission.POST_NOTIFICATIONS)
            requestPermissions(p.toTypedArray(), 1)
        }
        button("2. شعل التحكم (Accessibility)") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        button("اختياري: صلاحية قراءة الإشعارات") { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        button("3. شغل حسيسة") {
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != 0) toast("عطي صلاحية الميكرو هي الأولى")
            else startForegroundService(Intent(this, VoiceService::class.java))
        }
        button("وقف حسيسة") { stopService(Intent(this, VoiceService::class.java)) }

        text("حسيسة كتبقى تسمع بوحدها. قول «حسيسة» قبل أي حاجة: حسيسة دخل واتساب، حسيسة شنو هي عاصمة اليابان، حسيسة سكت.")
        text("الأوامر: دخل أنستغرام / سد هاد التطبيق / رجع لور / دخل هنا / برك على ... / كتب ... / صيفط / هبط / طلع / بقى هبط / كبر الشاشة / سير لدقيقة ربعطاش / قلب على ... في يوتيوب / طلع الصوت / نقص الصوت / شعل الضو / طفي الضو / صور الشاشة / سد الشاشة / عيط ل محمد / فيقني مع 7 / مؤقت 5 دقايق / قرا الإشعارات / شحال فالساعة / سحب لليمين / لصق")

        text("المخ: حط الساروت ديال Groq والساروت ديال Gemini بجوج. اللي جاوب الأول هو اللي ينفذ، والثاني يتحبس.")
        val ai = getSharedPreferences("ai", MODE_PRIVATE)
        fun secret(hint: String) = EditText(this).apply {
            this.hint = hint
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val groq = secret("ساروت Groq (كيبدا بـ gsk_)")
        val gemini = secret("ساروت Gemini")
        val model = EditText(this).apply { hint = "الموديل ديال Gemini"; setText(ai.getString("model", "gemini-3.8-flash")) }
        box.addView(groq); box.addView(gemini); box.addView(model)
        button("سجل السوارث") {
            val edit = ai.edit().putString("model", model.text.toString().trim())
            val g = groq.text.toString().trim()
            val m = gemini.text.toString().trim()
            if (g.isNotEmpty()) edit.putString("groq", g)
            if (m.isNotEmpty()) edit.putString("key", m)
            edit.apply(); groq.setText(""); gemini.setText(""); toast("تسجلو")
        }
        button("مسح السوارث") { ai.edit().remove("groq").remove("key").apply(); toast("تمسحو") }
        text("Groq: " + if (ai.getString("groq", "").isNullOrEmpty()) "ما كاينش" else "كاين")
        text("Gemini: " + if (ai.getString("key", "").isNullOrEmpty()) "ما كاينش" else "كاين")

        text("المحادثات: كتب السمية ورابط المحادثة (مثلا https://ig.me/m/username أو https://wa.me/212600000000). وإلا السمية فواتساب بالفرنسية: السمية: ايمن، وفبلاصة الرابط: Ayman")
        val name = EditText(this).apply { hint = "السمية: محمد" }
        val link = EditText(this).apply { hint = "الرابط" }
        val list = TextView(this)
        val prefs = getSharedPreferences("links", MODE_PRIVATE)
        fun refresh() { list.text = prefs.all.entries.joinToString("\n") { "${it.key} ← ${it.value}" } }
        box.addView(name); box.addView(link)
        button("سجل") {
            val n = name.text.toString().trim()
            val l = link.text.toString().trim()
            if (n.isNotEmpty() && l.isNotEmpty()) { prefs.edit().putString(n, l).apply(); name.setText(""); link.setText(""); refresh() }
        }
        button("مسح هاد السمية") { prefs.edit().remove(name.text.toString().trim()).apply(); refresh() }
        box.addView(list); refresh()
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
}
