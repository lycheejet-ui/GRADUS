package com.gradus.app.ai

import com.gradus.app.data.TemplateExerciseDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiResponseParserTest {
    @Test
    fun parsesChatCompletionTextAndUsage() {
        val completion = AiResponseParser.parse(
            """
            {
              "choices": [{"message": {"content": "  Keep the next session easy.  "}}],
              "usage": {"prompt_tokens": 21, "completion_tokens": 8}
            }
            """.trimIndent(),
        )

        assertEquals("Keep the next session easy.", completion.content)
        assertEquals(21, completion.promptTokens)
        assertEquals(8, completion.completionTokens)
    }

    @Test
    fun parsesTextBlocksAndIgnoresNonTextBlocks() {
        val completion = AiResponseParser.parse(
            """
            {"choices":[{"message":{"content":[
              {"type":"text","text":"Hello "},
              {"type":"image","image_url":"omitted"},
              {"type":"text","text":"there"}
            ]}}]}
            """.trimIndent(),
        )

        assertEquals("Hello there", completion.content)
        assertNull(completion.promptTokens)
        assertNull(completion.completionTokens)
    }

    @Test
    fun rejectsMissingOrEmptyCompletionContent() {
        assertTrue(runCatching { AiResponseParser.parse("{\"choices\":[]}") }.isFailure)
        assertTrue(runCatching { AiResponseParser.parse("{\"choices\":[{\"message\":{\"content\":\"  \"}}]}") }.isFailure)
    }

    @Test
    fun parsesJsonInsideMarkdownFence() {
        val fence = "`".repeat(3)
        val parsed = AiResponseParser.parseStructuredOutput(
            """
            Here is the suggestion.
            ${fence}json
            {"name":"Upper","exercises":[]}
            ${fence}
            """.trimIndent(),
        )

        assertTrue(parsed is AiStructuredOutput.ObjectValue)
        assertEquals("Upper", (parsed as AiStructuredOutput.ObjectValue).value.getString("name"))
    }

    @Test
    fun parsesStructuredArray() {
        val parsed = AiResponseParser.parseStructuredOutput("[\"push\", \"pull\"]")

        assertTrue(parsed is AiStructuredOutput.ArrayValue)
        assertEquals(2, (parsed as AiStructuredOutput.ArrayValue).value.length())
    }

    @Test
    fun validatesPlanRowsAgainstCatalogAndBounds() {
        val suggestion = AiPlanParser.parse(
            """
            {"name":"Upper day","exercises":[
              {"exerciseId":"bench","sets":3,"reps":8,"weightKg":52.5,"restSeconds":90}
            ]}
            """.trimIndent(),
            allowedExerciseIds = setOf("bench"),
        )

        assertNotNull(suggestion)
        assertEquals("Upper day", suggestion?.name)
        assertEquals(3, suggestion?.exercises?.single()?.sets)
        assertEquals(52.5, suggestion?.exercises?.single()?.weightKg ?: 0.0, 0.001)
    }

    @Test
    fun mapsValidatedSuggestionFieldsIntoTemplateDrafts() {
        val plan = AiPlanSuggestion(
            name = "Upper day",
            exercises = listOf(AiPlanExercise("bench", sets = 4, reps = 6, weightKg = 47.5, restSeconds = 120)),
        )

        assertEquals(
            listOf(TemplateExerciseDraft("bench", targetSets = 4, targetReps = 6, targetWeightKg = 47.5, restSeconds = 120)),
            plan.toTemplateExerciseDrafts(),
        )
    }

    @Test
    fun rejectsUnknownExercisesDuplicateRowsAndInvalidBounds() {
        val unknownExercise = planJson(exerciseId = "other")
        val duplicateExercises = """{"name":"Plan","exercises":[
          {"exerciseId":"bench","sets":3,"reps":8,"weightKg":0,"restSeconds":90},
          {"exerciseId":"bench","sets":2,"reps":10,"weightKg":0,"restSeconds":90}
        ]}"""
        val invalidBounds = planJson(sets = "7")

        assertNull(AiPlanParser.parse(unknownExercise, setOf("bench")))
        assertNull(AiPlanParser.parse(duplicateExercises, setOf("bench")))
        assertNull(AiPlanParser.parse(invalidBounds, setOf("bench")))
    }

    @Test
    fun rejectsFractionalIntegersAndWrongNumericTypes() {
        val allowed = setOf("bench")
        assertNull(AiPlanParser.parse(planJson(sets = "3.5"), allowed))
        assertNull(AiPlanParser.parse(planJson(reps = "8.2"), allowed))
        assertNull(AiPlanParser.parse(planJson(restSeconds = "90.5"), allowed))
        assertNull(AiPlanParser.parse(planJson(weightKg = "\"invalid\""), allowed))
        assertNull(AiPlanParser.parse(planJson(sets = "\"3\""), allowed))
    }

    @Test
    fun rejectsMissingRequiredPlanParameters() {
        val incomplete = """{"name":"Plan","exercises":[{"exerciseId":"bench","sets":3,"reps":8}]}"""
        assertNull(AiPlanParser.parse(incomplete, setOf("bench")))
    }

    @Test
    fun malformedPlanDoesNotProduceSuggestion() {
        assertNull(AiPlanParser.parse("not json", setOf("bench")))
        assertNull(AiResponseParser.parseStructuredOutput("nothing structured here"))
    }

    private fun planJson(
        exerciseId: String = "bench",
        sets: String = "3",
        reps: String = "8",
        weightKg: String = "0",
        restSeconds: String = "90",
    ) = """{"name":"Plan","exercises":[{"exerciseId":"$exerciseId","sets":$sets,"reps":$reps,"weightKg":$weightKg,"restSeconds":$restSeconds}]}"""
}
