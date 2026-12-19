package com.gradus.app.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gradus.app.ai.CoachTask
import com.gradus.app.data.ProfileEntity
import com.gradus.app.data.WorkoutWithDetails
import com.gradus.app.domain.experienceLevel
import com.gradus.app.domain.isValidSet
import com.gradus.app.domain.localDate
import com.gradus.app.ui.theme.*
import kotlinx.coroutines.launch
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

private val rankNames = listOf("Initiate", "Foundation", "Climber", "Ascender", "Vanguard", "Titan", "Apex")
private val rankRoman = listOf("I", "II", "III", "IV", "V", "VI", "VII")

@Composable
fun RanksContent(insights: InsightsViewModel, home: HomeViewModel) {
    val snapshot by insights.snapshot.collectAsStateWithLifecycle()
    val state by home.state.collectAsStateWithLifecycle()
    val level = experienceLevel(state.totalXp)
    val i = (level.level - 1).coerceIn(rankNames.indices)
    ProgressColumn {
        PageHeading("RANKS", "训练经验等级")
        GradusCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("RANK ${rankRoman[i]} · ${rankNames[i]}${if (level.level > rankNames.size) "+" else ""}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text("Lv ${level.level}", style = MaterialTheme.typography.headlineLarge)
                }
                HexRankBadge(label = rankRoman[i], size = 54.dp)
            }
            Text("等级由累计训练 XP 计算。XP 表示训练经验，不代表力量排名。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            StepBars(progress = level.progress.toFloat(), count = 12, height = 38.dp, description = "经验等级进度")
            Text("${level.currentLevelXp} / ${level.nextLevelXp} XP · 距下一级 ${level.nextLevelXp - level.currentLevelXp} XP", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        GradusCard {
            SectionTitle("力量排名", detail = "当前不可用")
            Text("训练数据保存在本机。当前没有其他训练者的可比较数据，因此无法计算力量名次。个人最佳会显示你自己的力量进步。", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        GradusCard {
            SectionTitle("经验等级路线")
            StepLadderBars(currentLevel = level.level, totalLevels = rankNames.size)
            rankNames.forEachIndexed { index, name ->
                if (index > 0) Divider()
                Row(Modifier.fillMaxWidth().heightIn(min = GradusDimensions.minimumTouchTarget), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${rankRoman[index]}  $name", color = if (level.level == index + 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                    Text(when { level.level == index + 1 -> "当前"; level.level > index + 1 -> "已达成"; else -> "未解锁" }, color = if (level.level > index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        val data = snapshot
        if (data == null) GradusCard { EmptyState("正在整理训练记录", "载入个人最佳、连续训练和成就数据。") }
        else {
            GradusCard {
                SectionTitle("连续训练", detail = "来自已完成记录")
                Row(horizontalArrangement = Arrangement.spacedBy(GradusDimensions.gap)) {
                    Metric(data.currentStreak.toString(), "当前连续", Modifier.weight(1f)); Metric(data.bestStreak.toString(), "最长连续", Modifier.weight(1f)); Metric(data.completedWorkouts.size.toString(), "完成训练", Modifier.weight(1f))
                }
                Text("连续记录按训练日累积，允许中间休息两天。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            GradusCard {
                SectionTitle("个人最佳", detail = "${data.personalRecords.size} 个动作")
                if (data.personalRecords.isEmpty()) EmptyState("还没有个人最佳", "完成一组有效训练后，这里会显示估算 1RM。")
                else data.personalRecords.take(8).forEachIndexed { index, row ->
                    if (index > 0) Divider()
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) { Text(row.first.nameZh); Text(row.first.muscle, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        Text("${formatWeight(userWeight(row.second, state.profile.units))} ${state.profile.units} 估算 1RM", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            GradusCard {
                SectionTitle("成就", detail = "${data.achievements.count { it.unlocked }} / ${data.achievements.size}")
                data.achievements.forEachIndexed { index, achievement ->
                    if (index > 0) Divider()
                    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(achievement.title); Text(if (achievement.unlocked) "已达成" else "${achievement.progress} / ${achievement.target}", color = if (achievement.unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) }
                        Text(achievement.detail, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        data.unlockedAt[achievement.id]?.let { Text("解锁于 ${dateText(it)}", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        }
    }
}

@Composable
fun InsightsContent(vm: InsightsViewModel, onCoachTask: (CoachTask) -> Unit = {}) {
    val snapshot by vm.snapshot.collectAsStateWithLifecycle()
    val insights by vm.trainingInsights.collectAsStateWithLifecycle()
    ProgressColumn {
        PageHeading("INSIGHTS", "本机训练数据")
        val data = snapshot
        if (data == null) GradusCard { EmptyState("正在载入洞察", "训练数据准备好后会显示近七天统计。") }
        else {
            val recent = recentWorkouts(data.completedWorkouts)
            GradusCard {
                SectionTitle("近七天训练量", detail = "${recent.size} 次训练")
                Text("${formatInteger(data.recentDailyVolumeKg.sum())} kg", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                VolumeChart(data.recentDailyVolumeKg)
                Text("按已完成的有效组计算。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            GradusCard {
                SectionTitle("训练概况")
                Row(horizontalArrangement = Arrangement.spacedBy(GradusDimensions.gap)) { Metric(recent.size.toString(), "近七天次数", Modifier.weight(1f)); Metric(data.personalRecords.size.toString(), "累计动作 PR", Modifier.weight(1f)); Metric(data.currentStreak.toString(), "当前连续", Modifier.weight(1f)) }
                Text("累计训练量 ${formatInteger(data.totalVolumeKg)} kg", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            GradusCard {
                SectionTitle("近七天肌群训练量")
                val muscles = recent.flatMap { it.exerciseParts.mapNotNull { p -> val v = p.sets.filter { s -> s.completedAt != null && isValidSet(s.weightKg, s.reps) }.sumOf { s -> s.weightKg * s.reps }; p.exercise?.muscle?.takeIf { v > 0 }?.let { it to v } } }.groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }.toList().sortedByDescending { it.second }.take(5)
                if (muscles.isEmpty()) EmptyState("暂无肌群数据", "完成有效训练组后，这里会显示近七天肌群训练量。")
                else { val max = muscles.maxOf { it.second }.coerceAtLeast(1.0); muscles.forEach { (muscle, volume) -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Text(muscle, Modifier.width(44.dp)); ProgressTrack(volume / max, Modifier.weight(1f)); Text("${formatInteger(volume)} kg", color = MaterialTheme.colorScheme.onSurfaceVariant) } } }
            }
            val report = insights
            if (report == null) GradusCard { EmptyState("正在整理训练趋势", "分析只使用本机已完成的训练记录。") }
            else {
                GradusCard {
                    SectionTitle("本周与上周同期", detail = "${report.currentWeek.sessions} 次训练 · ${report.currentWeek.workingSets} 个训练组")
                    Text("本周训练量 ${formatInteger(report.currentWeek.volumeKg)} kg", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    Text("上周同期 ${report.comparablePreviousPeriod.sessions} 次训练 · ${report.comparablePreviousPeriod.workingSets} 个训练组 · ${formatInteger(report.comparablePreviousPeriod.volumeKg)} kg", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val change = report.volumeChangePercent
                    Text(
                        change?.let { "训练量较上周同期${if (it >= 0) "增加" else "减少"} ${kotlin.math.abs(it)}%" }
                            ?: "上周同期没有训练量记录，暂时无法计算变化。",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text("周区间按本机日期计算，只统计已完成的有效组。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = { onCoachTask(CoachTask.WEEKLY_REPORT) }, modifier = Modifier.fillMaxWidth()) { Text("让 AI 生成训练周报") }
                    OutlinedButton(onClick = { onCoachTask(CoachTask.POST_WORKOUT_REVIEW) }, modifier = Modifier.fillMaxWidth()) { Text("复盘最近一次训练") }
                }
                GradusCard {
                    SectionTitle("近八周训练趋势", detail = "本周为进行中区间")
                    val maxVolume = report.recentWeeks.maxOfOrNull { it.volumeKg }?.coerceAtLeast(1.0) ?: 1.0
                    report.recentWeeks.forEach { week ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(week.startDate.format(DateTimeFormatter.ofPattern("M/d")), Modifier.width(42.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                ProgressTrack(week.volumeKg / maxVolume)
                                Text("${week.sessions} 次 · ${week.workingSets} 组", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("${formatInteger(week.volumeKg)} kg", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (report.exerciseTrends.isNotEmpty()) {
                        Divider()
                        SectionTitle("动作周间表现变化")
                        report.exerciseTrends.take(5).forEach { trend ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(trend.exerciseName)
                                    Text("训练组 ${trend.previousWorkingSets} → ${trend.currentWorkingSets}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("估算 1RM ${if (trend.changeKg >= 0) "+" else ""}${trend.changeKg} kg", color = if (trend.changeKg >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    OutlinedButton(onClick = { onCoachTask(CoachTask.TREND_ANALYSIS) }, modifier = Modifier.fillMaxWidth()) { Text("让 AI 分析长期趋势") }
                }
                GradusCard {
                    SectionTitle("训练记录核对", detail = "${report.anomalies.size} 条提示")
                    if (report.anomalies.isEmpty()) EmptyState("暂未发现明显异常", "只有满足历史对比条件的记录才会提示核对。")
                    else report.anomalies.take(5).forEachIndexed { index, anomaly ->
                        if (index > 0) Divider()
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(anomaly.title, style = MaterialTheme.typography.titleSmall)
                            Text(anomaly.evidence, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text("这些只是根据历史记录生成的核对提示，不会自动修改训练数据。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { onCoachTask(CoachTask.ANOMALY_SCAN) }, modifier = Modifier.fillMaxWidth()) { Text("让 AI 检查异常记录") }
                }
            }
        }
    }
}

@Composable
fun HistoryContent(vm: HomeViewModel, onBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val units = if (state.profile.units == "lb") "lb" else "kg"
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var expanded by remember { mutableStateOf(setOf<String>()) }
    var pendingDeletion by remember { mutableStateOf<WorkoutWithDetails?>(null) }
    var deleting by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        ProgressColumn {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("返回") }
                Text("训练历史", style = MaterialTheme.typography.headlineMedium)
            }
            if (state.history.isEmpty()) GradusCard {
                EmptyState("还没有训练记录", "完成一次有效训练后，动作与组数据会显示在这里。")
            }
            else state.history.forEach { row ->
                val id = row.workout.id
                val open = id in expanded
                val at = row.workout.completedAt ?: row.workout.startedAt
                val validSets = row.exerciseParts.flatMap { it.sets }
                    .filter { it.completedAt != null && isValidSet(it.weightKg, it.reps) }
                val volume = validSets.sumOf { it.weightKg * it.reps }
                GradusCard {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = GradusDimensions.minimumTouchTarget)
                            .clickable { expanded = if (open) expanded - id else expanded + id },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(row.workout.title, style = MaterialTheme.typography.titleMedium)
                            Text(dateText(at), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(if (open) "收起" else "查看", color = MaterialTheme.colorScheme.primary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(GradusDimensions.gap)) {
                        Metric(row.exerciseParts.size.toString(), "动作")
                        Metric(validSets.size.toString(), "有效组")
                        Metric("${formatInteger(userWeight(volume, units))} $units", "训练量")
                    }
                    Text("用时 ${((at - row.workout.startedAt).coerceAtLeast(0) / 60000)} 分钟", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (open) {
                        HorizontalDivider()
                        row.exerciseParts.sortedBy { it.part.position }.forEach { part ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(part.exercise?.nameZh ?: "已删除动作")
                                part.sets.sortedBy { it.position }.forEach { set ->
                                    val valid = set.completedAt != null && isValidSet(set.weightKg, set.reps)
                                    val kind = when (set.kind) { "warmup" -> "热身组"; "failure" -> "力竭组"; else -> "工作组" }
                                    Text(
                                        "${set.position}. $kind  ${formatWeight(userWeight(set.weightKg, units))} $units × ${set.reps} 次 · ${if (valid) "已完成" else "未完成"}",
                                        color = if (valid) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        TextButton(
                            onClick = { pendingDeletion = row },
                            enabled = !deleting,
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        ) { Text("删除这次训练") }
                    }
                    if (row.workout.notes.isNotBlank()) Text("备注：${row.workout.notes}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
    pendingDeletion?.let { row ->
        AlertDialog(
            onDismissRequest = { if (!deleting) pendingDeletion = null },
            title = { Text("删除这次训练？") },
            text = { Text("将删除「${row.workout.title}」及其训练组和 XP，训练统计与成就会重新计算。此操作无法撤销，建议先导出备份。") },
            confirmButton = {
                TextButton(
                    enabled = !deleting,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        deleting = true
                        vm.deleteWorkout(row.workout.id, onDeleted = {
                            deleting = false
                            pendingDeletion = null
                            expanded = expanded - row.workout.id
                            scope.launch { snackbar.showSnackbar("训练已删除，统计与成就已更新。") }
                        }, onError = { message ->
                            deleting = false
                            pendingDeletion = null
                            scope.launch { snackbar.showSnackbar(message) }
                        })
                    },
                ) { Text(if (deleting) "正在删除…" else "确认删除") }
            },
            dismissButton = { TextButton(enabled = !deleting, onClick = { pendingDeletion = null }) { Text("取消") } },
        )
    }
}

@Composable
fun ProfileContent(vm: ProfileViewModel, backupVm: TrainingBackupViewModel) {
    val storedProfile by vm.profile.collectAsStateWithLifecycle()
    val profile = storedProfile ?: ProfileEntity()
    val scope = rememberCoroutineScope(); val snack = remember { SnackbarHostState() }
    var name by remember { mutableStateOf(profile.displayName) }; var goal by remember { mutableStateOf(profile.goal) }; var target by remember { mutableIntStateOf(profile.weeklyTarget.coerceIn(2, 6)) }; var weight by remember { mutableStateOf("") }; var units by remember { mutableStateOf(if (profile.units == "lb") "lb" else "kg") }; var dark by remember { mutableStateOf(profile.darkTheme) }
    LaunchedEffect(profile) { name = profile.displayName; goal = profile.goal; target = profile.weeklyTarget.coerceIn(2, 6); units = if (profile.units == "lb") "lb" else "kg"; weight = profile.bodyWeightKg?.let { formatWeight(userWeight(it, units)) }.orEmpty(); dark = profile.darkTheme }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(PaddingValues(GradusDimensions.page, 20.dp, GradusDimensions.page, 36.dp)), verticalArrangement = Arrangement.spacedBy(GradusDimensions.gap)) {
            PageHeading("PROFILE", "本机资料与数据")
            GradusCard {
                SectionTitle("个人资料")
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("称呼") }, singleLine = true)
                Text("训练目标", color = MaterialTheme.colorScheme.onSurfaceVariant); ChoiceRow((listOf(goal).filter(String::isNotBlank) + listOf("增肌", "增力", "减脂", "保持状态")).distinct(), goal) { goal = it }
                Text("每周训练目标", color = MaterialTheme.colorScheme.onSurfaceVariant); Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { OutlinedButton({ target = (target - 1).coerceAtLeast(2) }) { Text("−") }; Text("$target 次"); OutlinedButton({ target = (target + 1).coerceAtMost(6) }) { Text("+") } }
                OutlinedTextField(weight, { weight = it }, Modifier.fillMaxWidth(), label = { Text("体重（可选，$units）") }, singleLine = true)
                Text("重量单位", color = MaterialTheme.colorScheme.onSurfaceVariant); ChoiceRow(listOf("kg", "lb"), units) { selected -> if (selected != units) { weight.toDoubleOrNull()?.let { weight = formatWeight(if (selected == "lb") it * 2.2046226218 else it / 2.2046226218) }; units = selected } }
                Text("外观", color = MaterialTheme.colorScheme.onSurfaceVariant); ChoiceRow(listOf("深色", "亮色"), if (dark) "深色" else "亮色") { dark = it == "深色" }
                Button(onClick = { val n = name.trim(); val w = if (weight.isBlank()) null else weight.toDoubleOrNull(); val error = when { n.isBlank() -> "请填写称呼。"; weight.isNotBlank() && (w == null || !w.isFinite()) -> "体重需要是有效数字。"; w != null && (w <= 0 || w > (if (units == "lb") 1100 else 500)) -> "体重超出可保存范围。"; else -> null }; if (error != null) scope.launch { snack.showSnackbar(error) } else vm.save(profile.copy(displayName = n, goal = goal, weeklyTarget = target, bodyWeightKg = w?.let { if (units == "lb") it / 2.2046226218 else it }, units = units, darkTheme = dark), onSaved = { scope.launch { snack.showSnackbar("个人资料已保存。") } }, onError = { message -> scope.launch { snack.showSnackbar("保存失败：$message") } }) }, Modifier.fillMaxWidth().height(GradusDimensions.buttonHeight), shape = RoundedCornerShape(GradusDimensions.buttonRadius), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary)) { Text("保存资料") }
            }
            WeeklyReportReminderSettings { message -> scope.launch { snack.showSnackbar(message) } }
            TrainingBackupSettings(backupVm) { message -> scope.launch { snack.showSnackbar(message) } }
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}

@Composable private fun ProgressColumn(content: @Composable ColumnScope.() -> Unit) { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(PaddingValues(GradusDimensions.page, 20.dp, GradusDimensions.page, 32.dp)), verticalArrangement = Arrangement.spacedBy(GradusDimensions.gap), content = content) }
@Composable private fun PageHeading(title: String, detail: String? = null) { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text(title, style = MaterialTheme.typography.titleLarge); detail?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) } } }
@Composable private fun ProgressTrack(progress: Double, modifier: Modifier = Modifier) { Box(modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(GradusTokens.barIdle)) { Box(Modifier.fillMaxWidth(progress.toFloat().coerceIn(0f, 1f)).height(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary)) } }
@Composable private fun ChoiceRow(options: List<String>, selected: String, onSelected: (String) -> Unit) { Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { options.forEach { option -> val active = option == selected; Surface(Modifier.heightIn(min = GradusDimensions.minimumTouchTarget).clickable { onSelected(option) }, shape = RoundedCornerShape(18.dp), color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant, border = androidx.compose.foundation.BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)) { Box(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), contentAlignment = Alignment.Center) { Text(option, color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) } } } } }
@Composable private fun VolumeChart(values: List<Double>) { val data = values.takeLast(7).let { if (it.size < 7) List(7 - it.size) { 0.0 } + it else it }; val max = data.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0; val primary = MaterialTheme.colorScheme.primary; val accentDim = GradusTokens.accentDim; val idle = GradusTokens.barIdle; Canvas(Modifier.fillMaxWidth().height(116.dp).semantics { contentDescription = "最近七天每日训练量" }) { val gap = size.width * .055f; val slot = (size.width - gap * 6) / 7f; val width = slot * .55f; val base = size.height - 2.dp.toPx(); data.forEachIndexed { index, value -> val height = if (value <= 0) 2.dp.toPx() else (base * (value / max).toFloat()).coerceAtLeast(4.dp.toPx()); val barColor = when { value <= 0.0 -> idle; index == data.lastIndex -> primary; else -> accentDim }; drawRoundRect(barColor, Offset(index * (slot + gap) + (slot - width) / 2f, base - height), Size(width, height), CornerRadius(width / 2, width / 2)) } }; Row(Modifier.fillMaxWidth()) { (6 downTo 0).forEach { offset -> Text(listOf("一", "二", "三", "四", "五", "六", "日")[LocalDate.now().minusDays(offset.toLong()).dayOfWeek.value - 1], modifier = Modifier.weight(1f), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant) } } }
private fun recentWorkouts(rows: List<WorkoutWithDetails>): List<WorkoutWithDetails> { val today = LocalDate.now(); val start = today.minusDays(6); return rows.filter { row -> val at = row.workout.completedAt ?: return@filter false; val date = localDate(at, runCatching { ZoneId.of(row.workout.timezoneId) }.getOrDefault(ZoneId.systemDefault())); !date.isBefore(start) && !date.isAfter(today) } }
private fun userWeight(kg: Double, units: String) = if (units == "lb") kg * 2.2046226218 else kg
private fun formatWeight(value: Double) = String.format(Locale.US, "%.1f", value).removeSuffix(".0")
private fun formatInteger(value: Double) = String.format(Locale.US, "%,.0f", value)
private fun dateText(epoch: Long) = Instant.ofEpochMilli(epoch).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("M月d日 EEEE · HH:mm", Locale.SIMPLIFIED_CHINESE))
