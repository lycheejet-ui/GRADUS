package com.gradus.app.presentation

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.gradus.app.GradusApplication
import com.gradus.app.data.ExerciseEntity
import com.gradus.app.data.ProfileEntity
import com.gradus.app.data.ProgressSnapshot
import com.gradus.app.data.WorkoutRepository
import com.gradus.app.data.WorkoutSetEntity
import com.gradus.app.data.WorkoutWithDetails
import com.gradus.app.data.WorkoutTemplateWithExercises
import com.gradus.app.domain.TrainingInsightsAnalyzer
import com.gradus.app.domain.TrainingInsightsReport
import com.gradus.app.domain.localDate
import com.gradus.app.domain.streakSummary
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class HomeState(
    val active: WorkoutWithDetails? = null,
    val history: List<WorkoutWithDetails> = emptyList(),
    val templates: List<WorkoutTemplateWithExercises> = emptyList(),
    val profile: ProfileEntity = ProfileEntity(),
    val totalXp: Int = 0,
    val weeklyXp: Int = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val thisWeekTrainedDays: List<Boolean> = List(7) { false },
    val todayDayIndex: Int = 0,
)

class HomeViewModel(private val repository: WorkoutRepository) : ViewModel() {
    val state = combine(repository.activeWorkout, repository.history, repository.templates, repository.profile, repository.xpTransactions) { active, history, templates, profile, xp ->
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
        val weekStartMillis = monday.atStartOfDay(zone).toInstant().toEpochMilli()
        val weeklyXp = xp.filter { it.createdAt >= weekStartMillis }.sumOf { it.amount.coerceAtLeast(0) }
        val trainingDates = history.mapNotNull { row ->
            val completedAt = row.workout.completedAt ?: return@mapNotNull null
            val rowZone = runCatching { ZoneId.of(row.workout.timezoneId) }.getOrDefault(zone)
            localDate(completedAt, rowZone)
        }.toSet()
        val streak = streakSummary(trainingDates, today)
        val weekTrained = (0L..6L).map { offset -> monday.plusDays(offset) in trainingDates }
        HomeState(
            active = active,
            history = history,
            templates = templates,
            profile = profile ?: ProfileEntity(),
            totalXp = xp.sumOf { it.amount },
            weeklyXp = weeklyXp,
            currentStreak = streak.current,
            bestStreak = streak.best,
            thisWeekTrainedDays = weekTrained,
            todayDayIndex = (today.dayOfWeek.value - 1).coerceIn(0, 6),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    fun startFree(onStarted: (String) -> Unit, onError: (String) -> Unit = {}) = viewModelScope.launch {
        runCatching { repository.startFreeWorkout() }.onSuccess(onStarted).onFailure { onError(it.message ?: "无法开始训练。") }
    }
    fun startTemplate(id: String, onStarted: (String) -> Unit, onError: (String) -> Unit = {}) = viewModelScope.launch {
        runCatching { repository.startTemplate(id) }.onSuccess(onStarted).onFailure { onError(it.message ?: "无法开始训练。") }
    }
    fun importTemplate(
        id: String,
        onImported: (String) -> Unit,
        onError: (String) -> Unit = {},
        preferTemplateTargets: Boolean = false,
    ) = viewModelScope.launch {
        runCatching { repository.importTemplateIntoActiveWorkout(id, preferTemplateTargets) }
            .onSuccess(onImported)
            .onFailure { onError(it.message ?: "无法导入训练模板。") }
    }
    fun createTemplate(name: String, ids: List<String>, onSaved: () -> Unit, onError: (String) -> Unit) = viewModelScope.launch {
        runCatching { repository.createTemplate(name, ids) }.onSuccess { onSaved() }.onFailure { onError(it.message ?: "创建模板失败。") }
    }
    fun deleteTemplate(id: String, onError: (String) -> Unit = {}) = viewModelScope.launch {
        runCatching { repository.deleteTemplate(id) }.onFailure { onError(it.message ?: "删除模板失败。") }
    }
    fun deleteWorkout(id: String, onDeleted: () -> Unit, onError: (String) -> Unit) = viewModelScope.launch {
        runCatching { repository.deleteWorkout(id) }
            .onSuccess { onDeleted() }
            .onFailure { onError(it.message ?: "删除训练失败。") }
    }
}

data class LibraryState(
    val exercises: List<ExerciseEntity> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val query: String = "",
    val muscle: String = "全部",
    val customName: String = "",
    val message: String? = null,
) {
    val muscles: List<String> get() = listOf("全部") + exercises.map { it.muscle }.distinct().sorted()
    val filtered: List<ExerciseEntity> get() = exercises.filter { item ->
        (muscle == "全部" || item.muscle == muscle) &&
            (query.isBlank() || listOf(item.nameZh, item.englishName, item.muscle, item.equipment, item.aliases)
                .any { it.contains(query.trim(), ignoreCase = true) })
    }.sortedWith(compareByDescending<ExerciseEntity> { it.id in favorites }.thenBy { it.nameZh })
}

class LibraryViewModel(private val repository: WorkoutRepository) : ViewModel() {
    private val local = MutableStateFlow(LibraryState())
    val state = combine(repository.exercises, repository.favoriteIds, local) { exercises, favorites, ui ->
        ui.copy(exercises = exercises, favorites = favorites.toSet())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryState())

    fun query(value: String) { local.value = local.value.copy(query = value) }
    fun muscle(value: String) { local.value = local.value.copy(muscle = value) }
    fun toggleFavorite(id: String) = viewModelScope.launch { repository.toggleFavorite(id) }
    fun addToWorkout(id: String, onAdded: () -> Unit = {}) = viewModelScope.launch {
        runCatching { repository.addExerciseToActive(id) }
            .onSuccess { onAdded() }
            .onFailure { local.value = local.value.copy(message = it.message ?: "添加动作失败。") }
    }
    fun clearMessage() { local.value = local.value.copy(message = null) }
    fun addCustom(name: String, muscle: String, equipment: String) = viewModelScope.launch {
        runCatching { repository.addCustomExercise(name, muscle, equipment) }
            .onSuccess { local.value = local.value.copy(message = "自定义动作已保存。") }
            .onFailure { local.value = local.value.copy(message = it.message ?: "保存失败。") }
    }
    fun deleteCustom(id: String, onError: (String) -> Unit = {}) = viewModelScope.launch {
        runCatching { repository.deleteCustomExercise(id) }
            .onFailure { onError("该动作可能已被训练记录或模板引用，无法删除。") }
    }
}

class WorkoutViewModel(private val repository: WorkoutRepository) : ViewModel() {
    val active = repository.activeWorkout.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val units = repository.profile.map { if (it?.units == "lb") "lb" else "kg" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "kg")
    private val _remainingSeconds = MutableStateFlow(0)
    val remainingSeconds = _remainingSeconds.asStateFlow()
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()
    private var timerJob: Job? = null
    private var notesJob: Job? = null
    private val setMutation = Mutex()
    private val completionOverrides = mutableMapOf<String, Long?>()

    init {
        viewModelScope.launch {
            active.collect { workout ->
                if (workout == null) {
                    timerJob?.cancel()
                    _remainingSeconds.value = 0
                } else restoreRestTimer(workout)
            }
        }
    }

    fun addSet(partId: String) = viewModelScope.launch {
        runCatching { repository.addSet(partId) }.onFailure { _events.emit(it.message ?: "添加训练组失败。") }
    }

    fun removeSet(id: String) = viewModelScope.launch { runCatching { repository.removeSet(id) }.onFailure { _events.emit(it.message ?: "删除训练组失败。") } }
    fun removeExercise(partId: String) = viewModelScope.launch { runCatching { repository.removeExerciseFromActive(partId) }.onFailure { _events.emit(it.message ?: "删除动作失败。") } }

    fun addExercise(id: String) = viewModelScope.launch {
        runCatching { repository.addExerciseToActive(id) }.onFailure { _events.emit(it.message ?: "添加动作失败。") }
    }

    fun updateSet(set: WorkoutSetEntity) = viewModelScope.launch {
        setMutation.withLock {
            val completedAt = if (completionOverrides.containsKey(set.id)) completionOverrides[set.id] else set.completedAt
            val updated = set.copy(completedAt = if (set.reps > 0) completedAt else null)
            runCatching { repository.updateSet(updated) }
                .onSuccess { completionOverrides[set.id] = updated.completedAt }
                .onFailure { _events.emit(it.message ?: "训练组保存失败。") }
        }
    }

    fun completeSet(set: WorkoutSetEntity, restSeconds: Int) = viewModelScope.launch {
        setMutation.withLock {
            val current = if (completionOverrides.containsKey(set.id)) completionOverrides[set.id] else set.completedAt
            if (current == null && set.reps <= 0) { _events.emit("次数需要大于 0。"); return@withLock }
            val completedAt = if (current == null) System.currentTimeMillis() else null
            runCatching { repository.updateSet(set.copy(completedAt = completedAt)) }
                .onSuccess {
                    completionOverrides[set.id] = completedAt
                    if (completedAt != null) startTimerUntil(completedAt + restSeconds.coerceAtLeast(0) * 1_000L)
                }
                .onFailure { _events.emit(it.message ?: "训练组保存失败。") }
        }
    }

    fun updateNotes(workoutId: String, notes: String) {
        notesJob?.cancel()
        notesJob = viewModelScope.launch {
            delay(350)
            runCatching { repository.updateWorkoutNotes(workoutId, notes) }
                .onFailure { _events.emit(it.message ?: "备注保存失败。") }
        }
    }

    fun saveNotesAndLeave(workoutId: String, notes: String, onSaved: () -> Unit) = viewModelScope.launch {
        notesJob?.cancel()
        runCatching { repository.updateWorkoutNotes(workoutId, notes) }
            .onSuccess { onSaved() }
            .onFailure { _events.emit(it.message ?: "备注保存失败。") }
    }

    fun finish(notes: String, onFinished: (Int) -> Unit) = viewModelScope.launch {
        val id = active.value?.workout?.id ?: return@launch
        notesJob?.cancel()
        runCatching {
            repository.updateWorkoutNotes(id, notes)
            repository.completeWorkout(id, notes)
        }
            .onSuccess { onFinished(it) }
            .onFailure { _events.emit(it.message ?: "结束训练失败。") }
    }

    fun discard(onDiscarded: () -> Unit) = viewModelScope.launch {
        val id = active.value?.workout?.id ?: return@launch
        runCatching { repository.abandonWorkout(id) }
            .onSuccess { onDiscarded() }
            .onFailure { _events.emit(it.message ?: "放弃训练失败。") }
    }

    private fun restoreRestTimer(workout: com.gradus.app.data.WorkoutWithDetails) {
        val latest = workout.exerciseParts.flatMap { part ->
            part.sets.mapNotNull { set -> set.completedAt?.let { it to part.part.restSeconds } }
        }.maxByOrNull { it.first }
        if (latest == null) {
            timerJob?.cancel()
            _remainingSeconds.value = 0
        } else startTimerUntil(latest.first + latest.second.coerceAtLeast(0) * 1_000L)
    }

    private fun startTimerUntil(endsAt: Long) {
        timerJob?.cancel()
        if (endsAt <= System.currentTimeMillis()) { _remainingSeconds.value = 0; return }
        timerJob = viewModelScope.launch {
            while (true) {
                val remain = ((endsAt - System.currentTimeMillis() + 999) / 1_000).toInt().coerceAtLeast(0)
                _remainingSeconds.value = remain
                if (remain == 0) break
                delay(250)
            }
        }
    }
}

class InsightsViewModel(private val repository: WorkoutRepository) : ViewModel() {
    private val _snapshot = MutableStateFlow<ProgressSnapshot?>(null)
    val snapshot = _snapshot.asStateFlow()
    private val _trainingInsights = MutableStateFlow<TrainingInsightsReport?>(null)
    val trainingInsights = _trainingInsights.asStateFlow()
    init {
        viewModelScope.launch {
            combine(repository.history, repository.xpTransactions) { history, _ -> history }.collectLatest { history ->
                _snapshot.value = repository.progressSnapshot()
                _trainingInsights.value = withContext(Dispatchers.Default) {
                    TrainingInsightsAnalyzer.analyze(history)
                }
            }
        }
    }
}

class ProfileViewModel(private val repository: WorkoutRepository) : ViewModel() {
    val profile = repository.profile.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileEntity())
    fun save(value: ProfileEntity, onSaved: () -> Unit = {}, onError: (String) -> Unit = {}) = viewModelScope.launch {
        runCatching { repository.saveProfile(value) }
            .onSuccess { onSaved() }
            .onFailure { onError(it.message ?: "资料保存失败。") }
    }
    fun exportJson(onReady: (String) -> Unit, onError: (String) -> Unit) = viewModelScope.launch {
        runCatching { repository.exportJson() }.onSuccess(onReady).onFailure { onError(it.message ?: "导出失败。") }
    }
}

class GradusViewModelFactory(application: Application) : ViewModelProvider.Factory {
    private val repository = (application as GradusApplication).repository

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(HomeViewModel::class.java) -> HomeViewModel(repository) as T
        modelClass.isAssignableFrom(TemplateOrderViewModel::class.java) -> TemplateOrderViewModel(repository) as T
        modelClass.isAssignableFrom(LibraryViewModel::class.java) -> LibraryViewModel(repository) as T
        modelClass.isAssignableFrom(WorkoutViewModel::class.java) -> WorkoutViewModel(repository) as T
        modelClass.isAssignableFrom(InsightsViewModel::class.java) -> InsightsViewModel(repository) as T
        modelClass.isAssignableFrom(ProfileViewModel::class.java) -> ProfileViewModel(repository) as T
        modelClass.isAssignableFrom(TrainingBackupViewModel::class.java) -> TrainingBackupViewModel(repository) as T
        else -> throw IllegalArgumentException("未知 ViewModel ${modelClass.name}")
    }
}
