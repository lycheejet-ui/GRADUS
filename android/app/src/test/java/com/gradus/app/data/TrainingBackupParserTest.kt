package com.gradus.app.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainingBackupParserTest {
    @Test
    fun restoresAllSnapshotFieldsAndRelations() {
        val backup = TrainingBackupParser.parse(completeBackup().toString())
        assertEquals("2026-12-16T04:00:00Z", backup.exportedAt)
        assertEquals(ProfileEntity(displayName = "测试训练者", goal = "增力", weeklyTarget = 7,
            bodyWeightKg = 68.4, units = "lb", darkTheme = false), backup.profile)
        assertEquals("custom-one", backup.exercises.single().id)
        assertTrue(backup.exercises.single().isCustom)
        assertEquals("workout-one", backup.workouts.single().id)
        assertEquals("Asia/Shanghai", backup.workouts.single().timezoneId)
        assertEquals("retired-template", backup.workouts.single().templateId)
        assertEquals("workout-one", backup.workoutExercises.single().workoutId)
        assertEquals(120, backup.workoutExercises.single().restSeconds)
        assertEquals("part-one", backup.sets.single().workoutExerciseId)
        assertEquals("failure", backup.sets.single().kind)
        assertEquals(8.5, backup.sets.single().rpe!!, 0.001)
        assertEquals(0, backup.sets.single().rir)
        assertEquals("template-one", backup.templates.single().id)
        assertEquals("template-part-one", backup.templateExercises.single().id)
        assertEquals(4, backup.templateExercises.single().targetSets)
        assertEquals(47.5, backup.templateExercises.single().targetWeightKg, 0.001)
        assertEquals("custom-one", backup.favorites.single().exerciseId)
        assertEquals(30, backup.xpTransactions.single().amount)
        assertEquals("first-workout", backup.achievements.single().id)
    }

    @Test
    fun acceptsOldV1WithoutFavoritesNullableFieldsOrTemplatePartIds() {
        val root = completeBackup()
        root.remove("favorites")
        root.getJSONObject("profile").remove("bodyWeightKg")
        workout(root).remove("templateId")
        trainingSet(root).apply { remove("rpe"); remove("rir") }
        root.getJSONArray("templates").getJSONObject(0).getJSONArray("exercises").getJSONObject(0).remove("id")
        val backup = TrainingBackupParser.parse(root.toString())
        assertTrue(backup.favorites.isEmpty())
        assertNull(backup.profile.bodyWeightKg)
        assertNull(backup.workouts.single().templateId)
        assertNull(backup.sets.single().rpe)
        assertNull(backup.sets.single().rir)
        assertTrue(backup.templateExercises.single().id.isNotBlank())
    }

    @Test
    fun acceptsActiveEmptyWorkoutAndUnfinishedZeroRepSet() {
        val empty = completeBackup().apply {
            workout(this).put("status", "active").remove("completedAt")
            workout(this).put("exercises", JSONArray())
            put("xpTransactions", JSONArray())
        }
        assertTrue(TrainingBackupParser.parse(empty.toString()).sets.isEmpty())
        val unfinished = completeBackup().apply {
            workout(this).put("status", "active").put("completedAt", JSONObject.NULL)
            trainingSet(this).put("reps", 0).put("weightKg", 0).remove("completedAt")
            put("xpTransactions", JSONArray())
        }
        val restored = TrainingBackupParser.parse(unfinished.toString())
        assertEquals(0, restored.sets.single().reps)
        assertNull(restored.sets.single().completedAt)
    }

    @Test
    fun acceptsEmptyInitialProfileAndByteOrderMark() {
        val root = completeBackup().put("profile", JSONObject())
        assertEquals(ProfileEntity(), TrainingBackupParser.parse("\uFEFF" + root.toString()).profile)
    }

    @Test
    fun rejectsUnsupportedFormatVersionAndInvalidExportDate() {
        assertRejected(completeBackup().put("format", "PWA"))
        assertRejected(completeBackup().put("schemaVersion", 2))
        assertRejected(completeBackup().put("exportedAt", "private-export-date"))
    }

    @Test
    fun rejectsMalformedOrTrailingJsonWithoutEchoingPrivateValues() {
        val privateMarker = "private-sensitive-input"
        val failure = runCatching { TrainingBackupParser.parse("{\"$privateMarker\":") }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        assertFalse(failure!!.message.orEmpty().contains(privateMarker))
        assertNotNull(runCatching { TrainingBackupParser.parse(completeBackup().toString() + "[]") }.exceptionOrNull())
        assertNotNull(runCatching { TrainingBackupParser.parse("[]") }.exceptionOrNull())
    }

    @Test
    fun rejectsOversizedUtf8AndExcessiveNesting() {
        val oversized = "汉".repeat(TrainingBackupParser.MAX_BYTES / 3 + 1)
        val sizeError = runCatching { TrainingBackupParser.parse(oversized) }.exceptionOrNull()
        assertTrue(sizeError is IllegalArgumentException)
        assertTrue(sizeError!!.message.orEmpty().contains("10 MiB"))
        val nested = "[".repeat(25) + "]".repeat(25)
        assertTrue(runCatching { TrainingBackupParser.parse(nested) }.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun rejectsMissingRequiredCollectionsAndWrongRowTypes() {
        assertRejected(completeBackup().apply { remove("workouts") })
        assertRejected(completeBackup().put("templates", JSONObject.NULL))
        assertRejected(completeBackup().put("favorites", JSONArray().put("invalid")))
    }

    @Test
    fun rejectsCollectionLimitBeforeProcessingRows() {
        val tooMany = JSONArray()
        repeat(5_001) { tooMany.put(JSONObject()) }
        val error = assertRejected(completeBackup().put("exercises", tooMany))
        assertTrue(error.message.orEmpty().contains("上限"))
    }

    @Test
    fun rejectsDuplicatePrimaryKeysAndSiblingPositions() {
        assertRejected(completeBackup().apply { getJSONArray("exercises").put(getJSONArray("exercises").getJSONObject(0)) })
        assertRejected(completeBackup().apply { getJSONArray("workouts").put(workout(this)) })
        assertRejected(completeBackup().apply { part(this).getJSONArray("sets").put(trainingSet(this)) })
        assertRejected(completeBackup().apply {
            part(this).getJSONArray("sets").put(JSONObject(trainingSet(this).toString()).put("position", 2))
        })
    }

    @Test
    fun rejectsDanglingExerciseReferencesAndDuplicateFavorites() {
        assertRejected(completeBackup().apply { part(this).put("exerciseId", "missing") })
        assertRejected(completeBackup().apply { getJSONArray("templates").getJSONObject(0).getJSONArray("exercises").getJSONObject(0).put("exerciseId", "missing") })
        assertRejected(completeBackup().apply { getJSONArray("favorites").getJSONObject(0).put("exerciseId", "missing") })
        assertRejected(completeBackup().apply { getJSONArray("favorites").put(getJSONArray("favorites").getJSONObject(0)) })
    }

    @Test
    fun rejectsFractionalOrStringIntegersAndStringBooleans() {
        assertRejected(completeBackup().apply { trainingSet(this).put("reps", 8.5) })
        assertRejected(completeBackup().apply { trainingSet(this).put("reps", "8") })
        assertRejected(completeBackup().apply { workout(this).put("startedAt", "1000") })
        assertRejected(completeBackup().apply { getJSONObject("profile").put("darkTheme", "false") })
        assertRejected(completeBackup().apply { trainingSet(this).put("weightKg", "47.5") })
    }

    @Test
    fun rejectsNonFiniteAndOutOfRangeNumbers() {
        assertRejected(completeBackup().apply { trainingSet(this).put("weightKg", -0.1) })
        assertRejected(completeBackup().apply { trainingSet(this).put("weightKg", 1000.1) })
        assertRejected(completeBackup().apply { trainingSet(this).put("reps", 1001) })
        assertRejected(completeBackup().apply { trainingSet(this).put("rpe", 10.1) })
        assertRejected(completeBackup().apply { trainingSet(this).put("rir", -1) })
        assertRejected(completeBackup().apply { part(this).put("restSeconds", 3601) })
        val overflow = completeBackup().toString().replace("47.5", "1e999")
        assertTrue(runCatching { TrainingBackupParser.parse(overflow) }.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun rejectsInvalidProfileTimezoneAndWorkoutState() {
        assertRejected(completeBackup().apply { getJSONObject("profile").put("weeklyTarget", 8) })
        assertRejected(completeBackup().apply { getJSONObject("profile").put("units", "stone") })
        assertRejected(completeBackup().apply { getJSONObject("profile").put("bodyWeightKg", 0) })
        assertRejected(completeBackup().apply { workout(this).put("timezoneId", "unknown/private") })
        assertRejected(completeBackup().apply { workout(this).put("status", "discarded") })
        assertRejected(completeBackup().apply { workout(this).put("completedAt", 999) })
        assertRejected(completeBackup().apply { workout(this).remove("completedAt") })
        assertRejected(completeBackup().apply { workout(this).put("status", "active") })
    }

    @Test
    fun rejectsCompletedWorkoutWithoutValidCompletedSetAndUnknownSetKind() {
        assertRejected(completeBackup().apply { trainingSet(this).remove("completedAt") })
        assertRejected(completeBackup().apply { trainingSet(this).put("reps", 0) })
        assertRejected(completeBackup().apply { trainingSet(this).put("completedAt", 999) })
        assertRejected(completeBackup().apply { trainingSet(this).put("completedAt", 2001) })
        assertRejected(completeBackup().apply { trainingSet(this).put("kind", "drop") })
    }

    @Test
    fun rejectsMultipleActiveWorkouts() {
        val root = completeBackup()
        val first = workout(root).put("status", "active").apply { remove("completedAt"); put("exercises", JSONArray()) }
        root.getJSONArray("workouts").put(JSONObject(first.toString()).put("id", "workout-two"))
        root.put("xpTransactions", JSONArray())
        assertRejected(root)
    }

    @Test
    fun rejectsOrphanDuplicateAndOutOfRangeXp() {
        assertRejected(completeBackup().apply { getJSONArray("xpTransactions").getJSONObject(0).put("workoutId", "missing") })
        assertRejected(completeBackup().apply { getJSONArray("xpTransactions").getJSONObject(0).put("amount", 31) })
        assertRejected(completeBackup().apply {
            getJSONArray("xpTransactions").put(JSONObject(getJSONArray("xpTransactions").getJSONObject(0).toString()).put("id", "different-xp"))
        })
        assertRejected(completeBackup().apply { workout(this).put("status", "active").remove("completedAt") })
    }

    @Test
    fun acceptsZeroWeightCompletedTrainingAndZeroXp() {
        val root = completeBackup().apply {
            trainingSet(this).put("weightKg", 0)
            getJSONArray("xpTransactions").getJSONObject(0).put("amount", 0)
        }
        val backup = TrainingBackupParser.parse(root.toString())
        assertEquals(0.0, backup.sets.single().weightKg, 0.0)
        assertEquals(0, backup.xpTransactions.single().amount)
    }

    @Test
    fun rejectsDuplicateTemplateExerciseAndInvalidTargets() {
        assertRejected(completeBackup().apply {
            val parts = getJSONArray("templates").getJSONObject(0).getJSONArray("exercises")
            parts.put(JSONObject(parts.getJSONObject(0).toString()).put("id", "template-part-two").put("position", 1))
        })
        assertRejected(completeBackup().apply {
            getJSONArray("templates").getJSONObject(0).getJSONArray("exercises").getJSONObject(0).put("targetSets", 13)
        })
        assertRejected(completeBackup().apply { getJSONArray("templates").getJSONObject(0).put("exercises", JSONArray()) })
    }

    @Test
    fun rejectsDuplicateObjectFieldsIncludingEscapedNamesBeforePlatformJsonParsing() {
        val source = completeBackup().toString()
        val duplicateRoot = source.dropLast(1) + ",\"workouts\":[]}"
        val escapedRoot = source.dropLast(1) + ",\"\\u0077orkouts\":[]}"
        val escapedNested = source.replace("\"reps\":8", "\"reps\":8,\"\\u0072eps\":9")
        val surrogateNames = source.dropLast(1) + ",\"💪\":1,\"\\uD83D\\uDCAA\":2}"
        listOf(duplicateRoot, escapedRoot, escapedNested, surrogateNames).forEach { json ->
            val error = runCatching { TrainingBackupParser.parse(json) }.exceptionOrNull()
            assertTrue(error is IllegalArgumentException)
            assertTrue(error!!.message.orEmpty().contains("重复字段"))
        }
    }

    @Test
    fun acceptsEscapedFieldNamesAndSameFieldInSeparateObjects() {
        val source = completeBackup().apply {
            workout(this).put("notes", "引号\\\"、括号 {[]}、换行\n和表情 💪")
        }.toString().replace("\"workouts\":", "\"\\u0077orkouts\":")
        val backup = TrainingBackupParser.parse(source)
        assertEquals("引号\\\"、括号 {[]}、换行\n和表情 💪", backup.workouts.single().notes)
    }

    @Test
    fun rejectsNonJsonExtensionsIdenticallyOnAndroidAndJvm() {
        val source = completeBackup().toString()
        val invalidDocuments = listOf(
            source.replace("\"schemaVersion\":1", "\"schemaVersion\":01"),
            source.replace("\"schemaVersion\":1", "\"schemaVersion\":+1"),
            source.replace("\"schemaVersion\":1", "\"schemaVersion\":1."),
            source.replace("\"darkTheme\":false", "\"darkTheme\":False"),
            source.replace("\"units\":\"lb\"", "units:\"lb\""),
            source.replace("\"goal\":\"增力\"", "\"goal\":'增力'"),
            source.replace("\"goal\":\"增力\"", "\"goal\":\"bad\\x20\""),
            source.replace("\"goal\":\"增力\"", "\"goal\":\"bad\nnewline\""),
            source.dropLast(1) + ",}",
            source.replace("\"favorites\":[", "\"favorites\":[,"),
            source + "/* private comment */",
        )
        invalidDocuments.forEach { json ->
            val error = runCatching { TrainingBackupParser.parse(json) }.exceptionOrNull()
            assertTrue("Non-standard JSON must be rejected", error is IllegalArgumentException)
            assertTrue(error!!.message.orEmpty().contains("JSON 内容格式无效"))
        }
    }

    @Test
    fun rejectsExportDateOutsideMillisecondRangeBeforeShowingPreview() {
        assertRejected(completeBackup().put("exportedAt", "+1000000000-12-31T23:59:59.999999999Z"))
    }

    private fun assertRejected(root: JSONObject): Throwable {
        val error = runCatching { TrainingBackupParser.parse(root.toString()) }.exceptionOrNull()
        assertTrue("Expected a safe validation error", error is IllegalArgumentException)
        assertFalse(error!!.message.orEmpty().contains("测试训练者"))
        return error
    }

    private fun workout(root: JSONObject): JSONObject = root.getJSONArray("workouts").getJSONObject(0)
    private fun part(root: JSONObject): JSONObject = workout(root).getJSONArray("exercises").getJSONObject(0)
    private fun trainingSet(root: JSONObject): JSONObject = part(root).getJSONArray("sets").getJSONObject(0)

    private fun completeBackup(): JSONObject = JSONObject(
        """
        {
          "format":"GRADUS-JSON","schemaVersion":1,"exportedAt":"2026-12-16T04:00:00Z",
          "profile":{"displayName":"测试训练者","goal":"增力","weeklyTarget":7,"bodyWeightKg":68.4,"units":"lb","darkTheme":false},
          "exercises":[{"id":"custom-one","englishName":"Custom","nameZh":"自定义动作","muscle":"胸部","equipment":"哑铃","aliases":"custom","isCustom":true}],
          "workouts":[{"id":"workout-one","title":"训练","status":"completed","startedAt":1000,"completedAt":2000,"notes":"记录","templateId":"retired-template","timezoneId":"Asia/Shanghai",
            "exercises":[{"id":"part-one","exerciseId":"custom-one","position":0,"restSeconds":120,"sets":[{"id":"set-one","position":1,"weightKg":47.5,"reps":8,"kind":"failure","rpe":8.5,"rir":0,"completedAt":1500}]}]}],
          "templates":[{"id":"template-one","name":"模板","createdAt":500,"updatedAt":600,
            "exercises":[{"id":"template-part-one","exerciseId":"custom-one","position":0,"targetSets":4,"targetReps":8,"targetWeightKg":47.5,"restSeconds":120}]}],
          "favorites":[{"exerciseId":"custom-one","createdAt":700}],
          "xpTransactions":[{"id":"xp-one","workoutId":"workout-one","amount":30,"reason":"完成训练","createdAt":2000}],
          "achievements":[{"id":"first-workout","unlockedAt":2000}]
        }
        """.trimIndent(),
    )
}
