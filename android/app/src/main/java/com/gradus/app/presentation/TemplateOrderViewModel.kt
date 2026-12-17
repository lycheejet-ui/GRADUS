package com.gradus.app.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gradus.app.data.WorkoutRepository
import com.gradus.app.data.WorkoutTemplateWithExercises
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class TemplateOrderState(
    val loading: Boolean = true,
    val template: WorkoutTemplateWithExercises? = null,
    val orderedPartIds: List<String> = emptyList(),
    val saving: Boolean = false,
    val saved: Boolean = false,
    val error: String? = null,
) {
    val changed: Boolean get() = template?.exercises?.sortedBy { it.part.position }?.map { it.part.id }
        ?.let { it != orderedPartIds } ?: false
}

class TemplateOrderViewModel(private val repository: WorkoutRepository) : ViewModel() {
    private val _state = MutableStateFlow(TemplateOrderState())
    val state = _state.asStateFlow()
    private var templateId: String? = null

    fun load(id: String) {
        if (templateId == id) return
        templateId = id
        _state.value = TemplateOrderState()
        viewModelScope.launch {
            try {
                val template = repository.getTemplate(id) ?: error("找不到这个训练模板，请返回模板列表。")
                _state.value = TemplateOrderState(loading = false, template = template,
                    orderedPartIds = template.exercises.sortedBy { it.part.position }.map { it.part.id })
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                _state.value = TemplateOrderState(loading = false, error = error.message ?: "无法读取模板，请重试。")
            }
        }
    }

    fun retry() {
        val id = templateId ?: return
        templateId = null
        load(id)
    }

    fun move(partId: String, offset: Int) {
        val current = _state.value
        if (current.loading || current.saving || offset !in listOf(-1, 1)) return
        val index = current.orderedPartIds.indexOf(partId)
        val destination = index + offset
        if (index < 0 || destination !in current.orderedPartIds.indices) return
        val reordered = current.orderedPartIds.toMutableList().apply { add(destination, removeAt(index)) }
        _state.value = current.copy(orderedPartIds = reordered, error = null)
    }

    fun savedNavigationHandled() { _state.value = _state.value.copy(saved = false) }

    fun save() {
        val current = _state.value
        val template = current.template ?: return
        val id = template.template.id
        if (current.loading || current.saving || !current.changed) return
        _state.value = current.copy(saving = true, error = null)
        viewModelScope.launch {
            try {
                repository.reorderTemplateExercises(id, current.orderedPartIds)
                val itemsById = template.exercises.associateBy { it.part.id }
                val savedTemplate = template.copy(exercises = current.orderedPartIds.mapIndexed { index, partId ->
                    val item = itemsById.getValue(partId)
                    item.copy(part = item.part.copy(position = index))
                })
                _state.value = current.copy(template = savedTemplate, saving = false, saved = true)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                _state.value = current.copy(saving = false, error = error.message ?: "顺序保存失败，请重试。")
            }
        }
    }
}
