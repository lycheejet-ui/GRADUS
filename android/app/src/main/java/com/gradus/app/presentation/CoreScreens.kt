package com.gradus.app.presentation

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gradus.app.data.ExerciseEntity
import com.gradus.app.data.ExerciseHelp
import com.gradus.app.data.ExerciseHelpCatalog
import com.gradus.app.data.WorkoutSetEntity
import com.gradus.app.data.WorkoutWithDetails
import com.gradus.app.domain.SetInput
import com.gradus.app.domain.experienceLevel
import com.gradus.app.domain.trainingVolume
import com.gradus.app.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeContent(
    vm: HomeViewModel,
    onWorkout: () -> Unit,
    onLibrary: () -> Unit,
    onTemplates: () -> Unit,
    onHistory: () -> Unit,
    onCoachPlan: () -> Unit = {},
    onCoachReview: () -> Unit = {},
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val level = experienceLevel(state.totalXp)
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val showError: (String) -> Unit = { scope.launch { snackbar.showSnackbar(it) } }
    val rankNames = listOf("Initiate", "Foundation", "Climber", "Ascender", "Vanguard", "Titan", "Apex")
    val rankRoman = listOf("I", "II", "III", "IV", "V", "VI", "VII")
    val rankIndex = (level.level - 1).coerceIn(rankNames.indices)
    val pillShape = RoundedCornerShape(GradusDimensions.buttonRadius)
    val compactPillShape = RoundedCornerShape(23.dp)
    ScreenWithSnackbar(snackbar) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GradusStairMark()
                Text(
                    text = "GRADUS",
                    style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 4.sp),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text(
                    text = "本周 ${state.weeklyXp} / 300 XP",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        GradusCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "RANK ${rankRoman[rankIndex]} · ${rankNames[rankIndex].uppercase(Locale.US)}",
                        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Lv ${level.level}",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "本级 ${level.currentLevelXp} / ${level.nextLevelXp} XP",
                            modifier = Modifier.padding(bottom = 5.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                HexRankBadge(label = rankRoman[rankIndex], size = 50.dp)
            }
            StepBars(
                progress = level.progress.toFloat(),
                count = 12,
                height = 36.dp,
                description = "当前等级经验进度",
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "距下一级还差 ${level.nextLevelXp - level.currentLevelXp} XP",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${(level.progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        GradusCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "连续 ${state.currentStreak} 天",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "最长 ${state.bestStreak} 天",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            WeekStreakBars(
                trainedDays = state.thisWeekTrainedDays,
                todayIndex = state.todayDayIndex,
            )
        }
        GradusCard {
            Text(
                text = if (state.active == null) "今日训练" else "进行中的训练",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = if (state.active == null) "${state.profile.displayName.ifBlank { "训练者" }}，准备好开始了吗？" else state.active!!.workout.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Button(
                onClick = { if (state.active == null) vm.startFree(onStarted = { onWorkout() }, onError = showError) else onWorkout() },
                modifier = Modifier.fillMaxWidth().heightIn(min = GradusDimensions.buttonHeight),
                shape = pillShape,
            ) {
                Icon(Icons.Default.PlayArrow, null)
                Spacer(Modifier.width(8.dp))
                Text(if (state.active == null) "开始自由训练 · 最高 +30 XP" else "继续训练")
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onLibrary,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                shape = compactPillShape,
            ) {
                Icon(Icons.Default.Search, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("动作库")
            }
            OutlinedButton(
                onClick = onCoachPlan,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                shape = compactPillShape,
            ) {
                Icon(Icons.Default.AutoAwesome, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("让 AI 排计划")
            }
        }
        SectionTitle("训练模板", detail = "全部")
        if (state.templates.isEmpty()) GradusCard {
            Text("建立你的第一个模板", fontWeight = FontWeight.SemiBold)
            OutlinedButton(onClick = onTemplates) { Text("创建模板") }
        }
        else state.templates.take(3).forEach { template ->
            GradusCard {
                Text(template.template.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(template.exercises.sortedBy { it.part.position }.joinToString(" · ") { it.exercise?.nameZh ?: "动作" }, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = { vm.startTemplate(template.template.id, onStarted = { onWorkout() }, onError = showError) }) { Text("开始这套训练") }
            }
        }
        TextButton(onClick = onTemplates) { Text("管理全部模板") }
        if (state.history.isNotEmpty()) GradusCard {
            Text("为下一次训练做准备", fontWeight = FontWeight.SemiBold)
            Text("开启训练数据授权后，AI 教练会结合最近记录复盘表现，并给出下一次可尝试的调整建议。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = onCoachReview, modifier = Modifier.fillMaxWidth()) { Text("查看 AI 训练建议") }
        }
        SectionTitle("最近训练", detail = "历史")
        if (state.history.isEmpty()) EmptyState("训练记录会显示在这里", "完成训练后可以回顾动作、组数和训练容量。")
        else state.history.take(3).forEach { WorkoutSummaryCard(it, state.profile.units) }
        OutlinedButton(onClick = onHistory, modifier = Modifier.fillMaxWidth()) { Text("打开训练历史") }
    }
}

@Composable
fun TemplatesContent(
    vm: HomeViewModel,
    onBack: () -> Unit,
    onCreate: () -> Unit,
    onStarted: () -> Unit,
    onReorder: (String) -> Unit,
    selectionMode: Boolean = false,
    onSelectTemplate: (String, (String) -> Unit) -> Unit = { _, _ -> },
    onCoachPlan: () -> Unit = {},
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val showError: (String) -> Unit = { scope.launch { snackbar.showSnackbar(it) } }
    var deleting by remember { mutableStateOf<String?>(null) }
    var selectedMuscle by rememberSaveable { mutableStateOf("全部") }
    val templateMuscles = state.templates.flatMap { item -> item.exercises.mapNotNull { part -> part.exercise?.muscle?.takeIf(String::isNotBlank) } }.toSet()
    val knownMuscleGroups = listOf(
        "胸部" to setOf("胸部"),
        "背部" to setOf("背部"),
        "腿部" to setOf("股四头肌", "腘绳肌", "臀部", "小腿"),
        "肩部" to setOf("肩部"),
        "手臂" to setOf("二头肌", "三头肌"),
        "核心" to setOf("核心"),
    ).filter { (_, muscles) -> muscles.any { it in templateMuscles } }
    val knownMuscles = knownMuscleGroups.flatMap { it.second }.toSet()
    val muscleGroups = knownMuscleGroups + templateMuscles.filter { it !in knownMuscles }.sorted().map { it to setOf(it) }
    val visibleTemplates = state.templates.filter { item ->
        selectedMuscle == "全部" || item.exercises.any { part ->
            part.exercise?.muscle?.let { selected -> muscleGroups.firstOrNull { it.first == selectedMuscle }?.second?.contains(selected) == true } == true
        }
    }
    ScreenWithSnackbar(snackbar) {
        PageHeading(if (selectionMode) "按训练部位选模板" else "训练模板", onBack)
        if (!selectionMode) {
            Button(onClick = onCreate, modifier = Modifier.fillMaxWidth()) { Text("＋ 创建模板") }
            OutlinedButton(onClick = onCoachPlan, modifier = Modifier.fillMaxWidth()) { Text("不知道怎么建？让 AI 教练帮你") }
        } else {
            Text("先选今天想练的部位，再把模板加入当前自由训练。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = onCoachPlan, modifier = Modifier.fillMaxWidth()) { Text("这里没有合适的模板？让 AI 教练帮你建") }
        }
        if (muscleGroups.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (listOf("全部") + muscleGroups.map { it.first }).forEach { muscle ->
                FilterChip(selected = selectedMuscle == muscle, onClick = { selectedMuscle = muscle }, label = { Text(muscle) })
            }
        }
        if (state.templates.isEmpty()) EmptyState("还没有训练模板", "可以先自由训练，也可以让 AI 教练通过对话帮你建立模板。")
        if (state.templates.isNotEmpty() && visibleTemplates.isEmpty()) EmptyState("这个部位还没有对应模板", "你可以从动作库选动作，或让 AI 教练帮你建立一套。")
        visibleTemplates.forEach { item ->
            GradusCard {
                Text(item.template.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(item.exercises.sortedBy { it.part.position }.joinToString(" · ") { it.exercise?.nameZh ?: "动作" }, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (selectionMode) {
                    Button(onClick = { onSelectTemplate(item.template.id, showError) }, modifier = Modifier.fillMaxWidth()) { Text("导入这套训练") }
                } else {
                    OutlinedButton(onClick = { onReorder(item.template.id) }, modifier = Modifier.fillMaxWidth()) { Text("调整动作顺序") }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.startTemplate(item.template.id, onStarted = { onStarted() }, onError = showError) }, modifier = Modifier.weight(1f)) { Text("开始训练") }
                        TextButton(onClick = { deleting = item.template.id }) { Icon(Icons.Default.DeleteOutline, null); Text("删除") }
                    }
                }
            }
        }
    }
    deleting?.let { id -> ConfirmDelete("删除这个模板？", "删除后无法恢复。已完成的训练记录会保留。", { deleting = null }) {
        deleting = null
        vm.deleteTemplate(id, showError)
    } }
}

@Composable
fun TemplateEditorContent(libraryVm: LibraryViewModel, homeVm: HomeViewModel, onBack: () -> Unit, onSaved: () -> Unit) {
    val library by libraryVm.state.collectAsStateWithLifecycle()
    var name by rememberSaveable { mutableStateOf("") }
    var selectedIds by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var discard by remember { mutableStateOf(false) }
    val exerciseById = library.exercises.associateBy { it.id }
    val leave = {
        if (!saving) {
            if (name.isNotBlank() || selectedIds.isNotEmpty()) discard = true else onBack()
        }
        Unit
    }
    BackHandler(onBack = leave)
    fun select(id: String, checked: Boolean) {
        if (saving) return
        if (checked && id !in selectedIds && selectedIds.size < 100) selectedIds = selectedIds + id
        else if (!checked) selectedIds = selectedIds - id
    }
    fun move(index: Int, offset: Int) {
        val destination = index + offset
        if (!saving && index in selectedIds.indices && destination in selectedIds.indices) {
            selectedIds = selectedIds.toMutableList().apply { add(destination, removeAt(index)) }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PageHeading("新建模板", leave)
        OutlinedTextField(name, { name = it.take(80) }, Modifier.fillMaxWidth(), label = { Text("模板名称") }, singleLine = true, enabled = !saving)
        Text("训练顺序 · 已选 ${selectedIds.size} 个动作", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text("新选动作会加到末尾，使用上下箭头调整训练顺序。最多 100 个动作。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (selectedIds.isEmpty()) EmptyState("还没有选择动作", "从下方动作库选择今天的训练动作。")
        selectedIds.forEachIndexed { index, id ->
            key(id) {
                val exercise = exerciseById[id]
                TemplateOrderItem(
                    name = exercise?.nameZh ?: "正在加载动作…",
                    detail = exercise?.let { it.muscle + " · " + it.equipment }.orEmpty(),
                    index = index, count = selectedIds.size, enabled = !saving,
                    onMoveUp = { move(index, -1) }, onMoveDown = { move(index, 1) },
                    onRemove = { select(id, false) },
                )
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(onClick = {
            saving = true
            error = null
            homeVm.createTemplate(name, selectedIds, { saving = false; onSaved() }, { saving = false; error = it })
        }, enabled = !saving && name.isNotBlank() && selectedIds.isNotEmpty() && selectedIds.all { it in exerciseById }, modifier = Modifier.fillMaxWidth()) {
            Text(if (saving) "正在保存…" else "保存模板")
        }
        HorizontalDivider()
        Text("添加动作", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(library.query, libraryVm::query, Modifier.fillMaxWidth(), label = { Text("搜索动作") }, singleLine = true, enabled = !saving)
        if (library.filtered.isEmpty()) Text("没有找到动作，试试其他搜索词。", color = MaterialTheme.colorScheme.onSurfaceVariant)
        library.filtered.forEach { exercise ->
            val checked = exercise.id in selectedIds
            val selectable = !saving && (checked || selectedIds.size < 100)
            Row(Modifier.fillMaxWidth().clickable(enabled = selectable) { select(exercise.id, !checked) }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked, { select(exercise.id, it) }, enabled = selectable)
                Column(Modifier.weight(1f)) {
                    Text(exercise.nameZh, fontWeight = FontWeight.SemiBold)
                    Text(exercise.muscle + " · " + exercise.equipment, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    if (discard) AlertDialog(
        onDismissRequest = { discard = false }, title = { Text("放弃新建模板？") },
        text = { Text("模板名称、已选动作和顺序尚未保存。") },
        confirmButton = { TextButton(onClick = { discard = false; onBack() }) { Text("放弃更改") } },
        dismissButton = { TextButton(onClick = { discard = false }) { Text("继续编辑") } },
    )
}

@Composable
fun TemplateOrderContent(vm: TemplateOrderViewModel, templateId: String, onBack: () -> Unit, onSaved: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(templateId) { vm.load(templateId) }
    LaunchedEffect(state.saved) {
        if (state.saved) {
            vm.savedNavigationHandled()
            onSaved()
        }
    }
    var discard by remember { mutableStateOf(false) }
    val leave = {
        if (!state.saving) {
            if (state.changed) discard = true else onBack()
        }
        Unit
    }
    BackHandler(onBack = leave)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PageHeading("调整动作顺序", leave)
        if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        state.template?.let { template ->
            Text(template.template.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("使用上下箭头调整顺序，保存后从模板开始的训练将按此顺序排列。每个动作的目标组数、次数、重量和休息时间保持原值。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            val partsById = template.exercises.associateBy { it.part.id }
            state.orderedPartIds.forEachIndexed { index, id ->
                key(id) {
                    val item = partsById.getValue(id)
                    TemplateOrderItem(
                        name = item.exercise?.nameZh ?: "未知动作",
                        detail = "${item.part.targetSets} 组 × ${item.part.targetReps} 次 · ${number(item.part.targetWeightKg)} kg · 休息 ${item.part.restSeconds} 秒",
                        index = index, count = state.orderedPartIds.size, enabled = !state.saving,
                        onMoveUp = { vm.move(id, -1) }, onMoveDown = { vm.move(id, 1) },
                    )
                }
            }
            if (state.orderedPartIds.size < 2) Text("模板只有一个动作，无需调整顺序。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = vm::save, enabled = state.changed && !state.saving, modifier = Modifier.fillMaxWidth()) {
                Text(if (state.saving) "正在保存…" else "保存顺序")
            }
        }
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (!state.loading && state.template == null) OutlinedButton(onClick = vm::retry) { Text("重试") }
    }
    if (discard) AlertDialog(
        onDismissRequest = { discard = false }, title = { Text("放弃顺序更改？") },
        text = { Text("调整后的动作顺序尚未保存。") },
        confirmButton = { TextButton(onClick = { discard = false; onBack() }) { Text("放弃更改") } },
        dismissButton = { TextButton(onClick = { discard = false }) { Text("继续调整") } },
    )
}

@Composable
private fun TemplateOrderItem(
    name: String,
    detail: String,
    index: Int,
    count: Int,
    enabled: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: (() -> Unit)? = null,
) {
    GradusCard {
        Text("${index + 1}. $name", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onMoveUp, enabled = enabled && index > 0) { Icon(Icons.Default.ArrowUpward, "将${name}上移") }
            IconButton(onClick = onMoveDown, enabled = enabled && index < count - 1) { Icon(Icons.Default.ArrowDownward, "将${name}下移") }
            Spacer(Modifier.weight(1f))
            if (onRemove != null) IconButton(onClick = onRemove, enabled = enabled) { Icon(Icons.Default.DeleteOutline, "从模板移除${name}") }
        }
    }
}

@Composable
fun WorkoutContent(
    vm: WorkoutViewModel,
    onBack: () -> Unit,
    onAddExercise: () -> Unit,
    onFinished: () -> Unit,
    onImportTemplate: () -> Unit = {},
    onCoachPlan: () -> Unit = {},
) {
    val workout by vm.active.collectAsStateWithLifecycle()
    val rest by vm.remainingSeconds.collectAsStateWithLifecycle()
    val units by vm.units.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm) { vm.events.collect { snackbar.showSnackbar(it) } }
    var discard by remember { mutableStateOf(false) }
    var removePart by remember { mutableStateOf<String?>(null) }
    var removeSet by remember { mutableStateOf<String?>(null) }
    if (workout == null) {
        ScreenWithSnackbar(snackbar) { PageHeading("训练", onBack); EmptyState("没有进行中的训练", "从首页开始一次新训练。") }
        return
    }
    val active = workout!!
    var notes by remember(active.workout.id) { mutableStateOf(active.workout.notes) }
    val leave = { vm.saveNotesAndLeave(active.workout.id, notes, onBack); Unit }
    BackHandler(onBack = leave)
    val completed = active.exerciseParts.flatMap { it.sets }.count { it.completedAt != null }
    val totalSets = active.exerciseParts.sumOf { it.sets.size }
    ScreenWithSnackbar(snackbar) {
        PageHeading(active.workout.title, leave)
        GradusCard {
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Metric("$completed / $totalSets", "已完成组")
                Metric(active.exerciseParts.size.toString(), "动作")
            }
            if (totalSets > 0) {
                StepBars(
                    progress = completed.toFloat() / totalSets.toFloat(),
                    count = 10,
                    height = 30.dp,
                    description = "本次训练组数进度",
                )
            }
            if (rest > 0) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(GradusDimensions.cardCompact),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "休息计时  " + rest / 60 + ":" + (rest % 60).toString().padStart(2, '0'),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Text("编辑后点保存组，或直接勾选完成以保存。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (active.exerciseParts.isEmpty()) {
            EmptyState("今天想练哪里？", "自由训练已经开始。选择目标部位后，从动作库挑动作，或导入适合今天的训练模板。")
            OutlinedButton(onClick = onAddExercise, modifier = Modifier.fillMaxWidth()) { Text("按部位从动作库选动作") }
            OutlinedButton(onClick = onImportTemplate, modifier = Modifier.fillMaxWidth()) { Text("按部位导入训练模板") }
            OutlinedButton(onClick = onCoachPlan, modifier = Modifier.fillMaxWidth()) { Text("让 AI 教练帮我建立模板") }
        }
        active.exerciseParts.sortedBy { it.part.position }.forEach { part ->
            GradusCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(part.exercise?.nameZh ?: "未知动作", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(part.exercise?.muscle.orEmpty() + " · 休息 " + part.part.restSeconds + " 秒", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { removePart = part.part.id }) { Icon(Icons.Default.DeleteOutline, "移除动作") }
                }
                part.sets.sortedBy { it.position }.forEach { set ->
                    key(set.id) {
                        WorkoutSetRow(set, units, onSave = { vm.updateSet(it) }, onToggle = { vm.completeSet(it, part.part.restSeconds) }, onRemove = { removeSet = set.id })
                    }
                }
                OutlinedButton(onClick = { vm.addSet(part.part.id) }, modifier = Modifier.fillMaxWidth()) { Text("＋ 添加训练组") }
            }
        }
        if (active.exerciseParts.isNotEmpty()) {
            OutlinedButton(onClick = { vm.saveNotesAndLeave(active.workout.id, notes, onAddExercise) }, modifier = Modifier.fillMaxWidth()) { Text("＋ 从动作库添加动作") }
            OutlinedButton(onClick = onImportTemplate, modifier = Modifier.fillMaxWidth()) { Text("＋ 导入训练模板") }
        }
        OutlinedTextField(notes, { notes = it.take(2000); vm.updateNotes(active.workout.id, notes) }, Modifier.fillMaxWidth(), label = { Text("训练备注") }, minLines = 2)
        Button(
            onClick = { vm.finish(notes) { onFinished() } },
            enabled = completed > 0,
            modifier = Modifier.fillMaxWidth().heightIn(min = GradusDimensions.buttonHeight),
            shape = RoundedCornerShape(GradusDimensions.buttonRadius),
        ) { Text("结束训练") }
        TextButton(onClick = { discard = true }, modifier = Modifier.fillMaxWidth()) { Text("放弃本次训练") }
    }
    if (discard) ConfirmDelete("放弃这次训练？", "本次训练和所有训练组都会被删除。", { discard = false }) { discard = false; vm.discard(onBack) }
    removePart?.let { id -> ConfirmDelete("移除这个动作？", "这个动作下的所有训练组都会被删除。", { removePart = null }) { removePart = null; vm.removeExercise(id) } }
    removeSet?.let { id -> ConfirmDelete("删除这个训练组？", "删除后无法恢复。", { removeSet = null }) { removeSet = null; vm.removeSet(id) } }
}

@Composable
private fun WorkoutSetRow(set: WorkoutSetEntity, units: String, onSave: (WorkoutSetEntity) -> Unit, onToggle: (WorkoutSetEntity) -> Unit, onRemove: () -> Unit) {
    var weight by remember(set.id, units) { mutableStateOf(number(if (units == "lb") set.weightKg * 2.2046226218 else set.weightKg)) }
    var reps by remember(set.id) { mutableStateOf(set.reps.toString()) }
    var kind by remember(set.id) { mutableStateOf(set.kind) }
    var rpe by remember(set.id) { mutableStateOf(set.rpe?.let(::number).orEmpty()) }
    var rir by remember(set.id) { mutableStateOf(set.rir?.toString().orEmpty()) }
    var error by remember(set.id) { mutableStateOf<String?>(null) }
    var weightFocused by remember(set.id) { mutableStateOf(false) }
    var repsFocused by remember(set.id) { mutableStateOf(false) }
    var rpeFocused by remember(set.id) { mutableStateOf(false) }
    var rirFocused by remember(set.id) { mutableStateOf(false) }
    fun draft(): WorkoutSetEntity? {
        val w = weight.toDoubleOrNull()
        val r = reps.toIntOrNull()
        val effort = rpe.takeIf(String::isNotBlank)?.toDoubleOrNull()
        val reserve = rir.takeIf(String::isNotBlank)?.toIntOrNull()
        val kg = w?.let { if (units == "lb") it / 2.2046226218 else it }
        error = when {
            kg == null || !kg.isFinite() || kg !in 0.0..1000.0 -> "请输入有效重量，范围为 0 到 " + if (units == "lb") "2204.6 lb。" else "1000 kg。"
            r == null || r !in 0..1000 -> "次数需要在 0 到 1000 之间。"
            rpe.isNotBlank() && (effort == null || !effort.isFinite() || effort !in 1.0..10.0) -> "RPE 需要在 1 到 10 之间。"
            rir.isNotBlank() && (reserve == null || reserve !in 0..20) -> "RIR 需要在 0 到 20 之间。"
            else -> null
        }
        return if (error == null) set.copy(weightKg = kg!!, reps = r!!, kind = kind, rpe = effort, rir = reserve) else null
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${set.position}", Modifier.width(22.dp))
            OutlinedTextField(weight, { weight = it.take(9) }, Modifier.weight(1f).onFocusChanged { focus -> if (weightFocused && !focus.isFocused) draft()?.let(onSave); weightFocused = focus.isFocused }, label = { Text("重量 $units") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(reps, { reps = it.take(4) }, Modifier.weight(.8f).onFocusChanged { focus -> if (repsFocused && !focus.isFocused) draft()?.let(onSave); repsFocused = focus.isFocused }, label = { Text("次数") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Checkbox(set.completedAt != null, { draft()?.let(onToggle) })
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("working" to "工作组", "warmup" to "热身组", "failure" to "力竭组").forEach { (id, label) -> FilterChip(kind == id, { kind = id; draft()?.let(onSave) }, label = { Text(label) }) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(rpe, { rpe = it.take(4) }, Modifier.weight(1f).onFocusChanged { focus -> if (rpeFocused && !focus.isFocused) draft()?.let(onSave); rpeFocused = focus.isFocused }, label = { Text("RPE 可选") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(rir, { rir = it.take(2) }, Modifier.weight(1f).onFocusChanged { focus -> if (rirFocused && !focus.isFocused) draft()?.let(onSave); rirFocused = focus.isFocused }, label = { Text("RIR 可选") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { draft()?.let(onSave) }) { Text("保存组") }
            Text(if (set.completedAt != null) "已完成" else "待完成", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            IconButton(onClick = onRemove) { Icon(Icons.Default.DeleteOutline, "删除第 ${set.position} 组") }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        HorizontalDivider()
    }
}

@Composable
fun LibraryContent(vm: LibraryViewModel, pickerMode: Boolean, onBack: () -> Unit, onAdded: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val exerciseHelp = remember(context) { ExerciseHelpCatalog.load(context) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var custom by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<ExerciseEntity?>(null) }
    var selectedExercise by remember { mutableStateOf<ExerciseEntity?>(null) }
    LaunchedEffect(state.message) { state.message?.let { snackbar.showSnackbar(it); vm.clearMessage() } }
    ScreenWithSnackbar(snackbar) {
        PageHeading(if (pickerMode) "添加动作" else "动作库", onBack)
        OutlinedTextField(state.query, vm::query, Modifier.fillMaxWidth(), label = { Text("搜索动作或肌群") }, singleLine = true)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { state.muscles.forEach { muscle -> FilterChip(state.muscle == muscle, { vm.muscle(muscle) }, label = { Text(muscle) }) } }
        if (!pickerMode) OutlinedButton(onClick = { custom = true }, modifier = Modifier.fillMaxWidth()) { Text("＋ 添加自定义动作") }
        if (state.filtered.isEmpty()) EmptyState("没有找到动作", "尝试其他搜索词。")
        state.filtered.forEach { exercise ->
            Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.large, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(exercise.nameZh, fontWeight = FontWeight.SemiBold); Text(exercise.muscle + " · " + exercise.equipment, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    IconButton(onClick = { vm.toggleFavorite(exercise.id) }) { Icon(if (exercise.id in state.favorites) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "收藏") }
                    TextButton(onClick = { selectedExercise = exercise }) { Text("讲解") }
                    if (pickerMode) TextButton(onClick = { vm.addToWorkout(exercise.id, onAdded) }) { Text("添加") }
                    else if (exercise.isCustom) IconButton(onClick = { deleting = exercise }) { Icon(Icons.Default.DeleteOutline, "删除") }
                }
            }
        }
    }
    if (custom) CustomExerciseDialog({ custom = false }) { name, muscle, equipment -> vm.addCustom(name, muscle, equipment); custom = false }
    selectedExercise?.let { exercise -> ExerciseHelpDialog(exercise, exerciseHelp[exercise.id]) { selectedExercise = null } }
    deleting?.let { exercise -> ConfirmDelete("删除 ${exercise.nameZh}？", "删除后无法恢复。已被训练记录或模板使用的动作会保留。", { deleting = null }) {
        deleting = null
        vm.deleteCustom(exercise.id) { scope.launch { snackbar.showSnackbar(it) } }
    } }
}

@Composable
private fun ExerciseHelpDialog(exercise: ExerciseEntity, help: ExerciseHelp?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val illustration = remember(help?.imageFile) {
        help?.imageFile?.let { filename ->
            runCatching { context.assets.open("exercises/$filename").use(BitmapFactory::decodeStream)?.asImageBitmap() }.getOrNull()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(exercise.nameZh, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(exercise.muscle + " · " + exercise.equipment, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (illustration != null) {
                    Image(illustration, contentDescription = exercise.nameZh + " 动作示意图", modifier = Modifier.fillMaxWidth().height(210.dp), contentScale = ContentScale.Fit)
                }
                if (help?.summary == null && illustration == null) {
                    Text("这个动作暂时没有详细讲解。", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                help?.summary?.let { HelpSection("动作概述", it) }
                help?.setup?.let { HelpSection("起始姿势", it) }
                help?.concentric?.let { HelpSection("发力阶段", it) }
                help?.eccentric?.let { HelpSection("还原阶段", it) }
                help?.peak?.let { HelpSection("顶峰收缩", it) }
                help?.technique?.let { HelpSection("动作要领", it) }
                help?.breathing?.let { HelpSection("呼吸", it) }
                help?.tempo?.let { HelpSection("节奏建议", it) }
                help?.mistakes?.takeIf { it.isNotEmpty() }?.let { mistakes ->
                    HelpSection("常见错误", mistakes.joinToString("\n") { "•  $it" })
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
    )
}

@Composable
private fun HelpSection(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        Text(body, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun CustomExerciseDialog(onDismiss: () -> Unit, onSave: (String, String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var muscle by remember { mutableStateOf("自定义") }
    var equipment by remember { mutableStateOf("其他") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("添加自定义动作") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it.take(80) }, label = { Text("动作名称") })
            OutlinedTextField(muscle, { muscle = it.take(40) }, label = { Text("肌群") })
            OutlinedTextField(equipment, { equipment = it.take(40) }, label = { Text("器械") })
        }
    }, confirmButton = { TextButton(onClick = { onSave(name.trim(), muscle.trim().ifBlank { "自定义" }, equipment.trim().ifBlank { "其他" }) }, enabled = name.isNotBlank()) { Text("保存") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } })
}

@Composable
private fun ScreenWithSnackbar(snackbar: SnackbarHostState, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}

@Composable
private fun ConfirmDelete(title: String, detail: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { Text(detail) }, confirmButton = { TextButton(onClick = onConfirm) { Text("确认删除") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } })
}

@Composable
private fun PageHeading(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "返回") }; Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
}

@Composable
private fun WorkoutSummaryCard(workout: WorkoutWithDetails, units: String) {
    val locale = LocalLocale.current.platformLocale
    val sets = workout.exerciseParts.flatMap { it.sets }.filter { it.completedAt != null }
    val volumeKg = trainingVolume(sets.map { SetInput(it.weightKg, it.reps, true) })
    val volume = if (units == "lb") volumeKg * 2.2046226218 else volumeKg
    GradusCard {
        Text(workout.workout.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(SimpleDateFormat("yyyy年 M月 d日", locale).format(Date(workout.workout.completedAt ?: workout.workout.startedAt)), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(workout.exerciseParts.joinToString(" · ") { it.exercise?.nameZh ?: "动作" }, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { Metric(sets.size.toString(), "完成组"); Metric(number(volume), "训练量 $units") }
    }
}

private fun number(value: Double) = String.format(Locale.US, "%.1f", value).removeSuffix(".0")
