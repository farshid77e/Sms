package com.smsnova.messenger.ui.designsystem

import androidx.compose.ui.text.AnnotatedString
import com.smsnova.messenger.util.NovaDigits
import com.smsnova.messenger.util.NovaText as UtilNovaText
import com.smsnova.messenger.util.JalaliConverter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object NovaFormat {
    fun displayText(raw: String, digitMode: NovaDigits.Mode = NovaDigits.Mode.LATIN): AnnotatedString {
        return UtilNovaText.format(raw, digitMode = digitMode)
    }

    fun phone(raw: String): String {
        val t = raw.trim()
        val digits = UtilNovaText.normalizeDigits(t).filter { it.isDigit() }
        val plus = t.startsWith("+") || t.startsWith("00")
        var rest = digits
        if (plus && rest.startsWith("98") && rest.length > 10) rest = rest.drop(2)
        val formattedLocal = if (rest.length == 11 && rest.startsWith("0")) {
            "${rest.substring(0, 4)} ${rest.substring(4, 7)} ${rest.substring(7, 11)}"
        } else if (rest.length == 10) {
            "${rest.substring(0, 3)} ${rest.substring(3, 6)} ${rest.substring(6, 10)}"
        } else {
            rest
        }
        return if (plus) "+98 $formattedLocal".trim() else formattedLocal
    }

    fun number(n: Number): String = String.format(Locale.US, "%,d", n.toLong())

    fun time(ts: Long): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.US)
        return sdf.format(Date(ts))
    }

    fun dateJalali(ts: Long): String {
        return try {
            val c = java.util.Calendar.getInstance().apply { timeInMillis = ts }
            val (jy, jm, jd) = JalaliConverter.gregorianToJalali(c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH) + 1, c.get(java.util.Calendar.DAY_OF_MONTH))
            "${jd} ${JalaliConverter.jalaliMonthNames.getOrElse(jm - 1) { "" }} ${jy}"
        } catch (e: Exception) { ts.toString() }
    }

    fun count(n: Int): String = n.toString()
}
