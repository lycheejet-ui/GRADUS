# GRADUS Android

这是 GRADUS 的原生 Android 本地 MVP，使用 Kotlin、Jetpack Compose、Material 3、Navigation Compose、ViewModel、Coroutines/Flow、Room 与 WorkManager。界面已落地 `../GRADUS-v2/` 的 v2 设计规范（"琥珀 + 递增柱"）预览：深/亮双主题 Token、琥珀启动图标、递增柱与六角徽章组件及 5 个主 Tab 视觉样式，支持深色和浅色外观。主要导航为训练、等级、教练、洞察和我的。v2 的独立新页面与 ★ / 免断卡规则尚未实现，详见 `../HANDOFF.md` §4。

在 Android Studio 中打开本目录，安装对应 SDK 并使用 Gradle Wrapper。需要 JDK 17 或更高版本，Android Studio 自带的 JBR 可作为 Gradle JDK。SDK 路径可通过 Android Studio、未提交的 `local.properties` 或 `ANDROID_HOME` 设置。首次构建需要访问 Google Maven、Maven Central 和 Gradle 分发服务。

| 构建项 | 当前配置 |
| --- | --- |
| 应用 ID | `com.gradus.app` |
| 版本 | `0.5.0-beta` 预览（`versionCode = 5`，未发布）；最近发布 `0.3.0-beta`（`versionCode = 3`） |
| 最低 Android 版本 | API 24 |
| 目标 SDK | API 37 |
| 编译 SDK | API 37.1 |
| Gradle Wrapper | 9.6.0 |
| Android Gradle Plugin | 9.4.1 |
| Compose 编译插件 | Kotlin 2.5.0 |
| KSP | 2.3.15 |
| Room | 2.8.5 |
| WorkManager | 2.10.1 |
| Compose BOM | 2026.12.00 |
| Material 3 | 1.5.0 |
| Navigation Compose | 2.9.7 |

AGP 9.4.1 已内置 Kotlin 支持，根 `build.gradle.kts` 只声明 `com.android.application`、`org.jetbrains.kotlin.plugin.compose` 与 `com.google.devtools.ksp`，不单独 apply `kotlin-android`。这是有意配置。

以下命令均在本目录执行。连接已授权的 Android 设备或启动 API 24 及以上的模拟器后，再运行设备测试。

```sh
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew lintDebug
./gradlew connectedDebugAndroidTest
```

调试 APK 的标准输出位置为 `app/build/outputs/apk/debug/app-debug.apk`。单元测试报告位于 `app/build/reports/tests/testDebugUnitTest/`，Lint 报告位于 `app/build/reports/lint-results-debug.html`。

2026-12-17 发布的 `0.3.0-beta` 验证结果：`testDebugUnitTest`（82 项）、`assembleDebug`、`assembleDebugAndroidTest` 和 `lintDebug` 全部通过。Lint 报告 0 个错误、8 个警告、0 个提示：8 条全部是依赖与 Gradle 版本更新提示（1 条 AGP、4 条 `GradleDependency`、3 条 `NewerVersionAvailable`），无代码级警告。模拟器（`Medium_Phone_API_37.0`）上的 15 项 `connectedDebugAndroidTest` 全部通过（仓储 5、备份往返与回滚 5、模板排序 3、历史删除 2）。设备测试覆盖重复完成与 XP、空训练和自重组、删除与重新添加、Room 关闭重开持久化、凭证排除、备份往返整库替换、旧版备份兼容、损坏备份不改动现有数据、写入失败整体回滚、恢复后重开数据库仍持久、历史删除级联清理与拒绝删除进行中训练，以及模板排序持久化/越界拒绝/保存顺序。单元测试包括备份解析 23 项、文件读取 3 项、AI 解析与上下文构建 19 项、AI 教练 ViewModel 19 项、本地洞察 8 项、业务规则 7 项与提醒 3 项。

当前代码 `0.5.0-beta` 预览（未发布，2026-12-19 00:40 报告）：`testDebugUnitTest` **86/86** 通过（`AiCoachViewModelTest` 23 项）；`assembleDebug` 与 `assembleDebugAndroidTest` 通过；`lintDebug` **0 error / 5 warning / 0 hint**（1 条 AGP、1 条 `GradleDependency`、3 条 `NewerVersionAvailable`，无代码级警告）；调试 APK 23,079,207 字节，SHA256 `ae89ec4bffa7ed74c67015557f5e654932f2f0c3cc9bb75b8766e18a9be2f7d4`。设备测试源文件 18 项（`TemplateOrderingInstrumentedTest` 6、`TrainingBackupInstrumentedTest` 5、`WorkoutRepositoryInstrumentedTest` 5、`WorkoutDeletionInstrumentedTest` 2）**尚未复跑**。

## 功能范围

当前训练流程支持开始自由训练、创建和删除模板、从模板开始、添加动作、增删组、完成或撤销组、编辑备注、保存并继续训练、结束或放弃训练。模板创建时可调整已选动作顺序，新选动作追加到末尾；已有模板可通过“调整动作顺序”入口修改并保存，启动训练会按保存顺序排列。排序保留原动作 ID、目标组数/次数/重量与休息时间。创建页的目标组数/次数等仍使用默认值。启动时可带入同一动作的历史重量与次数。新组复制上一组重量和次数。完成有效组后启动休息计时，重新打开训练时按完成时间恢复剩余秒数。

训练中可把模板**增量导入当前训练**：只追加当前训练缺少的动作并排在末尾，新动作沿用该动作历史重量/次数或模板目标值；未动过的自由训练采纳模板名称与 `templateId`，已有记录的训练保留标题、备注与已录组；重复导入幂等，失败整体回滚。模板列表支持按训练部位筛选（胸/背/腿/肩/臂/核心等），从训练页或模板页可进入“按训练部位选模板”选择模式导入。首页、模板页与训练页提供 AI 教练建模板入口，历史非空时首页显示 AI 复盘入口。AI 计划制定改为选择式流程：选部位后生成可勾选动作和可调整重量；用户确认开始后直接创建或续接训练。AI 计划导入保留用户选定重量，普通模板导入仍优先沿用历史数据。

动作库包含 53 个内置动作，支持中英文与别名搜索、肌群筛选、收藏、自定义动作创建与删除。组记录支持工作组、热身组和力竭组，可填写 RPE/RIR。有效组允许零公斤自重训练，次数必须大于零。

洞察页显示近七天数据、本周与上周同期比较、近八周训练量趋势、周间动作表现和需要核对的异常记录。本地分析由 `domain/TrainingInsights.kt` 在设备上完成，不联网。每周提醒默认关闭，用户可在"我的"中选择日期和时间。

个人资料保存目标、每周频率、可选体重、重量单位和外观。训练历史支持展开查看并确认删除已完成训练；删除会同步移除关联组和 XP，重算统计与成就，仍达标的成就保留原 `unlockedAt`。历史训练编辑尚未实现。

## 源码结构

| 源码目录 | 责任 |
| --- | --- |
| `app/src/main/java/com/gradus/app/data/` | Room 实体、DAO、内置动作目录、备份读取/校验与事务化训练操作 |
| `app/src/main/java/com/gradus/app/domain/` | 有效组、容量、估算 1RM、XP、等级、连续训练、成就规则与本地洞察分析 |
| `app/src/main/java/com/gradus/app/presentation/` | 页面、导航、页面状态、备份预览/恢复与提醒设置 |
| `app/src/main/java/com/gradus/app/ai/` | Provider、凭证、有界上下文构建、直接发送、回复解析与模板建议校验 |
| `app/src/main/java/com/gradus/app/agent/` | WorkManager 每周提醒（只发通知，不读数据、不调 AI） |
| `app/src/main/java/com/gradus/app/ui/theme/` | v2 语义颜色、字体、尺寸与 4 个通用组件（递增柱等母题组件在 `presentation/StepBars.kt`） |
| `app/src/test/` | 业务规则、洞察、AI 解析与上下文构建、提醒时间计算单元测试 |
| `app/src/androidTest/` | Room 仓储和真实持久化的设备测试 |

## 数据与业务规则

Room 数据库 `gradus.db` 当前为初始版本 1，包含动作、收藏、训练、训练动作、组、模板、模板动作、个人资料、XP 交易和成就解锁。训练与组使用外键约束和唯一排序索引。Schema 导出位于 `app/schemas/`。目前没有旧版 Room Schema 可供升级，因此没有已经完成的版本迁移案例或迁移验收。**后续更改 Schema 时必须增加迁移与对应测试**，否则真机升级会失败。

完成训练与 XP 写入在同一事务中进行。每次有效训练最多 30 XP，每日上限 60、周一至周日上限 300。重复结束同一训练返回零奖励，`xp_transactions.workoutId` 的唯一索引提供数据库级幂等保障。经验等级按 `floor(sqrt(totalXp / 100)) + 1` 计算，共 7 档。连续训练按不同训练日累计，允许两个完整休息日，间隔超过三天断开。训练保存创建时区，完成时按该时区计算 XP，连续训练使用记录时区转换训练日期。成就覆盖首次训练、10 次训练、首次 PR、10,000 kg 容量、7 次连续记录和 100 个有效组。

力量排名和按动作/肌群校准的力量等级尚未实现。

## AI 教练

默认配置为 Provider `DeepSeek`、Base URL `https://api.deepseek.com`、模型 `deepseek-flash`。这些值可在教练页的服务设置中修改，兼容接口会在 Base URL 后追加 `/chat/completions`。

任务包含 7 种：自由提问、训练后复盘、近 7 天周报、近 30 天月报、异常记录检查、近 28 天趋势分析和计划建议。涉及训练分析的任务要求用户先开启数据授权；任务旁说明数据范围，服务设置展示发送目标与模型。点击“发送”后，`send()` 在本地构建有界上下文并直接发起请求，不弹出 JSON 请求预览。摘要准备与联网阶段均可取消，同一时间只允许一个请求。

训练摘要由 `ai/TrainingContext.kt` 构建，强制三重上限：每期最多 16 次训练、每次最多 16 个动作、每动作最多 20 组。周报/月报/趋势/异常分别使用 7/30/28/30 天窗口，异常任务附 60 天基线；复盘任务取最近一次训练加 56 天内最多 4 次共享动作训练。每次请求还固定附加 `interpretationLimits` 字段，向模型声明数据局限（无计划日程故不能推断漏练、候选异常不得自动修改记录、零重量不单独判错）。

计划制定是选择式请求：用户选择肌群后点“生成训练选项”，无需输入对话文字，也不附带以前的教练对话。动作目录包含内置动作，以及单独授权后加入的已收藏自定义动作（共取 60 个；收藏优先排序）。个人资料（`includeProfileContext`）和训练记录（`includeTrainingContext`）分别默认关闭，授权后才读取并发送。返回 JSON 经严格校验后，用户可勾选动作并按 2.5 kg 调整重量；有训练记录授权时才根据近期工作组建议起始重量，否则由用户自行选择。点“按所选动作和重量开始训练”会把所选动作和重量保存为模板、导入当前训练并打开训练页。

Provider 仅接受 HTTPS，拒绝含 `userInfo`、`query`、`fragment` 的地址，不跟随重定向，响应体上限 1 MB，处理连接失败、HTTP 错误、超时、取消和格式错误。响应内容与凭证不会写入日志或错误信息。

API Key 经 AES-GCM 加密存入 `noBackupFilesDir`，密钥留在 Android Keystore，可在教练页删除。聊天会话目前仅保存在内存。

每周训练提醒通过 Android 后台任务在设备上运行，使用自续期的一次性任务以精确控制到"周几几点"，默认周日 20:00 且默认关闭。它只提示打开洞察页，不自动生成或发送周报，不读取训练记录。Android 13+ 需要 `POST_NOTIFICATIONS` 运行时权限。真实 DeepSeek 调用、其他服务兼容性和实际费用仍需持有效凭证验证。

## 备份与恢复

"我的"页面通过 Android 文件界面导出和读取 `GRADUS-JSON` v1。备份包含个人资料、动作目录、收藏、历史与进行中训练、模板、XP 和成就，包括外观、来源模板 ID、休息时长、模板动作 ID、目标值及可空字段。导出在 Room 事务中读取一致快照，不含 API Key、AI 服务配置或聊天内容。

恢复接受最大 10 MB（10 MiB）的 UTF-8 JSON，先在本机校验格式、版本、类型、范围、唯一 ID、顺序和关联关系，再显示训练/模板/组/收藏/XP 数量。用户点击"确认替换并恢复"后，以单个 Room 事务替换本机训练、模板、收藏、经验、成就与个人资料，**采用覆盖恢复，不合并**。写入失败会回滚，原有数据保留。AI 服务设置、凭证和提醒设置不在恢复范围内。

兼容旧版 Android v1 导出：缺少 `favorites` 按空收藏处理，可空字段允许缺失或 `null`，缺少模板动作 `id` 时生成新 ID。新导出补齐收藏、模板动作 ID 与显式 `null`。恢复会补入备份缺少的当前内置动作，已有同 ID 动作使用备份值。Room Schema 仍为 v1；本功能不替代数据库升级迁移。

备份只用于 Android 版，尚不支持与 PWA 的同步或格式互转。完整格式、范围限制与恢复说明见 [Android 备份与恢复](../docs/android-backup.md)。

## 动作资源

动作库的"讲解"入口读取本地静态目录，已为 50 个内置动作集成图片，其中 42 个提供动作概述、起始姿势、动作阶段、呼吸/节奏或常见错误等文字。资源从本地 omgym-main 中筛选，总图像约 288 KB，不改变 Room v1 数据库结构。

来源与授权说明见 `app/src/main/assets/EXERCISE_ASSETS_NOTICE.txt`。其中图片在上游注释中被描述为从 Hevy 动作库抓取，项目内未找到明确授权。**分发 APK 前需要确认使用权限。** 视频文件没有随 app 打包。

## 发布前缺口

正式发布前仍需完成真实设备端到端和无障碍验收、真实 AI 服务集成测试、备份恢复的真实设备验收（含不同云文件提供程序及真实换机）、最低 API 真机兼容性、后续数据库迁移测试及发布配置。

产品层面仍缺少历史训练编辑、完整模板编辑与目标配置、每周多日计划、动作教学媒体、身体指标时间序列、超级组/递减组、力量等级、营养、社交、云同步与穿戴设备支持。当前未锁定屏幕方向，大屏与横屏体验仍需专门验收。
