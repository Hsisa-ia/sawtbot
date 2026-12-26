package ma.sawt.bot

import android.content.Context
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object Agent {
    private var running = false
    private var pending: String? = null

    fun key(c: Context): String =
        c.getSharedPreferences("bot", Context.MODE_PRIVATE).getString("key", "") ?: ""

    fun stop() { running = false; pending = null }

    fun confirm(c: Context, s: ControlService) {
        val goal = pending
        pending = null
        if (goal == null) { s.guard = false; return }
        s.guard = false
        ask(c, s, goal, true)
    }

    fun ask(c: Context, s: ControlService, goal: String, confirmed: Boolean = false) {
        if (running) { toast(c, "مازال خدام على اللي قبل"); return }
        running = true
        s.guard = !confirmed
        s.blocked = null
        Thread {
            var last = ""
            var note = ""
            try {
                for (step in 1..12) {
                    if (!running) return@Thread
                    val screen = s.screen()
                    val reply = askGemini(c, goal, screen, note)
                    val json = JSONObject(reply.substring(reply.indexOf('{'), reply.lastIndexOf('}') + 1))
                    val action = json.optString("action")
                    val target = json.optString("target")
                    val text = json.optString("text")
                    if (action == "done") { finish(c, s, text.ifEmpty { "صافي ساليت" }); return@Thread }
                    if (action == "ask") { finish(c, s, text); return@Thread }
                    val signature = "$action|$target|$text"
                    if (signature == last) { finish(c, s, "وقفت، بقيت كنعاود نفس الحاجة"); return@Thread }
                    last = signature
                    note = ""
                    val ok = onMain {
                        when (action) {
                            "click" -> s.click(target)
                            "number" -> s.clickNth(json.optInt("n", 0))
                            "type" -> s.type(text)
                            "scroll_down" -> s.scroll(true)
                            "scroll_up" -> s.scroll(false)
                            "swipe_left" -> s.swipe(false)
                            "swipe_right" -> s.swipe(true)
                            "back" -> s.performGlobalAction(1)
                            "home" -> s.performGlobalAction(2)
                            "tap" -> s.tap(json.optDouble("x", 0.5).toFloat(), json.optDouble("y", 0.5).toFloat())
                            else -> false
                        }
                    }
                    if (!ok) {
                        val blocked = s.blocked
                        if (blocked != null) {
                            pending = goal
                            finish(c, s, "وقفت قبل ما نبرك على «$blocked». قول «حسيسة أكد» إلا بغيتي نكمل")
                            return@Thread
                        }
                        note = "الخطوة اللي فاتت ($signature) ما نجحاتش، جرب طريقة أخرى"
                    }
                    Thread.sleep(1600)
                }
                finish(c, s, "طولت بزاف ووقفت")
            } catch (e: Exception) {
                finish(c, s, "وقع مشكل: ${e.message}")
            }
        }.start()
    }

    private fun askGemini(c: Context, goal: String, screen: String, note: String): String {
        val prompt = """
            نتا مساعد كيتحكم في تيليفون أندرويد لصالح مولاه اللي كيهضر بالدارجة المغربية.
            الهدف: $goal
            $note
            اللي باين في الشاشة دابا:
            $screen

            جاوب غير بـ JSON واحد، بلا حتى كلمة أخرى:
            {"action":"click","target":"السمية كيفما باينة في الشاشة"}
            {"action":"number","n":2}
            {"action":"type","text":"النص اللي غادي يتكتب"}
            {"action":"scroll_down"} {"action":"scroll_up"}
            {"action":"swipe_left"} {"action":"swipe_right"}
            {"action":"back"} {"action":"home"}
            {"action":"tap","x":0.5,"y":0.5}
            {"action":"done","text":"شنو درتي بالدارجة"}
            {"action":"ask","text":"سؤال لمول التيليفون بالدارجة"}

            القواعد:
            - خطوة وحدة في كل جواب، ومن بعد غادي نوريك الشاشة الجديدة
            - المحادثات واللائحات مرقمين من الفوق لتحت: 1، 2، 3... وملي كتهبط الأرقام كيكملو، ما كيبداوش من الأول. إلا بغيتي تدخل عند شي واحد في لائحة، استعمل number
            - إلا الهدف فيه رقم، بحال "دخل عند 2"، استعمل number بنفس الرقم
            - السميات يقدر يكونو باللاتينية، ونتا كتقلب عليهم بالعربية: "شاور" هي Chaour، "ماروان" هي Marwan
            - إلا كتبتي ميساج، ما تصيفطوش بوحدك. كتبو وخلي مول التيليفون يقول "صيفط"، وسالي بـ done
            - ما تبركش على حذف، دفع، شراء، اتصال، ولا نشر، إلا إلا كان الهدف كيقولها بصريح العبارة
            - إلا وصلتي للهدف، جاوب بـ done
            - إلا ما فهمتيش ولا خاصك معلومة، جاوب بـ ask
        """.trimIndent()

        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject()
                .put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
            .put("generationConfig", JSONObject().put("temperature", 0.2))
        val conn = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=" + key(c))
            .openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json")
        conn.connectTimeout = 20000
        conn.readTimeout = 30000
        conn.outputStream.use { it.write(body.toString().toByteArray()) }
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        val response = stream.bufferedReader().readText()
        if (conn.responseCode !in 200..299) throw Exception("Gemini ${conn.responseCode}")
        return JSONObject(response).getJSONArray("candidates").getJSONObject(0)
            .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
    }

    private fun <T> onMain(block: () -> T): T {
        var result: T? = null
        val latch = java.util.concurrent.CountDownLatch(1)
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            result = block()
            latch.countDown()
        }
        latch.await()
        @Suppress("UNCHECKED_CAST")
        return result as T
    }

    private fun finish(c: Context, s: ControlService, message: String) {
        running = false
        s.guard = false
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            val v = VoiceService.instance
            if (v != null) v.say(message) else toast(c, message)
        }
    }

    private fun toast(c: Context, s: String) =
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            Toast.makeText(c, s, Toast.LENGTH_LONG).show()
        }
}
