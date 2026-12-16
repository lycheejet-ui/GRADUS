package com.gradus.app.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

/** Validated, flattened snapshot. Parsing never reads or changes the local database. */
data class TrainingBackup(
    val exportedAt: String,
    val profile: ProfileEntity,
    val exercises: List<ExerciseEntity>,
    val workouts: List<WorkoutEntity>,
    val workoutExercises: List<WorkoutExerciseEntity>,
    val sets: List<WorkoutSetEntity>,
    val templates: List<WorkoutTemplateEntity>,
    val templateExercises: List<TemplateExerciseEntity>,
    val favorites: List<FavoriteEntity>,
    val xpTransactions: List<XpTransactionEntity>,
    val achievements: List<UserAchievementEntity>,
)

object TrainingBackupParser {
    const val MAX_BYTES = 10 * 1024 * 1024
    private const val MAX_EXERCISES = 5_000
    private const val MAX_WORKOUTS = 10_000
    private const val MAX_TEMPLATES = 2_000
    private const val MAX_PARTS = 50_000
    private const val MAX_SETS = 100_000

    fun parse(json: String): TrainingBackup {
        try {
            if (json.length > MAX_BYTES || json.toByteArray(Charsets.UTF_8).size > MAX_BYTES) {
                invalid("文件超过 10 MiB，请选择较小的 GRADUS 备份。")
            }
            val text = json.removePrefix("\uFEFF")
            JsonSyntaxValidator(text).validate()
            val tokener = JSONTokener(text)
            val root = tokener.nextValue() as? JSONObject ?: invalid("内容不是 JSON 对象，请选择 Android 导出的备份文件。")
            if (tokener.nextClean() != '\u0000') invalid("JSON 后存在额外内容，请重新选择完整的备份文件。")
            return parseRoot(root)
        } catch (error: InvalidBackup) {
            throw IllegalArgumentException(error.message)
        } catch (_: JSONException) {
            // Android's JSONException is checked; the JVM test implementation makes it a RuntimeException.
            throw IllegalArgumentException("无法读取备份内容，请选择完整、未损坏的 GRADUS Android JSON 备份。")
        } catch (_: RuntimeException) {
            // JSON/number/date exceptions can contain private source values; never surface them.
            throw IllegalArgumentException("无法读取备份内容，请选择完整、未损坏的 GRADUS Android JSON 备份。")
        }
    }

    private fun parseRoot(root: JSONObject): TrainingBackup {
        if (root.text("format", "备份格式", 32) != "GRADUS-JSON") {
            invalid("格式不受支持，请选择 GRADUS Android 导出的 JSON 备份。")
        }
        if (root.integer("schemaVersion", "备份版本", 1..Int.MAX_VALUE) != 1) {
            invalid("备份版本暂不受支持，请使用兼容版本的 GRADUS 打开。")
        }
        val exportedAt = root.text("exportedAt", "导出时间", 100)
        try { Instant.parse(exportedAt).toEpochMilli() } catch (_: RuntimeException) { invalid("导出时间无效，请重新选择备份文件。") }
        val profileObject = root.objectValue("profile", "个人资料")
        val profile = if (profileObject.length() == 0) ProfileEntity() else ProfileEntity(
            displayName = profileObject.text("displayName", "称呼", 10_000),
            goal = profileObject.text("goal", "训练目标", 10_000, allowBlank = true),
            weeklyTarget = profileObject.integer("weeklyTarget", "每周训练目标", 1..7),
            bodyWeightKg = profileObject.optionalDecimal("bodyWeightKg", "体重", 0.0..500.0)?.also {
                if (it <= 0) invalid("体重必须大于零，或留空。")
            },
            units = profileObject.text("units", "重量单位", 8).also {
                if (it !in setOf("kg", "lb")) invalid("重量单位无效，请选择使用 kg 或 lb 的备份。")
            },
            darkTheme = profileObject.boolean("darkTheme", "外观设置"),
        )
        val exercises = root.rows("exercises", "动作", MAX_EXERCISES).map { row ->
            ExerciseEntity(
                id = row.identifier(),
                englishName = row.text("englishName", "动作英文名称", 10_000, allowBlank = true),
                nameZh = row.text("nameZh", "动作名称", 10_000),
                muscle = row.text("muscle", "动作肌群", 1_000, allowBlank = true),
                equipment = row.text("equipment", "动作器械", 1_000, allowBlank = true),
                aliases = row.text("aliases", "动作别名", 10_000, allowBlank = true),
                isCustom = row.boolean("isCustom", "自定义动作标记"),
            )
        }
        unique(exercises.map { it.id }, "动作 ID")
        val exerciseIds = exercises.map { it.id }.toSet()
        val workouts = mutableListOf<WorkoutEntity>()
        val workoutExercises = mutableListOf<WorkoutExerciseEntity>()
        val sets = mutableListOf<WorkoutSetEntity>()
        root.rows("workouts", "训练", MAX_WORKOUTS).forEach { row ->
            val id = row.identifier()
            val status = row.text("status", "训练状态", 32)
            if (status !in setOf(WorkoutEntity.STATUS_ACTIVE, WorkoutEntity.STATUS_COMPLETED)) invalid("训练状态无效，请重新导出备份。")
            val startedAt = row.timestamp("startedAt", "训练开始时间")
            val completedAt = row.optionalTimestamp("completedAt", "训练完成时间")
            if ((status == WorkoutEntity.STATUS_ACTIVE && completedAt != null) ||
                (status == WorkoutEntity.STATUS_COMPLETED && (completedAt == null || completedAt < startedAt))) {
                invalid("训练状态与完成时间不一致，请先在原设备核对记录。")
            }
            val timezone = row.text("timezoneId", "训练时区", 100)
            try { ZoneId.of(timezone) } catch (_: RuntimeException) { invalid("训练时区无效，请先在原设备核对记录。") }
            workouts += WorkoutEntity(
                id, row.text("title", "训练名称", 10_000), status, startedAt, completedAt,
                row.text("notes", "训练备注", 10_000, allowBlank = true),
                row.optionalIdentifier("templateId"), timezone,
            )
            val parts = row.rows("exercises", "单次训练动作", 1_000)
            unique(parts.map { it.integer("position", "训练动作顺序", 0..Int.MAX_VALUE) }, "同次训练的动作顺序")
            var completedSetCount = 0
            parts.forEach { part ->
                val partId = part.identifier()
                val exerciseId = part.identifier("exerciseId")
                if (exerciseId !in exerciseIds) invalid("训练引用了备份中不存在的动作，请重新导出完整备份。")
                workoutExercises += WorkoutExerciseEntity(partId, id, exerciseId,
                    part.integer("position", "训练动作顺序", 0..Int.MAX_VALUE),
                    part.integer("restSeconds", "组间休息", 0..3600))
                if (workoutExercises.size > MAX_PARTS) invalid("训练动作总数过多，请选择较小的备份文件。")
                val partSets = part.rows("sets", "单动作训练组", 1_000)
                unique(partSets.map { it.integer("position", "训练组顺序", 0..Int.MAX_VALUE) }, "同动作的训练组顺序")
                partSets.forEach { set ->
                    val reps = set.integer("reps", "训练次数", 0..1000)
                    val setCompletedAt = set.optionalTimestamp("completedAt", "训练组完成时间")
                    if (setCompletedAt != null && (reps == 0 || setCompletedAt < startedAt || (completedAt != null && setCompletedAt > completedAt))) {
                        invalid("已完成训练组的次数或时间无效，请先在原设备核对记录。")
                    }
                    if (setCompletedAt != null) completedSetCount++
                    val kind = set.text("kind", "训练组类型", 32)
                    if (kind !in setOf("warmup", "working", "failure")) invalid("训练组类型无效，请重新导出备份。")
                    sets += WorkoutSetEntity(
                        id = set.identifier(), workoutExerciseId = partId,
                        position = set.integer("position", "训练组顺序", 0..Int.MAX_VALUE),
                        weightKg = set.decimal("weightKg", "训练重量", 0.0..1000.0), reps = reps, kind = kind,
                        rpe = set.optionalDecimal("rpe", "RPE", 1.0..10.0),
                        rir = set.optionalInteger("rir", "RIR", 0..20), completedAt = setCompletedAt,
                    )
                    if (sets.size > MAX_SETS) invalid("训练组总数过多，请选择较小的备份文件。")
                }
            }
            if (status == WorkoutEntity.STATUS_COMPLETED && completedSetCount == 0) invalid("已完成训练缺少有效完成组，请先在原设备核对记录。")
        }
        unique(workouts.map { it.id }, "训练 ID")
        unique(workoutExercises.map { it.id }, "训练动作 ID")
        unique(sets.map { it.id }, "训练组 ID")
        if (workouts.count { it.status == WorkoutEntity.STATUS_ACTIVE } > 1) invalid("备份包含多次进行中的训练，请先在原设备结束多余的训练。")
        val templates = mutableListOf<WorkoutTemplateEntity>()
        val templateExercises = mutableListOf<TemplateExerciseEntity>()
        root.rows("templates", "模板", MAX_TEMPLATES).forEach { row ->
            val id = row.identifier()
            val createdAt = row.timestamp("createdAt", "模板创建时间")
            val updatedAt = row.timestamp("updatedAt", "模板更新时间")
            if (updatedAt < createdAt) invalid("模板更新时间早于创建时间，请先在原设备核对模板。")
            templates += WorkoutTemplateEntity(id, row.text("name", "模板名称", 80), createdAt, updatedAt)
            val parts = row.rows("exercises", "单模板动作", 100)
            if (parts.isEmpty()) invalid("模板中没有动作，请先在原设备补全模板。")
            unique(parts.map { it.integer("position", "模板动作顺序", 0..Int.MAX_VALUE) }, "同模板的动作顺序")
            unique(parts.map { it.identifier("exerciseId") }, "同模板的动作")
            parts.forEach { part ->
                val exerciseId = part.identifier("exerciseId")
                if (exerciseId !in exerciseIds) invalid("模板引用了备份中不存在的动作，请重新导出完整备份。")
                templateExercises += TemplateExerciseEntity(
                    id = part.optionalIdentifier("id") ?: UUID.randomUUID().toString(), templateId = id, exerciseId = exerciseId,
                    position = part.integer("position", "模板动作顺序", 0..Int.MAX_VALUE),
                    targetSets = part.integer("targetSets", "模板目标组数", 1..12),
                    targetReps = part.integer("targetReps", "模板目标次数", 1..1000),
                    targetWeightKg = part.decimal("targetWeightKg", "模板目标重量", 0.0..1000.0),
                    restSeconds = part.integer("restSeconds", "模板组间休息", 0..3600),
                )
                if (templateExercises.size > MAX_PARTS) invalid("模板动作总数过多，请选择较小的备份文件。")
            }
        }
        unique(templates.map { it.id }, "模板 ID")
        unique(templateExercises.map { it.id }, "模板动作 ID")
        val favorites = if (!root.has("favorites")) emptyList() else root.rows("favorites", "收藏", MAX_EXERCISES).map { row ->
            val exerciseId = row.identifier("exerciseId")
            if (exerciseId !in exerciseIds) invalid("收藏引用了备份中不存在的动作，请重新导出完整备份。")
            FavoriteEntity(exerciseId, row.timestamp("createdAt", "收藏时间"))
        }
        unique(favorites.map { it.exerciseId }, "收藏动作")
        val completedWorkoutIds = workouts.filter { it.status == WorkoutEntity.STATUS_COMPLETED }.map { it.id }.toSet()
        val xp = root.rows("xpTransactions", "XP 记录", MAX_WORKOUTS).map { row ->
            val workoutId = row.identifier("workoutId")
            if (workoutId !in completedWorkoutIds) invalid("XP 记录没有对应的已完成训练，请重新导出完整备份。")
            XpTransactionEntity(row.identifier(), workoutId, row.integer("amount", "单次训练 XP", 0..30),
                row.text("reason", "XP 原因", 1_000, allowBlank = true), row.timestamp("createdAt", "XP 时间"))
        }
        unique(xp.map { it.id }, "XP 记录 ID")
        unique(xp.map { it.workoutId }, "XP 对应训练")
        val achievements = root.rows("achievements", "成就", 100).map { row ->
            UserAchievementEntity(row.identifier(), row.timestamp("unlockedAt", "成就解锁时间"))
        }
        unique(achievements.map { it.id }, "成就 ID")
        return TrainingBackup(exportedAt, profile, exercises, workouts, workoutExercises, sets, templates,
            templateExercises, favorites, xp, achievements)
    }

    private fun JSONObject.objectValue(key: String, label: String): JSONObject =
        opt(key) as? JSONObject ?: invalid("${label}缺失或格式无效，请选择完整备份。")

    private fun JSONObject.rows(key: String, label: String, maximum: Int): List<JSONObject> {
        val array = opt(key) as? JSONArray ?: invalid("${label}列表缺失或格式无效，请选择完整备份。")
        if (array.length() > maximum) invalid("${label}数量超过可恢复上限，请选择较小的备份文件。")
        return (0 until array.length()).map { array.opt(it) as? JSONObject ?: invalid("${label}列表包含无效记录，请重新导出备份。") }
    }

    private fun JSONObject.text(key: String, label: String, maximum: Int, allowBlank: Boolean = false): String {
        val value = opt(key) as? String ?: invalid("${label}缺失或格式无效，请重新导出备份。")
        if (value.length > maximum || (!allowBlank && value.isBlank())) invalid("${label}为空或过长，请先在原设备核对内容。")
        return value
    }

    private fun JSONObject.identifier(key: String = "id"): String = text(key, "记录标识", 256)
    private fun JSONObject.optionalIdentifier(key: String): String? = if (isAbsent(key)) null else identifier(key)
    private fun JSONObject.isAbsent(key: String) = !has(key) || isNull(key)

    private fun JSONObject.boolean(key: String, label: String): Boolean =
        opt(key) as? Boolean ?: invalid("${label}必须为布尔值，请重新导出备份。")

    private fun JSONObject.longNumber(key: String, label: String): Long {
        val number = opt(key) as? Number ?: invalid("${label}必须为整数，请重新导出备份。")
        return try { BigDecimal(number.toString()).longValueExact() } catch (_: RuntimeException) {
            invalid("${label}必须为有效范围内的整数，请先在原设备核对内容。")
        }
    }

    private fun JSONObject.integer(key: String, label: String, range: IntRange): Int {
        val value = longNumber(key, label)
        if (value < range.first || value > range.last) invalid("${label}超出允许范围，请先在原设备核对内容。")
        return value.toInt()
    }

    private fun JSONObject.optionalInteger(key: String, label: String, range: IntRange): Int? =
        if (isAbsent(key)) null else integer(key, label, range)

    private fun JSONObject.timestamp(key: String, label: String): Long = longNumber(key, label).also {
        if (it < 0) invalid("${label}无效，请先在原设备核对时间。")
    }

    private fun JSONObject.optionalTimestamp(key: String, label: String): Long? = if (isAbsent(key)) null else timestamp(key, label)

    private fun JSONObject.decimal(key: String, label: String, range: ClosedFloatingPointRange<Double>): Double {
        val number = opt(key) as? Number ?: invalid("${label}必须为数字，请重新导出备份。")
        val value = number.toDouble()
        if (!value.isFinite() || value !in range) invalid("${label}超出允许范围，请先在原设备核对内容。")
        return value
    }

    private fun JSONObject.optionalDecimal(key: String, label: String, range: ClosedFloatingPointRange<Double>): Double? =
        if (isAbsent(key)) null else decimal(key, label, range)

    private fun <T> unique(values: List<T>, label: String) {
        if (values.size != values.toSet().size) invalid("${label}重复，请重新导出完整备份，避免恢复冲突。")
    }

    /** Android and JVM org.json differ in leniency and duplicate-key handling. Validate both identically. */
    private class JsonSyntaxValidator(private val text: String) {
        private var cursor = 0

        fun validate() {
            value(0)
            whitespace()
            if (cursor != text.length) malformed()
        }

        private fun value(depth: Int) {
            whitespace()
            when (peek()) {
                '{' -> objectValue(depth + 1)
                '[' -> arrayValue(depth + 1)
                '"' -> stringValue(capture = false)
                't' -> literal("true")
                'f' -> literal("false")
                'n' -> literal("null")
                '-', in '0'..'9' -> numberValue()
                else -> malformed()
            }
        }

        private fun objectValue(depth: Int) {
            checkDepth(depth)
            cursor++
            whitespace()
            if (consume('}')) return
            val names = HashSet<String>()
            while (true) {
                whitespace()
                if (peek() != '"') malformed()
                val name = stringValue(capture = true)!!
                if (!names.add(name)) invalid("JSON 中存在重复字段，请重新选择未修改的 GRADUS 备份。")
                whitespace()
                expect(':')
                value(depth)
                whitespace()
                if (consume('}')) return
                expect(',')
            }
        }

        private fun arrayValue(depth: Int) {
            checkDepth(depth)
            cursor++
            whitespace()
            if (consume(']')) return
            while (true) {
                value(depth)
                whitespace()
                if (consume(']')) return
                expect(',')
            }
        }

        private fun stringValue(capture: Boolean): String? {
            expect('"')
            val decoded = if (capture) StringBuilder() else null
            while (cursor < text.length) {
                val character = text[cursor++]
                when {
                    character == '"' -> return decoded?.toString()
                    character == '\\' -> {
                        if (cursor >= text.length) malformed()
                        val escaped = when (val escape = text[cursor++]) {
                            '"', '\\', '/' -> escape
                            'b' -> '\b'
                            'f' -> '\u000C'
                            'n' -> '\n'
                            'r' -> '\r'
                            't' -> '\t'
                            'u' -> {
                                if (text.length - cursor < 4) malformed()
                                var code = 0
                                repeat(4) {
                                    val digit = when (val hex = text[cursor++]) {
                                        in '0'..'9' -> hex - '0'
                                        in 'a'..'f' -> hex - 'a' + 10
                                        in 'A'..'F' -> hex - 'A' + 10
                                        else -> malformed()
                                    }
                                    code = code * 16 + digit
                                }
                                code.toChar()
                            }
                            else -> malformed()
                        }
                        decoded?.append(escaped)
                    }
                    character < ' ' -> malformed()
                    else -> decoded?.append(character)
                }
            }
            malformed()
        }

        private fun numberValue() {
            consume('-')
            if (!consume('0')) {
                if (peek() !in '1'..'9') malformed()
                while (peek() in '0'..'9') cursor++
            }
            if (consume('.')) {
                if (peek() !in '0'..'9') malformed()
                while (peek() in '0'..'9') cursor++
            }
            if (consume('e') || consume('E')) {
                if (!consume('+')) consume('-')
                if (peek() !in '0'..'9') malformed()
                while (peek() in '0'..'9') cursor++
            }
        }

        private fun literal(expected: String) {
            if (!text.startsWith(expected, cursor)) malformed()
            cursor += expected.length
        }

        private fun whitespace() {
            while (true) when (peek()) {
                ' ', '\t', '\r', '\n' -> cursor++
                else -> return
            }
        }

        private fun peek(): Char = text.getOrNull(cursor) ?: '\u0000'
        private fun consume(character: Char): Boolean = if (peek() == character) { cursor++; true } else false
        private fun expect(character: Char) { if (!consume(character)) malformed() }
        private fun checkDepth(depth: Int) {
            if (depth > 24) invalid("文件嵌套层级过多，请选择 GRADUS 导出的原始备份。")
        }
        private fun malformed(): Nothing = invalid("JSON 内容格式无效，请选择完整、未修改的 GRADUS 备份。")
    }

    private class InvalidBackup(message: String) : IllegalArgumentException(message)
    private fun invalid(message: String): Nothing = throw InvalidBackup(message)
}
