package com.gradus.app.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class WorkoutDeletionInstrumentedTest {
    private lateinit var db: GradusDatabase
    private lateinit var repository: WorkoutRepository

    @Before
    fun setUp() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, GradusDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = WorkoutRepository(db)
        repository.initialize()
    }

    @After
    fun tearDown() {
        if (::db.isInitialized) db.close()
    }

    @Test
    fun deletingCompletedWorkoutCascadesItsRecordsAndRecalculatesRemainingProgress() = runBlocking {
        val firstTime = LocalDate.of(2026, 12, 16).atTime(12, 0)
            .atZone(ZoneId.of("Asia/Shanghai")).toInstant().toEpochMilli()
        val retained = completeWorkout(firstTime, 10.0, 8)
        val removed = completeWorkout(firstTime + 3_600_000, 30.0, 10)
        assertEquals(60, db.xp().getAll().sumOf { it.amount })
        assertEquals(380.0, repository.progressSnapshot(firstTime + 3_600_000).totalVolumeKg, 0.001)
        val originalUnlocks = db.achievements().getAll().associate { it.id to it.unlockedAt }

        repository.deleteWorkout(removed.first)

        assertNull(db.workouts().get(removed.first))
        assertTrue(db.workoutExercises().forWorkout(removed.first).isEmpty())
        assertTrue(db.workoutSets().forPart(removed.second).isEmpty())
        assertEquals(listOf(retained.first), db.xp().getAll().map { it.workoutId })
        assertEquals(30, db.xp().getAll().single().amount)
        val progress = repository.progressSnapshot(firstTime + 3_600_000)
        assertEquals(listOf(retained.first), progress.completedWorkouts.map { it.workout.id })
        assertEquals(80.0, progress.totalVolumeKg, 0.001)
        assertEquals(1, progress.personalRecords.size)
        assertEquals(setOf("first-workout", "first-pr"), db.achievements().getAll().map { it.id }.toSet())
        assertEquals(originalUnlocks, db.achievements().getAll().associate { it.id to it.unlockedAt })

        repository.deleteWorkout(retained.first)

        assertTrue(db.workouts().getHistory().isEmpty())
        assertTrue(db.xp().getAll().isEmpty())
        assertTrue(db.achievements().getAll().isEmpty())
        val empty = repository.progressSnapshot(firstTime + 3_600_000)
        assertEquals(0.0, empty.totalVolumeKg, 0.001)
        assertTrue(empty.personalRecords.isEmpty())
        assertEquals(0, empty.bestStreak)
        assertTrue(empty.achievements.none { it.unlocked })
    }

    @Test
    fun historyDeletionRejectsActiveWorkout() = runBlocking {
        val id = repository.startFreeWorkout()
        val part = repository.addExerciseToActive("ex-7")

        val error = runCatching { repository.deleteWorkout(id) }.exceptionOrNull()

        assertTrue("Expected IllegalArgumentException, got $error", error is IllegalArgumentException)
        assertEquals(id, db.workouts().getActive()?.id)
        assertEquals(3, db.workoutSets().forPart(part).size)
    }

    private suspend fun completeWorkout(now: Long, weight: Double, reps: Int): Pair<String, String> {
        val id = repository.startFreeWorkout(now)
        val part = repository.addExerciseToActive("ex-7")
        val firstSet = db.workoutSets().forPart(part).first()
        repository.updateSet(firstSet.copy(weightKg = weight, reps = reps, completedAt = now))
        repository.completeWorkout(id, now = now)
        return id to part
    }
}
