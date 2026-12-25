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
    private var continuous = false
    private val restart = Runnable { listen() }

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

    // the microphone is off while the bot talks, so it never obeys its own voice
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
        manager.createNotificationChannel(NotificationChannel("bot", "البوت", NotificationManager.IMPORTANCE_LOW))
        val note = Notification.Builder(this, "bot").setContentTitle("البوت خدام")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now).build()
        if (Build.VERSION.SDK_INT >= 30) startForeground(1, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        else startForeground(1, note)
        instance = this
        toast("البوت خدام")
        return START_NOT_STICKY
    }

    fun listenOnce() { tts?.stop(); speaking = false; continuous = false; listen() }

    fun toggleContinuous() {
        continuous = !continuous
        toast(if (continuous) "كنسمع... قول «بوت» قبل الأمر" else "سكت")
        if (continuous) listen() else stopListening()
    }

    private fun stopListening() {
        handler.removeCallbacks(restart)
        recognizer?.destroy()
        recognizer = null
    }

    private fun listen() {
        stopListening()
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { toast("خاصك تطبيق Google باش يفهم الصوت"); return }
        val r = SpeechRecognizer.createSpeechRecognizer(this)
        r.setRecognitionListener(this)
        r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-MA"))
        recognizer = r
        if (!continuous) toast("هضر...")
    }

    override fun onResults(results: Bundle?) {
        val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
        if (heard != null) handle(heard)
        if (continuous && !speaking) handler.postDelayed(restart, 700)
    }

    private fun handle(heard: String) {
        var words = heard.trim().split(Regex("\\s+"))
        if (continuous) {
            val i = words.indexOfFirst { Commands.norm(it) == "بوت" }
            if (i < 0) return
            words = words.drop(i + 1)
        }
        if (words.isEmpty()) return
        if (Commands.norm(words[0]) == "سكت") { continuous = false; stopListening(); toast("سكت"); return }
        if (Commands.norm(words[0]) == "حبس") { Agent.stop(); say("حبست"); return }
        val control = ControlService.instance
        if (control == null) { toast("شعل التحكم (Accessibility)"); return }
        toast(words.joinToString(" "))
        control.guard = false
        val all = words.joinToString(" ") { Commands.norm(it) }
        when {
            all == "اكد" -> Agent.confirm(this, control)
            all.contains("ومن بعد") || all.contains(" ثم ") -> Agent.ask(this, control, words.joinToString(" "))
            Commands.run(control, words, true) -> Unit
            Agent.key(this).isEmpty() -> toast("ما عرفتش هاد الأمر")
            else -> Agent.ask(this, control, words.joinToString(" "))
        }
    }

    override fun onError(error: Int) {
        if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) { continuous = false; toast("ما عنديش صلاحية الميكرو") }
        else if (continuous) handler.postDelayed(restart, 1200)
        else toast("ما سمعتش مزيان (خطأ $error)")
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    override fun onDestroy() { continuous = false; Agent.stop(); stopListening(); tts?.shutdown(); instance = null; super.onDestroy() }
    override fun onReadyForSpeech(params: Bundle?) {}
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onPartialResults(partialResults: Bundle?) {}
    override fun onEvent(eventType: Int, params: Bundle?) {}
}
