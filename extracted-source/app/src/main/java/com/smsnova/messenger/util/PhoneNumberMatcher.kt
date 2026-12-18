package com.smsnova.messenger.util

import android.telephony.PhoneNumberUtils

/** Compares stored sender numbers while tolerating country-code and formatting differences. */
object PhoneNumberMatcher {
    fun matches(first: String, second: String): Boolean {
        val a = first.trim()
        val b = second.trim()
        if (a.isEmpty() || b.isEmpty()) return false
        if (a == b) return true
        return try {
            PhoneNumberUtils.compare(a, b)
        } catch (_: Exception) {
            false
        }
    }
}
