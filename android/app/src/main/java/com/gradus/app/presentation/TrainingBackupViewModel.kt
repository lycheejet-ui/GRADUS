package com.gradus.app.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gradus.app.data.TrainingBackup
import com.gradus.app.data.TrainingBackupParser
import com.gradus.app.data.WorkoutRepository
import com.gradus.app.data.readTrainingBackup
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream

/** The parsed preview and exact source stay here across configuration changes. */
data class BackupUiState(
    val busy: Boolean = false,
    val exportRequested: Boolean = false,
    val preview: TrainingBackup? = null,
    val message: String? = null,
)

class TrainingBackupViewModel(private val repository: WorkoutRepository) : ViewModel() {
    private val _state = MutableStateFlow(BackupUiState())
    val state = _state.asStateFlow()
    private var pendingExport: String? = null
    private var pendingImport: String? = null

    fun clearMessage() { _state.value = _state.value.copy(message = null) }

    fun prepareExport() {
        if (_state.value.busy || _state.value.preview != null) return
        _state.value = BackupUiState(busy = true)
        viewModelScope.launch {
            try {
                pendingExport = withContext(Dispatchers.IO) { repository.exportJson() }
                _state.value = BackupUiState(busy = true, exportRequested = true)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                _state.value = BackupUiState(message = "无法准备备份，请重试。")
            }
        }
    }

    fun exportPickerLaunched() { _state.value = _state.value.copy(exportRequested = false) }

    fun writeExport(openOutput: (() -> OutputStream?)?) {
        if (openOutput == null) {
            pendingExport = null
            _state.value = BackupUiState(message = "已取消导出。")
            return
        }
        val json = pendingExport
        _state.value = BackupUiState(busy = true)
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    requireNotNull(json)
                    (openOutput() ?: error("Output unavailable")).use { it.write(json.toByteArray(Charsets.UTF_8)) }
                }
                _state.value = BackupUiState(message = "训练备份已保存为 JSON。")
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                _state.value = BackupUiState(message = "备份保存失败，请重新选择可写入的位置。")
            } finally {
                pendingExport = null
            }
        }
    }

    fun previewImport(openInput: () -> InputStream?) {
        if (_state.value.busy || _state.value.preview != null) return
        _state.value = BackupUiState(busy = true)
        viewModelScope.launch {
            try {
                val (json, backup) = withContext(Dispatchers.IO) {
                    val source = (openInput() ?: error("Input unavailable")).use(::readTrainingBackup)
                    source to TrainingBackupParser.parse(source)
                }
                pendingImport = json
                _state.value = BackupUiState(preview = backup)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                pendingImport = null
                val message = if (error is IllegalArgumentException) error.message else null
                _state.value = BackupUiState(message = message ?: "无法读取备份，请重新选择文件。")
            }
        }
    }

    fun cancelImport() {
        if (_state.value.busy) return
        pendingImport = null
        _state.value = BackupUiState()
    }

    fun restore() {
        if (_state.value.busy || _state.value.preview == null) return
        val json = pendingImport ?: return
        _state.value = _state.value.copy(busy = true)
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { repository.restoreJson(json) }
                pendingImport = null
                _state.value = BackupUiState(message = "备份已恢复，训练、模板和个人资料已更新。")
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                pendingImport = null
                _state.value = BackupUiState(message = "恢复失败，原有数据已保留。请检查备份后重试。")
            }
        }
    }
}
