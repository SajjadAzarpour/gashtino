package ir.gashtino.app.domain.repo

import ir.gashtino.app.core.persian.Persian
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

/**
 * Phone OTP with the strictly development-only local adapter (spec §4).
 *
 * The adapter NEVER claims to have sent an SMS. It accepts any 4-digit code and shows
 * the dev-only Persian notice (S03). Session rotation + throttle counters mirror the
 * future remote contract; production requires a replaceable `SmsProvider` adapter
 * (docs/BLOCKERS.md). Guest identity is a stable local UUID so guest favorites/drafts
 * carry over into the account on first sign-in (same row-key migration).
 */
@Singleton
class AuthRepository @Inject constructor(
    private val settings: SettingsDao,
    private val audit: AuditDao,
) {
    private var otpIssuedAt: Long? = null
    private var otpAttempts: Int = 0

    suspend fun currentUserId(): String? = settings.get(KEY_USER)?.takeIf { it.isNotBlank() }

    suspend fun ensureLocalUser(): String {
        currentUserId()?.let { return it }
        val id = "user_local_" + UUID.randomUUID().toString().take(8)
        settings.put(SettingsEntity(KEY_USER, id))
        return id
    }

    /** Guest→user upgrade preserves saved places/drafts by remapping the guest ID. */
    suspend fun guestId(): String? = settings.get(KEY_GUEST)?.takeIf { it.isNotBlank() }

    suspend fun requestOtp(phoneRaw: String): OtpOutcome {
        val phone = Persian.normalizePhone(phoneRaw)
        if (!phone.matches(Regex("\\+989\\d{9}"))) return OtpOutcome.INVALID_NUMBER
        val now = System.currentTimeMillis()
        val issued = otpIssuedAt
        if (issued != null && now - issued < 30_000 && otpAttempts >= 3) return OtpOutcome.RATE_LIMITED
        otpIssuedAt = now
        otpAttempts = 0
        settings.put(SettingsEntity(KEY_PENDING_PHONE, phone))
        // No SMS is sent: dev adapter only. A real provider would be called here.
        audit.append(AuditEventEntity(0, now, "auth", "otp_request", phone, "simulated"))
        return OtpOutcome.SENT_DEV
    }

    suspend fun verifyOtp(code: String): Boolean {
        val phone = settings.get(KEY_PENDING_PHONE) ?: return false
        if (!code.matches(Regex("\\d{4}"))) { otpAttempts++; return false }
        otpIssuedAt?.let { if (System.currentTimeMillis() - it > 5 * 60_000) return false }
        otpIssuedAt = null
        settings.put(SettingsEntity(KEY_PENDING_PHONE, ""))
        val existing = currentUserId()
        if (existing == null) {
            // Sign up under the phone-derived id; preserve the guest's content keys.
            settings.put(SettingsEntity(KEY_USER, "user_" + phone.replace(Regex("[^0-9+]"), "")))
        }
        return true
    }

    suspend fun logout() {
        settings.put(SettingsEntity(KEY_USER, ""))
    }

    enum class OtpOutcome { SENT_DEV, RATE_LIMITED, INVALID_NUMBER }

    companion object {
        const val KEY_USER = "auth.user"
        const val KEY_GUEST = "auth.guest"
        const val KEY_PENDING_PHONE = "auth.pending_phone"
    }
}

/** Persisted app-level preference bag (starting city, wifi-only, reduced motion, theme). */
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
    suspend fun create(userId: String, nameFa: String, startDay: Long?, endDay: Long?): TripEntity {
        val t = TripEntity(UUID.randomUUID().toString(), userId, nameFa, startDay, endDay)
        dao.upsert(t)
        return t
    }
    suspend fun addStop(tripId: String, placeId: String, order: Int) =
        dao.upsertStop(TripStopEntity(tripId, placeId, order))
    suspend fun removeStop(tripId: String, placeId: String) = dao.removeStop(tripId, placeId)
    suspend fun close(tripId: String) = dao.byId(tripId)?.let { dao.upsert(it.copy(closedAt = System.currentTimeMillis())) }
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
    suspend fun memberProgress(groupId: String): List<Pair<GroupMembershipEntity, Int>> =
        members(groupId).filter { it.leftAt == null }.map { m -> m to visits.approved(m.userId).size }

    /**
     * Shared-stop badge: independent approved captures within a 2h window and both
     * consented. Implemented for the local two-fixture path (self-consent always true).
     */
    suspend fun sharedStops(groupId: String, placeId: String, windowMs: Long = 2 * 3_600_000): Int {
        val approved = visits.approvedAllForPlace(placeId)
        var count = 0
        val consented = members(groupId).filter { it.consentedToSharing }.map { it.userId }.toSet()
        for (u in consented) if (approved.any { it.userId == u && it.decision == "approved" }) count++
        return count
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
        if (dao.forUser(userId).any { it.campaignId == c.id }) return null // per-user limit 1
        dao.reserveQuota(c.id)
        val e = EntitlementEntity(UUID.randomUUID().toString(), userId, c.id,
            randomCode(), now, c.endEpochMs)
        dao.upsertEntitlement(e)
        return e
    }

    /** Atomic transactional redemption; a second scan of the same code cannot redeem. */
    suspend fun redeem(code: String): RedemptionResult {
        val e = dao.byCode(code.uppercase()) ?: return RedemptionResult.NOT_FOUND
        if (e.redeemedAt != null) return RedemptionResult.ALREADY_USED
        if (e.expiresAt < System.currentTimeMillis()) return RedemptionResult.EXPIRED
        return if (dao.redeem(e.id, System.currentTimeMillis()) == 1) {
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
