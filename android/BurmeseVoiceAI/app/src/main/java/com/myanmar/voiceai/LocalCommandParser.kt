package com.myanmar.voiceai

import java.util.Locale

/** A small on-device parser so common commands never need to leave the phone. */
object LocalCommandParser {
    private val openWords = listOf(
        "ဖွင့်ပေးပါ", "ဖွင့်ပေးပါ", "ဖွင့်ပေး", "ဖွင့်ပေး", "ဖွင့်ပါ", "ဖွင့်ပါ",
        "ဖွင့်", "ဖွင့်", "ဖွင့်ပေး", "ဖွင့်လိုက်", "ဖွင့်လိုက်", "open", "launch", "start",
    )
    private val searchWords = listOf("ရှာဖွေ", "ရှာပေး", "ရှာပါ", "ရှာ", "search", "look up")
    private val fillerWords = listOf("ကျေးဇူးပြု၍", "ပေးပါ", "ပေး", "ပါ", "နဲ့", "ကို", "မှာ", "ပြီး", "the", "app")

    fun parse(spokenText: String): AiCommand? {
        val text = convertMyanmarDigits(spokenText).lowercase(Locale.ROOT).trim()
        if (text.isBlank()) return null

        if (containsAny(text, listOf(
                "ငွေလွှဲ", "ငွေလွဲ", "ပိုက်ဆံလွှဲ", "ပိုက်ဆံလွဲ", "transfer money", "send money",
                "ဖျက်", "delete", "ဖျက်ပစ်", "ပေးချေ", "payment", "pay bill", "password",
                "စကားဝှက်", "otp", "one time code", "pin code", "ဝယ်ပေး", "ဝယ်ယူ",
            ))) {
            return AiCommand(
                action = "unsupported",
                reply = "ငွေကြေး၊ ဖျက်ခြင်းနဲ့ လျှို့ဝှက်ကုဒ်ဆိုင်ရာ အမိန့်တွေကို လုံခြုံရေးအတွက် မလုပ်ပေးပါ။",
            )
        }

        if (containsAny(text, listOf("နောက်ပြန်", "နောက်သို့", "go back", "back"))) {
            return AiCommand("back", reply = "နောက်သို့ ပြန်သွားပါမယ်။")
        }
        if (containsAny(text, listOf("home ပြန်", "ပင်မစာမျက်နှာ", "home screen", "go home", "home သွား"))) {
            return AiCommand("home", reply = "ပင်မစာမျက်နှာသို့ ပြန်သွားပါမယ်။")
        }

        if (containsAny(text, listOf("ဓာတ်မီး", "ဓာတ်မီး", "flashlight", "torch"))) {
            val turnOff = containsAny(text, listOf("ပိတ်", "ပိတ်ပေး", "off", "turn off", "ရပ်"))
            val turnOn = containsAny(text, listOf("ဖွင့်", "ဖွင့်", "ဖွင့်ပေး", "ဖွင့်ပေး", "on", "turn on"))
            if (turnOff || turnOn) {
                return AiCommand(
                    action = "flashlight",
                    target = if (turnOff) "off" else "on",
                    reply = if (turnOff) "ဓာတ်မီး ပိတ်ပါမယ်။" else "ဓာတ်မီး ဖွင့်ပါမယ်။",
                )
            }
        }

        val isYoutube = containsAny(text, listOf("youtube", "ယူကျူ", "ယူကျု", "ယူကျူး"))
        val isMaps = containsAny(text, listOf("google maps", "maps", "မြေပုံ", "map"))
        val hasSearch = containsAny(text, searchWords)

        if (isYoutube && hasSearch) {
            val query = removeWords(text, listOf("youtube", "ယူကျူ", "ယူကျု", "ယူကျူး") + searchWords + openWords + fillerWords)
            if (query.isNotBlank()) {
                return AiCommand("youtube_search", query, reply = "YouTube မှာ ရှာပေးပါမယ်။")
            }
        }
        if (isMaps && hasSearch) {
            val query = removeWords(text, listOf("google maps", "maps", "မြေပုံ", "map", "google") + searchWords + openWords + fillerWords)
            if (query.isNotBlank()) {
                return AiCommand("open_maps", query, reply = "Maps မှာ ရှာပေးပါမယ်။")
            }
        }

        if (containsAny(text, listOf("alarm", "နှိုးစက်", "နှိုးစက်ပေး", "နှိုးပေး", "နိုးစက်"))) {
            val time = parseTime(text)
            if (time != null) {
                return AiCommand("set_alarm", target = time, extra = "အသံအကူ alarm", reply = "Alarm ကို အချိန်သတ်မှတ်ပေးပါမယ်။")
            }
        }

        if (containsAny(text, listOf("အသံ", "volume", "အသံအတိုးအကျယ်"))) {
            val relative = when {
                containsAny(text, listOf("mute", "အသံပိတ်")) -> "0"
                containsAny(text, listOf("တိုး", "ပိုကျယ်", "တင်ပေး", "volume up", "louder")) -> "+10"
                containsAny(text, listOf("လျှော့", "လျော့", "လျှော့ပေး", "volume down", "quieter")) -> "-10"
                else -> null
            }
            val value = relative ?: Regex("(?<!\\d)(100|[0-9]{1,2})(?!\\d)").find(text)?.value
            if (value != null) {
                return AiCommand("media_volume", target = value, reply = "Media အသံကို ပြောင်းပေးပါမယ်။")
            }
        }

        if (isYoutube && containsAny(text, openWords)) {
            return AiCommand("open_app", target = "YouTube", reply = "YouTube ကို ဖွင့်ပါမယ်။")
        }
        if (isMaps && containsAny(text, openWords)) {
            return AiCommand("open_app", target = "Maps", reply = "Maps ကို ဖွင့်ပါမယ်။")
        }

        if (containsAny(text, openWords)) {
            val appName = removeWords(text, openWords + fillerWords)
            if (appName.isNotBlank()) {
                return AiCommand("open_app", target = appName, reply = "$appName ကို ဖွင့်ပါမယ်။")
            }
        }

        return null
    }

    private fun parseTime(text: String): String? {
        val clock = Regex("(?<!\\d)([01]?\\d|2[0-3])\\s*[:.]\\s*([0-5]?\\d)(?!\\d)").find(text)
        val rawHour: Int
        val minute: Int
        if (clock != null) {
            rawHour = clock.groupValues[1].toIntOrNull() ?: return null
            minute = clock.groupValues[2].toIntOrNull() ?: return null
        } else {
            val halfHour = Regex("(\\d{1,2})\\s*နာရီ\\s*ခွဲ").find(text)
            val hourOnly = halfHour ?: Regex("(\\d{1,2})\\s*နာရီ").find(text)
            if (hourOnly == null) return null
            rawHour = hourOnly.groupValues[1].toIntOrNull() ?: return null
            minute = if (halfHour != null) 30 else 0
        }

        var hour = rawHour
        val afternoon = containsAny(text, listOf("ညနေ", "ည", "evening", "pm"))
        val morning = containsAny(text, listOf("မနက်", "မနက္", "morning", "am"))
        if (hour in 1..11 && afternoon) hour += 12
        if (hour == 12 && morning) hour = 0
        if (hour !in 0..23 || minute !in 0..59) return null
        return "%02d:%02d".format(Locale.ROOT, hour, minute)
    }

    private fun removeWords(text: String, words: List<String>): String {
        var result = text
        words.sortedByDescending { it.length }.forEach { word ->
            result = if (word.all { it.code < 128 }) {
                val wholeWord = Regex(
                    "(?<![A-Za-z0-9])${Regex.escape(word)}(?![A-Za-z0-9])",
                    RegexOption.IGNORE_CASE,
                )
                wholeWord.replace(result, " ")
            } else {
                result.replace(word, " ", ignoreCase = true)
            }
        }
        return result
            .replace(Regex("[\\p{Punct}၊။]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun containsAny(text: String, values: List<String>): Boolean =
        values.any { text.contains(it, ignoreCase = true) }

    private fun convertMyanmarDigits(value: String): String = buildString(value.length) {
        value.forEach { char ->
            append(
                when (char) {
                    '၀' -> '0'
                    '၁' -> '1'
                    '၂' -> '2'
                    '၃' -> '3'
                    '၄' -> '4'
                    '၅' -> '5'
                    '၆' -> '6'
                    '၇' -> '7'
                    '၈' -> '8'
                    '၉' -> '9'
                    else -> char
                },
            )
        }
    }
}
