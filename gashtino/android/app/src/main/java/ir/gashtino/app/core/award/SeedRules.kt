package ir.gashtino.app.core.award

import ir.gashtino.app.core.award.AwardFamily.COMMUNITY
import ir.gashtino.app.core.award.AwardFamily.CONTRIBUTION
import ir.gashtino.app.core.award.AwardFamily.DISCOVERY
import ir.gashtino.app.core.award.AwardFamily.MEMORY
import ir.gashtino.app.core.award.AwardFamily.RETURN
import ir.gashtino.app.core.award.Op.EQ
import ir.gashtino.app.core.award.Op.GTE
import ir.gashtino.app.core.award.RuleScope.USER
import ir.gashtino.app.core.award.RuleScope.USER_PLACE

/**
 * Seed achievement catalog (spec §6 table). Versioned v1. Missing rules from the
 * catalog that need content collections (architecture/landscapes/home-city/
 * place_checkpoints/different_experiences) are declared here against collection
 * completion metrics, which the repository fills only from real curated content —
 * they stay locked while no collection content exists, never fake-awarded.
 */
object SeedRules {
    val ALL: List<AwardRule> = listOf(
        AwardRule("first_visit", 1, "a_first_visit", DISCOVERY, USER,
            listOf(Condition("approved_destinations", GTE, 1.0)), explorationXp = 100),
        AwardRule("nearby_5", 1, "a_nearby_5", DISCOVERY, USER,
            listOf(Condition("nearby_30km_places", GTE, 5.0)), explorationXp = 50),
        AwardRule("home_collection", 1, "a_home_collection", DISCOVERY, USER,
            listOf(Condition("home_collection_complete", EQ, 1.0)), explorationXp = 60),
        AwardRule("category_mix", 1, "a_category_mix", DISCOVERY, USER,
            listOf(Condition("distinct_categories", GTE, 4.0)), explorationXp = 60),
        AwardRule("villages", 1, "a_villages", DISCOVERY, USER,
            listOf(Condition("village_visits", GTE, 5.0)), explorationXp = 50),
        AwardRule("county_explorer", 1, "a_county_explorer", DISCOVERY, USER,
            listOf(Condition("counties_one_province", GTE, 3.0)), explorationXp = 60),
        AwardRule("province_explorer", 1, "a_province_explorer", DISCOVERY, USER,
            listOf(Condition("provinces_visited", GTE, 3.0)), explorationXp = 100),
        AwardRule("architecture", 1, "a_first_visit", DISCOVERY, USER,
            listOf(Condition("architecture_collection_complete", EQ, 1.0)), explorationXp = 80),
        AwardRule("landscapes", 1, "a_first_visit", DISCOVERY, USER,
            listOf(Condition("landscape_collection_complete", EQ, 1.0)), explorationXp = 80),
        AwardRule("local_story", 1, "a_first_visit", MEMORY, USER,
            listOf(Condition("local_stories_completed", GTE, 1.0)), explorationXp = 20),
        AwardRule("written_memories", 1, "a_written_memories", MEMORY, USER,
            listOf(Condition("written_memory_places", GTE, 10.0)), memoryXp = 50),
        AwardRule("voice_memories", 1, "a_voice_memories", MEMORY, USER,
            listOf(Condition("voice_memory_places", GTE, 5.0)), memoryXp = 40),
        AwardRule("travel_companion", 1, "a_first_visit", COMMUNITY, USER,
            listOf(Condition("companions_verified", GTE, 3.0)), loyaltyXp = 50),
        AwardRule("contributor", 1, "a_contributor", CONTRIBUTION, USER,
            listOf(Condition("accepted_contributions", GTE, 3.0)), loyaltyXp = 30),
        AwardRule("photo_collection", 1, "a_photo_collection", MEMORY, USER,
            listOf(Condition("photo_memory_places", GTE, 10.0)), memoryXp = 50),
        AwardRule("seasonal_traveler", 1, "a_seasonal_traveler", RETURN, USER,
            listOf(Condition("seasons_current_year", EQ, 4.0)), loyaltyXp = 60),
        // ---- per-place rules ----
        AwardRule("same_place_seasons", 1, "a_same_place_seasons", RETURN, USER_PLACE,
            listOf(Condition("distinct_persian_seasons", GTE, 4.0)), loyaltyXp = 80),
        AwardRule("annual_return", 1, "a_one_year_later", RETURN, USER_PLACE,
            listOf(Condition("distinct_persian_years", GTE, 2.0)), loyaltyXp = 40),
        AwardRule("one_year_later", 1, "a_one_year_later", RETURN, USER_PLACE,
            listOf(Condition("one_year_later", EQ, 1.0)), loyaltyXp = 30),
        AwardRule("recreated_photo", 1, "a_recreated_photo", MEMORY, USER_PLACE,
            listOf(Condition("same_angle_pair", EQ, 1.0)), memoryXp = 40),
        AwardRule("place_checkpoints", 1, "a_first_visit", DISCOVERY, USER_PLACE,
            listOf(Condition("required_checkpoint_completion", EQ, 1.0)), explorationXp = 50),
        AwardRule("new_companion", 1, "a_first_visit", COMMUNITY, USER_PLACE,
            listOf(Condition("approved_return_episodes", GTE, 2.0),
                   Condition("companion_first_visit", EQ, 1.0)), loyaltyXp = 20),
        AwardRule("destination_master", 1, "tier_10", RETURN, USER_PLACE,
            listOf(Condition("approved_return_episodes", GTE, 5.0),
                   Condition("distinct_persian_seasons", GTE, 2.0),
                   Condition("required_checkpoint_completion", EQ, 1.0)), loyaltyXp = 25),
    )
}

/** Destination repeat tiers (spec §6 table). Loyalty XP per new tier. */
object RepeatTiers {
    data class Tier(val episodes: Int, val titleKey: String, val frame: String)

    val TIERS = listOf(
        Tier(1, "tier_1", "base"),
        Tier(3, "tier_3", "bronze"),
        Tier(5, "tier_5", "silver"),
        Tier(10, "tier_10", "gold"),
        Tier(20, "tier_20", "special"),
    )

    fun tierFor(episodes: Int): Tier? =
        TIERS.filter { episodes >= it.episodes }.maxByOrNull { it.episodes }
}
