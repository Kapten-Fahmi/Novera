package com.novera.app.data.db

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StringListCodecTest {

    @Test fun roundTrip_simpleValues() {
        val values = listOf("Fantasi", "Sci-Fi", "Petualangan")
        assertEquals(values, StringListCodec.decode(StringListCodec.encode(values)))
    }

    @Test fun roundTrip_escapesQuotesBackslashAndNewlines() {
        val values = listOf("kutip \"ganda\"", "garis\\miring", "baris\nbaru", "tab\there")
        val encoded = StringListCodec.encode(values)
        assertEquals(values, StringListCodec.decode(encoded))
        assertTrue(encoded.startsWith("["))
    }

    @Test fun roundTrip_unicode() {
        val values = listOf("é", "日本語", "emoji \uD83D\uDCD6")
        assertEquals(values, StringListCodec.decode(StringListCodec.encode(values)))
    }

    @Test fun decode_handlesEmptyAndMalformed() {
        assertEquals(emptyList<String>(), StringListCodec.decode(null))
        assertEquals(emptyList<String>(), StringListCodec.decode(""))
        assertEquals(emptyList<String>(), StringListCodec.decode("[]"))
        assertEquals(emptyList<String>(), StringListCodec.decode("[bukan-json"))
        assertEquals(emptyList<String>(), StringListCodec.decode("[1,2,3]"))
        assertEquals(emptyList<String>(), StringListCodec.decode("[\"tidak ditutup]"))
    }

    @Test fun decode_toleratesWhitespace() {
        assertEquals(listOf("a", "b"), StringListCodec.decode("[ \"a\" , \"b\" ]"))
    }
}
