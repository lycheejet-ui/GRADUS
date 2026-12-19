# NOTICE — 许可范围与第三方资源

`LICENSE` 中的 MIT 条款**仅覆盖本仓库的原创代码**。本文件说明哪些内容不在 MIT 覆盖范围内，以及它们的来源与授权状态。

这样拆分是为了让 `LICENSE` 保持标准 MIT 文本，从而能被 GitHub、SPDX 工具和依赖扫描器正确识别；同时避免把限制性说明塞进许可证正文而造成歧义。

---

## 1. 动作图片与讲解文本

| 路径 | 内容 | 规模 |
| --- | --- | --- |
| `android/app/src/main/assets/exercises/` | 50 个动作示意图（PNG） | 约 388 KB |
| `android/app/src/main/assets/exercise_details.json` | 42 个动作的文字讲解 | 约 36 KB |

**来源**：从本地参考工程 `omgym-main` 筛选而来。该工程源码注释称图片与讲解抓取自 Hevy 动作库。

**授权状态**：仓库内**未见明确授权声明**。上游工程本身未附带允许再分发的许可证。

**影响**：这两部分内容**不在 MIT 覆盖范围内**。分发 APK、公开发布截图或商用之前，必须自行取得授权，或替换为自有/明确许可的素材。程序代码中引用这些资源的逻辑本身仍属 MIT。

来源记录另见 [`android/app/src/main/assets/EXERCISE_ASSETS_NOTICE.txt`](android/app/src/main/assets/EXERCISE_ASSETS_NOTICE.txt)。

---

## 2. 研究资料

| 路径 | 内容 |
| --- | --- |
| `research/` | 竞品调研的页面抓取、应用商店截图（含 `research/xunji/screenshots/`）与临时浏览器缓存 |
| 根目录三份研究报告 | 产品研究输入文档 |

**来源**：第三方应用商店页面、竞品应用截图与公开评论。其中的图片、界面截图、文案与商标归各自权利人所有。

**授权状态**：仅作为研究与设计参考收录，**未取得再分发许可**。

**影响**：不在 MIT 覆盖范围内。`research/.browsers/`（浏览器临时缓存）已在 `.gitignore` 中排除，不随仓库分发。

---

## 3. 本地参考工程

`omgym-main/` 是从第三方获取的参考工程，**已通过 `.gitignore` 排除，不随本仓库分发**。

仓库中出现的对 `omgym-main` 的引用仅用于说明动作资源的筛选来源，不构成对该工程内容的分发或转授权。

---

## 4. 第三方依赖、SDK 与商标

本项目依赖的库、框架与开发工具各自适用其原有许可证，包括但不限于：

- Android SDK、AndroidX、Jetpack Compose、Material 3
- Room、WorkManager、Navigation Compose、Kotlin Coroutines
- Kotlin 标准库与 Gradle 构建工具

这些组件的许可证（多为 Apache License 2.0）**优先于**本仓库的 MIT 条款，不受本仓库许可证变更影响。

"GRADUS" 名称与品牌图标（`pkg/`、`GRADUS-v2/`、`android/` launcher 图标、`public/assets/`）为本项目所有。MIT 许可证授予的是代码使用权利，不构成商标授权——衍生分发不得暗示与原项目存在官方关联或背书。

`pkg/redesign-v2/fonts/` 中的 `Inter-var.woff2` 与 `SpaceGrotesk-var.woff2` 分别来自 Inter 与 Space Grotesk 字体项目，适用 **SIL Open Font License 1.1**，不适用本仓库的 MIT 条款；它们仅用于 v2 设计探索脚本，不是 Android 应用资源。`GRADUS-v2/` 与 `pkg/redesign-v2/` 内的界面稿、图标与截图为本项目原创设计素材，归本项目所有。

---

## 一句话总结

**代码可以放心按 MIT 使用；动作图片、讲解文本与研究截图不能。** 需要商用或公开分发时，请先处理第 1、2 节所列素材的授权问题。
