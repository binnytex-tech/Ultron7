package com.ultron.tamilassistant

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.concurrent.thread

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var input: EditText
    private lateinit var output: TextView
    private lateinit var tts: TextToSpeech
    private val prefs by lazy { getSharedPreferences("ultron_owner", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(22, 30, 22, 22)
            setBackgroundColor(0xFF101522.toInt())
        }
        root.addView(TextView(this).apply {
            text = "ULTRON AI"; textSize = 30f; gravity = Gravity.CENTER
            setTextColor(0xFF65D9FF.toInt())
        }, matchWrap())
        root.addView(TextView(this).apply {
            text = "தமிழ் AI • OWNER CONTROL • ADAPTIVE LEARNING"
            textSize = 13f; gravity = Gravity.CENTER; setTextColor(0xFFFFFFFF.toInt())
            setPadding(0, 8, 0, 18)
        }, matchWrap())
        input = EditText(this).apply {
            hint = "தமிழில் கேள்வி அல்லது கட்டளை எழுதுங்கள்..."
            textSize = 16f; setTextColor(0xFFFFFFFF.toInt()); setHintTextColor(0xFFB8C0CC.toInt())
            setPadding(14, 12, 14, 12); setBackgroundColor(0xFF263247.toInt())
        }
        root.addView(input, matchWrap())
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        row.addView(Button(this).apply { text = "🎙 பேசு"; setOnClickListener { startTamilSpeech() } }, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(Button(this).apply { text = "AI-யிடம் கேள்"; setOnClickListener { askOwnerConfirmation() } }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(row, matchWrap())

        val learnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        learnRow.addView(Button(this).apply {
            text = "திருத்தம் கற்றுக்கொடு"
            setOnClickListener { addOwnerCorrection() }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        learnRow.addView(Button(this).apply {
            text = "கற்றவற்றைப் பார்"
            setOnClickListener { manageOwnerCorrections() }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(learnRow, matchWrap())

        root.addView(Button(this).apply { text = "Backend அமைப்புகள்"; setOnClickListener { configureBackend() } }, matchWrap())
        output = TextView(this).apply {
            text = "வணக்கம்! நான் ULTRON AI. உங்கள் அனுமதி இல்லாமல் AI சேவைக்கு எந்தக் கேள்வியும் அனுப்பமாட்டேன். நீங்கள் ஒப்புதல் அளித்த திருத்தங்களை மட்டும் இந்தச் சாதனத்தில் சேமித்து, தொடர்புடைய கேள்விகளில் பயன்படுத்த முன்மொழிவேன்."
            textSize = 15f; setTextColor(0xFFFFFFFF.toInt()); setPadding(6, 20, 6, 20)
        }
        root.addView(output, matchWrap())
        root.addView(TextView(this).apply {
            text = "தானியங்கி செயல்கள்: OFF  |  பின்னணி இயக்கம்: OFF\nகற்றல்: உரிமையாளர் ஒப்புதல் மட்டும் • சாதனத்திலேயே சேமிப்பு"
            textSize = 12f; setTextColor(0xFF8FE3B0.toInt()); setPadding(4, 12, 4, 4)
        }, matchWrap())
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun matchWrap() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

    private fun configureBackend() {
        val field = EditText(this).apply {
            hint = "https://your-server.example.com/api/chat"
            setSingleLine(true); setText(prefs.getString("endpoint", ""))
        }
        AlertDialog.Builder(this).setTitle("ULTRON Backend")
            .setMessage("உங்கள் பாதுகாப்பான HTTPS backend முகவரியை உள்ளிடுங்கள். API key-ஐ இங்கே அல்லது APK-க்குள் வைக்க வேண்டாம்.")
            .setView(field)
            .setNegativeButton("ரத்து", null)
            .setPositiveButton("சேமி") { _, _ ->
                val value = field.text.toString().trim()
                if (value.startsWith("https://")) {
                    prefs.edit().putString("endpoint", value).apply()
                    output.text = "HTTPS Backend முகவரி சேமிக்கப்பட்டது."
                } else output.text = "பாதுகாப்புக்காக HTTPS முகவரி மட்டுமே ஏற்கப்படும்."
            }.show()
    }

    // Learning is explicit: ULTRON never stores a correction unless the owner confirms.
    private fun addOwnerCorrection() {
        val trigger = EditText(this).apply {
            hint = "எந்தக் கேள்வி / தலைப்புக்கு இந்தத் திருத்தம்?"
            setText(input.text.toString().trim())
        }
        val correction = EditText(this).apply {
            hint = "அடுத்த முறை ULTRON நினைவில் கொள்ள வேண்டிய சரியான பதில் / விருப்பம்"
            minLines = 3
            gravity = Gravity.TOP
        }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 8, 24, 0)
            addView(trigger, matchWrap())
            addView(correction, matchWrap())
        }
        AlertDialog.Builder(this)
            .setTitle("ULTRON-க்கு திருத்தம் கற்றுக்கொடு")
            .setMessage("நீங்கள் உறுதிப்படுத்தினால் மட்டுமே இந்தக் குறிப்பு இந்த மொபைலில் சேமிக்கப்படும். இது AI model-ஐ train செய்யாது; பொருத்தமான அடுத்த கேள்வியில் கூடுதல் context ஆகப் பயன்படுத்தப்படும்.")
            .setView(panel)
            .setNegativeButton("ரத்து", null)
            .setPositiveButton("மதிப்பாய்வு") { _, _ ->
                val topic = trigger.text.toString().trim()
                val note = correction.text.toString().trim()
                if (topic.isBlank() || note.isBlank()) {
                    output.text = "தலைப்பும் திருத்தமும் இரண்டும் தேவை."
                } else {
                    AlertDialog.Builder(this)
                        .setTitle("சேமிக்க ஒப்புதல் தருகிறீர்களா?")
                        .setMessage("தலைப்பு: $topic\n\nதிருத்தம்: $note\n\nஇதை ULTRON இந்தச் சாதனத்தில் சேமிக்கலாமா?")
                        .setNegativeButton("சேமிக்க வேண்டாம்", null)
                        .setPositiveButton("ஆம், சேமி") { _, _ ->
                            val items = loadLearningItems()
                            items.put(JSONObject().put("trigger", topic).put("correction", note))
                            prefs.edit().putString("owner_corrections", items.toString()).apply()
                            output.text = "உங்கள் ஒப்புதலுடன் திருத்தம் இந்தச் சாதனத்தில் சேமிக்கப்பட்டது."
                        }.show()
                }
            }.show()
    }

    private fun loadLearningItems(): JSONArray {
        return try { JSONArray(prefs.getString("owner_corrections", "[]")) } catch (_: Exception) { JSONArray() }
    }

    private fun manageOwnerCorrections() {
        val items = loadLearningItems()
        if (items.length() == 0) {
            output.text = "இன்னும் எந்த உரிமையாளர் திருத்தமும் சேமிக்கப்படவில்லை."
            return
        }
        val lines = (0 until items.length()).mapNotNull { i ->
            val item = items.optJSONObject(i) ?: return@mapNotNull null
            "${i + 1}. ${item.optString("trigger")}\n   ${item.optString("correction")}"
        }
        AlertDialog.Builder(this)
            .setTitle("சேமிக்கப்பட்ட உரிமையாளர் திருத்தங்கள்")
            .setMessage(lines.joinToString("\n\n"))
            .setNegativeButton("மூடு", null)
            .setNeutralButton("அனைத்தையும் நீக்கு") { _, _ ->
                AlertDialog.Builder(this)
                    .setTitle("அனைத்து கற்றலையும் நீக்கவா?")
                    .setMessage("சேமிக்கப்பட்ட உரிமையாளர் திருத்தங்கள் இந்தச் சாதனத்திலிருந்து நீக்கப்படும்.")
                    .setNegativeButton("ரத்து", null)
                    .setPositiveButton("நீக்கு") { _, _ ->
                        prefs.edit().remove("owner_corrections").apply()
                        output.text = "சேமிக்கப்பட்ட உரிமையாளர் திருத்தங்கள் நீக்கப்பட்டன."
                    }.show()
            }.show()
    }

    private fun relevantOwnerCorrections(question: String): List<String> {
        val words = question.lowercase(Locale.ROOT)
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length >= 3 }
            .toSet()
        if (words.isEmpty()) return emptyList()
        val items = loadLearningItems()
        val matches = mutableListOf<String>()
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val trigger = item.optString("trigger")
            val triggerWords = trigger.lowercase(Locale.ROOT)
                .split(Regex("[^\\p{L}\\p{N}]+"))
                .filter { it.length >= 3 }
            if (triggerWords.any { it in words }) {
                matches.add("உரிமையாளர் முன்பு ஒப்புதல் அளித்த திருத்தம்: ${item.optString("correction")}")
            }
        }
        return matches.take(3)
    }

    private fun askOwnerConfirmation() {
        val question = input.text.toString().trim()
        if (question.isEmpty()) { output.text = "முதலில் கேள்வியை எழுதுங்கள் அல்லது பேசுங்கள்."; return }
        val endpoint = prefs.getString("endpoint", "") ?: ""
        if (endpoint.isBlank()) {
            AlertDialog.Builder(this).setTitle("Backend அமைக்கப்படவில்லை")
                .setMessage("AI-யை இணைக்க முதலில் Backend அமைப்புகளில் உங்கள் HTTPS சேவையக முகவரியைச் சேமிக்கவும்.")
                .setPositiveButton("சரி", null).show()
            return
        }
        val learned = relevantOwnerCorrections(question)
        val contextText = if (learned.isEmpty()) "" else "\n\nபொருந்தக்கூடிய சேமித்த திருத்தங்கள்:\n" + learned.joinToString("\n")
        AlertDialog.Builder(this).setTitle("உங்கள் அனுமதி தேவை")
            .setMessage("இந்தக் கேள்வியையும், இருந்தால் கீழே காட்டிய உரிமையாளர் ஒப்புதல் பெற்ற குறிப்புகளையும் backend-க்கு அனுப்பலாமா?\n\n$question$contextText\n\nஉங்கள் உறுதிப்படுத்தல் இல்லாமல் எதுவும் அனுப்பப்படாது.")
            .setNegativeButton("வேண்டாம்", null)
            .setPositiveButton("ஆம், அனுப்பு") { _, _ ->
                val completePrompt = if (learned.isEmpty()) question else
                    "$question\n\nகீழே உள்ளவை உரிமையாளர் முன்பு ஒப்புதல் அளித்த குறிப்புகள். அவற்றை பொருத்தமான அளவில் கருத்தில் கொள்ளவும்:\n${learned.joinToString("\n")}"
                sendToBackend(endpoint, completePrompt)
            }.show()
    }

    private fun sendToBackend(endpoint: String, question: String) {
        output.text = "உங்கள் அனுமதியுடன் கேள்வி அனுப்பப்படுகிறது..."
        thread {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; connectTimeout = 15000; readTimeout = 30000
                    doOutput = true; setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                val payload = JSONObject().put("message", question).toString()
                connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
                val body = stream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val reply = json.optString("reply", json.optString("error", "பதில் கிடைக்கவில்லை."))
                runOnUiThread { output.text = reply; speak(reply) }
            } catch (_: Exception) {
                runOnUiThread { output.text = "Backend-ஐ அணுக முடியவில்லை. இணையம், HTTPS முகவரி, சேவையக நிலை ஆகியவற்றைச் சரிபார்க்கவும்." }
            } finally { connection?.disconnect() }
        }
    }

    private fun startTamilSpeech() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 10); return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ta-IN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "தமிழில் பேசுங்கள்")
        }
        try { startActivityForResult(intent, 11) }
        catch (_: Exception) { output.text = "இந்த மொபைலில் Speech Recognition வசதி கிடைக்கவில்லை." }
    }

    @Deprecated("Legacy speech result callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 11 && resultCode == RESULT_OK) {
            val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) input.setText(spoken) // Owner must tap and confirm; never auto-send.
        }
    }

    private fun speak(message: String) {
        if (::tts.isInitialized) tts.speak(message, TextToSpeech.QUEUE_FLUSH, null, "ultron_reply")
    }
    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) tts.setLanguage(Locale("ta", "IN"))
    }
    override fun onDestroy() {
        if (::tts.isInitialized) { tts.stop(); tts.shutdown() }
        super.onDestroy()
    }
}
