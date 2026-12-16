package com.gradus.app.domain

import com.gradus.app.data.WorkoutWithDetails
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt

data class TrainingPeriodSummary(
    val startDate: LocalDate, val endDate: LocalDate, val sessions: Int,
    val validSets: Int, val workingSets: Int, val volumeKg: Double,
    val muscleVolumesKg: Map<String, Double>,
)

data class ExercisePerformanceTrend(
    val exerciseId: String, val exerciseName: String,
    val currentTopEstimated1RmKg: Double, val previousTopEstimated1RmKg: Double,
    val changeKg: Double, val changePercent: Double?,
    val currentWorkingSets: Int, val previousWorkingSets: Int,
)

enum class TrainingAnomalyType { POSSIBLE_LOAD_ENTRY_ERROR, POSSIBLE_DUPLICATE_EXERCISE_BLOCK }

data class TrainingAnomaly(
    val type: TrainingAnomalyType, val workoutId: String, val exerciseId: String?,
    val title: String, val evidence: String,
)

data class TrainingInsightsReport(
    val asOf: LocalDate, val currentWeek: TrainingPeriodSummary,
    /** Previous week's matching Monday-through-weekday interval. */
    val comparablePreviousPeriod: TrainingPeriodSummary,
    val recentWeeks: List<TrainingPeriodSummary>,
    val exerciseTrends: List<ExercisePerformanceTrend>,
    val anomalies: List<TrainingAnomaly>, val narrative: List<String>,
) {
    val volumeChangePercent: Double? get() = if (comparablePreviousPeriod.volumeKg <= 0.0) null else
        (((currentWeek.volumeKg - comparablePreviousPeriod.volumeKg) / comparablePreviousPeriod.volumeKg) * 1000).roundToInt() / 10.0
    val sessionChange: Int get() = currentWeek.sessions - comparablePreviousPeriod.sessions
}

/** Local, evidence-only analysis. It does not infer fatigue, injury, readiness, or missed sessions. */
object TrainingInsightsAnalyzer {
    fun analyze(history: List<WorkoutWithDetails>, asOf: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault(), lookbackWeeks: Int = 8): TrainingInsightsReport {
        val count = lookbackWeeks.coerceIn(1, 52)
        val monday = asOf.minusDays((asOf.dayOfWeek.value - 1).toLong())
        val current = summarize(history, monday, asOf, zone)
        val previous = summarize(history, monday.minusWeeks(1), asOf.minusWeeks(1), zone)
        val weeks = (0 until count).map { offset ->
            val start = monday.minusWeeks((count - 1 - offset).toLong())
            summarize(history, start, if (start == monday) asOf else start.plusDays(6), zone)
        }
        val trends = trends(history, monday, asOf, zone)
        val anomalies = anomalies(history, asOf, zone)
        return TrainingInsightsReport(asOf, current, previous, weeks, trends, anomalies, narrative(current, previous, trends, anomalies))
    }

    private data class Dated(val workout: WorkoutWithDetails, val date: LocalDate)
    private fun completed(history: List<WorkoutWithDetails>, zone: ZoneId): List<Dated> = history.mapNotNull { w ->
        val end = w.workout.completedAt ?: return@mapNotNull null
        if (w.workout.status != "completed") return@mapNotNull null
        Dated(w, localDate(end, zone))
    }

    private fun summarize(history: List<WorkoutWithDetails>, start: LocalDate, end: LocalDate, zone: ZoneId): TrainingPeriodSummary {
        val workouts = completed(history, zone).filter { it.date in start..end }
        var valid = 0
        var working = 0
        var volume = 0.0
        val muscles = linkedMapOf<String, Double>()
        for (dated in workouts) for (part in dated.workout.exerciseParts) {
            val muscle = part.exercise?.muscle?.takeIf(String::isNotBlank) ?: "未分类"
            for (set in part.sets) {
                if (set.completedAt == null || !isValidSet(set.weightKg, set.reps)) continue
                valid++
                if (set.kind != "warmup") working++
                val setVolume = set.weightKg * set.reps
                volume += setVolume
                muscles[muscle] = (muscles[muscle] ?: 0.0) + setVolume
            }
        }
        return TrainingPeriodSummary(start, end, workouts.size, valid, working, volume, muscles.toSortedMap())
    }

    private data class Performance(val best: Double, val sets: Int)
    private data class MutablePerformance(var best: Double = 0.0, var sets: Int = 0)
    private fun trends(history: List<WorkoutWithDetails>, start: LocalDate, end: LocalDate, zone: ZoneId): List<ExercisePerformanceTrend> {
        fun period(from: LocalDate, to: LocalDate): Map<String, Performance> {
            val loads = linkedMapOf<String, MutablePerformance>()
            for (dated in completed(history, zone).filter { it.date in from..to }) for (part in dated.workout.exerciseParts) {
                if (part.exercise == null) continue
                for (set in part.sets) {
                    if (set.completedAt == null || set.kind == "warmup" || !isValidSet(set.weightKg, set.reps)) continue
                    val performance = loads.getOrPut(part.part.exerciseId) { MutablePerformance() }
                    performance.sets++
                    val e1rm = estimatedOneRepMax(set.weightKg, set.reps)
                    if (e1rm > performance.best) performance.best = e1rm
                }
            }
            return loads.mapValues { (_, value) -> Performance(value.best, value.sets) }
        }
        val now = period(start, end)
        val before = period(start.minusWeeks(1), end.minusWeeks(1))
        val names = completed(history, zone).flatMap { it.workout.exerciseParts }.mapNotNull { part -> part.exercise?.let { part.part.exerciseId to it.nameZh } }.toMap()
        return (now.keys intersect before.keys).mapNotNull { id ->
            val a = now[id] ?: return@mapNotNull null
            val b = before[id] ?: return@mapNotNull null
            if (a.best <= 0 || b.best <= 0) return@mapNotNull null
            val change = round1(a.best - b.best)
            ExercisePerformanceTrend(id, names[id] ?: id, round1(a.best), round1(b.best), change, percentage(b.best, a.best), a.sets, b.sets)
        }.sortedWith(compareByDescending<ExercisePerformanceTrend> { abs(it.changeKg) }.thenBy { it.exerciseName })
    }

    private fun anomalies(history: List<WorkoutWithDetails>, asOf: LocalDate, zone: ZoneId): List<TrainingAnomaly> {
        val records = completed(history, zone).filter { it.date <= asOf }
            .sortedBy { it.workout.workout.completedAt }
        val cutoff = asOf.minusDays(30)
        val previousLoads = linkedMapOf<String, MutableList<Pair<String, Double>>>()
        val output = mutableListOf<TrainingAnomaly>()
        for (dated in records) {
            if (dated.date >= cutoff) {
                for (part in dated.workout.exerciseParts) {
                    val exercise = part.exercise ?: continue
                    val prior = previousLoads[part.part.exerciseId].orEmpty()
                    if (prior.map { it.first }.distinct().size >= 3) {
                        val baseline = median(prior.map { it.second })
                        for (set in part.sets) if (set.completedAt != null && set.kind != "warmup" && isValidSet(set.weightKg, set.reps) && set.weightKg > 0 && set.weightKg >= baseline * 2.5) {
                            output += TrainingAnomaly(TrainingAnomalyType.POSSIBLE_LOAD_ENTRY_ERROR, dated.workout.workout.id, part.part.exerciseId,
                                exercise.nameZh + "的重量明显高于历史记录", "本组 " + round1(set.weightKg) + " kg，此前至少 3 次训练的中位重量为 " + round1(baseline) + " kg。请核对记录或单位。")
                        }
                    }
                }
                val signatures = dated.workout.exerciseParts.mapNotNull { part ->
                    val exercise = part.exercise ?: return@mapNotNull null
                    val sets = part.sets.filter { it.completedAt != null && isValidSet(it.weightKg, it.reps) }
                        .sortedBy { it.position }
                        .map { it.kind + ":" + it.weightKg + ":" + it.reps }
                    if (sets.isEmpty()) null else Triple(part.part.exerciseId, exercise.nameZh, sets.joinToString("|"))
                }
                signatures.groupBy { it.first to it.third }.values.filter { it.size > 1 }.forEach { duplicates ->
                    val first = duplicates.first()
                    output += TrainingAnomaly(TrainingAnomalyType.POSSIBLE_DUPLICATE_EXERCISE_BLOCK, dated.workout.workout.id, first.first,
                        first.second + "存在可能重复的动作区块", "本次训练中该动作出现 " + duplicates.size + " 个组类型、重量、次数与顺序相同的动作区块。若是有意分段训练，可忽略此提示。")
                }
            }
            // Add this session only after checking it so a workout cannot supply its own baseline.
            // Recent preceding sessions also count, including earlier sessions on the same day.
            for (part in dated.workout.exerciseParts) for (set in part.sets) {
                if (set.completedAt != null && set.kind != "warmup" && isValidSet(set.weightKg, set.reps) && set.weightKg > 0) {
                    previousLoads.getOrPut(part.part.exerciseId) { mutableListOf() }.add(dated.workout.workout.id to set.weightKg)
                }
            }
        }
        return output.distinctBy { Triple(it.type, it.workoutId, it.exerciseId) }
    }

    private fun narrative(current: TrainingPeriodSummary, previous: TrainingPeriodSummary, trends: List<ExercisePerformanceTrend>, anomalies: List<TrainingAnomaly>): List<String> = buildList {
        add("本周至今完成 " + current.sessions + " 次训练、" + current.workingSets + " 个有效训练组，记录训练量 " + round1(current.volumeKg) + " kg。")
        val change = percentage(previous.volumeKg, current.volumeKg)
        if (change != null) add("与上周同一日期范围相比，训练量" + (if (change >= 0) "增加" else "减少") + " " + abs(change).roundToInt() + "%（上周 " + round1(previous.volumeKg) + " kg）。")
        else add("上周对应时段没有可比较的训练量数据。")
        current.muscleVolumesKg.maxByOrNull { it.value }?.let { add("本周记录训练量最高的肌群是 " + it.key + "（" + round1(it.value) + " kg）。") }
        trends.take(3).forEach { t -> add(t.exerciseName + "估算 1RM 从 " + t.previousTopEstimated1RmKg + " kg 变为 " + t.currentTopEstimated1RmKg + " kg，变化 " + (if (t.changeKg > 0) "+" else "") + t.changeKg + " kg。这是基于已记录组数和重量的估算。") }
        if (anomalies.isNotEmpty()) add("发现 " + anomalies.size + " 条需要核对的记录提示。它们可能是有意训练安排或录入差异，请查看原始训练。")
    }

    private fun percentage(before: Double, after: Double): Double? = if (before <= 0) null else round1((after - before) / before * 100)
    private fun round1(value: Double) = (value * 10).roundToInt() / 10.0
    private fun median(values: List<Double>): Double {
        val sorted = values.sorted()
        if (sorted.isEmpty()) return 0.0
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 0) (sorted[mid - 1] + sorted[mid]) / 2 else sorted[mid]
    }
}
