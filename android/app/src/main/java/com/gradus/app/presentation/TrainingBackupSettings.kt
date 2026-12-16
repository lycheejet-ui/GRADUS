package com.gradus.app.presentation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gradus.app.data.WorkoutEntity
import com.gradus.app.ui.theme.GradusCard
import com.gradus.app.ui.theme.GradusDimensions
import com.gradus.app.ui.theme.SectionTitle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun TrainingBackupSettings(vm: TrainingBackupViewModel, onMessage: (String) -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        vm.writeExport(uri?.let { { context.contentResolver.openOutputStream(it, "wt") } })
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.previewImport { context.contentResolver.openInputStream(uri) }
    }
    LaunchedEffect(state.exportRequested) {
        if (state.exportRequested) {
            vm.exportPickerLaunched()
            exportLauncher.launch("gradus-backup-${LocalDate.now()}.json")
        }
    }
    LaunchedEffect(state.message) {
        state.message?.let {
            vm.clearMessage()
            onMessage(it)
        }
    }
    GradusCard {
        SectionTitle("隐私与数据")
        Text("训练资料保存在此设备。备份包含训练、模板、收藏和个人资料，不包含 AI 凭证。", color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (state.busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        OutlinedButton(
            enabled = !state.busy && state.preview == null,
            onClick = vm::prepareExport,
            modifier = Modifier.fillMaxWidth().height(GradusDimensions.buttonHeight),
        ) { Text("导出训练备份 JSON") }
        OutlinedButton(
            enabled = !state.busy && state.preview == null,
            onClick = { importLauncher.launch(arrayOf("application/json", "text/*", "application/octet-stream")) },
            modifier = Modifier.fillMaxWidth().height(GradusDimensions.buttonHeight),
        ) { Text("从 JSON 恢复备份") }
        Text("选择文件后会先显示内容摘要。确认恢复将替换本机训练数据，建议先导出当前备份。仅支持 Android 版 GRADUS-JSON v1，文件上限 10 MB。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    state.preview?.let { backup ->
        val exportedAt = Instant.parse(backup.exportedAt).atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
        AlertDialog(
            onDismissRequest = vm::cancelImport,
            title = { Text("恢复备份并替换本机数据？") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("备份时间：$exportedAt")
                    Text("已完成训练：${backup.workouts.count { it.status == WorkoutEntity.STATUS_COMPLETED }} 次")
                    Text("进行中训练：${backup.workouts.count { it.status == WorkoutEntity.STATUS_ACTIVE }} 次")
                    Text("模板：${backup.templates.size} 个 · 训练组：${backup.sets.size} 组")
                    Text("收藏：${backup.favorites.size} 个 · 自定义动作：${backup.exercises.count { it.isCustom }} 个")
                    Text("经验：${backup.xpTransactions.sumOf { it.amount }} XP")
                    Text("当前训练、模板、收藏、经验、成就和个人资料将被备份中的内容替换。AI 服务设置与凭证保留。", color = MaterialTheme.colorScheme.error)
                    if (state.busy) Text("正在恢复，请稍候…")
                }
            },
            confirmButton = { Button(onClick = vm::restore, enabled = !state.busy) { Text("确认替换并恢复") } },
            dismissButton = { TextButton(onClick = vm::cancelImport, enabled = !state.busy) { Text("取消") } },
        )
    }
}
