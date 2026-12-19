package com.gradus.app.ai

import com.gradus.app.data.ExerciseEntity
import com.gradus.app.data.ProfileEntity
import com.gradus.app.data.TemplateExerciseDraft
import com.gradus.app.data.WorkoutWithDetails
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AiCoachViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() { Dispatchers.setMain(dispatcher) }

    @After
    fun tearDown() { Dispatchers.resetMain() }

    @Test
    fun singleTapSendsWithoutAnotherConfirmationAndDoesNotReadUnapprovedHistory() = runTest(dispatcher) {
        val store = FakeStore()
        val provider = FakeProvider()
        val vm = AiCoachViewModel(store, provider, dispatcher)
        vm.updateQuestion("  如何安排休息？  ")

        vm.send()
        assertTrue(vm.state.value.preparing)
        advanceUntilIdle()

        assertEquals(1, provider.calls.size)
        assertEquals("如何安排休息？", provider.calls.single().last().content)
        assertEquals(0, store.historyReads)
        assertEquals(0, store.profileReads)
        assertEquals(0, store.favoriteReads)
        assertTrue(provider.calls.single().first().content.contains("没有授权训练历史"))
        assertEquals(listOf(true, false), vm.state.value.messages.map { it.isUser })
        assertEquals("", vm.state.value.question)
        assertFalse(vm.state.value.busy)
    }

    @Test
    fun analysisTaskNeedsTrainingAuthorizationBeforeReadingOrSending() = runTest(dispatcher) {
        val store = FakeStore()
        val provider = FakeProvider()
        val vm = AiCoachViewModel(store, provider, dispatcher)
        vm.selectTask(CoachTask.WEEKLY_REPORT)
        vm.send()
        advanceUntilIdle()

        assertTrue(vm.state.value.notice.orEmpty().contains("训练数据授权"))
        assertFalse(vm.state.value.notice.orEmpty().contains("预览"))
        assertEquals(0, store.historyReads)
        assertTrue(provider.calls.isEmpty())
        assertFalse(vm.state.value.busy)
    }

    @Test
    fun authorizedAnalysisIncludesBoundedContextAndUsesCurrentTask() = runTest(dispatcher) {
        val store = FakeStore()
        val provider = FakeProvider()
        val vm = AiCoachViewModel(store, provider, dispatcher)
        vm.selectTask(CoachTask.WEEKLY_REPORT)
        vm.setTrainingContext(true)
        vm.send()
        advanceUntilIdle()

        assertEquals(1, store.historyReads)
        val system = provider.calls.single().first().content
        assertTrue(system.contains("WEEKLY_REPORT"))
        assertTrue(system.contains("interpretationLimits"))
        assertTrue(system.contains("currentPeriod"))
    }

    @Test
    fun planGenerationOnlyReadsProfileAndFavoritesAfterSeparateConsent() = runTest(dispatcher) {
        val store = FakeStore().apply {
            savedProfile = ProfileEntity(goal = "增肌", weeklyTarget = 4, bodyWeightKg = 72.5, units = "kg")
            favoriteIds = listOf("bench", "custom-row")
        }
        val provider = FakeProvider()
        val vm = AiCoachViewModel(store, provider, dispatcher)
        vm.selectTask(CoachTask.PLAN_GENERATION)
        vm.updateQuestion("帮我做一套胸部训练模板")
        vm.send()
        advanceUntilIdle()

        assertEquals(0, store.profileReads)
        assertEquals(0, store.favoriteReads)
        assertTrue(provider.calls.single().first().content.contains("没有授权读取已保存的个人资料"))
        assertFalse(provider.calls.single().first().content.contains("72.5"))

        vm.setProfileContext(true)
        vm.updateQuestion("我喜欢卧推")
        vm.send()
        advanceUntilIdle()

        assertEquals(1, store.profileReads)
        assertEquals(1, store.favoriteReads)
        assertEquals(0, store.historyReads)
        val system = provider.calls.last().first().content
        assertTrue(system.contains("bodyWeightKg"))
        assertTrue(system.contains("72.5"))
        assertTrue(system.contains("增肌"))
        assertTrue(system.contains("卧推"))
        assertTrue(system.contains("自定义划船"))
        assertTrue(system.contains("custom-row"))
        assertTrue(system.contains("没有授权训练历史"))
    }

    @Test
    fun doubleTapAndStateEditsWhileSendingDoNotCreateAnotherRequest() = runTest(dispatcher) {
        val response = CompletableDeferred<AiCompletion>()
        val store = FakeStore()
        val provider = FakeProvider { response.await() }
        val vm = AiCoachViewModel(store, provider, dispatcher)
        vm.updateQuestion("原问题")
        vm.send()
        vm.send()
        runCurrent()
        assertTrue(vm.state.value.sending)

        vm.updateQuestion("另一个问题")
        vm.selectTask(CoachTask.MONTHLY_REPORT)
        vm.setTrainingContext(true)
        vm.clearCredential()
        vm.send()
        assertEquals(CoachTask.CHAT, vm.state.value.task)
        assertFalse(vm.state.value.includeTrainingContext)
        assertEquals(0, store.credentialClears)
        assertEquals(1, provider.calls.size)

        response.complete(AiCompletion("答复"))
        advanceUntilIdle()
        assertEquals(2, vm.state.value.messages.size)
        assertFalse(vm.state.value.busy)
    }

    @Test
    fun cancelImmediatelyBeforePreparationStartsResetsBusyStateAndKeepsDraft() = runTest(dispatcher) {
        val store = FakeStore()
        val provider = FakeProvider()
        val vm = AiCoachViewModel(store, provider, dispatcher)
        vm.updateQuestion("保留问题")
        vm.send()
        vm.cancelRequest()
        advanceUntilIdle()

        assertEquals("保留问题", vm.state.value.question)
        assertTrue(provider.calls.isEmpty())
        assertFalse(vm.state.value.busy)
        assertTrue(vm.state.value.notice.orEmpty().contains("已取消"))
    }

    @Test
    fun cancelDuringContextPreparationNeverReachesProviderAndAllowsRetry() = runTest(dispatcher) {
        val ready = CompletableDeferred<List<WorkoutWithDetails>>()
        val store = FakeStore().apply { historyLoader = { ready.await() } }
        val provider = FakeProvider()
        val vm = AiCoachViewModel(store, provider, dispatcher)
        vm.setTrainingContext(true)
        vm.updateQuestion("复盘训练")
        vm.send()
        runCurrent()
        assertTrue(vm.state.value.preparing)
        vm.cancelRequest()
        runCurrent()
        assertFalse(vm.state.value.busy)
        assertEquals("复盘训练", vm.state.value.question)
        assertTrue(provider.calls.isEmpty())
        assertTrue(vm.state.value.messages.isEmpty())

        ready.complete(emptyList())
        vm.send()
        advanceUntilIdle()
        assertEquals(1, provider.calls.size)
        assertEquals(2, vm.state.value.messages.size)
    }

    @Test
    fun cancelNetworkRequestPreservesDraftAndDoesNotAddFailedMessagesToNextRequest() = runTest(dispatcher) {
        var cancelled = false
        val provider = FakeProvider {
            try { awaitCancellation() } finally { cancelled = true }
        }
        val vm = AiCoachViewModel(FakeStore(), provider, dispatcher)
        vm.updateQuestion("取消后重试")
        vm.send()
        runCurrent()
        assertTrue(vm.state.value.sending)
        vm.cancelRequest()
        runCurrent()

        assertTrue(cancelled)
        assertEquals("取消后重试", vm.state.value.question)
        assertTrue(vm.state.value.messages.isEmpty())
        assertFalse(vm.state.value.busy)
        provider.answer = { AiCompletion("重试成功") }
        vm.send()
        advanceUntilIdle()
        assertEquals(2, provider.calls.size)
        assertEquals(listOf("system", "user"), provider.calls.last().map { it.role })
    }

    @Test
    fun preparationFailureKeepsDraftAndDoesNotSend() = runTest(dispatcher) {
        val store = FakeStore().apply { historyLoader = { error("private-record-value") } }
        val provider = FakeProvider()
        val vm = AiCoachViewModel(store, provider, dispatcher)
        vm.setTrainingContext(true)
        vm.updateQuestion("原问题")
        vm.send()
        advanceUntilIdle()

        assertFalse(vm.state.value.busy)
        assertEquals("原问题", vm.state.value.question)
        assertTrue(provider.calls.isEmpty())
        assertTrue(vm.state.value.notice.orEmpty().contains("准备训练摘要"))
        assertFalse(vm.state.value.notice.orEmpty().contains("private-record-value"))
    }

    @Test
    fun providerFailureKeepsExistingConversationAndDraftForRetry() = runTest(dispatcher) {
        val provider = FakeProvider()
        val vm = AiCoachViewModel(FakeStore(), provider, dispatcher)
        vm.updateQuestion("第一个问题")
        vm.send()
        advanceUntilIdle()
        val conversation = vm.state.value.messages
        provider.answer = { throw AiProviderException("服务暂时不可用") }
        vm.updateQuestion("第二个问题")
        vm.send()
        advanceUntilIdle()

        assertEquals(conversation, vm.state.value.messages)
        assertEquals("第二个问题", vm.state.value.question)
        assertEquals("服务暂时不可用", vm.state.value.notice)
        assertFalse(vm.state.value.busy)
    }

    @Test
    fun timeoutClearsBusyStateAndKeepsDraft() = runTest(dispatcher) {
        val vm = AiCoachViewModel(FakeStore(), FakeProvider { awaitCancellation() }, dispatcher)
        vm.updateQuestion("超时问题")
        vm.send()
        runCurrent()
        advanceTimeBy(65_001)
        runCurrent()

        assertFalse(vm.state.value.busy)
        assertEquals("超时问题", vm.state.value.question)
        assertTrue(vm.state.value.messages.isEmpty())
        assertTrue(vm.state.value.notice.orEmpty().contains("超时"))
    }

    @Test
    fun missingCredentialOrInvalidConfigStopsBeforePreparation() = runTest(dispatcher) {
        val store = FakeStore().apply { key = null }
        val provider = FakeProvider()
        val vm = AiCoachViewModel(store, provider, dispatcher)
        vm.updateQuestion("问题")
        vm.send()
        assertTrue(vm.state.value.notice.orEmpty().contains("API Key"))
        vm.updateConfig(ProviderConfig(baseUrl = "http://unsafe.example"))
        vm.send()
        advanceUntilIdle()

        assertTrue(vm.state.value.notice.orEmpty().contains("HTTPS"))
        assertTrue(provider.calls.isEmpty())
        assertEquals(0, store.historyReads)
        assertFalse(vm.state.value.busy)
    }

    @Test
    fun planSuggestionStillRequiresSeparateConfirmationBeforeSaving() = runTest(dispatcher) {
        val store = FakeStore()
        val provider = FakeProvider {
            AiCompletion("""{"name":"建议模板","exercises":[{"exerciseId":"bench","sets":3,"reps":8,"weightKg":0,"restSeconds":90}]}""")
        }
        val vm = AiCoachViewModel(store, provider, dispatcher)
        vm.selectTask(CoachTask.PLAN_GENERATION)
        vm.updateQuestion("我想安排一次适合自己的训练。")
        vm.send()
        advanceUntilIdle()
        val suggestion = vm.state.value.messages.last()
        assertEquals("建议模板", suggestion.planSuggestion?.name)
        assertTrue(store.createdTemplates.isEmpty())
        assertNull(vm.state.value.planImportPreviewMessageId)

        vm.preparePlanImport(suggestion.id)
        assertEquals(suggestion.id, vm.state.value.planImportPreviewMessageId)
        assertTrue(store.createdTemplates.isEmpty())
        vm.confirmPlanImport()
        vm.confirmPlanImport()
        advanceUntilIdle()

        assertEquals(1, store.createdTemplates.size)
        assertEquals("saved-template", vm.state.value.messages.last().importedTemplateId)
    }

    @Test
    fun confirmingPlanImportEmitsTemplateIdOnlyAfterSave() = runTest(dispatcher) {
        val store = FakeStore()
        val provider = FakeProvider {
            AiCompletion("{\"name\":\"模板\",\"exercises\":[{\"exerciseId\":\"bench\",\"sets\":3,\"reps\":8,\"weightKg\":0,\"restSeconds\":90}]}")
        }
        val vm = AiCoachViewModel(store, provider, dispatcher)
        vm.selectTask(CoachTask.PLAN_GENERATION)
        vm.updateQuestion("胸部训练")
        vm.send()
        advanceUntilIdle()
        val suggestion = vm.state.value.messages.last()
        val event = backgroundScope.async { vm.savedTemplateIds.first() }
        runCurrent()
        vm.preparePlanImport(suggestion.id)
        vm.confirmPlanImport()
        advanceUntilIdle()

        assertEquals("saved-template", event.await())
    }

    @Test
    fun planGenerationStartsFromMuscleSelectionWithoutTypingOrReadingUnapprovedData() = runTest(dispatcher) {
        val store = FakeStore()
        val provider = FakeProvider {
            AiCompletion("{\"type\":\"plan\",\"name\":\"胸部入门\",\"message\":\"从轻重量开始，逐步熟悉动作。\",\"exercises\":[{\"exerciseId\":\"bench\",\"sets\":3,\"reps\":8,\"weightKg\":0,\"restSeconds\":90}]}")
        }
        val vm = AiCoachViewModel(store, provider, dispatcher)
        vm.selectTask(CoachTask.PLAN_GENERATION)

        assertTrue(vm.state.value.messages.isEmpty())
        vm.generatePlan()
        assertTrue(provider.calls.isEmpty())
        assertTrue(vm.state.value.notice.orEmpty().contains("先选"))

        vm.selectPlanFocus("胸部")
        vm.generatePlan()
        advanceUntilIdle()

        val request = provider.calls.single()
        assertTrue(request.last().content.contains("胸部"))
        assertTrue(request.first().content.contains("不得追问"))
        assertEquals(2, request.size)
        assertEquals(listOf("system", "user"), request.map { it.role })
        assertEquals(0, store.profileReads)
        assertEquals(0, store.favoriteReads)
        assertEquals(0, store.historyReads)
        assertEquals("胸部入门", vm.state.value.messages.last().planSuggestion?.name)
    }

    @Test
    fun selectedPlanExercisesAndWeightAdjustmentsAreSavedAsChosen() = runTest(dispatcher) {
        val store = FakeStore().apply { favoriteIds = listOf("custom-row") }
        val provider = FakeProvider {
            AiCompletion("{\"type\":\"plan\",\"name\":\"训练方案\",\"message\":\"说明\",\"exercises\":[{\"exerciseId\":\"bench\",\"sets\":3,\"reps\":8,\"weightKg\":20,\"restSeconds\":90},{\"exerciseId\":\"custom-row\",\"sets\":3,\"reps\":10,\"weightKg\":5,\"restSeconds\":90}]}")
        }
        val vm = AiCoachViewModel(store, provider, dispatcher)
        vm.selectTask(CoachTask.PLAN_GENERATION)
        vm.setProfileContext(true)
        vm.selectPlanFocus("背部")
        vm.generatePlan()
        advanceUntilIdle()
        val planMessage = vm.state.value.messages.last()

        vm.setPlanExerciseSelected(planMessage.id, "bench", false)
        vm.adjustPlanExerciseWeight(planMessage.id, "custom-row", 2.5)
        vm.confirmPlanImport(planMessage.id)
        advanceUntilIdle()

        assertEquals(1, store.createdTemplates.size)
        assertEquals("custom-row", store.createdTemplates.single().single().exerciseId)
        assertEquals(7.5, store.createdTemplates.single().single().targetWeightKg, 0.0)
        assertEquals("saved-template", vm.state.value.messages.last().importedTemplateId)
    }

    @Test
    fun planCannotStartWhenEverySuggestedExerciseIsDeselected() = runTest(dispatcher) {
        val store = FakeStore()
        val provider = FakeProvider {
            AiCompletion("{\"type\":\"plan\",\"name\":\"训练方案\",\"message\":\"说明\",\"exercises\":[{\"exerciseId\":\"bench\",\"sets\":3,\"reps\":8,\"weightKg\":0,\"restSeconds\":90}]}")
        }
        val vm = AiCoachViewModel(store, provider, dispatcher)
        vm.selectTask(CoachTask.PLAN_GENERATION)
        vm.selectPlanFocus("胸部")
        vm.generatePlan()
        advanceUntilIdle()
        val planMessage = vm.state.value.messages.last()

        vm.setPlanExerciseSelected(planMessage.id, "bench", false)
        vm.confirmPlanImport(planMessage.id)
        advanceUntilIdle()

        assertTrue(store.createdTemplates.isEmpty())
        assertTrue(vm.state.value.notice.orEmpty().contains("至少选一个动作"))
    }

    @Test
    fun malformedPlanTurnDoesNotOfferTemplateImport() = runTest(dispatcher) {
        val provider = FakeProvider {
            AiCompletion("{\"type\":\"plan\",\"name\":\"无效计划\",\"message\":\"说明\",\"exercises\":[{\"exerciseId\":\"unknown\",\"sets\":3,\"reps\":8,\"weightKg\":0,\"restSeconds\":90}]}")
        }
        val vm = AiCoachViewModel(FakeStore(), provider, dispatcher)
        vm.selectTask(CoachTask.PLAN_GENERATION)
        vm.updateQuestion("我想开始训练")
        vm.send()
        advanceUntilIdle()

        assertNull(vm.state.value.messages.last().planSuggestion)
        assertTrue(vm.state.value.messages.last().text.contains("无法识别的动作"))
    }

    @Test
    fun settingsWriteBlocksSendingUntilCredentialAndConfigHaveBeenSaved() = runTest(dispatcher) {
        val store = FakeStore()
        val provider = FakeProvider()
        val vm = AiCoachViewModel(store, provider, dispatcher)
        vm.updateQuestion("等待设置保存")
        vm.saveSettings("replacement-key")
        assertTrue(vm.state.value.savingSettings)
        vm.send()
        runCurrent()
        assertTrue(provider.calls.isEmpty())
        assertFalse(vm.state.value.busy)
        assertEquals("replacement-key", store.key)
        vm.send()
        advanceUntilIdle()
        assertEquals(1, provider.calls.size)
    }

    @Test
    fun credentialDisappearingBeforeSendDoesNotLoseDraftOrLeaveBusyState() = runTest(dispatcher) {
        val store = FakeStore()
        val provider = FakeProvider()
        val vm = AiCoachViewModel(store, provider, dispatcher)
        store.key = null
        vm.updateQuestion("保留凭证失效时的问题")
        vm.send()
        advanceUntilIdle()
        assertFalse(vm.state.value.busy)
        assertEquals("保留凭证失效时的问题", vm.state.value.question)
        assertTrue(provider.calls.isEmpty())
        assertTrue(vm.state.value.notice.orEmpty().contains("API Key"))
    }

    @Test
    fun selectingSameTaskAgainKeepsDraftAcrossScreenRecreation() = runTest(dispatcher) {
        val vm = AiCoachViewModel(FakeStore(), FakeProvider(), dispatcher)
        vm.selectTask(CoachTask.WEEKLY_REPORT)
        vm.updateQuestion("自定义周报问题")
        vm.selectTask(CoachTask.WEEKLY_REPORT)
        assertEquals("自定义周报问题", vm.state.value.question)
    }

    @Test
    fun reapplyingRouteTaskAfterScreenRecreationPreservesUserSelectedTaskAndDraft() = runTest(dispatcher) {
        val vm = AiCoachViewModel(FakeStore(), FakeProvider(), dispatcher)
        vm.initializeTask(CoachTask.CHAT)
        vm.selectTask(CoachTask.WEEKLY_REPORT)
        vm.updateQuestion("自定义周报问题")

        // The route still says CHAT when Android recreates this screen after rotation.
        vm.initializeTask(CoachTask.CHAT)

        assertEquals(CoachTask.WEEKLY_REPORT, vm.state.value.task)
        assertEquals("自定义周报问题", vm.state.value.question)
    }

    @Test
    fun routeTaskInitializesNewViewModelOnceWithoutResettingSubsequentEdits() = runTest(dispatcher) {
        val vm = AiCoachViewModel(FakeStore(), FakeProvider(), dispatcher)
        vm.initializeTask(CoachTask.POST_WORKOUT_REVIEW)
        assertEquals(CoachTask.POST_WORKOUT_REVIEW, vm.state.value.task)
        assertEquals(CoachTask.POST_WORKOUT_REVIEW.suggestedQuestion, vm.state.value.question)
        vm.updateQuestion("复盘时关注深蹲")

        vm.initializeTask(CoachTask.POST_WORKOUT_REVIEW)

        assertEquals("复盘时关注深蹲", vm.state.value.question)
    }

    private class FakeStore : AiCoachStore {
        var key: String? = "test-key"
        var historyReads = 0
        var profileReads = 0
        var favoriteReads = 0
        var credentialClears = 0
        var historyLoader: suspend () -> List<WorkoutWithDetails> = { emptyList() }
        var savedProfile: ProfileEntity? = null
        var favoriteIds: List<String> = emptyList()
        val createdTemplates = mutableListOf<List<TemplateExerciseDraft>>()
        override fun loadConfig() = ProviderConfig()
        override fun hasCredential() = key != null
        override fun saveSettings(config: ProviderConfig, apiKey: String) { if (apiKey.isNotBlank()) key = apiKey }
        override fun readCredential() = key
        override fun clearCredential() { credentialClears++; key = null }
        override suspend fun history(): List<WorkoutWithDetails> { historyReads++; return historyLoader() }
        override suspend fun exercises() = listOf(
            ExerciseEntity("bench", "Bench press", "卧推", "胸部", "杠铃"),
            ExerciseEntity("custom-row", "Custom row", "自定义划船", "背部", "哑铃", isCustom = true),
        )
        override suspend fun profile(): ProfileEntity? { profileReads++; return savedProfile }
        override suspend fun favoriteExerciseIds(): List<String> { favoriteReads++; return favoriteIds }
        override suspend fun createTemplate(name: String, exercises: List<TemplateExerciseDraft>): String {
            createdTemplates += exercises
            return "saved-template"
        }
    }

    private class FakeProvider(var answer: suspend () -> AiCompletion = { AiCompletion("教练答复") }) : AiProvider {
        val calls = mutableListOf<List<AiMessage>>()
        override suspend fun complete(config: ProviderConfig, apiKey: String, messages: List<AiMessage>): AiCompletion {
            calls += messages
            return answer()
        }
    }
}
