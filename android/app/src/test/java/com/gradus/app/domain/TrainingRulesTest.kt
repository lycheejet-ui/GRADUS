package com.gradus.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class TrainingRulesTest {
    @Test fun validatesWorkingAndBodyweightSets() {
        assertTrue(isValidSet(0.0, 8))
        assertTrue(isValidSet(100.0, 1))
        assertFalse(isValidSet(-1.0, 8))
        assertFalse(isValidSet(20.0, 0))
        assertFalse(isValidSet(Double.NaN, 5))
    }

    @Test fun volumeUsesOnlyCompletedValidSets() {
        val sets = listOf(SetInput(50.0, 10, true), SetInput(20.0, 8, false), SetInput(10.0, 0, true))
        assertEquals(500.0, trainingVolume(sets), 0.001)
        assertEquals(1, completedSetCount(sets))
    }

    @Test fun estimatesOneRepMaxAndIgnoresInvalidValues() {
        assertEquals(110.0, estimatedOneRepMax(100.0, 3), 0.001)
        assertEquals(0.0, estimatedOneRepMax(0.0, 8), 0.001)
    }

    @Test fun awardsThirtyXpWithinDailyAndWeeklyCaps() {
        val zone = ZoneId.of("Asia/Shanghai")
        val now = LocalDate.of(2026, 12, 15).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        assertEquals(30, workoutXpReward(emptyList(), now, zone))
        assertEquals(10, workoutXpReward(listOf((now - 3_600_000L) to 50), now, zone))
        assertEquals(0, workoutXpReward(listOf((now - 3_600_000L) to 60), now, zone))
        assertEquals(0, workoutXpReward(listOf((now - 3_600_000L) to 300), now, zone))
    }

    @Test fun streakAllowsTwoRestDaysAndExpiresAfterThat() {
        val today = LocalDate.of(2026, 12, 15)
        val dates = listOf(today.minusDays(6), today.minusDays(3), today)
        val result = streakSummary(dates, today)
        assertEquals(3, result.current)
        assertEquals(3, result.best)
        assertEquals(0, streakSummary(dates, today.plusDays(3)).current)
    }

    @Test fun levelProgressIsMonotonicAndStartsAtOne() {
        assertEquals(1, experienceLevel(0).level)
        assertEquals(2, experienceLevel(100).level)
        assertEquals(1.0 / 6.0, experienceLevel(150).progress, 0.001)
    }

    @Test fun achievementUsesIndependentTrainingSignals() {
        val achievements = achievementProgress(1, 0, 0.0, 2, 4)
        assertTrue(achievements.first { it.id == "first-workout" }.unlocked)
        assertFalse(achievements.first { it.id == "first-pr" }.unlocked)
        assertEquals(2, achievements.first { it.id == "seven-streak" }.progress)
    }
}
