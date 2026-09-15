package ir.gashtino.app.core.award

import ir.gashtino.app.core.episodes.Episode
import ir.gashtino.app.core.time.PersianSeason

/**
 * Versioned, data-driven award engine (spec §6).
 *
 * Deterministic, not an LLM. Rules are typed schemas evaluated over a
 * ProgressProjection; operators are allowlisted. Awards are idempotent by a unique
 * grant key (userId + ruleId + ruleVersion + optional placeId) so duplicate events,
 * replays and recalculations cannot double-grant. Revocation removes unredeemed
 * entitlements through compensating ledger entries rather than silent edits.
 *
 * Each rule/version/reward key grants once; XP has no cash value and cannot buy
 * verified stamps.
 */

/** Categories mirror the three pillars + separate community/content dimensions. */
enum class AwardFamily { DISCOVERY, RETURN, MEMORY, CONTRIBUTION, COMMUNITY }

/**
 * A typed rule. `scope` decides which projection slice is evaluated.
 * All listed conditions must hold (`all`); thresholds are versioned with the rule.
 */
data class AwardRule(
    val id: String,
    val version: Int,
    val titleKey: String,
    val family: AwardFamily,
    val scope: RuleScope,
    val conditions: List<Condition>,
    val explorationXp: Int = 0,
    val loyaltyXp: Int = 0,
    val memoryXp: Int = 0,
    /** true = retroactive award applies to already-satisfied historical data (per rule version). */
    val retroactive: Boolean = true,
)

enum class RuleScope { USER, USER_PLACE }

enum class Op { GTE, EQ }

data class Condition(val metric: String, val op: Op, val value: Double)

/** Where each metric is evaluated at. */
data class PlaceProgress(
    val placeId: String,
    val approvedReturnEpisodes: Int,
    val distinctPersianSeasons: Set<PersianSeason>,
    val distinctPersianYears: Set<Int>,
    val requiredCheckpointCompletion: Double,
    val firstEpisode: Episode?,
    val hasSameAnglePairAcrossEpisodes: Boolean,
    val companionFirstVisit: Boolean = false,
)

data class UserProgress(
    val approvedDestinationCount: Int = 0,
    val distinctPlacesWithin30kmOfHomeCity: Int = 0,
    val homeCityCollectionCompleted: Boolean = false,
    val distinctCategories: Set<String> = emptySet(),
    val villageCount: Int = 0,
    val maxCountiesInOneProvince: Int = 0,
    val provincesVisited: Int = 0,
    val styleCollectionCompleted: Boolean = false,
    val landscapeCategoriesCompleted: Boolean = false,
    val narrativeQuestionsCompleted: Int = 0,
    val writtenMemoryPlaces: Int = 0,
    val voiceMemoryPlaces: Int = 0,
    val companionsVerified: Int = 0,
    val acceptedContributions: Int = 0,
    val photoMemoryPlaces: Int = 0,
    val seasonsOfCurrentPersianYear: Set<PersianSeason> = emptySet(),
)

/** Evaluation input; engine never mutates it. */
data class AwardProjection(
    val user: UserProgress,
    val places: Map<String, PlaceProgress>,
    /** Already granted grant-keys (userId:ruleId:version[:placeId]). */
    val grantedKeys: Set<String>,
)

data class Grant(
    val key: String,
    val ruleId: String,
    val ruleVersion: Int,
    val placeId: String?,
    val explorationXp: Int,
    val loyaltyXp: Int,
    val memoryXp: Int,
)

class AwardEngine(private val rules: List<AwardRule>) {

    /** Full recalculation: returns NEW grants that idempotency does not already cover. */
    fun evaluate(projection: AwardProjection): List<Grant> {
        val out = mutableListOf<Grant>()
        val seen = projection.grantedKeys.toMutableSet()
        for (rule in rules) {
            when (rule.scope) {
                RuleScope.USER -> {
                    val metrics = UserMetrics(projection)
                    if (conditionsSatisfied(rule, metrics)) {
                        maybeGrant(rule, placeId = null, seen)?.let { out += it }
                    }
                }
                RuleScope.USER_PLACE -> {
                    for ((id, pp) in projection.places) {
                        if (conditionsSatisfied(rule, PlaceMetrics(pp))) {
                            maybeGrant(rule, placeId = id, seen)?.let { out += it }
                        }
                    }
                }
            }
        }
        return out
    }

    private fun maybeGrant(rule: AwardRule, placeId: String?, seen: MutableSet<String>): Grant? {
        val key = grantKey(rule.id, rule.version, placeId)
        if (!seen.add(key)) return null // idempotency: unique key already granted
        return Grant(key, rule.id, rule.version, placeId, rule.explorationXp, rule.loyaltyXp, rule.memoryXp)
    }

    private fun conditionsSatisfied(rule: AwardRule, metrics: MetricSource): Boolean =
        rule.conditions.all { c ->
            val v = metrics.metric(c.metric) ?: return@all false
            when (c.op) {
                Op.GTE -> v >= c.value - 1e-9
                Op.EQ -> kotlin.math.abs(v - c.value) < 1e-9
            }
        }

    companion object {
        fun grantKey(ruleId: String, version: Int, placeId: String?) =
            "$ruleId:v$version" + (placeId?.let { ":$it" } ?: "")
    }
}

private interface MetricSource { fun metric(name: String): Double? }

private class UserMetrics(private val projection: AwardProjection) : MetricSource {
    override fun metric(name: String): Double? {
        val u = projection.user
        return when (name) {
            "approved_destinations" -> u.approvedDestinationCount.toDouble()
            "nearby_30km_places" -> u.distinctPlacesWithin30kmOfHomeCity.toDouble()
            "home_collection_complete" -> if (u.homeCityCollectionCompleted) 1.0 else 0.0
            "distinct_categories" -> u.distinctCategories.size.toDouble()
            "village_visits" -> u.villageCount.toDouble()
            "counties_one_province" -> u.maxCountiesInOneProvince.toDouble()
            "provinces_visited" -> u.provincesVisited.toDouble()
            "architecture_collection_complete" -> if (u.styleCollectionCompleted) 1.0 else 0.0
            "landscape_collection_complete" -> if (u.landscapeCategoriesCompleted) 1.0 else 0.0
            "local_stories_completed" -> u.narrativeQuestionsCompleted.toDouble()
            "written_memory_places" -> u.writtenMemoryPlaces.toDouble()
            "voice_memory_places" -> u.voiceMemoryPlaces.toDouble()
            "companions_verified" -> u.companionsVerified.toDouble()
            "accepted_contributions" -> u.acceptedContributions.toDouble()
            "photo_memory_places" -> u.photoMemoryPlaces.toDouble()
            "seasons_current_year" -> u.seasonsOfCurrentPersianYear.size.toDouble()
            else -> null
        }
    }
}

private class PlaceMetrics(private val p: PlaceProgress) : MetricSource {
    override fun metric(name: String): Double? = when (name) {
        "approved_return_episodes" -> p.approvedReturnEpisodes.toDouble()
        "distinct_persian_seasons" -> p.distinctPersianSeasons.size.toDouble()
        "distinct_persian_years" -> p.distinctPersianYears.size.toDouble()
        "required_checkpoint_completion" -> p.requiredCheckpointCompletion
        "same_angle_pair" -> if (p.hasSameAnglePairAcrossEpisodes) 1.0 else 0.0
        "one_year_later" -> {
            val first = p.firstEpisode?.startTehranDate
            val latestYear = p.distinctPersianYears.maxOrNull()
            if (first != null && latestYear != null && latestYear >= first.year + 1) 1.0 else 0.0
        }
        "companion_first_visit" -> if (p.companionFirstVisit) 1.0 else 0.0
        else -> null
    }
}
