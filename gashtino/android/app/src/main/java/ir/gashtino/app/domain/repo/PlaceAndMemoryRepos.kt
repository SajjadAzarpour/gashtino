package ir.gashtino.app.domain.repo

import ir.gashtino.app.core.geo.Geo
import ir.gashtino.app.core.geo.GeoPoint
import ir.gashtino.app.data.local.ContributionDao
import ir.gashtino.app.data.local.ContributionEntity
import ir.gashtino.app.data.local.MemoryDao
import ir.gashtino.app.data.local.MemoryEntity
import ir.gashtino.app.data.local.PlaceDao
import ir.gashtino.app.data.local.SavedPlaceEntity
import ir.gashtino.app.data.local.SavedPlaceDao
import ir.gashtino.app.data.local.SearchHistoryDao
import ir.gashtino.app.data.local.RecentSearchEntity
import ir.gashtino.app.data.media.MediaStore
import ir.gashtino.app.data.repo.Place
import ir.gashtino.app.data.repo.toDomain
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class DiscoveryState(
    val places: List<Place>,
    val cachedAt: Long,
    val offline: Boolean,
)

/**
 * Discovery repository. The list always works from cache (basic browsing survives map
 * /provider failure, spec §4); the bundled schematic adapter renders pins locally.
 * Filters/sort are deterministic and pure so search is reproducible on the device.
 */
@Singleton
class PlaceRepository @Inject constructor(
    private val places: PlaceDao,
    private val saved: SavedPlaceDao,
    private val searchHistory: SearchHistoryDao,
    private val geography: ir.gashtino.app.data.local.GeographyDao,
) {
    fun placesFlow(): Flow<List<Place>> = places.allFlow().map { l -> l.map { it.toDomain() } }
    suspend fun allOnce(): List<Place> = places.all().map { it.toDomain() }
    suspend fun place(id: String): Place? = places.byId(id)?.toDomain()
    suspend fun byProvince(provinceId: String): List<Place> = places.byProvince(provinceId).map { it.toDomain() }
    suspend fun byCounty(countyId: String): List<Place> = places.byCounty(countyId).map { it.toDomain() }

    /** Display helpers for the starting-city basis line on Home (S04). */
    suspend fun provinceNameFor(geographyId: String): String? {
        val g = geography.byId(geographyId) ?: return null
        return if (g.level == "province") g.nameFa else g.parentId?.let { geography.byId(it)?.nameFa }
    }
    suspend fun countyCenter(geographyId: String): ir.gashtino.app.core.geo.GeoPoint? =
        geography.byId(geographyId)?.let { g ->
            if (g.lat != null && g.lng != null) ir.gashtino.app.core.geo.GeoPoint(g.lat, g.lng) else null
        }

    fun savedIds(userId: String): Flow<Set<String>> = saved.savedIdListFlow(userId).map { it.toSet() }
    suspend fun savedListOnce(userId: String): List<String> = saved.savedIdList(userId)
    suspend fun isSaved(userId: String, placeId: String): Boolean = saved.savedIdList(userId).contains(placeId)

    suspend fun save(userId: String, placeId: String) =
        saved.saveRow(SavedPlaceEntity(userId, placeId, System.currentTimeMillis()))
    suspend fun unsave(userId: String, placeId: String) = saved.remove(userId, placeId)

    suspend fun recordQuery(userId: String, q: String) {
        if (q.isNotBlank()) searchHistory.add(RecentSearchEntity(userId, q.trim(), System.currentTimeMillis()))
    }

    suspend fun recentSearches(userId: String): List<String> = searchHistory.recent(userId)
    suspend fun clearSearches(userId: String) = searchHistory.clear(userId)

    /** Search: normalized Persian matching (digits + ی/ك variants). */
    suspend fun search(query: String, origin: GeoPoint?): List<Place> {
        val all = places.all().map { it.toDomain() }
        val q = query.trim().ifEmpty { return all.sortedBy { it.nameFa } }
        val matched = all.filter { it.searchable.contains(ir.gashtino.app.core.persian.Persian.normalizeForSearch(q)) }
        // A text search must never return unrelated places for a miss.
        return matched
    }

    suspend fun nearby(origin: GeoPoint, radiusKm: Double = 30.0, limit: Int = 20): List<Place> =
        places.all().map { it.toDomain() }
            .map { it to Geo.distanceMeters(origin, it.point) / 1000.0 }
            .filter { it.second <= radiusKm }
            .sortedBy { it.second }
            .take(limit)
            .map { it.first }
}

/** Contributions: place suggestions + visitor updates, status-flowed like the spec. */
@Singleton
class ContributionRepository @Inject constructor(private val dao: ContributionDao) {
    suspend fun suggestPlace(userId: String, nameFa: String, categoryId: String, provinceId: String,
                             countyId: String, lat: Double, lng: Double, sourceRef: String): ContributionEntity {
        val payload = org.json.JSONObject().apply {
            put("name", nameFa)
            put("cat", categoryId)
            put("prov", provinceId)
            put("county", countyId)
            put("lat", lat)
            put("lng", lng)
            put("src", sourceRef)
        }.toString()
        val e = ContributionEntity(UUID.randomUUID().toString(), userId, "place_suggestion", null, payload,
            "submitted", System.currentTimeMillis())
        dao.upsert(e)
        return e
    }

    suspend fun visitorUpdate(userId: String, placeId: String, question: String, answer: String): ContributionEntity {
        val payload = org.json.JSONObject().apply {
            put("q", question)
            put("a", answer)
        }.toString()
        val e = ContributionEntity(UUID.randomUUID().toString(), userId, "visitor_update", placeId,
            payload, "reviewed_pending", System.currentTimeMillis())
        dao.upsert(e)
        return e
    }

    /** Local dev queue: mark accepted so the reviewer UI and contributor badges progress. */
    suspend fun accept(id: String) { resolveReview(id, accepted = true) }

    suspend fun pendingReview() = dao.pendingReview()

    /** Resolve a local review item once; concurrent/repeated taps cannot overwrite a decision. */
    suspend fun resolveReview(id: String, accepted: Boolean): Boolean {
        val status = if (accepted) "accepted" else "rejected"
        return dao.resolveReview(id, status, System.currentTimeMillis()) == 1
    }

    fun flow(userId: String) = dao.forUserFlow(userId)
    suspend fun acceptedCount(userId: String) = dao.acceptedCount(userId)
}

/** Memories: notes, voice, photo pairs; capsule unlock rules run locally. */
@Singleton
class MemoryRepository @Inject constructor(
    private val dao: MemoryDao,
    private val visits: ir.gashtino.app.data.local.VisitDao,
    private val media: MediaStore,
) {
    fun flow(userId: String) = dao.forUserFlow(userId)
    suspend fun flowOnce(userId: String) = dao.forUser(userId)
    suspend fun byPlaceOnce(userId: String, placeId: String) = dao.forPlace(userId, placeId)
    suspend fun countOnce(userId: String) = dao.countFor(userId)
    suspend fun byPlace(userId: String, placeId: String) = dao.forPlace(userId, placeId)
    suspend fun byId(id: String) = dao.byId(id)
    suspend fun addNote(userId: String, placeId: String?, text: String) =
        dao.upsert(MemoryEntity(UUID.randomUUID().toString(), userId, placeId, "note", null, text, System.currentTimeMillis()))
    suspend fun addVoice(userId: String, placeId: String?, path: String, durationSec: Int) =
        dao.upsert(MemoryEntity(UUID.randomUUID().toString(), userId, placeId, "voice", path, null,
            System.currentTimeMillis(), durationSec = durationSec))
    suspend fun addPhotoMemory(userId: String, placeId: String?, path: String, visitUuid: String?, sameAngleOf: String?) =
        dao.upsert(MemoryEntity(UUID.randomUUID().toString(), userId, placeId, "photo", path, null,
            System.currentTimeMillis(), visitUuid = visitUuid, sameAngleOf = sameAngleOf))
    suspend fun addCapsule(userId: String, placeId: String?, text: String, unlockEpochMs: Long?, unlockOnEpisode: Boolean) =
        dao.upsert(MemoryEntity(UUID.randomUUID().toString(), userId, placeId, "note", null, text,
            System.currentTimeMillis(), unlockEpochMs = unlockEpochMs, unlockOnNextEpisode = unlockOnEpisode))
    suspend fun delete(id: String) {
        val memory = dao.byId(id)
        val path = memory?.filePath
        if (path != null && dao.countWithFilePathExcluding(path, id) == 0 && visits.countWithPhotoPath(path) == 0) {
            media.deleteFile(path)
        }
        dao.delete(id)
    }
    suspend fun unlock(id: String) = dao.unlock(id)
    /** Capsules whose date has passed but are still locked (unlock sweep on app start). */
    suspend fun expiredLockedCapsules(now: Long) = dao.lockedCapsules(now)
    /** After an approved visit at a place: release its "next episode" capsules. */
    suspend fun unlockEpisodeCapsules(uid: String, placeId: String, visitEpochMs: Long) =
        dao.unlockEpisodeCapsules(uid, placeId, visitEpochMs)
    suspend fun count(userId: String) = dao.countFor(userId)
}
