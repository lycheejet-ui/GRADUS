# GRADUS 架构说明

本文描述 GRADUS 当前代码的实际结构、边界与约束。凡是标注"未实现"的，均为当前确实不存在的功能，不是文档遗漏。

- 适用版本：`0.2.0`（`versionCode = 2`）
- 主交付：`android/` 原生应用
- 保留的第二实现：根目录 PWA（`app/` + `index.html` + `sw.js`）

---

## 1. 总体定位

GRADUS 是本地优先（local-first）的训练记录与 AI 辅助分析应用。三个设计前提决定了全部架构取舍：

1. **无账号、无云同步**。全部数据留在设备上。唯一的出网行为是用户主动确认的 AI 请求。
2. **AI 是可选的分析层，不是数据通路**。没有 API Key 时所有训练功能照常工作。
3. **洞察必须可解释**。能被本地计算的结论不交给模型；交给模型的数据必须在发送前完整展示。

由此产生两条贯穿全项目的硬约束：

- 任何需要联网的能力，都必须先经过一次**本地预览 + 用户确认**。
- 任何模型输出，都必须先经过**本地校验**才能写入数据库。

---

## 2. 交付形态

仓库包含两套彼此独立的实现，这不是过渡期的临时状态，而是有意的保留：

| 形态 | 位置 | 数据存储 | 技术栈 |
| --- | --- | --- | --- |
| 原生 Android（主交付） | `android/` | Room `gradus.db` v1 | Kotlin 2.5.0 / Compose / Material 3 |
| 浏览器 PWA（保留） | 根目录 `app/`、`index.html`、`sw.js` | IndexedDB `gradus-local` v2 | 原生 ES Module，无框架 |

**两端不共享数据，也不做格式互转。** Android 支持 `GRADUS-JSON` v1 的完整替换恢复；PWA 使用自己的格式按 ID 合并覆盖。两者在业务规则上存在已记录的漂移，详见 [§9 双端漂移](#9-双端漂移)。

PWA 的存在价值是：在无 Android 环境时仍能验证业务规则（`tests/domain.test.js` 直接对 `app/domain.js` 断言），并保留一份不依赖 Gradle 工具链的参考实现。

---

## 3. Android 分层

```
app/src/main/java/com/gradus/app/
├── GradusApplication.kt      应用入口，初始化 DB 与动作目录
├── MainActivity.kt           单 Activity，承载 Compose 树
├── data/                     Room 实体、DAO、仓储、静态目录
├── domain/                   纯函数业务规则 + 本地洞察分析
├── presentation/             页面、导航、ViewModel
├── ai/                       Provider、凭证、上下文构建、教练页
├── agent/                    后台提醒（WorkManager）
└── ui/theme/                 设计 token、主题、通用组件
```

依赖方向严格单向：`presentation` → `domain` / `data`，`ai` → `data` + `domain`，`agent` → 仅 WorkManager。`data` 与 `domain` 不反向依赖任何上层。

### 3.1 `data/` — 持久化

| 文件 | 职责 |
| --- | --- |
| `Entities.kt` | 10 个 `@Entity` + 4 个 `@Relation` 聚合类 |
| `GradusDatabase.kt` | `RoomDatabase` 定义与 9 个 DAO 接口 |
| `WorkoutRepository.kt` | 训练、历史删除、备份快照与事务恢复 |
| `TrainingBackupParser.kt` | 与数据库独立的 JSON v1 解析和完整性校验 |
| `BackupFileReader.kt` | 受大小限制的 UTF-8 流读取 |
| `ExerciseCatalog.kt` | 53 个内置动作的静态定义 |
| `ExerciseHelpCatalog.kt` | 动作讲解文本映射 |

**数据库策略**：`version = 1`、`exportSchema = true`，schema 导出到 `app/schemas/`。当前是首版，**没有任何迁移案例**。这是项目最主要的技术风险，见 [§10](#10-已知缺口与风险)。

**仓储是唯一写入入口**。UI 与 AI 层都不直接调用 DAO 的写方法。所有跨表写入都包在 `db.withTransaction { }` 内，包括：开始训练、从模板启动、完成组、结束训练、写入 XP 与成就、历史训练删除及备份恢复。导出也在事务中读取，避免多表数据来自不同时间点。

### 3.2 `domain/` — 业务规则

`TrainingRules.kt`（74 行）是**纯函数集合**，零 Android 依赖，因此可以被 JVM 单元测试直接覆盖，不需要 Robolectric 或设备。

核心不变量：

```kotlin
// 有效组：重量有限且非负（0 表示自重），次数必须为正
fun isValidSet(weightKg: Double, reps: Int): Boolean =
    weightKg.isFinite() && weightKg >= 0.0 && reps > 0

// XP 奖励：单次 ≤30，日 ≤60，周一至周日 ≤300
fun workoutXpReward(existing: List<Pair<Long, Int>>, nowMillis: Long, zone: ZoneId): Int

// 等级：floor(sqrt(xp / 100)) + 1
fun experienceLevel(totalXp: Int): ExperienceLevel

// 连续：相邻训练日间隔 ≤3 天才延续
fun streakSummary(trainingDates: Collection<LocalDate>, today: LocalDate): StreakSummary
```

`TrainingInsights.kt`（175 行）同样是纯本地计算，输出四类结论：本周与上周**同星期区间**的对比、近八周训练量、按动作的估算 1RM 变化、以及两类异常候选（重量录入疑点、重复动作区块）。

该分析器有一条明确的设计约束——**只陈述数据支持的结论**。注释中直接写明不推断疲劳、伤病、准备度或漏练；零重量不被单独判定为错误，因为自重动作本来就该是 0。

### 3.3 `presentation/` — 界面

| 文件 | 职责 |
| --- | --- |
| `GradusApp.kt` | Navigation Compose 图，5 个底部 Tab |
| `CoreScreens.kt` | 训练、动作库、训练详情、模板编辑 |
| `ProgressScreens.kt` | 历史查看/删除、等级、洞察、我的 |
| `GradusViewModels.kt` | 训练、资料与洞察的 ViewModel 及工厂 |
| `TrainingBackupViewModel.kt` | 文件读写、恢复预览和确认状态；跨配置变化保留待恢复内容 |
| `TrainingBackupSettings.kt` | 文件选择、恢复摘要与覆盖确认 |
| `WeeklyReportReminderSettings.kt` | 提醒设置卡片 |

**无 DI 框架**。依赖通过 `GradusViewModelFactory` 手工构造；`AiCoachViewModel` 有独立 `Factory`，因为它需要额外的 `CredentialStore`。

导航结构：`home`（训练）、`ranks`（等级）、`coach`（教练）、`insights`（洞察）、`profile`（我的）。教练页支持带初始任务的深链：

```kotlin
composable("coach?task={task}") { ... }
```

洞察页的四个 AI 跳转按钮正是通过这个带参路由，把 `WEEKLY_REPORT` / `POST_WORKOUT_REVIEW` / `TREND_ANALYSIS` / `ANOMALY_SCAN` 直接带入教练页，省去用户手动选任务。

**状态管理**：全部用 `StateFlow`。训练页的备注写入做了 350 ms 防抖；休息计时在重新进入时按 `completedAt` 恢复剩余秒数；组完成状态通过 `completionOverrides` + `Mutex` 处理并发点击。

### 3.4 `ai/` — 模型接入

| 文件 | 行数 | 职责 |
| --- | --- | --- |
| `AiProvider.kt` | 184 | OpenAI 兼容 HTTP 客户端 + 响应解析器 |
| `CredentialStore.kt` | 111 | API Key 的 AES-GCM 加密存储 |
| `TrainingContext.kt` | 153 | 有界训练摘要构建 |
| `AiCoachViewModel.kt` | 347 | 两阶段发送、计划解析与导入 |
| `AiCoachScreen.kt` | 244 | 教练页 UI |

### 3.5 `agent/` — 后台提醒

`WeeklyReportReminder.kt`（144 行）用 WorkManager 实现每周提醒。关键设计：

- **自续期的 `OneTimeWorkRequest`**，而非 `PeriodicWorkRequest`。Worker 执行完后立即调度下一次，这样能精确控制到"周几几点"，不受 `PeriodicWorkRequest` 最小间隔与漂移的约束。
- 默认**关闭**，默认周日 20:00。设置存于 `SharedPreferences`（`gradus-agent-reminders`）。
- 通知频道 `weekly_training_report`，通知 ID `7101`，点击打开 `MainActivity`。
- **Worker 绝不读取训练数据，也绝不调用 AI Provider。** 它只做一件事：提醒用户去打开洞察页。这是隐私边界的延伸——后台任务不该成为数据出口。

Android 13+ 需要 `POST_NOTIFICATIONS` 运行时权限，已在 `AndroidManifest.xml` 声明并由设置卡片在开启时请求。

---

## 4. 数据模型

10 张表，全部使用字符串主键（UUID），时间戳为毫秒 `Long`。

```
exercises ──┬── favorites
            ├── workout_exercises ──── workout_sets
            └── template_exercises

workouts ───┬── workout_exercises
            └── xp_transactions

workout_templates ─── template_exercises
profile               （单行，id = "me"）
user_achievements
```

关键约束：

| 表 | 约束 |
| --- | --- |
| `workouts` | `status` ∈ {`active`, `completed`}；`timezoneId` 必填 |
| `workout_exercises` | `(workoutId, position)` 唯一；动作删除用 `RESTRICT` |
| `workout_sets` | `(workoutExerciseId, position)` 唯一；级联删除 |
| `xp_transactions` | `workoutId` 唯一 —— **幂等性的数据库级保障** |
| `favorites` | 动作删除时级联 |

`xp_transactions.workoutId` 的唯一索引是重复完成防护的最后一层。即使应用层判断失效，`OnConflictStrategy.IGNORE` 也会让第二次写入静默失败，不会产生双倍 XP。

`WorkoutEntity.timezoneId` 是有意设计：XP 的"每日"与"每周"上限都依赖本地日期边界，跨时区旅行或夏令时切换时，必须用**记录时的时区**而非当前时区来计算，否则历史数据会随设备时区变化而改变。

### 4.1 Android 备份与恢复

`exportJson()` 在单个 Room 事务中构建 `GRADUS-JSON` v1 快照，覆盖 10 张表的数据。导出补齐收藏、模板动作 ID 与可空值，不包含 AI 服务配置、凭证、会话或提醒设置。

恢复分三步：`readTrainingBackup()` 限制 UTF-8 文件最多 10 MB（10 MiB）；`TrainingBackupParser.parse()` 在写库前检查版本、数据类型、数值范围、唯一 ID、顺序和引用；页面展示摘要，用户确认后才调用 `restoreJson()`。仓储再次校验后，在单个事务中按外键依赖顺序清理和重建训练数据。失败时全部回滚，恢复采用完整替换，不合并现有记录。

旧 Android v1 文件缺少 `favorites` 时恢复为空收藏，缺少可空字段与显式 `null` 等效，缺少模板动作 ID 时生成 ID。恢复保留备份中的 XP 与成就记录，并补入当前目录中缺失的内置动作。Room Schema 维持 v1，不涉及数据库迁移。详细字段与上限见 [Android 备份与恢复](docs/android-backup.md)。

### 4.2 历史训练删除

历史页只允许删除已完成训练，确认后调用仓储事务。外键级联清理训练动作、组和关联 XP；统计按剩余记录更新，成就重新计算，仍达标的成就保留原 `unlockedAt`。删除最后一条训练后相应统计、XP 与成就归零。此流程没有增加历史训练编辑能力。

---

## 5. AI 数据流

这是全项目最需要谨慎对待的路径。

### 5.1 两阶段发送

```
用户输入问题
    │
    ▼
prepareSend()  ──── 完全本地，不联网 ────┐
    │                                  │
    ▼                                  │
发送预览对话框                          │
（目标 / 模型 / 时间范围 / 完整摘要 / 问题）│
    │                                  │
    ▼  用户点击确认                     │
confirmSend()  ────────────────────────┘
    │
    ▼
OpenAiCompatibleProvider.complete()  →  HTTPS
    │
    ▼
AiResponseParser.parse()
    │
    ├─ PLAN_GENERATION → AiPlanParser 校验 → 二次确认 → 写模板
    └─ 其他 → 直接展示
```

`prepareSend()` 与 `confirmSend()` 的分离不是 UI 便利性设计，而是**隐私契约的实现**：用户在发出任何数据之前，能看到将要发出的每一个字节。预览中展示的是真实摘要，不是概括描述。

### 5.2 七种任务与上下文窗口

| 任务 | 需要授权 | 数据窗口 |
| --- | --- | --- |
| `CHAT` 自由提问 | 可选 | 近 30 天摘要（开启授权时） |
| `POST_WORKOUT_REVIEW` 训练后复盘 | 是 | 最近一次 + 56 天内 ≤4 次共享动作训练 |
| `WEEKLY_REPORT` 训练周报 | 是 | 近 7 天 vs 前 7 天 |
| `MONTHLY_REPORT` 训练月报 | 是 | 近 30 天 vs 前 30 天 |
| `ANOMALY_SCAN` 异常记录检查 | 是 | 近 30 天 + 60 天基线 |
| `TREND_ANALYSIS` 长期趋势 | 是 | 近 28 天 vs 前 28 天 |
| `PLAN_GENERATION` 计划建议 | 可选 | 近 30 天摘要 + 内置动作目录 |

`requiresTrainingContext = true` 的任务在未开启授权时会被**直接拦截**，不会静默降级为无数据请求。

### 5.3 上下文边界

`TrainingContextBuilder` 强制三重上限：每期最多 16 次训练、每次最多 16 个动作、每个动作最多 20 组。超出部分截断而非报错。

每次构建都固定附加 `interpretationLimits` 字段，向模型声明数据本身的局限：

- 只包含已完成的有效组与已有的 RPE/RIR；
- 没有计划日程，因此**无法推断漏练**；
- 候选异常不得导致自动修改记录；
- 零重量不单独判为错误。

这是把"分析器的诚实性"编码进 prompt，避免模型基于缺失信息编造结论。

此外每次附带本会话最近 ≤8 条消息，每条截断至 1800 字符。

### 5.4 传输层约束

`OpenAiCompatibleProvider` 的安全措施：

- **仅 HTTPS**。`endpoint()` 显式拒绝非 HTTPS、空 host、以及含 `userInfo` / `query` / `ref` 的 URL。
- `instanceFollowRedirects = false` —— 防止重定向绕过 HTTPS 校验。
- **响应体上限 1 MB**，超限立即抛异常，防止恶意或异常响应耗尽内存。
- 协程取消时通过 `cancelWatcher` 主动 `disconnect()`，避免挂起的连接。
- **响应体与凭证永不写入日志或错误信息**。HTTP 错误被映射为固定文案（401/403、404、429、5xx），不拼接原文。

### 5.5 计划输出校验

`PLAN_GENERATION` 返回的 JSON 必须全部通过 `AiPlanParser`：

| 约束 | 范围 |
| --- | --- |
| 动作 | 必须在本次请求授权的动作目录内 |
| 动作数量 | 1..8 |
| `sets` | 1..6 |
| `reps` | 1..30 |
| `weightKg` | 0..1000 |
| `restSeconds` | 0..600 |
| 重复动作 | 拒绝 |
| 缺字段 | 拒绝 |
| 类型欺骗 | 拒绝 `3.0` 这类小数整数、拒绝 `"3"` 这类字符串数字 |

通过校验后仍然**不作为最终结果**：先展示为待评估内容，用户第二次确认才写入 `workout_templates`。因此从模型输出到数据库之间有两道独立关卡。

### 5.6 凭证保护

```
API Key（明文）
    │
    ▼  AndroidKeyStore 中的密钥
AES-GCM 加密
    │
    ▼
noBackupFilesDir/gradus-ai-credential.bin
```

- 密钥本身不出 Keystore，不做任何导出。
- 明文用完立即 `fill(0)` 擦除。
- 存放于 `noBackupFilesDir`，因此**不进入 Android 自动备份**。
- JSON 导出不包含任何凭证字段。
- 聊天会话仅存在于内存，进程结束即消失。

---

## 6. 本地洞察 vs AI 分析

这是本项目的一个明确分工，值得单独说明：

| 维度 | 本地洞察（`TrainingInsightsAnalyzer`） | AI 分析（`AiCoachViewModel`） |
| --- | --- | --- |
| 何时运行 | 打开洞察页即计算 | 用户确认发送后 |
| 是否联网 | 否 | 是 |
| 数据是否离开设备 | 否 | 是（有界摘要） |
| 输出确定性 | 完全确定，可测试 | 不确定 |
| 覆盖范围 | 同期对比、八周趋势、动作表现、记录异常 | 解释、归因、建议、计划 |

设计原则是：**能被确定性计算的事情不交给模型**。模型的价值在于解释与建议，而不是重算平均值。本地洞察先给出事实，AI 再基于这些事实做解读——这样即使用户从不配置 API Key，洞察页依然是完整可用的。

---

## 7. 设计系统

规范文件为 `pkg/GRADUS-design-spec.md` v1.0。

| Token | 深色 | 亮色 |
| --- | --- | --- |
| accent | `#D4FF3A`（Volt） | `#4F6B00`（Moss） |

`Color.kt` 定义语义 token 并通过 `GradusTokens` `CompositionLocal` 向下传递，组件不硬编码颜色。`Components.kt` 只提供 4 个通用组件：`GradusCard`、`SectionTitle`、`Metric`、`EmptyState`。

**已知且有意为之的偏差**：规范要求 Space Grotesk / Inter，但仓库中没有字体文件，`Type.kt` 将全部字族降级为 `FontFamily.SansSerif`，字号与字重体系完整保留。这是资源缺失下的取舍，不是遗漏。若要真正落地规范字体，需将字体文件放入 `res/font/` 并修改 `Type.kt`。

另有一处细节：`SectionTitle` 会检测标题字符是否 `code > 127`（即含中文），若是则将字距归零——中文标题在 Space Grotesk 风格的字距下会显得散乱。

---

## 8. 构建与验证

### 8.1 工具链

| 组件 | 版本 |
| --- | --- |
| AGP | 9.4.1 |
| Gradle Wrapper | 9.6.0 |
| Kotlin Compose 插件 | 2.5.0 |
| KSP | 2.3.15 |
| JDK | 17 |
| compileSdk | 37（minor 1） |
| targetSdk / minSdk | 37 / 24 |

注意：AGP 9.4.1 已内置 Kotlin 支持，根 `build.gradle.kts` **不单独 apply `kotlin-android` 插件**。这是有意配置，不是遗漏。

### 8.2 测试结构

| 类型 | 数量 | 位置 |
| --- | --- | --- |
| JVM 单元测试 | **63** | `app/src/test/` |
| 设备测试 | **12** | `app/src/androidTest/` |
| PWA 测试 | **7** | `tests/domain.test.js` |

单元测试分布：`TrainingBackupParserTest` 23、`AiResponseParserTest` 11、`TrainingInsightsTest` 8、`TrainingContextBuilderTest` 8、`TrainingRulesTest` 7、`BackupFileReaderTest` 3、`WeeklyReportReminderTest` 3。

设备测试分布：`WorkoutRepositoryInstrumentedTest` 5、`TrainingBackupInstrumentedTest` 5、`WorkoutDeletionInstrumentedTest` 2。

**可测试性是分层的直接结果**：`domain/` 是纯函数所以能 JVM 测试；`ai/` 的解析与上下文构建被刻意与网络调用解耦，所以也能 JVM 测试；`data/TrainingBackupParser` 与数据库完全解耦，因此 23 项格式校验用例全部落在 JVM 侧，只有真正需要 Room 与 Android 运行时的部分才进 `androidTest/`。

### 8.3 验证结果（2026-12-16）

```
./gradlew testDebugUnitTest        → 63/63 通过
./gradlew assembleDebug            → BUILD SUCCESSFUL
./gradlew assembleDebugAndroidTest → BUILD SUCCESSFUL
./gradlew lintDebug                → 0 error / 8 warning
./gradlew connectedDebugAndroidTest→ 12/12 通过（模拟器 Medium_Phone_API_37.0）
npm test                           → 7/7 通过
```

本轮连续执行单元测试、APK 构建、测试 APK 构建、Lint 和设备测试均成功。调试 APK 为 22,517,126 字节。

Lint 为 0 个错误、8 个警告，无任何提示。8 条警告全部是依赖或构建工具版本更新提示（1 条 `AndroidGradlePluginVersion`、4 条 `GradleDependency`、3 条 `NewerVersionAvailable`），不存在代码级问题，亦无非阻断项以外的遗留项。

**尚未验证**：不同云文件提供程序、真实换机/重装恢复与大文件的真实设备验收、最低 API 真机兼容性、后续数据库版本迁移、真实 AI 服务调用（连通性、`deepseek-flash` 模型名有效性、实际费用、其他 OpenAI 兼容服务的兼容性）。

---

## 9. 双端漂移

Android 与 PWA 是两份独立实现，以下差异是**已知且当前不打算对齐**的：

| 项 | Android | PWA |
| --- | --- | --- |
| 成就数量 | 6 | 7 |
| 成就 ID 命名 | kebab-case | 另一套命名 |
| 1RM 取整 | **截断** 1 位 | **四舍五入** |
| 数据恢复 | Android JSON v1，确认后完整替换 | 独立格式，按 ID 合并覆盖 |
| API Key 存储 | AES-GCM + Keystore 持久化 | 仅会话内存 |
| 数据库版本 | Room v1 | IndexedDB v2 |
| Service Worker | — | `gradus-shell-v4` |

改动任一端时不要假设另一端同步变化。若 PWA 确定仅作参考保留，应在后续明确标注冻结状态。

---

## 10. 已知缺口与风险

### 风险（按严重度）

1. **Schema 变更无迁移路径**。当前 v1 是首版，没有 `Migration` 实现，也没有 `MigrationTestHelper` 用例。任何实体改动都必须同时编写迁移与迁移测试，否则真机升级会直接崩溃。这是接手时最需要注意的一点。
2. **备份恢复仍需真实设备验收**。Android JSON v1 的校验、预览确认与事务替换路径已实现；跨设备、最低 API、文件提供程序及大文件边界仍需完整验收。备份恢复不能代替数据库版本迁移。
3. **动作图片授权未确认**。`assets/exercises/` 下 50 个图片来自本地 `omgym-main`，上游注释称抓取自 Hevy，仓库内无明确许可证。详见 [§11](#11-第三方资源)。
4. **真实 AI 调用未验证**。

### 未实现功能

历史训练编辑、完整模板编辑（当前仅名称 + 动作多选，目标值走默认）、每周多日计划、动作教学媒体、身体指标时间序列、超级组 / 递减组、力量排名（`RanksContent` 明确显示"当前不可用"）、营养、社交、云同步、穿戴设备、发布签名、账号体系。

屏幕方向未锁定，大屏与横屏体验未专门验收。

---

## 11. 第三方资源

| 资源 | 位置 | 状态 |
| --- | --- | --- |
| 动作图片（50 个） | `android/app/src/main/assets/exercises/` | 来源为本地 `omgym-main`，上游称抓自 Hevy，**无明确授权** |
| 动作讲解文本（42 个） | `android/app/src/main/assets/exercise_details.json` | 同上 |
| `omgym-main/` 参考工程 | 根目录 | 已在 `.gitignore` 中排除，不入库 |
| 竞品研究资料 | `research/` 与根目录三份报告 | 已入库，公开可见 |

**MIT 许可证只覆盖本仓库原创代码**，不覆盖上述第三方内容。分发 APK 或对外发布图片前，必须自行确认使用权限。资源来源的原始记录见 `android/app/src/main/assets/EXERCISE_ASSETS_NOTICE.txt`。

---

## 12. 扩展指引

若要新增功能，按以下位置落位可保持现有分层不被破坏：

| 需求类型 | 落位 | 注意 |
| --- | --- | --- |
| 新的业务计算 | `domain/` 纯函数 | 保持零 Android 依赖，便于 JVM 测试 |
| 新的持久化字段 | `data/Entities.kt` | **必须**同时写 Migration + 迁移测试 |
| 新的写操作 | `WorkoutRepository` 事务方法 | 不要绕过仓储直接调 DAO 写 |
| 新的 AI 任务 | `CoachTask` 枚举 | 明确 `requiresTrainingContext` 与窗口 |
| 新的 AI 输出结构 | `AiPlanParser` 同层校验器 | 模型输出永不可信 |
| 新的后台行为 | `agent/` | 严格遵守"不读数据、不调 AI"边界 |
| 新的视觉 token | `ui/theme/Color.kt` | 通过 `GradusTokens` 传递，不硬编码 |
