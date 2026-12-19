# 贡献指南

感谢关注 GRADUS。这是一个本地优先的个人训练应用，代码规模不大但边界约束较多。本文说明如何搭建环境、修改代码以及提交变更。

---

## 1. 开始之前

请先阅读：

- `AGENTS.md` —— AI 编码 Agent 与维护者的工程约束、验证命令与完成定义
- `HANDOFF.md` —— 当前交接状态、未发布改动、v2 设计包与下一步
- `README.md` —— 项目概况与命令
- `ARCHITECTURE.md` —— 分层结构、业务不变量、AI 数据流、**已知风险**
- `CHANGELOG.md` —— 当前版本包含什么、未包含什么

`ARCHITECTURE.md` 的 §10 列出了几条硬性风险，尤其是**数据库 schema 无迁移路径**。修改 `data/Entities.kt` 之前务必先读该节。

---

## 2. 环境要求

### Android

| 组件 | 版本 |
| --- | --- |
| JDK | 17 或更高（Android Studio 自带 JBR 可用作 Gradle JDK） |
| Android SDK | compileSdk 37（minor 1），minSdk 24 |
| Gradle | 通过 Wrapper 使用 9.6.0，不要改用本机 Gradle |

SDK 路径可通过 Android Studio、未提交的 `local.properties` 或 `ANDROID_HOME` 设置。首次构建需要访问 Google Maven、Maven Central 与 Gradle 分发服务。

### PWA

| 组件 | 用途 |
| --- | --- |
| Node.js | 执行 `npm test`（使用内置 `node --test`，无额外依赖） |
| Python 3 | 执行 `npm start` 提供静态服务器 |

PWA 部分**没有构建步骤**，也不需要 `npm install`。

---

## 3. 常用命令

Android 命令均在 `android/` 目录下执行：

```sh
./gradlew testDebugUnitTest          # JVM 单元测试（发布基线 82 项；当前代码 86 项）
./gradlew assembleDebug              # 构建调试 APK
./gradlew lintDebug                  # Android Lint
./gradlew connectedDebugAndroidTest  # 设备测试（发布基线 15 项，当前源文件 18 项，需连接设备或模拟器）
```

产物位置：

- APK：`android/app/build/outputs/apk/debug/app-debug.apk`
- 单元测试报告：`android/app/build/reports/tests/testDebugUnitTest/`
- Lint 报告：`android/app/build/reports/lint-results-debug.html`

PWA 命令在仓库根目录执行：

```sh
npm test      # 7 项业务规则测试
npm start     # http://localhost:4173
```

---

## 4. 提交前的验证基线

提交前至少保证以下全部通过：

```sh
cd android
./gradlew testDebugUnitTest assembleDebug lintDebug
```

要求：

- **单元测试全绿**，不允许跳过或注释掉失败用例。
- **Lint 不新增警告**。当前基线为 `0 error / 5 warning`，无提示。5 条全部是依赖与构建工具版本更新提示（1 条 `AndroidGradlePluginVersion`、1 条 `GradleDependency`、3 条 `NewerVersionAvailable`），不含代码级问题。新增任何代码级警告或提示都应在合并前处理。
- **构建无警告新增**。

涉及以下改动时，还需额外执行：

| 改动范围 | 额外要求 |
| --- | --- |
| `data/Entities.kt` 或 `GradusDatabase.kt` | 编写 Room `Migration` 并补 `MigrationTestHelper` 测试；手工验证从旧版本升级不崩溃 |
| `data/WorkoutRepository.kt` | 执行 `connectedDebugAndroidTest`，并新增覆盖该事务的设备测试 |
| `ai/` 任意文件 | 补对应 JVM 单元测试；确认没有把响应体或凭证写入日志 |
| PWA `app/domain.js` | 执行 `npm test`，并为新规则补测试 |

---

## 5. 代码约定

### 分层不可越界

```
presentation → domain / data
ai           → data / domain
agent        → 仅 WorkManager
data、domain 不依赖任何上层
```

具体到写代码：

- **写数据库只能通过 `WorkoutRepository`**。不要在 ViewModel 或 Composable 里直接调用 DAO 的写方法。
- **业务计算放在 `domain/` 且保持纯函数**。不要引入 `Context`、`Log` 或任何 Android 依赖，否则会失去 JVM 可测试性。
- **跨表写入必须包在 `db.withTransaction { }` 内**。
- **UI 不硬编码颜色**。使用 `Color.kt` 的语义 token 或 `GradusTokens` `CompositionLocal`。

### Kotlin 风格

- 4 空格缩进，与现有文件一致。
- 优先 `val`；可变状态限制在 ViewModel 内部，对外暴露 `StateFlow`。
- 用户可见文案使用中文，与现有实现保持一致；代码注释可用中文。
- 命名：类 `PascalCase`，函数与属性 `camelCase`，常量 `UPPER_SNAKE_CASE`。
- 不加无意义的空行与分节注释横幅；让函数名说明意图。

### 不要做的事

- 不要引入 DI 框架。当前用手工 `ViewModelFactory`，改动成本低且行为可预测。
- 不要在 `domain/` 里加 Android 依赖来"方便一点"。
- 不要为单个页面新增通用组件到 `Components.kt`。该文件刻意只保留 4 个真正通用的组件。
- 不要顺手重构无关代码。保持 diff 聚焦，便于审查。

---

## 6. 隐私与 AI 相关的硬约束

修改 `ai/` 或 `agent/` 时，以下约束**不可破坏**，因为它们构成了产品对用户的承诺：

1. **用户主动发送**。仅点击“发送”或“生成训练选项”后才允许触网，不增加请求预览或二次发送确认弹窗。计划制定使用部位选择、动作勾选和重量调整，不要求用户输入对话文字。
2. **数据须授权**。默认不附加训练摘要；开关与任务说明明确数据范围，要求训练上下文的任务在未授权时拦截。计划制定的个人资料与收藏动作由独立开关 `includeProfileContext` 控制（默认关闭），未开启时不得读取 `profile` 或收藏动作。
3. **模型输出永不可信**。任何来自模型的结构化数据都必须经过本地校验才允许落库；计划类输出还需用户确认（勾选动作、调整重量并点击开始训练）后才写入模板。
4. **仅 HTTPS**。不得放宽 `endpoint()` 中的协议、`userInfo`、`query`、`fragment` 检查，不得启用重定向跟随。
5. **响应体与凭证不落日志**。错误信息使用固定文案，不拼接响应原文。
6. **后台任务不读训练数据、不调 AI**。`agent/` 中的 Worker 只能发通知。
7. **凭证存储不得降级**。AES-GCM + Android Keystore + `noBackupFilesDir`，不得改为明文或普通 `SharedPreferences`。

如果某个需求看起来需要突破上述任一条，请先开 issue 讨论方案，不要直接实现。

---

## 7. 测试写法

### 单元测试

新增业务规则必须在 `app/src/test/` 下补测试。参考 `TrainingRulesTest.kt` 的组织方式：一个函数一组断言，测试名说明被验证的具体行为。

由于 `domain/` 是纯函数，测试无需任何 Android 环境：

```kotlin
@Test
fun `自重动作计为有效组`() {
    assertTrue(isValidSet(0.0, 12))
}
```

`ai/` 的解析器与上下文构建器同样可在 JVM 测试，因为网络调用已被抽出到 `AiProvider` 接口之后。

### 设备测试

只有真正需要 Room 与 Android 运行时的逻辑才写 `androidTest/`。`0.5.0-beta` 预览源文件的 18 项设备测试分布如下（`0.3.0-beta` 发布基线 15 项）：

- `WorkoutRepositoryInstrumentedTest`（5 项）：重复完成幂等、空训练拦截、删组位置空洞、Room 关闭重开持久化、导出排除凭证。
- `TrainingBackupInstrumentedTest`（5 项）：备份往返后整库替换且保留收藏/模板/进行中训练/XP、旧版备份兼容、损坏备份不改动现有数据、写入失败整体回滚、恢复后重开数据库仍持久。
- `TemplateOrderingInstrumentedTest`（6 项，基线 3 项）：排序持久化、越界移动拒绝、保存后顺序一致；模板增量导入当前训练 2 项；AI 计划导入保留用户选定模板重量 1 项。
- `WorkoutDeletionInstrumentedTest`（2 项）：删除已完成训练级联清理并重算进度、拒绝删除进行中训练。

反过来，`data/TrainingBackupParser` 与数据库完全解耦，因此其 23 项格式与校验用例全部是 JVM 测试，不需要设备。

新增设备测试请沿用 `WorkoutRepositoryInstrumentedTest.kt` 的 `runBlocking` + 内存/文件数据库模式。

---

## 8. 提交规范

提交信息使用 `<type>: <subject>`，subject 用中文描述具体变化：

| type | 用途 |
| --- | --- |
| `feat` | 新功能 |
| `fix` | 缺陷修复 |
| `refactor` | 不改变行为的重构 |
| `perf` | 性能优化 |
| `test` | 仅测试变更 |
| `docs` | 仅文档变更 |
| `chore` | 构建、依赖、配置 |

示例：

```
feat: 洞察页新增近八周训练量趋势
fix: 休息计时在重新进入训练时未按完成时间恢复
docs: 补充 ARCHITECTURE 中 AI 上下文边界说明
```

一次提交只做一件事。若同时改了业务逻辑与格式化，请拆成两个提交。

---

## 9. 文档维护

文档与代码同等重要，以下情况必须同步更新：

| 变更 | 需要更新 |
| --- | --- |
| 任何实质改动 / 里程碑 | `HANDOFF.md`（状态、验证证据、下一步）、`CHANGELOG.md` 的 `[Unreleased]` 节 |
| Agent 协作约束 / 阶段基线变化 | `AGENTS.md` |
| 新增/删除功能 | `README.md`、`CHANGELOG.md` 的 `[Unreleased]` 节、`android/README.md` |
| 分层、模块、数据流变化 | `ARCHITECTURE.md` |
| 数据库 schema 变化 | `ARCHITECTURE.md` §4、`docs/data-model.md` + Migration + 迁移测试 |
| AI 任务、授权、窗口、校验规则变化 | `ARCHITECTURE.md` §5、`docs/ai-privacy.md` |
| 依赖或工具链版本变化 | `ARCHITECTURE.md` §8、`android/README.md` 版本表 |
| 测试数量变化 | `CHANGELOG.md`、`ARCHITECTURE.md` §8.2、`CONTRIBUTING.md` §3/§7、`android/README.md`、`HANDOFF.md` |
| 设计规范 / 设计包状态变化 | `ARCHITECTURE.md` §7、`README.md` 文档表、`HANDOFF.md` |

`CHANGELOG.md` 遵循既有风格：**给出具体数字与文件位置**，不用"优化了一些性能问题"这类无法核验的表述。

---

## 10. 第三方资源

新增图片、字体、音频或文本资源前，必须确认授权并在 `android/app/src/main/assets/EXERCISE_ASSETS_NOTICE.txt` 中记录来源。

当前仓库内的动作图片**授权状态未确认**（上游称抓取自 Hevy）。请不要在此基础上继续引入同类来源不明的资源，这会放大分发风险。

---

## 11. 报告问题

提 issue 时请包含：

- 设备型号与 Android 版本（设备相关问题时）
- 复现步骤
- 预期行为与实际行为
- 相关日志（**请先确认日志中不含 API Key、训练数据或个人信息**）
- 若涉及 AI，说明 Provider、模型名与是否开启了数据授权（**不要贴 API Key**）
