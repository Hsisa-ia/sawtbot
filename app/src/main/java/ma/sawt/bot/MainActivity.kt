package ma.sawt.bot

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.*

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("bot", Context.MODE_PRIVATE)
        val links = getSharedPreferences("links", Context.MODE_PRIVATE)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }
        fun title(t: String) = TextView(this).apply { text = t; textSize = 20f }
        fun button(t: String, action: () -> Unit) = Button(this).apply {
            text = t; setOnClickListener { action() }
        }
        fun field(hint: String, value: String = "") = EditText(this).apply {
            this.hint = hint; setText(value)
        }

        root.addView(title("حسيسة 🎤"))
        root.addView(button("1. شعل التحكم (Accessibility)") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        root.addView(button("2. عطي صلاحية الميكرو والجهات") {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO,
                Manifest.permission.READ_CONTACTS), 1)
        })
        root.addView(button("3. شعل قراية الإشعارات") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        })
        root.addView(button("▶️ بدا تسمع") {
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "عطي صلاحية الميكرو هو الأول", Toast.LENGTH_LONG).show()
            } else {
                startForegroundService(Intent(this, VoiceService::class.java))
                Toast.makeText(this, "قول: حسيسة دخل واتساب", Toast.LENGTH_LONG).show()
            }
        })
        root.addView(button("⏹️ حبس") {
            stopService(Intent(this, VoiceService::class.java))
        })

        root.addView(title("مفتاح Gemini (للمخ)"))
        val keyField = field("لصق المفتاح هنا", prefs.getString("key", "") ?: "")
        root.addView(keyField)
        root.addView(button("سجل المفتاح") {
            prefs.edit().putString("key", keyField.text.toString().trim()).apply()
            Toast.makeText(this, "تسجل", Toast.LENGTH_SHORT).show()
        })

        root.addView(title("سمية ورابط"))
        root.addView(TextView(this).apply {
            text = "مثلا: ماروان + رابط المحادثة ديالو في واتساب ولا إنستغرام"
        })
        val nameField = field("السمية، كيفما غادي تقولها")
        val linkField = field("الرابط، ولا السمية كيفما باينة في الشاشة")
        root.addView(nameField)
        root.addView(linkField)
        root.addView(button("زيد هاد السمية") {
            val name = nameField.text.toString().trim()
            val link = linkField.text.toString().trim()
            if (name.isEmpty() || link.isEmpty()) {
                Toast.makeText(this, "عمر السمية والرابط", Toast.LENGTH_SHORT).show()
            } else {
                links.edit().putString(name, link).apply()
                nameField.setText(""); linkField.setText("")
                Toast.makeText(this, "تزادت: $name", Toast.LENGTH_SHORT).show()
                recreate()
            }
        })

        if (links.all.isNotEmpty()) {
            root.addView(title("السميات المسجلة"))
            for ((name, link) in links.all.entries.sortedBy { it.key }) {
                root.addView(button("❌ $name") {
                    links.edit().remove(name).apply()
                    Toast.makeText(this, "تحيدات: $name", Toast.LENGTH_SHORT).show()
                    recreate()
                })
                root.addView(TextView(this).apply { text = link.toString() })
            }
        }

        root.addView(button("نزل العربية باش يسمعك بلا إنترنت") {
            try {
                startActivity(Intent("android.speech.action.VOICE_SEARCH_HANDS_FREE"))
            } catch (e: Exception) {
                startActivity(Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://support.google.com/gboard/answer/9077897")))
            }
        })

        setContentView(ScrollView(this).apply { addView(root) })
    }
}
