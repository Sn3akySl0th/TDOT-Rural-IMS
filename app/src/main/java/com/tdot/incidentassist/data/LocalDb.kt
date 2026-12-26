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

@Dao
interface StopLogDao {
    @Query("SELECT * FROM stop_logs ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<StopLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: StopLogEntity): Long

    @Update
    suspend fun update(entry: StopLogEntity)

    @Delete
    suspend fun delete(entry: StopLogEntity)

    @Query("UPDATE stop_logs SET latitude = :lat, longitude = :lon WHERE id = :id")
    suspend fun updateCoordinates(id: Long, lat: Double, lon: Double)
}

@Database(entities = [StopLogEntity::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun stopLogDao(): StopLogDao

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

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "tdot_incident_assist.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
