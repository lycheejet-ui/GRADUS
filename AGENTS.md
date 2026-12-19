# AGENTS.md — GRADUS 工程约束与协作指南

> 适用于所有在本仓库工作的 AI 编码 Agent 与维护者。**先读 [HANDOFF.md](HANDOFF.md) 了解当前断点与未发布改动**，再按本文件执行。
> 最后更新：2026-12-19

## 0. 一句话定位

GRADUS 是本地优先（local-first）的个人训练记录与 AI 辅助分析应用。**主交付为 `android/` 原生应用**（Kotlin + Jetpack Compose + Material 3 + Room）；根目录 `app/` + `index.html` + `sw.js` 是保留的第二实现（原生 JS PWA）。两端数据完全独立，无同步、无格式互转。

- 仓库：`https://github.com/lycheejet-ui/GRADUS`（Public，MIT 仅覆盖原创代码）
- 发布基线：`v0.3.0-beta`（`versionCode = 3`，`versionName = 0.3.0-beta`），提交 `0abd5e5`
- 当前代码版本：`0.5.0-beta` 预览（`versionCode = 5`），**未发布**；工作区与远端 `main` 已同步，状态、验证证据与下一步一律以 `HANDOFF.md` 为准

## 1. 开工前必读

| 顺序 | 文档 | 用途 |
| --- | --- | --- |
| 1 | `HANDOFF.md` | 当前断点、未发布改动、未验证项、下一步、踩坑记录 |
| 2 | `ARCHITECTURE.md` | 分层、数据模型、AI 数据流、已知风险（尤其 §10） |
| 3 | `CONTRIBUTING.md` | 环境、命令、代码约定、提交规范 |
| 4 | `docs/ai-privacy.md`、`docs/data-model.md` | 修改 AI 或数据层前必读 |
| 5 | `GRADUS-v2/GRADUS-design-spec.md` | 涉及 v2 界面、图标或待确认规则时读；主题/图标/递增柱/5 主 Tab 已落地 `0.5.0-beta` 预览 |

## 2. 当前阶段与红线（务必先看）

1. **v2 视觉系统为预览版，尚未发布**。`0.5.0-beta` 已落地 v2 深/亮主题 Token、琥珀启动图标、递增柱与六角徽章组件（`presentation/StepBars.kt`）及 5 个主 Tab 视觉样式；`GRADUS-v2/`（交付包）与 `pkg/redesign-v2/`（探索工作区）已入库。v2 的独立新页面（启动页、引导、设置、个人纪录、计划编辑、等级 Apex 态）与免断卡胶囊/斜纹**未实现**，改动前先与用户确认范围；不要把预览版写成"已发布"。
2. **v2 规范含尚未确认的产品规则**（`GRADUS-v2/GRADUS-design-spec.md` §2、§13）：Lv7 之后的 ★ 规则、连续保护"免断卡"、计划休息日不断连续。当前 `TrainingRules.kt` **没有**这些规则；实现前必须向用户确认，且涉及 XP / 连续规则时必须同步改测试与文档（若需持久化状态还须先写 Room `Migration`）。
3. **不得覆盖未提交改动**。动任何文件前先看 `git diff`；不要 `git reset --hard`、`git checkout -- .` 或大范围重排。当前工作区应为干净状态，若出现未提交改动须先弄清来源。
4. **不编造验证结果**。测试数量、Lint 结论、APK 大小与哈希必须来自真实命令输出或仓库内报告文件；未运行的验证就写"未运行"。未提交改动不得写成"已发布"。

## 3. 仓库地图

| 路径 | 内容 |
| --- | --- |
| `android/` | 原生 Android 应用（唯一主交付） |
| `android/app/src/main/java/com/gradus/app/data/` | Room 实体、DAO、`WorkoutRepository`（唯一写入口）、动作目录、备份解析/读取 |
| `android/app/src/main/java/com/gradus/app/domain/` | `TrainingRules.kt`（纯函数业务规则）、`TrainingInsights.kt`（纯本地洞察） |
| `android/app/src/main/java/com/gradus/app/presentation/` | 导航、页面、ViewModel、模板排序、备份与提醒设置 |
| `android/app/src/main/java/com/gradus/app/ai/` | Provider、凭证、上下文构建、教练 ViewModel/页面、计划校验 |
| `android/app/src/main/java/com/gradus/app/agent/` | WorkManager 每周提醒（只发通知） |
| `android/app/src/main/java/com/gradus/app/ui/theme/` | 语义颜色 token、主题、字号、通用组件（仅 4 个） |
| `android/app/src/test/` | JVM 单元测试（8 个类；86 项） |
| `android/app/src/androidTest/` | 设备测试（4 个类；源文件 18 项，待复跑） |
| `app/`、`index.html`、`sw.js`、`tests/` | 保留的 PWA 与 7 项业务规则测试（Service Worker `gradus-shell-v4`） |
| `pkg/` | v1 品牌图标与规范；`pkg/redesign-v2/` v2 设计探索脚本、配色稿与 woff2 字体 |
| `GRADUS-v2/` | v2 设计交付包（已入库）：17 屏深/亮色、图标、规范 v2 |
| `docs/` | 数据模型、Android 备份、AI 隐私、发布检查清单 |
| `research/`、根目录三份 `*_Report.md` | 产品调研输入（已入库，公开可见） |
| `omgym-main/` | 第三方参考工程，**已 gitignore，不入库** |

## 4. 构建与验证

本机（macOS）运行 Gradle 前**必须导出 JDK 17**（系统默认 `JAVA_HOME` 是 JDK 8），且 `android/local.properties` 需存在并指向 SDK（该文件未入库）：

```sh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
cd android
./gradlew testDebugUnitTest         # JVM 单测：发布基线 82 项；当前代码 86 项
./gradlew assembleDebug             # 调试 APK → app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleDebugAndroidTest  # 设备测试 APK
./gradlew lintDebug                 # 基线 0 error / 5 warning / 0 hint（0.5.0-beta 预览）
./gradlew connectedDebugAndroidTest # 需设备或模拟器（曾用 Medium_Phone_API_37.0）
```

PWA（仓库根目录，无构建步骤、无需 `npm install`）：

```sh
npm test    # 7 项 node --test 业务规则测试
npm start   # 静态服务器，端口 4173
```

- **CI**：`.github/workflows/android-ci.yml`（单测 → `assembleDebug` → `assembleDebugAndroidTest` → `lintDebug` → 上传报告与 APK）与 `pwa-ci.yml`（`npm test`、5 个 JS 语法检查、manifest 校验、SW 缓存路径存在性校验）。推送/PR 到 `main` 且改动匹配路径时触发。
- **工具链**：AGP 9.4.1 / Gradle 9.6.0 / Kotlin Compose 插件 2.5.0 / KSP 2.3.15 / JDK 17 / compileSdk 37（`compileSdkMinor = 1`）/ minSdk 24 / Room 2.8.5 / Compose BOM 2026.12.00 / material3 1.5.0 / navigation 2.9.7 / work-runtime-ktx 2.10.1 / coroutines 1.10.2。
- **AGP 9.4.1 已内置 Kotlin 支持，根 `build.gradle.kts` 不单独 apply `kotlin-android`**。这是有意配置，不要"修复"。
- Lint 警告全部是版本更新提示（`0.5.0-beta` 为 1 条 `AndroidGradlePluginVersion`、1 条 `GradleDependency`、3 条 `NewerVersionAvailable`，共 5 条），**不得新增代码级警告或 hint**。

## 5. 不可破坏的业务不变量（`domain/TrainingRules.kt`）

- 有效组：`weight` 有限且 `>= 0`（0 = 自重），`reps > 0`。
- 容量：`weight * reps`，仅计已完成且有效的组。
- 1RM：Epley `w * (1 + r/30)`；**Android 截断** 1 位小数，PWA 四舍五入（已知双端漂移，不要求对齐）。
- XP：每次训练 ≤30，日 ≤60，周（周一至周日）≤300；交易 ID `workout-complete:$workoutId` + `OnConflictStrategy.IGNORE` 保证幂等。
- 等级：`floor(sqrt(xp / 100)) + 1`，7 档 Initiate → Apex（阈值 `0/100/400/900/1600/2500/3600`）。当前**没有** Lv7 之后的 ★，也**没有**免断卡。
- 连续：相邻训练日间隔 ≤3 天（允许 2 个完整休息日）才延续；当前连续仅"距今天 0..2 天"有效；最长记录保留。
- 成就 6 个：`first-workout` / `ten-sessions` / `first-pr` / `ten-tonnes` / `seven-streak` / `hundred-sets`（PWA 为 7 个，不要求对齐）。
- XP 的日/周边界按 `WorkoutEntity.timezoneId`（记录时区）计算，不按当前时区。

## 6. 分层与数据规则

```
presentation → domain / data
ai           → data / domain
agent        → 仅 WorkManager
data、domain 不依赖任何上层
```

- **写数据库只能通过 `WorkoutRepository`**；ViewModel / Composable 不得直接调用 DAO 写方法。
- 跨表写入必须包在 `db.withTransaction { }` 内；失败整体回滚。
- `domain/` 保持纯函数、零 Android 依赖（无 `Context`、`Log`），否则失去 JVM 可测试性。
- **无 DI 框架**：用 `GradusViewModelFactory` 与 `AiCoachViewModel.Factory` 手工构造，不引入 Hilt / Koin。
- `ui/theme/Components.kt` 刻意只保留 4 个通用组件（`GradusCard`、`SectionTitle`、`Metric`、`EmptyState`）；不要为单页需求往里加组件。
- UI 不硬编码颜色，只用 `Color.kt` 语义 token 或 `GradusTokens` `CompositionLocal`。
- **数据库 `version = 1`，没有任何迁移实现**。任何 `Entities.kt` / `GradusDatabase.kt` 的 schema 改动必须同时写 Room `Migration` 与 `MigrationTestHelper` 测试，并手工验证从旧版本升级；否则真机升级启动即崩溃。这是当前最大技术风险（`ARCHITECTURE.md` §10）。
- 恢复清理顺序不可改：必须先 `workouts.clear()` / `templates.clear()`，再 `exercises.clear()`（`workout_exercises.exerciseId` 为 `RESTRICT`）。
- 备份恢复是**整库替换、不合并**；恢复范围不含 AI 配置、凭证、会话、提醒设置。
- 历史训练只允许删除**已完成**训练；删除级联清理动作、组与关联 XP，成就重算且仍达标者保留原 `unlockedAt`。

## 7. AI 与隐私安全边界（修改 `ai/`、`agent/` 时不可破坏）

1. **用户主动发送**：仅点击"发送"后触网。`0.3.0-beta` 起为单阶段直接发送，`prepareSend()` / `confirmSend()` 两阶段与原始 JSON 请求确认弹窗**已移除**，不要恢复。
2. **训练数据须授权**：`includeTrainingContext` 默认关闭；5 种 `requiresTrainingContext = true` 的任务（`POST_WORKOUT_REVIEW` / `WEEKLY_REPORT` / `MONTHLY_REPORT` / `ANOMALY_SCAN` / `TREND_ANALYSIS`）未授权时**直接拦截**（`AiCoachViewModel.send()` 内），不读取训练记录、不发起请求。
3. **个人资料与收藏须单独授权**（`0.5.0-beta` 起）：`includeProfileContext` 默认关闭，仅 `PLAN_GENERATION` 生效。开启后读取 `profile`（`goal`、`weeklyTarget`、`units`→`preferredWeightUnit`、可选 `bodyWeightKg`）与收藏动作**名称**，并允许**已收藏的自定义动作**进入动作目录（收藏优先排序，共取 60 个）；关闭时不得调用 `store.profile()` / `store.favoriteExerciseIds()`，系统提示明确声明未授权。`AiCoachViewModelTest` 已断言未授权时 `profileReads == 0` 且 `favoriteReads == 0`。
4. **模型输出永不可信**：计划 JSON 必须过 `AiPlanParser.parseTurn`（动作须在本次授权目录内、1..8 个动作、`sets` 1..6、`reps` 1..30、`weightKg` 0..1000、`restSeconds` 0..600；拒绝重复动作、缺字段、小数整数、字符串数字）。通过后仍只是"待评估建议"，需用户**二次确认**才写 `workout_templates`。
5. **仅 HTTPS**：`endpoint()` 拒绝非 `https`、空 host、含 `userInfo` / `query` / `fragment` 的 URL；`instanceFollowRedirects = false`；响应体上限 1 MB；`useCaches = false`；协程取消时 `disconnect()`。
6. **响应体与凭证不落日志**：错误信息用固定中文文案，不拼接服务端原文。
7. **后台任务只发通知**：`agent/WeeklyReportReminder` 绝不读训练数据、绝不调 AI；自续期 `OneTimeWorkRequest`，默认关闭、默认周日 20:00。
8. **凭证存储不得降级**：AES-GCM + Android Keystore（别名 `<packageName>.ai.credentials.v1`）+ `noBackupFilesDir/gradus-ai-credential.bin`；明文用完 `fill(0)`；导出不含凭证；读取失败抛固定文案，不静默降级为明文。
9. **上下文有界**：`TrainingContextBuilder` 三重上限（每期 ≤16 次训练、每次 ≤16 动作、每动作 ≤20 组）+ 固定 `interpretationLimits`；会话历史 ≤8 条、每条截断 1800 字符，仅存内存。不得放宽。
10. 聊天回复只作文本展示，不写数据库；只有通过校验且经确认的计划可写模板。

## 8. 测试约定

- 新业务规则 → `app/src/test/` 补 JVM 测试；`domain/` 是纯函数，无需 Robolectric。
- 涉及 Room 事务 / 持久化 / 仓储的改动 → 补 `androidTest/` 设备测试，并实际运行 `connectedDebugAndroidTest`。
- 修改 `ai/` → 补对应 JVM 测试（`AiCoachViewModelTest` 用 `FakeStore` + `FakeProvider` + `StandardTestDispatcher`，不触网）。
- 修改 PWA `app/domain.js` → 补 `tests/domain.test.js` 并跑 `npm test`。
- 测试名说明被验证的具体行为；一个测试一组断言；不要跳过或注释失败用例。
- **当前基线（详见 `HANDOFF.md` §2）**：
  - 已发布 `0.3.0-beta`：单测 **82** / 设备测试 **15** / PWA **7**；Lint **0 error / 8 warning / 0 hint**。
  - 当前代码 `0.5.0-beta`（未发布）：单测 **86**（2026-12-19 00:40 报告通过，`AiCoachViewModelTest` 23 项）；Lint **0 error / 5 warning / 0 hint**（2026-12-19 00:40）；设备测试源文件 **18** 项但**尚未复跑**。

## 9. 文档同步义务

| 变更 | 必须同步 |
| --- | --- |
| 任何实质改动 / 里程碑 | `HANDOFF.md`（状态、验证证据、下一步）与 `CHANGELOG.md` 的 `[Unreleased]` |
| 新增 / 删除功能、版本号 | `README.md`、`CHANGELOG.md`、`android/README.md` |
| 分层、数据流、AI 任务 / 授权 / 校验 | `ARCHITECTURE.md` §3/§5、`docs/ai-privacy.md` |
| 数据库 schema | `ARCHITECTURE.md` §4、`docs/data-model.md` + Migration + 迁移测试 |
| 测试数量变化 | `CHANGELOG.md`、`ARCHITECTURE.md` §8.2、`CONTRIBUTING.md` §3/§7、`android/README.md`、`HANDOFF.md` |
| 依赖 / 工具链版本 | `ARCHITECTURE.md` §8、`android/README.md` 版本表 |
| 设计规范 / 设计包状态 | `ARCHITECTURE.md` §7、`README.md` 文档表、`HANDOFF.md` |

- `CHANGELOG.md` 每条必须带**具体数字与文件位置**，不写空泛描述；格式参考 Keep a Changelog。
- `LICENSE` 必须保持**纯标准 MIT 文本**；任何范围限定 / 第三方排除只写进 `NOTICE.md`，否则 GitHub 识别为 `Other` 并干扰 SPDX 扫描。
- `README.md` 描述**当前代码与已发布基线**；未发布内容写在 `HANDOFF.md` 与 `CHANGELOG.md [Unreleased]`。

## 10. Git、发布与环境要点

- 提交信息 `<type>: <subject>`（`feat` / `fix` / `refactor` / `perf` / `test` / `docs` / `chore`），subject 用中文；一次提交只做一件事。
- 只 stage 明确路径，不要 `git add .`。**不要提交**：`android/local.properties`、`*.jks` / `*.keystore` / `keystore.properties`、`*.apk` / `*.aab`、`build/`、`.gradle/`、`.workbuddy-ai/`、`omgym-main/`、`research/.browsers/`。
- **推送必须显式带代理**：`git -c http.proxy=$HTTPS_PROXY push`（git 不读 `http_proxy`，沙箱内直连报 `SSL_ERROR_SYSCALL`；端口每次会话可能变化，先 `echo $HTTPS_PROXY`）。
- **GitHub API**：`gh` 的 keyring token 已失效。用 `printf 'protocol=https\nhost=github.com\n\n' | git credential fill` 取 `password=`，再以 Python `urllib` + `Authorization: Bearer` + proxy handler 调 API。创建 Release 与上传资产均用此法；上传域名 `uploads.github.com`，`Content-Type: application/vnd.android.package-archive`。
- 发布流程：改版本号（`versionCode` +1）→ 全量验证 → 更新 `CHANGELOG.md` / `README.md` / `HANDOFF.md` → 提交 → 打 annotated tag `vX.Y.Z` → 推送 `main` 与 tag → 创建 prerelease 并上传 APK → 把 release id、asset id、SHA256 写入 `HANDOFF.md` §3。
- 既有 release 记录与哈希见 `HANDOFF.md` §3；不要删除或覆盖已发布标签。

## 11. 许可与第三方资源

- MIT 仅覆盖原创代码。**不覆盖**：`android/app/src/main/assets/exercises/`（约 388 KB、50 个动作图片与 `exercise_details.json` 讲解文本，来自本地 `omgym-main`，上游注释称抓自 Hevy，**无明确授权**）、`research/` 与根目录三份研究报告、`omgym-main/`、第三方依赖。来源记录见 `android/app/src/main/assets/EXERCISE_ASSETS_NOTICE.txt`。
- 不要新增来源不明的图片 / 字体 / 音频 / 文本；新增资源必须记录来源与授权到 `EXERCISE_ASSETS_NOTICE.txt` 并更新 `NOTICE.md`。
- `GRADUS-v2/` 与 `pkg/redesign-v2/` 已入库；图标为本项目原创，`pkg/redesign-v2/fonts/` 的 Inter / Space Grotesk 为 woff2（供设计脚本使用，不是 Android `res/font` 资源），采用为应用字体时需核对 SIL OFL 并随附许可；`NOTICE.md` §4 已记录。

## 12. 完成定义（DoD）

- [ ] 改动聚焦，未顺手重构无关代码；未覆盖他人未提交改动。
- [ ] 相关 JVM 单测通过；涉及仓储 / Room 时设备测试通过；涉及 PWA 时 `npm test` 通过。
- [ ] `assembleDebug`、`lintDebug` 通过且无新增代码级警告。
- [ ] 已同步 `HANDOFF.md`、`CHANGELOG.md [Unreleased]` 及受影响文档（见 §9）。
- [ ] 汇报中区分"已运行验证"与"未验证 / 待办"，数字与文件路径可核验。
