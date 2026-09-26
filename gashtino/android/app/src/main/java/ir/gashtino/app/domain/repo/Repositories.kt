package ir.gashtino.app.domain.repo

import ir.gashtino.app.core.award.AwardEngine
import ir.gashtino.app.core.award.AwardProjection
import ir.gashtino.app.core.award.PlaceProgress
import ir.gashtino.app.core.award.RepeatTiers
import ir.gashtino.app.core.award.SeedRules
import ir.gashtino.app.core.award.UserProgress
import ir.gashtino.app.core.episodes.EligibleCapture
import ir.gashtino.app.core.episodes.Episode
import ir.gashtino.app.core.episodes.EpisodeEngine
import ir.gashtino.app.core.geo.Geo
import ir.gashtino.app.core.geo.GeoPoint
import ir.gashtino.app.core.geo.LocationSample
import ir.gashtino.app.core.time.season
import ir.gashtino.app.core.time.tehranPersian
import ir.gashtino.app.core.verify.Decision
import ir.gashtino.app.core.verify.DestinationZone
import ir.gashtino.app.core.verify.VerificationEngine
import ir.gashtino.app.core.verify.VisitEvidence
import ir.gashtino.app.data.local.AuditDao
import ir.gashtino.app.data.local.AuditEventEntity
import ir.gashtino.app.data.local.ContributionDao
import ir.gashtino.app.data.local.GrantDao
import ir.gashtino.app.data.local.GrantEntity
import ir.gashtino.app.data.local.GeographyDao
import ir.gashtino.app.data.local.MemoryDao
import ir.gashtino.app.data.local.PlaceDao
import ir.gashtino.app.data.local.VisitDao
import ir.gashtino.app.data.local.VisitEntity
import ir.gashtino.app.data.local.SettingsDao
import ir.gashtino.app.data.repo.toDomain
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * On-device repository: verification decisions and award grants are computed by
 * deterministic pure engines and stored in Room as the durable local ledger.
 * All visit operations in this app remain on the device.
 */

@Singleton
class PassportRepository @Inject constructor(
    private val visits: VisitDao,
    private val places: PlaceDao,
    private val grants: GrantDao,
    private val memories: MemoryDao,
    private val contributions: ContributionDao,
    private val audit: AuditDao,
    private val geography: GeographyDao,
    private val settings: SettingsDao,
) {
    private val episodeEngine = EpisodeEngine()

    fun grantsFlow(userId: String): Flow<List<GrantEntity>> = grants.forUserFlow(userId)
    suspend fun grantsOnce(userId: String): List<GrantEntity> = grants.forUser(userId)
    suspend fun approved(userId: String) = visits.approved(userId)
    suspend fun xp(userId: String): Triple<Int, Int, Int> =
        Triple(grants.xpDiscovery(userId), grants.xpLoyalty(userId), grants.xpMemory(userId))

    suspend fun episodesFor(userId: String, placeId: String): List<Episode> =
        episodeEngine.group(capturesFor(userId, placeId))[placeId].orEmpty()

    /** Episode count drives the repeat tier (S20/S22). */
    suspend fun tierFor(userId: String, placeId: String): Pair<RepeatTiers.Tier?, Int> {
        val n = episodesFor(userId, placeId).size
        return RepeatTiers.tierFor(n) to n
    }

    private suspend fun capturesFor(userId: String, placeId: String) =
        visits.approvedForPlace(userId, placeId)
            .mapNotNull { v -> v.receiptAt?.let { EligibleCapture(v.placeId, Instant.ofEpochMilli(it)) } }

    /**
     * Idempotent full sweep: derive projections from approved visits, evaluate the
     * seed rule set, insert grants under unique keys (double inserts are IGNOREd —
     * duplicate events, replay and recalculation cannot double-grant, spec §6).
     */
    suspend fun recompute(userId: String) {
        val approved = visits.approved(userId)
        val captures = approved.mapNotNull { v ->
            v.receiptAt?.let { EligibleCapture(v.placeId, Instant.ofEpochMilli(it)) }
        }
        val episodesByPlace = episodeEngine.group(captures)
        val mem = memories.forUser(userId)
        val nowYear = Instant.now().tehranPersian().year

        val placeProgress = episodesByPlace.map { (placeId, eps) ->
            val place = places.byId(placeId)?.toDomain()
            val placeVisits = approved.filter { it.placeId == placeId }
            PlaceProgress(
                placeId = placeId,
                approvedReturnEpisodes = eps.size,
                distinctPersianSeasons = eps.map { it.startTehranDate.season() }.toSet(),
                distinctPersianYears = eps.map { it.startTehranDate.year }.toSet(),
                requiredCheckpointCompletion = checkpointCompletion(placeVisits, place?.checkpoints.orEmpty()),
                firstEpisode = eps.firstOrNull(),
                hasSameAnglePairAcrossEpisodes = mem.any { it.placeId == placeId && it.sameAngleOf != null },
            )
        }.associateBy { it.placeId }

        val categories = approved.mapNotNull { places.byId(it.placeId)?.categoryId }.toSet()
        val homeCenter = settings.get(UserSession.KEY_CITY)?.let { geography.byId(it) }
            ?.let { if (it.lat != null && it.lng != null) GeoPoint(it.lat, it.lng) else null }
        val placesWithinHome = if (homeCenter == null) 0 else approved.mapNotNull { visit ->
            places.byId(visit.placeId)?.toDomain()?.takeIf { Geo.distanceMeters(homeCenter, it.point) <= 30_000.0 }?.id
        }.toSet().size
        val byProvinceCounties: Map<String, Set<String>> = approved.mapNotNull { v ->
            val p = places.byId(v.placeId)
            p?.let { it.provinceId to it.countyId }
        }.groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() }
        val userProgress = UserProgress(
            approvedDestinationCount = episodesByPlace.size,
            distinctPlacesWithin30kmOfHomeCity = placesWithinHome,
            distinctCategories = categories,
            villageCount = approved.count { places.byId(it.placeId)?.categoryId == "village" },
            maxCountiesInOneProvince = byProvinceCounties.values.maxOfOrNull { it.size } ?: 0,
            provincesVisited = approved.mapNotNull { places.byId(it.placeId)?.provinceId }.toSet().size,
            writtenMemoryPlaces = mem.filter { it.kind == "note" }.mapNotNull { it.placeId }.distinct().size,
            voiceMemoryPlaces = mem.filter { it.kind == "voice" }.mapNotNull { it.placeId }.distinct().size,
            photoMemoryPlaces = mem.filter { it.kind == "photo" }.mapNotNull { it.placeId }.distinct().size,
            acceptedContributions = contributions.acceptedCount(userId),
            seasonsOfCurrentPersianYear = approved.mapNotNull { v ->
                v.receiptAt?.let { Instant.ofEpochMilli(it).tehranPersian() }
            }.filter { it.year == nowYear }.map { it.season() }.toSet(),
        )

        // Grant ids are stored globally as "userId:rule-key". Only this user's
        // keys belong in the projection; a global list would let one user's
        // award suppress the same award for every other user.
        val grantedKeys = grants.keysForUser(userId)
            .map { it.removePrefix("$userId:") }
            .toSet()
        val projection = AwardProjection(userProgress, placeProgress, grantedKeys)
        val engine = AwardEngine(SeedRules.ALL)
        for (g in engine.evaluate(projection)) {
            grants.insert(
                GrantEntity(
                    key = "$userId:${g.key}", userId = userId, ruleId = g.ruleId,
                    ruleVersion = g.ruleVersion, placeId = g.placeId,
                    grantedAt = System.currentTimeMillis(),
                    explorationXp = g.explorationXp, loyaltyXp = g.loyaltyXp, memoryXp = g.memoryXp,
                ),
            )
        }
    }

    /**
     * A visit revocation (post-appeal audit or admin correction) removes dependent
     * place awards via compensating revoke flags — no silent ledger edits (spec §5).
     */
    suspend fun revokeVisit(uuid: String, actor: String) {
        val v = visits.byUuid(uuid) ?: return
        visits.setDecision(uuid, "revoked", "[]", v.receiptAt ?: System.currentTimeMillis())
        // A correction for one person's visit must not revoke another person's
        // valid place awards.
        grants.revokeForPlace(v.userId, v.placeId)
        audit.append(AuditEventEntity(0, System.currentTimeMillis(), actor, "visit_revoked", uuid,
            "{\"placeId\":\"${v.placeId}\"}"))
        recompute(v.userId)
    }

    private fun checkpointCompletion(
        placeVisits: List<VisitEntity>,
        checkpoints: List<ir.gashtino.app.data.repo.Checkpoint>,
    ): Double {
        if (checkpoints.isEmpty()) return 0.0
        val hit = checkpoints.count { cp ->
            placeVisits.any { v ->
                ir.gashtino.app.core.geo.Geo.distanceMeters(GeoPoint(v.lat, v.lng), cp.point) <= 200
            }
        }
        return hit.toDouble() / checkpoints.size
    }
}

@Singleton
class VisitRepository @Inject constructor(
    private val visits: VisitDao,
    private val places: PlaceDao,
    private val passport: PassportRepository,
    private val audit: AuditDao,
    private val memories: MemoryRepository,
) {
    private val engine = VerificationEngine()

    /** Durably persists a draft BEFORE local evaluation (spec §9: never lose evidence). */
    suspend fun createDraft(
        userId: String, placeId: String,
        lat: Double, lng: Double, accuracyMeters: Double, sampleAgeSeconds: Long,
        liveCamera: Boolean, simulated: Boolean, mockFlag: Boolean,
    ): VisitEntity {
        val e = VisitEntity(
            uuid = UUID.randomUUID().toString(), userId = userId, placeId = placeId,
            idempotencyKey = UUID.randomUUID().toString(),
            photoPath = null, photoChecksum = null,
            lat = lat, lng = lng, accuracyMeters = accuracyMeters,
            sampleAgeSeconds = sampleAgeSeconds, liveCamera = liveCamera,
            mockLocationFlag = mockFlag, simulated = simulated,
            capturedAt = System.currentTimeMillis(), receiptAt = null,
            syncState = "draft", decision = Decision.PENDING.name.lowercase(),
        )
        visits.upsert(e)
        audit.append(AuditEventEntity(0, System.currentTimeMillis(), userId, "visit_draft", e.uuid, "{}"))
        return e
    }

    /** Attach photo path + checksum to a saved draft; survives process death. */
    suspend fun attachPhoto(uuid: String, path: String, checksum: String) {
        visits.byUuid(uuid)?.let { v ->
            visits.upsert(v.copy(photoPath = path, photoChecksum = checksum, syncState = "submitted"))
        }
    }

    suspend fun setSyncState(uuid: String, state: String) = visits.setSyncState(uuid, state)

    /** Persist a user note edit with optimistic overwrite (note edits are user-owned). */
    suspend fun upsertNote(visit: VisitEntity) = visits.upsert(visit)

    /**
     * Submission finalization: authoritative evaluation of the stored evidence,
     * then idempotent decision write and award recomputation. Replay-safe: a visit
     * that already left PENDING returns its stored outcome for identical retries.
     */
    suspend fun submit(uuid: String): VisitEntity {
        val v = visits.byUuid(uuid) ?: error("visit missing")
        if (v.decision != Decision.PENDING.name.lowercase()) return v
        val place = places.byId(v.placeId)?.toDomain() ?: error("place missing")
        val zone = DestinationZone(
            polygon = place.zone, policy = place.policy,
            closed = place.accessStatus == "closed" || place.accessStatus == "temp_closed",
            photographyRestricted = place.photographyRestricted,
        )
        val duplicates = v.photoChecksum?.let { c -> visits.approvedChecksums().count { it == c } } ?: 0
        val eval = engine.evaluate(
            zone,
            VisitEvidence(
                destinationId = v.placeId,
                samples = listOf(
                    LocationSample(
                        point = GeoPoint(v.lat, v.lng),
                        accuracyMeters = v.accuracyMeters,
                        capturedAt = Instant.ofEpochMilli(v.capturedAt - v.sampleAgeSeconds * 1000),
                        simulated = v.simulated,
                    ),
                ),
                capturedAt = Instant.ofEpochMilli(v.capturedAt),
                receiptAt = Instant.now(),
                liveCamera = v.liveCamera,
                mockLocationFlag = v.mockLocationFlag,
                duplicatePhotoChecksums = duplicates,
                checksum = v.photoChecksum ?: "",
            ),
        )
        val decision = eval.decision.name.lowercase()
        visits.setDecision(
            uuid, decision,
            JSONArray(eval.reasonKeys.map { it.name }).toString(),
            Instant.now().toEpochMilli(),
        )
        audit.append(AuditEventEntity(0, System.currentTimeMillis(), "system", "visit_decision", uuid,
            "{\"decision\":\"$decision\",\"reasons\":${JSONArray(eval.reasonKeys.map { it.name }).toString()}}"))
        if (decision == "approved") {
            passport.recompute(v.userId)
            // Capsule rule (S30): an approved visit releases "next episode" capsules
            // created *before* this visit at the same place.
            memories.unlockEpisodeCapsules(v.userId, v.placeId, v.capturedAt)
        }
        return visits.byUuid(uuid)!!
    }

    suspend fun status(uuid: String): VisitEntity? = visits.byUuid(uuid)
    fun forUser(userId: String): Flow<List<VisitEntity>> = visits.forUserFlow(userId)
    suspend fun pending(): List<VisitEntity> = visits.pendingSync()
    fun pendingCountFlow(): Flow<Int> = visits.pendingSyncCountFlow()
    suspend fun retry(uuid: String): VisitEntity? = visits.byUuid(uuid)?.let { submit(it.uuid) }
    suspend fun cancel(uuid: String) = visits.cancel(uuid)

    /**
     * Appeal opens an auditable local review record and re-runs the deterministic
     * evaluation against the stored evidence.
     */
    suspend fun appeal(uuid: String, userId: String): VisitEntity? {
        val v = visits.byUuid(uuid) ?: return null
        if (v.decision != "rejected" && v.decision != "needs_review") return v
        visits.setAppeal(uuid, "submitted")
        audit.append(AuditEventEntity(0, System.currentTimeMillis(), userId, "appeal", uuid, "{}"))
        val resubmitted = v.copy(decision = Decision.PENDING.name.lowercase(), appealState = null, syncState = "queued")
        visits.upsert(resubmitted)
        return submit(uuid)
    }
}
