package com.myanmar.voiceai

data class AiCommand(
    val action: String,
    val target: String = "",
    val extra: String = "",
    val reply: String = "နားမလည်လိုက်ပါ။",
)
