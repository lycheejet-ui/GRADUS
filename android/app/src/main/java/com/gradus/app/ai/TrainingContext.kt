package com.gradus.app.ai

import com.gradus.app.data.WorkoutEntity
import com.gradus.app.data.WorkoutExerciseWithDetails
import com.gradus.app.data.WorkoutSetEntity
import com.gradus.app.data.WorkoutWithDetails
import com.gradus.app.domain.isValidSet
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Builds a bounded, reviewable training-data payload for explicit AI requests. */
internal object TrainingContextBuilder {
    private const val MAX_WORKOUTS_PER_PERIOD = 16
    private const val MAX_EXERCISES_PER_WORKOUT = 16
    private const val MAX_SETS_PER_EXERCISE = 20

    private data class ExerciseData(val detail: WorkoutExerciseWithDetails, val sets: List<WorkoutSetEntity>)
    private data class WorkoutData(val detail: WorkoutWithDetails, val completedAt: Long, val exercises: List<ExerciseData>)

    fun build(
        history: List<WorkoutWithDetails>,
        task: CoachTask,
        nowMillis: Long = System.currentTimeMillis(),
        defaultZone: ZoneId = ZoneId.systemDefault(),
    ): JSONObject {
        val completed = history.mapNotNull { item ->
            val end = item.workout.completedAt ?: return@mapNotNull null
            if (item.workout.status != WorkoutEntity.STATUS_COMPLETED || end > nowMillis) return@mapNotNull null
            val exercises = item.exerciseParts.sortedBy { it.part.position }.mapNotNull { part ->
                val sets = part.sets.filter { set ->
                    set.completedAt?.let { it <= nowMillis } == true && isValidSet(set.weightKg, set.reps)
                }.sortedBy { it.position }
                if (sets.isEmpty()) null else ExerciseData(part, sets)
            }
            WorkoutData(item, end, exercises)
        }
        val zone = defaultZone
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val result = JSONObject().put("task", task.name).put("timezone", zone.id)
        when (task) {
            CoachTask.POST_WORKOUT_REVIEW -> {
                val latest = completed.maxByOrNull { it.completedAt }
                result.put("scope", "最近一次已完成训练及最近 56 天内最多 4 次可比较训练")
                    .put("focusWorkout", latest?.let { workoutJson(it, zone) } ?: JSONObject.NULL)
                latest?.let { result.put("focusWorkoutDaysAgo", today.toEpochDay() - workoutDate(it, zone).toEpochDay()) }
                val ids = latest?.exercises?.map { it.detail.part.exerciseId }?.toSet().orEmpty()
                val comparisons = completed.asSequence()
                    .filter { it.detail.workout.id != latest?.detail?.workout?.id }
                    .filter { latest != null && it.completedAt < latest.completedAt }
                    .filter { workoutDate(it, zone) >= today.minusDays(56) }
                    .map { workout -> workout.copy(exercises = workout.exercises.filter { it.detail.part.exerciseId in ids }) }
                    .filter { it.exercises.isNotEmpty() }
                    .sortedBy { it.completedAt }.toList()
                val kept = comparisons.takeLast(4)
                result.put("comparisonSummary", collectionSummary(comparisons, kept))
                    .put("comparisonWorkouts", JSONArray().apply { kept.forEach { put(workoutJson(it, zone)) } })
            }
            CoachTask.WEEKLY_REPORT -> putPeriods(result, completed, today, 7, zone, "近 7 天训练与之前 7 天对比")
            CoachTask.MONTHLY_REPORT -> putPeriods(result, completed, today, 30, zone, "近 30 天训练与之前 30 天对比")
            CoachTask.TREND_ANALYSIS -> putPeriods(result, completed, today, 28, zone, "近 28 天与之前 28 天的趋势")
            CoachTask.ANOMALY_SCAN -> putPeriods(result, completed, today, 30, zone, "近 30 天记录与之前 60 天参考数据", baselineDays = 60)
            CoachTask.CHAT, CoachTask.PLAN_GENERATION -> putPeriods(result, completed, today, 30, zone, "近 30 天训练记录")
        }
        result.put("interpretationLimits", JSONArray(listOf(
            "只包含状态为已完成且完成时间不晚于本次分析的训练，以及已完成有效组和记录中已有的 RPE/RIR。",
            "所有日期及区间统一按 timezone 计算。",
            "各层级的 workoutCount、exerciseCount、validSetCount、workingSetCount、volumeKg 为该范围的完整统计，详情可能截断，请查看 included 和 omitted 计数。",
            "workingSetCount 包含全部非热身有效组，volumeKg 包含热身组在内的全部有效组。",
            "没有计划日程数据，不能推断漏练或计划完成率。",
            "候选异常只供用户核对，不得自动修改记录。",
            "零重量可能是自重动作，不应单独判定为错误。",
        )))
        return result
    }

    private fun putPeriods(
        out: JSONObject,
        completed: List<WorkoutData>,
        today: LocalDate,
        currentDays: Long,
        zone: ZoneId,
        scope: String,
        baselineDays: Long = currentDays,
    ) {
        val currentStart = today.minusDays(currentDays - 1)
        val previousEnd = currentStart.minusDays(1)
        val previousStart = previousEnd.minusDays(baselineDays - 1)
        out.put("scope", scope)
            .put("currentPeriod", periodJson(completed.filter { workoutDate(it, zone) in currentStart..today }, currentStart, today, zone))
            .put("comparisonPeriod", periodJson(completed.filter { workoutDate(it, zone) in previousStart..previousEnd }, previousStart, previousEnd, zone))
    }

    private fun periodJson(workouts: List<WorkoutData>, from: LocalDate, to: LocalDate, zone: ZoneId): JSONObject {
        val sorted = workouts.sortedBy { it.completedAt }
        val kept = sorted.takeLast(MAX_WORKOUTS_PER_PERIOD)
        return collectionSummary(sorted, kept).put("from", from.toString()).put("through", to.toString())
            .put("workouts", JSONArray().apply { kept.forEach { put(workoutJson(it, zone)) } })
    }

    /** Totals describe all eligible records. Omitted counts include all detail limits below this level. */
    private fun collectionSummary(all: List<WorkoutData>, kept: List<WorkoutData>): JSONObject {
        val exercises = all.flatMap { it.exercises }
        val includedExercises = kept.flatMap { it.exercises.take(MAX_EXERCISES_PER_WORKOUT) }
        val validSetCount = exercises.sumOf { it.sets.size }
        val includedSetCount = includedExercises.sumOf { it.sets.take(MAX_SETS_PER_EXERCISE).size }
        return totals(exercises)
            .put("workoutCount", all.size).put("includedWorkoutCount", kept.size).put("omittedWorkoutCount", all.size - kept.size)
            .put("exerciseCount", exercises.size).put("includedExerciseCount", includedExercises.size).put("omittedExerciseCount", exercises.size - includedExercises.size)
            .put("includedSetCount", includedSetCount).put("omittedSetCount", validSetCount - includedSetCount)
            .put("truncated", all.size > kept.size || exercises.size > includedExercises.size || validSetCount > includedSetCount)
    }

    private fun totals(exercises: List<ExerciseData>): JSONObject {
        val sets = exercises.flatMap { it.sets }
        return JSONObject().put("validSetCount", sets.size)
            .put("workingSetCount", sets.count { it.kind != "warmup" })
            .put("volumeKg", sets.sumOf { it.weightKg * it.reps })
    }

    private fun workoutJson(item: WorkoutData, zone: ZoneId): JSONObject {
        val included = item.exercises.take(MAX_EXERCISES_PER_WORKOUT)
        val includedSetCount = included.sumOf { it.sets.take(MAX_SETS_PER_EXERCISE).size }
        val validSetCount = item.exercises.sumOf { it.sets.size }
        return totals(item.exercises)
            .put("date", workoutDate(item, zone).toString())
            .put("durationMinutes", ((item.completedAt - item.detail.workout.startedAt).coerceAtLeast(0L) / 60_000L).toInt())
            .put("exerciseCount", item.exercises.size).put("includedExerciseCount", included.size).put("omittedExerciseCount", item.exercises.size - included.size)
            .put("includedSetCount", includedSetCount).put("omittedSetCount", validSetCount - includedSetCount)
            .put("truncated", item.exercises.size > included.size || validSetCount > includedSetCount)
            .put("exercises", JSONArray().apply {
                included.forEach { part ->
                    val sets = part.sets
                    val includedSets = sets.take(MAX_SETS_PER_EXERCISE)
                    put(totals(listOf(part)).put("name", part.detail.exercise?.nameZh ?: "未知动作")
                        .put("includedSetCount", includedSets.size).put("omittedSetCount", sets.size - includedSets.size)
                        .put("truncated", sets.size > includedSets.size)
                        .put("bestSet", sets.maxWithOrNull(compareBy<WorkoutSetEntity> { it.weightKg }.thenBy { it.reps })?.let { best ->
                            JSONObject().put("weightKg", best.weightKg).put("reps", best.reps).put("rpe", best.rpe ?: JSONObject.NULL).put("rir", best.rir ?: JSONObject.NULL)
                        } ?: JSONObject.NULL)
                        .put("sets", JSONArray().apply { includedSets.forEach { set ->
                            put(JSONObject().put("weightKg", set.weightKg).put("reps", set.reps).put("kind", set.kind)
                                .put("rpe", set.rpe ?: JSONObject.NULL).put("rir", set.rir ?: JSONObject.NULL))
                        } }))
                }
            })
    }

    private fun workoutDate(item: WorkoutData, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(item.completedAt).atZone(zone).toLocalDate()
}
