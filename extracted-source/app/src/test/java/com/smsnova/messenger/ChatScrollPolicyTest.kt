package com.smsnova.messenger

import com.smsnova.messenger.ui.screens.ChatScrollPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatScrollPolicyTest {
    @Test
    fun firstLoadScrolls() {
        assertTrue(ChatScrollPolicy.shouldAutoScroll(null, 10L))
    }

    @Test
    fun newMessageScrolls() {
        assertTrue(ChatScrollPolicy.shouldAutoScroll(10L, 11L))
    }

    @Test
    fun sameNewestDoesNotScroll() {
        assertFalse(ChatScrollPolicy.shouldAutoScroll(10L, 10L))
    }

    @Test
    fun paginationKeepsNewestDoesNotScroll() {
        // Older messages load: newest id unchanged.
        assertFalse(ChatScrollPolicy.shouldAutoScroll(10L, 10L))
    }

    @Test
    fun nullNewestDoesNotScroll() {
        assertFalse(ChatScrollPolicy.shouldAutoScroll(10L, null))
    }
}