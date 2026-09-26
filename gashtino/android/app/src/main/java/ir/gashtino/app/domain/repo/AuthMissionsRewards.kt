package ir.gashtino.app.domain.repo

import ir.gashtino.app.data.local.AuditDao
import ir.gashtino.app.data.local.AuditEventEntity
import ir.gashtino.app.data.local.GeographyDao
import ir.gashtino.app.data.local.GroupDao
import ir.gashtino.app.data.local.GroupEntity
import ir.gashtino.app.data.local.GroupMembershipEntity
import ir.gashtino.app.data.local.MissionDao
import ir.gashtino.app.data.local.MissionEnrollmentEntity
import ir.gashtino.app.data.local.MissionEntity
import ir.gashtino.app.data.local.PlaceDao
import ir.gashtino.app.data.local.RewardDao
import ir.gashtino.app.data.local.SettingsDao
import ir.gashtino.app.data.local.SettingsEntity
import ir.gashtino.app.data.local.TripDao
import ir.gashtino.app.data.local.TripEntity
import ir.gashtino.app.data.local.TripStopEntity
import ir.gashtino.app.data.local.EntitlementEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.SecureRandom
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Local-only identity and profile storage. No phone number, OTP, or network account is used. */
@Singleton
class AuthRepository @Inject constructor(
    private val settings: SettingsDao,
) {
    suspend fun currentUserId(): String? = settings.get(KEY_USER)?.takeIf { it.isNotBlank() }

    suspend fun displayName(): String = settings.get(KEY_DISPLAY_NAME).orEmpty()

    suspend fun ensureLocalUser(): String {
        currentUserId()?.let { id ->
            if (!id.startsWith("user_local_")) return id
            // Migrate the legacy v0 guest marker into the dedicated guest key.
            settings.put(SettingsEntity(KEY_GUEST, id))
            settings.put(SettingsEntity(KEY_USER, ""))
            return id
        }
        settings.get(KEY_GUEST)?.takeIf { it.isNotBlank() }?.let { return it }
        val id = "user_local_" + UUID.randomUUID().toString().take(8)
        settings.put(SettingsEntity(KEY_GUEST, id))
        return id
    }

    /** The stable local identity keeps saved places and drafts on this device. */
    suspend fun guestId(): String? = settings.get(KEY_GUEST)?.takeIf { it.isNotBlank() }
        ?: settings.get(KEY_USER)?.takeIf { it.startsWith("user_local_") }

    /** Starts a named local profile without contacting any service. */
    suspend fun continueOffline(displayNameRaw: String): String {
        val id = ensureLocalUser()
        val name = displayNameRaw.trim().take(40)
        if (name.isNotBlank()) settings.put(SettingsEntity(KEY_DISPLAY_NAME, name))
        return id
    }

    suspend fun logout() {
        settings.put(SettingsEntity(KEY_USER, ""))
    }

    companion object {
        const val KEY_USER = "auth.user"
        const val KEY_GUEST = "auth.guest"
        const val KEY_DISPLAY_NAME = "profile.display_name"
    }
}

/** Persisted app-level preference bag (starting city, reduced motion, theme). */
@Singleton
class SettingsRepository @Inject constructor(private val settings: SettingsDao) {
    suspend fun put(key: String, value: String) = settings.put(SettingsEntity(key, value))
    suspend fun get(key: String): String? = settings.get(key)
    fun flow(key: String): Flow<String?> = kotlinx.coroutines.flow.flow { emit(get(key)) }
}

@Singleton
class TripRepository @Inject constructor(private val dao: TripDao) {
    fun flow(userId: String) = dao.forUserFlow(userId)
    suspend fun flowOnce(userId: String) = dao.forUser(userId)
    fun stops(tripId: String) = dao.stopsFlow(tripId)
    suspend fun create(
        userId: String,
        nameFa: String,
        startDay: Long?,
        endDay: Long?,
        startPlaceId: String? = null,
        endPlaceId: String? = null,
        transportMode: String = "car",
        notesFa: String = "",
    ): TripEntity {
        val t = TripEntity(
            id = UUID.randomUUID().toString(),
            userId = userId,
            nameFa = nameFa,
            startEpochDay = startDay,
            endEpochDay = endDay,
            startPlaceId = startPlaceId,
            endPlaceId = endPlaceId,
            transportMode = transportMode,
            notesFa = notesFa,
        )
        dao.upsert(t)
        return t
    }
    suspend fun addStop(tripId: String, placeId: String, order: Int) =
        dao.upsertStop(TripStopEntity(tripId, placeId, order))
    suspend fun removeStop(tripId: String, placeId: String) = dao.removeStop(tripId, placeId)
    suspend fun replaceStops(tripId: String, placeIds: List<String>) =
        dao.replaceStops(tripId, placeIds.mapIndexed { index, placeId -> TripStopEntity(tripId, placeId, index) })
    suspend fun close(tripId: String) = dao.byId(tripId)?.let { dao.upsert(it.copy(closedAt = System.currentTimeMillis())) }
    suspend fun updateNotes(tripId: String, notesFa: String) = dao.byId(tripId)?.let { dao.upsert(it.copy(notesFa = notesFa)) }
    suspend fun byId(id: String) = dao.byId(id)
    suspend fun stopsOnce(tripId: String) = dao.stops(tripId)
}

@Singleton
class MissionRepository @Inject constructor(
    private val dao: MissionDao,
    private val groups: GroupDao,
    private val visits: ir.gashtino.app.data.local.VisitDao,
    private val places: PlaceDao,
) {
    fun all() = dao.allFlow()
    suspend fun byId(id: String) = dao.byId(id)
    fun enrolled(userId: String): Flow<Set<String>> = dao.enrolledIdsFlow(userId).map { it.toSet() }
    suspend fun enrollmentsOnce(userId: String): Set<String> = dao.enrollments(userId).toSet()
    suspend fun groupById(groupId: String) = groups.byId(groupId)
    suspend fun membersOf(groupId: String) = groups.members(groupId)
    suspend fun enroll(userId: String, missionId: String) =
        dao.enroll(MissionEnrollmentEntity(userId, missionId, System.currentTimeMillis()))

    /** Group flow (F05): invite code, explicit consent, snapshot semantics handled repo-side. */
    suspend fun createGroup(ownerId: String, nameFa: String, missionId: String?): GroupEntity {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val r = java.security.SecureRandom()
        val code = (1..6).map { alphabet[r.nextInt(alphabet.length)] }.joinToString("")
        val g = GroupEntity(UUID.randomUUID().toString(), nameFa, code, ownerId, missionId, System.currentTimeMillis())
        groups.upsert(g)
        groups.addMember(GroupMembershipEntity(g.id, ownerId, "من", System.currentTimeMillis(), true))
        return g
    }

    /** A mission has at most one local group; re-entering must find the persisted one. */
    suspend fun groupForMission(missionId: String) = groups.byMission(missionId)

    suspend fun joinByCode(userId: String, displayNameFa: String, code: String): GroupEntity? {
        val g = groups.byCode(code.uppercase()) ?: return null
        groups.addMember(GroupMembershipEntity(g.id, userId, displayNameFa, System.currentTimeMillis(), true))
        return g
    }

    suspend fun members(groupId: String): List<GroupMembershipEntity> = groups.members(groupId)
    suspend fun leave(groupId: String, userId: String) = groups.leave(groupId, userId, System.currentTimeMillis())

    /**
     * Independent per-member progress for group completion: only each member's own
     * approved visits count; one member's evidence never verifies another's (rule 7).
     */
    suspend fun memberProgress(groupId: String): List<Pair<GroupMembershipEntity, Int>> {
        val activeMembers = members(groupId).filter { it.leftAt == null }
        val mission = groups.byId(groupId)?.missionId?.let { dao.byId(it) }
        return activeMembers.map { member ->
            val progress = mission?.let { stepProgress(member.userId, it) }
                ?: visits.approved(member.userId).size
            member to progress
        }
    }

    /**
     * Shared-stop badge: independent approved captures within a 2h window and both
     * consented. Implemented for the local two-fixture path (self-consent always true).
     */
    suspend fun sharedStops(groupId: String, placeId: String, windowMs: Long = 2 * 3_600_000): Int {
        val consented = members(groupId)
            .filter { it.leftAt == null && it.consentedToSharing }
            .map { it.userId }
            .toSet()
        if (consented.size < 2) return 0
        val approved = visits.approvedAllForPlace(placeId)
            .filter { it.userId in consented && it.receiptAt != null }
        return consented.count { userId ->
            approved.any { own ->
                own.userId == userId && approved.any { other ->
                    other.userId != userId &&
                        kotlin.math.abs(other.receiptAt!! - own.receiptAt!!) <= windowMs
                }
            }
        }
    }

    /** Progress of a user against a mission's steps. */
    suspend fun stepProgress(userId: String, mission: MissionEntity): Int {
        val steps = ir.gashtino.app.data.repo.parseSteps(mission.steps)
        if (steps.isEmpty()) return 0
        val done = visits.approved(userId).map { it.placeId }.toSet()
        return steps.count { it.placeId in done }
    }
}

@Singleton
class RewardRepository @Inject constructor(
    private val dao: RewardDao,
    private val audit: AuditDao,
) {
    fun entitlements(userId: String) = dao.forUserFlow(userId)
    suspend fun entitlementsOnce(userId: String) = dao.forUser(userId)
    suspend fun campaignOnce(campaignId: String) = dao.campaign(campaignId)

    /**
     * Entitlement issuance on award (dev sample campaign only). Code is stored but only
     * revealed in S32 on explicit tap.
     */
    suspend fun issueForUser(userId: String): EntitlementEntity? {
        val now = System.currentTimeMillis()
        val c = dao.activeCampaigns(now).firstOrNull { it.quota > it.used } ?: return null
        val e = EntitlementEntity(UUID.randomUUID().toString(), userId, c.id,
            randomCode(), now, c.endEpochMs)
        return if (dao.reserveAndIssue(c.id, userId, c.perUserLimit, e)) e else null
    }

    /** Atomic transactional redemption; a second scan of the same code cannot redeem. */
    suspend fun redeem(code: String): RedemptionResult {
        val e = dao.byCode(code.uppercase()) ?: return RedemptionResult.NOT_FOUND
        if (e.redeemedAt != null) return RedemptionResult.ALREADY_USED
        val now = System.currentTimeMillis()
        if (e.expiresAt < now) return RedemptionResult.EXPIRED
        return if (dao.redeem(e.id, now) == 1) {
            audit.append(AuditEventEntity(0, System.currentTimeMillis(), "partner_staff", "redemption", e.id, "{}"))
            RedemptionResult.OK
        } else RedemptionResult.ALREADY_USED
    }

    enum class RedemptionResult { OK, NOT_FOUND, ALREADY_USED, EXPIRED }

    private fun randomCode(): String {
        val r = SecureRandom()
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..8).map { alphabet[r.nextInt(alphabet.length)] }.joinToString("")
    }
}
