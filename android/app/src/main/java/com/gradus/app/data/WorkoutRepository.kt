package com.gradus.app.data

import androidx.room.withTransaction
import com.gradus.app.domain.AchievementProgress
import com.gradus.app.domain.achievementProgress
import com.gradus.app.domain.estimatedOneRepMax
import com.gradus.app.domain.isValidSet
import com.gradus.app.domain.localDate
import com.gradus.app.domain.streakSummary
import com.gradus.app.domain.workoutXpReward
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

data class TemplateExerciseDraft(
    val exerciseId: String,
    val targetSets: Int = 3,
    val targetReps: Int = 8,
    val targetWeightKg: Double = 0.0,
    val restSeconds: Int = 90,
)

data class ProgressSnapshot(
    val completedWorkouts: List<WorkoutWithDetails>,
    val xpTransactions: List<XpTransactionEntity>,
    val achievements: List<AchievementProgress>,
    val currentStreak: Int,
    val bestStreak: Int,
    val totalVolumeKg: Double,
    val personalRecords: List<Pair<ExerciseEntity, Double>>,
    val currentWeekCount: Int,
    val unlockedAt: Map<String, Long>,
    val recentDailyVolumeKg: List<Double>,
)

class WorkoutRepository(private val db: GradusDatabase) {
    val exercises: Flow<List<ExerciseEntity>> = db.exercises().observeAll()
    val favoriteIds: Flow<List<String>> = db.favorites().observeIds()
    val activeWorkout: Flow<WorkoutWithDetails?> = db.workouts().observeActive()
    val history: Flow<List<WorkoutWithDetails>> = db.workouts().observeHistory()
    val templates: Flow<List<WorkoutTemplateWithExercises>> = db.templates().observeAll()
    val profile: Flow<ProfileEntity?> = db.profiles().observe()
    val xpTransactions: Flow<List<XpTransactionEntity>> = db.xp().observeAll()

    suspend fun initialize() = db.withTransaction {
        if (db.exercises().count() == 0) db.exercises().insertAll(ExerciseCatalog.builtIns)
        if (db.profiles().get() == null) db.profiles().save(ProfileEntity())
    }

    suspend fun toggleFavorite(exerciseId: String) {
        if (db.favorites().contains(exerciseId)) db.favorites().remove(exerciseId)
        else db.favorites().add(FavoriteEntity(exerciseId, System.currentTimeMillis()))
    }

    suspend fun addCustomExercise(nameZh: String, muscle: String, equipment: String) {
        val name = nameZh.trim()
        require(name.isNotEmpty()) { "请填写动作名称。" }
        db.exercises().insert(ExerciseEntity("custom-${UUID.randomUUID()}", name, name, muscle, equipment, isCustom = true))
    }

    suspend fun deleteCustomExercise(id: String) = db.exercises().deleteCustom(id)

    suspend fun saveProfile(profile: ProfileEntity) = db.profiles().save(profile)

    suspend fun updateWorkoutNotes(workoutId: String, notes: String) = db.withTransaction {
        val workout = db.workouts().get(workoutId) ?: error("找不到这次训练。")
        require(workout.status == WorkoutEntity.STATUS_ACTIVE) { "训练已结束。" }
        db.workouts().update(workout.copy(notes = notes.take(2_000)))
    }

    suspend fun startFreeWorkout(now: Long = System.currentTimeMillis()): String = db.withTransaction {
        db.workouts().getActive()?.let { return@withTransaction it.id }
        val id = UUID.randomUUID().toString()
        db.workouts().insert(WorkoutEntity(id, "自由训练", startedAt = now, timezoneId = ZoneId.systemDefault().id))
        id
    }

    suspend fun startTemplate(templateId: String, now: Long = System.currentTimeMillis()): String = db.withTransaction {
        db.workouts().getActive()?.let { return@withTransaction it.id }
        val template = db.templates().getWithExercises(templateId) ?: error("找不到这个训练模板。")
        val id = UUID.randomUUID().toString()
        db.workouts().insert(WorkoutEntity(id, template.template.name, startedAt = now, templateId = templateId, timezoneId = ZoneId.systemDefault().id))
        val prior = db.workouts().getHistory()
        template.exercises.sortedBy { it.part.position }.forEachIndexed { position, item ->
            addTemplateExerciseToWorkout(id, position, item, prior)
        }
        id
    }

    /** Adds only missing template exercises to the current session, preserving its recorded work. */
    suspend fun importTemplateIntoActiveWorkout(templateId: String, preferTemplateTargets: Boolean = false): String = db.withTransaction {
        val active = db.workouts().getActive() ?: error("当前没有进行中的训练。")
        val template = db.templates().getWithExercises(templateId) ?: error("找不到这个训练模板。")
        val activeDetails = db.workouts().getWithDetails(active.id) ?: error("找不到这次训练。")
        val existingExerciseIds = activeDetails.exerciseParts.map { it.part.exerciseId }.toSet()
        val missingExercises = template.exercises
            .sortedBy { it.part.position }
            .filter { it.part.exerciseId !in existingExerciseIds }
        val nextPosition = (activeDetails.exerciseParts.maxOfOrNull { it.part.position } ?: -1) + 1
        val prior = if (missingExercises.isEmpty() || preferTemplateTargets) emptyList() else db.workouts().getHistory()
        missingExercises.forEachIndexed { offset, item ->
            addTemplateExerciseToWorkout(active.id, nextPosition + offset, item, prior)
        }

        // An untouched free session becomes a session of this template. Keep notes and all
        // existing workout metadata intact when importing into a session with recorded work.
        if (active.title == "自由训练" && active.templateId == null && activeDetails.exerciseParts.isEmpty() && missingExercises.isNotEmpty()) {
            db.workouts().update(active.copy(title = template.template.name, templateId = templateId))
        }
        active.id
    }

    private suspend fun addTemplateExerciseToWorkout(
        workoutId: String,
        position: Int,
        item: TemplateExerciseWithDetails,
        prior: List<WorkoutWithDetails>,
    ) {
        val partId = UUID.randomUUID().toString()
        db.workoutExercises().insert(WorkoutExerciseEntity(
            partId, workoutId, item.part.exerciseId, position, item.part.restSeconds,
        ))
        val previousSets = prior.asSequence()
            .flatMap { it.exerciseParts.asSequence() }
            .firstOrNull { it.part.exerciseId == item.part.exerciseId }
            ?.sets.orEmpty().sortedBy { it.position }
        (1..item.part.targetSets.coerceIn(1, 12)).forEach { setPosition ->
            val previous = previousSets.getOrNull(setPosition - 1) ?: previousSets.firstOrNull()
            db.workoutSets().insert(WorkoutSetEntity(
                UUID.randomUUID().toString(), partId, setPosition,
                previous?.weightKg ?: item.part.targetWeightKg,
                previous?.reps ?: item.part.targetReps,
            ))
        }
    }

    suspend fun createTemplate(name: String, exerciseIds: List<String>) =
        createTemplateWithExercises(name, exerciseIds.distinct().map(::TemplateExerciseDraft))

    suspend fun createTemplateWithExercises(name: String, exercises: List<TemplateExerciseDraft>) = db.withTransaction {
        val title = name.trim()
        require(title.isNotEmpty()) { "请填写模板名称。" }
        require(title.length <= 80) { "模板名称不能超过 80 个字符。" }
        require(exercises.size in 1..100) { "模板需要包含 1 到 100 个动作。" }
        require(exercises.map { it.exerciseId }.distinct().size == exercises.size) { "模板中不能重复添加同一个动作。" }
        exercises.forEach { item ->
            require(db.exercises().get(item.exerciseId) != null) { "模板包含不存在的动作。" }
            require(item.targetSets in 1..12) { "每个动作的组数需在 1 到 12 组之间。" }
            require(item.targetReps in 1..1000) { "每组次数需在 1 到 1000 次之间。" }
            require(item.targetWeightKg.isFinite() && item.targetWeightKg in 0.0..1000.0) { "训练重量需在 0 到 1000 kg 之间。" }
            require(item.restSeconds in 0..3600) { "组间休息需在 0 到 3600 秒之间。" }
        }
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        db.templates().insert(WorkoutTemplateEntity(id, title, now, now))
        db.templates().insertParts(exercises.mapIndexed { index, item ->
            TemplateExerciseEntity(
                id = UUID.randomUUID().toString(),
                templateId = id,
                exerciseId = item.exerciseId,
                position = index,
                targetSets = item.targetSets,
                targetReps = item.targetReps,
                targetWeightKg = item.targetWeightKg,
                restSeconds = item.restSeconds,
            )
        })
        id
    }

    suspend fun getTemplate(id: String): WorkoutTemplateWithExercises? = db.templates().getWithExercises(id)

    /** A complete permutation preserves targets and IDs, while the transaction avoids position collisions. */
    suspend fun reorderTemplateExercises(
        templateId: String,
        orderedPartIds: List<String>,
        now: Long = System.currentTimeMillis(),
    ) = db.withTransaction {
        val template = db.templates().getWithExercises(templateId) ?: error("找不到这个训练模板，请返回模板列表。")
        val parts = template.exercises.map { it.part }
        require(orderedPartIds.size == parts.size && orderedPartIds.distinct().size == parts.size &&
            orderedPartIds.toSet() == parts.map { it.id }.toSet()) {
            "模板动作已发生变化，请返回后重新打开排序。"
        }
        if (orderedPartIds == parts.sortedBy { it.position }.map { it.id }) return@withTransaction
        val byId = parts.associateBy { it.id }
        // No table references template-part IDs. Reinsert the same rows in one transaction so
        // swaps cannot violate the unique (templateId, position) index halfway through.
        db.templates().deleteParts(templateId)
        db.templates().insertParts(orderedPartIds.mapIndexed { index, id -> byId.getValue(id).copy(position = index) })
        db.templates().update(template.template.copy(updatedAt = maxOf(now, template.template.updatedAt)))
    }

    suspend fun deleteTemplate(id: String) = db.templates().delete(id)

    suspend fun addExerciseToActive(exerciseId: String): String = db.withTransaction {
        val workout = db.workouts().getActive() ?: error("当前没有进行中的训练。")
        val existing = db.workoutExercises().forWorkout(workout.id)
        db.exercises().get(exerciseId) ?: error("找不到这个动作。")
        val partId = UUID.randomUUID().toString()
        val position = (existing.maxOfOrNull { it.position } ?: -1) + 1
        db.workoutExercises().insert(WorkoutExerciseEntity(partId, workout.id, exerciseId, position))
        val previousSets = db.workouts().getHistory().asSequence()
            .flatMap { it.exerciseParts.asSequence() }
            .firstOrNull { it.part.exerciseId == exerciseId }?.sets.orEmpty().sortedBy { it.position }
        val source = previousSets.firstOrNull()
        repeat(3) { index ->
            db.workoutSets().insert(WorkoutSetEntity(UUID.randomUUID().toString(), partId, index + 1, source?.weightKg ?: 0.0, source?.reps ?: 8))
        }
        partId
    }

    suspend fun addSet(partId: String) = db.withTransaction {
        requireActivePart(partId)
        val sets = db.workoutSets().forPart(partId)
        val last = sets.lastOrNull()
        val position = (sets.maxOfOrNull { it.position } ?: 0) + 1
        db.workoutSets().insert(WorkoutSetEntity(UUID.randomUUID().toString(), partId, position, last?.weightKg ?: 0.0, last?.reps ?: 8))
    }

    suspend fun removeSet(setId: String) = db.withTransaction {
        val active = db.workouts().getActive() ?: error("训练已结束。")
        val detail = db.workouts().getWithDetails(active.id) ?: error("找不到这次训练。")
        require(detail.exerciseParts.any { part -> part.sets.any { it.id == setId } }) { "训练组不存在。" }
        db.workoutSets().delete(setId)
    }

    private suspend fun requireActivePart(partId: String) {
        val active = db.workouts().getActive() ?: error("训练已结束。")
        require(db.workoutExercises().forWorkout(active.id).any { it.id == partId }) { "训练动作不存在。" }
    }

    suspend fun removeExerciseFromActive(partId: String) = db.withTransaction {
        requireActivePart(partId)
        db.workoutExercises().delete(partId)
    }

    suspend fun updateSet(set: WorkoutSetEntity) = db.withTransaction {
        require(set.weightKg.isFinite() && set.weightKg in 0.0..1000.0) { "重量需在 0 到 1000 kg 之间。" }
        require(set.reps in 0..1000) { "次数需在 0 到 1000 之间。" }
        require(set.kind in setOf("warmup", "working", "failure")) { "训练组类型无效。" }
        require(set.rpe == null || (set.rpe.isFinite() && set.rpe in 1.0..10.0)) { "RPE 需在 1 到 10 之间。" }
        require(set.rir == null || set.rir in 0..20) { "RIR 需在 0 到 20 之间。" }
        val active = db.workouts().getActive() ?: error("训练已结束。")
        val part = db.workoutExercises().forWorkout(active.id).firstOrNull { it.id == set.workoutExerciseId }
        require(part != null) { "训练动作不存在。" }
        require(db.workoutSets().forPart(part.id).any { it.id == set.id }) { "训练组不存在。" }
        db.workoutSets().update(set.copy(completedAt = if (set.completedAt != null && isValidSet(set.weightKg, set.reps)) set.completedAt else null))
    }

    suspend fun completeWorkout(workoutId: String, notes: String = "", now: Long = System.currentTimeMillis()): Int = db.withTransaction {
        val workout = db.workouts().get(workoutId) ?: error("找不到这次训练。")
        if (workout.status != WorkoutEntity.STATUS_ACTIVE) return@withTransaction 0
        val detail = db.workouts().getWithDetails(workoutId) ?: error("找不到这次训练。")
        val completedSets = detail.exerciseParts.flatMap { it.sets }.filter { it.completedAt != null && isValidSet(it.weightKg, it.reps) }
        require(completedSets.isNotEmpty()) { "至少完成一组有效训练后才能结束训练。" }
        val existingXp = db.xp().getAll().map { it.createdAt to it.amount }
        val amount = workoutXpReward(existingXp, now, ZoneId.of(workout.timezoneId))
        val finished = workout.copy(status = WorkoutEntity.STATUS_COMPLETED, completedAt = now, notes = notes.trim())
        db.workouts().update(finished)
        db.xp().insert(XpTransactionEntity("workout-complete:$workoutId", workoutId, amount, "完成训练", now))

        val previousHistory = db.workouts().getHistory().filterNot { it.workout.id == workoutId }
        val allDetails = previousHistory + detail.copy(workout = finished)
        val allSets = allDetails.flatMap { wd -> wd.exerciseParts.flatMap { part -> part.sets.map { it to part } } }
        val volume = allSets.sumOf { (set, _) -> if (set.completedAt != null && isValidSet(set.weightKg, set.reps)) set.weightKg * set.reps else 0.0 }
        val prCount = allSets.filter { (set, _) -> set.completedAt != null && isValidSet(set.weightKg, set.reps) }
            .groupBy { it.second.part.exerciseId }
            .count { (_, rows) -> (rows.maxOfOrNull { (set, _) -> estimatedOneRepMax(set.weightKg, set.reps) } ?: 0.0) > 0.0 }
        val dates = allDetails.mapNotNull { row -> row.workout.completedAt?.let { at ->
            localDate(at, runCatching { ZoneId.of(row.workout.timezoneId) }.getOrDefault(ZoneId.systemDefault()))
        } }
        val streak = streakSummary(dates, localDate(now, ZoneId.of(workout.timezoneId)))
        val milestones = achievementProgress(allDetails.size, prCount, volume, streak.best,
            allSets.count { (set, _) -> set.completedAt != null && isValidSet(set.weightKg, set.reps) })
        val unlocked = db.achievements().getAll().map { it.id }.toSet()
        db.achievements().insertAll(milestones.filter { it.unlocked && it.id !in unlocked }.map { UserAchievementEntity(it.id, now) })
        amount
    }

    suspend fun abandonWorkout(id: String) = db.withTransaction {
        require(db.workouts().get(id)?.status == WorkoutEntity.STATUS_ACTIVE) { "训练已结束。" }
        db.workouts().delete(id)
    }

    suspend fun deleteWorkout(id: String) = db.withTransaction {
        require(db.workouts().get(id)?.status == WorkoutEntity.STATUS_COMPLETED) { "只能删除已完成的训练。" }
        val priorUnlocks = db.achievements().getAll().associate { it.id to it.unlockedAt }
        db.workouts().delete(id)
        db.achievements().clear()
        val rows = db.workouts().completedRows()
        val details = db.workouts().getHistory()
        val allSets = details.flatMap { wd -> wd.exerciseParts.flatMap { p -> p.sets.map { it to p } } }
        val prCount = allSets
            .filter { (set, _) -> set.completedAt != null && isValidSet(set.weightKg, set.reps) }
            .groupBy { it.second.part.exerciseId }
            .count { (_, rows) -> (rows.maxOfOrNull { (set, _) -> estimatedOneRepMax(set.weightKg, set.reps) } ?: 0.0) > 0.0 }
        val volume = allSets.sumOf { (set, _) -> if (set.completedAt != null && isValidSet(set.weightKg, set.reps)) set.weightKg * set.reps else 0.0 }
        val dates = details.mapNotNull { wd -> wd.workout.completedAt?.let { localDate(it, runCatching { ZoneId.of(wd.workout.timezoneId) }.getOrDefault(ZoneId.systemDefault())) } }
        val streak = streakSummary(dates, LocalDate.now())
        db.achievements().insertAll(achievementProgress(rows.size, prCount, volume, streak.best, allSets.count { (set, _) -> set.completedAt != null && isValidSet(set.weightKg, set.reps) })
            .filter { it.unlocked }.map { UserAchievementEntity(it.id, priorUnlocks[it.id] ?: System.currentTimeMillis()) })
    }

    suspend fun progressSnapshot(now: Long = System.currentTimeMillis()): ProgressSnapshot {
        val history = db.workouts().getHistory()
        val xp = db.xp().getAll()
        val setsWithExercise = history.flatMap { it.exerciseParts.flatMap { part -> part.sets.map { set -> set to part } } }
            .filter { (set, _) -> set.completedAt != null && isValidSet(set.weightKg, set.reps) }
        val records = setsWithExercise.groupBy { it.second.part.exerciseId }.mapNotNull { (exerciseId, rows) ->
            val oneRepMax = rows.maxOfOrNull { (set, _) -> estimatedOneRepMax(set.weightKg, set.reps) } ?: 0.0
            if (oneRepMax <= 0.0) return@mapNotNull null
            val exercise = db.exercises().get(exerciseId) ?: return@mapNotNull null
            exercise to oneRepMax
        }.sortedByDescending { it.second }
        val dates = history.mapNotNull { wd -> wd.workout.completedAt?.let { at ->
            localDate(at, runCatching { ZoneId.of(wd.workout.timezoneId) }.getOrDefault(ZoneId.systemDefault()))
        } }
        val today = localDate(now)
        val streak = streakSummary(dates, today)
        val volume = setsWithExercise.sumOf { it.first.weightKg * it.first.reps }
        val milestones = achievementProgress(history.size, records.size, volume, streak.best, setsWithExercise.size)
        val currentMonday = today.with(java.time.DayOfWeek.MONDAY)
        val weekCount = history.count { wd -> wd.workout.completedAt?.let { localDate(it) in currentMonday..today } == true }
        val dailyVolume = (6 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            history.filter { workout ->
                workout.workout.completedAt?.let { at ->
                    localDate(at, runCatching { ZoneId.of(workout.workout.timezoneId) }.getOrDefault(ZoneId.systemDefault())) == date
                } == true
            }
                .sumOf { workout -> workout.exerciseParts.sumOf { part -> part.sets.sumOf { set -> if (set.completedAt != null && isValidSet(set.weightKg, set.reps)) set.weightKg * set.reps else 0.0 } } }
        }
        return ProgressSnapshot(history, xp, milestones, streak.current, streak.best, volume, records, weekCount,
            db.achievements().getAll().associate { it.id to it.unlockedAt }, dailyVolume)
    }

    suspend fun exportJson(): String = db.withTransaction {
        val root = JSONObject().put("format", "GRADUS-JSON").put("schemaVersion", 1).put("exportedAt", Instant.now().toString())
        root.put("profile", db.profiles().get()?.toJson() ?: JSONObject())
        root.put("exercises", JSONArray().apply { db.exercises().getAll().forEach { put(it.toJson()) } })
        root.put("workouts", JSONArray().apply {
            db.workouts().getHistory().forEach { put(it.toJson()) }
            db.workouts().getActive()?.let { active -> db.workouts().getWithDetails(active.id)?.let { put(it.toJson()) } }
        })
        root.put("favorites", JSONArray().apply { db.favorites().getAll().forEach { put(JSONObject().put("exerciseId", it.exerciseId).put("createdAt", it.createdAt)) } })
        root.put("templates", JSONArray().apply { db.templates().getAllWithExercises().forEach { put(it.toJson()) } })
        root.put("xpTransactions", JSONArray().apply { db.xp().getAll().forEach { put(JSONObject().put("id", it.id).put("workoutId", it.workoutId).put("amount", it.amount).put("reason", it.reason).put("createdAt", it.createdAt)) } })
        root.put("achievements", JSONArray().apply { db.achievements().getAll().forEach { put(JSONObject().put("id", it.id).put("unlockedAt", it.unlockedAt)) } })
        root.toString(2)
    }

    /** Validation happens before the transaction; a failed restore leaves all existing rows intact. */
    suspend fun restoreJson(json: String) {
        val backup = TrainingBackupParser.parse(json)
        db.withTransaction {
            // Parent deletion cascades to sets, XP, template parts and favorites.
            db.workouts().clear()
            db.templates().clear()
            db.exercises().clear()
            db.achievements().clear()
            db.exercises().insertAll(backup.exercises)
            // Keep the current built-in library available when restoring an older catalog.
            db.exercises().insertAll(ExerciseCatalog.builtIns)
            backup.templates.forEach { db.templates().insert(it) }
            db.templates().insertParts(backup.templateExercises)
            backup.workouts.forEach { db.workouts().insert(it) }
            backup.workoutExercises.forEach { db.workoutExercises().insert(it) }
            backup.sets.forEach { db.workoutSets().insert(it) }
            backup.favorites.forEach { db.favorites().add(it) }
            backup.xpTransactions.forEach { db.xp().insert(it) }
            db.achievements().insertAll(backup.achievements)
            db.profiles().save(backup.profile)
        }
    }
}

private fun ExerciseEntity.toJson() = JSONObject().put("id", id).put("englishName", englishName).put("nameZh", nameZh).put("muscle", muscle).put("equipment", equipment).put("aliases", aliases).put("isCustom", isCustom)
private fun ProfileEntity.toJson() = JSONObject().put("displayName", displayName).put("goal", goal).put("weeklyTarget", weeklyTarget).put("bodyWeightKg", bodyWeightKg ?: JSONObject.NULL).put("units", units).put("darkTheme", darkTheme)
private fun WorkoutWithDetails.toJson() = JSONObject().put("id", workout.id).put("title", workout.title).put("status", workout.status).put("startedAt", workout.startedAt).put("completedAt", workout.completedAt ?: JSONObject.NULL).put("templateId", workout.templateId ?: JSONObject.NULL).put("timezoneId", workout.timezoneId).put("notes", workout.notes).put("exercises", JSONArray().apply {
    exerciseParts.sortedBy { it.part.position }.forEach { part -> put(JSONObject().put("id", part.part.id).put("exerciseId", part.part.exerciseId).put("position", part.part.position).put("restSeconds", part.part.restSeconds).put("exerciseName", part.exercise?.nameZh ?: JSONObject.NULL).put("sets", JSONArray().apply {
        part.sets.sortedBy { it.position }.forEach { set -> put(JSONObject().put("id", set.id).put("position", set.position).put("weightKg", set.weightKg).put("reps", set.reps).put("kind", set.kind).put("rpe", set.rpe ?: JSONObject.NULL).put("rir", set.rir ?: JSONObject.NULL).put("completedAt", set.completedAt ?: JSONObject.NULL)) }
    })) }
})
private fun WorkoutTemplateWithExercises.toJson() = JSONObject().put("id", template.id).put("name", template.name).put("createdAt", template.createdAt).put("updatedAt", template.updatedAt).put("exercises", JSONArray().apply {
    exercises.sortedBy { it.part.position }.forEach { part -> put(JSONObject().put("id", part.part.id).put("exerciseId", part.part.exerciseId).put("position", part.part.position).put("targetSets", part.part.targetSets).put("targetReps", part.part.targetReps).put("targetWeightKg", part.part.targetWeightKg).put("restSeconds", part.part.restSeconds)) }
})
