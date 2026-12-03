package com.canopyio.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class JsonTest {
    @Test
    fun formattedKeepsKeyOrderAndNumbersAsWritten() {
        val document = JsonParser.parse("""{"b":1.50,"a":[true,null,{}],"c":[],"d":"x"}""")

        assertEquals(
            """
            {
              "b": 1.50,
              "a": [
                true,
                null,
                {}
              ],
              "c": [],
              "d": "x"
            }

            """
                .trimIndent(),
            document.formatted(),
        )
    }

    @Test
    fun formattedEscapesStringsAsJsonStringifyDoes() {
        val document =
            JsonParser.parse(""""quote \" slash \\ tab \t control \u0001 pair \ud83d\ude00"""")

        assertEquals(
            """"quote \" slash \\ tab \t control \u0001 pair ${"\ud83d\ude00"}"""" + "\n",
            document.formatted(),
        )
    }

    @Test
    fun invalidDocumentsAreRefused() {
        for (text in listOf("{", "[1,]", "01", "\"\\ud800\"", "{} x", "nul", "\"a\u0001\"")) {
            assertThrows(text, JsonSyntaxException::class.java) { JsonParser.parse(text) }
        }
    }

    @Test
    fun invalidUtf8IsRefused() {
        assertThrows(JsonSyntaxException::class.java) {
            JsonParser.parse(byteArrayOf('"'.code.toByte(), 0xC3.toByte(), '"'.code.toByte()))
        }
    }
}
