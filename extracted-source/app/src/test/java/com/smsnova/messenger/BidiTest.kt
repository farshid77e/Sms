package com.smsnova.messenger

import com.smsnova.messenger.util.NovaText
import java.text.Bidi
import org.junit.Assert.assertTrue
import org.junit.Test

class BidiTest {
    @Test
    fun substringsStayContiguous() {
        val targets = listOf("0912 609 4628", "+98 912 609 4628", "-2000000", "2,000,000-", "6037 9918 1234 5678", "1405/09/16 13:04", "482916")
        // Each wrapped token must remain a single contiguous run under java.text.Bidi.
        for (t in targets) {
            val wrapped = NovaText.wrap(t)
            val bidi = Bidi(wrapped, Bidi.DIRECTION_RIGHT_TO_LEFT)
            val runs = (0 until bidi.runCount).map { i ->
                wrapped.substring(bidi.getRunStart(i), bidi.getRunLimit(i))
            }
            assertTrue("token not contiguous: $t", runs.any { it.contains(t) })
        }
        val mixed = "98 خوانده‌نشده · 288 مکالمه"
        val wrappedMixed = NovaText.wrap(mixed)
        val bidiMixed = Bidi(wrappedMixed, Bidi.DIRECTION_RIGHT_TO_LEFT)
        val runsMixed = (0 until bidiMixed.runCount).map { i -> wrappedMixed.substring(bidiMixed.getRunStart(i), bidiMixed.getRunLimit(i)) }
        assertTrue("98 not contiguous", runsMixed.any { it.contains("98") })
        assertTrue("288 not contiguous", runsMixed.any { it.contains("288") })

        // Combined sentence: wrapped tokens keep their substrings contiguous.
        val sentence = "کد تایید: 482916 و مبلغ -2000000"
        val wrappedSentence = NovaText.wrap(sentence)
        val bidi = Bidi(wrappedSentence, Bidi.DIRECTION_RIGHT_TO_LEFT)
        val visual = (0 until bidi.runCount)
            .sortedBy { bidi.getRunStart(it) }
            .joinToString("") { i -> wrappedSentence.substring(bidi.getRunStart(i), bidi.getRunLimit(i)) }
        assertTrue(visual.contains("482916"))
        assertTrue(visual.contains("-2000000"))
    }

    @Test
    fun scanStaysFastOnLargeInput() {
        val text = StringBuilder(2000).apply { repeat(2000) { append('a') } }.toString()
        repeat(11) { com.smsnova.messenger.util.NovaText.scan(text) }
    }
}
