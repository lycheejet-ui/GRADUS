package com.gradus.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercises ORDER BY nameZh") fun observeAll(): Flow<List<ExerciseEntity>>
    @Query("SELECT * FROM exercises ORDER BY nameZh") suspend fun getAll(): List<ExerciseEntity>
    @Query("SELECT * FROM exercises WHERE id = :id") suspend fun get(id: String): ExerciseEntity?
    @Query("SELECT COUNT(*) FROM exercises") suspend fun count(): Int
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertAll(exercises: List<ExerciseEntity>)
    @Insert suspend fun insert(exercise: ExerciseEntity)
    @Query("DELETE FROM exercises") suspend fun clear()
    @Query("DELETE FROM exercises WHERE id = :id AND isCustom = 1") suspend fun deleteCustom(id: String)
}

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites ORDER BY createdAt, exerciseId") suspend fun getAll(): List<FavoriteEntity>
    @Query("SELECT exerciseId FROM favorites") fun observeIds(): Flow<List<String>>
    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE exerciseId = :id)") suspend fun contains(id: String): Boolean
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun add(favorite: FavoriteEntity)
    @Query("DELETE FROM favorites WHERE exerciseId = :id") suspend fun remove(id: String)
}

@Dao
interface WorkoutDao {
    @Insert suspend fun insert(workout: WorkoutEntity)
    @Update suspend fun update(workout: WorkoutEntity)
    @Query("SELECT * FROM workouts WHERE id = :id") suspend fun get(id: String): WorkoutEntity?
    @Query("SELECT * FROM workouts WHERE status = 'active' ORDER BY startedAt DESC LIMIT 1") suspend fun getActive(): WorkoutEntity?
    @Transaction
    @Query("SELECT * FROM workouts WHERE status = 'active' ORDER BY startedAt DESC LIMIT 1")
    fun observeActive(): Flow<WorkoutWithDetails?>
    @Transaction
    @Query("SELECT * FROM workouts WHERE status = 'completed' ORDER BY completedAt DESC")
    fun observeHistory(): Flow<List<WorkoutWithDetails>>
    @Transaction
    @Query("SELECT * FROM workouts WHERE status = 'completed' ORDER BY completedAt DESC")
    suspend fun getHistory(): List<WorkoutWithDetails>
    @Query("SELECT * FROM workouts WHERE status = 'completed' ORDER BY completedAt DESC")
    fun observeCompletedRows(): Flow<List<WorkoutEntity>>
    @Query("SELECT * FROM workouts WHERE status = 'completed' ORDER BY completedAt DESC")
    suspend fun completedRows(): List<WorkoutEntity>
    @Transaction
    @Query("SELECT * FROM workouts WHERE id = :id")
    suspend fun getWithDetails(id: String): WorkoutWithDetails?
    @Query("DELETE FROM workouts") suspend fun clear()
    @Query("DELETE FROM workouts WHERE id = :id") suspend fun delete(id: String)
}

@Dao
interface WorkoutExerciseDao {
    @Insert suspend fun insert(part: WorkoutExerciseEntity)
    @Query("SELECT * FROM workout_exercises WHERE workoutId = :workoutId ORDER BY position") suspend fun forWorkout(workoutId: String): List<WorkoutExerciseEntity>
    @Query("DELETE FROM workout_exercises WHERE id = :partId") suspend fun delete(partId: String)
}

@Dao
interface WorkoutSetDao {
    @Insert suspend fun insert(set: WorkoutSetEntity)
    @Update suspend fun update(set: WorkoutSetEntity)
    @Query("DELETE FROM workout_sets WHERE id = :id") suspend fun delete(id: String)
    @Query("SELECT * FROM workout_sets WHERE workoutExerciseId = :partId ORDER BY position") suspend fun forPart(partId: String): List<WorkoutSetEntity>
}

@Dao
interface TemplateDao {
    @Transaction
    @Query("SELECT * FROM workout_templates ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<WorkoutTemplateWithExercises>>
    @Transaction
    @Query("SELECT * FROM workout_templates ORDER BY updatedAt DESC")
    suspend fun getAllWithExercises(): List<WorkoutTemplateWithExercises>
    @Transaction
    @Query("SELECT * FROM workout_templates WHERE id = :id")
    suspend fun getWithExercises(id: String): WorkoutTemplateWithExercises?
    @Insert suspend fun insert(template: WorkoutTemplateEntity)
    @Insert suspend fun insertParts(parts: List<TemplateExerciseEntity>)
    @Update suspend fun update(template: WorkoutTemplateEntity)
    @Query("DELETE FROM template_exercises WHERE templateId = :templateId") suspend fun deleteParts(templateId: String)
    @Query("DELETE FROM workout_templates") suspend fun clear()
    @Query("DELETE FROM workout_templates WHERE id = :id") suspend fun delete(id: String)
}

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profile WHERE id = 'me'") fun observe(): Flow<ProfileEntity?>
    @Query("SELECT * FROM profile WHERE id = 'me'") suspend fun get(): ProfileEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun save(profile: ProfileEntity)
}

@Dao
interface XpDao {
    @Query("SELECT * FROM xp_transactions ORDER BY createdAt DESC") fun observeAll(): Flow<List<XpTransactionEntity>>
    @Query("SELECT * FROM xp_transactions ORDER BY createdAt DESC") suspend fun getAll(): List<XpTransactionEntity>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(transaction: XpTransactionEntity)
}

@Dao
interface AchievementDao {
    @Query("SELECT * FROM user_achievements") suspend fun getAll(): List<UserAchievementEntity>
    @Query("DELETE FROM user_achievements") suspend fun clear()
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertAll(rows: List<UserAchievementEntity>)
}

@Database(
    entities = [ExerciseEntity::class, WorkoutEntity::class, WorkoutExerciseEntity::class, WorkoutSetEntity::class,
        WorkoutTemplateEntity::class, TemplateExerciseEntity::class, FavoriteEntity::class, ProfileEntity::class,
        XpTransactionEntity::class, UserAchievementEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class GradusDatabase : RoomDatabase() {
    abstract fun exercises(): ExerciseDao
    abstract fun favorites(): FavoriteDao
    abstract fun workouts(): WorkoutDao
    abstract fun workoutExercises(): WorkoutExerciseDao
    abstract fun workoutSets(): WorkoutSetDao
    abstract fun templates(): TemplateDao
    abstract fun profiles(): ProfileDao
    abstract fun xp(): XpDao
    abstract fun achievements(): AchievementDao

    companion object {
        @Volatile private var instance: GradusDatabase? = null
        fun get(context: Context): GradusDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, GradusDatabase::class.java, "gradus.db")
                .build().also { instance = it }
        }
    }
}
