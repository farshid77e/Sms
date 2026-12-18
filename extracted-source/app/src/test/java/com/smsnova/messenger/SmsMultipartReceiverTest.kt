package com.smsnova.messenger

import com.smsnova.messenger.data.repository.FallbackFragment
import com.smsnova.messenger.data.repository.SmsSyncFallback
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SmsMultipartReceiverTest {
    @Test
    fun threePartsFromOneSenderBecomeOneMessageAndOneNotification() = runBlocking {
        // Three PDUs of one multipart SMS from the same sender, in array order.
        val parts = listOf(
            SmsPart("+989120000001", "الف", 1_700_000_000_000L),
            SmsPart("+989120000001", "ب", 1_700_000_000_500L),
            SmsPart("+989120000001", "ج", 1_700_000_001_000L),
        )
        val messages = ArrayList<SmsGroup>()
        var notifications = 0
        SmsPartGrouping.process(parts) { group ->
            // The receiver stores one Message and calls showIncoming once here.
            messages.add(group)
            notifications++
        }
        assertEquals(1, messages.size)
        assertEquals("الفبج", messages[0].body)
        assertEquals("+989120000001", messages[0].address)
        assertEquals(1_700_000_000_000L, messages[0].timestampMillis)
        assertEquals(1, notifications)
    }

    @Test
    fun partsFromDifferentSendersStaySeparate() = runBlocking {
        val parts = listOf(
            SmsPart("111", "a", 10L),
            SmsPart("222", "x", 20L),
            SmsPart("111", "b", 30L),
        )
        val groups = SmsPartGrouping.group(parts)
        assertEquals(2, groups.size)
        assertEquals("ab", groups[0].body)
        assertEquals("x", groups[1].body)
    }

    @Test
    fun zeroTimestampFallsBackToNow() {
        val groups = SmsPartGrouping.group(listOf(SmsPart("111", "متن", 0L)))
        assertEquals(1, groups.size)
        assert(groups[0].timestampMillis > 0L)
    }

    @Test
    fun syncFallbackMatchesExactBodyWithinTwoMinutes() {
        val exact = SmsSyncFallback.pick(
            listOf(FallbackFragment(1, 100_000L, "hello")),
            100_000L + 120_000L,
            "hello",
        )
        assertNotNull(exact)
        assertEquals(1L, exact!!.primaryId)
        assertNull(
            SmsSyncFallback.pick(
                listOf(FallbackFragment(1, 100_000L, "hello")),
                100_000L + 120_001L,
                "hello",
            )
        )
    }

    @Test
    fun syncFallbackMatchesConcatenatedFragmentsInWindow() {
        val fragments = listOf(
            FallbackFragment(1, 100_000L, "الف"),
            FallbackFragment(2, 101_000L, "ب"),
            FallbackFragment(3, 102_000L, "ج"),
        )
        val pick = SmsSyncFallback.pick(fragments, 103_000L, "الفبج")
        assertNotNull(pick)
        assertEquals(1L, pick!!.primaryId)
        assertEquals(listOf(2L, 3L), pick.duplicateIds)
        assertNull(SmsSyncFallback.pick(fragments, 400_000L, "الفبج"))
    }
}
