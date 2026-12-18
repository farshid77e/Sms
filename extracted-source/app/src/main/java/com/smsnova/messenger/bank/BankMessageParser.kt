package com.smsnova.messenger.bank


data class BankTx(
    val direction: Direction,
    val amount: Long?,
    val amountRange: IntRange? = null,
    val currency: String = "ریال",
    val balance: Long? = null,
    val card: String? = null,
    val account: String? = null,
    val merchant: String? = null,
    val dateTime: String? = null,
    val bankName: String? = null,
)

enum class Direction { DEBIT, CREDIT, INFO }

object BankMessageParser {
    private val persianDigits = "۰۱۲۳۴۵۶۷۸۹"
    private val arabicDigits = "٠١٢٣٤٥٦٧٨٩"

    private val debitKeywords = listOf(
        "برداشت", "خرید", "پرداخت", "انتقال از", "کسر", "کارمزد", "قبض", "شارژ",
        "پرداخت شد", "برداشت شد",
    )
    private val creditKeywords = listOf(
        "واریز", "دریافت", "افزایش", "سود", "بازگشت", "به حساب شما",
    )
    private val balanceKeywords = listOf("مانده حساب", "موجودی", "مانده")

    private val digitsRegex = Regex("""\d+""")
    private val cardMaskRegex = Regex("""\d{4}\*+\d{4}""")
    private val merchantRegex = Regex("""از\s+فروشگاه\s+(.+?)(?:\n|مانده|موجودی|ریال|تومان|$)""")
    private val dateRegex = Regex("""\d{4}/\d{2}/\d{2}""")
    private val timeRegex = Regex("""\d{1,2}:\d{2}""")
    private val signedLine1Regex = Regex("""(?m)^\s*([+-])(\d+)\s*$""")
    private val signedLine2Regex = Regex("""(?m)^\s*(\d+)([+-])\s*$""")
    private val amountKeyword1Regex = Regex("""مبلغ\s*(\d+)""")
    private val amountKeyword2Regex = Regex("""(?:برداشت|خرید|پرداخت|انتقال|کسر|کارمزد|قبض|شارژ|واریز|دریافت|افزایش|سود|بازگشت)[^\d]{0,20}(\d+)""")
    private val amountRangeRegex = Regex("""[-+−–]?\d[\d\s,٬،]*\d|[-+−–]?\d""")
    private val amountRangeStripRegex = Regex("""[\s,٬،]""")

    fun parse(body: String): BankTx? {
        if (body.isBlank()) return null
        val norm = normalize(body)

        val currency = when {
            norm.contains("تومان") -> "تومان"
            norm.contains("IRR") -> "IRR"
            else -> "ریال"
        }

        val balance = findBalance(norm)
        val card = findCard(norm)
        val merchant = findMerchant(norm)
        val dateTime = findDateTime(norm)
        val bankName = norm.lineSequence().firstOrNull()?.trim()?.takeIf { it.contains("بانک") }

        val signed = findSignedAmount(norm)
        val amountFromSign = signed.second
        val directionFromSign = signed.first

        val amount = amountFromSign ?: findAmountByKeyword(norm, balance)

        val direction = when {
            directionFromSign != null -> directionFromSign
            amount != null -> {
                val debitHit = nearestKeyword(norm, debitKeywords, amountPosition(norm, amount))
                val creditHit = nearestKeyword(norm, creditKeywords, amountPosition(norm, amount))
                when {
                    debitHit != null && creditHit == null -> Direction.DEBIT
                    creditHit != null && debitHit == null -> Direction.CREDIT
                    debitHit != null && creditHit != null -> {
                        if (debitHit <= creditHit) Direction.DEBIT else Direction.CREDIT
                    }
                    debitKeywords.any { norm.contains(it) } && !creditKeywords.any { norm.contains(it) } -> Direction.DEBIT
                    creditKeywords.any { norm.contains(it) } && !debitKeywords.any { norm.contains(it) } -> Direction.CREDIT
                    debitKeywords.any { norm.contains(it) } -> Direction.DEBIT
                    else -> Direction.INFO
                }
            }
            balance != null -> Direction.INFO
            else -> Direction.INFO
        }

        val finalDirection = if (amount == null && balance != null &&
            debitKeywords.none { norm.contains(it) } && creditKeywords.none { norm.contains(it) }
        ) Direction.INFO else direction

        if (amount == null && balance == null) return null

        val amountRange = amount?.let { findAmountRange(body, it) }
        return BankTx(
            direction = finalDirection,
            amount = amount,
            amountRange = amountRange,
            currency = currency,
            balance = balance,
            card = card,
            account = null,
            merchant = merchant,
            dateTime = dateTime,
            bankName = bankName,
        )
    }

    fun normalize(s: String): String {
        var out = s.map { c ->
            val pi = persianDigits.indexOf(c)
            if (pi >= 0) ('0' + pi)
            else {
                val ai = arabicDigits.indexOf(c)
                if (ai >= 0) ('0' + ai) else c
            }
        }.joinToString("")
        out = out.replace('−', '-').replace('–', '-').replace('﹣', '-').replace('‑', '-')
        out = out.replace("\u200C", "").replace("\u200F", "").replace("\u200E", "")
            .replace("\u202A", "").replace("\u202B", "").replace("\u202C", "")
        out = out.replace(",", "").replace("٬", "").replace("،", "")
        return out
    }

    private fun findBalance(text: String): Long? {
        for (kw in balanceKeywords) {
            val idx = text.indexOf(kw)
            if (idx >= 0) {
                val sub = text.substring(idx)
                val m = digitsRegex.find(sub)
                if (m != null) return m.value.toLongOrNull()
            }
        }
        return null
    }

    private fun findCard(text: String): String? {
        val m = cardMaskRegex.find(text)
        if (m != null) return m.value.takeLast(4)
        return null
    }

    private fun findMerchant(text: String): String? {
        val m = merchantRegex.find(text)
        return m?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() }
    }

    private fun findDateTime(text: String): String? {
        val date = dateRegex.find(text)?.value
        val time = timeRegex.find(text)?.value
        return when {
            date != null && time != null -> "$date $time"
            date != null -> date
            time != null -> time
            else -> null
        }
    }

    private fun findSignedAmount(text: String): Pair<Direction?, Long?> {
        val m1 = signedLine1Regex.find(text)
        if (m1 != null) {
            val sign = m1.groupValues[1]
            val num = m1.groupValues[2].toLongOrNull()
            return if (sign == "-") Pair(Direction.DEBIT, num) else Pair(Direction.CREDIT, num)
        }
        val m2 = signedLine2Regex.find(text)
        if (m2 != null) {
            val num = m2.groupValues[1].toLongOrNull()
            val sign = m2.groupValues[2]
            return if (sign == "-") Pair(Direction.DEBIT, num) else Pair(Direction.CREDIT, num)
        }
        return Pair(null, null)
    }

    private fun findAmountByKeyword(text: String, balance: Long?): Long? {
        val patterns = listOf(
            amountKeyword1Regex,
            amountKeyword2Regex,
        )
        for (p in patterns) {
            val m = p.find(text)
            if (m != null) {
                val v = m.groupValues[1].toLongOrNull()
                if (v != null && v != balance) return v
            }
        }
        val nums = digitsRegex.findAll(text).map { it.value.toLongOrNull() }.filterNotNull().toList()
        for (n in nums) {
            if (n == balance) continue
            if (n.toString().length >= 13) continue
            return n
        }
        return null
    }

    private fun findAmountRange(original: String, amount: Long): IntRange? {
        val target = amount.toString()
        val regex = amountRangeRegex
        for (m in regex.findAll(original)) {
            // Avoid matching a number that is part of a larger digit run
            // (card/account numbers), which would wrongly color it.
            val prevOk = m.range.first == 0 || !original[m.range.first - 1].isDigit()
            val nextOk = m.range.last == original.length - 1 || !original[m.range.last + 1].isDigit()
            if (!prevOk || !nextOk) continue
            val norm = com.smsnova.messenger.util.NovaText.normalizeDigits(m.value).replace(amountRangeStripRegex, "")
            val stripped = norm.trimStart('+', '-', '−', '–')
            if (stripped == target) return m.range
        }
        return null
    }

    private fun amountPosition(text: String, amount: Long?): Int {
        if (amount == null) return -1
        return text.indexOf(amount.toString()).takeIf { it >= 0 } ?: -1
    }

    private fun nearestKeyword(text: String, keywords: List<String>, pos: Int): Int? {
        if (pos < 0) return null
        var best: Int? = null
        for (kw in keywords) {
            var idx = text.indexOf(kw)
            while (idx >= 0) {
                val dist = kotlin.math.abs(idx - pos)
                if (best == null || dist < best!!) best = dist
                idx = text.indexOf(kw, idx + 1)
            }
        }
        return if (best != null && best!! <= 40) best else null
    }
}
