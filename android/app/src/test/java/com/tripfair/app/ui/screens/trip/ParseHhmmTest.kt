package com.tripfair.app.ui.screens.trip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ParseHhmmTest {
    @Test
    fun `valid times become minutes after midnight`() {
        assertEquals(0, parseHhmm("00:00"))
        assertEquals(8 * 60 + 5, parseHhmm(" 08:05 "))
        assertEquals(23 * 60 + 59, parseHhmm("23:59"))
    }

    @Test
    fun `malformed or out-of-range times are refused`() {
        listOf("", "8", "24:00", "12:60", "ab:cd", "1:2:3").forEach { assertNull(it, parseHhmm(it)) }
    }
}
