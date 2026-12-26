package ma.sawt.bot

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.*
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

class VoiceService : Service(), RecognitionListener {
    companion object { var instance: VoiceService? = null }
    private var recognizer: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var continuous = true
    private val restart = Runnable { listen() }
    private var chain = 0

    private val wakeWords = listOf("حسيسه", "حسيسا", "حسيس", "اسيسه", "حسيه", "بوت")

    private var tts: TextToSpeech? = null
    private var voiceReady = false
    private var speaking = false

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this) { status ->
            val t = tts
            if (status == TextToSpeech.SUCCESS && t != null) {
                voiceReady = t.setLanguage(Locale("ar")) >= TextToSpeech.LANG_AVAILABLE
                t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) { finishedSpeaking() }
                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) { finishedSpeaking() }
                })
            }
        }
    }

    fun say(text: String) {
        if (!voiceReady) { toast(text); return }
        speaking = true
        stopListening()
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "bot")
    }

    private fun finishedSpeaking() {
        handler.post {
            speaking = false
            if (continuous) handler.postDelayed(restart, 500)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("bot", "حسيسة", NotificationManager.IMPORTANCE_LOW))
        val note = Notification.Builder(this, "bot").setContentTitle("حسيسة كتسمع، قول حسيسة قبل الأمر")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now).build()
        if (Build.VERSION.SDK_INT >= 30) startForeground(1, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        else startForeground(1, note)
        instance = this
        continuous = true
        toast("حسيسة كتسمع")
        handler.postDelayed(restart, 800)
        return START_STICKY
    }

    fun listenOnce() { tts?.stop(); speaking = false; continuous = true; listen() }

    fun toggleContinuous() {
        continuous = !continuous
        toast(if (continuous) "كنسمع... قول حسيسة قبل الأمر" else "سكت")
        if (continuous) listen() else stopListening()
    }

    private fun stopListening() {
        handler.removeCallbacks(restart)
        recognizer?.destroy()
        recognizer = null
    }

    private fun listen() {
        stopListening()
        if (!continuous || speaking) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { toast("خاصك تطبيق Google باش يفهم الصوت"); return }
        val r = SpeechRecognizer.createSpeechRecognizer(this)
        r.setRecognitionListener(this)
        r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-MA")
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-MA")
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false))
        recognizer = r
    }

    override fun onResults(results: Bundle?) {
        val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
        if (heard != null) handle(heard)
        if (continuous && !speaking) handler.postDelayed(restart, 400)
    }

    private fun handle(heard: String) {
        var words = heard.trim().split(Regex("\\s+"))
        val i = words.indexOfFirst { Commands.norm(it) in wakeWords }
        if (i < 0) return
        words = words.drop(i + 1)
        if (words.isEmpty()) { say("آه، شنو بغيتي؟"); return }
        val first = Commands.norm(words[0])
        if (first == "سكت" || first == "وقف" || first == "صافي") {
            continuous = false; chain++; stopListening(); toast("سكت، برك على الميك باش نعاود نسمع"); return
        }
        if (first == "حبس" || first == "باراكا") {
            chain++; Agent.stop(); Commands.stopScroll(); say("حبست"); return
        }
        val control = ControlService.instance
        if (control == null) { toast("شعل التحكم (Accessibility)"); return }
        toast(words.joinToString(" "))
        control.guard = false
        val all = words.joinToString(" ") { Commands.norm(it) }
        if (all == "اكد" || all == "اه" || all == "ايه" || all == "واخا") { Agent.confirm(this, control); return }
        chain++
        runSteps(control, splitSteps(words), 0, chain)
    }

    // الأفعال اللي إلا سمعهم في الوسط، كيبدا بيهم خطوة جديدة
    private val stepVerbs = setOf("دخل", "ادخل", "حل", "افتح", "شغل", "سير", "مشي", "امشي", "روح",
        "صيفط", "سيفط", "ارسل", "بعث", "كتب", "اكتب", "برك", "ضغط", "دوس", "اختار", "ختار",
        "هبط", "نزل", "طلع", "رجع", "سد", "خرج", "قلب", "عيط", "اتصل", "لصق", "سحب", "دير")

    private fun splitSteps(words: List<String>): List<List<String>> {
        val steps = mutableListOf<List<String>>()
        var cur = mutableListOf<String>()
        var i = 0
        while (i < words.size) {
            val w = Commands.norm(words[i])
            val next = if (i + 1 < words.size) Commands.norm(words[i + 1]) else ""
            val bare = if (w.length > 2 && w.startsWith("و")) w.drop(1) else ""
            when {
                (w == "ومن" && next == "بعد") || (w == "من" && next == "بعد") -> {
                    steps.add(cur); cur = mutableListOf(); i += 2
                }
                w == "ثم" || w == "عاد" -> {
                    steps.add(cur); cur = mutableListOf(); i += 1
                }
                // "ودخل" "وسير" "وصيفط": خطوة جديدة
                cur.isNotEmpty() && bare in stepVerbs -> {
                    steps.add(cur); cur = mutableListOf(bare); i += 1
                }
                // فعل جديد في الوسط بلا "و": "دخل واتساب سير عند 2"
                cur.size >= 2 && w in stepVerbs &&
                    Commands.norm(cur.last()) !in listOf("عند", "ل", "لعند", "علي", "على", "في", "لدقيقه") -> {
                    steps.add(cur); cur = mutableListOf(words[i]); i += 1
                }
                else -> { cur.add(words[i]); i += 1 }
            }
        }
        steps.add(cur)
        return steps.filter { it.isNotEmpty() }
    }

    private fun runSteps(control: ControlService, steps: List<List<String>>, at: Int, id: Int) {
        if (id != chain || at >= steps.size) return
        val step = steps[at]
        if (Commands.run(control, step, true)) {
            if (at + 1 < steps.size)
                handler.postDelayed({ runSteps(control, steps, at + 1, id) }, 2200)
        } else if (Agent.key(this).isEmpty()) {
            toast("ما عرفتش: " + step.joinToString(" "))
        } else {
            Agent.ask(this, control, step.joinToString(" "))
        }
    }

    override fun onError(error: Int) {
        if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) { continuous = false; toast("ما عنديش صلاحية الميكرو") }
        else if (continuous && !speaking) handler.postDelayed(restart, 600)
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    override fun onDestroy() { continuous = false; chain++; Agent.stop(); stopListening(); tts?.shutdown(); instance = null; super.onDestroy() }
    override fun onReadyForSpeech(params: Bundle?) {}
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onPartialResults(partialResults: Bundle?) {}
    override fun onEvent(eventType: Int, params: Bundle?) {}
}
