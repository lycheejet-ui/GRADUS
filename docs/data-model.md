# 数据模型参考

Room 数据库 `gradus.db` 的字段级参考。上层结构说明见 [ARCHITECTURE.md §4](../ARCHITECTURE.md#4-数据模型)。

- 数据库版本：**1**（`@Database(version = 1)`，`exportSchema = true`）
- Schema 快照：`android/app/schemas/com.gradus.app.data.GradusDatabase/1.json`
- 表数量：**10**
- DAO 数量：**9**
- **无任何 `Migration` 实现**

## 通用约定

| 约定 | 说明 |
| --- | --- |
| 主键 | 全部为 `String`，值为 UUID（`UUID.randomUUID().toString()`）。`profile` 例外，固定 `"me"`。`exercises` 例外，内置动作用 `ex-1`..`ex-53` |
| 时间戳 | 毫秒 `Long`，来自 `System.currentTimeMillis()`。`completedAt` 为 `Long?`，`null` 表示未完成 |
| 重量 | `Double`，单位**始终为 kg**。显示时才按 `ProfileEntity.units` 换算，不存 lb |
| 位置 | 同层排序用 `position: Int`，配合唯一索引防止重排时出现重复 |
| 外键 | 依赖方用 `CASCADE`，动作表用 `RESTRICT` |

### 为什么动作引用是 `RESTRICT`

`workout_exercises.exerciseId` 与 `template_exercises.exerciseId` 都对 `exercises` 使用 `ForeignKey.RESTRICT`。这是有意的：删除一个动作会静默破坏历史训练的语义——`workout_sets` 里的重量次数还在，但"这是什么动作"永久丢失。`RESTRICT` 让删除动作在数据库层直接失败，迫使应用层先处理引用。

`favorites` 对 `exercises` 使用 `CASCADE`，因为收藏只是标记，动作删除后残留收藏没有意义。

## 表定义

### `exercises` — 动作目录

| 字段 | 类型 | 默认 | 说明 |
| --- | --- | --- | --- |
| `id` | `String` | — | 主键。内置 `ex-1`..`ex-53`，自定义为 UUID |
| `englishName` | `String` | — | 英文名 |
| `nameZh` | `String` | — | 中文名，UI 与 AI 上下文均使用此字段 |
| `muscle` | `String` | — | 目标肌群 |
| `equipment` | `String` | — | 器械类型 |
| `aliases` | `String` | `""` | 别名，用于搜索匹配 |
| `isCustom` | `Boolean` | `false` | 是否为用户自建 |

索引：`muscle`、`equipment`。

内置数据由 `ExerciseCatalog.builtIns` 提供，`ExerciseDao.insertAll` 使用 `OnConflictStrategy.IGNORE`，因此恢复时会保留备份中同 ID 的动作，并补入当前目录中缺失的内置动作。

### `workouts` — 训练会话

| 字段 | 类型 | 默认 | 说明 |
| --- | --- | --- | --- |
| `id` | `String` | — | 主键 |
| `title` | `String` | — | 训练标题 |
| `status` | `String` | `"active"` | `active` 或 `completed`，见 `WorkoutEntity.STATUS_*` |
| `startedAt` | `Long` | — | 开始时间 |
| `completedAt` | `Long?` | `null` | 完成时间。`null` 表示进行中 |
| `notes` | `String` | `""` | 备注 |
| `templateId` | `String?` | `null` | 来源模板。**无外键约束**，模板删除后此字段成为悬空引用 |
| `timezoneId` | `String` | — | **必填**，如 `Asia/Shanghai`，见下方说明 |

索引：`status`、`startedAt`、`completedAt`。

#### `timezoneId` 为什么必填

XP 的"每日上限 60"与"每周上限 300"都以**本地日期边界**为界。如果计算时用 `ZoneId.systemDefault()`：

- 用户跨时区旅行后，历史训练的日期归属会改变，已发放的 XP 与上限判断随之漂移；
- 夏令时切换当天可能出现 23 或 25 小时，同一批记录可能落在不同日期。

记录创建时的时区后，任何时间点的重算结果都与当时一致。`WorkoutRepository` 在读历史时统一用 `ZoneId.of(workout.timezoneId)`，解析失败才回退系统时区。

`templateId` 没有外键是刻意留出的余地：模板是可选的起点，删除模板不应阻碍用户继续查看由它产生的历史训练。

### `workout_exercises` — 训练中的动作

| 字段 | 类型 | 默认 | 说明 |
| --- | --- | --- | --- |
| `id` | `String` | — | 主键 |
| `workoutId` | `String` | — | → `workouts.id`，`CASCADE` |
| `exerciseId` | `String` | — | → `exercises.id`，`RESTRICT` |
| `position` | `Int` | — | 在本次训练中的顺序 |
| `restSeconds` | `Int` | `90` | 该动作的组间休息秒数 |

索引：`workoutId`、`exerciseId`、`(workoutId, position)` **唯一**。

唯一索引的作用是让"删除中间某个动作后重排位置"成为可验证的操作：若重排逻辑写出两个相同 `position`，插入/更新会直接失败，而不是产生顺序不确定的数据。

### `workout_sets` — 组

| 字段 | 类型 | 默认 | 说明 |
| --- | --- | --- | --- |
| `id` | `String` | — | 主键 |
| `workoutExerciseId` | `String` | — | → `workout_exercises.id`，`CASCADE` |
| `position` | `Int` | — | 在该动作中的顺序 |
| `weightKg` | `Double` | — | 重量，kg。`0.0` 表示自重 |
| `reps` | `Int` | — | 次数 |
| `kind` | `String` | `"working"` | `working` / `warmup` / `failure` |
| `rpe` | `Double?` | `null` | 主观用力程度，可选 |
| `rir` | `Int?` | `null` | 余力次数，可选 |
| `completedAt` | `Long?` | `null` | 打勾完成时间。`null` 表示已录入但未完成 |

索引：`workoutExerciseId`、`(workoutExerciseId, position)` **唯一**。

**有效组判定不由数据库负责。** `weightKg >= 0` 且 `reps > 0` 且 `completedAt != null` 才算有效组，判定逻辑在 `domain/isValidSet` 与各聚合函数中。数据库层没有 `CHECK` 约束，因此直接写 DAO 仍可能存入非法组——这是"只在 `WorkoutRepository` 中写库"这条约定的实际原因。

### `workout_templates` — 模板

| 字段 | 类型 | 默认 |
| --- | --- | --- |
| `id` | `String` | — |
| `name` | `String` | — |
| `createdAt` | `Long` | — |
| `updatedAt` | `Long` | — |

索引：`updatedAt`（列表按最近修改排序）。

### `template_exercises` — 模板动作

| 字段 | 类型 | 默认 | 说明 |
| --- | --- | --- | --- |
| `id` | `String` | — | 主键 |
| `templateId` | `String` | — | → `workout_templates.id`，`CASCADE` |
| `exerciseId` | `String` | — | → `exercises.id`，`RESTRICT` |
| `position` | `Int` | — | 顺序 |
| `targetSets` | `Int` | `3` | 目标组数 |
| `targetReps` | `Int` | `8` | 目标次数 |
| `targetWeightKg` | `Double` | `0.0` | 目标重量 |
| `restSeconds` | `Int` | `90` | 休息秒数 |

索引：`templateId`、`exerciseId`、`(templateId, position)` **唯一**。

当前 UI 只支持选择动作，目标值全部走默认。字段已就位，完整编辑属于未实现功能。

### `favorites` — 收藏

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `exerciseId` | `String` | 主键，→ `exercises.id`，`CASCADE` |
| `createdAt` | `Long` | 收藏时间 |

以 `exerciseId` 作主键意味着"收藏"天然幂等，重复收藏不会产生第二行。

### `profile` — 个人资料

| 字段 | 类型 | 默认 |
| --- | --- | --- |
| `id` | `String` | `"me"` |
| `displayName` | `String` | `"训练者"` |
| `goal` | `String` | `"力量提升"` |
| `weeklyTarget` | `Int` | `3` |
| `bodyWeightKg` | `Double?` | `null` |
| `units` | `String` | `"kg"` |
| `darkTheme` | `Boolean` | `true` |

单行表，固定主键 `"me"`。写入用 `OnConflictStrategy.REPLACE`。

`units` 只影响显示与输入换算，`workout_sets.weightKg` 始终存 kg。切换 kg/lb 不会改写历史数据，避免反复换算产生累计舍入误差。

### `xp_transactions` — XP 流水

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `String` | 主键 |
| `workoutId` | `String` | → `workouts.id`，`CASCADE`，**唯一索引** |
| `amount` | `Int` | 本次发放的 XP |
| `reason` | `String` | 固定为 `workout-complete:$workoutId` |
| `createdAt` | `Long` | 发放时间 |

索引：`createdAt`、`workoutId`（**唯一**）。

这是幂等性的**最后一道防线**。应用层在发放前会检查是否已存在该训练的记录，但即使并发或重入导致检查失效，`workoutId` 唯一索引配合 `OnConflictStrategy.IGNORE` 会让第二次插入静默失败。结果是：重复点"完成"不会得到双倍 XP，也不会抛异常打断用户。

XP 以流水形式存储而非单个累计字段，好处是总数可随时用 `SUM(amount)` 重算，不需要担心累计值被错误写入后无法还原。删除历史训练时，对应流水随外键级联移除；恢复备份时保留备份中的 XP 流水，不重新发放奖励。

### `user_achievements` — 已解锁成就

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `String` | 主键，成就标识 |
| `unlockedAt` | `Long` | 解锁时间 |

6 个成就：`first-workout`、`ten-sessions`、`first-pr`、`ten-tonnes`、`seven-streak`、`hundred-sets`。以成就 ID 作主键，重复解锁天然幂等。删除历史训练后按剩余记录重算达成状态，仍达标的成就保留原 `unlockedAt`；备份恢复直接保留校验后的成就记录和解锁时间。

## 关系聚合类

四个 `@Relation` 聚合类用于一次性读取层级数据：

| 类 | 聚合内容 |
| --- | --- |
| `WorkoutWithDetails` | 训练 + `List<WorkoutExerciseWithDetails>` |
| `WorkoutExerciseWithDetails` | 训练动作 + `List<WorkoutSetEntity>` + `ExerciseEntity?` |
| `WorkoutTemplateWithExercises` | 模板 + `List<TemplateExerciseWithDetails>` |
| `TemplateExerciseWithDetails` | 模板动作 + `ExerciseEntity?` |

`ExerciseEntity?` 为可空是有意的：`RESTRICT` 阻止动作被删除，但查询时的 `LEFT JOIN` 语义仍允许 `null`，避免因数据异常导致整条训练读取失败。

## 修改 schema 的必做步骤

当前**没有任何迁移实现**，这是项目最高技术风险。改动任何实体前：

1. 修改 `Entities.kt`。
2. 在 `GradusDatabase` 中递增 `version`。
3. 编写 `Migration(oldVersion, newVersion)`，覆盖所有变更（加列、改类型、加索引、加表）。
4. 在 `Room.databaseBuilder(...).addMigrations(...)` 注册。当前 builder 未调用 `addMigrations`，必须补上。
5. 添加 `MigrationTestHelper` 用例，验证旧版本数据在升级后仍可读。
6. 提交新的 schema 快照到 `app/schemas/`。

遗漏第 3 或第 4 步的后果不是"数据丢失"，而是**已在真机安装旧版的用户升级后启动即崩溃**（`IllegalStateException: Room cannot verify the data integrity`），不能依靠 JSON 恢复路径来修复启动失败。用户只有提前导出的备份才可在重新安装后恢复，尚未导出的数据仍有丢失风险。

## 备份格式与恢复

`WorkoutRepository.exportJson()` 在单个 Room 事务中产出 `GRADUS-JSON` v1 一致快照：

```json
{
  "format": "GRADUS-JSON",
  "schemaVersion": 1,
  "exportedAt": "2026-12-16T05:00:00Z",
  "profile": { },
  "exercises": [ ],
  "favorites": [ ],
  "workouts": [ ],
  "templates": [ ],
  "xpTransactions": [ ],
  "achievements": [ ]
}
```

要点：

- `workouts` 数组同时包含历史训练与当前进行中的训练（若存在）。
- 动作以冗余的 `exerciseName` 附带，便于脱离 `exercises` 表阅读。
- `favorites` 包含动作 ID 与收藏时间，模板动作带 `id`；可空值显式写出 `null`。
- **不包含**任何凭证、API Key、AI 服务配置、会话内容或提醒设置。
- `schemaVersion` 与 Room 版本号**不是同一个概念**：前者是导出格式版本，独立演进。

恢复接受不超过 10 MB（10 MiB）的 UTF-8 Android JSON v1，先完成类型、范围、唯一性和引用校验，再展示摘要供用户确认。`restoreJson()` 重新解析并以单个 Room 事务替换本机数据，失败时回滚，不进行 ID 合并。备份中的动作先恢复，再补入缺少的当前内置动作；AI 服务配置和凭证保持原样。

兼容旧 Android v1：缺少 `favorites` 视为空列表，可空字段缺失与 `null` 等效，模板动作缺少 `id` 时生成新 ID。Room Schema 仍为 v1；JSON 格式兼容不是数据库迁移。PWA 使用不同格式，两端不能直接互相恢复。详见 [Android 备份与恢复](android-backup.md)。
