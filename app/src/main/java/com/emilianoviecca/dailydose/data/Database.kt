package com.emilianoviecca.dailydose.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/** v2: allenamenti importati da Health Connect (ID esterno e app di origine). */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE workouts ADD COLUMN externalId TEXT")
        db.execSQL("ALTER TABLE workouts ADD COLUMN source TEXT")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_workouts_externalId ON workouts (externalId)")
    }
}

@Dao
interface PlanDao {
    @Query("SELECT * FROM plans ORDER BY startDate DESC, id DESC")
    fun plansFlow(): Flow<List<TherapyPlan>>

    @Query("SELECT * FROM plans")
    suspend fun allPlans(): List<TherapyPlan>

    @Query("SELECT * FROM plans WHERE id = :id")
    suspend fun plan(id: Long): TherapyPlan?

    @Insert
    suspend fun insertPlan(p: TherapyPlan): Long

    @Upsert
    suspend fun upsertPlan(p: TherapyPlan)

    @Query("DELETE FROM plans WHERE id = :id")
    suspend fun deletePlan(id: Long)

    @Query("SELECT * FROM medicines ORDER BY planId, sortOrder, id")
    fun medicinesFlow(): Flow<List<Medicine>>

    @Query("SELECT * FROM medicines")
    suspend fun allMedicines(): List<Medicine>

    @Query("SELECT * FROM medicines WHERE planId = :planId ORDER BY sortOrder, id")
    suspend fun medicinesOf(planId: Long): List<Medicine>

    @Query("SELECT * FROM medicines WHERE id = :id")
    suspend fun medicine(id: Long): Medicine?

    @Insert
    suspend fun insertMedicine(m: Medicine): Long

    @Upsert
    suspend fun upsertMedicine(m: Medicine)

    @Query("DELETE FROM medicines WHERE id = :id")
    suspend fun deleteMedicine(id: Long)
}

@Dao
interface DoseDao {
    @Query("SELECT * FROM dose_logs")
    fun logsFlow(): Flow<List<DoseLog>>

    @Query("SELECT * FROM dose_logs")
    suspend fun allLogs(): List<DoseLog>

    @Query("SELECT * FROM dose_logs WHERE date = :date")
    suspend fun logsOn(date: String): List<DoseLog>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(log: DoseLog)

    @Query("DELETE FROM dose_logs WHERE medicineId = :medicineId AND date = :date AND moment = :moment")
    suspend fun remove(medicineId: Long, date: String, moment: String)
}

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profile WHERE id = 1")
    fun profileFlow(): Flow<Profile?>

    @Query("SELECT * FROM profile WHERE id = 1")
    suspend fun profile(): Profile?

    @Upsert
    suspend fun upsert(p: Profile)

    @Query("SELECT * FROM weights ORDER BY date ASC")
    fun weightsFlow(): Flow<List<WeightEntry>>

    @Query("SELECT * FROM weights ORDER BY date ASC")
    suspend fun allWeights(): List<WeightEntry>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putWeight(w: WeightEntry)

    @Query("SELECT date FROM weights")
    suspend fun weightDates(): List<String>

    @Delete
    suspend fun deleteWeight(w: WeightEntry)
}

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM workouts ORDER BY date DESC, createdAt DESC")
    fun workoutsFlow(): Flow<List<Workout>>

    @Query("SELECT * FROM workouts")
    suspend fun allWorkouts(): List<Workout>

    @Query("SELECT * FROM workouts WHERE id = :id")
    suspend fun workout(id: Long): Workout?

    @Upsert
    suspend fun upsert(w: Workout)

    @Query("DELETE FROM workouts WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT externalId FROM workouts WHERE externalId IS NOT NULL")
    suspend fun externalIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(w: Workout): Long
}

@Dao
abstract class MaintenanceDao {
    @Query("DELETE FROM dose_logs") abstract suspend fun clearLogs()
    @Query("DELETE FROM medicines") abstract suspend fun clearMedicines()
    @Query("DELETE FROM plans") abstract suspend fun clearPlans()
    @Query("DELETE FROM weights") abstract suspend fun clearWeights()
    @Query("DELETE FROM workouts") abstract suspend fun clearWorkouts()
    @Query("DELETE FROM profile") abstract suspend fun clearProfile()

    @Insert abstract suspend fun insertPlans(p: List<TherapyPlan>)
    @Insert abstract suspend fun insertMedicines(m: List<Medicine>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun insertLogs(l: List<DoseLog>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun insertWeights(w: List<WeightEntry>)
    @Insert abstract suspend fun insertWorkouts(w: List<Workout>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun insertProfile(p: Profile)

    @Transaction
    open suspend fun replaceAll(
        profile: Profile?, weights: List<WeightEntry>, plans: List<TherapyPlan>,
        medicines: List<Medicine>, logs: List<DoseLog>, workouts: List<Workout>,
    ) {
        clearLogs(); clearMedicines(); clearPlans(); clearWeights(); clearWorkouts(); clearProfile()
        profile?.let { insertProfile(it) }
        insertWeights(weights)
        insertPlans(plans)
        insertMedicines(medicines)
        insertLogs(logs)
        insertWorkouts(workouts)
    }
}

@Database(
    entities = [TherapyPlan::class, Medicine::class, DoseLog::class, Profile::class, WeightEntry::class, Workout::class],
    version = 2,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun plans(): PlanDao
    abstract fun doses(): DoseDao
    abstract fun profile(): ProfileDao
    abstract fun workouts(): WorkoutDao
    abstract fun maintenance(): MaintenanceDao

    companion object {
        @Volatile private var instance: AppDatabase? = null
        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "dailydose.db")
                .addMigrations(MIGRATION_1_2)
                .build().also { instance = it }
        }
    }
}
