package ir.gashtino.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface GeographyDao {
    @Upsert suspend fun upsertAll(items: List<GeographyEntity>)
    @Query("SELECT * FROM geography WHERE level = :level ORDER BY nameFa") suspend fun byLevel(level: String): List<GeographyEntity>
    @Query("SELECT * FROM geography WHERE id = :id") suspend fun byId(id: String): GeographyEntity?
    @Query("SELECT * FROM geography WHERE parentId = :pid") suspend fun children(pid: String): List<GeographyEntity>
    @Query("SELECT COUNT(*) FROM geography WHERE parentId IN (SELECT id FROM geography WHERE parentId = :provinceId)") suspend fun countyCount(provinceId: String): Int
}

@Dao
interface PlaceDao {
    @Upsert suspend fun upsertAll(items: List<PlaceEntity>)
    @Query("SELECT * FROM places WHERE id = :id") suspend fun byId(id: String): PlaceEntity?
    @Query("SELECT * FROM places WHERE archived = 0 ORDER BY nameFa") suspend fun all(): List<PlaceEntity>
    @Query("SELECT * FROM places WHERE archived = 0 ORDER BY nameFa") fun allFlow(): Flow<List<PlaceEntity>>
    @Query("SELECT * FROM places WHERE countyId = :countyId AND archived = 0") suspend fun byCounty(countyId: String): List<PlaceEntity>
    @Query("SELECT * FROM places WHERE provinceId = :provinceId AND archived = 0") suspend fun byProvince(provinceId: String): List<PlaceEntity>
    @Query("SELECT * FROM places WHERE categoryId = :categoryId AND archived = 0") suspend fun byCategory(categoryId: String): List<PlaceEntity>
    @Query("UPDATE places SET archived = 1, mergedIntoId = :mergedInto WHERE id = :id")
    suspend fun archive(id: String, mergedInto: String?)
    @Query("SELECT COUNT(*) FROM places WHERE countyId = :countyId AND archived = 0 AND reviewStatus = 'accepted'")
    suspend fun verifiedCountForCounty(countyId: String): Int
}

@Dao
interface SavedPlaceDao {
    @Upsert suspend fun saveRow(item: SavedPlaceEntity)
    @Query("DELETE FROM saved_places WHERE userId = :userId AND placeId = :placeId") suspend fun remove(userId: String, placeId: String)
    @Query("SELECT placeId FROM saved_places WHERE userId = :userId") fun savedIdListFlow(userId: String): Flow<List<String>>
    @Query("SELECT placeId FROM saved_places WHERE userId = :userId") suspend fun savedIdList(userId: String): List<String>
}

/**
 * Local guest-to-account handoff.  Tables with a user-scoped primary key are
 * copied with IGNORE before the guest rows are removed; UUID-keyed tables can be
 * updated in place.  Keeping this in one Room transaction prevents a process
 * death from leaving half of a guest's content behind.
 */
@Dao
interface UserDataDao {
    @Query("INSERT OR IGNORE INTO saved_places (userId, placeId, addedAt) SELECT :toUser, placeId, addedAt FROM saved_places WHERE userId = :fromUser")
    suspend fun copySavedPlaces(fromUser: String, toUser: String)
    @Query("DELETE FROM saved_places WHERE userId = :fromUser")
    suspend fun deleteSavedPlaces(fromUser: String)

    @Query("INSERT OR IGNORE INTO grants (key, userId, ruleId, ruleVersion, placeId, grantedAt, explorationXp, loyaltyXp, memoryXp, revoked) SELECT :toUser || ':' || substr(key, length(:fromUser) + 2), :toUser, ruleId, ruleVersion, placeId, grantedAt, explorationXp, loyaltyXp, memoryXp, revoked FROM grants WHERE userId = :fromUser")
    suspend fun copyGrants(fromUser: String, toUser: String)
    @Query("DELETE FROM grants WHERE userId = :fromUser")
    suspend fun deleteGrants(fromUser: String)

    @Query("INSERT OR IGNORE INTO mission_enrollment (userId, missionId, enrolledAt) SELECT :toUser, missionId, enrolledAt FROM mission_enrollment WHERE userId = :fromUser")
    suspend fun copyMissionEnrollments(fromUser: String, toUser: String)
    @Query("DELETE FROM mission_enrollment WHERE userId = :fromUser")
    suspend fun deleteMissionEnrollments(fromUser: String)

    @Query("INSERT OR IGNORE INTO group_membership (groupId, userId, displayNameFa, joinedAt, consentedToSharing, leftAt) SELECT groupId, :toUser, displayNameFa, joinedAt, consentedToSharing, leftAt FROM group_membership WHERE userId = :fromUser")
    suspend fun copyGroupMemberships(fromUser: String, toUser: String)
    @Query("DELETE FROM group_membership WHERE userId = :fromUser")
    suspend fun deleteGroupMemberships(fromUser: String)

    @Query("INSERT OR IGNORE INTO recent_searches (userId, query, at) SELECT :toUser, query, at FROM recent_searches WHERE userId = :fromUser")
    suspend fun copyRecentSearches(fromUser: String, toUser: String)
    @Query("DELETE FROM recent_searches WHERE userId = :fromUser")
    suspend fun deleteRecentSearches(fromUser: String)

    @Query("UPDATE visits SET userId = :toUser WHERE userId = :fromUser")
    suspend fun moveVisits(fromUser: String, toUser: String)
    @Query("UPDATE memories SET userId = :toUser WHERE userId = :fromUser")
    suspend fun moveMemories(fromUser: String, toUser: String)
    @Query("UPDATE trips SET userId = :toUser WHERE userId = :fromUser")
    suspend fun moveTrips(fromUser: String, toUser: String)
    @Query("UPDATE entitlements SET userId = :toUser WHERE userId = :fromUser")
    suspend fun moveEntitlements(fromUser: String, toUser: String)
    @Query("UPDATE contributions SET userId = :toUser WHERE userId = :fromUser")
    suspend fun moveContributions(fromUser: String, toUser: String)
    @Query("UPDATE groups SET ownerId = :toUser WHERE ownerId = :fromUser")
    suspend fun moveGroupOwnership(fromUser: String, toUser: String)

    @Transaction
    suspend fun migrate(fromUser: String, toUser: String) {
        if (fromUser == toUser) return
        copySavedPlaces(fromUser, toUser)
        deleteSavedPlaces(fromUser)
        copyGrants(fromUser, toUser)
        deleteGrants(fromUser)
        copyMissionEnrollments(fromUser, toUser)
        deleteMissionEnrollments(fromUser)
        copyGroupMemberships(fromUser, toUser)
        deleteGroupMemberships(fromUser)
        copyRecentSearches(fromUser, toUser)
        deleteRecentSearches(fromUser)
        moveVisits(fromUser, toUser)
        moveMemories(fromUser, toUser)
        moveTrips(fromUser, toUser)
        moveEntitlements(fromUser, toUser)
        moveContributions(fromUser, toUser)
        moveGroupOwnership(fromUser, toUser)
    }
}

@Dao
interface VisitDao {
    @Upsert suspend fun upsert(visit: VisitEntity)
    @Query("SELECT * FROM visits WHERE uuid = :uuid") suspend fun byUuid(uuid: String): VisitEntity?
    @Query("SELECT * FROM visits WHERE userId = :userId ORDER BY capturedAt DESC") fun forUserFlow(userId: String): Flow<List<VisitEntity>>
    @Query("SELECT * FROM visits WHERE userId = :userId ORDER BY capturedAt DESC") suspend fun forUser(userId: String): List<VisitEntity>
    @Query("SELECT * FROM visits WHERE userId = :userId AND placeId = :placeId ORDER BY receiptAt ASC") suspend fun approvedForPlace(userId: String, placeId: String): List<VisitEntity>
    @Query("SELECT * FROM visits WHERE userId = :userId AND decision = 'approved'") suspend fun approved(userId: String): List<VisitEntity>
    @Query("SELECT * FROM visits WHERE placeId = :placeId AND decision = 'approved'") suspend fun approvedAllForPlace(placeId: String): List<VisitEntity>
    @Query("SELECT DISTINCT userId FROM visits") suspend fun allUsers(): List<String>
    // Local evaluation pipeline: a row is actionable while its decision is still
    // 'pending' (covers draft-with-photo → queued/processing/retryable → locally-
    // not-yet-evaluated). After setDecision writes an outcome, submit() is replay-safe
    // and the row leaves this set; old decisions with legacy syncStates never reprocess.
    @Query("SELECT * FROM visits WHERE decision = 'pending' AND syncState IN ('draft','queued','uploading','retryable_error','submitted') ORDER BY capturedAt ASC") suspend fun pendingSync(): List<VisitEntity>
    @Query("SELECT COUNT(*) FROM visits WHERE decision = 'pending' AND syncState IN ('draft','queued','uploading','retryable_error','submitted')") fun pendingSyncCountFlow(): Flow<Int>
    @Query("SELECT COUNT(*) FROM visits WHERE decision = 'pending' AND syncState IN ('draft','queued','uploading','retryable_error','submitted')") suspend fun pendingSyncCount(): Int
    @Query("SELECT COUNT(*) FROM visits WHERE userId = :userId AND decision = 'pending' AND syncState IN ('draft','queued','uploading','retryable_error','submitted')") suspend fun pendingSyncCountForUser(userId: String): Int
    @Query("UPDATE visits SET syncState = :state WHERE uuid = :uuid") suspend fun setSyncState(uuid: String, state: String)
    @Query("UPDATE visits SET decision = :decision, reasonKeys = :reasons, receiptAt = :receiptAt WHERE uuid = :uuid")
    suspend fun setDecision(uuid: String, decision: String, reasons: String, receiptAt: Long)
    @Query("UPDATE visits SET appealState = :state WHERE uuid = :uuid") suspend fun setAppeal(uuid: String, state: String)
    @Query("DELETE FROM visits WHERE uuid = :uuid AND syncState != 'submitted'") suspend fun cancel(uuid: String)
    @Query("SELECT photoChecksum FROM visits WHERE decision = 'approved'") suspend fun approvedChecksums(): List<String?>
    @Query("SELECT COUNT(*) FROM visits WHERE photoPath = :path") suspend fun countWithPhotoPath(path: String): Int
    @Query("SELECT idempotencyKey FROM visits WHERE userId = :userId") suspend fun idempotencyKeyList(userId: String): List<String>
}

@Dao
interface GrantDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(grant: GrantEntity)
    @Query("SELECT * FROM grants WHERE userId = :userId AND revoked = 0") fun forUserFlow(userId: String): Flow<List<GrantEntity>>
    @Query("SELECT * FROM grants WHERE userId = :userId AND revoked = 0") suspend fun forUser(userId: String): List<GrantEntity>
    @Query("SELECT key FROM grants") suspend fun allKeys(): List<String>
    @Query("SELECT key FROM grants WHERE userId = :userId") suspend fun keysForUser(userId: String): List<String>
    @Query("UPDATE grants SET revoked = 1 WHERE userId = :userId AND placeId = :placeId AND revoked = 0")
    suspend fun revokeForPlace(userId: String, placeId: String)
    @Query("SELECT COALESCE(SUM(explorationXp),0) FROM grants WHERE userId = :userId AND revoked = 0") suspend fun xpDiscovery(userId: String): Int
    @Query("SELECT COALESCE(SUM(loyaltyXp),0) FROM grants WHERE userId = :userId AND revoked = 0") suspend fun xpLoyalty(userId: String): Int
    @Query("SELECT COALESCE(SUM(memoryXp),0) FROM grants WHERE userId = :userId AND revoked = 0") suspend fun xpMemory(userId: String): Int
}

@Dao
interface MemoryDao {
    @Upsert suspend fun upsert(memory: MemoryEntity)
    @Query("SELECT * FROM memories WHERE userId = :userId ORDER BY createdAt DESC") fun forUserFlow(userId: String): Flow<List<MemoryEntity>>
    @Query("SELECT * FROM memories WHERE userId = :userId ORDER BY createdAt DESC") suspend fun forUser(userId: String): List<MemoryEntity>
    @Query("SELECT * FROM memories WHERE userId = :userId AND placeId = :placeId ORDER BY createdAt DESC") suspend fun forPlace(userId: String, placeId: String): List<MemoryEntity>
    @Query("SELECT * FROM memories WHERE id = :id") suspend fun byId(id: String): MemoryEntity?
    @Query("DELETE FROM memories WHERE id = :id") suspend fun delete(id: String)
    @Query("SELECT COUNT(*) FROM memories WHERE filePath = :path AND id != :id")
    suspend fun countWithFilePathExcluding(path: String, id: String): Int
    @Query("SELECT * FROM memories WHERE unlockEpochMs IS NOT NULL AND unlockEpochMs > 0 AND unlockEpochMs <= :now AND capsuleUnlocked = 0") suspend fun lockedCapsules(now: Long): List<MemoryEntity>
    @Query("UPDATE memories SET capsuleUnlocked = 1 WHERE id = :id") suspend fun unlock(id: String)
    // "Next episode" capsules unlock on the first approved visit created after them:
    // place-bound capsules need that place; a capsule with no place unlocks on any visit.
    @Query("UPDATE memories SET capsuleUnlocked = 1 WHERE (placeId = :placeId OR placeId IS NULL) AND unlockOnNextEpisode = 1 AND capsuleUnlocked = 0 AND userId = :uid AND createdAt < :visitEpochMs") suspend fun unlockEpisodeCapsules(uid: String, placeId: String, visitEpochMs: Long): Int
    @Query("SELECT COUNT(*) FROM memories WHERE userId = :userId") suspend fun countFor(userId: String): Int
}

@Dao
interface TripDao {
    @Upsert suspend fun upsert(trip: TripEntity)
    @Query("SELECT * FROM trips WHERE userId = :userId ORDER BY closedAt IS NOT NULL, startEpochDay DESC") fun forUserFlow(userId: String): Flow<List<TripEntity>>
    @Query("SELECT * FROM trips WHERE userId = :userId ORDER BY closedAt IS NOT NULL, startEpochDay DESC") suspend fun forUser(userId: String): List<TripEntity>
    @Query("SELECT * FROM trips WHERE id = :id") suspend fun byId(id: String): TripEntity?
    @Query("DELETE FROM trips WHERE id = :id") suspend fun delete(id: String)
    @Upsert suspend fun upsertStop(stop: TripStopEntity)
    @Query("DELETE FROM trip_stops WHERE tripId = :tripId AND placeId = :placeId") suspend fun removeStop(tripId: String, placeId: String)
    @Query("DELETE FROM trip_stops WHERE tripId = :tripId") suspend fun deleteStops(tripId: String)
    @Query("SELECT * FROM trip_stops WHERE tripId = :tripId ORDER BY orderIndex") suspend fun stops(tripId: String): List<TripStopEntity>
    @Query("SELECT * FROM trip_stops WHERE tripId = :tripId ORDER BY orderIndex") fun stopsFlow(tripId: String): Flow<List<TripStopEntity>>

    @Transaction
    suspend fun replaceStops(tripId: String, stops: List<TripStopEntity>) {
        deleteStops(tripId)
        stops.forEach { upsertStop(it) }
    }
}

@Dao
interface MissionDao {
    @Upsert suspend fun upsert(mission: MissionEntity)
    @Query("SELECT * FROM missions ORDER BY kind") fun allFlow(): Flow<List<MissionEntity>>
    @Query("SELECT * FROM missions WHERE id = :id") suspend fun byId(id: String): MissionEntity?
    @Upsert suspend fun enroll(en: MissionEnrollmentEntity)
    @Query("SELECT missionId FROM mission_enrollment WHERE userId = :userId") suspend fun enrollments(userId: String): List<String>
    @Query("SELECT missionId FROM mission_enrollment WHERE userId = :userId") fun enrolledIdsFlow(userId: String): Flow<List<String>>
}

@Dao
interface GroupDao {
    @Upsert suspend fun upsert(group: GroupEntity)
    @Query("SELECT * FROM groups WHERE id = :id") suspend fun byId(id: String): GroupEntity?
    @Query("SELECT * FROM groups WHERE inviteCode = :code") suspend fun byCode(code: String): GroupEntity?
    @Query("SELECT * FROM groups WHERE missionId = :missionId ORDER BY createdEpochMs LIMIT 1") suspend fun byMission(missionId: String): GroupEntity?
    @Upsert suspend fun addMember(m: GroupMembershipEntity)
    @Query("SELECT * FROM group_membership WHERE groupId = :gid") suspend fun members(gid: String): List<GroupMembershipEntity>
    @Query("UPDATE group_membership SET leftAt = :at WHERE groupId = :gid AND userId = :uid") suspend fun leave(gid: String, uid: String, at: Long)
}

@Dao
interface RewardDao {
    @Upsert suspend fun upsertCampaign(c: CampaignEntity)
    @Query("SELECT * FROM campaigns WHERE startEpochMs <= :now AND endEpochMs >= :now") suspend fun activeCampaigns(now: Long): List<CampaignEntity>
    @Query("SELECT * FROM campaigns WHERE id = :id") suspend fun campaign(id: String): CampaignEntity?
    @Query("UPDATE campaigns SET used = used + 1 WHERE id = :id AND used < quota") suspend fun reserveQuota(id: String): Int
    @Upsert suspend fun upsertEntitlement(e: EntitlementEntity)
    @Transaction
    suspend fun reserveAndIssue(campaignId: String, userId: String, perUserLimit: Int, entitlement: EntitlementEntity): Boolean {
        if (forUser(userId).count { it.campaignId == campaignId } >= perUserLimit.coerceAtLeast(1)) return false
        if (reserveQuota(campaignId) != 1) return false
        upsertEntitlement(entitlement)
        return true
    }
    @Query("SELECT * FROM entitlements WHERE userId = :uid ORDER BY issuedAt DESC") fun forUserFlow(uid: String): Flow<List<EntitlementEntity>>
    @Query("SELECT * FROM entitlements WHERE userId = :uid") suspend fun forUser(uid: String): List<EntitlementEntity>
    @Query("SELECT * FROM entitlements WHERE code = :code") suspend fun byCode(code: String): EntitlementEntity?
    @Query("UPDATE entitlements SET redeemedAt = :at WHERE id = :id AND redeemedAt IS NULL AND expiresAt >= :at")
    suspend fun redeem(id: String, at: Long): Int
}

@Dao
interface ContributionDao {
    @Upsert suspend fun upsert(c: ContributionEntity)
    @Query("SELECT * FROM contributions WHERE userId = :uid ORDER BY createdAt DESC") fun forUserFlow(uid: String): Flow<List<ContributionEntity>>
    @Query("SELECT * FROM contributions WHERE userId = :uid ORDER BY createdAt DESC") suspend fun forUser(uid: String): List<ContributionEntity>
    @Query("SELECT COUNT(*) FROM contributions WHERE userId = :uid AND status = 'accepted'") suspend fun acceptedCount(uid: String): Int
    @Query("SELECT * FROM contributions") suspend fun all(): List<ContributionEntity>
    @Query("SELECT * FROM contributions WHERE status IN ('submitted','reviewed_pending','duplicate_check','reviewed') ORDER BY createdAt ASC")
    suspend fun pendingReview(): List<ContributionEntity>
    @Query("UPDATE contributions SET status = :status, reviewedAt = :reviewedAt WHERE id = :id AND status IN ('submitted','reviewed_pending','duplicate_check','reviewed')")
    suspend fun resolveReview(id: String, status: String, reviewedAt: Long): Int
}

@Dao
interface SearchHistoryDao {
    @Upsert suspend fun add(item: RecentSearchEntity)
    @Query("SELECT query FROM recent_searches WHERE userId = :uid ORDER BY at DESC LIMIT 8") suspend fun recent(uid: String): List<String>
    @Query("DELETE FROM recent_searches WHERE userId = :uid") suspend fun clear(uid: String)
}

@Dao
interface SettingsDao {
    @Upsert suspend fun put(item: SettingsEntity)
    @Query("SELECT value FROM settings WHERE key = :key") suspend fun get(key: String): String?
    @Query("SELECT value FROM settings WHERE key = :key") fun valueFlow(key: String): Flow<String?>
}

@Dao
interface AuditDao {
    @Insert suspend fun append(event: AuditEventEntity)
    @Query("SELECT * FROM audit_events ORDER BY seq DESC LIMIT 100") suspend fun recent(): List<AuditEventEntity>
}
