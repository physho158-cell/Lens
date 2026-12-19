package com.myanmar.voiceai

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Sends only an unrecognized voice transcript to Gemini and accepts a tiny, fixed action schema. */
object GeminiClient {
    private const val MAX_TRANSCRIPT_LENGTH = 500
    private const val MAX_TARGET_LENGTH = 160
    private const val MAX_MESSAGE_LENGTH = 800

    private val allowedActions = setOf(
        "open_app",
        "youtube_search",
        "open_maps",
        "set_alarm",
        "media_volume",
        "flashlight",
        "home",
        "back",
        "send_sms",
        "unknown",
    )

    fun interpretCommand(apiKey: String, spokenText: String): AiCommand {
        require(apiKey.isNotBlank()) { "Gemini API key is missing" }
        require(spokenText.isNotBlank() && spokenText.length <= MAX_TRANSCRIPT_LENGTH) {
            "Voice command is empty or too long"
        }

        val endpoint = URL(
            "https://generativelanguage.googleapis.com/v1beta/models/" +
                "${BuildConfig.GEMINI_MODEL}:generateContent",
        )
        val requestBody = buildRequest(spokenText).toString().toByteArray(Charsets.UTF_8)
        val connection = (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 12_000
            readTimeout = 25_000
            doOutput = true
            useCaches = false
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("x-goog-api-key", apiKey)
        }

        try {
            connection.outputStream.use { output -> output.write(requestBody) }
            val responseCode = connection.responseCode
            val responseStream = if (responseCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val responseText = responseStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (responseCode !in 200..299) {
                // Avoid putting the provider's response (which may echo request details) into app logs/UI.
                throw IOException("Gemini API returned HTTP $responseCode")
            }
            return parseCommand(responseText)
        } finally {
            connection.disconnect()
        }
    }

    private fun buildRequest(spokenText: String): JSONObject {
        val systemPrompt = """
            You interpret one spoken command for a Burmese-language Android assistant.
            Understand Burmese, English, and mixed Burmese-English. Return only one JSON object with
            exactly these keys: action, target, extra, reply.
            Allowed action values: open_app, youtube_search, open_maps, set_alarm,
            media_volume, flashlight, home, back, send_sms, unknown.
            Use unknown for anything else. Do not propose payments, money transfers, deleting data,
            purchases, calls, changing security settings, reading notifications, entering passwords,
            arbitrary taps, or screen automation. The app cannot perform those operations.
            For set_alarm, target must be 24-hour HH:MM and extra is a short alarm label.
            For media_volume, target is an integer percentage 0-100 or +10/-10 for a relative change.
            For flashlight, target is on or off. For open_app, target is the app's visible name.
            For youtube_search and open_maps, target is only the search query.
            For send_sms, target is a phone number and extra is the exact message text; never send it.
            Keep reply short and natural in Burmese. Never add markdown or code fences.
        """.trimIndent()

        return JSONObject().apply {
            put("systemInstruction", JSONObject().put(
                "parts",
                JSONArray().put(JSONObject().put("text", systemPrompt)),
            ))
            put("contents", JSONArray().put(JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", spokenText)))
            }))
            put("generationConfig", JSONObject().apply {
                put("responseMimeType", "application/json")
                put("temperature", 0.1)
                put("maxOutputTokens", 220)
            })
        }
    }

    private fun parseCommand(responseText: String): AiCommand {
        val root = JSONObject(responseText)
        val candidates = root.optJSONArray("candidates")
            ?: return AiCommand("unknown", reply = "အမိန့်ကို နားမလည်လိုက်ပါ။")
        val parts = candidates.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?: return AiCommand("unknown", reply = "အမိန့်ကို နားမလည်လိုက်ပါ။")
        val rawText = parts.optJSONObject(0)?.optString("text").orEmpty()
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        if (rawText.isBlank()) return AiCommand("unknown", reply = "အမိန့်ကို နားမလည်လိုက်ပါ။")

        val parsed = runCatching { JSONObject(rawText) }.getOrNull()
            ?: return AiCommand("unknown", reply = "အမိန့်ကို နားမလည်လိုက်ပါ။")
        val action = parsed.optString("action", "unknown").trim().lowercase()
        if (action !in allowedActions) {
            return AiCommand("unknown", reply = "ဒီအမိန့်ကို လုံခြုံစွာ မလုပ်ဆောင်နိုင်ပါ။")
        }

        val target = parsed.optString("target", "").trim()
        val extra = parsed.optString("extra", "").trim()
        val reply = parsed.optString("reply", "အမိန့်ကို လက်ခံရရှိပါပြီ။")
            .trim()
            .take(120)
            .ifBlank { "အမိန့်ကို လက်ခံရရှိပါပြီ။" }

        return when (action) {
            "open_app", "youtube_search", "open_maps" ->
                if (target.isNotBlank() && target.length <= MAX_TARGET_LENGTH) {
                    AiCommand(action, target, reply = reply)
                } else {
                    AiCommand("unknown", reply = "ရှာဖွေရမည့်အရာကို နားမလည်လိုက်ပါ။")
                }

            "set_alarm" -> {
                val time = Regex("^([01]\\d|2[0-3]):([0-5]\\d)$").matchEntire(target)
                if (time != null) {
                    AiCommand("set_alarm", target, extra.take(80), reply)
                } else {
                    AiCommand("unknown", reply = "Alarm အချိန်ကို ၂၄ နာရီပုံစံနဲ့ မသိလိုက်ပါ။")
                }
            }

            "media_volume" -> {
                val volume = target.toIntOrNull()
                if ((volume != null && volume in 0..100) || target == "+10" || target == "-10") {
                    AiCommand("media_volume", target, reply = reply)
                } else {
                    AiCommand("unknown", reply = "အသံရာခိုင်နှုန်းကို ၀ မှ ၁၀၀ အတွင်း ပြောပါ။")
                }
            }

            "flashlight" -> if (target.lowercase() in setOf("on", "off")) {
                AiCommand("flashlight", target.lowercase(), reply = reply)
            } else {
                AiCommand("unknown", reply = "ဓာတ်မီးကို ဖွင့်မလား ပိတ်မလား ပြောပါ။")
            }

            "home", "back" -> AiCommand(action, reply = reply)

            "send_sms" -> {
                val phone = target.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
                if (phone.isNotBlank() && extra.isNotBlank() && extra.length <= MAX_MESSAGE_LENGTH) {
                    AiCommand("send_sms", phone, extra, reply)
                } else {
                    AiCommand("unknown", reply = "SMS အတွက် ဖုန်းနံပါတ်နဲ့ စာသားကို မသိလိုက်ပါ။")
                }
            }

            else -> AiCommand("unknown", reply = "ဒီအမိန့်ကို နားမလည်လိုက်ပါ။")
        }
    }
}
