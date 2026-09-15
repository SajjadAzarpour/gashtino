package ir.gashtino.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ir.gashtino.app.R
import ir.gashtino.app.core.award.SeedRules

/** Persian rule explanation + badge mapping shared by passport screens (S21/S22). */
@Composable
fun ruleExplanation(ruleId: String): String = stringResource(
    when (ruleId) {
        "first_visit" -> R.string.rule_first_visit
        "nearby_5" -> R.string.rule_nearby5
        "category_mix" -> R.string.rule_category_mix
        "villages" -> R.string.rule_villages
        "county_explorer" -> R.string.rule_county_explorer
        "province_explorer" -> R.string.rule_province_explorer
        "written_memories" -> R.string.rule_written
        "voice_memories" -> R.string.rule_voice
        "seasonal_traveler" -> R.string.rule_seasonal
        "same_place_seasons" -> R.string.rule_same_place_seasons
        "one_year_later" -> R.string.rule_one_year
        "annual_return" -> R.string.rule_annual_return
        "recreated_photo" -> R.string.rule_recreated
        "contributor" -> R.string.rule_contributor
        "photo_collection" -> R.string.rule_photo_collection
        "destination_master" -> R.string.rule_destination_master
        else -> R.string.rule_generic
    },
)

@Composable
fun tierText(key: String): String = stringResource(
    when (key) {
        "tier_3" -> R.string.tier_3
        "tier_5" -> R.string.tier_5
        "tier_10" -> R.string.tier_10
        "tier_20" -> R.string.tier_20
        else -> R.string.tier_1
    },
)

/** Collectible-card loyalty frame overlay (S20); maps SeedRules Tier.frame tokens. */
fun tierFrameRes(frame: String?): Int = when (frame) {
    "base" -> R.drawable.frame_tier_base
    "bronze" -> R.drawable.frame_tier_bronze
    "silver" -> R.drawable.frame_tier_silver
    "gold" -> R.drawable.frame_tier_gold
    "special" -> R.drawable.frame_tier_special
    else -> 0
}

fun ruleVersionOf(ruleId: String): Int =
    SeedRules.ALL.firstOrNull { it.id == ruleId }?.version ?: 1

@Composable
fun badgeResFor(ruleId: String): Int = when {
    ruleId in setOf("villages", "landscapes", "nearby_5", "first_visit") -> R.drawable.gas_badge_nature
    ruleId in setOf("architecture", "home_collection", "category_mix", "local_story", "place_checkpoints") -> R.drawable.gas_badge_heritage
    ruleId in setOf("same_place_seasons", "one_year_later", "annual_return", "destination_master", "new_companion") -> R.drawable.gas_badge_return
    else -> R.drawable.gas_badge_memory
}

/** Verified-presence vs memory/contribution separation (spec §6). */
fun isVerifiedPresence(ruleId: String): Boolean = ruleId !in setOf(
    "written_memories", "voice_memories", "photo_collection", "recreated_photo", "contributor", "local_story",
)
