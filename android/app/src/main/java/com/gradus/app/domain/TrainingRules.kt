package com.gradus.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.floor
import kotlin.math.sqrt

data class SetInput(val weightKg: Double, val reps: Int, val completed: Boolean)
data class StreakSummary(val current: Int, val best: Int, val lastTrainingDate: LocalDate?)
data class ExperienceLevel(val level: Int, val progress: Double, val currentLevelXp: Int, val nextLevelXp: Int)

fun isValidSet(weightKg: Double, reps: Int): Boolean = weightKg.isFinite() && weightKg >= 0.0 && reps > 0

fun completedSetCount(sets: Iterable<SetInput>): Int = sets.count { it.completed && isValidSet(it.weightKg, it.reps) }

fun trainingVolume(sets: Iterable<SetInput>): Double = sets
    .filter { it.completed && isValidSet(it.weightKg, it.reps) }
    .sumOf { it.weightKg * it.reps }

fun estimatedOneRepMax(weightKg: Double, reps: Int): Double {
    if (weightKg <= 0.0 || reps <= 0 || !weightKg.isFinite()) return 0.0
    return (weightKg * (1.0 + reps / 30.0) * 10).toLong() / 10.0
}

/** One completed workout earns up to 30 XP, with a 60 daily and 300 Monday–Sunday cap. */
fun workoutXpReward(existing: List<Pair<Long, Int>>, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Int {
    val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
    val dayStart = now.toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
    val weekStart = now.toLocalDate().minusDays((now.dayOfWeek.value - 1).toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
    val daily = existing.filter { it.first in dayStart..nowMillis }.sumOf { it.second.coerceAtLeast(0) }
    val weekly = existing.filter { it.first in weekStart..nowMillis }.sumOf { it.second.coerceAtLeast(0) }
    return minOf(30, (60 - daily).coerceAtLeast(0), (300 - weekly).coerceAtLeast(0))
}

/** A training run continues across gaps of up to two full rest days. */
fun streakSummary(trainingDates: Collection<LocalDate>, today: LocalDate): StreakSummary {
    val dates = trainingDates.distinct().sorted()
    if (dates.isEmpty()) return StreakSummary(0, 0, null)
    var run = 1
    var best = 1
    for (index in 1 until dates.size) {
        run = if (ChronoUnit.DAYS.between(dates[index - 1], dates[index]) <= 3) run + 1 else 1
        best = maxOf(best, run)
    }
    val last = dates.last()
    val current = if (ChronoUnit.DAYS.between(last, today) in 0..2) run else 0
    return StreakSummary(current, best, last)
}

fun localDate(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
    Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()

fun experienceLevel(totalXp: Int): ExperienceLevel {
    val xp = totalXp.coerceAtLeast(0)
    val level = floor(sqrt(xp / 100.0)).toInt() + 1
    val floorXp = (level - 1) * (level - 1) * 100
    val nextXp = level * level * 100
    return ExperienceLevel(level, ((xp - floorXp).toDouble() / (nextXp - floorXp)).coerceIn(0.0, 1.0), xp - floorXp, nextXp - floorXp)
}

data class AchievementProgress(val id: String, val title: String, val detail: String, val progress: Int, val target: Int) {
    val unlocked: Boolean get() = progress >= target
}

fun achievementProgress(workoutCount: Int, personalRecordCount: Int, totalVolumeKg: Double, longestStreak: Int, validSets: Int) = listOf(
    AchievementProgress("first-workout", "第一步", "完成第一次训练", workoutCount.coerceAtMost(1), 1),
    AchievementProgress("ten-sessions", "稳定前行", "完成 10 次训练", workoutCount.coerceAtMost(10), 10),
    AchievementProgress("first-pr", "突破基线", "建立一个动作个人最佳", personalRecordCount.coerceAtMost(1), 1),
    AchievementProgress("ten-tonnes", "积累成势", "累计训练容量达到 10,000 kg", totalVolumeKg.toInt().coerceAtMost(10_000), 10_000),
    AchievementProgress("seven-streak", "持续投入", "连续训练记录达到 7 次", longestStreak.coerceAtMost(7), 7),
    AchievementProgress("hundred-sets", "百组积累", "完成 100 个有效训练组", validSets.coerceAtMost(100), 100),
)
