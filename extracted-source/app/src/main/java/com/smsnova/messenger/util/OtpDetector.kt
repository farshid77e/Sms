package com.smsnova.messenger.util

object OtpDetector {
    enum class Kind { OTP, COUPON, TRACKING }

    data class OtpResult(
        val code: String,
        val kind: Kind,
        val confidence: Float,
    )

    private val persianDigits = "۰۱۲۳۴۵۶۷۸۹"
    private val arabicDigits = "٠١٢٣٤٥٦٧٨٩"

    private fun normalizeDigits(s: String): String = s.map { c ->
        val pi = persianDigits.indexOf(c)
        if (pi >= 0) ('0' + pi) else {
            val ai = arabicDigits.indexOf(c)
            if (ai >= 0) ('0' + ai) else c
        }
    }.joinToString("")

    private val strongOtpKeywords = listOf(
        "کد تأیید", "کد تایید", "کد ورود", "کد فعال‌سازی", "کد فعالسازی",
        "کد امنیتی", "کد تصدیق", "رمز یکبار مصرف", "رمز پویا", "رمز دوم",
        "رمز عبور", "کد otp",
        "verification code", "confirmation code", "security code", "your code is",
        "code is", "one-time password", "one time password", "passcode",
        "login code", "activation code", "otp code", "otp", "code",
        "رمز", "کد", "pin",
    )

    private val couponKeywords = listOf(
        "کد تخفیف", "کد معرف", "coupon", "promo", "discount", "تخفیف", "معرف",
    )

    private val trackingKeywords = listOf(
        "کد رهگیری", "کد پیگیری", "شماره پیگیری", "شماره رهگیری", "tracking",
        "کد ملی", "کد پستی", "شماره تماس", "نحوه تماس", "تلفن", "phone", "contact",
    )

    private val nonOtpKeywords = couponKeywords + trackingKeywords

    private fun isPhoneLike(code: String, text: String, index: Int): Boolean {
        if (code.length in 10..11) return true
        val ctx = text.substring(maxOf(0, index - 6), minOf(text.length, index + code.length + 6))
        if (ctx.contains("09") && code.startsWith("09")) return true
        if (ctx.contains("+98")) return true
        if (code.startsWith("98") && code.length >= 10) return true
        return false
    }

    private fun isAmount(code: String, text: String, index: Int): Boolean {
        val before = text.substring(maxOf(0, index - 6), index)
        val after = text.substring(index + code.length, minOf(text.length, index + code.length + 8))
        val ctx = before + code + after
        val lowerAfter = after.lowercase().trimStart()
        val lowerBefore = before.lowercase().trimEnd()
        if (lowerAfter.startsWith("ریال") || lowerAfter.startsWith("تومان") ||
            lowerAfter.startsWith("هزار") || lowerAfter.startsWith("rial") ||
            lowerAfter.startsWith("toman")
        ) return true
        if (lowerBefore.endsWith("مبلغ") || lowerBefore.endsWith("amount")) return true
        // thousands separators in the code itself
        if (code.contains(",")) return true
        if (Regex("\\d{1,3}(,\\d{3})+").containsMatchIn(ctx)) return true
        return false
    }

    private fun isDateOrTime(code: String, text: String, index: Int): Boolean {
        val ctx = text.substring(maxOf(0, index - 12), minOf(text.length, index + code.length + 12))
        if (Regex("\\d{4}[./-]\\d{1,2}[./-]\\d{1,2}").containsMatchIn(ctx)) return true
        if (Regex("\\d{1,2}:\\d{2}").containsMatchIn(ctx)) return true
        if (Regex("\\d{4}[./-]\\d{1,2}[./-]\\d{1,2}").containsMatchIn(ctx)) return true
        return false
    }

    private fun isCardLike(code: String): Boolean = code.length == 16

    private fun kindForContext(ctxLower: String): Kind {
        if (couponKeywords.any { ctxLower.contains(it) }) return Kind.COUPON
        if (trackingKeywords.any { ctxLower.contains(it) }) return Kind.TRACKING
        return Kind.OTP
    }

    fun detect(body: String): List<OtpResult> {
        val normalized = normalizeDigits(body)
        val lower = normalized.lowercase()
        val results = mutableListOf<OtpResult>()
        val seen = mutableSetOf<String>()

        // Strong keyword positions for OTP scoring.
        val keywordHits = mutableListOf<Pair<Int, Int>>() // (keywordEnd, strength)
        for (kw in strongOtpKeywords) {
            val kwl = kw.lowercase()
            var pos = 0
            while (true) {
                val idx = lower.indexOf(kwl, pos)
                if (idx < 0) break
                keywordHits.add(idx + kw.length to kw.length)
                pos = idx + 1
            }
        }

        // Digit codes.
        val digitRegex = Regex("(?<!\\d)(\\d{4,8})(?!\\d)")
        for (m in digitRegex.findAll(normalized)) {
            val code = m.groupValues[1]
            val index = m.range.first
            if (seen.contains(code)) continue
            if (isCardLike(code)) continue
            if (isPhoneLike(code, normalized, index)) continue
            if (isAmount(code, normalized, index)) continue
            if (isDateOrTime(code, normalized, index)) continue

            val ctxStart = maxOf(0, index - 40)
            val ctxEnd = minOf(normalized.length, index + code.length + 40)
            val ctxLower = normalized.substring(ctxStart, ctxEnd).lowercase()
            val isNonOtp = nonOtpKeywords.any { ctxLower.contains(it) }

            // distance to nearest strong otp keyword end before this code
            val nearestKwEnd = keywordHits
                .filter { it.first <= index && index - it.first <= 25 }
                .maxByOrNull { it.first }?.first
            val within25 = nearestKwEnd != null

            val kind = if (isNonOtp) kindForContext(ctxLower) else if (within25) Kind.OTP else null
            if (kind == null) continue

            val distance = if (nearestKwEnd != null) (index - nearestKwEnd) else 26
            val baseConf = if (kind != Kind.OTP) 0.8f else (0.9f + (if (distance <= 3) 0.09f else 0f))
            val conf = baseConf.coerceIn(0f, 1f)

            seen.add(code)
            results.add(OtpResult(code, kind, conf))
        }

        // Alphanumeric (4-8) codes: only OTP when immediately after a strong OTP keyword;
        // otherwise classify as coupon/tracking when near a non-OTP keyword.
        val alnumTokenRegex = Regex("(?<![A-Za-z0-9])([A-Za-z0-9]{4,8})(?![A-Za-z0-9])")
        for (m in alnumTokenRegex.findAll(normalized)) {
            val code = m.groupValues[1]
            val index = m.range.first
            if (code.all { it.isDigit() }) continue
            if (seen.contains(code)) continue
            // Do not treat a keyword word itself (for example "code" or "otp") as a code.
            if (strongOtpKeywords.any { it.equals(code, ignoreCase = true) }) continue
            val ctxStart = maxOf(0, index - 40)
            val ctxEnd = minOf(normalized.length, index + code.length + 40)
            val ctxLower = normalized.substring(ctxStart, ctxEnd).lowercase()
            val isNonOtp = nonOtpKeywords.any { ctxLower.contains(it) }
            val nearestStrong = keywordHits
                .filter { it.first <= index && index - it.first <= 25 }
                .maxByOrNull { it.first }?.first
            val nearestNonOtp = nonOtpKeywords.flatMap { kw ->
                val kwl = kw.lowercase()
                generateSequence(normalized.lowercase().indexOf(kwl)) { prev ->
                    val n = normalized.lowercase().indexOf(kwl, prev + 1)
                    if (n < 0) null else n
                }.toList().map { it + kw.length }
            }.filter { it <= index && index - it <= 25 }
            val hasNonOtp = isNonOtp || nearestNonOtp.isNotEmpty()
            val prevSnippet = normalized.substring(maxOf(0, index - 12), index)
            val colonOtp = Regex("(?i)(code|کد|otp|رمز)\\s*[:：]\\s*$").containsMatchIn(prevSnippet)
            val immediatelyAfter = (nearestStrong != null && (index - nearestStrong) <= 8) || colonOtp
            val kind = when {
                hasNonOtp -> kindForContext(ctxLower)
                immediatelyAfter -> Kind.OTP
                else -> null
            }
            if (kind == null) continue
            val conf = if (kind == Kind.OTP) 0.92f else 0.8f
            seen.add(code)
            results.add(OtpResult(code, kind, conf))
        }

        // Sort by confidence desc.
        results.sortByDescending { it.confidence }

        // If two top candidates close, keep both (already all). Trim to top 3 if many.
        val top = results.firstOrNull()?.confidence ?: 0f
        val filtered = results.filter { it.confidence >= (top - 0.15f).coerceAtLeast(0f) }
        return if (filtered.isEmpty()) results.take(1) else filtered.take(4)
    }

    // Backwards-friendly helpers.
    fun detectBest(body: String): OtpResult? = detect(body).firstOrNull { it.kind == Kind.OTP } ?: detect(body).firstOrNull()

    fun detectCode(body: String): String? = detectBest(body)?.takeIf { it.kind == Kind.OTP }?.code

    fun detectCandidates(body: String): List<OtpResult> = detect(body)
    fun analyze(body: String): List<OtpResult> = detect(body)
    fun parse(body: String): List<OtpResult> = detect(body)
}
