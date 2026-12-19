# Changelog

本文件记录 GRADUS 的实质性变更。格式参考 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/)，版本号遵循语义化版本。

每条记录尽量给出可核验的具体依据（文件位置、数值、测试数量），避免空泛描述。

---

## [Unreleased]

2026-12-17 起的功能改动（已提交到 `main`，**尚未发布**）；验证状态与收尾步骤见 `HANDOFF.md` §2。

### Added

- **AI 教练计划制定支持单独授权个人资料与收藏**：新增 `AiCoachState.includeProfileContext`（默认关闭，仅 `PLAN_GENERATION` 生效）与 `setProfileContext()`。开启后读取个人资料（`goal`、`weeklyTarget`、`units`→`preferredWeightUnit`、可选 `bodyWeightKg`）与收藏动作中文名称，动作目录包含已收藏的自定义动作并优先排序（共取 60 个）；关闭时不读取 `profile` 与收藏，系统提示明确声明未授权。`AiCoachViewModelTest` 新增 `planGenerationOnlyReadsProfileAndFavoritesAfterSeparateConsent` 等断言（19 → 23 项）。
- **训练模板增量导入当前训练**：新增 `WorkoutRepository.importTemplateIntoActiveWorkout(templateId)`，仅追加当前训练缺少的动作并排在末尾，新动作沿用历史重量/次数或模板目标值；未动过的自由训练采纳模板名称与 `templateId`，已有记录的训练保留标题、备注与已录组；重复导入幂等，失败整体回滚。新增设备测试 3 项（`TemplateOrderingInstrumentedTest` 3 → 6 项，未复跑）。
- **模板按训练部位筛选与选择模式**：模板列表新增肌群筛选（胸/背/腿/肩/臂/核心及其他肌群）；新增 `template-picker` 路由与选择模式（"按训练部位选模板" → "导入这套训练"）。
- **AI 教练入口**：首页新增"让 AI 教练帮我建立训练模板"与历史非空时的"查看 AI 训练建议"卡片；模板页、训练页空状态与训练中均新增 AI 建模板入口与模板导入入口。
- **AI 计划改为选择式流程**：`AiCoachScreen` 提供胸/背/腿/肩/臂/核心选择、个人资料与训练记录的分开授权、动作勾选及重量加减；“按所选动作和重量开始训练”会确认并保存所选模板、创建或续接训练后直接导入。计划页不要求用户打字。
- **计划模板保存后自动导入**：`AiCoachViewModel.savedTemplateIds` 事件在模板保存成功后发出；教练页从训练页或 `template-picker` 进入时，`GradusApp` 自动调用 `importTemplate` 导入当前训练并返回训练页，失败以 Toast 提示。
- **GRADUS-v2 视觉系统预览版（`0.5.0-beta`，`versionCode = 5`）**：落地"琥珀 + 递增柱"深/亮双主题 Token（`ui/theme/Color.kt`、`Theme.kt`、`Dimensions.kt`、`Type.kt`）、v2 琥珀色启动图标（`drawable/ic_launcher_*` 与 5 档 `mipmap-*/ic_launcher.png`）、递增柱与六角徽章组件（`presentation/StepBars.kt`），并升级底部导航与 5 个主 Tab 视觉样式（`GradusApp.kt`、`CoreScreens.kt`、`ProgressScreens.kt`、`AiCoachScreen.kt`、`GradusViewModels.kt`）；未改动 `TrainingRules.kt` 与 Room `version = 1`（Lv7 ★ 与免断卡待确认）。
- **v2 设计包入库**：新增 `GRADUS-v2/`（98 个文件，约 4.4 MB：`GRADUS-design-spec.md`、深/亮 17 屏 HTML+PNG、三套配色图标与 Android 自适应图标）与 `pkg/redesign-v2/`（设计探索脚本、3 套配色稿与 `fonts/` 下 Inter / Space Grotesk woff2，约 2.7 MB）；`NOTICE.md` 补充设计素材与字体的许可说明。

### Changed

- `PLAN_GENERATION` 从多轮文字访谈改为按训练部位一次生成动作选项；只有训练记录授权后才用历史工作组建议重量。没有可靠记录时重量留给用户调整，不从体重推断力量。
- 动作目录不再限于内置动作：授权收藏时包含已收藏的自定义动作。

### Verification

- 2026-12-19 00:40：`testDebugUnitTest` **86/86** 通过（0 失败 0 跳过；`AiCoachViewModelTest` 23 项）；`lintDebug` **0 error / 5 warning / 0 hint**（1 条 `AndroidGradlePluginVersion`、1 条 `GradleDependency`、3 条 `NewerVersionAvailable`，均为版本更新提示，0 代码级警告）；`assembleDebug` 与 `assembleDebugAndroidTest` 通过。
- 2026-12-19 00:40：构建 `0.5.0-beta` 调试 APK（`android/app/build/outputs/apk/debug/app-debug.apk`），**23,079,207 字节**，SHA256 `ae89ec4bffa7ed74c67015557f5e654932f2f0c3cc9bb75b8766e18a9be2f7d4`（本地产物，未发布）。
- **未复验**：`connectedDebugAndroidTest`（源文件 18 项：`TemplateOrderingInstrumentedTest` 6、`TrainingBackupInstrumentedTest` 5、`WorkoutRepositoryInstrumentedTest` 5、`WorkoutDeletionInstrumentedTest` 2）。
- 文档同步：`AGENTS.md`、`HANDOFF.md`、`README.md`、`ARCHITECTURE.md`、`CONTRIBUTING.md`、`android/README.md`、`docs/ai-privacy.md`、`docs/android-backup.md`、`docs/release-checklist.md`、`NOTICE.md`。

---

## [0.3.0-beta] - 2026-12-17

第三个版本，首个 beta 预发布版。在 `0.2.0` 的基础上新增训练模板动作排序、重做 launcher 图标体系，并简化 AI 教练的发送流程。`versionCode` 由 2 升至 3。

### Added

- Android 训练模板支持动作排序：创建时对已选动作上下移动，已有模板通过"调整动作顺序"修改并保存；从模板启动按保存顺序排列，保留动作 ID 与全部目标参数。新增 `presentation/TemplateOrderViewModel.kt`（84 行）。
- 新增 `TemplateOrderingInstrumentedTest`（3 项）覆盖排序持久化、越界移动拒绝与保存后顺序一致；新增 `AiCoachViewModelTest`（19 项）覆盖授权拦截、任务上下文与取消路径。

### Changed

- Android launcher 使用新版点对称台阶图标，包含自适应前景、背景、Android 13 主题单色图标和旧版 launcher 图标（补全 `mipmap-mdpi` 至 `mipmap-xxhdpi` 共 4 档密度）。
- AI 教练点击"发送"后直接构建上下文并请求，移除原始 JSON 请求确认弹窗；保留训练数据授权与建议模板保存确认，支持准备和联网阶段取消。
- AI 隐私说明与开发约束同步改为主动发送和数据范围授权。

### 验证

- 单元测试 `testDebugUnitTest` 82 项通过（`0.2.0` 为 63 项）；设备测试 15 项通过（`0.2.0` 为 12 项）；`lintDebug` 0 error / 8 warning，8 条全部为依赖版本更新提示。

---

## [0.2.0] - 2026-12-16

第二个版本。在 `0.1.0` 的基础上补齐数据备份恢复与历史训练删除，并清理全部代码级 Lint 警告。`versionCode` 由 1 升至 2。

### Added

- **Android JSON 备份恢复**：读取最大 10 MB（10 MiB）的 UTF-8 `GRADUS-JSON` v1，校验格式、版本、类型、范围、ID、顺序与关联关系；先显示备份时间和数量摘要，用户确认后才完整替换本机数据，不合并记录。
- **事务化恢复**：训练、模板、收藏、个人资料、XP 与成就在同一个 Room 事务中恢复，写入失败全部回滚；补入旧备份中缺少的当前内置动作，保留备份中的 XP 和成就记录。AI 服务配置、凭证、聊天与提醒设置不在备份恢复范围内。
- **历史训练删除**：展开历史记录后可确认删除，关联动作、组和 XP 同步移除，统计与成就按剩余记录更新，仍达标成就保留原 `unlockedAt`。不提供历史训练编辑。
- **备份文档**：新增 `docs/android-backup.md`，说明格式、旧版兼容、流程和边界。

### Changed

- JSON v1 导出补齐收藏与模板动作 ID，可空字段显式写出 `null`；导出在单个 Room 事务中读取一致快照。
- 恢复兼容旧 Android v1 导出：缺少 `favorites` 作为空列表，可空字段缺失与 `null` 等效，缺少模板动作 `id` 时生成 ID。Room Schema 保持 v1。
- 两份 README、架构、数据模型与发布清单同步更新恢复能力和历史删除边界。
- `SectionTitle` 的 `modifier` 提为第一个可选参数（符合 Compose API 约定），16 处调用点改用命名参数 `detail =`，可读性提升。
- `SharedPreferences` 写入改用 `androidx.core.content.edit` KTX 扩展（`AiCoachViewModel`、`WeeklyReportReminder`），消除 2 条 `UseKtx` 警告。

### Verification

- 单元测试由 37 项增至 **63 项**：新增 `TrainingBackupParserTest` 23、`BackupFileReaderTest` 3，原 37 项全部保留。
- 设备测试由 5 项增至 **12 项**：新增 `TrainingBackupInstrumentedTest` 5、`WorkoutDeletionInstrumentedTest` 2，原 5 项全部保留。
- 2026-12-16：`testDebugUnitTest` 63/63、`connectedDebugAndroidTest` 12/12 通过；`assembleDebug` 与 `assembleDebugAndroidTest` BUILD SUCCESSFUL。
- `lintDebug` 为 **0 error / 8 warning**，8 条全部为依赖或 AGP 版本更新提示（1 条 AGP、4 条 GradleDependency、3 条 NewerVersionAvailable），**无代码级警告，且 hint 已清零**（`ProgressScreens.kt:300` 的 `target` 状态改用 `mutableIntStateOf`，消除 `AutoboxingStateCreation`）。
- 严格 JSON 语法及解码后的重名键拒绝、安全错误信息已包含在备份解析测试中。
- 真实 AI 调用、最低 API 真机兼容性、后续数据库版本迁移、不同云文件提供程序及真实换机/重装恢复仍未验收。

### 计划中

- Room schema 迁移路径与 `MigrationTestHelper` 用例（v1 为首版，尚无迁移案例）
- 真实 AI 服务端到端验证（连通性、模型名有效性、费用、第三方兼容性）
- 历史训练编辑；模板编辑补全顺序与目标组数/次数
- 力量排名与按动作/肌群校准的力量等级

---

## [0.1.0] - 2026-12-16

首个可运行的本地 MVP。主交付为原生 Android 应用，根目录保留独立 PWA。

### Added — 训练记录

- **自由训练流程**：开始、添加动作、增删组、完成/撤销组、编辑备注、保存并继续、结束或放弃。
- **训练模板**：创建与删除，支持从模板启动；启动时自动带入同一动作的历史重量与次数。
- **组类型**：工作组、热身组、力竭组；可选 RPE 与 RIR。
- **休息计时**：完成有效组后启动；重新进入训练时按 `completedAt` 恢复剩余秒数，而非从头计时。
- **动作库**：53 个内置动作，支持中英文与别名搜索、肌群筛选、收藏、自定义动作创建与删除。
- **动作讲解**：50 个动作集成示意图，其中 42 个提供文字讲解（动作概述、起始姿势、动作阶段、呼吸节奏、常见错误）。
- **资料与外观**：目标、每周频率 2..6 次、可选体重（上限 500 kg / 1100 lb）、kg↔lb 切换、深浅色主题。

### Added — 进度与激励

- **经验等级**：`floor(sqrt(totalXp / 100)) + 1`，7 档 `Initiate → Apex`（I–VII）。
- **XP 规则**：每次训练最多 30 XP，每日上限 60，周一至周日上限 300。交易记录使用 `workout-complete:$workoutId` 作为主键并配合 `OnConflictStrategy.IGNORE`，重复完成同一训练返回零奖励。
- **连续训练**：按不同训练日累计，允许两个完整休息日（相邻训练日间隔 ≤3 天）；"当前连续"仅在最后一次训练距今 0..2 天时有效。
- **成就 6 项**：`first-workout`、`ten-sessions`、`first-pr`、`ten-tonnes`、`seven-streak`、`hundred-sets`。
- **估算 1RM**：Epley 公式 `weight × (1 + reps / 30)`，Android 侧保留 1 位小数并**截断**。
- **个人最佳**：按动作维度记录估算 1RM 最高的有效组。

### Added — 本地洞察（`domain/TrainingInsights.kt`，175 行）

纯本地、零网络、证据优先的分析器，打开洞察页即计算：

- **本周与上周同期**：按同星期区间比较，避免"本周才过三天就与完整上周对比"造成的失真。
- **近八周训练量趋势**：周维度容量变化。
- **动作周间表现**：按动作的估算 1RM 与容量变化。
- **两类异常候选**：
  - `POSSIBLE_LOAD_ENTRY_ERROR`：近 30 天某组重量 ≥ 此前至少 3 次训练中位重量的 2.5 倍；
  - `POSSIBLE_DUPLICATE_EXERCISE_BLOCK`：同一次训练中存在组数、重量、次数完全相同的动作区块。
- **明确的分析边界**：代码注释与输出均声明不推断疲劳、伤病、准备度或漏练；零重量不被判为错误（自重动作本应为 0）。

### Added — AI 教练

- **7 种任务**：自由提问、训练后复盘、训练周报、训练月报、异常记录检查、长期趋势、计划建议。其中 5 种标记 `requiresTrainingContext = true`，未开启数据授权时直接拦截并提示。
- **两阶段发送**：`prepareSend()` 完全本地生成预览，`confirmSend()` 才发起网络请求。预览中展示服务目标、模型、时间范围、**完整训练摘要**与问题原文。
- **有界上下文**（`ai/TrainingContext.kt`，153 行）：每期最多 16 次训练、每次最多 16 个动作、每个动作最多 20 组。周报/月报/趋势/异常分别使用 7/30/28/30 天窗口，异常任务附 60 天基线；复盘任务取最近一次训练 + 56 天内最多 4 次共享动作训练。
- **解释边界内嵌**：每次请求固定附加 `interpretationLimits`，向模型声明"无计划日程故不能推断漏练""候选异常不得自动修改记录""零重量不单独判错"。
- **会话记忆**：每次附带本会话最近 ≤8 条消息，每条截断至 1800 字符。
- **计划建议校验**：模型返回的 JSON 必须通过动作目录、`sets` 1..6、`reps` 1..30、`weightKg` 0..1000、`restSeconds` 0..600、去重、类型严格性（拒绝 `3.0`、拒绝 `"3"`）等校验；通过后仍需用户**二次确认**才写入模板。
- **洞察页联动**：四个 AI 跳转按钮经 `coach?task=` 路由直接带入对应任务，无需手动选择。

### Added — 每周提醒（`agent/WeeklyReportReminder.kt`，144 行）

- 基于 WorkManager 的每周提醒，使用**自续期的 `OneTimeWorkRequest`** 而非 `PeriodicWorkRequest`，以便精确控制到"周几几点"。
- 默认**关闭**，默认周日 20:00；可在"我的"中选择周一至周日与时间，支持通知权限请求。
- 通知频道 `weekly_training_report`，通知 ID `7101`，点击打开应用。
- **边界约束**：Worker 执行后仅发送通知提醒用户打开洞察页，**不读取训练数据，不调用 AI Provider**。
- 新增 `POST_NOTIFICATIONS` 权限声明。

### Added — 数据与安全

- **JSON 导出**：`GRADUS-JSON` v1，包含 profile、exercises、workouts、templates、xpTransactions、achievements，以及外观设置、训练关联模板 ID、动作休息时长、模板更新时间与目标重量。
- **凭证保护**：API Key 经 AES-GCM 加密存入 `noBackupFilesDir`，密钥保存在 Android Keystore；明文用完立即 `fill(0)` 擦除；导出不包含任何凭证。
- **传输层**：仅接受 HTTPS，拒绝含 `userInfo` / `query` / `fragment` 的 URL；`instanceFollowRedirects = false`；响应体上限 1 MB；响应内容与凭证永不写入日志或错误信息。
- **PWA 侧**：IndexedDB `gradus-local` v2（10 个 store），支持导入（按 ID 合并覆盖）与导出；Service Worker `gradus-shell-v4`。

### Changed

- `CoachTask` 由 3 项（`CHAT` / `WORKOUT_ANALYSIS` / `PLAN_GENERATION`）扩展为 7 项，新增 `POST_WORKOUT_REVIEW`、`WEEKLY_REPORT`、`MONTHLY_REPORT`、`ANOMALY_SCAN`、`TREND_ANALYSIS`，并为每项补充 `requiresTrainingContext` 与 `contextDescription`。
- 训练摘要由"最多最近 4 次已完成训练"改为按任务类型分别构建的有界摘要。
- 导航由 4 个 Tab 扩展为 5 个，新增"洞察"；`GradusApp.kt` 由 102 行增至 111 行。
- `InsightsViewModel` 由仅输出快照改为同时输出本地洞察结论，分析在 `Dispatchers.Default` 上执行。

### Documentation

- 新增 `ARCHITECTURE.md`（12 节）、`CHANGELOG.md`、`CONTRIBUTING.md`、`LICENSE`（标准 MIT 文本）、`NOTICE.md`（许可范围说明）。
- 新增 `docs/data-model.md`：10 张表的字段级定义、索引、`RESTRICT` 与 `CASCADE` 的取舍理由、`timezoneId` 必填原因、schema 变更必做 6 步。
- 新增 `docs/ai-privacy.md`：三种数据状态、两阶段发送、7 种任务的数据范围、三重截断上限、明确不发送的字段、传输层 7 项措施、凭证存储链路。
- 新增 `docs/release-checklist.md`：4 项阻断项（迁移、恢复、资源授权、真实调用）、发布工程、设备兼容性、已验证项、最小动作序列。
- 新增 `.github/workflows/android-ci.yml`：JDK 17 → `testDebugUnitTest` → `assembleDebug` → `assembleDebugAndroidTest` → `lintDebug`，上传测试报告与 debug APK。
- 新增 `.github/workflows/pwa-ci.yml`：`npm test`、`node --check` 语法检查、manifest JSON 校验、Service Worker 缓存路径存在性校验（9 条，`/` 映射到 `index.html`）。
- 修正根 `README.md` 中 Service Worker 版本号（`gradus-shell-v3` → `v4`）。
- 修正 `ARCHITECTURE.md` 凭证文件名（`gradus-ai-credentials` → `gradus-ai-credential.bin`，与 `CredentialStore` 实际值一致）。
- 补全 `ARCHITECTURE.md` §5.5 计划校验的动作数量约束（1..8），此前遗漏。
- 补全两份 README 的测试用例数量、模块清单与授权风险说明。
- **拆分许可证结构**：`LICENSE` 改为纯标准 MIT 文本（21 行），移除其中附加的中文"适用范围说明"。原因：附加段落使 GitHub 将许可证识别为 `Other` 而非 `MIT`，徽章错误，且可能干扰 SPDX 与依赖扫描工具。移出的四项排除说明（动作图片与讲解文本、`research/` 研究资料、`omgym-main/`、第三方依赖与商标）迁入新建的 `NOTICE.md`。
- 更新根 `README.md` 文档索引表，新增 `NOTICE.md` 条目，并将 `LICENSE` 描述改为"标准文本"；重写"第三方资源与许可"节，明确区分许可证正文与范围说明的职责。

### Tests

- JVM 单元测试 **37 项**：`TrainingRulesTest` 7、`AiResponseParserTest` 11、`TrainingInsightsTest` 8、`TrainingContextBuilderTest` 8、`WeeklyReportReminderTest` 3。
- 设备测试 **5 项**：重复完成幂等、空训练拦截、删组位置空洞、Room 关闭重开持久化、导出排除凭证。
- PWA 测试 **7 项**：`node --test tests/*.test.js`。

### Verification

- `testDebugUnitTest` 37/37 通过。
- `assembleDebug`、`assembleDebugAndroidTest` BUILD SUCCESSFUL。
- `lintDebug`：**0 error / 9 warning / 1 hint**，9 个警告全部为依赖版本更新提示。
- 模拟器上 `connectedDebugAndroidTest` 5/5 通过，调试 APK 安装并启动至自由训练页。
- PWA：`npm test` 7/7 通过；JS 语法检查、manifest JSON 校验、Service Worker 缓存路径检查均通过。
- **未验证**：真实 DeepSeek 及其他 OpenAI 兼容服务的调用。

### Known Issues

- 数据库 schema 为 v1 首版，**无迁移实现**。任何实体变更都必须同步编写迁移与迁移测试。
- 初版的数据恢复缺口已由 `0.2.0` 的 Android JSON v1 恢复流程补齐，真实设备恢复验收仍待完成。
- 动作图片与讲解文本来源为本地 `omgym-main`，上游注释称抓取自 Hevy，**无明确授权**。MIT 仅覆盖原创代码，范围界定见 `NOTICE.md`。
- 力量排名未实现，`RanksContent` 明确显示"当前不可用"。
- 屏幕方向未锁定，大屏与横屏体验未验收。
- Android 与 PWA 存在已知业务规则漂移（成就数量 6 vs 7、1RM 截断 vs 四舍五入、恢复策略和格式不同），详见 `ARCHITECTURE.md` §9。

### Version

- 初始版本 `0.1.0`，`versionCode = 1`，应用 ID `com.gradus.app`。
