package ir.gashtino.app.data.repo

import ir.gashtino.app.core.geo.GeoPoint
import ir.gashtino.app.core.geo.LocationPolicy
import ir.gashtino.app.core.persian.Persian
import ir.gashtino.app.core.time.PersianDate
import ir.gashtino.app.data.local.PlaceEntity
import org.json.JSONArray
import org.json.JSONObject

/**
 * Mappers + light domain models. Repository interfaces live in `domain/` and keep
 * the offline data layer independent from the Compose screens.
 */

data class Place(
    val id: String,
    val nameFa: String,
    val aliases: List<String>,
    val categoryId: String,
    val provinceId: String,
    val countyId: String,
    val point: GeoPoint,
    val zone: List<GeoPoint>,
    val policy: LocationPolicy,
    val introFa: String,
    val photoRes: String?,
    val photoRights: String,
    val accessStatus: String,
    val photographyRestricted: Boolean,
    val sourceRef: String,
    val lastVerifiedAt: Long,
    val archived: Boolean,
    val typicalMinutes: Int?,
    val openingHours: String?,
    val bestSeason: String?,
    val accessNotesFa: String?,
    val entranceCostFa: String?,
    val relatedIds: List<String>,
    val checkpoints: List<Checkpoint>,
    val sample: Boolean,
) {
    val searchable: String = (listOf(nameFa) + aliases).joinToString(" ").let { Persian.normalizeForSearch(it) }
}

data class Checkpoint(val id: String, val labelFa: String, val point: GeoPoint)

fun PlaceEntity.toDomain(): Place {
    val poly = parsePolygon(zonePolygon)
    return Place(
        id = id, nameFa = nameFa,
        aliases = parseStringArray(aliases),
        categoryId = categoryId, provinceId = provinceId, countyId = countyId,
        point = GeoPoint(lat, lng), zone = poly,
        policy = LocationPolicy(zoneBufferMeters = zoneBufferMeters),
        introFa = introFa, photoRes = fixturePhotoRes(id, sample, photoRes), photoRights = photoRights,
        accessStatus = accessStatus, photographyRestricted = photographyRestricted,
        sourceRef = sourceRef, lastVerifiedAt = lastVerifiedAt,
        archived = archived, typicalMinutes = typicalMinutes,
        openingHours = openingHours.ifBlank { null }, bestSeason = bestSeason,
        accessNotesFa = accessNotesFa, entranceCostFa = entranceCostFa,
        relatedIds = parseStringArray(relatedIds),
        checkpoints = parseCheckpoints(checkpoints),
        sample = sample,
    )
}

fun fixturePhotoRes(placeId: String, sample: Boolean, current: String?): String? {
    if (!sample || current != "gas_destination_persian_garden") return current
    return when (placeId) {
        "pl_garden_tehran" -> "gas_destination_garden_night"
        "pl_garden_gilan" -> "gas_destination_garden_rain"
        "pl_garden_mazandaran" -> "gas_destination_garden_mountain"
        "pl_garden_isfahan" -> "gas_destination_garden_autumn"
        "pl_garden_fars" -> "gas_destination_garden_courtyard"
        "pl_garden_kerman" -> "gas_destination_garden_desert"
        else -> current
    }
}

private fun parsePolygon(json: String): List<GeoPoint> = try {
    val arr = JSONArray(json)
    (0 until arr.length()).map {
        val p = arr.getJSONArray(it)
        GeoPoint(p.getDouble(0), p.getDouble(1))
    }
} catch (_: Exception) { emptyList() }

private fun parseStringArray(json: String): List<String> = try {
    val arr = JSONArray(json)
    (0 until arr.length()).map { arr.getString(it) }
} catch (_: Exception) { emptyList() }

private fun parseCheckpoints(json: String): List<Checkpoint> = try {
    val arr = JSONArray(json)
    (0 until arr.length()).map {
        val o = arr.getJSONObject(it)
        Checkpoint(o.getString("id"), o.getString("label"), GeoPoint(o.getDouble("lat"), o.getDouble("lng")))
    }
} catch (_: Exception) { emptyList() }

/** Mission steps tolerate plain place-id strings or {placeId,story} objects. */
data class MissionStep(val placeId: String, val storyFa: String? = null)

fun parseSteps(json: String): List<MissionStep> = try {
    val arr = JSONArray(json)
    (0 until arr.length()).map {
        val el = arr.get(it)
        if (el is JSONObject) MissionStep(el.getString("placeId"), el.optString("story").ifBlank { null })
        else MissionStep(el.toString())
    }
} catch (_: Exception) { emptyList() }

fun reasonFa(key: String): String = key // rendered via string resources in UI

/** PersianDate from epoch millis via Tehran (used by passport pages). */
fun persianOf(instantMillis: Long): PersianDate =
    PersianDate.of(java.time.Instant.ofEpochMilli(instantMillis).atZone(ir.gashtino.app.core.time.Tehran).toLocalDate())
