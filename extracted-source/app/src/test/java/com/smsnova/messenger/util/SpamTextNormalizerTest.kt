package com.smsnova.messenger.util

import org.junit.Assert.assertEquals
import org.junit.Test

class SpamTextNormalizerTest {
    @Test
    fun normalizesPersianNumbersDatesTimesLinksAndPhoneNumbers() {
        assertEquals(
            "ثبت نام در [LINK_REMOVED] و [LINK_REMOVED]",
            SpamTextNormalizer.normalize("ثبت نام در https://example.com/register?id=42 و www.shop.ir"),
        )
        assertEquals(
            "با شماره [MASKED_NUMBER] یا [MASKED_NUMBER] تماس بگیرید",
            SpamTextNormalizer.normalize("با شماره 09121234567 یا +98 912 123 4567 تماس بگیرید"),
        )
        assertEquals(
            "جلسه [DATE] ساعت [TIME] برگزار می شود",
            SpamTextNormalizer.normalize("جلسه 1402/05/12 ساعت 14:30 برگزار می‌شود"),
        )
        assertEquals(
            "کد تایید شما: [RANDOM_NUMBER]",
            SpamTextNormalizer.normalize("کد تایید شما: ۴۸۲۹۱۵"),
        )
    }

    @Test
    fun removesEmojiAndNormalizesArabicLetters() {
        assertEquals("عالی بود ممنون", SpamTextNormalizer.normalize("عالی بود 😀👍 ممنون ❤"))
        assertEquals("کیک و میوه با هدیه", SpamTextNormalizer.normalize("كيك و ميوه با هديه"))
    }

    @Test
    fun extractsWordAndCharacterNgrams() {
        val actual = SpamFeatureExtractor.count("ab").keys
        val expected = setOf(
            "c:\u0002", "c:\u0002a", "c:\u0002ab", "c:\u0002ab\u0003", "c:\u0003",
            "c:a", "c:ab", "c:ab\u0003", "c:b", "c:b\u0003", "w:ab",
        )
        assertEquals(expected, actual)
    }
}
