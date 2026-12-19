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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import com.gradus.app.ui.theme.GradusDimensions
import kotlinx.coroutines.flow.collect

@Composable
fun AiCoachScreen(
    repository: WorkoutRepository,
    modifier: Modifier = Modifier,
    initialTask: CoachTask? = null,
    onTemplateSaved: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current.applicationContext
    val factory = remember(repository, context) { AiCoachViewModel.Factory(context, repository) }
    val coachViewModel: AiCoachViewModel = viewModel(factory = factory)
    LaunchedEffect(initialTask) { initialTask?.let(coachViewModel::initializeTask) }
    AiCoachScreen(viewModel = coachViewModel, modifier = modifier, onTemplateSaved = onTemplateSaved)
}

@Composable
fun AiCoachScreen(
    viewModel: AiCoachViewModel,
    modifier: Modifier = Modifier,
    onTemplateSaved: ((String) -> Unit)? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel, onTemplateSaved) {
        if (onTemplateSaved != null) viewModel.savedTemplateIds.collect(onTemplateSaved)
    }
    var showSettings by remember { mutableStateOf(false) }
    // Credentials remain transient UI memory and never enter saved state or conversation messages.
    var keyDraft by remember { mutableStateOf("") }
    val busy = state.busy

    Column(modifier = modifier.verticalScroll(rememberScrollState()).imePadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("AI COACH", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Text("让训练数据变成下一步", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            if (state.task == CoachTask.PLAN_GENERATION) "选今天训练的部位，AI会结合你授权的资料直接生成动作和起始重量。"
            else "输入问题后即可发送。开启训练数据授权后，会自动附带本次分析所需的训练摘要。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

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
                    Text(
                        if (state.task == CoachTask.PLAN_GENERATION) "参考训练记录，估算起始重量"
                        else if (state.task.requiresTrainingContext) "授权训练数据" else "授权训练数据（可选）",
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (state.task == CoachTask.PLAN_GENERATION) "开启后会发送近 30 天训练摘要，帮助 AI 参考你实际完成的重量；关闭时从不读取训练记录。"
                        else state.task.contextDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = state.includeTrainingContext, onCheckedChange = viewModel::setTrainingContext, enabled = !busy)
            }
        }
        if (state.task == CoachTask.PLAN_GENERATION) {
            CoachCard {
                Text("今天想练哪里？", fontWeight = FontWeight.SemiBold)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    aiPlanFocusOptions.forEach { focus ->
                        FilterChip(
                            selected = state.selectedPlanFocus == focus,
                            onClick = { viewModel.selectPlanFocus(focus) },
                            label = { Text(focus) },
                            enabled = !busy,
                        )
                    }
                }
                Text("选择肌群后，教练会直接给出一组可勾选的动作。没有训练记录时，重量先留给你选择；填写的体重不会被当作力量水平。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("根据我的资料推荐", fontWeight = FontWeight.SemiBold)
                        Text("开启后会发送已保存的训练目标、每周频率、体重、单位和收藏动作；关闭时不会读取。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = state.includeProfileContext, onCheckedChange = viewModel::setProfileContext, enabled = !busy)
                }
                if (state.preparing || state.sending) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator()
                        Text(if (state.preparing) "正在整理已授权资料…" else "教练正在生成方案…")
                        TextButton(onClick = viewModel::cancelRequest) { Text("取消") }
                    }
                } else {
                    Button(
                        onClick = viewModel::generatePlan,
                        modifier = Modifier.fillMaxWidth().heightIn(min = GradusDimensions.buttonHeight),
                        shape = RoundedCornerShape(GradusDimensions.buttonRadius),
                        enabled = !busy && state.selectedPlanFocus != null,
                    ) {
                        Text(if (state.messages.any { it.planSuggestion != null }) "重新生成方案" else "生成训练选项")
                    }
                }
            }
        }

        if (state.messages.isEmpty() && state.task != CoachTask.PLAN_GENERATION) {
            CoachCard {
                Text("从一个具体问题开始", fontWeight = FontWeight.SemiBold)
                Text("例如询问动作替换，或授权近期训练后进行复盘。数据不足时，教练会说明需要补充的信息。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        state.messages.forEach { item ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = if (item.isUser) RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp) else RoundedCornerShape(22.dp, 22.dp, 22.dp, 6.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (item.isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    contentColor = if (item.isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                ),
                border = if (item.isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        when {
                            item.isUser && state.task == CoachTask.PLAN_GENERATION -> "我的选择"
                            item.isUser -> "我的问题"
                            item.planSuggestion != null -> item.planSuggestion.name
                            else -> "Gradus 教练"
                        },
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (item.text.isNotBlank()) Text(item.text, style = MaterialTheme.typography.bodyMedium)
                    if (item.planSuggestion != null) {
                        item.planSuggestion.exercises.forEach { exercise ->
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Checkbox(
                                    checked = exercise.selected,
                                    onCheckedChange = { viewModel.setPlanExerciseSelected(item.id, exercise.exerciseId, it) },
                                    enabled = item.importedTemplateId == null && state.importingPlanMessageId == null,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(exercise.nameZh, fontWeight = FontWeight.SemiBold)
                                    Text("${exercise.sets} 组 × ${exercise.reps} 次 · 休息 ${exercise.restSeconds} 秒", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("重量", style = MaterialTheme.typography.bodySmall)
                                TextButton(
                                    onClick = { viewModel.adjustPlanExerciseWeight(item.id, exercise.exerciseId, -2.5) },
                                    enabled = exercise.selected && item.importedTemplateId == null && state.importingPlanMessageId == null && exercise.weightKg > 0.0,
                                ) { Text("−") }
                                Text("${exercise.weightKg} kg", style = MaterialTheme.typography.titleSmall)
                                TextButton(
                                    onClick = { viewModel.adjustPlanExerciseWeight(item.id, exercise.exerciseId, 2.5) },
                                    enabled = exercise.selected && item.importedTemplateId == null && state.importingPlanMessageId == null && exercise.weightKg < 1_000.0,
                                ) { Text("＋") }
                            }
                        }
                        Text("重量以 kg 保存；0 kg 表示自重或待选重量。开始后可在训练中继续调整。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(
                            onClick = { viewModel.confirmPlanImport(item.id) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = item.importedTemplateId == null && state.importingPlanMessageId == null && item.planSuggestion.exercises.any { it.selected },
                        ) {
                            Text(when {
                                item.importedTemplateId != null -> "已加入训练"
                                state.importingPlanMessageId == item.id -> "正在准备训练…"
                                else -> "按所选动作和重量开始训练"
                            })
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
        if (state.task != CoachTask.PLAN_GENERATION) {
            OutlinedTextField(
                value = state.question,
                onValueChange = viewModel::updateQuestion,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("想了解什么训练问题") },
                enabled = !busy,
                minLines = 3,
                maxLines = 8,
            )
            if (state.preparing || state.sending) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator()
                    Text(if (state.preparing) "正在准备训练摘要…" else "教练正在回复…")
                    TextButton(onClick = viewModel::cancelRequest) { Text("取消请求") }
                }
            } else {
                Button(
                    onClick = viewModel::send,
                    modifier = Modifier.fillMaxWidth().heightIn(min = GradusDimensions.buttonHeight),
                    shape = RoundedCornerShape(GradusDimensions.buttonRadius),
                    enabled = !busy && state.question.isNotBlank(),
                ) {
                    Text("发送")
                }
            }
        }
        Text("AI 建议需要你结合自身情况判断。请求失败不会影响本地训练记录。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
    }

}

@Composable
private fun CoachCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(GradusDimensions.card),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}
