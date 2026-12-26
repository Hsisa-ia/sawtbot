package ma.sawt.bot

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.widget.Toast
import java.util.Locale

class VoiceService : Service(), RecognitionListener {
    companion object { var instance: VoiceService? = null }

    private var recognizer: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var continuous = true
    private var speaking = false
    private var tts: TextToSpeech? = null
    private var voiceReady = false

    private val wakeWords = listOf("حسيسه", "حسيسا", "حسيس", "اسيسه", "حسيه", "بوت")
    private val restart = Runnable { listen() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val result = tts?.setLanguage(Locale("ar")) ?: TextToSpeech.LANG_NOT_SUPPORTED
                voiceReady = result >= TextToSpeech.LANG_AVAILABLE
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel("bot", "حسيسة", NotificationManager.IMPORTANCE_LOW)
        )
        val note = Notification.Builder(this, "bot")
            .setContentTitle("حسيسة كتسمع، قول حسيسة قبل الأمر")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .build()
        if (Build.VERSION.SDK_INT >= 30)
            startForeground(1, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        else startForeground(1, note)
        instance = this
        continuous = true
        toast("حسيسة كتسمع")
        handler.postDelayed(restart, 800)
        return START_STICKY
    }

    fun listenOnce() {
        tts?.stop()
        speaking = false
        continuous = true
        listen()
    }

    fun toggleContinuous() {
        continuous = !continuous
        toast(if (continuous) "كنسمع... قول حسيسة قبل الأمر" else "سكت")
        if (continuous) listen() else stopListening()
    }

    fun say(text: String) {
        if (!voiceReady) { toast(text); return }
        speaking = true
        stopListening()
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "bot")
        handler.postDelayed({
            speaking = false
            if (continuous) handler.postDelayed(restart, 400)
        }, 2500)
    }

    private fun stopListening() {
        handler.removeCallbacks(restart)
        recognizer?.destroy()
        recognizer = null
    }

    private fun listen() {
        stopListening()
        if (!continuous || speaking) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            toast("خاصك تطبيق Google باش يفهم الصوت")
            return
        }
        val r = SpeechRecognizer.createSpeechRecognizer(this)
        r.setRecognitionListener(this)
        r.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-MA")
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-MA")
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        )
        recognizer = r
    }

    override fun onResults(results: Bundle?) {
        val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
        if (heard != null) handle(heard)
        if (continuous && !speaking) handler.postDelayed(restart, 400)
    }

    private fun handle(heard: String) {
        val words = heard.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val i = words.indexOfFirst { Commands.norm(it) in wakeWords }
        if (i < 0) return
        val command = words.drop(i + 1).joinToString(" ")
        if (command.isEmpty()) { say("آه، شنو بغيتي؟"); return }

        val first = Commands.norm(command).split(" ").firstOrNull() ?: ""
        if (first in listOf("سكت", "وقف", "صافي", "حبس")) {
            continuous = false
            stopListening()
            toast("سكت، برك على الميك باش نعاود نسمع")
            return
        }

        val control = ControlService.instance
        if (control == null) {
            toast("شعل التحكم (Accessibility) هو الأول")
            return
        }
        toast(command)
        runSteps(control, Commands.splitSteps(command), 0)
    }

    private fun runSteps(control: ControlService, steps: List<String>, at: Int) {
        if (at >= steps.size) return
        val ok = Commands.run(control, steps[at])
        if (!ok) {
            if (Agent.key(this).isNotEmpty()) Agent.ask(this, control, steps[at])
            else toast("ما عرفتش: " + steps[at])
            return
        }
        if (at + 1 < steps.size)
            handler.postDelayed({ runSteps(control, steps, at + 1) }, 2200)
    }

    override fun onError(error: Int) {
        if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
            continuous = false
            toast("ما عنديش صلاحية الميكرو")
        } else if (continuous && !speaking) {
            handler.postDelayed(restart, 600)
        }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    override fun onDestroy() {
        continuous = false
        stopListening()
        tts?.shutdown()
        instance = null
        super.onDestroy()
    }

    override fun onReadyForSpeech(params: Bundle?) {}
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onPartialResults(partialResults: Bundle?) {}
    override fun onEvent(eventType: Int, params: Bundle?) {}
}
