package ir.gashtino.app.core.time

import java.time.LocalDate
import java.time.ZoneId

/**
 * Solar Hijri (Jalaali) calendar — faithful Kotlin port of the jalaali-js tabular
 * algorithm (MIT-licensed reference implementation). Pure JVM, unit-testable.
 *
 * Visit dates are evaluated in Asia/Tehran wall-clock, never a fixed offset (spec §3).
 */
data class PersianDate(val year: Int, val month: Int, val day: Int) : Comparable<PersianDate> {
    override fun compareTo(other: PersianDate) =
        compareValuesBy(this, other, { it.year }, { it.month }, { it.day })

    companion object {
        fun now(): PersianDate = of(java.time.LocalDate.now(Tehran))

        fun of(date: LocalDate): PersianDate {
            val j = d2j(g2d(date.year, date.monthValue, date.dayOfMonth))
            return PersianDate(j.first, j.second, j.third)
        }

        fun toGregorian(pd: PersianDate): LocalDate {
            val g = d2g(j2d(pd.year, pd.month, pd.day))
            return LocalDate.of(g.first, g.second, g.third)
        }

        /** Inclusive Solar Hijri year of an Instant in Tehran time. */
        fun persianYearOf(instant: java.time.Instant): Int =
            of(instant.atZone(Tehran).toLocalDate()).year
    }
}

val Tehran: ZoneId = ZoneId.of("Asia/Tehran")

fun java.time.Instant.tehranDate(): LocalDate = atZone(Tehran).toLocalDate()
fun java.time.Instant.tehranPersian(): PersianDate = PersianDate.of(tehranDate())

enum class PersianSeason { SPRING, SUMMER, AUTUMN, WINTER }

/** Months 1–3 spring, 4–6 summer, 7–9 autumn, 10–12 winter (spec §3). */
fun PersianDate.season(): PersianSeason = when ((month - 1) / 3) {
    0 -> PersianSeason.SPRING
    1 -> PersianSeason.SUMMER
    2 -> PersianSeason.AUTUMN
    else -> PersianSeason.WINTER
}

/** Persian display format, e.g. ۱۴۰۵/۶/23-style without digit conversion. */
fun persianFormat(pd: PersianDate): String = "${pd.year}/${pd.month}/${pd.day}"

// ---- jalaali-js core (div/mod match JS truncation semantics) ----

private fun div(a: Int, b: Int): Int = a / b
private fun mod(a: Int, b: Int): Int = a - (a / b) * b

private val BREAKS = intArrayOf(
    -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210,
    1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178,
)

/** returns (leap, gy, march); leap = years since last leap year 0..4 */
private fun jalCal(jy: Int): Triple<Int, Int, Int> {
    val bl = BREAKS.size
    require(jy >= BREAKS[0] && jy < BREAKS[bl - 1]) { "Invalid Jalaali year $jy" }
    val gy = jy + 621
    var leapJ = -14
    var jp = BREAKS[0]
    var jump = 0
    var i = 1
    while (i < bl) {
        val jm = BREAKS[i]
        jump = jm - jp
        if (jy < jm) break
        leapJ = leapJ + div(jump, 33) * 8 + div(mod(jump, 33), 4)
        jp = jm
        i++
    }
    var n = jy - jp
    leapJ = leapJ + div(n, 33) * 8 + div(mod(n, 33) + 3, 4)
    if (mod(jump, 33) == 4 && jump - n == 4) leapJ += 1
    val leapG = div(gy, 4) - div((div(gy, 100) + 1) * 3, 4) - 150
    val march = 20 + leapJ - leapG
    if (jump - n < 6) n = n - jump + div(jump + 4, 33) * 33
    var leap = mod(mod(n + 1, 33) - 1, 4)
    if (leap == -1) leap = 4
    return Triple(leap, gy, march)
}

private fun g2d(gy: Int, gm: Int, gd: Int): Int {
    var d = div((gy + div(gm - 8, 6) + 100100) * 1461, 4) +
        div(153 * mod(gm + 9, 12) + 2, 5) + gd - 34840408
    d = d - div(div(gy + 100100 + div(gm - 8, 6), 100) * 3, 4) + 752
    return d
}

private fun d2g(jdn: Int): Triple<Int, Int, Int> {
    var j = 4 * jdn + 139361631
    j = j + div(div(4 * jdn + 183187720, 146097) * 3, 4) * 4 - 3908
    val i = div(mod(j, 1461), 4) * 5 + 308
    val gd = div(mod(i, 153), 5) + 1
    val gm = mod(div(i, 153), 12) + 1
    val gy = div(j, 1461) - 100100 + div(8 - gm, 6)
    return Triple(gy, gm, gd)
}

private fun j2d(jy: Int, jm: Int, jd: Int): Int {
    val r = jalCal(jy)
    return g2d(r.second, 3, r.third) + (jm - 1) * 31 - div(jm, 7) * (jm - 7) + jd - 1
}

private fun d2j(jdn: Int): Triple<Int, Int, Int> {
    val gy = d2g(jdn).first
    var jy = gy - 621
    val r = jalCal(jy)
    val jdn1f = g2d(gy, 3, r.third)
    var k = jdn - jdn1f
    if (k >= 0) {
        if (k <= 185) {
            return Triple(jy, 1 + div(k, 31), mod(k, 31) + 1)
        }
        k -= 186
    } else {
        jy -= 1
        k += 179
        if (r.first == 1) k += 1
    }
    return Triple(jy, 7 + div(k, 30), mod(k, 30) + 1)
}
