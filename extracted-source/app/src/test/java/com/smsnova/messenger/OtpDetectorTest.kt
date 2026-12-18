package com.smsnova.messenger

import com.smsnova.messenger.util.OtpDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OtpDetectorTest {
    @Test
    fun detectsCode() {
        assertEquals("123456", OtpDetector.detectCode("Your code is 123456"))
    }
    @Test
    fun detectsPlainCodeKeyword() {
        assertEquals("9999", OtpDetector.detectCode("code 9999"))
        assertEquals("123456", OtpDetector.detectCode("Code 123456"))
        assertEquals("4821", OtpDetector.detectCode("verification code: 4821"))
        assertEquals("7788", OtpDetector.detectCode("Confirmation Code 7788"))
        assertEquals("5566", OtpDetector.detectCode("SECURITY CODE: 5566"))
    }

    @Test
    fun detectsPersianContext() {
        assertEquals("482916", OtpDetector.detectCode("کد تایید شما 482916"))
        assertEquals("1234", OtpDetector.detectCode("رمز یکبار مصرف: 1234"))
    }

    @Test
    fun detectsEnglishContext() {
        assertEquals("6789", OtpDetector.detectCode("Your code is 6789"))
        assertEquals("ABC123", OtpDetector.detectCode("code:ABC123"))
    }

    @Test
    fun detectsPersianDigits() {
        assertEquals("482916", OtpDetector.detectCode("کد تایید شما ۴۸۲۹۱۶"))
    }

    @Test
    fun ignoresPricesPhonesAmountsAndDates() {
        assertEquals(null, OtpDetector.detectCode("مبلغ 2,000,000 ریال خرید شد"))
        assertEquals(null, OtpDetector.detectCode("+98 912 043 1095"))
        assertEquals(null, OtpDetector.detectCode("برداشت 1,500,000 ریال مانده 2,300,000"))
        assertEquals(null, OtpDetector.detectCode("1405/09/16 ساعت 13:04"))
    }

    @Test
    fun newSpecCases() {
        val couponMsg = "کد تخفیف: 75YD4M ... نحوه تماس 72656"
        val res = OtpDetector.detect(couponMsg)
        assertTrue(res.none { it.kind == OtpDetector.Kind.OTP })
        assertTrue(res.any { it.code == "75YD4M" && it.kind == OtpDetector.Kind.COUPON })
        assertEquals("72656", OtpDetector.detectCode("کد تأیید شما: 72656"))
        assertEquals("123456", OtpDetector.detectCode("رمز پویا: 123456 مبلغ 250000 ریال"))
        assertEquals("4821", OtpDetector.detectCode("code is 4821, call 09121234567"))
    }
}
