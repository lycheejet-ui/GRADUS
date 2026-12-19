# HANDOFF.md — GRADUS 工程交接文档

> **本文件是当前状态与断点的唯一交接文档。** 接手前先读本文件，再读 [AGENTS.md](AGENTS.md)、[ARCHITECTURE.md](ARCHITECTURE.md)、[CONTRIBUTING.md](CONTRIBUTING.md)。
>
> - **最后更新**：2026-12-19 16:00（GMT+8）
> - **仓库**：`/Users/JethroLai/agy-test/GRADUS`　**远端**：`https://github.com/lycheejet-ui/GRADUS`（Public，`main`）
> - **发布基线**：`v0.3.0-beta`，提交 `0abd5e5`，`versionCode 3` / `versionName 0.3.0-beta`
> - **当前代码**：`0.5.0-beta` 预览（`versionCode 5`，**未发布**），本地与 `origin/main` 已同步；`GRADUS-v2/`、`pkg/redesign-v2/` 已入库

---

## 0. 当前交接摘要

1. **已发布**：`v0.3.0-beta`（2026-12-17）包含模板动作排序、新 launcher 图标、AI 单阶段直接发送；验证 82 单测 / 15 设备测试 / Lint 0 error 8 warning / PWA 7 项。Release 与 CI 均正常。
2. **已提交的功能改动（未发布）**：模板增量导入当前训练、AI 计划个人资料/收藏单独授权、选择式计划流程（选肌群 → 生成可勾选动作、按 2.5 kg 调整重量 → 保存模板并创建/续接训练）、模板部位筛选与 `template-picker` 路由、各页 AI 入口。验证结果见 §2.3；设备测试因环境未复跑。
3. **v2 视觉系统已落地预览版 `0.5.0-beta`**（2026-12-18，本地预览、未发布）：已完成 `GRADUS-v2`（"琥珀 + 递增柱"）深/亮双主题 Token、v2 启动图标（含自适应与 5 档 mipmap）、递增柱与六角徽章组件（`presentation/StepBars.kt`）及 5 个主 Tab 视觉升级，版本升至 `versionCode 5` / `versionName 0.5.0-beta`。**未改动 `TrainingRules.kt` 与 Room `version = 1`**（Lv7 后 ★、免断卡及独立新页面仍待确认）。单测 **86/86**、Lint **0 error / 5 warning / 0 hint**（0 代码警告）、`assembleDebug`（23,079,207 B）与 `assembleDebugAndroidTest` 均通过；`connectedDebugAndroidTest` 未运行。
4. **首要风险未变**：Room `version = 1` 无任何迁移；真实 AI API 调用从未验证；动作图片授权未确认。

### 状态一览

| 维度 | 状态 | 证据 |
| --- | --- | --- |
| 已发布版本 | `v0.3.0-beta`（prerelease） | tag `v0.3.0-beta` → `0abd5e5`；Release id `486280623`；asset `GRADUS-0.3.0-beta-debug.apk` **22,559,349 B**，SHA256 `d55a06e004e403ff0f43e4d9e54987e621345cf893323c21392fa1bd6db0ecc9` |
| 已发布验证 | 82 单测 / 15 设备测试 / Lint 0-8 / PWA 7 | 2026-12-17；详见 §1.3 |
| 同步状态 | 已提交并推送到 `origin/main`，工作区干净 | 2026-12-19；代码、文档、设计包分 3 个提交 |
| 当前代码单测 | **86/86 通过**（0 失败 0 跳过；`AiCoachViewModelTest` 23） | 2026-12-19 00:40；`android/app/build/reports/tests/testDebugUnitTest/index.html` |
| 设备测试 | **未复跑**（源文件 18 项；`assembleDebugAndroidTest` 通过） | `android/app/src/androidTest/` 4 个类；无 connected 结果 |
| Lint | **0 error / 5 warning / 0 hint**（0 代码级警告） | 2026-12-19 00:40；`android/app/build/reports/lint-results-debug.html` |
| 当前调试 APK | 已构建 `0.5.0-beta`（2026-12-19 00:40，**23,079,207 B**，SHA256 `ae89ec4b…e2f7d4`） | `android/app/build/outputs/apk/debug/app-debug.apk`（本地产物，非发布资产） |
| v2 设计包 | 已入库；主题/图标/递增柱/5 主 Tab 已落地 `0.5.0-beta` 预览；待确认规则与新页面未实现 | `GRADUS-v2/`、`pkg/redesign-v2/`；`ui/theme/*`、`presentation/StepBars.kt` |
| 真实 AI 调用 | **从未验证** | 无有效 Key 端到端记录 |
| 数据库迁移 | **不存在** | `GradusDatabase` `version = 1`，无 `Migration` |

---

## 1. 已发布基线 `v0.3.0-beta`（2026-12-17）

### 1.1 版本内容

- **模板动作排序**：`presentation/TemplateOrderViewModel.kt`（84 行）实现 `move(partId, ±1)` 与越界拒绝，`changed` 为派生属性；已有模板可"调整动作顺序"，从模板启动按保存顺序排列并保留动作 ID 与全部目标参数。
- **launcher 图标 v2**：点对称台阶图形，重写 `ic_launcher_foreground.xml` / `ic_launcher_monochrome.xml`，补齐 `mipmap-mdpi` / `hdpi` / `xhdpi` / `xxhdpi` 四档密度。
- **AI 发送流程简化**：移除 `prepareSend()` / `confirmSend()` 两阶段与原始 JSON 请求确认弹窗；点击"发送"后在同一个 `viewModelScope` 内构建上下文并直接请求；保留训练数据授权拦截、模板保存二次确认、准备/联网阶段取消。
- 同步文档：`CONTRIBUTING.md` 第 1、2 条约束改为"用户主动发送"+"训练数据须授权"；`docs/ai-privacy.md` 改为直接发送说明。

### 1.2 发布记录

| 项 | 值 |
| --- | --- |
| 提交 / 标签 | `0abd5e5` `feat(android): 模板动作排序、新图标体系与 AI 发送流程简化，升至 0.3.0-beta`；annotated tag `v0.3.0-beta` |
| Release | id `486280623`，`prerelease = true`；`https://github.com/lycheejet-ui/GRADUS/releases/tag/v0.3.0-beta` |
| 资产 | `GRADUS-0.3.0-beta-debug.apk`，asset id `895567022`，22,559,349 字节，SHA256 `d55a06e004e403ff0f43e4d9e54987e621345cf893323c21392fa1bd6db0ecc9` |
| CI | Android CI 在 `0abd5e5` 上 success |
| 上一版本 | `v0.2.0`（prerelease，release id `484506110`，资产 22,878,914 B，SHA256 `4839497e…0c7da`） |

提交历史（旧 → 新）：`06d0681` 首个版本 → `1a6f334` 许可证拆分 → `17f7790` CI 版本升级 → `1505def` 许可描述修正 → `c4551e5` 0.2.0 代码 → `99b91c0` 0.2.0 文档 → `a69e91a` / `0cbc4c4` 调研素材移出 → `0abd5e5` 0.3.0-beta。

### 1.3 发布基线验证（2026-12-17）

| 检查 | 结果 |
| --- | --- |
| `./gradlew clean testDebugUnitTest assembleDebug assembleDebugAndroidTest lintDebug` | 全通过 |
| 单元测试 | **82 项**：`TrainingBackupParserTest` 23 / `AiCoachViewModelTest` 19 / `AiResponseParserTest` 11 / `TrainingInsightsTest` 8 / `TrainingContextBuilderTest` 8 / `TrainingRulesTest` 7 / `BackupFileReaderTest` 3 / `WeeklyReportReminderTest` 3 |
| 设备测试 | **15 项**全通过（模拟器 `Medium_Phone_API_37.0`）：`WorkoutRepositoryInstrumentedTest` 5 / `TrainingBackupInstrumentedTest` 5 / `TemplateOrderingInstrumentedTest` 3 / `WorkoutDeletionInstrumentedTest` 2 |
| Lint | **0 error / 8 warning / 0 hint**；8 条全部为版本更新提示（1 条 `AndroidGradlePluginVersion`、4 条 `GradleDependency`、3 条 `NewerVersionAvailable`），无代码级问题 |
| 发布 APK | 22,559,349 字节（debug 签名），SHA256 见上 |
| PWA | `npm test` 7 项通过；`npm start` 端口 4173；Service Worker `gradus-shell-v4` |
| **未验证** | 真实 AI API 调用；最低 API 真机；换机/重装恢复；不同云文件提供程序；Room 迁移（无案例）；横屏/大屏 |

---

## 2. 本轮改动（2026-12-17 至 2026-12-18，已提交，未发布）

已跟踪改动 30 个文件（+1,245 / −340）：代码与资源 21 个、文档 9 个（含 `NOTICE.md`）；另新增 `StepBars.kt`、`AGENTS.md`、`HANDOFF.md`、`GRADUS-v2/`、`pkg/redesign-v2/`。

### 2.1 改动文件

| 文件 | 改动 | 说明 |
| --- | --- | --- |
| `data/WorkoutRepository.kt` | +48 / −15 | 新增 `importTemplateIntoActiveWorkout(templateId, preferTemplateTargets = false)`；抽出 `addTemplateExerciseToWorkout(...)` 复用于 `startTemplate` |
| `ai/AiCoachViewModel.kt` | +124 / −35 | 新增 `includeProfileContext`、`setProfileContext()`、`profile()` / `favoriteExerciseIds()` 接口、`savedTemplateIds` 事件；选择式计划流程：`selectedPlanFocus`、`generatePlan()`、`setPlanExerciseSelected()`、`adjustPlanExerciseWeight()`、`confirmPlanImport()` |
| `ai/AiCoachScreen.kt` | +153 / −65 | 计划任务改为肌群选择 + 动作勾选 + 2.5 kg 重量调整；个人资料与训练记录分开授权；收集 `savedTemplateIds` 回调 `onTemplateSaved` |
| `presentation/CoreScreens.kt` | +267 / −26 | 首页 AI 建模板按钮与复盘卡片、模板部位筛选/选择模式/AI 入口、训练页模板导入与 AI 入口、空状态改版、v2 视觉样式 |
| `presentation/GradusApp.kt` | +78 / −15 | `template-picker` 路由；`PLAN_GENERATION` 路由注入 `onTemplateSaved` 自动开始并导入；v2 底部导航 |
| `presentation/GradusViewModels.kt` | +43 / −1 | `HomeViewModel.importTemplate(id, onImported, onError, preferTemplateTargets)`；`HomeState` 新增周 XP、连续与本周训练日字段 |
| `presentation/ProgressScreens.kt` | +17 / −7 | v2 视觉样式 |
| `presentation/StepBars.kt`（新增） | 318 行 | 递增柱、周连续条与六角徽章组件 |
| `ui/theme/Color.kt` / `Theme.kt` / `Type.kt` / `Dimensions.kt` | +106 / −79 | v2 "琥珀 + 递增柱" 深/亮 token 与 `GradusTokens` 扩展色；字体仍降级 `SansSerif` |
| `res/drawable/ic_launcher_*`、`res/mipmap-*/ic_launcher.png`、`res/values/styles.xml` | 图标与主题色 | v2 琥珀图标与启动背景 |
| `android/app/build.gradle.kts` | +2 / −2 | `versionCode 3 → 5`、`versionName 0.3.0-beta → 0.5.0-beta` |
| `test/.../ai/AiCoachViewModelTest.kt` | +136 / −28 | 19 → **23** 项；新增未授权不读资料/收藏、选择式流程、按勾选与重量保存、全部取消勾选拒绝 |
| `androidTest/.../data/TemplateOrderingInstrumentedTest.kt` | +123 / −0 | 3 → **6** 项：模板增量导入 2 项、AI 计划导入保留选定重量 1 项 |

> 文档同步改动 `README.md`、`ARCHITECTURE.md`、`CHANGELOG.md`、`CONTRIBUTING.md`、`android/README.md`、`NOTICE.md`、`docs/ai-privacy.md`、`docs/android-backup.md`、`docs/release-checklist.md`，并新增 `AGENTS.md`、`HANDOFF.md`；`GRADUS-v2/`（98 文件，约 4.4 MB）与 `pkg/redesign-v2/`（约 2.7 MB）已入库。

### 2.2 行为规则（已生效，改前先读）

**A. 模板增量导入当前训练 `WorkoutRepository.importTemplateIntoActiveWorkout(templateId, preferTemplateTargets = false)`**

- 必须存在进行中训练，否则抛错"当前没有进行中的训练。"；模板不存在抛错"找不到这个训练模板。"。
- 只追加当前训练**缺少**的动作（按 `exerciseId` 去重），位置接在现有最大 `position` 之后；模板内按 `part.position` 顺序追加。
- 新动作的组：默认优先沿用该动作历史最近一次训练的对应组重量/次数（不足时回退到该次首个组），无历史则用模板目标值；`preferTemplateTargets = true` 时跳过历史、直接使用模板目标重量/次数（AI 计划导入使用）；组数 `targetSets.coerceIn(1, 12)`；`restSeconds` 取模板值。
- 若当前训练是**未动过的自由训练**（`title == "自由训练"`、`templateId == null`、`exerciseParts` 为空且确有缺失动作被导入）→ 更新标题为模板名并写入 `templateId`；否则保留原标题、`templateId`、备注与全部已录组。
- 重复导入同一模板幂等（无缺失动作时不写任何行）；整个操作在 `db.withTransaction` 内，失败整体回滚。

**B. 计划制定个人资料 / 收藏单独授权（`AiCoachViewModel`）**

- `AiCoachState.includeProfileContext` 默认 `false`，仅 `PLAN_GENERATION` 生效；`busy` 时不可切换（`setProfileContext` 同 `setTrainingContext`）。
- 仅当 `task == PLAN_GENERATION && includeProfileContext` 时读取 `store.profile()` 与 `store.favoriteExerciseIds()`；构建 JSON：`profileShared: true`、`goal`、`weeklyTarget`、`preferredWeightUnit`（来自 `profile.units`）、可选 `bodyWeightKg`、`favoriteExercises`（收藏动作的 `nameZh` 列表，排序后输出）。系统提示追加"已单独授权…收藏动作仅代表偏好，不代表能力或医学适宜性"。
- 关闭时**不读取** `profile` / 收藏，系统提示明确"用户没有授权读取已保存的个人资料或收藏动作"。
- 动作目录（仅 `PLAN_GENERATION`）：`allExercises.filter { !it.isCustom || it.id in planFavoriteIds }.sortedWith(favorite 优先).thenBy { nameZh }.take(60)`。即：关闭授权时 = 前 60 个内置动作（按名称）；开启授权时 = 全部内置 + 已收藏自定义动作，收藏优先，共 60 个。
- 训练记录授权 `includeTrainingContext` 仍是独立开关；`PLAN_GENERATION` 不要求开启训练上下文。
- 计划流程不再采用首轮欢迎语和多轮打字访谈；用户从页面选择训练肌群后直接生成动作选项。系统提示要求不追问、不要求输入文字；只有训练记录获授权时，才参考近期工作组建议保守起始重量；不得从体重推断力量或把估算 1RM 当工作重量。

**C. AI 计划确认后直接开始（`GradusApp` + `AiCoachScreen`）**

- `confirmPlanImport()` 保存模板成功后 `templateSavedEvents.trySend(templateId)`（`Channel.BUFFERED` → `savedTemplateIds` Flow）；保存失败不发送；全部动作被取消勾选时提示"至少选一个动作，再开始训练。"，不保存也不发送事件。
- `PLAN_GENERATION` 路由（无论从首页、模板页、训练页还是 `template-picker` 进入）传入 `onTemplateSaved`：先 `startFree()`（已有 active 时返回原训练），再调用 `homeVm.importTemplate(templateId, preferTemplateTargets = true)`；成功后返回或导航至 `workout`，失败 Toast 说明模板已保存但开始/导入失败。
- AI 导入显式优先使用模板目标重量和次数，避免历史预填覆盖用户刚调整的值；普通模板选择继续按历史数据预填。
- 计划动作勾选与重量调整（`setPlanExerciseSelected` / `adjustPlanExerciseWeight`）仅在非 `busy` 且该消息尚未导入时生效；重量按 2.5 kg 步长调整并限制在 0..1000 kg、保留 0.5 kg 粒度。

**D. UI 入口**

- 首页：新增"让 AI 教练帮我建立训练模板"按钮；历史非空时显示"为下一次训练做准备"卡片 + "查看 AI 训练建议"（`POST_WORKOUT_REVIEW`）。
- 模板页：新增肌群筛选 Chip（分组：胸部 / 背部 / 腿部 = 股四头肌+腘绳肌+臀部+小腿 / 肩部 / 手臂 = 二头肌+三头肌 / 核心；未知肌群各自成组并按名称排序）；非选择模式新增"不知道怎么建？让 AI 教练帮你"；选择模式（`template-picker`）标题"按训练部位选模板"，每张卡按钮"导入这套训练"。
- 训练页：空状态改为"今天想练哪里？"并提供 3 个入口（按部位从动作库选动作 / 按部位导入训练模板 / 让 AI 教练帮我建立模板）；已有动作时新增"＋ 导入训练模板"，原"＋ 添加动作"改为"＋ 从动作库添加动作"。
- AI 计划页：胸/背/腿/肩/手臂/核心六个肌群选项；个人资料与训练记录授权分别默认关闭；模型返回计划后可勾选动作、按 2.5 kg 调整重量，点“按所选动作和重量开始训练”即确认、保存并开始。不再显示计划任务的文字输入框；至少需保留一个已勾选动作。
- 新增路由：`template-picker`（复用 `HomeViewModel` + `TemplatesContent(selectionMode = true)`）。

### 2.3 当前验证证据（2026-12-19 00:40）

- `testDebugUnitTest`：**86 tests / 0 failures / 0 skipped**（报告 2026-12-19 00:40；`AiCoachViewModelTest` 23、`TrainingBackupParserTest` 23、`AiResponseParserTest` 11、`TrainingInsightsTest` 8、`TrainingContextBuilderTest` 8、`TrainingRulesTest` 7、`BackupFileReaderTest` 3、`WeeklyReportReminderTest` 3）。新增用例：
  - `planGenerationOnlyReadsProfileAndFavoritesAfterSeparateConsent`：未授权时 `profileReads == 0`、`favoriteReads == 0`、系统提示不含 72.5；开启后读取 1 次、提示含 `bodyWeightKg` / `增肌` / `卧推` / `自定义划船` / `custom-row`，且仍不读训练历史。
  - `planGenerationStartsFromMuscleSelectionWithoutTypingOrReadingUnapprovedData`：选肌群直接生成，不要求文字输入、不读未授权数据。
  - `selectedPlanExercisesAndWeightAdjustmentsAreSavedAsChosen`：按勾选动作与调整后的重量保存模板。
  - `planCannotStartWhenEverySuggestedExerciseIsDeselected`：全部取消勾选时不保存、不开始。
  - `confirmingPlanImportEmitsTemplateIdOnlyAfterSave`：保存成功后 `savedTemplateIds` 发出 `saved-template`。
- `lintDebug`：**0 error / 5 warning / 0 hint**（报告 2026-12-19 00:40；1 条 `AndroidGradlePluginVersion`、1 条 `GradleDependency`、3 条 `NewerVersionAvailable`，0 代码级警告）。
- `assembleDebug` / `assembleDebugAndroidTest`：通过（APK 与测试 APK 于 2026-12-19 00:40–00:41 产出）。
- 调试 APK：`app-debug.apk` **23,079,207 字节**，SHA256 `ae89ec4bffa7ed74c67015557f5e654932f2f0c3cc9bb75b8766e18a9be2f7d4`。
- **未复跑**：`connectedDebugAndroidTest`（源文件 18 项：`TemplateOrderingInstrumentedTest` 6、`TrainingBackupInstrumentedTest` 5、`WorkoutRepositoryInstrumentedTest` 5、`WorkoutDeletionInstrumentedTest` 2）；`android/app/build/reports/androidTests/connected/debug` 为空。

### 2.4 收尾待办

- ✅ 同步文档（`AGENTS.md`、`HANDOFF.md`、`README.md`、`ARCHITECTURE.md`、`CONTRIBUTING.md`、`android/README.md`、`NOTICE.md`、`docs/ai-privacy.md`、`docs/android-backup.md`、`docs/release-checklist.md`）
- ✅ 复跑 `./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest lintDebug`（2026-12-19 00:40：86 单测、Lint 0/5/0）
- ✅ 提交并推送到 `origin/main`（代码、文档、设计包分 3 个提交；工作区干净）
- ⬜ 复跑 `./gradlew connectedDebugAndroidTest`（源文件 18 项；需模拟器 `Medium_Phone_API_37.0` 或真机）
- ⬜ 若本轮改动要发布：当前已是 `versionCode 5` / `0.5.0-beta`，走 `AGENTS.md` §10 发布流程（打 tag、创建 Release、上传 APK）

### 2.5 接手时值得复核的点

- `GradusApp.kt` 的 `coach` 路由内无条件创建 `HomeViewModel`；共享同一仓储，无正确性问题，但可读性可后续整理。
- `templateSavedEvents` 使用 `Channel.BUFFERED`；当前所有 `PLAN_GENERATION` 路由都传入并收集 `savedTemplateIds`。当前 ViewModel 随导航条目销毁，重新进入不会重放旧事件；若未来改为共享 ViewModel，需要显式消费或改用不重放的事件语义。
- `importTemplateIntoActiveWorkout` 仅按 `exerciseId` 去重：模板内若含当前训练已有动作的不同目标参数，不会更新已有动作的组（有意保守）。
- `TemplatesContent` 的肌群分组依赖 `ExerciseCatalog` 的 `muscle` 中文字符串（胸部/背部/股四头肌/腘绳肌/臀部/小腿/肩部/二头肌/三头肌/核心），新增肌群名称会自动成为独立分组。
- 新增设备测试放在 `TemplateOrderingInstrumentedTest.kt` 内而非新文件，类名未改。

---

## 3. 发布与环境操作记录

- 发布时 CI：`.github/workflows/android-ci.yml` 在 `0abd5e5` 上 success；`pwa-ci.yml` 校验 `npm test`、5 个 JS 语法、manifest、SW 缓存 9 条路径存在性。
- 本机发布步骤（已验证可用）：
  1. `export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"`（系统仅注册 JDK 8）；
  2. `cd android && ./gradlew clean testDebugUnitTest assembleDebug assembleDebugAndroidTest lintDebug`；
  3. `git -c http.proxy=$HTTPS_PROXY push` 推 `main` 与 annotated tag；
  4. 用 `git credential fill` 取 token 后以 Python `urllib` 调 GitHub API 创建 prerelease 并上传 APK（`uploads.github.com`，`Content-Type: application/vnd.android.package-archive`）。
- 历史发布：`v0.2.0`（release id `484506110`，22,878,914 B，SHA256 `4839497e…0c7da`）；`v0.3.0-beta`（release id `486280623`，asset id `895567022`，22,559,349 B，SHA256 `d55a06e0…db0ecc9`）。

---

## 4. v2 设计包（已入库；主题/图标/递增柱/5 主 Tab 已落地预览）

### 4.1 位置与内容

| 路径 | 内容 | 状态 |
| --- | --- | --- |
| `GRADUS-v2/`（4.4 MB，98 文件，已入库） | **交付设计包**：`README.txt`、`GRADUS-design-spec.md`（198 行，规范 v2）、`screens-png/`（深色 17 张 00–16，2x）、`screens-png/light/`（亮色 16 张 01–16）、`screens-html/` 同名 HTML（含 `light/`）、`icon/`（25 个文件：dark / amber / light 三套 1024/512/192，`-fullbleed` 直角满版，`icon/android/` 432×432 前景/背景/单色 SVG+PNG） | 已入库；主题 Token、图标、递增柱与 5 主 Tab 已应用于 `0.5.0-beta` 预览，独立新页面未应用 |
| `pkg/redesign-v2/`（2.7 MB，已入库） | **设计探索工作区**：`build/`（`ds.mjs`、`screens.mjs`、`boards.mjs`、`render.mjs`、`cdp.mjs`、`cdp-render.mjs`、`verify.mjs`、`audit.mjs`、`measure.mjs`、`palettes.json`、`probe.*`）、`screens-png/` 10 张（00-concept、01-home、02-workout、03-ranks、04-insights、05-coach、06-profile、07-palettes、08-light、09-tokens）、`fonts/`（`Inter-var.woff2`、`SpaceGrotesk-var.woff2`，SIL OFL 1.1） | 已入库；中间探索产物（3 套配色），最终交付以 `GRADUS-v2/` 为准 |

屏幕编号（`GRADUS-v2`）：00 品牌板（仅深色）· 01 首页 · 02 训练记录 · 03 等级与成就 · 04 洞察 · 05 AI 教练 · 06 个人纪录 · 07 动作库 · 08 我的 · 09 设置 · 10 训练计划编辑 · 11–13 新手引导 1/3 目标、2/3 经验、3/3 起点 · 14 启动页 · 15 等级页（Apex 状态）· 16 首页（免断卡已使用）。

### 4.2 规范 v2 要点（`GRADUS-v2/GRADUS-design-spec.md`）

- 口号：**Every rep. One step higher.** 风格："琥珀 + 递增柱"，明确取代 v1 荧光绿版本。
- 设计原则：递增柱 = 进度，只用于"离目标还差多少"的数据；琥珀只给进度与主操作；数据本机优先、无社交；双主题等价，只引用语义 token。
- 配色（深 / 亮）：bg `#151312` / `#FFF8F3`；surface `#1D1B1A` / `#F7EDE3`；surface-2 `#2A2725` / `#EBDFD3`；surface-3 `#3A3633` / `#DCD0C3`；line `#2F2B28` / `#E4D8CB`；text `#EBE2DA` / `#1F1B16`；text-muted `#A8A29B` / `#5F574E`；accent `#FCBA58` / `#825500`；on-accent `#2B1A00` / `#FFFFFF`；accent-container `#46361E` / `#FFDDB1`；accent-dim `#6B5128` / `#E3BD82`；danger `#FFB4A9` / `#BA1A1A`。对比度：文字组合均 ≥ 4.5；surface-3 / surface 仅 1.3–1.4，只能用于未填充装饰态。
- 字体：Display Space Grotesk 500/700，正文 Inter 400/600 + 系统中文字体；字距只用于拉丁大写；中文标题字距归零。
- 母题组件：递增柱（n 根圆角矩形高度线性递增，已达成 accent、未达成 surface-3、进行中按比例横向填充）；用于本级 XP 12 根、本次训练组数 10 根、等级阶梯 7 根、引导页/启动页 7 根、小尺寸组数标记 3–4 根；周连续条沿用递增造型但高度只表顺序。
- 组件规格：卡片圆角 28、紧凑卡 24、主按钮 48–54 高圆角 26、底部导航高 84、勾选框 40×40、开关 52×30、六角徽章切角八边形等；最小触控目标 iOS 44 / Android 48dp。
- 规则对齐：等级阈值 `[0, 100, 400, 900, 1600, 2500, 3600]`、XP 30/60/300、7 段位名沿用 `TrainingRules`。
- **建议规则（待产品确认，规范 §2/§13）**：
  - Lv7（3600 XP）之后每累计 1000 XP 得 1 颗 ★（"Apex ★3"），无上限；星内进度用 10 根递增柱，每根 100 XP。
  - 连续保护"免断卡"：每自然月自动发 1 张、月初补满、不累积、不可购买、不可手动使用；当天结束仍未完成计划训练日时自动消耗，连续天数不变（当天不 +1），周连续条该日显示斜纹；计划休息日不消耗；用完再漏练连续归零；免断卡不给 XP；首页连续卡右上显示"免断 1 / 1"或"免断 0 / 1"。
  - 连续规则变化：训练日完成、计划休息日按计划度过均不断连续（当前 `TrainingRules.streakSummary` 仅按训练日间隔 ≤3 天计算，**没有**计划休息日与免断卡概念）。
- 规范 §13 待确认清单：Lv7 之后 ★ 规则、免断卡规则是否采用；好友榜暂不做（个人纪录页保留、无社交）；空状态/加载态/错误态/按钮 pressed/disabled 未出稿；动作库缩略图目前是统一图标，正式版需肌群示意图或示范动图。
- 无障碍：选中状态不只靠颜色；纯图标按钮需 `contentDescription`；系统字体放大 130% 时可滚动、关键按钮不被遮挡；Android 12+ 动态取色默认关闭。
- 动效建议：进度柱 400ms ease-out 依次点亮（每根延迟 40ms）；完成一组勾选框 150ms 缩放 + 轻触觉；升级/刷新 PR 卡片描边闪一次 + 触觉；"减少动态效果"时全部关闭。

### 4.3 与当前 Android 实现的差距（落地前需评估）

- `ui/theme/` 已切换为 v2 token（琥珀），但字体仍是系统 `SansSerif` 降级（`pkg/redesign-v2/fonts/` 只有 woff2，Android 需另备 ttf/otf 并随附 OFL 许可）。
- v2 稿包含当前应用**没有**的页面/流程：启动页、3 步新手引导、独立设置页、个人纪录页、训练计划编辑页（目标值编辑）、等级页 Apex 状态、免断卡胶囊/斜纹；当前应用把设置放在"我的"内，无引导/启动页。
- v2 引入当前 `TrainingRules` **没有**的规则：Lv7 之后 ★、免断卡、计划休息日不断连续；一旦实现必须同步 `TrainingRulesTest`、`TrainingInsights`（如需）、`docs/data-model.md`（若需存计划日程/免断卡状态则涉及 schema → 必须同时写 Migration）与 `docs/ai-privacy.md`。
- 设计阶段约定（2026-12-17）："先出 PNG 审核，通过前不得编译、不得改 Android 代码"。2026-12-18 设计包放入仓库后，用户已确认先落地预览版 `0.5.0-beta`（主题/图标/递增柱/5 主 Tab）；**全量信息架构、新页面与 ★/免断卡规则的落地范围尚未确认**——动工前先问清。
- 设计探索脚本注意：`pkg/redesign-v2/build/` 内脚本使用相对导入，**必须放在 `build/` 内运行**（放 `/tmp` 会 `ERR_MODULE_NOT_FOUND`）；`verify.mjs` 对含手机样机的板件按 `.board` 优先查询；PNG 解码须用 PIL（手写解码会因 filter byte 产生 `#000000` 伪影）；此前验证状态 10/10 pass `clean`、`audit` 6/6 fits，其中教练页余量恰好 0（`content=716 pad=716`），加文字需先回收高度。

### 4.4 待决策

1. 是否继续推进 v2 全量信息架构（新页面、独立设置页、个人纪录页、计划编辑页等）与排期；当前 `0.5.0-beta` 仅为视觉预览（未发布）。
2. 是否确认 ★ 与免断卡规则；如确认，免断卡状态与"计划休息日"是否需要持久化（会触发 Room schema 变更 → 迁移先行）。
3. 是否将 Inter / Space Grotesk 打包为 Android 字体资源（需转换 woff2 → ttf/otf 并随附 OFL 许可）；当前仍为系统 `SansSerif` 降级。

---

## 5. 代码地图（当前代码 `0.5.0-beta`，2026-12-19）

Android 主源码 **31 个 `.kt` / 5,675 行**；JVM 测试 **8 个类**；设备测试 **4 个类**。

| 目录 / 文件 | 职责 | 备注 |
| --- | --- | --- |
| `GradusApplication.kt` / `MainActivity.kt` | 应用入口、单 Activity | — |
| `data/Entities.kt` | 10 个 `@Entity` + 4 个 `@Relation` 聚合类 | 含 `ProfileEntity`（`id="me"`，`displayName`、`goal`、`weeklyTarget`、`bodyWeightKg?`、`units`、`darkTheme`） |
| `data/GradusDatabase.kt` | `RoomDatabase` `version = 1`、`exportSchema`、9 个 DAO | **无 Migration** |
| `data/WorkoutRepository.kt` | 训练、模板、收藏、资料、XP、成就、备份快照与事务恢复的唯一写入口 | 新增 `importTemplateIntoActiveWorkout`（§2.2-A） |
| `data/TrainingBackupParser.kt` / `BackupFileReader.kt` | JSON v1 校验（与 DB 解耦）/ 10 MiB 上限 UTF-8 读取 | 23 + 3 项 JVM 测试 |
| `data/ExerciseCatalog.kt` / `ExerciseHelpCatalog.kt` | 53 个内置动作 / 动作讲解文本映射 | 肌群字符串用于模板筛选分组 |
| `domain/TrainingRules.kt` | 纯函数：有效组、容量、1RM、XP、等级、连续、成就 | 74 行；零 Android 依赖 |
| `domain/TrainingInsights.kt` | 纯本地洞察（周间对比、八周量、动作表现、异常候选） | 175 行；不推断疲劳/伤病/漏练 |
| `presentation/GradusApp.kt` | 5 Tab 导航图 + `template-picker` 路由 + `PLAN_GENERATION` 模板保存回调 | 0.5.0-beta 改动 |
| `presentation/CoreScreens.kt` | 首页、模板、模板编辑/排序、动作库、训练页 | 0.5.0-beta 改动（§2.2-D） |
| `presentation/ProgressScreens.kt` | 历史查看/删除、等级、洞察、我的 | 0.5.0-beta 视觉样式 |
| `presentation/GradusViewModels.kt` | `HomeViewModel`、`WorkoutViewModel` 等与 `GradusViewModelFactory` | 新增 `importTemplate` 与周 XP/连续字段 |
| `presentation/TemplateOrderViewModel.kt` | 模板动作排序（84 行） | 0.3.0-beta 新增 |
| `presentation/StepBars.kt` | v2 递增柱、周连续条与六角徽章组件（318 行） | 0.5.0-beta 新增 |
| `presentation/TrainingBackupViewModel.kt` / `TrainingBackupSettings.kt` | 备份导出/恢复预览与确认 | — |
| `presentation/WeeklyReportReminderSettings.kt` | 每周提醒设置卡片 | — |
| `ai/AiProvider.kt` | `OpenAiCompatibleProvider` HTTPS 客户端（42 行起）与 `AiResponseParser`（141 行起） | 1 MB 上限、禁重定向 |
| `ai/AiCoachViewModel.kt` | 直接发送、任务、授权、选择式计划（肌群/勾选/重量）、`AiPlanParser`、`savedTemplateIds` | 0.5.0-beta 改动；`requiresTrainingContext` 拦截在 `send()` |
| `ai/AiCoachScreen.kt` | 教练页 UI、计划肌群/勾选/重量控件、`onTemplateSaved` 收集 | 0.5.0-beta 改动 |
| `ai/CredentialStore.kt` | AES-GCM + Keystore 凭证存储 | — |
| `ai/TrainingContext.kt` | 有界训练摘要（三重上限 + `interpretationLimits`） | — |
| `agent/WeeklyReportReminder.kt` | WorkManager 自续期周提醒（只发通知） | 默认关闭、周日 20:00 |
| `ui/theme/Color.kt` / `Theme.kt` / `Type.kt` / `Dimensions.kt` / `Components.kt` | v2 设计系统（琥珀 token + `GradusTokens` 扩展色）；字体降级 SansSerif；4 个通用组件 | 0.5.0-beta 预览 |
| `app/src/test/`（8 类） | `WeeklyReportReminderTest` 3、`AiCoachViewModelTest` 23、`AiResponseParserTest` 11、`TrainingContextBuilderTest` 8、`BackupFileReaderTest` 3、`TrainingBackupParserTest` 23、`TrainingInsightsTest` 8、`TrainingRulesTest` 7 = **86** | 2026-12-19 00:40 全通过 |
| `app/src/androidTest/`（4 类） | `TemplateOrderingInstrumentedTest` 6（含 2 项模板导入 + 1 项 AI 计划导入重量）、`TrainingBackupInstrumentedTest` 5、`WorkoutDeletionInstrumentedTest` 2、`WorkoutRepositoryInstrumentedTest` 5 = **18** | 源文件 18 项**未复跑** |

PWA：`app/domain.js`、`app/app.js` 等 5 个 JS 文件、`tests/domain.test.js` 7 项、`sw.js` 缓存 `gradus-shell-v4`、`manifest.webmanifest`；与 Android 的已知漂移见 `ARCHITECTURE.md` §9。

---

## 6. 构建与验证命令

```sh
# 本机 macOS：系统默认 JDK 8，必须先导出 JBR
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
cd /Users/JethroLai/agy-test/GRADUS/android

./gradlew testDebugUnitTest          # 当前代码 86 项 / 发布基线 82 项
./gradlew assembleDebug              # 调试 APK
./gradlew assembleDebugAndroidTest   # 设备测试 APK
./gradlew lintDebug                  # 当前基线 0 error / 5 warning / 0 hint
./gradlew connectedDebugAndroidTest  # 需启动模拟器（曾用 Medium_Phone_API_37.0）或真机
```

- 报告位置：单测 `android/app/build/reports/tests/testDebugUnitTest/index.html`；Lint `android/app/build/reports/lint-results-debug.html`；APK `android/app/build/outputs/apk/debug/app-debug.apk`。
- `android/local.properties` 必须存在（`sdk.dir=/Users/JethroLai/Library/Android/sdk`，未入库）。
- PWA：根目录 `npm test`（7 项）、`npm start`（端口 4173，Python 3 静态服务器）。
- 只改文档时无需运行 Gradle；改 Kotlin / 资源后按 `AGENTS.md` §12 DoD 执行并如实记录结果。

---

## 7. 已知缺口与风险（按严重度）

1. **Room schema 无迁移**：`version = 1`，无 `Migration`、无 `MigrationTestHelper` 用例。任何实体改动（含 v2 若需持久化免断卡/计划日程）必须先写迁移与测试，否则已安装用户升级启动即崩溃。
2. **真实 AI 调用从未验证**：默认 Provider `DeepSeek` / Base URL `https://api.deepseek.com` / 模型 `deepseek-flash`；模型名有效性、连通性、响应质量、费用、其他 OpenAI 兼容服务均未验证。
3. **动作资源授权未确认**：50 个动作图片（约 388 KB）+ 42 条讲解文本来自 `omgym-main`，上游注释称抓自 Hevy；MIT 不覆盖。分发前取得授权或替换。
4. **备份恢复真机验收未完成**：不同文件提供程序、换机/重装、最低 API、大文件边界。
5. **最低 API 24 真机、横屏/大屏、发布签名**未验证/未配置；`allowBackup="true"` 策略待定；屏幕方向未锁定。
6. **未实现功能**：历史训练编辑、完整模板编辑（创建时目标值仍默认，仅支持排序）、每周多日计划、动作教学媒体、身体指标时间序列、超级组/递减组、力量排名（`RanksContent` 显示"当前不可用"）、营养、社交、云同步、穿戴设备；以及 v2 的独立新页面与 ★ / 免断卡规则（§4.3）。
7. **v2 全量落地范围与规则未决策**（§4.4）；`GRADUS-v2/` 与 `pkg/redesign-v2/` 均已入库，注意别把探索稿当交付稿。

---

## 8. 环境与踩坑记录（都踩过，直接复用）

1. **JDK**：系统 `JAVA_HOME` 是 JDK 8；Gradle 前必须 `export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"`。
2. **SDK**：`android/local.properties` 未入库，缺失会构建失败。
3. **git 推送**：必须 `git -c http.proxy=$HTTPS_PROXY push`；git 不读 `http_proxy`，直连报 `SSL_ERROR_SYSCALL`；端口每次会话可能变化，先 `echo $HTTPS_PROXY`。
4. **GitHub API**：`gh` keyring token 已失效；用 `git credential fill` 取 token 后 Python `urllib`（配 proxy handler）+ `Authorization: Bearer`。上传资产用 `uploads.github.com` 与 `Content-Type: application/vnd.android.package-archive`。
5. **AGP 9.4.1**：内置 Kotlin 支持，根 `build.gradle.kts` 不 apply `kotlin-android`；不要按旧模板添加。
6. **Lint 基线**：5 条全是版本提示（1 AGP、1 GradleDependency、3 NewerVersionAvailable）；新增任何代码级 warning/hint 都要处理。
7. **字体**：`Type.kt` 全量降级 `FontFamily.SansSerif`（仓库无 Android 字体文件，有意取舍）；`pkg/redesign-v2/fonts/` 的 woff2 只供设计脚本，不是 Android 资源。
8. **恢复清理顺序**：先 `workouts.clear()` / `templates.clear()`，后 `exercises.clear()`（`workout_exercises.exerciseId` 为 `RESTRICT`）。
9. **设计脚本**：必须放 `pkg/redesign-v2/build/` 内运行（相对导入）；`verify.mjs` 取 `.board` 优先于 `.phone`；PNG 解码用 PIL；教练页设计稿 716px 预算余量为 0。
10. **不要提交**：`local.properties`、`*.apk`、`*.jks` / `*.keystore`、`keystore.properties`、`build/`、`.gradle/`、`.workbuddy-ai/`、`omgym-main/`、`research/.browsers/`。
11. **`omgym-main/`** 是第三方参考工程，已 gitignore；不要把它当源码改动或重新入库。
12. **PWA** 与 Android 数据独立、规则有漂移（成就 6 vs 7、1RM 截断 vs 四舍五入、恢复整库替换 vs 按 ID 合并），不要假设改一端另一端同步。

---

## 9. 文档体系与维护约定

| 文档 | 内容 | 何时更新 |
| --- | --- | --- |
| `AGENTS.md` | Agent 工程约束、红线、DoD | 约束 / 阶段 / 基线变化 |
| `HANDOFF.md`（本文） | 当前状态、断点、验证证据、下一步、踩坑 | **每次实质改动后** |
| `README.md` | 项目概览、文档索引、命令、发布验证记录、许可 | 功能 / 版本 / 验证变化 |
| `ARCHITECTURE.md` | 分层、数据模型、AI 数据流、设计系统、构建、缺口 | 结构 / 数据流 / 规则 / 测试数变化 |
| `CHANGELOG.md` | 版本变更，带具体数字与文件位置 | 每个版本与 `[Unreleased]` |
| `CONTRIBUTING.md` | 环境、命令、约定、AI 硬约束、测试写法 | 命令 / 约定 / 测试结构变化 |
| `docs/data-model.md` | 10 表字段级说明 + 改 schema 6 步 | schema 变化 |
| `docs/android-backup.md` | `GRADUS-JSON` v1 格式、恢复流程、限制 | 备份格式 / 流程变化 |
| `docs/ai-privacy.md` | 数据边界、任务范围、传输与凭证、限制 | AI 任务 / 授权 / 校验变化 |
| `docs/release-checklist.md` | 阻断项、发布工程、功能、兼容、已验证项 | 发布前与验证变化 |
| `android/README.md` | Android 构建、功能范围、源码结构、AI / 备份细节 | Android 功能 / 工具链变化 |
| `NOTICE.md` / `LICENSE` | 许可范围 / 纯 MIT 文本 | 第三方资源变化（`LICENSE` 保持纯净） |
| `pkg/GRADUS-design-spec.md` | v1 设计规范（已被 v2 取代，仅作历史参考） | v1 变更 |
| `GRADUS-v2/GRADUS-design-spec.md` | v2 设计规范（当前实现使用；新页面与规则待确认） | v2 定稿 / 规则确认 |
| `pkg/redesign-v2/` | v2 设计探索脚本与产物（已入库） | 仅在继续做设计稿时 |

---

## 10. 决策记录（长期有效）

| 日期 | 决策 | 影响 |
| --- | --- | --- |
| 2026-12-15/16 | 本地优先、无账号无云同步；保留 PWA 作为第二实现但数据独立、不互转 | 改一端不要假设另一端同步 |
| 2026-12-16 | 备份恢复 = 先校验、展示摘要、用户确认后**整库替换不合并**；不含 AI 配置/凭证 | `WorkoutRepository.restoreJson` 与 `TrainingBackupParser` |
| 2026-12-16 | 历史训练只允许删除已完成，级联清理并按剩余重算成就、保留原 `unlockedAt` | `WorkoutRepository.deleteWorkout` |
| 2026-12-16 | 许可证拆分：`LICENSE` 纯标准 MIT，排除条款只进 `NOTICE.md` | GitHub 识别 `mit`；勿往 `LICENSE` 加附加条款 |
| 2026-12-17 | AI 改为**单阶段直接发送**，移除两阶段确认与原始 JSON 弹窗；保留授权与保存模板二次确认 | `AiCoachViewModel`；`CONTRIBUTING.md` §6 |
| 2026-12-17 | 模板支持动作排序（仅排序，目标值仍默认）；launcher 图标换点对称台阶并补全密度 | `TemplateOrderViewModel`、`res/mipmap-*` |
| 2026-12-17 | 发布 `v0.3.0-beta`（prerelease） | §1 |
| 2026-12-17 | v2 设计方向定为"琥珀 + 递增柱"（3 套配色探索后选琥珀）；设计阶段约定"先出 PNG 审核，通过前不得编译、不得改 Android 代码" | `GRADUS-v2/`、`pkg/redesign-v2/` |
| 2026-12-17 晚 | 写入 AI 计划授权/模板增量导入/部位筛选改动（后于 2026-12-18 扩展为选择式计划流程并落地 v2 预览） | §2 |
| 2026-12-18 | 交付设计包 `GRADUS-v2/` 放入根目录；随后落地 v2 视觉预览 `0.5.0-beta`（主题/图标/递增柱/5 主 Tab） | §4；新页面与规则待确认 |
| 2026-12-19 | 同步本地与 GitHub：代码、文档、v2 设计包分 3 个提交推送到 `origin/main`；v2 设计包正式入库 | `GRADUS-v2/`、`pkg/redesign-v2/`；`NOTICE.md` 补充字体许可 |

---

## 11. 下一步（按优先级）

1. **补齐设备测试**（§2.4）：在模拟器 `Medium_Phone_API_37.0` 或真机运行 `./gradlew connectedDebugAndroidTest`（源文件 18 项，重点验证模板增量导入与 AI 计划导入保留重量 3 项）；如需发布 `0.5.0-beta`，走 `AGENTS.md` §10 流程（打 tag、创建 Release、上传 APK）。
2. **确认 v2 全量落地范围与规则**（§4.4）：与用户确认 ★ / 免断卡 / 计划休息日规则、是否继续做独立新页面、是否打包 Inter / Space Grotesk 字体；随后按"新页面（引导/启动/设置/个人纪录/计划编辑）→ 规则实现（先 Migration 再 `TrainingRules` 与测试）"分阶段实施，每阶段更新 `HANDOFF.md`、`CHANGELOG.md`、`ARCHITECTURE.md` §7 与 `docs/`。
3. **真实 AI 调用验证**：有效 Key 跑通 `CHAT` 与 `PLAN_GENERATION` 至少各一次，确认模型名、响应格式（严格 JSON）、费用；记录结果到 `HANDOFF.md`。
4. **数据库迁移能力**：在任何 schema 改动（包括 v2 若持久化免断卡/计划日程）之前建立 `Migration` 框架 + `MigrationTestHelper` 用例。
5. **发布工程与验收**：release 签名、`allowBackup` 策略、最低 API 24 真机、备份恢复真实换机验收、横屏/大屏、动作图片授权处理。

---

## 12. 快速自检命令

```sh
cd /Users/JethroLai/agy-test/GRADUS
git status --short
git log --oneline -5
git diff --stat
ls -la GRADUS-v2 pkg/redesign-v2 | head -20
cat android/app/build/reports/tests/testDebugUnitTest/index.html | sed -n 's/.*summary summary //p' | head -1
```
