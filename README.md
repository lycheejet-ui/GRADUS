# GRADUS

GRADUS 是本地优先的个人训练与 AI 辅助分析应用。当前主要交付位于 `android/`，使用 Kotlin、Jetpack Compose 和 Room。根目录保留了独立的浏览器 PWA。两端各自保存数据，目前没有同步或数据格式互转。

当前版本是可继续开发和验证的本地 MVP（`0.3.0-beta`，beta 预发布）。原始需求中的完整正式产品范围尚未全部实现。

| 目录 | 当前用途 |
| --- | --- |
| `android/` | 原生 Android 应用、Room 数据层、业务规则与测试源码 |
| `app/`、`index.html`、`sw.js` | 保留的 JavaScript PWA 与 IndexedDB 数据层 |
| `pkg/` | GRADUS 品牌图标、UI 规范及深浅色设计参考 |
| `public/assets/` | PWA 图标文件 |
| `tests/` | PWA 业务规则单元测试 |
| `research/` 与根目录三份研究报告 | 产品研究输入 |
| `omgym-main/` | 原始参考工程，本地保留，**未纳入版本库** |

原生应用已实现自由训练、模板创建、动作排序与启动、动作搜索和收藏、自定义动作、内置动作讲解和示意图、重量与次数记录、工作组/热身组/力竭组、可选 RPE/RIR、休息计时、训练恢复、历史查看与删除、基础统计、经验等级、成就、连续训练、个人资料、深浅色与 kg/lb 切换，以及 JSON 备份导出与恢复。数据从空白个人记录开始，不预置训练历史。

AI 教练支持训练后复盘、周报、月报、趋势分析、异常记录检查和训练建议。训练记录默认不发送，用户可通过开关授权相应数据范围；点击“发送”后直接请求所选 AI 服务，不再弹出请求预览。洞察页也会在本机生成周间对比、近八周训练量和动作表现变化，并提示可能需要核对的记录。可选的每周通知只提醒用户打开洞察页，后台不会读取训练记录或调用 AI。Android API Key 使用 Keystore 保护，导出不包含凭证。真实服务连通性仍需使用有效 API Key 验证。

## 文档

| 文档 | 内容 |
| --- | --- |
| [ARCHITECTURE.md](ARCHITECTURE.md) | 分层次结构、数据模型、AI 数据流、隐私边界、已知风险 |
| [CHANGELOG.md](CHANGELOG.md) | 版本变更记录与验证结果 |
| [CONTRIBUTING.md](CONTRIBUTING.md) | 环境搭建、命令、代码约定、提交流程 |
| [docs/](docs/) | 数据模型、[Android 备份与恢复](docs/android-backup.md)、AI 隐私说明、发布检查清单 |
| [android/README.md](android/README.md) | 构建环境、实现边界、功能细节 |
| [pkg/GRADUS-design-spec.md](pkg/GRADUS-design-spec.md) | 视觉与交互规范 |
| [LICENSE](LICENSE) | MIT 许可证全文（标准文本，覆盖原创代码） |
| [NOTICE.md](NOTICE.md) | 许可范围说明：哪些资源不在 MIT 覆盖范围内 |

## 构建与测试

Android 的环境要求、构建命令和实现边界见 [Android 开发说明](android/README.md)。基本命令在 `android/` 下执行。

```sh
cd android
./gradlew testDebugUnitTest assembleDebug lintDebug
./gradlew connectedDebugAndroidTest
```

需要 JDK 17、Android SDK 37（compileSdk minor 1）。2026-12-16 的单元测试 63 项、设备测试 12 项全部通过。

PWA 可以在根目录启动。需要 Node.js 执行业务规则测试，Python 3 提供开发服务器。PWA 没有构建步骤，也不需要 `npm install`。

```sh
npm test
npm start
```

开发服务器使用端口 `4173`。图标路径已统一为 `/public/assets/`，可直接由根目录静态服务器提供。Service Worker 使用 `gradus-shell-v4` 缓存应用外壳。PWA 使用独立的 IndexedDB v2，已有浏览器 JSON 导入入口。Android 使用 Room v1，支持自己的 `GRADUS-JSON` v1 备份恢复，不能直接恢复 PWA 文件。Android 恢复限制文件为 10 MB（10 MiB），先校验并显示摘要，用户确认后以单个事务替换本机训练数据；恢复失败会回滚，AI 服务设置与凭证保留。

## 下一步

应优先完成设备上的完整训练流程验收、真实 AI 请求验证、备份恢复在真实设备上的验收与数据库升级策略，再扩展模板编辑和训练周期、可解释的力量等级、长期身体指标、营养与云同步。当前未交付发布签名、商店发布、账号体系、社交或穿戴设备集成。

数据库 schema 仍是首版 v1，**没有任何迁移实现**。任何实体改动都必须同步编写迁移与迁移测试，否则真机升级会直接失败。这是当前最主要的技术风险，详见 `ARCHITECTURE.md` §10。

## 验证记录

2026-12-16 验证结果：Android `testDebugUnitTest`（63 项）、`assembleDebug`、`assembleDebugAndroidTest` 与 `lintDebug` 全部通过。Lint 报告 0 个错误、8 个警告，无提示：8 条全部是依赖与 Gradle 版本更新提示（1 条 AGP、4 条 `GradleDependency`、3 条 `NewerVersionAvailable`），无代码级警告。模拟器（`Medium_Phone_API_37.0`）上 12 项 `connectedDebugAndroidTest` 全部通过，APK 已安装启动，并已检查“我的”页面的文件导出、恢复摘要与取消操作。PWA 的 `npm test` 7 项通过，JS 语法检查、manifest JSON 检查和 Service Worker 缓存路径检查均通过。真实 AI API 调用尚未验证。单元测试覆盖备份解析 23 项、文件读取 3 项及原有业务规则；设备测试覆盖备份往返与回滚 5 项、历史删除 2 项及原有持久化流程。最低 API 真机、不同云文件提供程序、真实换机与后续数据库迁移尚未验收。

## 第三方资源与许可

本仓库**原创代码**以 [MIT 许可证](LICENSE)发布。`LICENSE` 保持标准 MIT 文本，以便被 GitHub 与依赖扫描工具正确识别；范围限定与第三方来源说明统一收录在 [NOTICE.md](NOTICE.md)。

需要特别注意，**MIT 许可证不覆盖**以下内容：

- `android/app/src/main/assets/exercises/` 下的动作图片与 `exercise_details.json` 中的讲解文本。这些资源从本地参考工程 `omgym-main` 筛选，其上游注释称抓取自 Hevy 动作库，仓库内未见明确授权声明。来源记录见 [EXERCISE_ASSETS_NOTICE.txt](android/app/src/main/assets/EXERCISE_ASSETS_NOTICE.txt)。
- `research/` 目录及三份研究报告中的第三方页面、截图与应用商店评论。
- `omgym-main/` 参考工程（未随仓库分发）。
- 第三方依赖与 SDK（各自适用原许可证，多为 Apache 2.0）。

分发 APK 或公开使用上述资源前，请自行确认使用权限。详见 [NOTICE.md](NOTICE.md)。
