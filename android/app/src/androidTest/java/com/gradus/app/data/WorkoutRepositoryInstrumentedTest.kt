package com.gradus.app.data

import android.content.Context
import android.content.ContextWrapper
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gradus.app.ai.CredentialStore
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneId
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class WorkoutRepositoryInstrumentedTest {
    private lateinit var appContext: Context
    private lateinit var db: GradusDatabase
    private lateinit var repository: WorkoutRepository

    @Before
    fun setUp() = runBlocking {
        appContext = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(appContext, GradusDatabase::class.java)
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
    fun completingWorkoutTwiceAwardsXpOnlyOnce() = runBlocking {
        val now = fixedTimeMillis()
        val workoutId = repository.startFreeWorkout(now)
        val partId = repository.addExerciseToActive("ex-7")
        val set = db.workoutSets().forPart(partId).first().copy(weightKg = 12.5, reps = 8, completedAt = now)
        repository.updateSet(set)

        assertEquals(30, repository.completeWorkout(workoutId, now = now))
        assertEquals(0, repository.completeWorkout(workoutId, now = now + 1_000))
        assertEquals(WorkoutEntity.STATUS_COMPLETED, db.workouts().get(workoutId)?.status)

        val transactions = db.xp().getAll()
        assertEquals(1, transactions.size)
        assertEquals("workout-complete:$workoutId", transactions.single().id)
        assertEquals(30, transactions.single().amount)
    }

    @Test
    fun emptyAndZeroRepSetsCannotFinishButZeroLoadBodyweightSetCan() = runBlocking {
        val now = fixedTimeMillis()
        val workoutId = repository.startFreeWorkout(now)

        assertIllegalArgument { repository.completeWorkout(workoutId, now = now) }
        assertEquals(WorkoutEntity.STATUS_ACTIVE, db.workouts().get(workoutId)?.status)
        assertTrue(db.xp().getAll().isEmpty())

        val partId = repository.addExerciseToActive("ex-7")
        val initialSet = db.workoutSets().forPart(partId).first()
        repository.updateSet(initialSet.copy(weightKg = 0.0, reps = 0, completedAt = now))
        assertEquals(null, db.workoutSets().forPart(partId).first().completedAt)
        assertIllegalArgument { repository.completeWorkout(workoutId, now = now) }

        repository.updateSet(initialSet.copy(weightKg = 0.0, reps = 8, completedAt = now))
        assertEquals(30, repository.completeWorkout(workoutId, now = now))
        assertEquals(1, db.xp().getAll().size)
    }

    @Test
    fun removingSetsLeavesSafePositionGapsAndExerciseRemovalCascadesBeforeReAdd() = runBlocking {
        val workoutId = repository.startFreeWorkout(fixedTimeMillis())
        val oldPartId = repository.addExerciseToActive("ex-7")
        val initialSets = db.workoutSets().forPart(oldPartId)
        assertEquals(listOf(1, 2, 3), initialSets.map { it.position })

        repository.removeSet(initialSets[1].id)
        repository.addSet(oldPartId)
        assertEquals(listOf(1, 3, 4), db.workoutSets().forPart(oldPartId).map { it.position })

        repository.removeExerciseFromActive(oldPartId)
        assertTrue(db.workoutSets().forPart(oldPartId).isEmpty())
        assertTrue(db.workoutExercises().forWorkout(workoutId).isEmpty())

        val newPartId = repository.addExerciseToActive("ex-7")
        assertTrue(newPartId != oldPartId)
        assertEquals(listOf(1, 2, 3), db.workoutSets().forPart(newPartId).map { it.position })
    }

    @Test
    fun profileAndWorkoutSurviveClosingAndReopeningRoomDatabase() = runBlocking {
        val dbName = "gradus-persistence-test-${UUID.randomUUID()}.db"
        val persistentDb = newPersistentDatabase(appContext, dbName)
        var originalDbClosed = false
        try {
            val persistentRepository = WorkoutRepository(persistentDb)
            persistentRepository.initialize()
            persistentRepository.saveProfile(ProfileEntity(displayName = "Test Lifter", bodyWeightKg = 68.4))

            val now = fixedTimeMillis()
            val workoutId = persistentRepository.startFreeWorkout(now)
            val partId = persistentRepository.addExerciseToActive("ex-7")
            val set = persistentDb.workoutSets().forPart(partId).first().copy(weightKg = 0.0, reps = 10, completedAt = now)
            persistentRepository.updateSet(set)
            persistentRepository.completeWorkout(workoutId, "persistent notes", now)
            persistentDb.close()
            originalDbClosed = true

            val reopenedDb = newPersistentDatabase(appContext, dbName)
            try {
                val reopenedRepository = WorkoutRepository(reopenedDb)
                assertEquals("Test Lifter", reopenedDb.profiles().get()?.displayName)
                assertEquals(68.4, reopenedDb.profiles().get()?.bodyWeightKg ?: 0.0, 0.001)
                val persistedWorkout = reopenedDb.workouts().getWithDetails(workoutId)
                assertNotNull(persistedWorkout)
                assertEquals(WorkoutEntity.STATUS_COMPLETED, persistedWorkout?.workout?.status)
                assertEquals("persistent notes", persistedWorkout?.workout?.notes)
                val persistedSet = persistedWorkout!!.exerciseParts.single().sets.single { it.completedAt != null }
                assertEquals(0.0, persistedSet.weightKg, 0.001)
                assertEquals(1, reopenedDb.xp().getAll().size)
                assertEquals(30, reopenedRepository.progressSnapshot(now).xpTransactions.single().amount)
            } finally {
                reopenedDb.close()
            }
        } finally {
            if (!originalDbClosed) persistentDb.close()
            appContext.deleteDatabase(dbName)
        }
    }

    @Test
    fun jsonExportOmitsCredentialValuesAndCredentialFields() = runBlocking {
        repository.saveProfile(ProfileEntity(displayName = "Export Test", bodyWeightKg = 68.4))
        val isolatedId = UUID.randomUUID().toString()
        val isolatedDirectory = File(appContext.cacheDir, "credential-test-" + isolatedId).apply { mkdirs() }
        val isolatedContext = object : ContextWrapper(appContext) {
            override fun getApplicationContext(): Context = this
            override fun getNoBackupFilesDir(): File = isolatedDirectory
            override fun getPackageName(): String = appContext.packageName + ".instrumentation." + isolatedId
        }
        val credentialStore = CredentialStore(isolatedContext)
        val secret = "gradus-instrumented-export-secret-" + isolatedId
        try {
            credentialStore.save(secret)
            val jsonText = repository.exportJson()
            val root = JSONObject(jsonText)

            assertFalse(jsonText.contains(secret))
            assertEquals(
                setOf("format", "schemaVersion", "exportedAt", "profile", "exercises", "workouts", "templates", "favorites", "xpTransactions", "achievements"),
                root.keys().asSequence().toSet(),
            )
            assertEquals(setOf("displayName", "goal", "weeklyTarget", "bodyWeightKg", "units", "darkTheme"), root.getJSONObject("profile").keys().asSequence().toSet())
            assertNoCredentialFields(root)
        } finally {
            credentialStore.clear()
            isolatedDirectory.deleteRecursively()
        }
    }

    private suspend fun assertIllegalArgument(block: suspend () -> Unit) {
        val error = runCatching { block() }.exceptionOrNull()
        assertTrue("Expected IllegalArgumentException, got $error", error is IllegalArgumentException)
    }

    private fun assertNoCredentialFields(value: Any) {
        when (value) {
            is JSONObject -> {
                val keys = value.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val normalized = key.lowercase().filter { it.isLetterOrDigit() }
                    assertFalse("Credential-like export field: $key", normalized.contains("credential") || normalized.contains("token") || normalized.contains("authorization") || normalized.contains("apikey") || normalized.contains("secret") || normalized.contains("password"))
                    assertNoCredentialFields(value.get(key))
                }
            }
            is JSONArray -> for (index in 0 until value.length()) assertNoCredentialFields(value.get(index))
        }
    }

    private fun newPersistentDatabase(context: Context, name: String): GradusDatabase =
        Room.databaseBuilder(context, GradusDatabase::class.java, name)
            .allowMainThreadQueries()
            .build()

    private fun fixedTimeMillis(): Long =
        java.time.LocalDate.of(2026, 12, 16).atTime(12, 0).atZone(ZoneId.of("Asia/Shanghai")).toInstant().toEpochMilli()
}
