package ir.gashtino.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room schema. UUID string primary keys throughout so local records remain stable
 * across process restarts (spec §9). Timestamps stored as UTC epoch millis; display converts
 * through Asia/Tehran (spec §3). Lists/geometry stored as JSON strings.
 *
 * This is the complete offline datastore for the app; repository interfaces keep
 * persistence and domain rules testable.
 */

@Entity(tableName = "geography")
data class GeographyEntity(
    @PrimaryKey val id: String,
    val parentId: String?,
    val nameFa: String,
    /** province | county | city */
    val level: String,
    val lat: Double?,
    val lng: Double?,
    /** sample | sourced — never claim sourced for invented rows. */
    val provenance: String = "sample",
    val geoVersion: Int = 1,
)

@Entity(
    tableName = "places",
    indices = [Index("countyId"), Index("categoryId"), Index("nameFa")],
)
data class PlaceEntity(
    @PrimaryKey val id: String,
    val nameFa: String,
    /** JSON list of alternate names */
    val aliases: String = "[]",
    val categoryId: String,
    val provinceId: String,
    val countyId: String,
    val lat: Double,
    val lng: Double,
    /** JSON polygon ring [[lat,lng],...] of the check-in zone */
    val zonePolygon: String,
    val zoneBufferMeters: Double = 0.0,
    val introFa: String,
    /** drawable name of the reference image; null when no photo. */
    val photoRes: String?,
    /** Rights/attribution; sample assets are labelled as such. */
    val photoRights: String = "",
    /** open | closed | temp_closed | unknown */
    val accessStatus: String = "unknown",
    val photographyRestricted: Boolean = false,
    val sourceRef: String = "",
    val sourceLicense: String = "",
    /** epoch millis of last content verification; 0 = never. */
    val lastVerifiedAt: Long = 0,
    val reviewStatus: String = "accepted",
    val archived: Boolean = false,
    val mergedIntoId: String? = null,
    val typicalMinutes: Int? = null,
    /** JSON {hours, provenance}; empty = unknown. */
    val openingHours: String = "",
    val bestSeason: String? = null,
    val accessNotesFa: String? = null,
    val entranceCostFa: String? = null,
    val childFriendly: Boolean? = null,
    /** JSON list of related place ids */
    val relatedIds: String = "[]",
    /** Checkpoint collection: JSON list of {id,label,offsetLat,offsetLng} required spots. */
    val checkpoints: String = "[]",
    val sample: Boolean = false,
)

@Entity(tableName = "saved_places", primaryKeys = ["userId", "placeId"])
data class SavedPlaceEntity(
    val userId: String,
    val placeId: String,
    val addedAt: Long,
)

@Entity(
    tableName = "visits",
    indices = [Index("placeId"), Index("syncState"), Index("decision")],
)
data class VisitEntity(
    /** Durable local UUID — survives restart (spec §5.5). */
    @PrimaryKey val uuid: String,
    val userId: String,
    val placeId: String,
    val idempotencyKey: String,
    /** Absolute file path in app-private storage; null until captured. */
    val photoPath: String?,
    val photoChecksum: String?,
    val lat: Double,
    val lng: Double,
    val accuracyMeters: Double,
    /** Location sample age at submission. */
    val sampleAgeSeconds: Long,
    val liveCamera: Boolean,
    val mockLocationFlag: Boolean = false,
    val simulated: Boolean = false,
    /** Local draft/save time (device clock, untrusted). */
    val capturedAt: Long,
    /** Receipt time: trusted anchor. Offline = local monotonic receipt (dev adapter). */
    val receiptAt: Long?,
    /** draft | queued | uploading | submitted | retryable_error */
    val syncState: String,
    /** pending | approved | needs_review | rejected | revoked */
    val decision: String,
    /** JSON list of reason keys for review/rejection. */
    val reasonKeys: String = "[]",
    val appealState: String? = null,
    val noteFa: String? = null,
    val destinationVersion: Int = 1,
)

@Entity(
    tableName = "grants",
    indices = [Index("userId")],
)
data class GrantEntity(
    /** Unique idempotency key: userId:ruleId:vVersion[:placeId] */
    @PrimaryKey val key: String,
    val userId: String,
    val ruleId: String,
    val ruleVersion: Int,
    val placeId: String?,
    val grantedAt: Long,
    val explorationXp: Int,
    val loyaltyXp: Int,
    val memoryXp: Int,
    /** revoked grants remove dependent progress via compensating ledger events. */
    val revoked: Boolean = false,
)

@Entity(
    tableName = "memories",
    indices = [Index("placeId"), Index("userId")],
)
data class MemoryEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val placeId: String?,
    /** photo | voice | note */
    val kind: String,
    val filePath: String?,
    val text: String?,
    val createdAt: Long,
    /** Capsule fields: null when not a capsule. */
    val unlockEpochMs: Long? = null,
    /** unlock on next approved return episode for placeId */
    val unlockOnNextEpisode: Boolean = false,
    val capsuleUnlocked: Boolean = false,
    /** Optional link to the visit that produced a photo memory. */
    val visitUuid: String? = null,
    /** Same-angle pair: overlay of a previous memory used at capture. */
    val sameAngleOf: String? = null,
    val durationSec: Int? = null,
)

@Entity(
    tableName = "trips",
    indices = [Index("userId")],
)
data class TripEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val nameFa: String,
    val startEpochDay: Long? = null,
    val endEpochDay: Long? = null,
    /** Structured itinerary metadata; notes remain free-form user text. */
    val startPlaceId: String? = null,
    val endPlaceId: String? = null,
    val transportMode: String = "car",
    val companionIds: String = "[]",
    val notesFa: String = "",
    val closedAt: Long? = null,
    val summaryMemoryId: String? = null,
)

@Entity(tableName = "trip_stops", primaryKeys = ["tripId", "placeId"])
data class TripStopEntity(
    val tripId: String,
    val placeId: String,
    val orderIndex: Int,
    val noteFa: String = "",
)

@Entity(
    tableName = "missions",
    indices = [Index("kind")],
)
data class MissionEntity(
    @PrimaryKey val id: String,
    val kind: String, // thematic | narrative | seasonal | group | personal
    val titleFa: String,
    val bodyFa: String,
    /** JSON list of {placeId, storySegment, order?} */
    val steps: String,
    /** all | any; group missions: everyone | collective */
    val completion: String = "all",
    val ordered: Boolean = false,
    val availabilityWindow: String? = null,
    val awardXp: Int = 50,
    val sample: Boolean = false,
    val storyFictional: Boolean = false,
)

@Entity(tableName = "mission_enrollment", primaryKeys = ["userId", "missionId"])
data class MissionEnrollmentEntity(
    val userId: String,
    val missionId: String,
    val enrolledAt: Long,
)

@Entity(tableName = "groups")
data class GroupEntity(
    @PrimaryKey val id: String,
    val nameFa: String,
    val inviteCode: String,
    val ownerId: String,
    val missionId: String?,
    val createdEpochMs: Long,
)

@Entity(tableName = "group_membership", primaryKeys = ["groupId", "userId"])
data class GroupMembershipEntity(
    val groupId: String,
    val userId: String,
    val displayNameFa: String,
    val joinedAt: Long,
    val consentedToSharing: Boolean = false,
    val leftAt: Long? = null,
)

@Entity(
    tableName = "campaigns",
    indices = [Index("partnerId")],
)
data class CampaignEntity(
    @PrimaryKey val id: String,
    val partnerId: String,
    val titleFa: String,
    val termsFa: String,
    val locationNoteFa: String,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val quota: Int,
    val used: Int = 0,
    val perUserLimit: Int = 1,
    /** Sample partners are never presented as real offers (spec §8 F08). */
    val sample: Boolean = true,
)

@Entity(
    tableName = "entitlements",
    indices = [Index("userId"), Index("campaignId")],
)
data class EntitlementEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val campaignId: String,
    /** one-time redemption code; only revealed on tap (S32). */
    val code: String,
    val issuedAt: Long,
    val expiresAt: Long,
    val redeemedAt: Long? = null,
)

@Entity(
    tableName = "contributions",
    indices = [Index("userId"), Index("type")],
)
data class ContributionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    /** place_suggestion | visitor_update | correction */
    val type: String,
    val targetPlaceId: String?,
    val payload: String, // JSON
    val status: String, // submitted | duplicate_check | reviewed | accepted | merged | rejected
    val createdAt: Long,
    val reviewedAt: Long? = null,
)

@Entity(tableName = "recent_searches", primaryKeys = ["userId", "query"])
data class RecentSearchEntity(
    val userId: String,
    val query: String,
    val at: Long,
)

/** Small key-value settings table (user prefs incl. starting city and reduced motion). */
@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey val key: String,
    val value: String,
)

/** Append-only audit/correction ledger (spec §5: corrections retain history). */
@Entity(tableName = "audit_events", indices = [Index("subjectId")])
data class AuditEventEntity(
    @PrimaryKey(autoGenerate = true) val seq: Long = 0,
    val at: Long,
    val actor: String,
    val type: String,
    val subjectId: String,
    val detail: String,
)
