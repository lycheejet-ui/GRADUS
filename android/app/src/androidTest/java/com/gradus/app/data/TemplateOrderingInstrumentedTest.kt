package com.gradus.app.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class TemplateOrderingInstrumentedTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun newTemplateKeepsSelectionOrderWhenStartingWorkout() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, GradusDatabase::class.java).build()
        try {
            val repository = WorkoutRepository(db)
            repository.initialize()
            val selectionOrder = listOf("ex-7", "ex-2", "ex-1")
            val id = repository.createTemplate("按选择顺序", selectionOrder)
            val stored = repository.getTemplate(id)!!
            assertEquals(selectionOrder, stored.exercises.sortedBy { it.part.position }.map { it.part.exerciseId })
            assertEquals(listOf(0, 1, 2), stored.exercises.sortedBy { it.part.position }.map { it.part.position })

            val workoutId = repository.startTemplate(id)

            assertEquals(selectionOrder, db.workoutExercises().forWorkout(workoutId).map { it.exerciseId })
        } finally {
            db.close()
        }
    }

    @Test
    fun reorderedTemplateSurvivesReopenPreservesTargetsAndDoesNotChangeActiveWorkout() = runBlocking {
        val databaseName = "template-order-${UUID.randomUUID()}.db"
        var db = Room.databaseBuilder(context, GradusDatabase::class.java, databaseName).build()
        try {
            val repository = WorkoutRepository(db)
            repository.initialize()
            val id = repository.createTemplateWithExercises("自定义目标", listOf(
                TemplateExerciseDraft("ex-7", targetSets = 2, targetReps = 5, targetWeightKg = 42.5, restSeconds = 120),
                TemplateExerciseDraft("ex-2", targetSets = 4, targetReps = 12, targetWeightKg = 17.5, restSeconds = 75),
                TemplateExerciseDraft("ex-1", targetSets = 3, targetReps = 8, targetWeightKg = 60.0, restSeconds = 180),
            ))
            val original = repository.getTemplate(id)!!
            val initialOrder = original.exercises.sortedBy { it.part.position }.map { it.part }
            val activeId = repository.startTemplate(id)
            val requestedOrder = listOf(initialOrder[2].id, initialOrder[0].id, initialOrder[1].id)
            val updatedAt = original.template.updatedAt + 1_000

            repository.reorderTemplateExercises(id, requestedOrder, now = updatedAt)

            // Existing sessions are independent snapshots of the template at start time.
            assertEquals(initialOrder.map { it.exerciseId }, db.workoutExercises().forWorkout(activeId).map { it.exerciseId })
            db.close()
            db = Room.databaseBuilder(context, GradusDatabase::class.java, databaseName).build()
            val reopenedRepository = WorkoutRepository(db)
            val reordered = reopenedRepository.getTemplate(id)!!
            val savedParts = reordered.exercises.sortedBy { it.part.position }.map { it.part }
            assertEquals(requestedOrder, savedParts.map { it.id })
            assertEquals(listOf(0, 1, 2), savedParts.map { it.position })
            assertEquals(original.template.copy(updatedAt = updatedAt), reordered.template)
            val originalById = initialOrder.associateBy { it.id }
            savedParts.forEach { saved -> assertEquals(originalById.getValue(saved.id).copy(position = saved.position), saved) }

            reopenedRepository.abandonWorkout(activeId)
            val workoutId = reopenedRepository.startTemplate(id)
            val workoutParts = db.workoutExercises().forWorkout(workoutId)
            assertEquals(savedParts.map { it.exerciseId }, workoutParts.map { it.exerciseId })
            workoutParts.zip(savedParts).forEach { (part, target) ->
                assertEquals(target.restSeconds, part.restSeconds)
                val sets = db.workoutSets().forPart(part.id)
                assertEquals(target.targetSets, sets.size)
                assertTrue(sets.all { it.reps == target.targetReps && it.weightKg == target.targetWeightKg })
            }
        } finally {
            db.close()
            context.deleteDatabase(databaseName)
        }
    }

    @Test
    fun invalidOrFailedReorderingLeavesExistingTemplateAndGoalsIntact() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, GradusDatabase::class.java).build()
        try {
            val repository = WorkoutRepository(db)
            repository.initialize()
            val id = repository.createTemplateWithExercises("不能丢失目标", listOf(
                TemplateExerciseDraft("ex-7", targetSets = 2, targetReps = 6, targetWeightKg = 55.0, restSeconds = 160),
                TemplateExerciseDraft("ex-2", targetSets = 5, targetReps = 15, targetWeightKg = 20.0, restSeconds = 60),
            ))
            val original = repository.getTemplate(id)!!
            val orderedIds = original.exercises.sortedBy { it.part.position }.map { it.part.id }
            for (invalidIds in listOf(emptyList(), listOf(orderedIds[0]), listOf(orderedIds[0], orderedIds[0]), listOf(orderedIds[0], "stale-template-part"))) {
                val error = runCatching { repository.reorderTemplateExercises(id, invalidIds) }.exceptionOrNull()
                assertTrue("Expected rejected order, got $error", error is IllegalArgumentException)
                assertEquals(original, repository.getTemplate(id))
            }
            // No-op saves should neither rewrite the goals nor bump the template timestamp.
            repository.reorderTemplateExercises(id, orderedIds, now = original.template.updatedAt + 1_000)
            assertEquals(original, repository.getTemplate(id))

            db.openHelper.writableDatabase.execSQL(
                "CREATE TRIGGER fail_template_order BEFORE INSERT ON template_exercises BEGIN SELECT RAISE(ABORT, 'simulated reorder failure'); END",
            )
            val failure = runCatching { repository.reorderTemplateExercises(id, orderedIds.reversed()) }.exceptionOrNull()
            assertTrue("Expected simulated write failure", failure != null)
            assertEquals(original, repository.getTemplate(id))
            db.openHelper.writableDatabase.execSQL("DROP TRIGGER fail_template_order")

            repository.deleteTemplate(id)
            assertTrue(runCatching { repository.reorderTemplateExercises(id, orderedIds) }.isFailure)
        } finally {
            db.close()
        }
    }
}
