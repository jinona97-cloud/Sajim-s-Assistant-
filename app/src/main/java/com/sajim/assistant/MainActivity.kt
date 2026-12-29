package com.sajim.assistant

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.*
import android.view.Gravity
import android.graphics.Color
import android.text.InputType
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.concurrent.thread

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var tts: TextToSpeech
    private lateinit var input: EditText
    private lateinit var chat: TextView
    private lateinit var prefs: android.content.SharedPreferences
    private var waiting = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = try {
            val masterKey = MasterKey.Builder(this).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
            EncryptedSharedPreferences.create(this, "sajim_secure", masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
        } catch (e: Exception) {
            getSharedPreferences("sajim_settings", MODE_PRIVATE)
        }
        tts = TextToSpeech(this, this)
        buildScreen()
        addMessage("Sajim's Assistant", "আসসালামু আলাইকুম! আমি প্রস্তুত। কমান্ড লিখুন বা ভয়েস ব্যবহার করুন। AI চালাতে ⚙ সেটিংসে Gemini API key দিন।")
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 28, 20, 18)
            setBackgroundColor(Color.rgb(9, 14, 31))
        }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val heading = TextView(this).apply {
            text = "SAJIM'S ASSISTANT\nHybrid AI • বাংলা সহকারী"
            textSize = 21f; setTextColor(Color.WHITE); setPadding(4, 8, 4, 14)
        }
        val settings = Button(this).apply { text = "⚙"; setOnClickListener { showAiSettings() } }
        top.addView(heading, LinearLayout.LayoutParams(0, -2, 1f)); top.addView(settings)
        chat = TextView(this).apply {
            textSize = 16f; setTextColor(Color.WHITE); setPadding(14, 14, 14, 14)
            setBackgroundColor(Color.rgb(22, 31, 56))
        }
        val scroll = ScrollView(this).apply { addView(chat) }
        input = EditText(this).apply {
            hint = "বাংলা বা English-এ লিখুন..."
            setTextColor(Color.WHITE); setHintTextColor(Color.LTGRAY)
        }
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        controls.addView(Button(this).apply { text = "🎙 ভয়েস"; setOnClickListener { startVoice() } }, LinearLayout.LayoutParams(0, -2, 1f))
        controls.addView(Button(this).apply { text = "পাঠান"; setOnClickListener { sendMessage() } }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(top)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(input)
        root.addView(controls)
        root.addView(Button(this).apply { text = "Facebook পোস্ট / মেসেজের খসড়া শেয়ার"; setOnClickListener { shareDraft() } })
        root.addView(Button(this).apply { text = "YouTube  •  Facebook  •  Messenger  •  WhatsApp"; setOnClickListener { showApps() } })
        setContentView(root)
    }

    private fun addMessage(who: String, message: String) {
        runOnUiThread {
            chat.append("\n\n$who\n$message")
            (chat.parent as? ScrollView)?.post { (chat.parent as ScrollView).fullScroll(ScrollView.FOCUS_DOWN) }
        }
    }

    private fun sendMessage() {
        val q = input.text.toString().trim()
        if (q.isEmpty() || waiting) return
        input.setText("")
        addMessage("আপনি", q)
        val local = localCommand(q)
        if (local != null) {
            addMessage("Sajim Assistant", local)
            speak(local)
            return
        }
        val key = prefs.getString("gemini_key", null)
        if (key.isNullOrBlank()) {
            val reply = "এই প্রশ্নের AI উত্তর দিতে আগে ⚙ Settings থেকে Gemini API key যোগ করুন। সাধারণ অ্যাপ খোলার কমান্ড key ছাড়াই চলে।"
            addMessage("Sajim Assistant", reply); speak(reply)
        } else {
            waiting = true
            addMessage("Sajim Assistant", "AI উত্তর তৈরি করছে...")
            askGemini(q, key)
        }
    }

    private fun localCommand(raw: String): String? {
        val q = raw.lowercase(Locale.ROOT)
        return when {
            q.contains("youtube") || q.contains("ইউটিউব") -> { openApp("com.google.android.youtube"); "YouTube খোলার চেষ্টা করছি।" }
            q.contains("facebook") || q.contains("ফেসবুক") -> { openApp("com.facebook.katana"); "Facebook খোলার চেষ্টা করছি।" }
            q.contains("messenger") || q.contains("মেসেঞ্জার") -> { openApp("com.facebook.orca"); "Messenger খোলার চেষ্টা করছি।" }
            q.contains("whatsapp") || q.contains("হোয়াটসঅ্যাপ") || q.contains("হোয়াটসঅ্যাপ") -> { openApp("com.whatsapp"); "WhatsApp খোলার চেষ্টা করছি।" }
            q.contains("setting") || q.contains("সেটিং") -> { startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)); "ফোনের Settings খুলছি।" }
            q.contains("alarm") || q.contains("অ্যালার্ম") -> { startActivity(Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS)); "Alarm খুলছি।" }
            q.contains("সময়") || q.contains("time") -> "ফোনের বর্তমান সময়: " + java.text.SimpleDateFormat("hh:mm a", Locale.getDefault()).format(java.util.Date())
            else -> null
        }
    }

    private fun askGemini(question: String, key: String) {
        thread {
            var responseText = ""
            try {
                val encoded = URLEncoder.encode(key, "UTF-8")
                val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$encoded")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; connectTimeout = 20000; readTimeout = 30000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }
                val body = JSONObject().put("contents", org.json.JSONArray().put(
                    JSONObject().put("parts", org.json.JSONArray().put(JSONObject().put("text",
                        "You are Sajim's helpful bilingual phone assistant. Reply naturally in the user's language, especially Bengali. Be accurate and concise. Never claim you performed phone actions unless the app did. User: $question")))))
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
                val raw = stream.bufferedReader().use { it.readText() }
                if (conn.responseCode in 200..299) {
                    responseText = JSONObject(raw).getJSONArray("candidates").getJSONObject(0)
                        .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
                } else {
                    responseText = "AI সার্ভার থেকে উত্তর পাওয়া যায়নি (HTTP ${conn.responseCode})। API key ও ইন্টারনেট পরীক্ষা করুন।"
                }
                conn.disconnect()
            } catch (e: Exception) {
                responseText = "ইন্টারনেট বা AI সংযোগে সমস্যা হয়েছে। আবার চেষ্টা করুন।"
            }
            waiting = false
            addMessage("Hybrid AI", responseText)
            speak(responseText)
        }
    }

    private fun showAiSettings() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 8, 24, 4) }
        val info = TextView(this).apply { text = "Gemini API key দিন। Key এই ফোনে encrypted storage-এ রাখার চেষ্টা করা হবে। API key গোপন রাখুন; এই সরাসরি মোবাইল সংযোগ ব্যক্তিগত পরীক্ষার জন্য, production নিরাপত্তার জন্য backend দরকার।" }
        val field = EditText(this).apply {
            hint = "Gemini API key"; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(prefs.getString("gemini_key", ""))
        }
        box.addView(info); box.addView(field)
        android.app.AlertDialog.Builder(this).setTitle("Hybrid AI Settings").setView(box)
            .setPositiveButton("Save") { _, _ ->
                prefs.edit().putString("gemini_key", field.text.toString().trim()).apply()
                Toast.makeText(this, "AI key settings saved", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("Remove key") { _, _ -> prefs.edit().remove("gemini_key").apply() }
            .setNegativeButton("Cancel", null).show()
    }

    private fun shareDraft() {
        val text = input.text.toString().trim()
        if (text.isEmpty()) { Toast.makeText(this, "আগে নিচের বক্সে পোস্ট বা মেসেজ লিখুন", Toast.LENGTH_SHORT).show(); return }
        val intent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
        startActivity(Intent.createChooser(intent, "কোন অ্যাপে শেয়ার করবেন?"))
    }

    private fun showApps() {
        val names = arrayOf("YouTube", "Facebook", "Messenger", "WhatsApp")
        val packages = arrayOf("com.google.android.youtube", "com.facebook.katana", "com.facebook.orca", "com.whatsapp")
        android.app.AlertDialog.Builder(this).setTitle("অ্যাপ খুলুন").setItems(names) { _, which -> openApp(packages[which]) }.show()
    }

    private fun openApp(pkg: String) {
        val launch = packageManager.getLaunchIntentForPackage(pkg)
        if (launch != null) startActivity(launch)
        else Toast.makeText(this, "অ্যাপটি ইনস্টল নেই", Toast.LENGTH_SHORT).show()
    }

    private fun startVoice() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "কী করতে হবে বলুন")
        }
        try { startActivityForResult(intent, 101) }
        catch (_: Exception) { Toast.makeText(this, "Voice recognition পাওয়া যায়নি", Toast.LENGTH_SHORT).show() }
    }

    @Deprecated("Deprecated in Android")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 101 && resultCode == RESULT_OK) {
            val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            input.setText(spoken); sendMessage()
        }
    }

    private fun speak(message: String) {
        if (::tts.isInitialized) tts.speak(message, TextToSpeech.QUEUE_FLUSH, null, "sajim_reply")
    }
    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) tts.language = Locale("bn", "BD")
    }
    override fun onDestroy() {
        if (::tts.isInitialized) tts.shutdown()
        super.onDestroy()
    }
}
