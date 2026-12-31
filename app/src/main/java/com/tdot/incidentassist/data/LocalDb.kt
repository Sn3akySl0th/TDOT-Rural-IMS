package com.tdot.incidentassist.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "stop_logs")
data class StopLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val stopType: String,              // "PULLED_UP" or "DISPATCHED"
    val route: String,
    val direction: String,
    val mileMarker: String,
    val vehicleColor: String,
    val vehicleMake: String,
    val vehicleModel: String,
    val plateState: String,
    val plateNumber: String,
    val occupancy: String,             // "Occupied" or "Abandoned"
    val sceneType: String,
    val sceneDetails: String,
    val lanesCsv: String,
    val servicesCsv: String,
    val outcome: String,
    val workDone: String,
    val clearTime: String,
    val arrivalCalledAtMillis: Long?,
    val durationSeconds: Long,
    val arrivalScript: String,
    val sceneScript: String,
    val closingScript: String,
    val latitude: Double?,
    val longitude: Double?,
    val dispatchTime: String = "",
    val arrivalTime: String = "",
    val sceneUpdateTime: String = ""
)

@Entity(tableName = "incident_drafts")
data class IncidentDraftEntity(
    @PrimaryKey val id: Long = SINGLE_DRAFT_ID,
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val editingLogId: Long? = null,
    val stopType: String,
    val route: String,
    val direction: String,
    val mileMarker: String,
    val selectedColorOption: String,
    val customColor: String,
    val selectedMakeOption: String,
    val customMake: String,
    val selectedModelOption: String,
    val customModel: String,
    val plateStateDisplay: String,
    val plateNumber: String,
    val occupancy: String,
    val sceneType: String,
    val sceneDetails: String,
    val lanesCsv: String,
    val servicesCsv: String,
    val outcome: String,
    val workDone: String,
    val commentCardGiven: Boolean,
    val dispatchTime: String,
    val arrivalTime: String,
    val sceneUpdateTime: String,
    val clearTime: String,
    val arrivalCalledAtMillis: Long?,
    val isTimerRunning: Boolean,
    val elapsedSeconds: Long,
    val currentLat: Double?,
    val currentLon: Double?
) {
    companion object {
        const val SINGLE_DRAFT_ID = 1L
    }
}

@Dao
interface IncidentDraftDao {
    @Query("SELECT * FROM incident_drafts WHERE id = ${IncidentDraftEntity.SINGLE_DRAFT_ID} LIMIT 1")
    suspend fun getActiveDraft(): IncidentDraftEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(draft: IncidentDraftEntity)

    @Query("DELETE FROM incident_drafts")
    suspend fun clear()
}

@Entity(tableName = "tagged_vehicles")
data class TaggedVehicleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val stopLogId: Long? = null,
    val taggedAtMillis: Long = System.currentTimeMillis(),
    val lastCheckedAtMillis: Long? = null,
    val closedAtMillis: Long? = null,
    val recheckCount: Int = 0,
    val status: String = STATUS_TAGGED,
    val route: String,
    val direction: String,
    val mileMarker: String,
    val vehicleColor: String,
    val vehicleMake: String,
    val vehicleModel: String,
    val plateState: String,
    val plateNumber: String,
    val towCompany: String = "",
    val notes: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null
) {
    val isActive: Boolean
        get() = status == STATUS_TAGGED || status == STATUS_TOW_REQUESTED

    companion object {
        const val STATUS_TAGGED = "TAGGED"
        const val STATUS_TOW_REQUESTED = "TOW_REQUESTED"
        const val STATUS_REMOVED = "REMOVED"
        const val STATUS_CLOSED = "CLOSED"
        const val TOW_LIMIT_HOURS = 48L
    }
}

@Dao
interface TaggedVehicleDao {
    @Query("SELECT * FROM tagged_vehicles ORDER BY CASE WHEN status IN ('TAGGED', 'TOW_REQUESTED') THEN 0 ELSE 1 END, taggedAtMillis ASC")
    fun observeAll(): Flow<List<TaggedVehicleEntity>>

    @Query("SELECT * FROM tagged_vehicles WHERE status IN ('TAGGED', 'TOW_REQUESTED') ORDER BY taggedAtMillis ASC")
    fun observeActive(): Flow<List<TaggedVehicleEntity>>

    @Query("SELECT COUNT(*) FROM tagged_vehicles WHERE status IN ('TAGGED', 'TOW_REQUESTED')")
    suspend fun countActive(): Int

    @Query("SELECT * FROM tagged_vehicles WHERE stopLogId = :stopLogId LIMIT 1")
    suspend fun getByStopLogId(stopLogId: Long): TaggedVehicleEntity?

    @Query("SELECT * FROM tagged_vehicles WHERE status IN ('TAGGED', 'TOW_REQUESTED') AND UPPER(plateNumber) = UPPER(:plateNumber) AND :plateNumber != '' LIMIT 1")
    suspend fun findActiveByPlateNumber(plateNumber: String): TaggedVehicleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: TaggedVehicleEntity): Long

    @Update
    suspend fun update(entity: TaggedVehicleEntity)

    @Delete
    suspend fun delete(entity: TaggedVehicleEntity)
}

@Dao
interface StopLogDao {
    @Query("SELECT * FROM stop_logs ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<StopLogEntity>>

    @Query("SELECT * FROM stop_logs WHERE createdAtMillis >= :sinceMillis ORDER BY createdAtMillis DESC")
    suspend fun getSince(sinceMillis: Long): List<StopLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: StopLogEntity): Long

    @Update
    suspend fun update(entry: StopLogEntity)

    @Delete
    suspend fun delete(entry: StopLogEntity)

    @Query("UPDATE stop_logs SET latitude = :lat, longitude = :lon WHERE id = :id")
    suspend fun updateCoordinates(id: Long, lat: Double, lon: Double)
}

@Database(
    entities = [StopLogEntity::class, IncidentDraftEntity::class, TaggedVehicleEntity::class],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun stopLogDao(): StopLogDao
    abstract fun incidentDraftDao(): IncidentDraftDao
    abstract fun taggedVehicleDao(): TaggedVehicleDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE stop_logs ADD COLUMN dispatchTime TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE stop_logs ADD COLUMN arrivalTime TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE stop_logs ADD COLUMN sceneUpdateTime TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `incident_drafts` (
                        `id` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        `editingLogId` INTEGER,
                        `stopType` TEXT NOT NULL,
                        `route` TEXT NOT NULL,
                        `direction` TEXT NOT NULL,
                        `mileMarker` TEXT NOT NULL,
                        `selectedColorOption` TEXT NOT NULL,
                        `customColor` TEXT NOT NULL,
                        `selectedMakeOption` TEXT NOT NULL,
                        `customMake` TEXT NOT NULL,
                        `selectedModelOption` TEXT NOT NULL,
                        `customModel` TEXT NOT NULL,
                        `plateStateDisplay` TEXT NOT NULL,
                        `plateNumber` TEXT NOT NULL,
                        `occupancy` TEXT NOT NULL,
                        `sceneType` TEXT NOT NULL,
                        `sceneDetails` TEXT NOT NULL,
                        `lanesCsv` TEXT NOT NULL,
                        `servicesCsv` TEXT NOT NULL,
                        `outcome` TEXT NOT NULL,
                        `workDone` TEXT NOT NULL,
                        `commentCardGiven` INTEGER NOT NULL,
                        `dispatchTime` TEXT NOT NULL,
                        `arrivalTime` TEXT NOT NULL,
                        `sceneUpdateTime` TEXT NOT NULL,
                        `clearTime` TEXT NOT NULL,
                        `arrivalCalledAtMillis` INTEGER,
                        `isTimerRunning` INTEGER NOT NULL,
                        `elapsedSeconds` INTEGER NOT NULL,
                        `currentLat` REAL,
                        `currentLon` REAL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tagged_vehicles` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `stopLogId` INTEGER,
                        `taggedAtMillis` INTEGER NOT NULL,
                        `lastCheckedAtMillis` INTEGER,
                        `closedAtMillis` INTEGER,
                        `recheckCount` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `route` TEXT NOT NULL,
                        `direction` TEXT NOT NULL,
                        `mileMarker` TEXT NOT NULL,
                        `vehicleColor` TEXT NOT NULL,
                        `vehicleMake` TEXT NOT NULL,
                        `vehicleModel` TEXT NOT NULL,
                        `plateState` TEXT NOT NULL,
                        `plateNumber` TEXT NOT NULL,
                        `towCompany` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `latitude` REAL,
                        `longitude` REAL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "tdot_incident_assist.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
