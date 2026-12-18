package com.smsnova.messenger.util


import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.BidiFormatter
import android.text.TextDirectionHeuristics
import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import java.util.Locale

/**
 * Central text helper for Persian (RTL) messages.
 *
 * One function [format] is used everywhere message text is shown:
 * chat bubbles, conversation list snippet, search results, notifications,
 * OTP popup and widget. It detects phone/card/IBAN/number/URL/email tokens,
 * wraps each so the bidirectional algorithm keeps them in order, and adds
 * string annotations so callers can react to taps.
 */
object NovaText {
    const val URL_TAG = "URL"
    const val EMAIL_TAG = "EMAIL"
    const val PHONE_TAG = "PHONE"
    const val CARD_TAG = "CARD"
    const val IBAN_TAG = "IBAN"
    const val NUMBER_TAG = "NUMBER"

    /** Soft red for amounts that start with '-'. */
    val NEGATIVE_COLOR = com.smsnova.messenger.ui.theme.NovaNegativeColor
    /** Soft green for amounts that start with '+'. */
    val POSITIVE_COLOR = com.smsnova.messenger.ui.theme.NovaPositiveColor
    /** Very light purple for ordinary numbers (tappable). */
    val NUMBER_COLOR = com.smsnova.messenger.ui.theme.NovaNumberColor

    private val DEBIT_KEYWORDS = listOf("برداشت", "خرید", "پرداخت", "انتقال از", "کسر", "کارمزد", "قبض", "شارژ")
    private val CREDIT_KEYWORDS = listOf("واریز", "دریافت", "افزایش", "سود", "بازگشت")

    private val PERSIAN_DIGITS = "۰۱۲۳۴۵۶۷۸۹"
    private val ARABIC_DIGITS = "٠١٢٣٤٥٦٧٨٩"

    private fun isPersianLocale(): Boolean = Locale.getDefault().language == "fa"

    /** Convert Persian/Arabic digits to ASCII. Used only for detection. */
    fun normalizeDigits(s: String): String {
        var needs = false
        for (c in s) {
            if (PERSIAN_DIGITS.indexOf(c) >= 0 || ARABIC_DIGITS.indexOf(c) >= 0) { needs = true; break }
        }
        if (!needs) return s
        val sb = StringBuilder(s.length)
        for (c in s) {
            val pi = PERSIAN_DIGITS.indexOf(c)
            if (pi >= 0) sb.append(('0' + pi).toChar())
            else {
                val ai = ARABIC_DIGITS.indexOf(c)
                if (ai >= 0) sb.append(('0' + ai).toChar()) else sb.append(c)
            }
        }
        return sb.toString()
    }

    /** Display digits according to the user's setting (Latin by default). */
    fun displayDigits(s: String): String = NovaDigits.toLatin(s)

    fun displayDigits(s: String, mode: NovaDigits.Mode): String = when (mode) {
        NovaDigits.Mode.PERSIAN -> NovaDigits.toPersian(s)
        NovaDigits.Mode.LATIN -> NovaDigits.toLatin(s)
        NovaDigits.Mode.KEEP -> s
    }

    private val lre = "\u202A" // LRE
    private val pdf = "\u202C" // PDF
    private val lrm = "\u200E" // LRM

    /** Wrap a token so it is always laid out left-to-right. */
    fun wrap(token: String): String {
        // LRE/PDF with LRM guards: works on API 24+ and in java.text.Bidi.
        return "\u200E\u202A$token\u202C\u200E"
    }

    // Luhn check for card numbers.
    private fun luhn(digits: String): Boolean {
        if (digits.length < 13) return false
        var sum = 0
        var parity = digits.length % 2
        for (i in digits.indices) {
            var d = digits[i] - '0'
            if (i % 2 == parity) {
                d *= 2
                if (d > 9) d -= 9
            }
            sum += d
        }
        return sum % 10 == 0
    }

    private fun isCardToken(normalized: String): Boolean {
        val digits = normalized.filter { it.isDigit() }
        return digits.length == 16 && luhn(digits)
    }

    private fun isIbanToken(normalized: String): Boolean {
        val n = normalized.uppercase()
        return Regex("IR\\d{24}").matches(n)
    }

    private val urlRegex = Regex("(https?://\\S++|www\\.\\S++)", RegexOption.IGNORE_CASE)
    private val emailRegex = Regex("(?<![A-Za-z0-9._%+\\-])[A-Za-z0-9._%+\\-]{1,64}@[A-Za-z0-9.\\-]{1,255}\\.[A-Za-z]{2,24}")
    private val phoneRegex = Regex("(?:\\+|00)?\\d[\\d\\s\\-().]{5,}+\\d")
    private val ibanRegex = Regex("IR\\d{24}", RegexOption.IGNORE_CASE)
    private val longNumberRegex = Regex("\\d[\\d\\s,]{4,}+\\d|\\d{5,}+")
    /** Comma-grouped amount; kept as a token only when a sign is attached (e.g. "2,300,000-"). */
    private val groupedAmountRegex = Regex("\\d{1,3}(?:[,\\u066C]\\d{3})+")
    private const val AMT_TAG = "amt"
    /** Any number attached to a plus or minus sign, whatever its length. */
    private val signedNumberRegex = Regex("[+-]\\d[\\d,\\u066B\\u066C]*")

    // Combined scanner: walk the string char by char picking the longest match at each position.
    internal data class Token(val start: Int, val end: Int, val text: String, val type: String)

    internal fun scan(raw: String): List<Token> {
        val tokens = mutableListOf<Token>()
        val n = raw.length
        // Persian/Arabic digits map 1:1 to ASCII, so matching runs on the
        // normalized copy while the token text keeps the original characters.
        val norm = normalizeDigits(raw)

        // Collect every regex match once (O(n) per regex), then pick the
        // longest match at each starting position via a bucket array.
        // bestAt[i] holds the longest MatchResult whose range starts at i.
        val bestAt = arrayOfNulls<MatchResult>(n)
        val bestTypeAt = arrayOfNulls<String>(n)
        val patterns = listOf(
            urlRegex to URL_TAG,
            emailRegex to EMAIL_TAG,
            ibanRegex to IBAN_TAG,
            phoneRegex to PHONE_TAG,
            longNumberRegex to NUMBER_TAG,
            signedNumberRegex to NUMBER_TAG,
            groupedAmountRegex to AMT_TAG,
        )
        for ((r, type) in patterns) {
            for (m in r.findAll(norm)) {
                val si = m.range.first
                if (si < 0 || si >= n) continue
                val cur = bestAt[si]
                if (cur == null || m.value.length > cur.value.length) {
                    bestAt[si] = m
                    bestTypeAt[si] = type
                }
            }
        }

        var i = 0
        while (i < n) {
            val m = bestAt[i]
            if (m != null) {
                val bestType = bestTypeAt[i]!!
                var start = m.range.first
                var end = m.range.last + 1
                var sign = ""
                // A sign next to a number belongs to it. Without this the bidi
                // algorithm moves the sign to the wrong side ("2500002-").
                if (bestType != URL_TAG && bestType != EMAIL_TAG) {
                    if (start > 0 && (raw[start - 1] == '-' || raw[start - 1] == '+') &&
                        (start - 1 == 0 || !(raw[start - 2].isDigit() || raw[start - 2] == '-' || raw[start - 2] == '+'))
                    ) {
                        sign = raw[start - 1].toString()
                        start -= 1
                    }
                    if (end < n && (raw[end] == '-' || raw[end] == '+') &&
                        (end + 1 >= n || !(raw[end + 1].isDigit() || raw[end + 1] == '-' || raw[end + 1] == '+'))
                    ) {
                        if (sign.isEmpty()) sign = raw[end].toString()
                        end += 1
                    }
                }
                // refine card type
                val normToken = normalizeDigits(m.value)
                val digits = normToken.filter { it.isDigit() }
                val type = if (digits.length == 16 && isCardToken(normToken)) CARD_TAG else if (bestType == AMT_TAG) NUMBER_TAG else bestType
                tokens.add(Token(start, end, sign + raw.substring(m.range.first, m.range.last + 1), type))
                i = end
            } else {
                i++
            }
        }
        return tokens
    }

    /**
     * Color for a signed amount, or null when the number must stay neutral.
     * A 7-digit amount also matches the phone pattern, so the sign decides the
     * color and the token type is not enough on its own.
     */
    private fun signedColor(t: Token, enabled: Boolean): Color? {
        if (!enabled) return null
        if (t.type == URL_TAG || t.type == EMAIL_TAG || t.type == IBAN_TAG || t.type == CARD_TAG) return null
        val text = normalizeDigits(t.text).replace('\u066C', ',').replace('\u060C', ',').trim()
        if (text.isEmpty()) return null
        // Only amounts with a comma are colored. Numbers without a comma
        // (card/account numbers, balances, dates, phone numbers) stay neutral.
        if (!text.contains(',')) return null
        // A minus or plus that appears between digits (e.g. date ranges or
        // phone numbers) disqualifies the token: only a leading or trailing
        // sign counts as a signed amount.
        val core = text
        if (core.drop(1).dropLast(1).any { it == '-' || it == '+' }) return null
        val digits = text.count { it.isDigit() }
        // Long numbers with a plus are phone numbers with a country code,
        // unless they contain a comma (then they are an amount).
        if (t.type == PHONE_TAG && digits > 10) return null
        if (digits > 14) return null
        return when {
            text.startsWith("-") -> NEGATIVE_COLOR
            text.endsWith("-") -> NEGATIVE_COLOR
            text.startsWith("+") -> POSITIVE_COLOR
            else -> null
        }
    }

    /**
     * Only signed amounts (-/+) get a color. Comma amounts without a sign
     * stay purple (the default number color); card/account numbers too.
     */
    private fun contextAmountColor(t: Token, body: String): Color? {
        return null
    }

    /** Builds annotated text: bidi-safe, links/numbers underlined and tappable. */
    fun format(
        body: String,
        linkColor: Color = com.smsnova.messenger.ui.theme.NovaLinkColor,
        digitMode: NovaDigits.Mode = NovaDigits.Mode.LATIN,
        signedColors: Boolean = false,
        bankAmountRange: IntRange? = null,
        bankAmountColor: Color? = null,
    ): AnnotatedString {
        if (body.isEmpty()) return AnnotatedString("")
        val tokens = scan(body)
        return buildAnnotatedString {
            var last = 0
            for (t in tokens) {
                if (t.start > last) append(displayDigits(body.substring(last, t.start), digitMode))
                val start = length
                // display form
                val display = when (t.type) {
                    CARD_TAG -> {
                        val digits = normalizeDigits(t.text).filter { it.isDigit() }
                        // group 4-4-4-4
                        displayDigits(digits.chunked(4).joinToString(" "), digitMode)
                    }
                    PHONE_TAG, NUMBER_TAG, IBAN_TAG -> displayDigits(t.text, digitMode)
                    else -> t.text
                }
                // normalize digits for display for phone/number/iban already; for URL keep
                val wrapped = wrap(display)
                append(wrapped)
                val end = length
                // annotation tag
                addStringAnnotation(t.type, t.text, start, end)
                // style for urls
                if (t.type == URL_TAG || t.type == EMAIL_TAG) {
                    addStyle(
                        SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                        start,
                        end,
                    )
                } else if (bankAmountColor != null && bankAmountRange != null && t.start == bankAmountRange.first && t.end == bankAmountRange.last + 1) {
                    addStyle(SpanStyle(color = bankAmountColor, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), start, end)
                } else if (signedColor(t, signedColors) != null) {
                    addStyle(SpanStyle(color = signedColor(t, signedColors)!!), start, end)
                } else if (contextAmountColor(t, body) != null) {
                    addStyle(SpanStyle(color = contextAmountColor(t, body)!!), start, end)
                } else if (t.type == CARD_TAG || t.type == PHONE_TAG || t.type == NUMBER_TAG || t.type == IBAN_TAG) {
                    addStyle(SpanStyle(color = NUMBER_COLOR), start, end)
                }
                last = t.end
            }
            if (last < body.length) append(displayDigits(body.substring(last), digitMode))
        }
    }

    // Back-compat aliases
    fun prepare(raw: String, linkColor: Color): AnnotatedString = format(raw, linkColor)
    fun bidi(text: String): String {
        if (text.isEmpty()) return text
        // wrap whole? keep simple: run scan and wrap tokens
        val tokens = scan(text)
        val sb = StringBuilder(text.length + 16)
        var last = 0
        for (t in tokens) {
            sb.append(text, last, t.start)
            sb.append(wrap(t.text))
            last = t.end
        }
        sb.append(text, last, text.length)
        return sb.toString()
    }

    /**
     * Forces a right-to-left paragraph when the text has Persian/Arabic letters.
     * The leading RLM is a strong RTL character, so the layout direction is RTL
     * and the text starts at the right edge. Notifications use plain strings.
     */
    fun rtlParagraph(text: String): String {
        if (text.isEmpty()) return text
        val hasRtl = text.any { it in '\u0590'..'\u08FF' }
        if (!hasRtl) return text
        // RLE/PDF is a strong embedding and reliably flips the paragraph
        // direction in system surfaces (notifications) where a lone RLM is
        // sometimes ignored.
        return "\u202B" + text + "\u202C"
    }

    fun openLinkAt(context: Context, text: AnnotatedString, offset: Int) {
        // URL
        text.getStringAnnotations(URL_TAG, offset, offset).firstOrNull()?.let { ann ->
            openLink(context, ann.item)
            return
        }
        // EMAIL
        text.getStringAnnotations(EMAIL_TAG, offset, offset).firstOrNull()?.let { ann ->
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${ann.item}"))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try { context.startActivity(intent) } catch (e: Exception) { Log.e("SMSNova", "email failed", e) }
            return
        }
        // PHONE
        text.getStringAnnotations(PHONE_TAG, offset, offset).firstOrNull()?.let { ann ->
            // handled by caller via annotation; here just log
            return
        }
    }

    fun openLink(context: Context, url: String) {
        val full = if (url.startsWith("www.", true)) "https://$url" else url
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(full))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e("SMSNova", "openLink failed: $full", e)
        }
    }

    /** Extract digits only (ASCII) from a token. */
    fun digitsOnly(token: String): String = normalizeDigits(token).filter { it.isDigit() }
}
