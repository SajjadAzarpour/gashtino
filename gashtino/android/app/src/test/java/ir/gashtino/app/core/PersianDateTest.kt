package ir.gashtino.app.core

import ir.gashtino.app.core.time.PersianDate
import ir.gashtino.app.core.time.PersianSeason
import ir.gashtino.app.core.time.season
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/**
 * Persian time tests from spec §13: midnight Tehran, Solar Hijri new year, season
 * boundary, leap date, and wall-clock shifts.
 */
class PersianDateTest {

    @Test fun nowruz_1403() {
        // 2024-03-20 == 1 Farvardin 1403 (nowruz)
        assertEquals(PersianDate(1403, 1, 1), PersianDate.of(LocalDate.of(2024, 3, 20)))
    }

    @Test fun nowruz_1404_and_leap_eve() {
        // 2025-03-21 == 1 Farvardin 1404; 1403 was a leap year (Esfand 30 days):
        assertEquals(PersianDate(1404, 1, 1), PersianDate.of(LocalDate.of(2025, 3, 21)))
        assertEquals(PersianDate(1403, 12, 30), PersianDate.of(LocalDate.of(2025, 3, 20)))
    }

    @Test fun roundTrip_all_days_over_40_years() {
        var d = LocalDate.of(2005, 3, 21)
        val end = LocalDate.of(2045, 3, 21)
        while (d.isBefore(end)) {
            val p = PersianDate.of(d)
            assertEquals("gregorian day $d roundtrip via $p", d, PersianDate.toGregorian(p))
            d = d.plusDays(1)
        }
    }

    @Test fun reference_dates() {
        // Well-known anchors (Iranian civil calendar).
        assertEquals(PersianDate(1388, 6, 1), PersianDate.of(LocalDate.of(2009, 8, 23)))
        // Leap year 1403: 22 Bahman fell on Feb 10, 2025, so Feb 12 = 24 Bahman.
        assertEquals(PersianDate(1403, 11, 24), PersianDate.of(LocalDate.of(2025, 2, 12)))
        assertEquals(PersianDate(1405, 6, 23), PersianDate.of(LocalDate.of(2026, 9, 14)))
    }

    @Test fun season_boundaries() {
        assertEquals(PersianSeason.SPRING, PersianDate(1403, 3, 31).season())
        assertEquals(PersianSeason.SUMMER, PersianDate(1403, 4, 1).season())
        assertEquals(PersianSeason.AUTUMN, PersianDate(1403, 7, 1).season())
        assertEquals(PersianSeason.WINTER, PersianDate(1403, 10, 1).season())
        // Month 12 must be winter (months 10–12).
        assertEquals(PersianSeason.WINTER, PersianDate(1403, 12, 30).season())
    }

    @Test fun tehran_new_year_boundary_midnight() {
        // 2024-03-20 00:30 Tehran is already 1 Farvardin 1403 while the same UTC instant
        // (2024-03-19 21:00Z) is a different Gregorian day — Tehran wall-clock governs.
        val tehran = java.time.ZonedDateTime.of(2024, 3, 20, 0, 30, 0, 0, ir.gashtino.app.core.time.Tehran)
        val utc = tehran.toInstant()
        assertEquals(java.time.LocalDate.of(2024, 3, 19), utc.atZone(java.time.ZoneOffset.UTC).toLocalDate())
        assertEquals(PersianDate(1403, 1, 1), PersianDate.of(utc.atZone(ir.gashtino.app.core.time.Tehran).toLocalDate()))
    }

    @Test fun user_wallclock_change_does_not_change_tehran_evaluation() {
        // A Tehran-based visit date computed from an Instant is timezone-of-device independent:
        val instant = java.time.Instant.parse("2026-09-14T03:00:00Z") // 06:30 Tehran
        val viaTehran = PersianDate.of(instant.atZone(ir.gashtino.app.core.time.Tehran).toLocalDate())
        val viaTokyoShifted = PersianDate.of(
            instant.atZone(java.time.ZoneId.of("Asia/Tokyo")) // device-local date would be Sep 14 12:00 → same greg date
                .withZoneSameInstant(ir.gashtino.app.core.time.Tehran).toLocalDate(),
        )
        assertEquals(viaTehran, viaTokyoShifted)
        assertEquals(PersianDate(1405, 6, 23), viaTehran)
    }
}
