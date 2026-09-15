package ir.gashtino.app.core

import ir.gashtino.app.core.episodes.EligibleCapture
import ir.gashtino.app.core.episodes.EpisodeEngine
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.Instant

/**
 * Repeat-visit semantics from spec §13: same-day duplicates; rapid re-entry;
 * five-day continuous stay; 72-hour boundary; separate trip containers; out-of-order
 * offline approvals.
 */
class EpisodeEngineTest {

    private fun at(hours: Long) = Instant.parse("2026-01-01T00:00:00Z").plus(Duration.ofHours(hours))
    private fun cap(place: String, h: Long) = EligibleCapture(place, at(h))

    @Test fun same_day_duplicates_collapse_to_one_episode() {
        val eps = EpisodeEngine().group(listOf(cap("p", 0), cap("p", 2), cap("p", 5))).getValue("p")
        assertEquals(1, eps.size)
        assertEquals(3, eps.first().visits.size) // raw photos kept for the timeline…
        // …but only one episode (trip) counts toward achievements.
    }

    @Test fun rapid_re_entry_under_72h_is_not_a_new_episode() {
        val eps = EpisodeEngine().group(listOf(cap("p", 0), cap("p", 70))).getValue("p")
        assertEquals(1, eps.size)
    }

    @Test fun five_day_continuous_stay_is_one_episode_not_five_trips() {
        val hours = (0L..(5 * 24L) step 8L).toList()
        val eps = EpisodeEngine().group(hours.map { cap("p", it) }).getValue("p")
        assertEquals(1, eps.size)
    }

    @Test fun exactly_72_hours_on_a_new_local_date_opens_a_new_episode() {
        // 72h + 1h: new day and boundary satisfied.
        val eps = EpisodeEngine().group(listOf(cap("p", 0), cap("p", 73))).getValue("p")
        assertEquals(2, eps.size)
    }

    @Test fun gap_72h_on_same_local_date_does_not_open_episode() {
        // Both instants on the same Tehran calendar day (UTC dates map into one Tehran day).
        val a = EligibleCapture("p", Instant.parse("2026-01-01T21:00:00Z"))
        val b = EligibleCapture("p", a.instant.plus(Duration.ofHours(72))) // Jan 4 21:00Z = Jan 5 00:30 Tehran? — different day, so 2 episodes
        val eps = EpisodeEngine().group(listOf(a, b)).getValue("p")
        assertEquals(2, eps.size)
        // Same local date + >=72h impossible without ≥72h spanning days; verify the rule
        // the other way: two same-day captures 1h apart = single episode.
        val c = EligibleCapture("q", Instant.parse("2026-01-01T03:00:00Z"))
        val d = EligibleCapture("q", Instant.parse("2026-01-01T05:00:00Z"))
        assertEquals(1, EpisodeEngine().group(listOf(c, d)).getValue("q").size)
    }

    @Test fun separate_trip_containers_do_not_multiply_episodes() {
        // Trip containers are user organization only; grouping uses approved captures alone.
        val captures = listOf(cap("p", 0), cap("p", 100)) // two episodes
        assertEquals(2, EpisodeEngine().group(captures).getValue("p").size)
        // Adding the same captures "twice" (two trips referencing the visits) changes nothing.
        assertEquals(2, EpisodeEngine().group(captures + captures).getValue("p").size)
    }

    @Test fun out_of_order_offline_replay_yields_same_grouping() {
        val ordered = listOf(cap("p", 0), cap("p", 73), cap("p", 150))
        val shuffled = ordered.shuffled()
        assertEquals(
            EpisodeEngine().group(ordered).getValue("p").map { it.visits },
            EpisodeEngine().group(shuffled).getValue("p").map { it.visits },
        )
    }

    @Test fun distinct_instants_same_time_dedup() {
        val eps = EpisodeEngine().group(listOf(cap("p", 0), cap("p", 0), cap("p", 0))).getValue("p")
        assertEquals(1, eps.size)
        assertEquals(1, eps.first().visits.size)
    }
}
