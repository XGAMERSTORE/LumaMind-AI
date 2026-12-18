package com.xg.lumamind

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors

class ChatActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("lumamind_ai", MODE_PRIVATE) }
    private val executor = Executors.newSingleThreadExecutor()
    private val messages = JSONArray()
    private lateinit var transcript: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var sendButton: TextView
    private lateinit var status: TextView
    private val bg = Color.rgb(10, 12, 23)
    private val panel = Color.rgb(24, 27, 44)
    private val purple = Color.rgb(164, 127, 255)
    private val muted = Color.rgb(173, 174, 197)

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun card(color: Int, radius: Int = 18) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
    }
    private fun text(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value; textSize = size; setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(10))
            setBackgroundColor(bg)
        }
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val back = text("‹", 32f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            setOnClickListener { finish() }
        }
        header.addView(back, LinearLayout.LayoutParams(dp(42), dp(48)))
        val title = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        title.addView(text("LumaMind AI", 20f, Color.WHITE, true))
        status = text("Hybridní asistent • připraven", 11f, muted)
        title.addView(status)
        header.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        val settings = text("⚙", 22f, purple, true).apply {
            gravity = Gravity.CENTER
            background = card(panel, 15)
            setOnClickListener { settingsDialog() }
        }
        header.addView(settings, LinearLayout.LayoutParams(dp(46), dp(46)))
        root.addView(header)
        scroll = ScrollView(this).apply { isFillViewport = true }
        transcript = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(18), 0, dp(16))
        }
        scroll.addView(transcript)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = card(panel, 22)
            setPadding(dp(10), dp(7), dp(7), dp(7))
        }
        input = EditText(this).apply {
            hint = "Napiš, co mám udělat…"
            setTextColor(Color.WHITE); setHintTextColor(muted)
            textSize = 15f; maxLines = 5; minLines = 1
            background = null
            imeOptions = EditorInfo.IME_ACTION_SEND
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_SEND) { send(); true } else false
            }
        }
        composer.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        sendButton = text("➤", 20f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = card(Color.rgb(112, 78, 210), 16)
            setOnClickListener { send() }
        }
        composer.addView(sendButton, LinearLayout.LayoutParams(dp(48), dp(48)))
        root.addView(composer)
        setContentView(root)
        loadHistory()
        if (messages.length() == 0) {
            addMessage("assistant", "Ahoj! Jsem LumaMind. Můžu ti pomáhat s programováním, návrhem aplikací, dokumenty i běžnými otázkami. Připoj lokální Ollama server nebo online AI v nastavení a můžeme začít.")
        }
        redraw()
    }

    private fun loadHistory() {
        try {
            val saved = JSONArray(prefs.getString("chat_history", "[]"))
            for (i in 0 until saved.length()) messages.put(saved.getJSONObject(i))
        } catch (_: Exception) {}
    }

    private fun persist() { prefs.edit().putString("chat_history", messages.toString()).apply() }

    private fun addMessage(role: String, content: String) {
        messages.put(JSONObject().put("role", role).put("content", content))
        persist()
        redraw()
    }

    private fun redraw() {
        if (!::transcript.isInitialized) return
        transcript.removeAllViews()
        for (i in 0 until messages.length()) {
            val item = messages.getJSONObject(i)
            val user = item.optString("role") == "user"
            val bubble = TextView(this).apply {
                text = item.optString("content")
                textSize = 15f
                setTextColor(Color.WHITE)
                setPadding(dp(15), dp(12), dp(15), dp(12))
                background = card(if (user) Color.rgb(72, 54, 119) else panel, 18)
                setTextIsSelectable(true)
            }
            val row = LinearLayout(this).apply {
                gravity = if (user) Gravity.END else Gravity.START
                setPadding(dp(2), dp(5), dp(2), dp(5))
            }
            row.addView(bubble, LinearLayout.LayoutParams(-2, -2).apply {
                width = (resources.displayMetrics.widthPixels * 0.82f).toInt()
            })
            transcript.addView(row)
        }
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun send() {
        val prompt = input.text.toString().trim()
        if (prompt.isEmpty()) return
        input.setText("")
        addMessage("user", prompt)
        status.text = "Přemýšlím…"
        sendButton.isEnabled = false
        executor.execute {
            val answer = try { askHybrid() } catch (e: Exception) {
                "Nepodařilo se spojit s AI. Zkontroluj nastavení a připojení.\n\nDetail: ${e.message ?: "neznámá chyba"}"
            }
            runOnUiThread {
                addMessage("assistant", answer)
                status.text = "Hybridní asistent • připraven"
                sendButton.isEnabled = true
            }
        }
    }

    private fun askHybrid(): String {
        val localUrl = prefs.getString("local_url", "http://192.168.1.100:11434")!!.trim()
        val localModel = prefs.getString("local_model", "qwen2.5:14b")!!.trim()
        val remoteUrl = prefs.getString("remote_url", "")!!.trim()
        val remoteModel = prefs.getString("remote_model", "")!!.trim()
        val apiKey = prefs.getString("remote_key", "")!!.trim()
        var localError: Exception? = null
        if (localUrl.isNotBlank() && localModel.isNotBlank()) {
            try { return callOllama(localUrl, localModel) }
            catch (e: Exception) { localError = e }
        }
        if (remoteUrl.isNotBlank() && remoteModel.isNotBlank() && apiKey.isNotBlank()) {
            return callOpenAiCompatible(remoteUrl, remoteModel, apiKey)
        }
        throw Exception(localError?.message ?: "Není nakonfigurovaný žádný AI server.")
    }

    private fun conversation(): JSONArray {
        val result = JSONArray()
        result.put(JSONObject().put("role", "system").put("content",
            "Jsi LumaMind AI, osobní český AI asistent. Odpovídej přirozeně česky. Pomáhej s programováním, návrhem a tvorbou aplikací, analýzou dokumentů a řešením úkolů. Pokud něco nemůžeš skutečně provést, jasně popiš, co můžeš připravit a co vyžaduje externí nástroj."))
        for (i in 0 until messages.length()) result.put(messages.getJSONObject(i))
        return result
    }

    private fun callOllama(base: String, model: String): String {
        val endpoint = base.trimEnd('/') + "/api/chat"
        val body = JSONObject().put("model", model).put("messages", conversation()).put("stream", false)
        val response = request(endpoint, body, null)
        return JSONObject(response).optJSONObject("message")?.optString("content")
            ?.takeIf { it.isNotBlank() } ?: throw Exception("Ollama vrátila prázdnou odpověď.")
    }

    private fun callOpenAiCompatible(endpoint: String, model: String, key: String): String {
        val body = JSONObject().put("model", model).put("messages", conversation()).put("stream", false)
        val response = request(endpoint, body, key)
        return JSONObject(response).optJSONArray("choices")?.optJSONObject(0)
            ?.optJSONObject("message")?.optString("content")
            ?.takeIf { it.isNotBlank() } ?: throw Exception("Online AI vrátila prázdnou odpověď.")
    }

    private fun request(endpoint: String, body: JSONObject, key: String?): String {
        val connection = URL(endpoint).openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.connectTimeout = 12000
        connection.readTimeout = 120000
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        if (!key.isNullOrBlank()) connection.setRequestProperty("Authorization", "Bearer $key")
        try {
            connection.outputStream.use { it.write(body.toString().toByteArray(StandardCharsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream.bufferedReader().use { it.readText() }
            if (code !in 200..299) throw Exception("Server HTTP $code: ${response.take(300)}")
            return response
        } finally { connection.disconnect() }
    }

    private fun settingsDialog() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        fun field(title: String, key: String, hint: String, secret: Boolean = false): EditText {
            box.addView(text(title, 13f, muted, true))
            val edit = EditText(this).apply {
                setText(prefs.getString(key, ""))
                setTextColor(Color.WHITE); setHintTextColor(muted)
                this.hint = hint; textSize = 14f
                if (secret) inputType = 129
                background = card(Color.rgb(35, 38, 58), 12)
                setPadding(dp(12), dp(8), dp(12), dp(8))
            }
            box.addView(edit, LinearLayout.LayoutParams(-1, dp(48)))
            return edit
        }
        val localUrl = field("Lokální Ollama URL", "local_url", "http://192.168.1.100:11434")
        val localModel = field("Lokální model", "local_model", "qwen2.5:14b")
        val remoteUrl = field("Online API endpoint (OpenAI kompatibilní)", "remote_url", "https://…/v1/chat/completions")
        val remoteModel = field("Online model", "remote_model", "název modelu")
        val remoteKey = field("Online API klíč", "remote_key", "API key", true)
        val scrollBox = ScrollView(this).apply { addView(box) }
        AlertDialog.Builder(this).setTitle("Připojení AI")
            .setView(scrollBox)
            .setPositiveButton("Uložit") { _, _ ->
                prefs.edit()
                    .putString("local_url", localUrl.text.toString().trim())
                    .putString("local_model", localModel.text.toString().trim())
                    .putString("remote_url", remoteUrl.text.toString().trim())
                    .putString("remote_model", remoteModel.text.toString().trim())
                    .putString("remote_key", remoteKey.text.toString().trim())
                    .apply()
                Toast.makeText(this, "Nastavení uloženo", Toast.LENGTH_SHORT).show()
            }.setNegativeButton("Zrušit", null).show()
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }
}
