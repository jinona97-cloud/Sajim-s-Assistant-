package com.sajim.assistant

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.speech.tts.TextToSpeech
import android.widget.*
import android.view.Gravity
import android.graphics.Color
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var tts: TextToSpeech
    private lateinit var input: EditText
    private lateinit var answer: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 36, 24, 24)
            setBackgroundColor(Color.rgb(10, 16, 35))
        }
        val title = TextView(this).apply {
            text = "SAJIM'S ASSISTANT"
            textSize = 25f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "তোমার স্মার্ট ফোন সহকারী"
            textSize = 16f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
        }
        input = EditText(this).apply {
            hint = "বাংলা বা English-এ লিখো..."
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
        }
        answer = TextView(this).apply {
            text = "আমি প্রস্তুত। কী করতে হবে লিখে দাও।"
            textSize = 17f
            setTextColor(Color.WHITE)
            setPadding(8, 24, 8, 24)
        }
        root.addView(title)
        root.addView(subtitle)
        root.addView(input)
        root.addView(makeButton("কথা বলো 🎙") { startVoice() })
        root.addView(makeButton("AI-কে জিজ্ঞেস করো") { handleCommand(input.text.toString()) })
        root.addView(answer)
        root.addView(makeButton("YouTube খুলুন") { openApp("com.google.android.youtube") })
        root.addView(makeButton("Facebook খুলুন") { openApp("com.facebook.katana") })
        root.addView(makeButton("Messenger খুলুন") { openApp("com.facebook.orca") })
        root.addView(makeButton("WhatsApp খুলুন") { openApp("com.whatsapp") })
        root.addView(makeButton("ফোনের Settings") { startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)) })
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun makeButton(label: String, action: () -> Unit): Button =
        Button(this).apply { text = label; setOnClickListener { action() } }

    private fun openApp(pkg: String) {
        val launch = packageManager.getLaunchIntentForPackage(pkg)
        if (launch != null) startActivity(launch) else Toast.makeText(this, "অ্যাপটি ইনস্টল নেই", Toast.LENGTH_SHORT).show()
    }

    private fun handleCommand(command: String) {
        val q = command.lowercase(Locale.ROOT)
        val msg = when {
            q.contains("youtube") -> { openApp("com.google.android.youtube"); "YouTube খোলার চেষ্টা করছি।" }
            q.contains("facebook") -> { openApp("com.facebook.katana"); "Facebook খোলার চেষ্টা করছি।" }
            q.contains("messenger") -> { openApp("com.facebook.orca"); "Messenger খোলার চেষ্টা করছি।" }
            q.contains("whatsapp") -> { openApp("com.whatsapp"); "WhatsApp খোলার চেষ্টা করছি।" }
            q.contains("setting") || q.contains("সেটিং") -> { startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)); "Settings খুলছি।" }
            q.contains("alarm") || q.contains("অ্যালার্ম") -> { startActivity(Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS)); "Alarm খুলছি।" }
            else -> "এখনো অনলাইন AI যুক্ত হয়নি। আপাতত YouTube, Facebook, Messenger, WhatsApp, Settings ও Alarm খোলার কমান্ড কাজ করে।"
        }
        answer.text = msg
        if (::tts.isInitialized) tts.speak(msg, TextToSpeech.QUEUE_FLUSH, null, "sajim_reply")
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
            input.setText(spoken)
            handleCommand(spoken)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) tts.language = Locale("bn", "BD")
    }

    override fun onDestroy() {
        if (::tts.isInitialized) tts.shutdown()
        super.onDestroy()
    }
}
