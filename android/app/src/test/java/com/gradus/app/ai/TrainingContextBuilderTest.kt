package com.gradus.app.ai

import com.gradus.app.data.ExerciseEntity
import com.gradus.app.data.WorkoutEntity
import com.gradus.app.data.WorkoutExerciseEntity
import com.gradus.app.data.WorkoutExerciseWithDetails
import com.gradus.app.data.WorkoutSetEntity
import com.gradus.app.data.WorkoutWithDetails
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class TrainingContextBuilderTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 12, 16)
    private val now = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun weeklyReportComparesAdjacentPeriodsAndOnlyIncludesCompletedValidSets() {
        val history = listOf(
            workout("current", today.minusDays(2), sets = listOf(set("valid", 60.0, 8, "working", 8.0, 2, true), set("warmup", 20.0, 5, "warmup", null, null, true), set("incomplete", 100.0, 1, "working", null, null, false))),
            workout("comparison", today.minusDays(8), sets = listOf(set("old", 55.0, 8, "working", null, null, true))),
            workout("too-old", today.minusDays(15), sets = listOf(set("old2", 50.0, 8, "working", null, null, true))),
        )

        val json = TrainingContextBuilder.build(history, CoachTask.WEEKLY_REPORT, now, zone)
        val current = json.getJSONObject("currentPeriod")
        val comparison = json.getJSONObject("comparisonPeriod")
        assertEquals(1, current.getInt("workoutCount"))
        assertEquals(1, comparison.getInt("workoutCount"))
        val exercise = current.getJSONArray("workouts").getJSONObject(0).getJSONArray("exercises").getJSONObject(0)
        assertEquals(1, exercise.getInt("workingSetCount"))
        assertEquals(2, exercise.getInt("validSetCount"))
        assertEquals(580.0, exercise.getDouble("volumeKg"), 0.001)
        assertEquals(8.0, exercise.getJSONObject("bestSet").getDouble("rpe"), 0.001)
    }

    @Test
    fun anomalyScanUsesThirtyDayWindowAgainstSixtyDayBaseline() {
        val history = listOf(
            workout("recent", today.minusDays(4)),
            workout("baseline", today.minusDays(40)),
            workout("outside", today.minusDays(100)),
        )

        val json = TrainingContextBuilder.build(history, CoachTask.ANOMALY_SCAN, now, zone)
        assertEquals(1, json.getJSONObject("currentPeriod").getInt("workoutCount"))
        assertEquals(1, json.getJSONObject("comparisonPeriod").getInt("workoutCount"))
        assertEquals("近 30 天记录与之前 60 天参考数据", json.getString("scope"))
        assertTrue(json.getJSONArray("interpretationLimits").toString().contains("零重量"))
    }

    @Test
    fun postWorkoutReviewSelectsLatestAndOnlyComparesSharedExercises() {
        val history = listOf(
            workout("old-squat", today.minusDays(10), exerciseId = "squat"),
            workout("old-bench", today.minusDays(5), exerciseId = "bench"),
            workout("latest", today.minusDays(1), exerciseId = "squat"),
            workout("active", today, completed = false, exerciseId = "squat"),
        )

        val json = TrainingContextBuilder.build(history, CoachTask.POST_WORKOUT_REVIEW, now, zone)
        assertEquals("2026-12-15", json.getJSONObject("focusWorkout").getString("date"))
        val comparisons = json.getJSONArray("comparisonWorkouts")
        assertEquals(1, comparisons.length())
        assertEquals("2026-12-06", comparisons.getJSONObject(0).getString("date"))
        assertFalse(json.toString().contains("active"))
    }

    @Test
    fun analysisTimezoneControlsPeriodBoundaryAndEverySerializedDate() {
        val boundary = workout("boundary", today.minusDays(6)).let {
            it.copy(workout = it.workout.copy(
                timezoneId = "America/Los_Angeles",
                startedAt = Instant.parse("2026-12-09T15:30:00Z").toEpochMilli(),
                completedAt = Instant.parse("2026-12-09T16:30:00Z").toEpochMilli(),
            ))
        }
        val previous = workout("previous", today.minusDays(7)).let {
            it.copy(workout = it.workout.copy(timezoneId = "Pacific/Honolulu"))
        }

        val weekly = TrainingContextBuilder.build(listOf(boundary, previous), CoachTask.WEEKLY_REPORT, now, zone)
        assertEquals(zone.id, weekly.getString("timezone"))
        assertEquals(1, weekly.getJSONObject("currentPeriod").getInt("workoutCount"))
        assertEquals("2026-12-10", weekly.getJSONObject("currentPeriod").getJSONArray("workouts").getJSONObject(0).getString("date"))
        assertEquals(1, weekly.getJSONObject("comparisonPeriod").getInt("workoutCount"))

        val review = TrainingContextBuilder.build(listOf(boundary, previous), CoachTask.POST_WORKOUT_REVIEW, now, zone)
        assertEquals("2026-12-10", review.getJSONObject("focusWorkout").getString("date"))
        assertEquals(6, review.getInt("focusWorkoutDaysAgo"))
        assertEquals("2026-12-09", review.getJSONArray("comparisonWorkouts").getJSONObject(0).getString("date"))
    }

    @Test
    fun futureTimesAndNonCompletedStatusesCannotEnterAnalysisOrReview() {
        val current = workout("eligible", today, sets = listOf(
            set("past", 40.0, 8, "working", null, null, true).copy(completedAt = now - 1_000),
            set("future", 100.0, 10, "working", null, null, true).copy(completedAt = now + 1),
            set("invalid", -50.0, 8, "working", null, null, true),
        ))
        val future = workout("future-workout", today).let { it.copy(workout = it.workout.copy(completedAt = now + 1)) }
        val active = workout("active-with-timestamp", today).let { it.copy(workout = it.workout.copy(status = WorkoutEntity.STATUS_ACTIVE)) }
        val missingTimestamp = workout("missing-timestamp", today).let { it.copy(workout = it.workout.copy(completedAt = null)) }
        val history = listOf(current, future, active, missingTimestamp)

        val weekly = TrainingContextBuilder.build(history, CoachTask.WEEKLY_REPORT, now, zone).getJSONObject("currentPeriod")
        assertEquals(1, weekly.getInt("workoutCount"))
        assertEquals(1, weekly.getInt("validSetCount"))
        assertEquals(320.0, weekly.getDouble("volumeKg"), 0.001)
        val review = TrainingContextBuilder.build(history, CoachTask.POST_WORKOUT_REVIEW, now, zone)
        assertEquals(320.0, review.getJSONObject("focusWorkout").getDouble("volumeKg"), 0.001)
        assertEquals(0, review.getJSONArray("comparisonWorkouts").length())
    }

    @Test
    fun reviewRequiresEarlierTimestampsAndFiltersSharedExercisesBeforeLimiting() {
        val focus = workout("focus", today, exerciseId = "squat")
        val tied = workout("tied", today, exerciseId = "squat")
        val prior = workout("prior", today.minusDays(1), exerciseId = "squat").let { prior ->
            val shared = prior.exerciseParts.single()
            prior.copy(exerciseParts = (0 until 16).map { index ->
                shared.copy(part = shared.part.copy(id = "other-$index", exerciseId = "other-$index", position = index))
            } + shared.copy(part = shared.part.copy(position = 16)))
        }

        val review = TrainingContextBuilder.build(listOf(focus, tied, prior), CoachTask.POST_WORKOUT_REVIEW, now, zone)
        val comparison = review.getJSONArray("comparisonWorkouts")
        assertEquals(1, comparison.length())
        assertEquals("2026-12-15", comparison.getJSONObject(0).getString("date"))
        assertEquals(1, comparison.getJSONObject(0).getInt("exerciseCount"))
        assertEquals("深蹲", comparison.getJSONObject(0).getJSONArray("exercises").getJSONObject(0).getString("name"))
    }

    @Test
    fun reviewReportsAllComparableSessionsEvenWhenOnlyFourDetailsAreIncluded() {
        val history = (0..6).map { workout("squat-$it", today.minusDays(it.toLong()), exerciseId = "squat") }
        val review = TrainingContextBuilder.build(history, CoachTask.POST_WORKOUT_REVIEW, now, zone)
        val summary = review.getJSONObject("comparisonSummary")
        assertEquals(6, summary.getInt("workoutCount"))
        assertEquals(4, summary.getInt("includedWorkoutCount"))
        assertEquals(2, summary.getInt("omittedWorkoutCount"))
        assertEquals(6, summary.getInt("validSetCount"))
        assertEquals(2, summary.getInt("omittedSetCount"))
        assertEquals(1_920.0, summary.getDouble("volumeKg"), 0.001)
        assertTrue(summary.getBoolean("truncated"))
        assertEquals(4, review.getJSONArray("comparisonWorkouts").length())
    }

    @Test
    fun truncatedPeriodKeepsCompleteTotalsAndReportsOmissionsAtEveryLevel() {
        val history = (0 until 17).map { day ->
            workout("day-$day", today.minusDays(day.toLong())).let { workout ->
                val detail = workout.exerciseParts.single()
                workout.copy(exerciseParts = (0 until 17).map { exercise ->
                    detail.copy(part = detail.part.copy(id = "part-$day-$exercise", position = exercise),
                        sets = (0 until 21).map { index ->
                            set("set-$day-$exercise-$index", 10.0, 2,
                                if (index == 0) "warmup" else if (index == 1) "failure" else "working", null, null, true)
                                .copy(position = index)
                        })
                })
            }
        }

        val period = TrainingContextBuilder.build(history, CoachTask.MONTHLY_REPORT, now, zone).getJSONObject("currentPeriod")
        assertEquals(17, period.getInt("workoutCount"))
        assertEquals(16, period.getInt("includedWorkoutCount"))
        assertEquals(1, period.getInt("omittedWorkoutCount"))
        assertEquals(289, period.getInt("exerciseCount"))
        assertEquals(33, period.getInt("omittedExerciseCount"))
        assertEquals(6_069, period.getInt("validSetCount"))
        assertEquals(5_780, period.getInt("workingSetCount"))
        assertEquals(5_120, period.getInt("includedSetCount"))
        assertEquals(949, period.getInt("omittedSetCount"))
        assertEquals(121_380.0, period.getDouble("volumeKg"), 0.001)
        assertTrue(period.getBoolean("truncated"))
        val workout = period.getJSONArray("workouts").getJSONObject(0)
        assertEquals(17, workout.getInt("exerciseCount"))
        assertEquals(1, workout.getInt("omittedExerciseCount"))
        assertEquals(357, workout.getInt("validSetCount"))
        assertEquals(37, workout.getInt("omittedSetCount"))
        val exercise = workout.getJSONArray("exercises").getJSONObject(0)
        assertEquals(21, exercise.getInt("validSetCount"))
        assertEquals(20, exercise.getInt("workingSetCount"))
        assertEquals(20, exercise.getInt("includedSetCount"))
        assertEquals(1, exercise.getInt("omittedSetCount"))
        assertEquals(420.0, exercise.getDouble("volumeKg"), 0.001)
        assertEquals(20, exercise.getJSONArray("sets").length())
    }

    private fun workout(
        id: String,
        date: LocalDate,
        sets: List<WorkoutSetEntity> = listOf(set("set-$id", 40.0, 8, "working", null, null, true)),
        completed: Boolean = true,
        exerciseId: String = "bench",
    ): WorkoutWithDetails {
        val startedAt = date.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val completedAt = if (completed) startedAt + 3_600_000 else null
        val workout = WorkoutEntity(id, "Workout", status = if (completed) WorkoutEntity.STATUS_COMPLETED else WorkoutEntity.STATUS_ACTIVE,
            startedAt = startedAt, completedAt = completedAt, timezoneId = zone.id)
        val part = WorkoutExerciseEntity("part-$id", id, exerciseId, 0)
        val exercise = ExerciseEntity(exerciseId, "Exercise", if (exerciseId == "squat") "深蹲" else "卧推", "胸部", "杠铃")
        val details = WorkoutExerciseWithDetails(part, sets.map { it.copy(workoutExerciseId = part.id) }, exercise)
        return WorkoutWithDetails(workout, listOf(details))
    }

    private fun set(id: String, weight: Double, reps: Int, kind: String, rpe: Double?, rir: Int?, completed: Boolean) =
        WorkoutSetEntity(id, "part", 0, weight, reps, kind, rpe, rir, if (completed) 1L else null)
}
