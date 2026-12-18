package com.smsnova.messenger.util

/** Must stay in lockstep with the training project's TextNormalizer v1. */
internal object SpamTextNormalizer {
    const val VERSION = 1

    private val link = Regex("(?:https?://)?(?:[-\\p{L}\\p{M}\\p{N}_.]|(?:%[0-9a-fA-F]{2}))+(?:\\.[a-zA-Z]{2,})(?:/[^\\p{Z}\\p{javaWhitespace}]*)?")
    private val allDigits = "0-9۰-۹٠-٩"
    private val phone = Regex("(?:\\+|00)?(?:[$allDigits][\\p{Z}\\p{javaWhitespace}-]?){9,12}[$allDigits]")
    // Java regex treats supplementary emoji as code points, unlike .NET's UTF-16 regex ranges.
    private val emoji = Regex("[\\x{1F000}-\\x{1FBFF}\\x{2600}-\\x{26FF}\\x{2700}-\\x{27BF}]")
    private val date = Regex("[$allDigits]+/[$allDigits]+/[$allDigits]+")
    private val boundaryLeft = "(?<![\\p{L}\\p{N}_])"
    private val boundaryRight = "(?![\\p{L}\\p{N}_])"
    private val time24 = "($boundaryLeft([۰-۹]?[۰-۹]|۱[۰-۹]|۲[۰-۳]):[۰-۵][۰-۹](:[۰-۵][۰-۹])?$boundaryRight)"
    private val time12 = "($boundaryLeft([۱-۹]|۱[۰-۲]):[۰-۵][۰-۹](:[۰-۵][۰-۹])?[\\p{Z} ]?(AM|PM|am|pm)$boundaryRight)|" +
        "($boundaryLeft([۱-۹]|۱[۰-۲]):[۰-۵][۰-۹](:[۰-۵][۰-۹])?[\\p{Z} ]?(ص|ع)$boundaryRight)"
    private val time = Regex("$time24|$time12")
    private val ussd = Regex("[\\*\\#][$allDigits\\*]{2,15}\\#")
    private val digits = Regex("[$allDigits]+")
    private val english = Regex("[A-Za-z]+")
    private val whitespace = Regex("[\\p{Z}\\p{javaWhitespace}‌]+")

    fun normalize(input: String?): String {
        var text = input.orEmpty()
        text = link.replace(text, "[LINK_REMOVED]")
        text = phone.replace(text, "[MASKED_NUMBER]")
        text = emoji.replace(text, "")
        text = whitespace.replace(text, " ").trim()
        text = text.map { c ->
            when (c) {
                in '0'..'9' -> ('۰'.code + (c - '0')).toChar()
                in '٠'..'٩' -> ('۰'.code + (c - '٠')).toChar()
                else -> c
            }
        }.joinToString("")
        text = date.replace(text, "[DATE]")
        text = time.replace(text, "[TIME]")
        text = text.replace("ك", "ک").replace("ي", "ی").replace("ة", "ه").replace("لغو۱۱", "")
        text = ussd.replace(text, "[USSD_REMOVED]")
        text = digits.replace(text, "[RANDOM_NUMBER]")

        val protected = linkedMapOf(
            "[DATE]" to "%%%4%%%", "[TIME]" to "%%%5%%%",
            "[MASKED_NUMBER]" to "%%%6%%%", "[NAME]" to "%%%7%%%",
            "[ENGLISH]" to "%%%8%%%", "[LINK_REMOVED]" to "%%%1%%%",
            "[RANDOM_NUMBER]" to "%%%2%%%", "[USSD_REMOVED]" to "%%%3%%%",
        )
        protected.forEach { (token, marker) -> text = text.replace(token, marker) }
        text = english.replace(text, "[ENGLISH]")
        protected.forEach { (token, marker) -> text = text.replace(marker, token) }
        return text
    }
}
