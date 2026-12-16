package com.gradus.app.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "exercises", indices = [Index("muscle"), Index("equipment")])
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val englishName: String,
    val nameZh: String,
    val muscle: String,
    val equipment: String,
    val aliases: String = "",
    val isCustom: Boolean = false,
)

@Entity(
    tableName = "workouts",
    indices = [Index("status"), Index("startedAt"), Index("completedAt")],
)
data class WorkoutEntity(
    @PrimaryKey val id: String,
    val title: String,
    val status: String = STATUS_ACTIVE,
    val startedAt: Long,
    val completedAt: Long? = null,
    val notes: String = "",
    val templateId: String? = null,
    val timezoneId: String,
) {
    companion object {
        const val STATUS_ACTIVE = "active"
        const val STATUS_COMPLETED = "completed"
    }
}

@Entity(
    tableName = "workout_exercises",
    foreignKeys = [
        ForeignKey(WorkoutEntity::class, ["id"], ["workoutId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ExerciseEntity::class, ["id"], ["exerciseId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("workoutId"), Index("exerciseId"), Index(value = ["workoutId", "position"], unique = true)],
)
data class WorkoutExerciseEntity(
    @PrimaryKey val id: String,
    val workoutId: String,
    val exerciseId: String,
    val position: Int,
    val restSeconds: Int = 90,
)

@Entity(
    tableName = "workout_sets",
    foreignKeys = [ForeignKey(WorkoutExerciseEntity::class, ["id"], ["workoutExerciseId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("workoutExerciseId"), Index(value = ["workoutExerciseId", "position"], unique = true)],
)
data class WorkoutSetEntity(
    @PrimaryKey val id: String,
    val workoutExerciseId: String,
    val position: Int,
    val weightKg: Double,
    val reps: Int,
    val kind: String = "working",
    val rpe: Double? = null,
    val rir: Int? = null,
    val completedAt: Long? = null,
)

@Entity(tableName = "workout_templates", indices = [Index("updatedAt")])
data class WorkoutTemplateEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "template_exercises",
    foreignKeys = [
        ForeignKey(WorkoutTemplateEntity::class, ["id"], ["templateId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ExerciseEntity::class, ["id"], ["exerciseId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("templateId"), Index("exerciseId"), Index(value = ["templateId", "position"], unique = true)],
)
data class TemplateExerciseEntity(
    @PrimaryKey val id: String,
    val templateId: String,
    val exerciseId: String,
    val position: Int,
    val targetSets: Int = 3,
    val targetReps: Int = 8,
    val targetWeightKg: Double = 0.0,
    val restSeconds: Int = 90,
)

@Entity(tableName = "favorites", foreignKeys = [ForeignKey(ExerciseEntity::class, ["id"], ["exerciseId"], onDelete = ForeignKey.CASCADE)])
data class FavoriteEntity(@PrimaryKey val exerciseId: String, val createdAt: Long)

@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: String = "me",
    val displayName: String = "训练者",
    val goal: String = "力量提升",
    val weeklyTarget: Int = 3,
    val bodyWeightKg: Double? = null,
    val units: String = "kg",
    val darkTheme: Boolean = true,
)

@Entity(
    tableName = "xp_transactions",
    foreignKeys = [ForeignKey(WorkoutEntity::class, ["id"], ["workoutId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("createdAt"), Index("workoutId", unique = true)],
)
data class XpTransactionEntity(
    @PrimaryKey val id: String,
    val workoutId: String,
    val amount: Int,
    val reason: String,
    val createdAt: Long,
)

@Entity(tableName = "user_achievements")
data class UserAchievementEntity(@PrimaryKey val id: String, val unlockedAt: Long)

data class WorkoutWithDetails(
    @Embedded val workout: WorkoutEntity,
    @Relation(parentColumn = "id", entityColumn = "workoutId", entity = WorkoutExerciseEntity::class)
    val exerciseParts: List<WorkoutExerciseWithDetails>,
)

data class WorkoutExerciseWithDetails(
    @Embedded val part: WorkoutExerciseEntity,
    @Relation(parentColumn = "id", entityColumn = "workoutExerciseId")
    val sets: List<WorkoutSetEntity>,
    @Relation(parentColumn = "exerciseId", entityColumn = "id")
    val exercise: ExerciseEntity?,
)

data class WorkoutTemplateWithExercises(
    @Embedded val template: WorkoutTemplateEntity,
    @Relation(parentColumn = "id", entityColumn = "templateId", entity = TemplateExerciseEntity::class)
    val exercises: List<TemplateExerciseWithDetails>,
)

data class TemplateExerciseWithDetails(
    @Embedded val part: TemplateExerciseEntity,
    @Relation(parentColumn = "exerciseId", entityColumn = "id")
    val exercise: ExerciseEntity?,
)
