# Changelog

本文件记录 GRADUS 的实质性变更。格式参考 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/)，版本号遵循语义化版本。

每条记录尽量给出可核验的具体依据（文件位置、数值、测试数量），避免空泛描述。

---

## [Unreleased]

### 计划中

- JSON 导入与恢复能力（当前仅导出，导出**不构成可恢复备份**）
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
- 导出不可恢复，不构成可恢复备份。
- 动作图片与讲解文本来源为本地 `omgym-main`，上游注释称抓取自 Hevy，**无明确授权**。MIT 仅覆盖原创代码，范围界定见 `NOTICE.md`。
- 力量排名未实现，`RanksContent` 明确显示"当前不可用"。
- 屏幕方向未锁定，大屏与横屏体验未验收。
- Android 与 PWA 存在已知业务规则漂移（成就数量 6 vs 7、1RM 截断 vs 四舍五入、导入能力有无），详见 `ARCHITECTURE.md` §9。

### Version

- 初始版本 `0.1.0`，`versionCode = 1`，应用 ID `com.gradus.app`。
