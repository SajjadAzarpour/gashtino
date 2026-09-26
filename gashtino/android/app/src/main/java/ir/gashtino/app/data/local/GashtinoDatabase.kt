package ir.gashtino.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import ir.gashtino.app.data.seed.FixtureContent
import javax.inject.Inject
import javax.inject.Singleton

@Database(
    version = 2,
    exportSchema = true,
    entities = [
        GeographyEntity::class,
        PlaceEntity::class,
        SavedPlaceEntity::class,
        VisitEntity::class,
        GrantEntity::class,
        MemoryEntity::class,
        TripEntity::class,
        TripStopEntity::class,
        MissionEntity::class,
        MissionEnrollmentEntity::class,
        GroupEntity::class,
        GroupMembershipEntity::class,
        CampaignEntity::class,
        EntitlementEntity::class,
        ContributionEntity::class,
        RecentSearchEntity::class,
        SettingsEntity::class,
        AuditEventEntity::class,
    ],
)
abstract class GashtinoDatabase : RoomDatabase() {
    abstract fun geography(): GeographyDao
    abstract fun places(): PlaceDao
    abstract fun saved(): SavedPlaceDao
    abstract fun userData(): UserDataDao
    abstract fun visits(): VisitDao
    abstract fun grants(): GrantDao
    abstract fun memories(): MemoryDao
    abstract fun trips(): TripDao
    abstract fun missions(): MissionDao
    abstract fun groups(): GroupDao
    abstract fun rewards(): RewardDao
    abstract fun contributions(): ContributionDao
    abstract fun searchHistory(): SearchHistoryDao
    abstract fun settings(): SettingsDao
    abstract fun audit(): AuditDao

    companion object {
        const val NAME = "gashtino.db"
    }
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDb(@ApplicationContext context: Context): GashtinoDatabase =
        Room.databaseBuilder(context, GashtinoDatabase::class.java, GashtinoDatabase.NAME)
            .addMigrations(MIGRATION_1_2)
            .fallbackToDestructiveMigration()
            .build()

    @Provides fun provideGeographyDao(db: GashtinoDatabase) = db.geography()
    @Provides fun providePlaceDao(db: GashtinoDatabase) = db.places()
    @Provides fun provideSavedPlaceDao(db: GashtinoDatabase) = db.saved()
    @Provides fun provideUserDataDao(db: GashtinoDatabase) = db.userData()
    @Provides fun provideVisitDao(db: GashtinoDatabase) = db.visits()
    @Provides fun provideGrantDao(db: GashtinoDatabase) = db.grants()
    @Provides fun provideMemoryDao(db: GashtinoDatabase) = db.memories()
    @Provides fun provideTripDao(db: GashtinoDatabase) = db.trips()
    @Provides fun provideMissionDao(db: GashtinoDatabase) = db.missions()
    @Provides fun provideGroupDao(db: GashtinoDatabase) = db.groups()
    @Provides fun provideRewardDao(db: GashtinoDatabase) = db.rewards()
    @Provides fun provideContributionDao(db: GashtinoDatabase) = db.contributions()
    @Provides fun provideSearchHistoryDao(db: GashtinoDatabase) = db.searchHistory()
    @Provides fun provideSettingsDao(db: GashtinoDatabase) = db.settings()
    @Provides fun provideAuditDao(db: GashtinoDatabase) = db.audit()
}

/** Preserve existing trips when structured planner fields are introduced. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE trips ADD COLUMN startPlaceId TEXT")
        db.execSQL("ALTER TABLE trips ADD COLUMN endPlaceId TEXT")
        db.execSQL("ALTER TABLE trips ADD COLUMN transportMode TEXT NOT NULL DEFAULT 'car'")
    }
}

/**
 * Seeds sample content exactly once (upsert by fixed IDs makes re-runs harmless).
 * Invoked from the Application scope so the first query path never races an empty DB.
 */
@Singleton
class ContentSeeder @Inject constructor(private val db: GashtinoDatabase) {
    suspend fun seedIfNeeded() {
        if (!db.places().all().isEmpty()) return
        FixtureContent.seedGeography(db.geography())
        FixtureContent.seedPlaces(db.places())
        FixtureContent.seedMissions(db.missions())
        FixtureContent.seedRewards(db.rewards())
    }
}
