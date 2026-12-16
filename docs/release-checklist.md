# 发布检查清单

面向"把 GRADUS 装到别人手机上"这一动作。当前状态为 `0.1.0` 内部验证版，**尚未达到可公开发布的状态**。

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
- 只能卸载重装；
- 而 Android **没有导入功能**，卸载等于训练数据永久丢失。

因此第一版公开发布前必须先建立迁移能力，或明确承诺"发布后不再改动 schema"——后者在持续迭代的产品中不可行。

- `[ ]` 添加 `MigrationTestHelper` 用例，至少覆盖"旧版本数据升级后可读"

### 1.2 数据恢复能力

- `[ ]` 实现 `GRADUS-JSON` 导入，或明确在应用内标注"导出不是备份"

现状：Android 只有导出。用户重装、换机、清数据后无法恢复。README 与 `docs/data-model.md` 已说明该限制，但**应用内没有任何提示**，用户可能误以为导出即为备份。

补导入时需处理：

- ID 冲突策略（跳过 / 覆盖 / 生成新 ID）
- `schemaVersion` 高于当前应用时的拒绝
- 外键顺序（必须先 `exercises`，再 `workouts`，再 `sets`）
- 导入后 XP 与成就的重算或保留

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
- `[ ]` 确认 `versionCode` / `versionName` 递增策略
- `[ ]` 生成并归档 mapping 文件（若启用混淆）
- `[ ]` 确认 `allowBackup` 策略

现状 `AndroidManifest.xml` 中 `allowBackup="true"`。这会把 `gradus.db` 纳入系统自动备份。需要权衡：

- 保留：用户换机可恢复训练数据，但数据离开应用沙箱进入 Google 备份；
- 改为 `false`：数据严格留在设备，但换机即丢失。

无论选哪个，都应与 `docs/ai-privacy.md` 的隐私声明保持一致。注意 API Key 存于 `noBackupFilesDir`，**两种选择下都不会进入备份**。

## 3. 功能完整性

以下为原始需求中明确但尚未实现的部分。公开发布时应至少完成或在商店描述中说明缺失：

- `[ ]` 历史训练编辑
- `[ ]` 完整模板编辑（当前仅名称 + 动作多选，目标值走默认）
- `[ ]` 每周多日计划
- `[ ]` 力量排名（`RanksContent` 当前显示"当前不可用"）
- `[ ]` 身体指标时间序列
- `[ ]` 动作教学媒体
- `[ ]` 超级组 / 递减组

明确不在 `0.1.0` 范围内，且不构成缺陷：账号体系、云同步、社交、营养、穿戴设备集成。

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

以下均已在 2026-12-16 验证通过：

- `[x]` `testDebugUnitTest` — 37/37 通过
- `[x]` `assembleDebug` — BUILD SUCCESSFUL
- `[x]` `assembleDebugAndroidTest` — BUILD SUCCESSFUL
- `[x]` `lintDebug` — 0 error / 9 warning / 1 hint（警告全为依赖版本提示）
- `[x]` `connectedDebugAndroidTest` — 5/5 通过（模拟器）

设备测试覆盖：

1. 重复完成训练不产生双倍 XP
2. 空训练无法完成
3. 删除中间组后位置无空洞
4. Room 关闭重开后数据持久
5. 导出文件不含凭证

- `[x]` PWA `npm test` — 7/7 通过
- `[x]` Service Worker 缓存路径检查
- `[x]` manifest JSON 有效性

## 6. 文档

- `[x]` `README.md` — 项目概览、文档索引、构建命令、验证记录、许可范围
- `[x]` `ARCHITECTURE.md` — 分层、数据模型、AI 数据流、风险、扩展指引
- `[x]` `CHANGELOG.md` — `0.1.0` 变更记录
- `[x]` `CONTRIBUTING.md` — 环境、命令、约定、AI 硬约束
- `[x]` `LICENSE` — 标准 MIT 文本（保持纯净，便于 GitHub / SPDX 正确识别）
- `[x]` `NOTICE.md` — 许可范围说明：动作资源、研究资料、参考工程、第三方依赖均不在 MIT 覆盖内
- `[x]` `.github/workflows/` — Android CI 与 PWA tests
- `[x]` `docs/data-model.md` — 字段级数据模型
- `[x]` `docs/ai-privacy.md` — 数据边界说明
- `[x]` `docs/release-checklist.md` — 本文
- `[x]` `android/README.md` — Android 构建与实现边界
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

1. **补 `addMigrations` 骨架**（即使暂时只有空迁移），避免未来升级崩溃；
2. **应用内明确提示"导出不是备份"**；
3. **处理动作图片授权**，或临时移除图片；
4. **用真实 Key 跑通一次请求**，确认功能不是纸面可用。

四步之外的工作可以留到有发布意图时再做。
