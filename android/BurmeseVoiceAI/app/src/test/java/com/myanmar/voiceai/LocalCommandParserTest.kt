package com.myanmar.voiceai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LocalCommandParserTest {

    @Test
    fun parsesBurmeseYoutubeSearchWithoutAi() {
        val command = LocalCommandParser.parse("YouTube ဖွင့်ပြီး စိုင်းထီးဆိုင် ရှာပေး")

        assertNotNull(command)
        assertEquals("youtube_search", command?.action)
        assertEquals("စိုင်းထီးဆိုင်", command?.target)
    }

    @Test
    fun parsesMapSearchInBurmese() {
        val command = LocalCommandParser.parse("ရွှေတိဂုံဘုရားကို Maps နဲ့ ရှာပေး")

        assertNotNull(command)
        assertEquals("open_maps", command?.action)
        assertEquals("ရွှေတိဂုံဘုရား", command?.target)
    }

    @Test
    fun parsesMyanmarDigitsAndHalfHourAlarm() {
        val command = LocalCommandParser.parse("မနက် ၆ နာရီခွဲ alarm ပေးထားပါ")

        assertNotNull(command)
        assertEquals("set_alarm", command?.action)
        assertEquals("06:30", command?.target)
    }

    @Test
    fun parsesRelativeVolumeAndTorchCommands() {
        val volume = LocalCommandParser.parse("အသံ တိုးပေး")
        val torch = LocalCommandParser.parse("ဓာတ်မီး ပိတ်ပေး")

        assertEquals("+10", volume?.target)
        assertEquals("flashlight", torch?.action)
        assertEquals("off", torch?.target)
    }

    @Test
    fun rejectsMoneyTransferCommandsLocally() {
        val command = LocalCommandParser.parse("ငွေလွှဲပေးပါ")

        assertEquals("unsupported", command?.action)
    }

    @Test
    fun leavesUnrecognizedCommandsForOptionalGeminiFallback() {
        assertNull(LocalCommandParser.parse("မိုးလေဝသ သတင်းပြောပြပါ"))
    }
}
