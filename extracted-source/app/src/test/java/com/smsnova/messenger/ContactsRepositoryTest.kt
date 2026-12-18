package com.smsnova.messenger

import com.smsnova.messenger.util.ContactNumber
import com.smsnova.messenger.util.ContactsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContactsRepositoryTest {
    @Test
    fun normalizeUnifies() {
        val a = ContactNumber.normalize("+98 912 123 4567")
        val b = ContactNumber.normalize("۰۹۱۲۱۲۳۴۵۶۷")
        val c = ContactNumber.normalize("00989121234567")
        assertEquals(a, b)
        assertEquals(b, c)
        assertEquals("9121234567", a)
    }

    @Test
    fun normalizeSkipsTextAndShort() {
        assertNull(ContactNumber.normalize("HAMRAH_AVAL"))
        assertNull(ContactNumber.normalize("123"))
    }

    @Test
    fun formatPhoneLtr() {
        val out = ContactsRepository.formatPhoneForDisplay("09121234567")
        assertEquals("0912 123 4567", out)
    }
}
