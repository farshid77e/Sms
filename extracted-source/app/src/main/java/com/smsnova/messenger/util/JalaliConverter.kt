package com.smsnova.messenger.util


object JalaliConverter {

    private val gDaysInMonth = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)

    /** Gregorian -> Jalali. Matches the standard jalaali-js output. */
    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        val gy2 = if (gm > 2) gy + 1 else gy
        val days = 355666 + 365 * gy + (gy2 + 3) / 4 - (gy2 + 99) / 100 + (gy2 + 399) / 400 +
            gd + gDaysInMonth[gm - 1]
        var jy = -1595 + 33 * (days / 12053)
        var rem = days % 12053
        jy += 4 * (rem / 1461)
        rem %= 1461
        if (rem > 365) {
            jy += (rem - 1) / 365
            rem = (rem - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (rem < 186) {
            jm = 1 + rem / 31
            jd = 1 + rem % 31
        } else {
            rem -= 186
            jm = 7 + rem / 30
            jd = 1 + rem % 30
        }
        return Triple(jy, jm, jd)
    }

    /** Jalali -> Gregorian (inverse). */
    fun jalaliToGregorian(jy: Int, jm: Int, jd: Int): Triple<Int, Int, Int> {
        // Convert via Julian Day number, mirroring jalaali-js.
        val breaks = intArrayOf(-61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210, 1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178)
        var jp = breaks[0]
        var jump = 0
        var i = 1
        while (i < breaks.size) {
            val jm2 = breaks[i]
            val jmpp = jm2 - jp
            if (jy < jm2) { jump = jmpp; break }
            jp = jm2
            i++
        }
        if (i == breaks.size) {
            jump = breaks[breaks.size - 1] - breaks[breaks.size - 2]
        }
        val n = jy - jp
        var leapJ = -14
        var jp2 = breaks[0]
        var ii = 1
        while (ii < breaks.size) {
            val jmm = breaks[ii]
            val jmpp = jmm - jp2
            if (jy < jmm) break
            leapJ += jmpp / 33 * 8 + (jmpp % 33) / 4
            jp2 = jmm
            ii++
        }
        val nn = jy - jp2
        leapJ += nn / 33 * 8 + (nn % 33 + 3) / 4
        if (jump % 33 == 4 && jump - nn == 4) leapJ += 1
        val gy = jy + 621
        val leapG = gy / 4 - ((gy / 100 + 1) * 3) / 4 - 150
        val march = 20 + leapJ - leapG

        // jdn of Farvardin 1 of jy:
        val jdn1f = g2d(gy, 3, march)
        var k = (jd - 1) + (if (jm <= 6) (jm - 1) * 31 else (jm - 7) * 30 + 186)
        val jdn = jdn1f + k

        // d2g
        var j = 4 * jdn + 139361631
        j += ((4 * jdn + 183187720) / 146097 * 3 / 4) * 4 - 3908
        val idx = ((j % 1461 + 1461) % 1461) / 4 * 5 + 308
        var gd = (idx % 153) / 5 + 1
        val gm = (idx / 153) % 12 + 1
        val ggy = j / 1461 - 100100 + (8 - gm) / 6
        // adjust gd already
        return Triple(ggy, gm, gd)
    }

    private fun g2d(gy: Int, gm: Int, gd: Int): Int {
        var d = ((gy + (gm - 8) / 6 + 100100) * 1461) / 4 +
            (153 * ((gm + 9) % 12) + 2) / 5 + gd - 34840408
        d = d - (((gy + 100100 + (gm - 8) / 6) / 100) * 3) / 4 + 752
        return d
    }

    val jalaliMonthNames = listOf("فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور", "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند")
}