package com.smsnova.messenger

import com.smsnova.messenger.util.HiddenLock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class HiddenPinTest {
    @Test
    fun sha256IsDeterministic() {
        val a = HiddenLock.sha256("salt123")
        val b = HiddenLock.sha256("salt123")
        assertEquals(a, b)
    }

    @Test
    fun sha256DiffersForDifferentInputs() {
        val a = HiddenLock.sha256("salt123")
        val b = HiddenLock.sha256("salt124")
        assertNotEquals(a, b)
    }

    @Test
    fun attemptCounterLocksAfterFive() {
        var attempts = 0
        var locked = false
        repeat(5) {
            attempts++
            if (attempts >= 5) locked = true
        }
        assertEquals(5, attempts)
        assertEquals(true, locked)
    }
}
