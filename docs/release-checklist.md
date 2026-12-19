# 发布检查清单

面向"把 GRADUS 装到别人手机上"这一动作。最近发布为 `0.3.0-beta` 预发布版；当前代码为 `0.5.0-beta` 预览（未发布，v2 视觉系统部分落地），**尚未达到可公开发布的状态**。

每项标注：

- `[x]` 已完成并验证
- `[ ]` 未完成 —— 公开发布前必须处理
- `[~]` 部分完成 —— 见说明

风险的整体排序与理由见 [ARCHITECTURE.md §10](../ARCHITECTURE.md#10-已知缺口与风险)。

## 1. 阻断项（不处理则不应分发）

### 1.1 数据库迁移

- `[ ]` 实现 `Migration` 框架，并在 `Room.databaseBuilder(...)` 调用 `.addMigrations(...)`

当前 `GradusDatabase` 为 `version = 1` 且**没有注册任何迁移**。首版安装没有问题，但一旦发布后修改任何实体：

- 已安装用户升级后启动即抛 `IllegalStateException: Room cannot verify the data integrity`；
- JSON 恢复不能修复启动时的数据库校验失败；
- 即使重新安装，也只能恢复提前导出的备份，尚未备份的数据仍有丢失风险。

因此第一版公开发布前必须先建立迁移能力，或明确承诺"发布后不再改动 schema"——后者在持续迭代的产品中不可行。

- `[ ]` 添加 `MigrationTestHelper` 用例，至少覆盖"旧版本数据升级后可读"

### 1.2 数据恢复验收

- `[x]` `GRADUS-JSON` v1 备份恢复已实现，自动化测试通过（备份解析/读取单元 26 项、备份设备 5 项；另有历史删除设备 2 项），真实设备验收待完成

当前流程为：读取不超过 10 MB（10 MiB）的 UTF-8 文件 → 校验版本、字段、范围、ID、顺序和引用 → 预览数量摘要 → 用户确认整库替换。仓储在单个事务中清理并恢复，失败时回滚；XP 与成就记录按备份保留，当前内置动作中缺少的条目会补入。新导出包含收藏、模板动作 ID 与显式 `null`，兼容旧 Android v1 导出的相关缺失字段。AI 服务配置与凭证不受影响。

- `[ ]` 在真实设备上验收导出后恢复、取消确认、损坏/超限文件拒绝、事务失败后原数据保留
- `[ ]` 验收不同文件提供程序、换机和重装后的恢复
- `[ ]` 验收最低 API 与大文件边界

恢复是完整替换，不按 ID 合并，也不兼容 PWA 格式。格式与限制见 [Android 备份与恢复](android-backup.md)。

### 1.3 动作资源授权

- `[ ]` 确认 `assets/exercises/` 下 50 个图片与 42 条讲解文本的使用权限，或替换为自有资源

来源为本地 `omgym-main`，其上游注释称抓取自 Hevy 动作库，仓库内**无明确授权声明**。原始记录见 `android/app/src/main/assets/EXERCISE_ASSETS_NOTICE.txt`。

MIT 许可证**不覆盖**这些资源。公开分发 APK 前必须二选一：

1. 取得授权并记录授权凭据；
2. 替换为可商用资源，或移除图片仅保留文字名称。

### 1.4 真实 AI 调用验证

- `[ ]` 使用有效 API Key 完成一次端到端调用

未验证项：

- 实际连通性与 TLS 握手
- `deepseek-flash` 模型名是否有效
- 各任务的实际响应质量与长度
- 实际费用量级
- 其他 OpenAI 兼容服务能否直接替换

代码路径完整，单元测试覆盖了解析与上下文构建，但没有任何真实请求被发出过。

## 2. 发布工程

- `[ ]` 配置 release 签名（当前仅 debug 签名）
- `[ ]` 配置 `signingConfigs` 与 `buildTypes.release`，密钥库不入库
- `[ ]` 关闭 release 构建的 `isDebuggable`
- `[x]` 确认 `versionCode` / `versionName` 递增策略 — 遵循语义化版本，功能新增升 minor 并同步 `versionCode`（`0.1.0`/1 → `0.2.0`/2 → `0.3.0-beta`/3 → `0.5.0-beta`/5 预览，未发布）
- `[ ]` 生成并归档 mapping 文件（若启用混淆）
- `[ ]` 确认 `allowBackup` 策略

现状 `AndroidManifest.xml` 中 `allowBackup="true"`。这会把 `gradus.db` 纳入系统自动备份。需要权衡：

- 保留：用户换机可恢复训练数据，但数据离开应用沙箱进入 Google 备份；
- 改为 `false`：停止系统自动备份，换机时需由用户提前导出 JSON 并在新设备恢复。

无论选哪个，都应与 `docs/ai-privacy.md` 的隐私声明保持一致。注意 API Key 存于 `noBackupFilesDir`，**两种选择下都不会进入备份**。

## 3. 功能完整性

历史训练删除已实现，确认后同步清理关联组和 XP、重算统计与成就，并保留仍达标成就的原解锁时间。历史编辑仍是以下缺口之一。

以下为原始需求中明确但尚未实现的部分。公开发布时应至少完成或在商店描述中说明缺失：

- `[ ]` 历史训练编辑
- `[ ]` 完整模板编辑（已支持动作排序，创建时目标值仍走默认）
- `[ ]` 每周多日计划
- `[ ]` 力量排名（`RanksContent` 当前显示"当前不可用"）
- `[ ]` 身体指标时间序列
- `[ ]` 动作教学媒体
- `[ ]` 超级组 / 递减组

明确不在 `0.3.0-beta` 范围内，且不构成缺陷：账号体系、云同步、社交、营养、穿戴设备集成。

## 4. 设备与兼容性

- `[ ]` 在 `minSdk 24`（Android 7.0）真机验证

当前仅在模拟器验证，且未覆盖最低 API 的设备。需重点确认：

- `java.time` 通过 `isCoreLibraryDesugaringEnabled = true` 提供，需确认 desugar 在 API 24 上无运行时问题；
- `POST_NOTIFICATIONS` 仅在 API 33+ 需要，API 24–32 的通知行为需实测；
- `noBackupFilesDir` 与 AndroidKeyStore 在低版本的可用性。

- `[ ]` 屏幕方向策略

当前未锁定方向，横屏与大屏布局未专门验收。

- `[x]` 深浅色主题均已实现
- `[x]` kg/lb 单位切换已实现

## 5. 已验证项

以下为 2026-12-17 `0.3.0-beta` 的完整验证结果：

- `[x]` `testDebugUnitTest` — 82/82 通过
- `[x]` `assembleDebug` — BUILD SUCCESSFUL（APK 22,559,349 字节，SHA256 `d55a06e0…db0ecc9`）
- `[x]` `assembleDebugAndroidTest` — BUILD SUCCESSFUL
- `[x]` `lintDebug` — 0 error / 8 warning / 0 hint（8 条警告全部为依赖与 Gradle 版本更新提示：1 条 `AndroidGradlePluginVersion`、4 条 `GradleDependency`、3 条 `NewerVersionAvailable`；无代码级警告）
- `[x]` `connectedDebugAndroidTest` — 15/15 通过（模拟器 `Medium_Phone_API_37.0`）

单元测试分布：`TrainingBackupParserTest` 23、`AiCoachViewModelTest` 19、`AiResponseParserTest` 11、`TrainingInsightsTest` 8、`TrainingContextBuilderTest` 8、`TrainingRulesTest` 7、`BackupFileReaderTest` 3、`WeeklyReportReminderTest` 3。

设备测试覆盖（15 项）：

1. 重复完成训练不产生双倍 XP
2. 空训练无法完成
3. 删除中间组后保留安全排序空洞，删除动作后可重新添加
4. Room 关闭重开后数据持久
5. 导出文件不含凭证
6. 备份往返后整库替换，收藏、模板、进行中训练与 XP 均保留
7. 旧 Android v1 备份（缺 `favorites`、可空字段、模板动作 ID）可恢复
8. 损坏或不合法备份被拒绝，现有数据一行未改
9. 事务内写入失败时整个恢复回滚
10. 恢复后关闭并重开数据库，数据仍完整
11. 删除已完成训练级联清理动作、组与 XP，并按剩余记录重算进度
12. 历史删除拒绝进行中的训练
13. 新建模板保持选择顺序并用于启动训练
14. 模板排序持久化、保留目标参数且不影响进行中训练
15. 非法或失败排序不破坏既有模板与目标值

- `[x]` PWA `npm test` — 7/7 通过
- `[x]` Service Worker 缓存路径检查（`gradus-shell-v4`）
- `[x]` manifest JSON 有效性

当前代码 `0.5.0-beta` 预览（未发布，2026-12-19 00:40 报告）：单测 86/86 通过（`AiCoachViewModelTest` 23 项）；`lintDebug` 0 error / 5 warning / 0 hint；`assembleDebug` 与 `assembleDebugAndroidTest` 通过；调试 APK 23,079,207 字节，SHA256 `ae89ec4bffa7ed74c67015557f5e654932f2f0c3cc9bb75b8766e18a9be2f7d4`；设备测试源文件 18 项（新增模板增量导入 2 项、AI 计划导入保留重量 1 项）**尚未复跑**，不构成本发布基线的一部分。详见 [HANDOFF.md](../HANDOFF.md) §2。

## 6. 文档

- `[x]` `README.md` — 项目概览、文档索引、构建命令、验证记录、许可范围
- `[x]` `AGENTS.md` — Agent 工程约束、红线、验证命令、完成定义
- `[x]` `HANDOFF.md` — 当前状态、未发布改动、v2 设计包、未验证项与下一步
- `[x]` `ARCHITECTURE.md` — 分层、数据模型、AI 数据流、风险、扩展指引
- `[x]` `CHANGELOG.md` — `0.3.0-beta` 变更记录与 `[Unreleased]` 改动
- `[x]` `CONTRIBUTING.md` — 环境、命令、约定、AI 硬约束
- `[x]` `LICENSE` — 标准 MIT 文本（保持纯净，便于 GitHub / SPDX 正确识别）
- `[x]` `NOTICE.md` — 许可范围说明：动作资源、研究资料、参考工程、第三方依赖均不在 MIT 覆盖内
- `[x]` `.github/workflows/` — Android CI 与 PWA tests
- `[x]` `docs/data-model.md` — 字段级数据模型
- `[x]` `docs/android-backup.md` — Android JSON v1 格式、恢复流程与限制
- `[x]` `docs/ai-privacy.md` — 数据边界说明（含计划制定个人资料/收藏单独授权）
- `[x]` `docs/release-checklist.md` — 本文
- `[x]` `android/README.md` — Android 构建与实现边界
- `[x]` `pkg/GRADUS-design-spec.md` — v1 设计规范（当前实现）
- `[~]` `GRADUS-v2/GRADUS-design-spec.md` — v2 设计包已入库；主题/图标/递增柱/5 主 Tab 已落地 `0.5.0-beta` 预览，独立新页面与 ★ / 免断卡规则待确认、未实现
- `[ ]` 应用内隐私说明页

最后一项建议在公开发布前补上：`docs/ai-privacy.md` 的内容目前只在仓库里，用户安装 APK 后看不到。

## 7. 商店发布（若上架）

- `[ ]` 隐私政策 URL（应用收集/传输数据的说明）
- `[ ]` 数据安全表单填写（训练数据本地存储、AI 请求由用户触发）
- `[ ]` 应用截图与描述
- `[ ]` 内容分级
- `[ ]` 目标 API 级别符合商店当期要求

## 发布前最小动作序列

若目标是"给别人装上试试"而非公开发布，最低限度应完成：

1. **明确 schema 升级策略**；后续实体变更必须提供真实迁移与迁移测试，空迁移骨架不能保证升级安全；
2. **验收 JSON 备份恢复**，包括整库替换、旧 v1 兼容和失败回滚，并在试用前保存备份；
3. **处理动作图片授权**，或临时移除图片；
4. **用真实 Key 跑通一次请求**，确认服务连通性、模型与响应符合预期。

四步之外的工作可以留到有发布意图时再做。
