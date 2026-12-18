package com.smsnova.messenger.util


import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Date and time labels. Persian locale uses the Jalali calendar. */
object NovaDate {

    fun time(ts: Long): String =
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ts))

    private fun useJalali(): Boolean = Locale.getDefault().language == "fa"

    private fun jalaliParts(ts: Long): Triple<Int, Int, Int> {
        val c = Calendar.getInstance().apply { timeInMillis = ts }
        return JalaliConverter.gregorianToJalali(
            c.get(Calendar.YEAR),
            c.get(Calendar.MONTH) + 1,
            c.get(Calendar.DAY_OF_MONTH),
        )
    }

    private fun toDisplay(n: Int): String =
        if (Locale.getDefault().language == "fa") NovaText.displayDigits(n.toString()) else n.toString()

    private fun jalaliDayMonth(ts: Long): String {
        val (_, jm, jd) = jalaliParts(ts)
        return "${toDisplay(jd)} ${JalaliConverter.jalaliMonthNames.getOrElse(jm - 1) { "" }}"
    }

    /** Relative stamp like "2 دقیقه پیش" for the conversation list. */
    fun relativeStamp(ts: Long, yesterday: String): String {
        if (ts <= 0L) return ""
        val diffMs = System.currentTimeMillis() - ts
        if (diffMs < 0) return listStamp(ts, yesterday)
        val mins = diffMs / 60000L
        if (mins < 1) return "همین الان"
        if (mins < 60) return NovaDigits.toPersian(mins.toString()) + " دقیقه پیش"
        val hours = mins / 60
        if (hours < 24) return NovaDigits.toPersian(hours.toString()) + " ساعت پیش"
        val days = hours / 24
        if (days == 1L) return yesterday
        if (days < 7) return NovaDigits.toPersian(days.toString()) + " روز پیش"
        return listStamp(ts, yesterday)
    }

    /** Small stamp used by the conversation list. */
    fun listStamp(ts: Long, yesterday: String): String {
        if (ts <= 0L) return ""
        val now = Calendar.getInstance()
        val then = Calendar.getInstance().apply { timeInMillis = ts }
        val sameYear = now.get(Calendar.YEAR) == then.get(Calendar.YEAR)
        val dayDiff = now.get(Calendar.DAY_OF_YEAR) - then.get(Calendar.DAY_OF_YEAR)
        return when {
            sameYear && dayDiff == 0 -> time(ts)
            sameYear && dayDiff == 1 -> yesterday
            useJalali() -> jalaliDayMonth(ts)
            else -> SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(ts))
        }
    }

    /** Day divider label inside a chat. */
    fun dayLabel(ts: Long, today: String, yesterday: String): String {
        val now = Calendar.getInstance()
        val then = Calendar.getInstance().apply { timeInMillis = ts }
        val sameYear = now.get(Calendar.YEAR) == then.get(Calendar.YEAR)
        val diff = now.get(Calendar.DAY_OF_YEAR) - then.get(Calendar.DAY_OF_YEAR)
        return when {
            sameYear && diff == 0 -> today
            sameYear && diff == 1 -> yesterday
            useJalali() -> {
                val (jy, jm, jd) = jalaliParts(ts)
                "${toDisplay(jd)} ${JalaliConverter.jalaliMonthNames.getOrElse(jm - 1) { "" }} ${toDisplay(jy)}"
            }
            else -> SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(ts))
        }
    }

    /** Date and time used by scheduled and banking lists. */
    fun dateTime(ts: Long): String {
        val clock = time(ts)
        if (!useJalali()) {
            return SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(Date(ts))
        }
        val (jy, jm, jd) = jalaliParts(ts)
        return "${toDisplay(jd)} ${JalaliConverter.jalaliMonthNames.getOrElse(jm - 1) { "" }} ${toDisplay(jy)}، $clock"
    }
}
