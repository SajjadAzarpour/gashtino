package ir.gashtino.app.core

import ir.gashtino.app.core.award.AwardEngine
import ir.gashtino.app.core.award.AwardProjection
import ir.gashtino.app.core.award.PlaceProgress
import ir.gashtino.app.core.award.SeedRules
import ir.gashtino.app.core.award.UserProgress
import ir.gashtino.app.core.episodes.Episode
import ir.gashtino.app.core.time.PersianSeason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * Award idempotency from spec §13: duplicate/reordered events, revoked approvals,
 * restored appeals, new rule versions. The Room layer enforces uniqueness by key
 * (INSERT IGNORE); here we test the engine contract: a grant key that is already in
 * `grantedKeys` is never re-emitted, and two consecutive full recalculations with the
 * same data produce grants exactly once.
 */
class AwardEngineTest {

    private val engine = AwardEngine(SeedRules.ALL)

    private fun projection(
        approved: Int = 0,
        places: Map<String, PlaceProgress> = emptyMap(),
        granted: Set<String> = emptySet(),
        user: UserProgress = UserProgress(),
    ) = AwardProjection(
        user.copy(approvedDestinationCount = approved.coerceAtLeast(user.approvedDestinationCount)),
        places,
        granted,
    )

    private fun placeProgress(id: String, episodes: Int, seasons: Set<PersianSeason> = emptySet()) =
        PlaceProgress(
            placeId = id,
            approvedReturnEpisodes = episodes,
            distinctPersianSeasons = seasons,
            distinctPersianYears = setOf(1404),
            requiredCheckpointCompletion = 0.0,
            firstEpisode = Episode(id, Instant.EPOCH, Instant.EPOCH, listOf(Instant.EPOCH)),
            hasSameAnglePairAcrossEpisodes = false,
        )

    @Test fun first_visit_grants_once() {
        val grants = engine.evaluate(projection(approved = 1))
        assertEquals(1, grants.count { it.ruleId == "first_visit" })
    }

    @Test fun duplicate_events_cannot_double_grant() {
        val first = engine.evaluate(projection(approved = 1))
        // Replay with the resulting keys marked as granted (as Room's unique key does):
        val keys = first.map { it.key }.toSet()
        val second = engine.evaluate(projection(approved = 1, granted = keys))
        assertTrue(second.isEmpty())
    }

    @Test fun out_of_order_projection_recalc_is_stable() {
        // Reordered evaluation input (different projection iteration order for two places)
        // yields the same grant set.
        val a = projection(places = mapOf(
            "p1" to placeProgress("p1", 5, setOf(PersianSeason.SPRING, PersianSeason.AUTUMN)),
            "p2" to placeProgress("p2", 1, setOf(PersianSeason.WINTER)),
        ))
        val b = projection(places = mapOf(
            "p2" to placeProgress("p2", 1, setOf(PersianSeason.WINTER)),
            "p1" to placeProgress("p1", 5, setOf(PersianSeason.SPRING, PersianSeason.AUTUMN)),
        ))
        assertEquals(engine.evaluate(a).map { it.key }.sorted(), engine.evaluate(b).map { it.key }.sorted())
    }

    @Test fun revoked_approval_recomputes_without_dependent_grant() {
        // With zero approved destinations the projection grants nothing new; a revocation
        // is modeled by re-evaluating after removal and revoking dependent keys in the ledger.
        val grants = engine.evaluate(projection(approved = 0))
        assertTrue(grants.none { it.ruleId == "first_visit" })
    }

    @Test fun new_rule_version_regrants_via_versioned_key() {
        val v1 = engine.evaluate(projection(approved = 1)).first { it.ruleId == "first_visit" }
        val engine2 = AwardEngine(listOf(SeedRules.ALL.first { it.id == "first_visit" }.copy(version = 2)))
        val v2 = engine2.evaluate(projection(approved = 1, granted = setOf(v1.key))).first { it.ruleId == "first_visit" }
        assertEquals(2, v2.ruleVersion)
        assertTrue(v2.key != v1.key)
    }

    @Test fun repeat_tier_five_with_two_seasons_is_not_enough_without_checkpoints() {
        // destination_master requires 5 episodes + 2 seasons + checkpoint completion == 1.0.
        val grants = engine.evaluate(
            projection(places = mapOf("p" to placeProgress("p", 5, setOf(PersianSeason.SPRING, PersianSeason.SUMMER)))),
        )
        assertTrue(grants.none { it.ruleId == "destination_master" })
    }

    @Test fun xp_loyalty_is_separate_dimension() {
        val grants = engine.evaluate(projection(approved = 1)).filter { it.ruleId == "first_visit" }
        assertEquals(100, grants.single().explorationXp)
        assertEquals(0, grants.single().loyaltyXp)
    }
}
