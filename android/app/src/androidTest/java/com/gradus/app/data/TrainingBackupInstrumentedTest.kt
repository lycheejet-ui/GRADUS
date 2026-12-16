package com.gradus.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class TrainingBackupInstrumentedTest {
    private lateinit var context: Context
    private lateinit var db: GradusDatabase
    private lateinit var repository: WorkoutRepository
    private val now = Instant.parse("2026-12-16T04:00:00Z").toEpochMilli()

    @Before
    fun setUp() = runBlocking {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, GradusDatabase::class.java).allowMainThreadQueries().build()
        repository = WorkoutRepository(db)
        repository.initialize()
    }

    @After
    fun tearDown() { db.close() }

    @Test
    fun roundTripReplacesRowsAndPreservesFavoritesTemplatesActiveWorkoutAndXp() = runBlocking {
        val source = seedBackup()
        val backup = TrainingBackupParser.parse(source)
        val originalProfile = db.profiles().get()
        val originalHistory = db.workouts().getHistory()
        val originalActive = db.workouts().getWithDetails(db.workouts().getActive()!!.id)
        val originalTemplates = db.templates().getAllWithExercises()
        val originalFavorites = db.favorites().getAll()
        val originalXp = db.xp().getAll()
        val originalAchievements = db.achievements().getAll().sortedBy { it.id }

        repository.abandonWorkout(originalActive!!.workout.id)
        originalHistory.forEach { repository.deleteWorkout(it.workout.id) }
        repository.deleteTemplate(originalTemplates.single().template.id)
        repository.toggleFavorite(originalFavorites.single().exerciseId)
        repository.addCustomExercise("should disappear", "背部", "哑铃")
        val obsolete = db.exercises().getAll().single { it.nameZh == "should disappear" }.id
        val obsoleteWorkout = repository.startFreeWorkout(now + 50_000)
        repository.saveProfile(ProfileEntity(displayName = "changed"))

        repository.restoreJson(source)

        assertEquals(originalProfile, db.profiles().get())
        assertEquals(originalHistory, db.workouts().getHistory())
        assertEquals(originalActive, db.workouts().getWithDetails(originalActive.workout.id))
        assertEquals(originalTemplates, db.templates().getAllWithExercises())
        assertEquals(originalFavorites, db.favorites().getAll())
        assertEquals(originalXp, db.xp().getAll())
        assertEquals(originalAchievements, db.achievements().getAll().sortedBy { it.id })
        assertNull(db.exercises().get(obsolete))
        assertNull(db.workouts().get(obsoleteWorkout))
        assertEquals(originalActive.workout.id, repository.activeWorkout.first()?.workout?.id)
        assertEquals(originalHistory, repository.history.first())
        assertEquals(backup.exercises.size, db.exercises().count())

        repository.restoreJson(source)
        assertEquals(originalXp, db.xp().getAll())
        assertEquals(0, repository.completeWorkout(originalHistory.single().workout.id, now = now + 60_000))
        val activeSet = db.workoutSets().forPart(originalActive.exerciseParts.single().part.id).first()
        repository.updateSet(activeSet.copy(reps = 10, completedAt = now + 60_000))
        assertEquals(30, repository.completeWorkout(originalActive.workout.id, now = now + 90_000))
        assertEquals(2, db.xp().getAll().size)
        assertNull(db.workouts().getActive())
    }

    @Test
    fun legacyV1WithoutFavoritesNullableFieldsOrTemplatePartIdsRestores() = runBlocking {
        val root = JSONObject(seedBackup())
        root.remove("favorites")
        val workouts = root.getJSONArray("workouts")
        for (index in 0 until workouts.length()) {
            val workout = workouts.getJSONObject(index)
            if (workout.isNull("completedAt")) workout.remove("completedAt")
            val sets = workout.getJSONArray("exercises").getJSONObject(0).getJSONArray("sets")
            for (setIndex in 0 until sets.length()) {
                val set = sets.getJSONObject(setIndex)
                listOf("rpe", "rir", "completedAt").forEach { if (set.isNull(it)) set.remove(it) }
            }
        }
        root.getJSONArray("templates").getJSONObject(0).getJSONArray("exercises").getJSONObject(0).remove("id")

        repository.restoreJson(root.toString())

        assertTrue(db.favorites().getAll().isEmpty())
        assertEquals(1, db.workouts().getHistory().size)
        assertEquals(1, db.templates().getAllWithExercises().single().exercises.size)
        assertNotNull(db.workouts().getActive())
        assertEquals(30, db.xp().getAll().sumOf { it.amount })
    }

    @Test
    fun invalidBackupsLeaveAllCurrentRowsUntouched() = runBlocking {
        val original = seedBackup()
        val malformed = JSONObject(original).put("schemaVersion", 2).toString()
        val missingReference = JSONObject(original).apply {
            getJSONArray("workouts").getJSONObject(0).getJSONArray("exercises").getJSONObject(0).put("exerciseId", "missing")
        }.toString()
        val duplicateFields = original.replaceFirst("{", "{\"private-duplicate\":1,\"private-duplicate\":2,")
        val invalidSyntax = original.replaceFirst("{", "{\"private-source-value\":,")
        for (source in listOf("not json", malformed, missingReference, duplicateFields, invalidSyntax)) {
            val error = runCatching { repository.restoreJson(source) }.exceptionOrNull()
            assertTrue(error is IllegalArgumentException)
            assertFalse(error!!.message.orEmpty().contains("private-source-value"))
            assertEquals(snapshotContent(original), snapshotContent(repository.exportJson()))
        }
    }

    @Test
    fun databaseInsertFailureRollsBackWholeRestore() = runBlocking {
        val source = seedBackup()
        val changed = JSONObject(source).apply { getJSONObject("profile").put("displayName", "replacement") }.toString()
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER reject_restore BEFORE INSERT ON workouts BEGIN SELECT RAISE(ABORT, 'test restore failure'); END",
        )
        try {
            assertNotNull(runCatching { repository.restoreJson(changed) }.exceptionOrNull())
        } finally {
            db.openHelper.writableDatabase.execSQL("DROP TRIGGER reject_restore")
        }
        assertEquals(snapshotContent(source), snapshotContent(repository.exportJson()))
    }

    @Test
    fun restoredDatabaseSurvivesClosingAndReopening() = runBlocking {
        val source = seedBackup()
        val name = "gradus-restore-test-${UUID.randomUUID()}.db"
        try {
            Room.databaseBuilder(context, GradusDatabase::class.java, name).build().let { persistent ->
                try { WorkoutRepository(persistent).restoreJson(source) } finally { persistent.close() }
            }
            Room.databaseBuilder(context, GradusDatabase::class.java, name).build().let { reopened ->
                try {
                    assertEquals(snapshotContent(source), snapshotContent(WorkoutRepository(reopened).exportJson()))
                } finally { reopened.close() }
            }
        } finally { context.deleteDatabase(name) }
    }

    private suspend fun seedBackup(): String {
        repository.saveProfile(ProfileEntity(displayName = "恢复测试", goal = "保持状态", weeklyTarget = 4, bodyWeightKg = 68.4, units = "lb", darkTheme = false))
        repository.addCustomExercise("自定义划船", "背部", "哑铃")
        val custom = db.exercises().getAll().single { it.isCustom }
        repository.toggleFavorite(custom.id)
        val templateId = repository.createTemplateWithExercises("测试模板", listOf(TemplateExerciseDraft(custom.id, 2, 12, 22.5, 120)))
        val workout = repository.startTemplate(templateId, now)
        val part = db.workoutExercises().forWorkout(workout).single()
        val first = db.workoutSets().forPart(part.id).first()
        repository.updateSet(first.copy(weightKg = 20.5, reps = 12, kind = "warmup", rpe = 7.5, rir = 2, completedAt = now + 1_000))
        repository.completeWorkout(workout, "备份中的备注", now + 2_000)
        val active = repository.startTemplate(templateId, now + 3_000)
        val activePart = db.workoutExercises().forWorkout(active).single()
        val activeSet = db.workoutSets().forPart(activePart.id).first()
        repository.updateSet(activeSet.copy(weightKg = 0.0, reps = 0, kind = "failure", completedAt = null))
        return repository.exportJson()
    }

    private fun snapshotContent(json: String): String = JSONObject(json).apply { remove("exportedAt") }.toString()
}
