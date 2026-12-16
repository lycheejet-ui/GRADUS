package com.gradus.app.domain

import com.gradus.app.data.ExerciseEntity
import com.gradus.app.data.WorkoutEntity
import com.gradus.app.data.WorkoutExerciseEntity
import com.gradus.app.data.WorkoutExerciseWithDetails
import com.gradus.app.data.WorkoutSetEntity
import com.gradus.app.data.WorkoutWithDetails
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class TrainingInsightsTest {
    private val zone = ZoneId.of("UTC")
    private val bench = ExerciseEntity("bench", "Bench Press", "卧推", "胸部", "杠铃")
    private val asOf = LocalDate.of(2026, 12, 16) // Wednesday, partial week comparison

    @Test fun comparesSameWeekdayWindowAndCountsOnlyCompletedValidSets() {
        val history = listOf(
            workout("prior", LocalDate.of(2026, 12, 8), listOf(part("prior", 0, listOf(set("p1", "prior-0", 60.0, 5, "working", LocalDate.of(2026, 12, 8))), bench))),
            workout("current", LocalDate.of(2026, 12, 15), listOf(part("current", 0, listOf(
                set("c1", "current-0", 70.0, 5, "working", LocalDate.of(2026, 12, 15)),
                set("c2", "current-0", 20.0, 5, "warmup", LocalDate.of(2026, 12, 15)),
                set("bad", "current-0", 500.0, 0, "working", LocalDate.of(2026, 12, 15)),
            ), bench))),
            workout("active", LocalDate.of(2026, 12, 16), emptyList(), status = "active"),
        )

        val report = TrainingInsightsAnalyzer.analyze(history, asOf, zone, lookbackWeeks = 3)

        assertEquals(1, report.currentWeek.sessions)
        assertEquals(2, report.currentWeek.validSets)
        assertEquals(1, report.currentWeek.workingSets)
        assertEquals(450.0, report.currentWeek.volumeKg, 0.001)
        assertEquals(1, report.comparablePreviousPeriod.sessions)
        assertEquals(300.0, report.comparablePreviousPeriod.volumeKg, 0.001)
        assertEquals(50.0, report.volumeChangePercent!!, 0.001)
        assertEquals(LocalDate.of(2026, 11, 30), report.recentWeeks.first().startDate)
        assertEquals(1, report.exerciseTrends.size)
        assertEquals(70.0, report.exerciseTrends.single().previousTopEstimated1RmKg, 0.001)
        assertEquals(81.6, report.exerciseTrends.single().currentTopEstimated1RmKg, 0.001)
    }

    @Test fun flagsOnlyWellSupportedLoadOutlierAndExactDuplicateBlockAsReviewHints() {
        val olderDates = listOf(asOf.minusDays(60), asOf.minusDays(50), asOf.minusDays(40))
        val older = olderDates.mapIndexed { index, date ->
            val id = "old" + index
            workout(id, date, listOf(part(id, 0, listOf(set("s" + index, id + "-0", 50.0 + index * 5, 5, "working", date)), bench)))
        }
        val recentDate = asOf.minusDays(2)
        val recent = workout("recent", recentDate, listOf(
            part("recent", 0, listOf(set("heavy", "recent-0", 160.0, 5, "working", recentDate)), bench),
            part("recent", 1, listOf(set("repeat", "recent-1", 160.0, 5, "working", recentDate)), bench),
        ))

        val anomalies = TrainingInsightsAnalyzer.analyze(older + recent, asOf, zone).anomalies

        assertEquals(2, anomalies.size)
        assertTrue(anomalies.any { it.type == TrainingAnomalyType.POSSIBLE_LOAD_ENTRY_ERROR })
        assertTrue(anomalies.any { it.type == TrainingAnomalyType.POSSIBLE_DUPLICATE_EXERCISE_BLOCK })
        assertTrue(anomalies.all { it.workoutId == "recent" })
    }

    @Test fun doesNotCallLoadAnomalyWithFewerThanThreeHistoricalSessions() {
        val dates = listOf(asOf.minusDays(50), asOf.minusDays(40))
        val older = dates.mapIndexed { index, date ->
            val id = "old" + index
            workout(id, date, listOf(part(id, 0, listOf(set("s" + index, id + "-0", 50.0, 5, "working", date)), bench)))
        }
        val recentDate = asOf.minusDays(1)
        val recent = workout("recent", recentDate, listOf(part("recent", 0, listOf(set("heavy", "recent-0", 180.0, 5, "working", recentDate)), bench)))

        val anomalies = TrainingInsightsAnalyzer.analyze(older + recent, asOf, zone).anomalies

        assertFalse(anomalies.any { it.type == TrainingAnomalyType.POSSIBLE_LOAD_ENTRY_ERROR })
    }

    @Test fun recentPrecedingSessionsSupportOutlierDetectionRegardlessOfInputOrder() {
        val records = listOf(12L, 8L, 4L, 1L).mapIndexed { index, daysAgo ->
            val date = asOf.minusDays(daysAgo)
            val id = "recent-" + index
            val weight = if (index == 3) 160.0 else 50.0
            workout(id, date, listOf(part(id, 0, listOf(set(id, id + "-0", weight, 5, "working", date)), bench)))
        }

        val anomalies = TrainingInsightsAnalyzer.analyze(records.reversed(), asOf, zone).anomalies

        assertEquals(1, anomalies.size)
        assertEquals("recent-3", anomalies.single().workoutId)
        assertEquals(TrainingAnomalyType.POSSIBLE_LOAD_ENTRY_ERROR, anomalies.single().type)
    }

    @Test fun earlierSessionsOnTheSameDaySupportChronologicalBaseline() {
        val records = (0..3).map { index ->
            val id = "same-day-" + index
            val weight = if (index == 3) 160.0 else 50.0
            val record = workout(id, asOf, listOf(part(id, 0, listOf(set(id, id + "-0", weight, 5, "working", asOf)), bench)))
            record.copy(workout = record.workout.copy(completedAt = record.workout.completedAt!! + index * 3_600_000L))
        }

        val anomalies = TrainingInsightsAnalyzer.analyze(records.reversed(), asOf, zone).anomalies

        assertEquals(1, anomalies.size)
        assertEquals("same-day-3", anomalies.single().workoutId)
    }

    @Test fun futureSessionsCannotSupplyAnEarlierOutlierBaseline() {
        val future = listOf(1L, 2L, 3L).mapIndexed { index, daysAhead ->
            val date = asOf.plusDays(daysAhead)
            val id = "future-" + index
            workout(id, date, listOf(part(id, 0, listOf(set(id, id + "-0", 50.0, 5, "working", date)), bench)))
        }
        val heavy = workout("heavy", asOf, listOf(part("heavy", 0, listOf(set("heavy", "heavy-0", 160.0, 5, "working", asOf)), bench)))

        assertTrue(TrainingInsightsAnalyzer.analyze(future + heavy, asOf, zone).anomalies.isEmpty())
    }

    @Test fun duplicateHintKeepsExactWeightsAndSetOrder() {
        val first = part("exact", 0, listOf(
            set("a", "exact-0", 50.01, 5, "working", asOf).copy(position = 1),
            set("b", "exact-0", 60.0, 5, "working", asOf).copy(position = 2),
        ), bench)
        val rounded = part("exact", 1, listOf(
            set("c", "exact-1", 50.02, 5, "working", asOf).copy(position = 1),
            set("d", "exact-1", 60.0, 5, "working", asOf).copy(position = 2),
        ), bench)
        val reordered = part("exact", 2, listOf(
            set("e", "exact-2", 60.0, 5, "working", asOf).copy(position = 1),
            set("f", "exact-2", 50.01, 5, "working", asOf).copy(position = 2),
        ), bench)

        val history = listOf(workout("exact", asOf, listOf(first, rounded, reordered)))

        assertTrue(TrainingInsightsAnalyzer.analyze(history, asOf, zone).anomalies.isEmpty())
    }

    @Test fun emptyHistoryProducesUsefulReportWithoutInventedComparisons() {
        val report = TrainingInsightsAnalyzer.analyze(emptyList(), asOf, zone)

        assertEquals(0, report.currentWeek.sessions)
        assertEquals(0.0, report.currentWeek.volumeKg, 0.001)
        assertNull(report.volumeChangePercent)
        assertTrue(report.exerciseTrends.isEmpty())
        assertTrue(report.anomalies.isEmpty())
        assertTrue(report.narrative.first().contains("0 次训练"))
    }

    private fun workout(id: String, date: LocalDate, parts: List<WorkoutExerciseWithDetails>, status: String = "completed"): WorkoutWithDetails {
        val completedAt = date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val row = WorkoutEntity(id, "训练", status, completedAt - 3_600_000, if (status == "completed") completedAt else null, timezoneId = zone.id)
        return WorkoutWithDetails(row, parts)
    }

    private fun part(workoutId: String, position: Int, sets: List<WorkoutSetEntity>, exercise: ExerciseEntity) =
        WorkoutExerciseWithDetails(WorkoutExerciseEntity("$workoutId-$position", workoutId, exercise.id, position), sets, exercise)

    private fun set(id: String, partId: String, weight: Double, reps: Int, kind: String, date: LocalDate): WorkoutSetEntity {
        val at = date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        return WorkoutSetEntity(id, partId, 1, weight, reps, kind = kind, completedAt = at)
    }
}
