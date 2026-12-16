package com.gradus.app.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gradus.app.data.WorkoutRepository

@Composable
fun AiCoachScreen(repository: WorkoutRepository, modifier: Modifier = Modifier, initialTask: CoachTask? = null) {
    val context = LocalContext.current.applicationContext
    val factory = remember(repository, context) { AiCoachViewModel.Factory(context, repository) }
    val coachViewModel: AiCoachViewModel = viewModel(factory = factory)
    LaunchedEffect(initialTask) { initialTask?.let(coachViewModel::selectTask) }
    AiCoachScreen(viewModel = coachViewModel, modifier = modifier)
}

@Composable
fun AiCoachScreen(viewModel: AiCoachViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showSettings by remember { mutableStateOf(false) }
    // Credentials remain transient UI memory and never enter saved state or conversation messages.
    var keyDraft by remember { mutableStateOf("") }
    val busy = state.preparing || state.sending

    Column(modifier = modifier.verticalScroll(rememberScrollState()).imePadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("AI COACH", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Text("让训练数据变成下一步", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("根据你本次授权的资料分析训练。所有 AI 请求都由你确认发送。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        CoachCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(state.config.providerName, fontWeight = FontWeight.SemiBold)
                    Text(state.config.model, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(if (state.hasCredential) "API Key 已安全保存" else "请先配置 API Key", style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = { showSettings = !showSettings }, enabled = !busy) { Text(if (showSettings) "收起设置" else "服务设置") }
            }
            if (showSettings) {
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = state.config.providerName,
                    onValueChange = { viewModel.updateConfig(state.config.copy(providerName = it.take(40))) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("服务名称") },
                    enabled = !busy,
                    singleLine = true,
                )
                OutlinedTextField(
                    value = state.config.baseUrl,
                    onValueChange = { viewModel.updateConfig(state.config.copy(baseUrl = it.take(500))) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    label = { Text("HTTPS Base URL") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    enabled = !busy,
                    singleLine = true,
                )
                OutlinedTextField(
                    value = state.config.model,
                    onValueChange = { viewModel.updateConfig(state.config.copy(model = it.take(100))) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    label = { Text("模型名称") },
                    enabled = !busy,
                    singleLine = true,
                )
                OutlinedTextField(
                    value = keyDraft,
                    onValueChange = { keyDraft = it.take(8_192) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    label = { Text(if (state.hasCredential) "替换 API Key，留空保留现有密钥" else "API Key") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    enabled = !busy,
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { viewModel.saveSettings(keyDraft); keyDraft = "" }, enabled = !busy) { Text("保存设置") }
                    if (state.hasCredential) TextButton(onClick = viewModel::clearCredential, enabled = !busy) { Text("移除密钥") }
                }
                Text("密钥使用 Android Keystore 加密，密文保存在应用私有目录中，不包含在训练数据导出文件里。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CoachTask.entries.forEach { task -> FilterChip(selected = state.task == task, onClick = { viewModel.selectTask(task) }, label = { Text(task.label) }, enabled = !busy) }
        }

        CoachCard {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(if (state.task.requiresTrainingContext) "授权训练数据" else "授权训练数据（可选）", fontWeight = FontWeight.SemiBold)
                    Text(state.task.contextDescription, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = state.includeTrainingContext, onCheckedChange = viewModel::setTrainingContext, enabled = !busy)
            }
        }

        if (state.messages.isEmpty()) {
            CoachCard {
                Text("从一个具体问题开始", fontWeight = FontWeight.SemiBold)
                Text("例如询问动作替换，或授权近期训练后进行复盘。数据不足时，教练会说明需要补充的信息。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        state.messages.forEach { item ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = if (item.isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (item.isUser) "我的问题" else "Gradus 教练", fontWeight = FontWeight.SemiBold)
                    Text(item.text, style = MaterialTheme.typography.bodyMedium)
                    if (item.planSuggestion != null) {
                        OutlinedButton(
                            onClick = { viewModel.preparePlanImport(item.id) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = item.importedTemplateId == null && state.importingPlanMessageId == null,
                        ) {
                            Text(
                                when {
                                    item.importedTemplateId != null -> "已保存为训练模板"
                                    state.importingPlanMessageId == item.id -> "正在保存模板…"
                                    else -> "查看并确认保存为模板"
                                },
                            )
                        }
                    }
                }
            }
        }
        state.notice?.let { notice ->
            CoachCard {
                Text(notice, style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = viewModel::clearNotice) { Text("知道了") }
            }
        }
        OutlinedTextField(
            value = state.question,
            onValueChange = viewModel::updateQuestion,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("想了解什么训练问题") },
            enabled = !busy,
            minLines = 3,
            maxLines = 8,
        )
        if (state.sending) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator()
                TextButton(onClick = viewModel::cancelRequest) { Text("取消请求") }
            }
        } else {
            Button(onClick = viewModel::prepareSend, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = !state.preparing && state.question.isNotBlank()) {
                Text(if (state.preparing) "正在准备本次摘要" else "查看并确认发送")
            }
        }
        Text("AI 建议需要你结合自身情况判断。请求失败不会影响本地训练记录。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
    }

    val planImportPreview = state.planImportPreviewMessageId?.let { id ->
        state.messages.firstOrNull { it.id == id && it.planSuggestion != null }
    }
    planImportPreview?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::dismissPlanImportPreview,
            title = { Text("保存为训练模板") },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("确认后会把这份建议加入本机训练模板。各动作的组数、次数、重量和休息时间会一并保存。")
                    Text(message.text, style = MaterialTheme.typography.bodySmall)
                    Text("模板重量以 kg 保存。训练时请按实际能力调整。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                Button(onClick = viewModel::confirmPlanImport, enabled = state.importingPlanMessageId == null) {
                    Text("确认保存模板")
                }
            },
            dismissButton = { TextButton(onClick = viewModel::dismissPlanImportPreview) { Text("暂不保存") } },
        )
    }

    state.sendPreview?.let { preview ->
        AlertDialog(
            onDismissRequest = viewModel::dismissPreview,
            title = { Text("确认本次 AI 请求") },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("发送至 " + preview.destination)
                    Text("模型 " + preview.model)
                    Text(preview.question, fontWeight = FontWeight.SemiBold)
                    Text(preview.dataPreview, style = MaterialTheme.typography.bodySmall)
                    Text("确认后会将以上内容发送至所选服务，并可能产生 API 费用。", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { Button(onClick = viewModel::confirmSend) { Text("确认发送") } },
            dismissButton = { TextButton(onClick = viewModel::dismissPreview) { Text("返回编辑") } },
        )
    }
}

@Composable
private fun CoachCard(content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}
