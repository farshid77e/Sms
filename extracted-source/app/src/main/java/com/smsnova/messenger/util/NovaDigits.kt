package com.smsnova.messenger.util


object NovaDigits {
    enum class Mode { PERSIAN, LATIN, KEEP }

    private val persian = "۰۱۲۳۴۵۶۷۸۹"
    private val arabic = "٠١٢٣٤٥٦٧٨٩"

    fun toPersian(s: String): String = s.map { c ->
        if (c in '0'..'9') persian[c - '0'] else c
    }.joinToString("")

    fun toLatin(s: String): String = s.map { c ->
        val pi = persian.indexOf(c)
        if (pi >= 0) ('0' + pi)
        else {
            val ai = arabic.indexOf(c)
            if (ai >= 0) ('0' + ai) else c
        }
    }.joinToString("")

    // Maps the stored setting (0 = Latin, 1 = Persian, 2 = keep) to the mode.
    fun modeFromInt(v: Int): Mode = when (v) {
        0 -> Mode.LATIN
        1 -> Mode.PERSIAN
        2 -> Mode.KEEP
        else -> Mode.LATIN
    }

    fun format(text: String, mode: Mode = Mode.LATIN): String = when (mode) {
        Mode.PERSIAN -> toPersian(text)
        Mode.LATIN -> toLatin(text)
        Mode.KEEP -> text
    }
}