# Symmetry 健身应用游戏化激励系统深度逆向分析报告

> **报告性质**：产品逆向分析（Product Reverse Engineering），面向健身应用产品设计，不含任何代码开发或功能实现建议之外的实现代码。
>
> **研究对象**：Symmetry: Gym Workout Tracker（iOS）/ Symmetry: AI Gym Workout Log（Android），官网 https://symmetry.club/en
>
> **研究时间**：2026 年 12 月 15 日（所有网页、应用商店数据均于该日抓取）
>
> **证据分级**：本报告对每一条重要结论标注证据状态——**Verified**（官方明确披露，有直接证据）、**Observed**（在官方页面、官方截图、公开前端构建产物或应用商店公开界面中直接观察到）、**Inferred**（基于现有证据的推断，非官方确认）、**Unknown**（暂时无法确认）。凡未标注来源的数学公式、伪代码与数值，均为本研究构建的**示意模型**，不代表 Symmetry 的真实算法。
>
> **版本说明**：本报告为第二轮修订版（2026-12-15）。第一轮基于官网文案、应用商店与官方截图；第二轮引入 **REA（Reverse Engineering Analysis）工具链**，对 `symmetry.club` 的公开前端构建产物做静态提取与无头浏览器整页截图，新增 6 个正文章节、2 个代码层存在性否证小节、11 项待验证问题，并**推翻 1 项旧结论**（挑战系统）。所有前端提取内容最高只标为 **Observed**，原因是官方已在页面上明确声明这些数值为示意/概念演示——详见 §3.2、§14.1b、§14.1c、§14.4.1。

---

## 1. 执行摘要（Executive Summary）

### 1.1 一句话结论

**Symmetry 的游戏化核心不是 XP，也不是成就系统，而是一套以"相对力量百分位"为度量单位的四层等级体系（Ranks），配合连续训练（Streaks）、个人最佳（PR）、社交认可（Respects）与年度回顾，构成"能力表达 + 习惯维持 + 社交比较"的三位一体激励结构。** 它刻意不发行虚拟货币、不做积分商城，用"你在同类人群中的位置"替代"你攒了多少分"，从而在激励用户的同时避免奖励通胀和刷量行为。

### 1.2 关键发现（按模块）

| 模块 | 核心结论 | 证据状态 |
|---|---|---|
| **Ranks** | 9 个等级（Iron → Bronze → Silver → Gold → Ruby → Emerald → Diamond → Champion → Symmetric），前 8 个各分 I / II / III 三档，Symmetric 无细分，合计 **25 个等级档位**；Symmetric 为社区前 1% | Verified |
| **Ranks 计算** | 按**动作 × 性别**建立独立社区队列（cohort），成绩先按**体重做异速生长缩放（allometric scaling）**，再映射到该队列的**百分位区间**；不要求测 1RM，普通训练的"重量 × 次数"即可计分 | Verified |
| **Ranks 四层** | Exercise Rank → Muscle Rank（按训练组数加权）→ Muscle Group Rank（arms / legs / chest / back / shoulders / core 六个区域）→ Global Rank（**至少 10 个拥有等级的动作**才解锁） | Verified |
| **Ranks 保护** | 每个动作的分数**不低于历史最高分的 85%**；晋升后有"坏训练日"保护；**停训不降级**；但持续表现下降或官方**手动重校准阈值**可导致降级；修改体重会重算分数 | Verified |
| **Ranks 平滑** | 新系统强调"持续表现（sustained performance）"，**近期训练权重高于单次爆发**；官方以三条曲线（稳定进步 / 单次爆发 / 一次糟糕训练）做概念演示，但未公开公式 | Verified（概念）/ Unknown（公式） |
| **XP / Rewards** | **未发现任何独立的 XP、积分、金币、虚拟货币、兑换商店或装饰解锁体系**。App Store / Google Play 描述中出现的 "achievements" 为泛称；Google Play 页面中 "XP, ACHIEVEMENTS & STREAKS" 字样属于推荐位中另一款应用（Fitonomy）的描述，**不是 Symmetry 的功能** | Verified（不存在）/ 需特别澄清 |
| **Achievements** | **未发现独立的成就系统**（无成就列表、徽章墙、成就进度）。里程碑由 **PR 自动检测与庆祝、等级晋升、Best Streak、Days trained、Global Rank 解锁、年度回顾（Your 2026 on Symmetry）** 等嵌入式机制承担 | Verified（无独立系统）/ Inferred（替代机制） |
| **Streaks** | 每次有效训练点亮一天；**最多允许连续休息 2 天，第 3 天仍未训练则重置**；好友可见；重置后无冻结/恢复机制证据 | Verified（核心规则）/ Unknown（边界规则） |
| **社交层** | Following / For you 动态流、**Respects**（对训练/PR 的"致敬"计数）、**Compare**（好友肌肉热力图对比）、Followers / Following | Observed（官方页面与截图） |
| **AI 教练** | "Symmetry Intelligence"：Ask me anything、Daily Compass、Smart Suggestions、Adaptive Intelligence，可解释上次训练、推荐下次重量 | Observed（官网首页）/ Unknown（与 Ranks 的联动细节） |

#### 1.2b 第二轮 REA 带来的四项修正与三项新发现

> 第一轮结论建立于官网文案、应用商店与官方截图之上。第二轮改用 REA 工具链对公开前端构建产物做静态提取，结果**一项旧结论被推翻、两项结论被显著加强、三项机制为首次发现**。以下为增量摘要，详细论证见括号内章节。

| 类型 | 内容 | 影响 | 详见 |
|---|---|---|---|
| **推翻** | 第一轮判定"挑战（Challenge）系统不存在"。实际存在 `/reto/:code` 挑战邀请落地页 | 6.1.2 与 8.1 已加"本轮修正声明"；8.2 系统关系图删除"挑战不存在"节点 | 6.1.2 / 8.8 |
| **加强** | "无 XP"从文案层"未发现"升级为**代码层否证**：`xp` 48 次命中全为 React 内部标识符（`expirationTime`/`exports`/`jsx`），`points` 仅 1 次 `navigator.maxTouchPoints` | 结论从 "Verified（未发现）" 收紧为 "Verified（不存在）" | 5.1.3b / 5.1.3c |
| **加强** | "无独立成就系统"获得同类代码层支持：`achievement`/`logro`/`medal`/`coin` 全为 0，`badge` 仅 1 次且为 `rankBadge` | 同上 | 6.1.3 |
| **新发现** | **共享 Streak**：`/racha/:code`，两人各自每周训练 2 天，任一方漏练则断。与个人 Streak（每日、可连休 2 天）构成"高频 / 低门槛"分层 | 修正第一轮"只有单一 streak"的隐含假设；新增状态机 | 7.1.1c / 7.2b |
| **新发现** | **Guest Pass**：`/pase/:code`，赠 1 个月 PRO，注册即生效、不自动扣费；六位 base32 码刻意排除 `0/1/I/O/L/U` 等易混字符 | 一条完整的零摩擦拉新闭环 | 8.8 |
| **新发现** | **三套邀请并存且分渠道归因**：`medium=racha` / `reto` / `pase`，说明官方分别度量三种社交裂变的转化 | 可作为"社交机制分层度量"的参考实现 | 8.8 |
| **新发现** | **Respects 的完整交互还原**：12 个飞出气泡上限、三档倾斜角 `(8+id%3*6)`、自定义光标热区 13×12、`+544` 计数滚动、8 条通知文案（其中 4 条全部锚定同一具体 PR） | 把"点赞"从功能点升级为可复用的手感设计规范 | 8.7 |
| **新发现** | 前端存在完整的 **9 等级 `ie` 表 + 25 档 `Oe` 表**，但页面自带 "Illustrative chart…does not reproduce the real cutoffs" 声明 | 建立"结构可复用、数值不可复用"的判读框架；徽章 25 个 webp 为"25 档"提供独立印证 | 4.1.3b / 4.1.3c / 4.1.8 |
| **新发现** | Ranks 页内嵌 **EWMA 演示实现（α=0.3）** 与 **对比器公式（含 15 次上限）**，均为 "Conceptual demo" | 可提炼设计信号（15 次后边际信息趋零），但**不可当官方算法**；已设反模式警告 | 4.2.15 |

### 1.3 规模与商业数据（官方口径）

| 指标 | 数值 | 截止时间 | 来源 |
|---|---|---|---|
| 下载量 | 3M+ | 2026 年 9 月 | 官网 About / Press |
| 活跃用户 | 1M+ | 2026 年 5 月 | 官网 About / Press |
| 完成训练次数 | 4.9M+ | 2026 年 5 月 | 官网 About / Press |
| 评分 | 4.8/5（App Store 与 Google Play） | 2026 年 11 月 | 官网 About / Press |
| App Store 美区评分 | 4.80（7,491 条评分） | 2026 年 12 月 15 日 | iTunes Lookup API |
| Google Play 评分 | 4.8（412K 条评论），1M+ 下载 | 2026 年 12 月 15 日 | Google Play 页面 |
| 订阅 | Symmetry Pro：€12.99/月 或 €39.99/年（西班牙 App Store） | 2026 年 10 月 | 官网 About / llms.txt |

### 1.4 对设计者的五条核心启示

1. **用"相对位置"而非"绝对数字"作为能力反馈**：Symmetry 的等级不是"卧推 100 kg 就是 Gold"，而是"在与你同性别、同动作、体重调整后的社区分布中处于哪个百分位"。这让不同体型的人在同一标尺上可比，也让等级天然具备长期稀缺性（Symmetric 永远只有前 1%）。
2. **等级要分层聚合，而不是只有一个总分**：动作 → 肌肉 → 肌群 → 全身的四层结构，既给出"我哪块弱"的诊断价值，也用"至少 10 个有等级的动作"和"完整身材比单一强项更重要"的设计，阻止用户只练卧推刷全局等级。
3. **保护机制比奖励更能留住用户**：85% 历史分数下限、晋升后坏日子保护、停训不降级，直接针对"一次失误就掉级"这一健身应用最常见的流失触发点；同时用持续表现平滑抑制单次超常发挥。
4. **不发行货币，就不会有通胀**：没有 XP、金币、商店，就没有"刷无意义训练换积分"的套利空间，也没有奖励贬值问题。激励来自能力表达（Ranks）、习惯可视化（Streaks）、社交认可（Respects）和年度身份叙事（年度回顾）。
5. **Streak 的设计要承认恢复**：允许连续休息两天、并把休息日以月亮图标显式可视化，是把"恢复"纳入节奏，而不是要求每天高强度训练——这一点对健身类产品尤其值得借鉴。

---

## 2. 产品介绍与研究范围

### 2.1 产品概况

| 项目 | 内容 | 证据状态 |
|---|---|---|
| 产品名称 | Symmetry: Gym Workout Tracker（iOS）/ Symmetry: AI Gym Workout Log（Android） | Verified |
| 开发者 | SymmetryClub LLC（iOS）/ Symmetry Dev（Google Play）；官网主体为 Symmetry Club LLC，注册地美国特拉华州 Dover | Verified |
| 成立时间 | 2024 年 | Verified |
| 创始人 | Miguel Ortiz、Mauro Botanes、Diego Moreno | Verified |
| 团队 | 完全远程，2–10 人（官网结构化数据） | Verified |
| 定位 | AI 驱动的个性化健身房/居家训练 App：自动生成计划、渐进超负荷、记录训练、按动作/肌肉/肌群/全身给出等级、社交动态 | Verified |
| 平台 | iOS（最低 16.6）、Android | Verified |
| 商业模式 | 免费下载 + 可选订阅 Symmetry Pro（€12.99/月 或 €39.99/年，西班牙 App Store，2026-10-20 核验） | Verified |
| 当前版本（研究时） | iOS 8.1.0（2026-12-09 发布）；Android 2026-12-08 更新 | Verified |
| 8.1.0 更新要点 | "Your 2026 on Symmetry" 年度回顾（训练小时数、举起的重量、等级，可分享）；编辑自定义动作；Bug 修复 | Verified |

### 2.2 研究范围

本次研究覆盖以下四个系统及其相互关系：

1. **Ranks（等级体系）**：等级架构、计算机制、四层聚合、更新与保护、用户体验。
2. **XP / Rewards（经验值与奖励体系）**：先做存在性验证，再分析替代性进度指标。
3. **Achievements（成就系统）**：先区分 Rank / Achievement / PR / Streak / Challenge / Badge，再做存在性验证与替代机制分析。
4. **Streaks（连续训练体系）**：计算规则、界面、心理设计。

此外，报告还包含：四套系统的协同关系（第 8 节）、五类用户的生命周期推演（第 9 节）、产品优缺点评估（第 10 节）、面向自有健身应用的设计启示与两套可选方案（第 11–12 节）、未确认问题清单（第 13 节）、参考资料（第 14 节）。

### 2.3 研究边界与诚实声明

- **未进行 App 内实际操作**：本次研究在桌面环境完成，不具备 iOS / Android 设备或模拟器，因此**没有**实际注册、记录训练或观察 App 内的实时动画与弹窗。所有"App 内界面"的描述均来自**官方 App Store 截图、官网页面展示的 App UI、应用商店描述与公开用户评论**，并标注为 Observed 或 Inferred。
- **不绕过任何限制**：未绕过登录、付费墙，未破解客户端，未拦截私人通信，未访问未授权后台接口。全部资料来自公开网页、公开应用商店页面与公开 API（iTunes Lookup）。
- **公式为示意**：官方明确表示"精确配方不公开（The exact recipe? We don't publish it）"。本报告中的公式、伪代码与数值示例，除注明"官方"外，均为**研究示意模型**，用于帮助理解设计思想，不可当作 Symmetry 的真实算法。
- **不把其他 App 的功能误记为 Symmetry**：Google Play 页面推荐位中出现了 Fitonomy 的描述（含 "XP, ACHIEVEMENTS & STREAKS" 字样），本报告已核实其归属并在第 5、6 节特别说明，避免误判。

---

## 3. 资料来源及研究方法

### 3.1 证据分级定义

| 等级 | 定义 | 在本报告中的使用方式 |
|---|---|---|
| **Verified** | 官方明确披露，有直接文字或结构化数据证据 | 直接陈述，附来源 URL |
| **Observed** | 在官方页面、官方截图、应用商店公开页面或公开评论中直接看到 | 描述所见，注明载体（页面/截图/评论） |
| **Inferred** | 基于已验证事实的合理推断，官方未确认 | 明确写"推断"，并说明推断依据 |
| **Unknown** | 现有公开资料无法确认 | 明确写"未知"，不编造 |

### 3.2 资料清单（均于 2026-12-15 抓取）

> **本轮（第二轮）新增方法**：除官方页面与商店资料外，使用 REA（Reverse Engineering Analysis）工具链对 `symmetry.club` 的公开前端构建产物（Vite 分块 JS）做了静态提取，并把官网在无头浏览器中渲染后整页截图存档。前端资源是**公开可获取的静态文件**，不是对 App 私有二进制的逆向，也不涉及任何账号数据。其证据等级统一定为 **Observed（前端实现观察）**，并且凡官网已明确声明"示意/概念演示"的段落，一律标注该声明，不得升级为 Verified。

| # | 资料 | URL / 位置 | 用途 |
|---|---|---|---|
| 1 | 官网首页 | https://symmetry.club/en | 产品定位、Streak 规则、Social/Respects、AI 教练、规模数据 |
| 2 | 官方 Ranks 专题页 | https://symmetry.club/en/ranks | 等级架构、四层聚合、计分家族、85% 保护、平滑、FAQ（含 JSON-LD FAQPage） |
| 3 | 官方 Support / FAQ | https://symmetry.club/en/support | 产品功能、渐进超负荷、streak 与统计 |
| 4 | 官方 About 页 | https://symmetry.club/en/about-us | 公司背景、团队、使命、价格、数据 |
| 5 | 官方 Press 页 | https://symmetry.club/en/press | 关键数据、功能清单、等级体系概述 |
| 6 | 官方文章《How strong am I?》 | https://symmetry.club/en/articles/how-strong-am-i | 相对力量、1RM 估算、Strength Level 百分位参考、Symmetry ranks 说明 |
| 7 | 官方文章《Workout tracking》 | https://symmetry.club/en/articles/workout-tracker | 追踪指标、PR 自动检测、streak 定位 |
| 8 | 官方 llms.txt / llms-full.txt | https://symmetry.club/llms.txt 、https://symmetry.club/llms-full.txt | 官方为 AI 提供的结构化摘要：功能清单、9 等级概述、FAQ |
| 9 | App Store 元数据 | iTunes Lookup API（id=6474446718，US 区） | 版本、评分、更新说明、应用描述 |
| 10 | App Store 官方截图（10 张） | 已保存至 `research/screenshots/` | Ranks 徽章、Streak 日历、Compare、训练记录、个人主页等 UI |
| 11 | Google Play 页面 | https://play.google.com/store/apps/details?id=club.symmetry.application | 评分、下载量、更新说明、描述 |
| 12 | Google Play 用户评论（20 条） | 同上页面内嵌数据 | 用户对等级、streak、记录流程的真实反馈 |
| 13 | 官网前端主包 `index-BeziNrx_.js` | https://symmetry.club/assets/index-BeziNrx_.js | 路由注册、i18n 文案、系统关键词全量扫描（XP / 货币 / 赛季 / 成就的存在性验证） |
| 14 | Ranks 页分块 `RanksPage-CzuqEtnw.js` | https://symmetry.club/assets/RanksPage-CzuqEtnw.js | 25 档位数组、9 等级百分位数组、EWMA 演示实现、对比器公式、85% 保护组件、9 条英文 FAQ 原文 |
| 15 | 首页分块 `CinematicHomePage-D98gMRWK.js` | https://symmetry.club/assets/CinematicHomePage-D98gMRWK.js | Respects 交互与动画实现、点赞计数逻辑、自定义光标 |
| 16 | 首页文案分块 `RankFloat-oO2G4p9y.js` | https://symmetry.club/assets/RankFloat-oO2G4p9y.js | 首页 Ranks / Streak / Social 全部文案（EN + ES）、8 条通知示例、feed 演示数据、9 等级配色 |
| 17 | 共享 Streak 落地页 `RachaPage-D5y9PMbO.js` | https://symmetry.club/assets/RachaPage-D5y9PMbO.js | `/racha/:code` 邀请落地页文案：共享 streak 每周各 2 天 |
| 18 | 挑战邀请落地页 `RetoPage-BF2ZqrAZ.js` | https://symmetry.club/assets/RetoPage-BF2ZqrAZ.js | `/reto/:code` 挑战邀请落地页 |
| 19 | Guest Pass 落地页 `PasePage-DYAaebkt.js` | https://symmetry.club/assets/PasePage-DYAaebkt.js | `/pase/:code` 免费 1 个月 PRO 邀请（推荐增长机制） |
| 20 | 邀请统一入口 `InviteLinkLanding-BP2LS0g_.js` | https://symmetry.club/assets/InviteLinkLanding-BP2LS0g_.js | `/racha` `/reto` `/pase` 三条邀请路径的路由分发与参数透传 |
| 21 | Ranks 页整页渲染截图 | `research/screenshots/rea_ranks_page_2026-12-15.png` | 无头浏览器渲染后的完整版式与区块顺序（Observed） |

### 3.3 研究方法

1. **逐页抓取与结构化解析**：对官网各页面抓取原始 HTML，剥离脚本与样式后提取正文；解析 `application/ld+json` 中的 Organization、MobileApplication、FAQPage、BreadcrumbList 数据，确保 FAQ 原文完整无截断。
2. **页面脚本数据检索**：在 Ranks 页 HTML 中检索 `percentile`、`cutoff`、`threshold` 等关键词，确认页面仅提供示意性百分位演示（Ruby II = Percentile 60–65，top 38%），并明确标注"不代表 App 的真实 cutoff"。
3. **官方截图视觉审查**：逐张查看 10 张 App Store 截图，转录界面文字、数字、图标与状态（如 98 Day streak、Best streak 101、Days trained 240、Rank up 卡片、Compare 肌肉热力图）。
4. **应用商店评论编码**：解析 Google Play 页面内嵌的 20 条最新评论（2026-10 至 2026-12），按 `rank / streak / achiev / xp / level / badge / reward / point` 关键词标记，提取与游戏化相关的用户体验证据。
5. **交叉验证**：同一事实尽量用两个以上来源互证（例如 "9 个等级 / Symmetric top 1%" 同时见于 Ranks 页、Press 页、llms-full.txt 与 App Store 描述）。
6. **前端构建产物静态提取（本轮新增）**：通过 REA 工具链定位站点主包与懒加载分块，下载并检索三类内容——(a) 文案字典（EN/ES 对照，用于校验官方页面文案是否与营销素材一致）；(b) 演示数据结构（等级数组、情景曲线、feed 假数据）；(c) 演示交互实现（平滑函数、对比器公式、计数动画）。提取时**同时抓取该段代码所在区块的官方免责声明**，以确保演示代码不被误读为生产算法。
7. **系统关键词全量扫描（本轮新增）**：对主包与各分块做 `xp / points / coin / currency / league / season / achievement / medal / badge / ranking / leaderboard` 等关键词计数，并逐条检查命中上下文，剔除压缩变量名造成的假阳性（详见 5.1.2）。
8. **明确标注推断**：凡官方未披露的公式、权重、阈值、边界规则，一律标注 Unknown 或 Inferred，并在第 13 节汇总。

### 3.4 方法局限

- 无 App 实机体验，无法验证训练完成后的真实动画、音效、弹窗顺序与后台计算时延。
- 官方 Ranks 页明确拒绝公开公式，因此"计算机制"部分只能还原到**设计原则与概念模型**层面。
- Google Play 评论仅解析到页面首屏加载的 20 条；App Store 评论 RSS 在本次抓取中未返回内容，未纳入分析。
- 官方数据的统计口径存在差异（例如官网称 363,000+ ratings，而 App Store 美区 API 显示 7,491 条评分、Google Play 显示 412K 条评论），本报告分别标注来源，不做合并推算。
- **前端代码观察的固有限制**：本报告分析的 `RanksPage` / `CinematicHomePage` 等分块是**营销站点的前端代码**，其等级数组、情景曲线、平滑系数都服务于页面上的可视化演示，官方已在页面内明确写出"不复制 App 的真实 cutoff"与"不使用 Symmetry 的公式"。因此这些代码可以**证伪**某些说法（例如"官网从不披露任何百分位数值"）、可以**印证**某些机制存在（例如确实有平滑、确实有 85% 保护），但不能**证明** App 内真实算法的参数。
- **未做真机与网络抓包**：没有对 iOS / Android 客户端做任何抓包、注入或反编译；所有"App 内行为"的结论仍来自官方描述、商店截图与用户评论。

---

## 4. Ranks 等级体系深度分析

> 本章是报告的核心。官方 Ranks 页（https://symmetry.club/en/ranks）提供了较完整的机制说明与 FAQ，但明确拒绝公开精确公式（"The exact recipe? We don't publish it."）。因此本章把内容分为三层：**官方事实（Verified）**、**界面观察（Observed）**、**研究推断与示意模型（Inferred / 示意）**。

### 4.1 等级架构

#### 4.1.1 一共有多少等级？

官方口径（Verified，来源：Ranks 页、Press 页、llms-full.txt）：

- **9 个等级**：Iron → Bronze → Silver → Gold → Ruby → Emerald → Diamond → Champion → Symmetric。
- **前 8 个等级各分 3 个细分级别**：I、II、III（"From Iron to Champion, every rank has three divisions: I, II, and III"）。
- **Symmetric 是最高等级，没有细分**，对应社区前 1%（"reserved for the top 1%, with no divisions"）。
- 因此总档位数为 **8 × 3 + 1 = 25 个等级档位**。

#### 4.1.2 等级晋升结构图

```mermaid
flowchart LR
    IR["Iron<br/>I → II → III"] --> BR["Bronze<br/>I → II → III"]
    BR --> SI["Silver<br/>I → II → III"]
    SI --> GO["Gold<br/>I → II → III"]
    GO --> RU["Ruby<br/>I → II → III"]
    RU --> EM["Emerald<br/>I → II → III"]
    EM --> DI["Diamond<br/>I → II → III"]
    DI --> CH["Champion<br/>I → II → III"]
    CH --> SY["Symmetric<br/>Top 1% · 无细分"]
```

> 读图说明：箭头表示晋升方向；每个等级内部从 I 升到 II、再到 III，然后进入下一个等级的 I（Verified："Within each rank, you move from I to II and then III before reaching the next one."）。

#### 4.1.3 完整等级表（25 档）

| 等级 | 细分档位 | 徽章视觉（Observed，来自 App Store 截图 04） | 官方给出的社区位置信息 | 证据状态 |
|---|---|---|---|---|
| Iron | I / II / III | 银灰色三角盾，带双翼 | 未披露具体百分位区间 | Verified（存在）/ Unknown（区间） |
| Bronze | I / II / III | 铜色盾形，带双翼 | 未披露 | 同上 |
| Silver | I / II / III | 银色菱形，带双翼 | 未披露 | 同上 |
| Gold | I / II / III | 金色五边形，带双翼 | 未披露 | 同上 |
| Ruby | I / II / III | 红色六边形，带双翼 | 官方示意：Ruby II = Percentile 60–65（"top 38% strongest"），但页面明确标注为**示意，不代表真实 cutoff** | Verified（示例）/ Unknown（真实区间） |
| Emerald | I / II / III | 绿色六边形，带双翼 | 未披露 | Verified（存在）/ Unknown（区间） |
| Diamond | I / II / III | 蓝色菱形/冠形，带冠翼 | 未披露 | 同上 |
| Champion | I / II / III | 紫色六边形，带冠翼与皇冠 | 未披露 | 同上 |
| **Symmetric** | 无细分 | 金色皇冠 + 蓝色球体 + 金翼 | **社区前 1%** | Verified |

> 重要说明：官方只明确披露了 **Symmetric = Top 1%** 以及一个**示意性**的 Ruby II 示例（Percentile 60–65）。其余 23 个档位的真实百分位 cutoff 均未公开，且官方强调"真实分布按动作逐一从社区数据测量，剔除异常条目并要求最小样本后才发布等级"（Verified）。任何声称"Iron 是 0–10%、Bronze 是 10–20%"的说法都不是官方数据。

#### 4.1.3b 前端存在的完整百分位区间表（Observed，但官方声明为示意）

本轮从 Ranks 页分块 `RanksPage-CzuqEtnw.js` 中提取到站点**实际渲染用的**两套数组。这是本次逆向分析在等级架构上最重要的新证据，但它**不是** App 的真实 cutoff，理由见本节末尾的官方免责声明。

**（1）9 等级百分位区间（数组 `ie`）**

| 等级 | pMin | pMax | 区间宽度 | 色 A | 色 B | 备注 |
|---|---|---|---|---|---|---|
| Iron | 0 | 10 | 10 | `#7C838D` | `#3A3F47` | |
| Bronze | 10 | 25 | 15 | `#A37359` | `#5E3928` | |
| Silver | 25 | 40 | 15 | `#B4BAC4` | `#767C88` | |
| Gold | 40 | 55 | 15 | `#EDB554` | `#B6762F` | |
| Ruby | 55 | 70 | 15 | `#DE5F70` | `#8E2537` | 与 4.1.3 中"Ruby II = 60–65"的示例自洽 |
| Emerald | 70 | 85 | 15 | `#6FAB7D` | `#24472A` | |
| Diamond | 85 | 95 | 10 | `#95C7EF` | `#5B7590` | |
| Champion | 95 | 99 | 4 | `#7523C3` | `#3F1852` | |
| **Symmetric** | **99** | **100** | **1** | `#3074F8` | `#12356F` | 数组内标记 `apex: true`，与"Top 1%"完全一致 |

**（2）25 档位区间（数组 `Oe`）**

| 等级 | I | II | III |
|---|---|---|---|
| Iron | 0–3 | 3–5 | 5–10 |
| Bronze | 10–15 | 15–20 | 20–25 |
| Silver | 25–30 | 30–35 | 35–40 |
| Gold | 40–45 | 45–50 | 50–55 |
| Ruby | 55–60 | 60–65 | 65–70 |
| Emerald | 70–75 | 75–80 | 80–85 |
| Diamond | 85–89 | 89–92 | 92–95 |
| Champion | 95–97 | 97–98 | 98–99 |
| Symmetric | —（`division: null`） | — | 99–100 |

**（3）为什么不能把这套数字当成真实 cutoff**

官方在同一区块内给出了明确声明（Verified，原文）：

> "**Illustrative chart: it explains how percentiles work, but it does not reproduce the real cutoffs used by the app.** The real distribution is measured exercise by exercise from community data, removing odd entries and requiring a minimum sample before ranks are published."

因此正确的读法是：

- **可以确认**：站点的**解释性图表**使用了 0/10/25/40/55/70/85/95/99 这组边界，且其**结构**（Iron 最宽 10 个百分点、Champion 仅 4 个百分点、Symmetric 恰好 1 个百分点、Diamond 与 Champion 内部按 3/3/3 与 2/1/1 的非均匀方式细分）与官方"越高越窄、顶端极窄"的叙事一致。
- **不能确认**：App 内逐动作的真实阈值就是这组数字。官方明确说真实分布**逐动作**测量，而这张图只有一套全局数字——这本身即证明它是示意图而非生产配置。
- **有意义的推论（Inferred）**：官方既然把"越高越窄"作为公开解释框架，真实阈值很可能也具备**非均匀、顶端收窄**的形态（Champion 区间远小于 Iron 区间），而非每档等宽 4 个百分点。这一点对第 11、12 章的产品设计建议有直接影响：**照抄"每档等宽"会得到一个与官方叙事不符的等级曲线**。
- **Symmetric 的唯一硬约束**：无论示意图如何，`pMin: 99` 与官方"top 1%"、`apex: true` 三者互相印证，这是本报告中**唯一可视为确定的百分位边界**（Verified）。

#### 4.1.3c 等级架构的"三层解释材料"辨析

把官方材料按"确定性"排序，可以看清哪些是产品规则、哪些只是教学材料：

| 材料 | 载体 | 性质 | 可否作为产品规则 |
|---|---|---|---|
| 9 等级 / 25 档 / Symmetric=Top 1% | Ranks 页正文、Press 页、llms-full.txt | 官方事实 | **可以**（Verified） |
| Ruby II = Percentile 60–65 示例 | Ranks 页交互演示 | 教学示例 | 不可以（页面自标示意） |
| 9 等级 / 25 档完整百分位数组 | 前端 `ie` / `Oe` 数组 | 图表渲染数据 | 不可以（页面自标"Illustrative chart"） |
| 真实逐动作 cutoff | 未公开 | 生产配置 | 无法获得（Unknown） |

> 方法论提示：这份辨析解释了为什么"从官网抄一套百分位表"是危险的——官网上**存在**两套看起来很像真实阈值的数字，但两者都被官方声明为示意。真正可复用的只有**结构原则**（层数、命名、顶端占比、越高越窄），不是具体数字。


#### 4.1.4 每个级别的晋升条件是什么？

官方给出的晋升逻辑（Verified）：

1. 每个**动作**有一个"力量分数（strength score）"，它不是举起的重量本身，而是"这个重量对你的身体意味着什么"——先按体重做调整。
2. 这个分数被放到**同动作、同性别**的社区分布中，得到一个**百分位**。
3. 百分位落在某个等级的区间内，就获得该等级；区间边界由官方根据社区数据设定，并会**手动重校准**。
4. 训练结束后，用户会看到"哪些动作的等级上升了"（"When you finish a workout, you see which ones went up."）。

官方 FAQ 还说明了两条与晋升相关的规则（Verified）：

- **第一次训练就可能获得等级**："You can have a rank from your first session if your profile is complete and the exercise has enough data."
- **重量与次数可以互相换算**："The score understands the trade-off between weight and reps: moving more load for fewer reps can score the same or better."

#### 4.1.5 用户从什么级别开始？新用户如何获得第一个等级？

这是两个需要区分的问题：

- **等级内部的起点是 I**（Verified）："You start at I and climb to III."
- **新用户的第一个等级并非固定为 Iron I**：官方明确说"你从你所在的位置开始：你的肩膀可能是 Silver，而小腿还是 Iron"（"You start where you are: your shoulders can be Silver while your calves are still Iron."，Verified）。结合"第一次训练就可能有等级"的说明，可推断：**新用户完成第一次包含某动作的训练后，系统按该次表现计算分数与百分位，直接给出该动作的初始等级；初始等级可能高于 Iron I，且不同动作可以不同**（Inferred）。
- 初始等级的前提条件（Verified）：个人资料完整（"if your profile is complete"）且该动作在其队列中有足够数据（"the exercise has enough data"）。

#### 4.1.6 是否存在降级？降级后如何重新升级？

**存在降级**（Verified，Ranks 页 FAQ）：

> "Your rank can drop if your new sessions lower your sustained performance or if Symmetry recalibrates rank thresholds. It doesn't drop because you take time off training."

即降级只有两个原因：

1. **新的训练拉低了"持续表现（sustained performance）"**——不是一次坏训练，而是持续水平下降；
2. **Symmetry 重新校准了等级阈值**——官方承认这可能导致"你的成绩进步了，但新阈值把你放到更低等级"（"Even if your performance has improved, a new threshold can place you in a lower rank. Your improvement is still recorded in your history."）。

**停训本身不会降级**（Verified）："if you take a break, time off training won't lower your rank." 这是官方称为"最受用户欢迎的改动"（"your most requested change"）。

**降级后如何重新升级**：官方未单独说明流程。基于"等级由持续表现分数映射到百分位"的机制，可推断：用户恢复训练并提升持续表现分数，重新越过该等级阈值即可升回（Inferred）。由于存在 85% 历史分数保护（见 4.4），降级通常不会因为单次失误发生，升回也需要持续表现而非一次爆发（Inferred）。

#### 4.1.7 最高级别有没有额外奖励或特殊身份？

- 官方对 Symmetric 的描述是："你是所在队列的前 1%，游戏变成守住它：社区从不停下进步"（"You're in the top 1% of your cohort, and the game becomes staying there: the community never stops improving."，Verified）。
- **没有发现任何额外奖励、特殊权益、专属内容或身份标识（除最高等级徽章本身与前 1% 的社区地位外）**（Verified：官网、Ranks 页、Support、About、Press、App Store / Google Play 描述均无相关表述）。
- 官方提到的未来规划：**世界排名（Top 500、Top 100）**，让 Symmetric 之间互相竞争，"目前尚未在 App 中上线"（Verified，Ranks 页 Vision 区块）。这属于未来功能，不是现状。
- 结论：**最高等级的特殊性主要是"徽章视觉 + 前 1% 地位 + 守成压力"**；额外奖励 = 无已知证据（Unknown / 倾向于"无"）。

#### 4.1.8 不同等级是否有独立图标、徽章、颜色和视觉效果？

**有**（Observed，App Store 截图 04 与官网 Ranks 页）：

- 每个等级有独立徽章，颜色与造型不同：Iron 银灰三角、Bronze 铜色盾、Silver 银色菱形、Gold 金色五边形、Ruby 红色六边形、Emerald 绿色六边形、Diamond 蓝色带冠、Champion 紫色带冠、Symmetric 金冠蓝球。
- 同一等级内的 I / II / III 通过徽章上的**罗马数字角标**区分（截图 03 中，@david 头像旁徽章显示 "II"，@mauro 显示 "III"）。
- 徽章在 Ranks 页、个人资料、Compare 页面、训练结束的 "Rank up" 卡片中均有出现（Observed）。
- 具体升级动画、音效、粒子效果等：**Unknown**（官方页面与截图未展示动态细节，本次未实机验证）。

**前端提取的完整配色（Observed）**：首页文案分块 `RankFloat-oO2G4p9y.js` 中定义了 9 个等级的渐变配色对象（`flat` / `top` / `bottom` 三色 + 渐变偏移 `offset`），这是站点渲染等级徽章与图表时的实际取值：

| 等级 | flat（纯色） | top（渐变高光） | bottom（渐变暗部） | offset |
|---|---|---|---|---|
| Iron | `#828C9B` | `#828C9B` | `#3D434C` | 0.178 |
| Bronze | `#D0702F` | `#D2793C` | `#6B3A19` | 0.135 |
| Silver | `#BFC9D8` | `#BFC9D8` | `#6B7789` | 0.279 |
| Gold | `#FFC02E` | `#FFC02E` | `#C28800` | 0.212 |
| Ruby | `#EE1737` | `#EE1737` | `#9A0017` | 0 |
| Emerald | `#18C46A` | `#18C46A` | `#0C6236` | 0 |
| Diamond | `#35A6E8` | `#41B0F1` | `#0C6AA2` | 0.1875 |
| Champion | `#9B1FE8` | `#9B1FE8` | `#651099` | 0.149 |
| Symmetric | `#3074F8` | `#3074F8` | `#0649C9` | 0 |

> 注意：Ranks 页图表数组（4.1.3b 的 `ie`）使用**另一套**色值（如 Iron `#7C838D`），与徽章配色略有差异。这说明站点内部对"图表色"与"徽章色"是分开维护的（Observed）。若要做视觉对标，应以徽章配色表为准。

**徽章资源命名规则（Observed）**：Ranks 页代码拼接徽章图片路径为 `/images/ranks/badges/{family}{suffix}.webp`，其中 `family` 为 9 个等级的小写英文名，`suffix` 在 `I / II / III` 时分别为 `-1 / -2 / -3`，Symmetric 无后缀（即 `symmetric.webp`）。据此可推出站点实际加载的徽章资源清单共 **8 × 3 + 1 = 25 个文件**，与 25 档位完全对应——这是"25 档"结构的**独立技术验证**（此前只有文字描述支持）。

#### 4.1.9 用户如何查看自己距离下一个等级还有多远？

- **官方 Ranks 页**提供了一个可交互的 "Rank progression" 演示（从 Iron I 到 Symmetric 的徽章路径），用于解释等级体系（Observed）。
- **App 内**：官方明确说训练结束后会看到"哪些动作升级了"（Verified）；截图 04 展示了 "Rank up — Bench press — From Silver I to Gold III" 的升级卡片（Observed）。
- **是否存在"距离下一等级还差 X%"的进度条或百分比**：**Unknown**（官方页面、截图与描述均未提及；Ranks 页的交互是等级路径展示，不等于 App 内的个人进度条）。
- 可确认的是：用户可以在 Ranks 标签页查看每个动作、每块肌肉、每个肌群与全局等级（Observed，底部导航含 "Ranks" 标签；官网描述"点一块肌肉，你会看到它来自哪些动作"）。

#### 4.1.10 等级架构小结表（逐项回答 3.1 的 10 个问题）

| 问题 | 结论 | 证据 |
|---|---|---|
| 1. 一共有多少等级？ | 9 个等级（Iron–Symmetric），25 个档位 | Verified |
| 2. 每个等级有几个细分级别？ | 前 8 个各 3 个（I/II/III）；Symmetric 无细分 | Verified |
| 3. 每个级别的晋升条件？ | 动作分数（体重调整）→ 同动作同性别社区百分位 → 落入等级区间；区间阈值官方设定并可手动重校准 | Verified（机制）/ Unknown（具体阈值） |
| 4. 用户从什么级别开始？ | 等级内从 I 起步；新用户初始等级由首次表现决定，可能高于 Iron I 且各动作不同 | Verified（I 起步）/ Inferred（初始定级） |
| 5. 新用户如何获得第一个等级？ | 完成首次训练、资料完整、动作有足够社区数据即可获得 | Verified |
| 6. 是否存在降级？ | 是：持续表现下降或阈值重校准；停训不降级 | Verified |
| 7. 降级后如何重新升级？ | 官方未单列；推断为恢复训练、提升持续表现重新越过阈值 | Inferred |
| 8. 最高级别额外奖励/特殊身份？ | 无已知额外奖励；Symmetric = Top 1% + 最高徽章；世界排名为未上线规划 | Verified（无奖励证据）/ Unknown（未来） |
| 9. 独立图标/徽章/颜色/视觉效果？ | 有 9 套徽章，I/II/III 罗马数字角标 | Observed |
| 10. 如何查看距下一等级多远？ | Ranks 页有等级路径演示；App 内升级卡片可见；是否有百分比进度条未知 | Observed / Unknown |

---

### 4.2 等级计算机制

#### 4.2.1 等级依据绝对力量还是相对力量？

**相对力量**（Verified）。官方原文：

> "Underneath every rank there's a strength score. It isn't the weight you move: it's what that weight means for your body. Moving 100 kg at 60 kg of bodyweight is not the same as moving it at 100."（Ranks 页）

> "With allometric scaling, the same principle powerlifting uses to compare weight classes: your performance is weighted by your bodyweight so a light body and a heavy one compete as equals."（Ranks 页 FAQ "How is it adjusted?"）

即：**不是绝对重量，而是体重调整后的相对表现**。官方把这种调整明确称为 **allometric scaling（异速生长缩放）**，并类比力量举按体重分级的思路。

#### 4.2.2 是否按照性别分类比较？

**是**（Verified）。官方 FAQ：

> "The rules are the same: same ranks, same divisions, same way of scoring. What changes is who you're compared with: men's and women's cohorts are computed separately, exercise by exercise, and bodyweight goes into the score."

即：男女使用**相同的等级名称、相同的细分、相同的计分规则**，但**队列（cohort）分开计算**，逐动作独立统计。

#### 4.2.3 是否根据用户体重进行修正？

**是**（Verified）。体重是分数计算的一部分；官方 FAQ 明确：

> "Your bodyweight is part of the calculation, so updating it recalculates your score with the new value. That's what keeps the measure honest: your relative strength depends on your real body."

即：**修改体重会触发该用户分数的重新计算**，进而可能改变等级（这是官方承认的"正常现象"）。

#### 4.2.4 不同动作之间是否采用不同的计算方式？

**是**（Verified）。官方把动作分成四个"计分家族（families）"，每个家族有自己的计分逻辑（详见 4.2.5）。

此外，每个动作有**独立的社区队列与独立的等级阈值**（"the comparison happens per sex and per exercise"；"the real distribution is measured exercise by exercise from community data"）。这意味着"卧推 Gold"与"深蹲 Gold"不可直接比较——它们分别对应各自动作队列中的百分位。

#### 4.2.5 杠铃训练、自重训练、次数训练、静态训练如何处理？

官方 Ranks 页 "No barbell? Still scored" 区块（Verified）：

| 计分家族 | 官方举例 | 官方计分说明（原文） | 计分要素解读 |
|---|---|---|---|
| **External load（外部负重）** | Bench press · Squat · Barbell row | "What counts is the weight you move and the reps you do with it." | 重量 × 次数（外部负荷） |
| **Your own bodyweight（自重）** | Pull-ups · Dips · Muscle-ups | "Your body is the load: added weight counts up, machine assistance counts down." | 自身体重为负荷；**额外负重加分，器械辅助减分** |
| **High-rep bodyweight（高次自重）** | Push-ups · Sit-ups · Leg raises | "Here volume rules: what scores is how many reps you can do." | 以完成次数（容量）为核心 |
| **Time-based（计时/静态）** | Plank · Isometric holds | "What scores is how long you can hold it." | 保持时间 |

这张表回答了几个关键问题：

- **杠铃动作**：重量与次数共同计分；
- **自重动作**：体重本身是负荷，加负重（如负重引体）上调，器械辅助（如辅助引体）下调；
- **高次自重动作**（俯卧撑、卷腹、举腿）：以次数/容量为主；
- **静态动作**（平板支撑、等长保持）：以保持时长计分。

#### 4.2.6 一个动作的重量、次数、组数如何转化为成绩？

官方披露的原则（Verified）：

- "your normal sets, with their weight and reps, are enough"——**不需要测试 1RM**；
- "The score understands the trade-off between weight and reps: moving more load for fewer reps can score the same or better."——**重量与次数之间存在换算关系**；
- 不同动作家族按上述四类规则计分。

官方**未披露**的细节（Unknown）：

- 具体采用哪条"重量—次数"换算公式（例如 Epley、Brzycki 或自定义）；
- 组数如何进入动作分数（取最佳组？取平均？多组加权？）；
- 训练中的每一组是否都参与计算，还是只取动作的最佳表现；
- 热身组、失败组、递减组如何处理。

**可参考的官方文章线索**（Verified，但属于文章对"Strength Level 标准"的解释，不等于 Symmetry 内部公式）：在《How strong am I?》一文中，官方给出 1RM 估算公式 **"weight × (1 + 0.033 × reps)"**（文中称为 Baechle 公式），用于把一组重量 × 次数换算为估算 1RM。该文同时给出 Strength Level 的百分位参考：初学者强于 5%、新手 20%、中级 50%、高级 80%、精英 95%。这些数字是文章用于解释"力量标准"的参考，不应直接当作 Symmetry Ranks 的阈值。

#### 4.2.7 是否需要用户测试 1RM？

**不需要**（Verified）。Ranks 页原文："you never need to test your max: your normal sets, with their weight and reps, are enough." 用户只需要正常记录每组的重量与次数。

#### 4.2.8 是否通过正常训练数据自动计算？

**是**（Verified）。官方描述："Every set you log ranks the muscles it trains..."（首页）；"From every logged session, Symmetry works out..."（Press 页）；训练结束即可看到哪些动作等级上升（Ranks 页）。用户无需手动提交测试成绩。

#### 4.2.9 是否采用百分位排名？

**是**（Verified）。官方原文："Every rank is a slice of the community. Being Gold isn't about moving some specific weight: it's about where your performance sits compared to people of your sex on that exercise, with a score adjusted for your bodyweight."（Ranks 页）

即：等级 = 分数在社区分布中的**百分位区间**，而非固定重量门槛。

#### 4.2.10 是否根据用户群体的统计分布确定等级门槛？

**是**（Verified）。官方原文：

> "The real distribution is measured exercise by exercise from community data, removing odd entries and requiring a minimum sample before ranks are published."（Ranks 页）
>
> "Rank thresholds are recalibrated manually when needed, using real community data."（Ranks 页 "Yes, there's a lot more math" 区块）

即：门槛来自真实社区数据，逐动作统计；会剔除异常条目（outlier filtering）、要求最小样本量（minimum sample size）；阈值在需要时由官方**手动重校准**。

#### 4.2.11 官方确认的机制要素清单

| 机制 | 官方是否提及 | 官方表述 / 说明 | 证据状态 |
|---|---|---|---|
| Allometric Scaling（异速生长缩放） | 是 | "With allometric scaling, the same principle powerlifting uses to compare weight classes" | Verified |
| Relative Strength（相对力量） | 是 | "It isn't the weight you move: it's what that weight means for your body." | Verified |
| Percentile Ranking（百分位排名） | 是 | "Every rank is a slice of the community." | Verified |
| Outlier Filtering（异常数据过滤） | 是 | "removing odd entries"；"outlier filters" | Verified（存在）/ Unknown（规则） |
| Minimum Sample Size（最小样本量） | 是 | "requiring a minimum sample before ranks are published"；"We'd rather give you no rank than an invented one." | Verified（存在）/ Unknown（阈值） |
| Historical Score Protection（历史成绩保护） | 是 | "Your score for each exercise also stays at or above 85% of your highest historical score." | Verified（85% 数值）/ Unknown（边界） |
| Performance Smoothing（成绩平滑） | 是 | "recent sessions count more than a single spike"；"averages that reward consistency and safeguards"；"sustained performance" | Verified（存在）/ Unknown（公式） |
| Per-muscle Aggregation（按肌肉聚合） | 是 | "giving more weight to the exercises with more sets" | Verified（组数加权）/ Unknown（公式） |
| Manual Threshold Recalibration（手动阈值重校准） | 是 | "Rank thresholds are recalibrated manually when needed, using real community data." | Verified |

#### 4.2.12 概念模型：等级计算的五段式流水线（示意，非官方）

```mermaid
flowchart TB
    A["训练记录<br/>动作 · 重量 · 次数 · 组数 · 辅助/负重 · 时长"] --> B["① 动作表现提取<br/>按计分家族：外部负重 / 自重 / 高次自重 / 计时<br/>（取最佳组或加权，官方未公开）"]
    B --> C["② 体重调整分数<br/>allometric scaling：相对力量<br/>（公式未公开）"]
    C --> D["③ 一致性平滑<br/>近期训练权重更高<br/>抑制单次爆发（公式未公开）"]
    D --> E["④ 85% 历史分数保护<br/>score ≥ 0.85 × 历史最高分<br/>（保护分数，不直接保护徽章）"]
    E --> F["⑤ 社区队列百分位<br/>同动作 × 同性别 cohort<br/>剔除异常 + 最小样本"]
    F --> G["动作等级<br/>（阈值映射，官方未公开）"]
    G --> H["肌肉等级<br/>（按训练组数加权聚合）"]
    H --> I["肌群等级<br/>（6 大区域）"]
    I --> J["Global Rank<br/>（≥10 个有等级的动作解锁）"]
```

> 说明：以上流水线的**存在性**均有官方依据（第 4.2.11 节），但各步骤的**数学实现**（权重、窗口、公式、阈值）均未公开。第 ④ 步的 85% 保护与第 ③ 步的平滑在官方页面中是分开叙述的，二者的先后顺序与交互方式属于**推断**。

#### 4.2.13 示意公式（明确标注：不是 Symmetry 的真实公式）

为了帮助理解"相对力量 + 百分位"的设计思想，本研究给出一个**示意性**公式框架（Inferred / 示意）：

**（1）体重调整分数（示意）**

$$S_{raw} = \frac{W \times \left(1 + \frac{r}{30}\right)}{BW^{\alpha}}$$

- $W$：重量（kg）；$r$：次数；$BW$：体重（kg）；$\alpha$：异速生长指数（示意取 0.67，取自生物力学中常见的表面积—体重缩放指数，**不是官方数值**）。
- $W \times (1 + r/30)$ 是 Epley 风格的 1RM 估算（示意），用于表达"重量与次数可互换"。

**计算示例（示意）**：两位训练者同样做卧推：

| | 训练者 A | 训练者 B |
|---|---|---|
| 体重 BW | 62 kg | 98 kg |
| 重量 W × 次数 r | 80 kg × 6 | 110 kg × 5 |
| 估算 1RM（示意） | 80 × (1 + 6/30) = 96.0 kg | 110 × (1 + 5/30) = 128.3 kg |
| 相对分数（α = 0.67，示意） | 96.0 / 62^0.67 ≈ 96.0 / 15.88 ≈ **6.05** | 128.3 / 98^0.67 ≈ 128.3 / 21.51 ≈ **5.97** |

> 解读：B 举起的绝对重量更高（110 kg > 80 kg），但体重调整后两人的分数接近，A 甚至略高——这正是官方"same cohort, different bodies"想表达的思想。官方 Ranks 页给出的**概念演示**数字是 A = 16.77、B = 14.03（明确标注 "Conceptual demo: this index does not use Symmetry's formula or reproduce real ranks"），其方向与本示意一致，但数值不可比。

**（2）持续表现平滑（示意）**

$$S_{sustained}(t) = \lambda \cdot S_{sustained}(t-1) + (1-\lambda)\cdot S_{session}(t)$$

示意取 $\lambda = 0.7$（即新一次训练只占 30% 权重）。

**计算示例（示意）**：某动作历史最高分 100，当前持续分 90，本次训练得分 60：

1. 85% 保护：$S_{protected} = \max(60,\ 0.85 \times 100) = \max(60, 85) = 85$；
2. 平滑：$S_{sustained} = 0.7 \times 90 + 0.3 \times 85 = 63 + 25.5 = 88.5$；
3. 若本次得分 100（超常发挥）：$S_{sustained} = 0.7 \times 90 + 0.3 \times 100 = 93$，仅上升 3 分，不会因一次爆发跳级。

**（3）百分位到等级（示意）**

$$P = \frac{\#\{x \in cohort : x < S_{sustained}\}}{|cohort|} \times 100\%$$

然后按官方阈值表映射到等级（阈值表未公开；仅 Symmetric = Top 1% 为官方确认）。**注意：上式的百分位定义（小于该分数的比例）为示意，官方未说明其百分位计算细节。**

#### 4.2.14 概念伪代码（示意，非 Symmetry 真实算法）

```python
# 概念伪代码：仅用于表达设计逻辑，不是 Symmetry 的真实实现
def update_exercise_rank(user, exercise, session):
    # ① 动作表现提取（按动作家族）
    perf = extract_performance(session, exercise)   # 重量×次数 / 自重±辅助 / 次数 / 时长

    # ② 体重调整分数（allometric scaling）
    raw = bodyweight_adjusted_score(perf, user.bodyweight, exercise.family)

    # ③ 历史最高分与 85% 保护（保护的是分数，不是徽章）
    hist_max = user.exercise_history[exercise].max_score
    protected = max(raw, 0.85 * hist_max)

    # ④ 一致性平滑：近期训练权重更高，抑制单次爆发
    sustained = smooth(user.exercise_history[exercise].sustained_score, protected)

    # ⑤ 同动作 × 同性别的社区队列百分位
    pct = percentile_rank(sustained, cohort(exercise, user.sex))

    # ⑥ 阈值映射（官方未公开；Symmetric = Top 1%）
    new_rank = map_percentile_to_rank(pct)

    # ⑦ 记录历史（历史最高分只增不减；停训不触发重算降级）
    user.exercise_history[exercise].update(score=protected, sustained=sustained,
                                           max_score=max(hist_max, protected))
    return new_rank
```

> 再次强调：上述伪代码与公式是**研究示意**，用于说明"体重调整 → 平滑 → 保护 → 百分位 → 等级"的设计链路；官方明确表示不公开真实配方，任何将其当作 Symmetry 真实算法的引用都是错误的。

#### 4.2.15 前端演示代码的实现观察（Observed，非生产算法）

本节是第二轮 REA 分析的核心新增内容：从 Ranks 页分块中提取到官网**实际运行的**演示代码。价值不在于"破解了公式"，而在于三点——(a) 证实官方确实实现了它所说的机制；(b) 揭示了官方选择用哪种方式向用户解释机制；(c) 提供了可对标的参数数量级。

**（1）成绩平滑：EWMA，α = 0.3（前端演示实现）**

```js
const se = .3;
function He(a){ const s=[]; return a.forEach((t,i)=>{ s.push(i===0 ? t : se*t + (1-se)*s[i-1]) }), s }
```

即 $S_t = 0.3 \cdot x_t + 0.7 \cdot S_{t-1}$：**本次成绩占 30%，历史持续分占 70%**。

要点：
- 这与官方文案 "recent sessions count more than a single spike"（近期训练权重更高、抑制单次爆发）方向一致（Verified 表述 + Observed 实现对得上）。
- **但不能反推生产参数**。页面在图下方明确写着 `"Conceptual example: the curve shows the smoothing idea, not the real formula."`（Verified）。α = 0.3 只属于演示曲线。
- 值得注意的是 α = 0.3 与本研究在第 4.2.13 节独立给出的"示意取 λ = 0.7"（等价于 α = 0.3）**数值巧合**。这提高了"生产环境也采用 0.2–0.4 量级 α"的**可能性**（Inferred，弱证据），但不构成证明。

**（2）三条对比情景曲线（Observed，仅用于教学）**

```js
const C = {
  steady:  [50,52,54,55,58,60,61,64,66,68,70,73],
  spike:   [60,61,60,62,61,95,62,63,62,63,64,63],
  badDay:  [70,71,72,70,73,42,72,73,74,73,75,74]
}
```

这三组数据是官方用来向用户解释"为什么单次爆发不该跳级、为什么单次失误不该降级"的教学素材。把 α = 0.3 代入后逐次复算（本研究计算，12 次训练）：

| 情景 | 第 6 次原始分 | 第 5 次平滑分 | 第 6 次平滑分 | 单次冲击的实际效果 |
|---|---|---|---|---|
| steady（稳定进步） | 60 | 54.24 | **55.97** | 每次 +1~2，稳定爬升 |
| spike（单次爆发） | 95 | 60.82 | **71.08** | 单次 +95 只把持续分从 60.8 推到 71.1（放大率约 22%，而非 95） |
| badDay（单次失误） | 42 | 71.30 | **62.51** | 单次 −29 造成持续分 −8.8，**一次坏训练不足以摧毁等级** |

把三条曲线跑到第 12 次，出现了官方页面图里最值得注意的现象（本研究复算）：

| 次序 | steady | spike | badDay | 领先者 |
|---|---|---|---|---|
| 第 5 次 | 54.24 | 60.82 | 71.30 | badDay |
| 第 6 次 | 55.97 | **71.08** | 62.51 | spike（峰值） |
| 第 9 次 | 61.40 | 65.32 | 69.55 | spike |
| 第 10 次 | 63.38 | 64.63 | 70.59 | spike（差距缩至 1.2） |
| **第 11 次** | **65.37** | 64.44 | 71.91 | **steady 反超 spike** |
| 第 12 次 | **67.66** | 64.01 | 72.54 | steady 领先 3.7 |

> 这是平滑机制**最有说服力的教学结果**：spike 序列在第 1–5 次本来起点更高（60 vs 50），第 6 次靠一次 95 分冲到峰值 71.08，但随后衰减；steady 序列虽然起点低 10 分，却在第 11 次完成反超、第 12 次领先 3.7 分。**"持续稳定"在约 10 次训练后击败"高起点 + 一次爆发"**。
>
> 同时要注意 badDay 序列：它的起点（70）远高于另两条，一次 42 分的失误只把它从 71.3 拉到 62.5，到第 12 次已恢复到 72.54，仍是三者最高。这说明**平滑对"高水平 + 偶发失误"极宽容**——而这正是 85% 保护之外的第二层保险。

> 这张复算表解释了 Symmetry 平滑设计的**教学意图**：让用户直观看到"spike 不如 steady"。这也是官方敢于公开演示代码的原因——它要传达的是理念，不是配方。

**（3）对比器公式（页面明确声明为概念演示）**

```js
function X({bodyweight:a, lifted:s, reps:t}){ const i=s/a, r=1+Math.min(t,15)/20; return i*r*10 }
```

即 $\text{index} = \dfrac{\text{lifted}}{\text{bodyweight}} \times \left(1 + \dfrac{\min(\text{reps},15)}{20}\right) \times 10$。

结构解读（这是本节最有价值的部分）：
- **线性体重比** `lifted / bodyweight`，**不是**幂函数。这与官方宣称的 `allometric scaling`（异速生长缩放，通常为 $BW^{\alpha}$ 形式）在数学形式上**不同**——再次证明演示公式不是生产公式。
- **次数修正上限为 15 次**：`Math.min(reps, 15)` 意味着超过 15 次的组不再获得额外加成。这是一个**明确的设计信号**（Observed）：官方认为超过 15 次后，"再做更多次数"对力量表达的边际信息量趋近于零。这一点对第 12 章设计自有产品的高次动作计分规则有直接参考价值。
- **次数修正幅度**：15 次最多带来 `1 + 15/20 = 1.75` 倍，即次数最多把分数放大约 75%。这是一个相当大的权重，说明官方把"次数"视为与"重量"同量级的表达维度。
- 页面免责声明原文：`"Conceptual demo: this index does not use Symmetry's formula or reproduce real ranks."`（Verified）

用该演示公式复算官方"Same cohort, different bodies"例子（A：96 kg 体重卧推 100 kg；B：58 kg 体重卧推 62 kg），可验证其方向性（本研究计算）：

| 假设次数 | A 的演示指数 | B 的演示指数 | B 是否高于 A |
|---|---|---|---|
| 5 次 | (100/96) × 1.25 × 10 = **13.02** | (62/58) × 1.25 × 10 = **13.36** | 是（+0.34） |
| 8 次 | (100/96) × 1.40 × 10 = **14.58** | (62/58) × 1.40 × 10 = **14.97** | 是（+0.38） |
| 10 次 | (100/96) × 1.50 × 10 = **15.63** | (62/58) × 1.50 × 10 = **16.03** | 是（+0.40） |

**关键发现**：无论取几次，B 的演示指数始终略高于 A——**体重较轻者以更低的绝对重量取得更高的调整后分数**，这正是官方想传达的 "same cohort, different bodies"。

但官方页面自身展示的数字是 **A = 16.77、B = 14.03**（A 明显高于 B），与上式复算方向**相反**。反解可知页面示例需满足 `1 + min(reps,15)/20 = 1.61`（即 reps ≈ 12.2 次）才得 A = 16.77，而 B = 14.03 需 `= 1.31`（即 reps ≈ 6.2 次）。结论：**官方示例给了 A、B 不同的次数**，而页面并未并排显示这两个次数。因此：

- 不能把 A = 16.77 / B = 14.03 当作"同次数下体重轻者反而更低"的证据（方向恰好相反，容易误读）；
- 该示例真正想说的是"两人可以属于同一队列（同性别、同动作），差异由分数吸收"，**而不是"体重大者占优"**；
- 引用官方这组数字时必须同时说明"两人次数不同"，否则会得出错误结论。这是本次分析中发现的一个**官方示例自身的表述瑕疵**（Observed + Inferred）。

> 上表的复算值仅用于验证公式方向性，不可用于反推官方等级或阈值。

**（4）百分位→钟形曲线的数学实现（Observed）**

```js
function Ee(a){ /* Acklam 逆正态分布近似：返回 z = Φ⁻¹(p) */ }
function Ce(a){ /* 正态 CDF 近似 */ }
U(a) = te( Ee( min(.999, max(.001, a/100)) ) )
```

官方在前端实现了 **Acklam 逆正态分布近似算法**（业界标准实现，精度约 1.15e-9），用于把百分位 $p$ 转成标准正态分位数 $z$，再映射到钟形曲线的横坐标。这说明：
- 官方**用正态分布作为等级区间的视觉解释模型**（把百分位铺在钟形曲线上，Iron 在左尾、Symmetric 在右尾）；
- 但这是**可视化层**的选择。官方从未表示真实社区分布是正态的——恰恰相反，官方强调"逐动作实测、剔除异常、要求最小样本"，暗示真实分布需要经验测量而非假设正态（Verified 表述 + Inferred 推论）。
- 对设计者的启示：**可以用正态曲线向用户解释百分位，但不要用正态假设去生成等级阈值**，否则冷门动作与偏态动作会被系统性误判。

**（5）85% 保护的 UI 实现（Observed）**

组件 `Ue({floor})` 渲染一条从 0 到 100 的横条，并在 **85%** 位置标记"Protected minimum"，顶端标记"Highest score"。配套文案（Verified 原文）：

> "After a promotion, you have protection against a bad session. Your score for each exercise also stays at or above 85% of your highest historical score."
>
> "**This protection applies to your score, not to a specific badge.**"

第二句是极易被误读的关键点：保护的是**分数**（score floor），不是**徽章**（rank floor）。因此理论上存在"分数被保护在 85%，但因为阈值被重校准，徽章仍然下降"的情形——这与官方"阈值重校准可致降级"的说法在逻辑上自洽（Verified 表述 + Inferred 推论）。

**（6）演示数据的固定值（Observed，非真实用户）**

首页演示用的 `streak.count = 24`、`gained = 544`、feed 中 `respects: 1872 / 964 / 512`、`volume: 12430 / 18920 / 9870` 等，全部是硬编码的展示数据。**不得作为用户行为统计引用**。本报告第 1.3 节的规模数据全部来自官方公开口径，与此无关。

**（7）本节结论汇总表**

| 观察项 | 内容 | 证据状态 | 可否用于推断生产算法 |
|---|---|---|---|
| 平滑 | EWMA，α = 0.3 | Observed（演示） | 仅可作量级参考 |
| 平滑的意图 | spike 不如 steady，badDay 不至于毁等级 | Observed + 本研究复算 | 可确认**设计意图** |
| 对比器 | 线性体重比 × (1 + min(reps,15)/20) × 10 | Observed（演示，官方声明非真实） | 不可；但"15 次上限"思路可参考 |
| 百分位映射 | Acklam probit + 正态 CDF | Observed | 仅说明**可视化模型** |
| 85% 保护 | 保护 score，不保护 badge | Verified（原文）+ Observed（UI） | **可以**（官方明示） |
| 演示数值 | 24 天 streak、544 respects 等 | Observed（硬编码） | 不可 |

> **反模式警告**：本次分析在公开网络上已能看到第三方文章把 Symmetry 的演示公式当作"官方算法"转述。本报告明确记录：官方页面**同时**给出了公式与"这不是真实公式"的声明，任何只引前者不引后者的转述都是失实的。

---

### 4.3 四层等级体系

官方 Ranks 页原文（Verified）："Your progress is measured in four layers, each one built on top of the previous: exercise, muscle, muscle group, and global."

#### 4.3.1 四层结构图

```mermaid
flowchart BT
    subgraph L1["第 1 层：Exercise Rank（动作等级）"]
        E1["Bench Press<br/>Gold II"]
        E2["Pull-up<br/>Silver III"]
        E3["Back Squat<br/>Ruby I"]
        E4["Romanian Deadlift<br/>Emerald II"]
        E5["Hanging Leg Raise<br/>Diamond III"]
        E6["Dead Bug<br/>Diamond III"]
    end
    subgraph L2["第 2 层：Muscle Rank（肌肉等级）"]
        M1["Chest"]
        M2["Back"]
        M3["Quads / Glutes"]
        M4["Hamstrings"]
        M5["Abs<br/>Diamond III"]
    end
    subgraph L3["第 3 层：Muscle Group Rank（肌群等级，6 大区域）"]
        G1["Arms"]
        G2["Legs"]
        G3["Chest"]
        G4["Back"]
        G5["Shoulders"]
        G6["Core"]
    end
    L4["第 4 层：Global Rank<br/>（全身综合，≥10 个有等级的动作解锁）"]

    E1 --> M1
    E2 --> M2
    E3 --> M3
    E4 --> M4
    E5 --> M5
    E6 --> M5
    M1 --> G3
    M2 --> G4
    M3 --> G2
    M4 --> G2
    M5 --> G6
    G1 --> L4
    G2 --> L4
    G3 --> L4
    G4 --> L4
    G5 --> L4
    G6 --> L4
```

> 说明：图中的动作—肌肉对应关系为示意（例如卧推主要对应胸，同时会涉及三头与肩前束；官方未公开每动作的肌肉参与权重表）。官方截图中给出的真实示例是：**Abs = Diamond III**，其来源动作 **Hanging leg raise = Diamond III**、**Dead bug = Diamond III**（Observed，Ranks 页与截图）。

#### 4.3.2 官方披露的四层定义（逐条）

| 层级 | 官方定义（原文要点） | 证据状态 |
|---|---|---|
| **Exercise Rank** | "The foundation. Every exercise with enough data in its cohort gets its own rank, built from your actual performance on that movement. When you finish a workout, you see which ones went up." | Verified |
| **Muscle Rank** | "The ranks of the exercises that train a muscle combine into that muscle's rank, giving more weight to the exercises with more sets. In the app, tap a muscle and you'll see which exercises it comes from." | Verified |
| **Muscle Group Rank** | "Muscles are grouped into zones: arms, legs, chest, back, shoulders, and core. Each zone has its rank, so at a glance you know what's ahead and what you've been neglecting." | Verified |
| **Global Rank** | "One rank that sums up your whole physique. It doesn't come from your favorite exercise, it comes from the full picture: a complete physique weighs more than one strong point. It unlocks with at least 10 ranked exercises." | Verified |

#### 4.3.3 逐个回答 3.3 的问题

**（1）单个动作的等级如何影响肌肉等级？**

官方明确：训练同一肌肉的多个动作的等级会"合并"成该肌肉的等级，且**训练组数更多的动作权重更高**（"giving more weight to the exercises with more sets"，Verified）。例如：若用户本周做了 12 组卧推（Gold II）和 3 组上斜哑铃卧推（Silver I），卧推对胸肌等级的权重更高（Inferred，基于"组数更多权重更高"的规则）。具体权重函数（线性？平方根？指数？）未公开（Unknown）。

**（2）一个肌肉参与多个动作时，如何汇总？**

按各动作的等级（或底层分数）加权汇总，权重与训练组数正相关（Verified 原则 / Unknown 公式）。App 内可点击肌肉查看来源动作（Verified）。

**（3）不同动作的训练组数是否有不同权重？**

**有**（Verified）："giving more weight to the exercises with more sets"。注意这里说的是"该动作的训练组数"，而不是"该组是否有效"；是否存在"有效组"过滤未披露（Unknown）。

**（4）肌肉等级如何汇总成肌群等级？**

官方只说明肌肉被分为 6 个区域（arms、legs、chest、back、shoulders、core），每个区域有一个等级（Verified）；**具体汇总方式未公开**（Unknown）。合理推断：对区域内各肌肉的等级/分数做加权平均（可能考虑肌肉体积或训练占比），但官方没有说明（Inferred）。

**（5）全身等级如何计算？**

官方只说"来自全貌（full picture），完整的身材比单一强项更重要"，且需要至少 10 个有等级的动作解锁（Verified）；**具体公式未公开**（Unknown）。合理推断：对 6 个肌群或全部肌肉的等级/分数做加权聚合，且对未训练/低等级区域给予负向或零贡献，使"只练一个部位"无法获得高全局等级（Inferred）。

**（6）Global Rank 为什么需要至少 10 个拥有等级的动作才能解锁？**

官方解释是"它不来自你最喜欢的动作，而来自全貌：完整的身材比单一强项更重要"（Verified）。从产品设计角度分析（Inferred）：

- **覆盖度门槛**：10 个有等级的动作通常意味着用户至少覆盖了多个肌群，避免"只练卧推 + 硬拉"就能代表全身；
- **统计稳健性**：单一动作的百分位波动大，多动作聚合后才能稳定反映全身水平；
- **反刷分**：若只练 1–2 个动作就能获得 Global Rank，用户会集中刷最容易升等级的动作，全局等级就失去"全貌"意义；
- **引导多样性**：解锁条件本身在引导用户"训练多样化"（官方 FAQ 原话："Train with variety and the global one shows up on its own."）。

**（7）如何防止用户只练胸肌、只练卧推就取得非常高的全局等级？**

可确认的机制（Verified）：

1. **10 个有等级动作的解锁门槛**；
2. **Global 来自"全貌"而非"最喜欢的动作"**——官方明确"a complete physique weighs more than one strong point"；
3. **肌肉/肌群/全局三层聚合**，未训练区域不会贡献高分。

可推断的机制（Inferred）：肌群权重均衡（不会让胸肌一个区域的等级线性主导全局）、未覆盖区域按低分或零分计入、肌肉等级按组数加权但全局按肌群结构聚合。**具体防偏科公式未公开**（Unknown）。

**（8）示例**

- **示例 A（官方，Observed）**：Abs = Diamond III，来源动作 Hanging leg raise = Diamond III、Dead bug = Diamond III。
- **示例 B（示意，Inferred）**：用户只练卧推（每周 15 组，Gold II）和上斜卧推（每周 6 组，Silver I）→ 胸肌等级主要由卧推决定（组数权重高）；三角肌前束、肱三头肌因参与卧推获得部分等级；但肩、手臂、背、腿、核心等级低或缺失 → Global Rank 因有等级动作不足 10 个而**未解锁**。这解释了"只练卧推无法获得全局等级"。
- **示例 C（示意，Inferred）**：用户有 12 个有等级动作，覆盖 6 大肌群，其中腿/背较强（Emerald）、胸/肩中等（Gold）、手臂/核心偏弱（Silver）→ Global Rank 解锁，但由于弱项拉低加权结果，全局等级低于其最强肌群（例如 Diamond II，对应"top 9%"，官方截图示例）。这体现"完整身材 > 单一强项"。

#### 4.3.4 数据流图（训练数据 → 四层等级）

```mermaid
flowchart LR
    T["训练记录<br/>（动作、组、重量、次数、时长）"] --> ER["动作等级<br/>（每个动作独立队列百分位）"]
    ER -->|"按训练组数加权"| MR["肌肉等级"]
    MR -->|"6 大区域聚合<br/>（公式未公开）"| MGR["肌群等级<br/>Arms / Legs / Chest / Back / Shoulders / Core"]
    MGR -->|"全貌加权<br/>≥10 个有等级动作解锁"| GR["Global Rank"]
    ER -->|"解锁条件：≥10 个有等级动作"| GR
```

#### 4.3.5 四层体系的设计价值（分析）

- **诊断价值**：用户不仅知道"我整体什么水平"，还知道"我哪块肌肉拖后腿"（官方："so at a glance you know what's ahead and what you've been neglecting"）。
- **反馈粒度**：每次训练后动作等级的变化是即时反馈；肌肉/肌群/全局是较慢的聚合反馈，形成"短—中—长"三层节奏（Inferred）。
- **公平性**：每个动作独立按性别、体重、动作队列比较，避免"深蹲重量大所以全局等级高"的单一尺度偏差（Verified 原则）。
- **反作弊**：动作级百分位无法通过"多记几组"直接提升（分数取决于重量×次数或时长），肌肉级虽按组数加权，但全局级又用覆盖度与全貌约束（Verified 原则 + Inferred 推论）。

---

### 4.4 等级更新及保护机制

#### 4.4.1 每次训练后是否立即重新计算？

**是**（Verified）。官方："When you finish a workout, you see which ones went up."（训练结束后会看到哪些动作等级上升）。训练记录保存后触发等级重算与展示（Inferred 的实现时序）。

#### 4.4.2 训练中的每一组是否参与计算？

**Unknown**。官方只说"你记录的每一组都会给所训练的肌肉排名"（"Every set you log ranks the muscles it trains"），但没有说明：

- 是每组都进入动作分数，还是只取该动作的最佳组；
- 多组之间如何加权（平均？最佳组？容量？）；
- 热身组是否排除。

可参考的间接证据（Observed，Google Play 用户评论）：一位 1 星用户抱怨"你必须在完成训练时勾选你的组，它才算数"（"you MUST check your sets in order for it to count when you finish your workout"）。这说明**组需要被确认完成才计入**，但这是用户观察，不是官方规则说明。

#### 4.4.3 偶然一次超常发挥是否可以大幅提高等级？

官方设计意图是**不能大幅提高**（Verified 原则）：

- "The new system aims to reflect your sustained performance: recent sessions count more than a single spike."（Ranks 页）
- "averages that reward consistency and safeguards"（Ranks 页）
- 官方提供三种情景的曲线演示：**Steady progress（稳定进步）**、**One heroic session（一次英雄式爆发）**、**One bad day（一次糟糕训练）**，用"每次训练得分"与"持续水平"两条线展示平滑效果（Observed，Ranks 页交互图）。页面明确标注："Conceptual example: the curve shows the smoothing idea, not the real formula."

因此：单次超常发挥会被平滑（权重有限），**不会让等级大幅跳升**（Inferred，基于官方"recent sessions count more than a single spike"与曲线演示）。具体平滑窗口与权重 Unknown。

#### 4.4.4 长期表现如何影响当前等级？

等级基于"持续表现（sustained performance）"——近期多次训练的综合水平，而非单次最佳（Verified 原则）。长期稳定训练会提高持续分；长期低迷会降低持续分，进而可能导致降级（Verified：FAQ "if your new sessions lower your sustained performance"）。具体"长期"是几次训练、多长时间窗口，官方未披露（Unknown）。

#### 4.4.5 成绩下降后是否会降级？

**会**（Verified）："Your rank can drop if your new sessions lower your sustained performance..."。但注意：

- 单次糟糕训练有"晋升后保护"与"85% 历史分数下限"双重缓冲（Verified 原则）；
- 只有持续表现下降才可能降级（Verified）；
- 阈值重校准也可能导致降级（Verified，见 4.4.7）。

#### 4.4.6 用户停止训练后等级是否下降？

**不会**（Verified）："if you take a break, time off training won't lower your rank." 官方称这是"最受用户欢迎的改动"。这意味着 Ranks 与 Streak 的激励逻辑是**解耦**的：停训会中断 Streak（见第 7 节），但不会让 Ranks 下降。

#### 4.4.7 历史最高成绩是否受到保护？

**是，85% 保护**（Verified，数值明确）：

> "After a promotion, you have protection against a bad session. Your score for each exercise also stays at or above 85% of your highest historical score."
>
> 官方图示：Protected minimum = 85，Highest score = 100。"Example with a highest score of 100. This protection applies to your score, not to a specific badge."

逐点解读：

1. **保护对象是"分数（score）"而不是"徽章（badge）"**——官方特别强调。即：一次糟糕训练不会让分数跌破历史最高分的 85%，但**不保证徽章绝对不掉**（因为徽章取决于分数在社区百分位中的位置，而阈值可能变化）。
2. **"晋升后保护（protection against a bad session）"** 是另一条独立表述，可能与"晋升后的缓冲期"有关；官方未说明保护时长或次数（Unknown）。
3. **85% 是"历史最高分"的下限**：若历史最高分 100，则任何新训练计入的分数至少为 85；若本次实际得分 70，按 85 计；若本次得分 90，按 90 计（示意）。
4. **保护是"分数下限"，不是"等级锁定"**：如果社区阈值上调（重校准）或持续表现长期走低，等级仍可能下降（Verified 的降级原因 + Inferred 的组合结果）。

**数字示例（示意）**：

| 情景 | 历史最高分 | 本次原始得分 | 85% 下限 | 计入分数 | 说明 |
|---|---|---|---|---|---|
| A | 100 | 70（糟糕训练） | 85 | 85 | 被保护，不跌破 85 |
| B | 100 | 90 | 85 | 90 | 高于下限，按实际计 |
| C | 100 | 100 | 85 | 100 | 持平 |
| D | 100 | 120（超常） | 85 | 120 | 新历史最高，下限随之上移（120 × 0.85 = 102） |

> 说明：D 中"下限随历史最高分上移"是基于"85% of your highest historical score"的推断（Inferred）；官方未说明历史最高分更新后保护下限是否立即上移。

#### 4.4.8 体重改变后，历史等级是否重新计算？

**是，分数会用新体重重算**（Verified，FAQ）：

> "Your bodyweight is part of the calculation, so updating it recalculates your score with the new value. That's what keeps the measure honest: your relative strength depends on your real body."

可能的结果（Inferred）：体重增加而力量不变 → 相对分数下降 → 可能降级；体重下降而力量保持 → 相对分数上升 → 可能升级。官方未说明是否会保留"旧体重下的历史最高分"或如何与 85% 保护交互（Unknown）。

#### 4.4.9 阈值重校准（"进步却降级"）

官方 FAQ 明确承认（Verified）：

- 等级可能因**阈值重校准**而下降；
- 即使成绩进步，新阈值也可能把你放到更低等级；
- 官方安慰："你的进步仍然记录在你的历史中（Your improvement is still recorded in your history）"；
- 重校准是**手动**的，依据真实社区数据（"Rank thresholds are recalibrated manually when needed, using real community data."）。

从产品设计角度：这是"相对排名体系"的必然代价——社区整体进步时，同样的绝对表现对应更低的百分位。官方选择透明承认，而不是隐藏。

#### 4.4.10 更新与保护机制小结表

| 问题 | 结论 | 证据 |
|---|---|---|
| 每次训练后立即重算？ | 是，训练结束展示等级变化 | Verified |
| 每一组是否参与？ | 未公开；用户反馈提示需勾选完成的组才计入 | Unknown / Observed（评论） |
| 单次超常发挥能否大幅升级？ | 设计上不能：持续表现平滑、单次权重有限 | Verified（原则）/ Inferred（效果） |
| 长期表现如何影响？ | 持续表现决定当前等级；持续下降可降级 | Verified |
| 成绩下降是否降级？ | 会（持续表现下降或阈值重校准） | Verified |
| 停训是否降级？ | 不会 | Verified |
| 历史最高成绩是否保护？ | 分数不低于历史最高分的 85%；保护分数不保护徽章 | Verified |
| 体重改变是否重算？ | 是，按新体重重算分数 | Verified |

---

### 4.5 用户体验

#### 4.5.1 等级在哪里展示？

根据官方截图、官网页面与 Ranks 页（Observed）：

| 位置 | 展示内容 | 证据 |
|---|---|---|
| **底部导航 "Ranks" 标签** | 等级总览页（动作/肌肉/肌群/全局等级） | 截图 01 底部导航含 "Ranks"；官网 Ranks 页展示 Ranks 界面 |
| **首页** | 顶部火焰 + Streak 数字（截图 02 显示火焰 "10"）；Smart Plan 卡片 | 截图 02 |
| **个人主页（Profile）** | 头像旁等级徽章、训练统计（Workouts / Followers / Following）、Body scan / Measurements 入口 | 截图 03、09 |
| **训练结束反馈** | "New ranks" 列表：训练后哪些动作升级（Bench press Gold II、Pull-up Silver III、Back squat Ruby I、Romanian deadlift Emerald II） | Ranks 页 "New ranks" 示例；截图 04 |
| **升级卡片** | "Rank up — Bench press — From Silver I to Gold III" + 新徽章大图 | 截图 04 |
| **Compare（好友对比）** | 双方肌肉热力图 + 徽章 + 皇冠（领先者） | 截图 03 |
| **年度回顾** | "Your 2026 on Symmetry"：训练小时、举重总量、等级，可分享 | 版本 8.1.0 更新说明（Verified） |

#### 4.5.2 用户何时看到升级动画？是否有特殊音效、动效和提示？

- **时机**：官方明确"训练结束后看到哪些动作等级上升"（Verified）；截图 04 展示升级卡片（Observed）。
- **动画/音效**：**Unknown**。官方页面与截图是静态的，未描述音效、粒子、震动等细节；本次未实机验证。可以确认的是升级以**独立卡片 + 新徽章**的形式呈现（Observed），并配合 "New ranks" 列表（Observed）。

#### 4.5.3 是否展示下一等级的进度？

- Ranks 页的 "Rank progression" 是**体系展示**（展示全部等级徽章与路径），不是个人进度条（Observed）。
- App 内是否有"距离下一等级还差多少"的进度条/百分比：**Unknown**。
- 可确认的替代反馈：训练后"哪些动作升级了"的列表（Verified）；每个动作的当前等级（Observed）。

#### 4.5.4 是否能够查看其他用户的等级？

**可以，通过 Compare 页面**（Observed，截图 03）：

- 页面标题 "Compare"，左右两位用户 "@david" 与 "@mauro"，中间 "VS"；
- 各自头像旁有等级徽章（II / III）；
- 右侧 @mauro 头像上方有皇冠（表示对比中领先）；
- 下方是两具人体肌肉热力图，按肌肉等级着色（绿、黄、红、蓝等）；
- 底部有 "Ranks / Muscles" 切换与 "Legs" 等肌群标签。

此外，社交动态流（Following / For you）展示好友的训练卡片（时长、组数、总容量、Respects 数等），个人主页显示 Followers / Following（Observed）。

#### 4.5.5 等级如何融入个人主页、排行榜和好友动态？

- **个人主页**：头像旁显示等级徽章（截图 03 的 @david、@mauro 均有徽章）；训练统计（Workouts、Followers、Following）；"Training 4 days a week"（截图 09）。
- **排行榜**：**没有全球排行榜**。官方明确"世界排名（Top 500、Top 100）目前不在 App 中"（Verified，Ranks 页 Vision）。Compare 是**一对一好友对比**，不是排行榜（Observed）。
- **好友动态**：首页 "Following / For you" 动态流；训练卡片显示时长、组数、总容量、Respects 数、评论数等（Observed，官网首页模拟 UI：1h 12min、22 sets、12,430kg、48 respects、1,872 等）；官方文案："Your sets, your PRs and your volume land on your friends' feed the moment you finish."（Verified）。

#### 4.5.6 为什么这种等级体系能够激励用户持续训练？

基于以上事实的分析（Inferred，标注为分析而非官方声明）：

1. **相对可比性**：等级不是"你举了多重"，而是"你在同类人群中的位置"。对轻体重者、女性、初学者而言，绝对重量可能永远追不上大体重男性，但相对百分位可以给出公平的进步感（Verified 原则 → 激励效果为推断）。
2. **多层反馈**：动作级（每次训练可见变化）→ 肌肉级（每周可见）→ 肌群级 → 全局级（长期），形成不同时间尺度的目标梯度（Observed 结构 → 心理效果为推断）。
3. **晋升的稀缺性与意义感**：9 个等级 + 25 档位 + Symmetric 仅前 1%，提供长期追求空间；同时"每档 I/II/III"让晋升更频繁、更有节奏（Verified 结构 → 心理效果为推断）。
4. **保护机制降低流失**：85% 分数下限、晋升后坏日子保护、停训不降级，直接缓解"一次失误/停训就掉级"的挫败（Verified 机制 → 效果为推断，官方称停训不降级是"最受用户欢迎的改动"）。
5. **社交可见性**：Compare、Respects、动态流让等级成为社交货币；好友的"respects"被官方定位为比励志语录更有效的推动力（官方文案，Verified 表述；效果为推断）。
6. **身份叙事**：年度回顾把一年的训练、重量与等级打包成可分享的身份故事（Verified 更新说明 → 长期身份认同为推断）。

---

## 5. XP / Rewards 积分及奖励体系分析

### 5.1 存在性验证（本章先回答"有没有"）

#### 5.1.1 结论

**没有找到任何证据表明 Symmetry 存在独立的 XP、Points、Coins、Rewards 或虚拟货币体系。** 在本次抓取的全部官方渠道中，均未出现经验值、积分、金币、兑换商店、装饰解锁或现金/实物奖励的规则或界面。**Ranks 不是 XP**：Ranks 是相对力量百分位等级，不由"训练次数/时长"累积，也没有"经验值"这一中间量。

#### 5.1.2 核查范围与结果

| 核查渠道 | 是否出现 XP / 积分 / 金币 / 商店 / 奖励 | 证据状态 |
|---|---|---|
| 官网首页（symmetry.club/en） | 无。首页核心叙事为 Smart Plan、Streak、Ranks、Social（Respects）、AI 教练 | Verified |
| 官方 Ranks 专题页 | 无。全文围绕力量分数、百分位、四层聚合、85% 保护、平滑 | Verified |
| 官方 Support / FAQ | 无。FAQ 只涉及产品、计划、渐进超负荷、记录、streak 与统计 | Verified |
| 官方 About / Press | 无。功能清单：个性化计划、渐进超负荷、记录、统计（力量/容量/streak/PR）、技术指导、四层等级 | Verified |
| 官方 llms.txt / llms-full.txt | 无。功能清单第 4–7 项为进度分析、渐进超负荷、Streak、Ranks | Verified |
| App Store 描述 | 无 XP/积分。出现 "share your workouts, achievements, and body transformations" 一句，其中 "achievements" 为泛称，无具体成就系统描述 | Verified（描述）/ Unknown（"achievements" 所指） |
| Google Play 描述 | 无 XP/积分。同样出现 "achievements" 泛称 | Verified |
| App Store 官方截图（10 张） | 无 XP/积分/商店界面。可见 Ranks 徽章、Streak 日历、Compare、训练记录、个人主页、Before/After | Observed |
| Google Play 用户评论（20 条） | 无一条提及 XP/积分/金币/商店；多条提及 rank/leveling/streak | Observed |

#### 5.1.3 两个必须澄清的"假阳性"

1. **App Store / Google Play 描述中的 "achievements"**：原文为 "Connect with other athletes through Symmetry's social network, share your workouts, achievements, and body transformations"。这里的 "achievements" 是社交分享语境下的泛称（可理解为"成绩/成就"），**不能证明存在独立的成就系统**（详见第 6 节）。
2. **Google Play 页面中的 "LEVEL UP — XP, ACHIEVEMENTS & STREAKS"**：该文本出现在 Google Play 页面的**推荐应用区块**，属于另一款应用 **Fitonomy** 的描述（同段出现 "Fitonomy learns your schedule and keeps you on track"）。**它不是 Symmetry 的功能**。本次核查已确认 `Fitonomy` 字样出现在同一页面数据中，特此标注，避免把竞品功能误记为 Symmetry。

#### 5.1.3b 前端代码全量扫描（本轮新增，技术层验证）

为避免"只看文案"的局限，本轮对站点主包 `index-BeziNrx_.js`（272,311 字节）与各懒加载分块做了关键词全量计数，并**逐条检查命中上下文**：

| 关键词 | 命中次数 | 命中上下文核查结论 |
|---|---|---|
| `achievement` | **0** | 无任何命中 |
| `logro`（西语"成就"） | **0** | 无任何命中 |
| `medal` / `medalla` | **0** | 无任何命中 |
| `coin` / `moneda` | **0** | 无任何命中 |
| `league` / `season` / `temporada` | **0** | 无任何命中（`liga` 的 2 次命中来自法律文本中的"obligación"等词内字母，非联赛） |
| `leaderboard` / `ranking` | **0** | 无任何命中（等级页用 `chart`/`ladder`，非排行榜） |
| `points` | **1** | 唯一命中为 `navigator.maxTouchPoints`（浏览器 API），**非积分** |
| `xp` | **48** | **全部为假阳性**：均为 React 内部标识符（`expirationTime`、`exports`、`jsx` 等）的子串。**无一处是经验值语义** |
| `badge` | **1** | 为 ARIA 描述中的 `rankBadge`（等级徽章），非成就徽章 |
| `streak` | 3（主包）+ 分块内多处 | 确认为 Streak 系统 |
| `racha` / `reto` / `pase` | 5 / 4 / 4 | 三条邀请落地页路由（见 8.8） |

**这项扫描的方法论价值**：它把"未发现 XP"从**文案层观察**升级为**代码层否证**。如果产品中存在 XP / 积分 / 货币 / 赛季 / 成就系统，其前端必然会出现对应的字段名、接口名或 UI 文案（哪怕只有一处）。在全量扫描下命中为 0（且 48 次 `xp` 全部可解释为 React 噪声），可以合理判定：**至少在当前公开前端中，不存在这些系统的任何代码痕迹**。

需要严谨说明边界：这只否证了"**公开 Web 前端**中存在这些系统"，不能绝对否证"iOS/Android 客户端或服务端存在这些系统"。但结合官方全部渠道（官网、Ranks 页、Support、About、Press、llms-full.txt、App Store、Google Play）**均无任何 XP/积分/货币/成就表述**，两侧证据一致，因此结论可定为 **Verified（不存在）** 而非单纯的"未发现"。

#### 5.1.3c 一个容易误判的点：Respects 的 544 不是货币

首页演示中 Respects 计数会滚动增加 **544**（`gained: 544`），并有 30 个图标飞出。这**不是**积分发放，理由有三：

1. 它是**单向累计的社交计数**，没有消费出口（无商店、无兑换）；
2. 它属于**被致敬者**，不是"完成行为后系统发的奖励"；
3. 544 是**演示动画的编排参数**，不是任何规则数值。

因此 Respects 应归类为"社交认可信号"，与 XP/货币有本质区别（详见 8.7）。

#### 5.1.4 逐项核查表（对应 4.1 的 XP 获取条件）

| 可能的 XP 来源 | Symmetry 是否有对应 XP 机制 | 实际存在的替代反馈 |
|---|---|---|
| 完成一次训练 | 无 XP 证据 | Streak 点亮一天；训练进入动态流；Stats 记录 workouts/sets/time/volume |
| 完成一个动作 | 无 XP 证据 | 动作等级（Exercise Rank）更新；训练后 "New ranks" 列表 |
| 完成一组 | 无 XP 证据 | 组数据进入动作成绩计算（具体权重 Unknown） |
| 达成 PR | 无 XP 证据 | PR 自动检测与庆祝（官方："Personal records detected and celebrated automatically"） |
| 完成训练计划 | 无 XP 证据 | 计划进度与训练记录（无奖励数值） |
| 连续训练 | 无 XP 证据 | Streak（当前连续天数、Best streak、Days trained） |
| 完成每周目标 | 无 XP 证据 | Stats 展示每周 workouts/sets/time/volume 及环比（+1、+6、+22m、+8%） |
| 完成挑战 | 无 XP 证据；**挑战邀请入口存在**（`/reto/:code`），但奖励规则未公开 | 挑战进度/奖励未在公开渠道披露（Unknown） |
| 完善个人资料 | 无 XP 证据 | 首次定级前提："if your profile is complete"（Verified） |
| 社交互动 | 无 XP 证据 | Respects（对训练/PR 的致敬计数）、评论、关注 |
| 邀请好友（本轮新增） | 无 XP 证据 | 存在三条邀请线（Guest Pass / 共享 Streak / 挑战），但**未见任何"邀请得积分"机制**；Guest Pass 的收益归被邀请方（1 个月 PRO），归邀请方未知 |

> 结论：用户要求的"获取条件 / 获取数量 / 每日上限 / 每周上限 / 额外加成 / 重复获取限制"六项，在 Symmetry 中**均不适用（无 XP 体系）**；不标注具体数值，因为不存在。

### 5.2 XP 与 Rank 的关系

| 问题 | 结论 | 依据 |
|---|---|---|
| 1. XP 是否决定用户等级？ | 否。不存在 XP；等级由力量分数在社区队列中的百分位决定 | Verified（无 XP）/ Verified（等级机制） |
| 2. XP 是否与力量等级独立？ | 不存在可比较的 XP 体系；力量等级独立于任何"参与度累积" | Verified |
| 3. XP 是否用于解锁功能？ | 否。唯一与"解锁"相关的是 Global Rank 需要至少 10 个有等级的动作（这不是 XP 解锁） | Verified |
| 4. 是否可以通过训练时间积累 XP？ | 否。训练时长只进入 Stats（time 统计），不进入等级分数；等级取决于重量×次数/自重/时长等表现 | Verified（无 XP）/ Inferred（时长不进等级） |
| 5. 是否存在用户经验等级与身体力量等级两套体系？ | 否。Symmetry 只有一套"力量等级"（Ranks），没有"用户经验等级" | Verified |
| 6. 是否可能出现 XP 很高但实际力量水平较低？ | 不适用（无 XP）。但存在类似情形：训练很频繁但力量表现一般 → Streak 很长、Ranks 不高 | Inferred（基于机制） |

### 5.3 奖励机制

#### 5.3.1 逐项核查

| 奖励类型 | 是否存在 | 证据 |
|---|---|---|
| 虚拟货币（金币/钻石/积分） | **否** | 全部官方渠道与截图均无；代码层全量扫描 `coin`/`points`/`credit` 均无有效命中（5.1.3b） |
| 兑换商店 | **否** | 无 |
| 解锁头像 / 徽章 / 主题 / 装饰 | **否**（徽章是等级徽章，不是可解锁的装饰） | 无相关描述；截图中无商店/装饰界面；代码层 `badge` 仅 1 次且为 `rankBadge` |
| 会员奖励 | **部分**：Symmetry Pro 是付费订阅，但 **Guest Pass 会赠 1 个月 PRO** | About / llms.txt：Pro €12.99/月或 €39.99/年；`/pase/:code` 落地页："1 month of Symmetry PRO, free" |
| 训练挑战奖励 | **Unknown**（挑战邀请入口已确认存在，奖励规则未公开） | `/reto/:code` 落地页仅有两步邀请流程，无奖励描述 |
| 好友互相奖励 | **否**（Respects 是社交认可，不是可花费或可兑换的奖励） | 首页 Social 文案 |
| 现金 / 折扣 / 实物兑换 | **否** | 无 |

#### 5.3.2 实际存在的"类奖励 / 认可"机制

虽然不存在 XP/货币，Symmetry 通过以下机制提供奖励感（Verified 或 Observed）：

| 机制 | 形式 | 触发 | 证据 |
|---|---|---|---|
| **Rank 晋升** | 徽章升级 + "Rank up" 卡片 + "New ranks" 列表 | 训练后等级重算 | Verified / Observed |
| **PR 庆祝** | 个人最佳自动检测并庆祝 | 训练中/训练后 | Verified（官方文章："Personal records detected and celebrated automatically"） |
| **Streak** | 连续天数、Best streak、Days trained、日历火焰 | 每次有效训练点亮一天 | Verified / Observed |
| **Respects** | 对训练/PR 的"致敬"计数（类似点赞） | 好友互动 | Observed（首页 feed 显示 48/104/23 respects；个人 1,872 respects） |
| **Compare** | 好友肌肉热力图对比 + 领先皇冠 | 主动对比 | Observed（截图 03） |
| **动态流曝光** | 训练完成即发布到好友 feed（sets、PRs、volume） | 完成训练 | Verified（首页文案："the moment you finish"） |
| **年度回顾** | "Your 2026 on Symmetry"：训练小时、举重总量、等级，可分享 | 年度 | Verified（8.1.0 更新说明） |
| **Followers / Following** | 社交关注关系 | 关注/被关注 | Observed（截图 09：319 Followers、33 Following） |

#### 5.3.3 三个具体场景（Observed / Inferred）

- **场景 1：完成一次训练**。用户完成 4 组卧推，其中一组超过历史最佳 → App 检测到 PR 并庆祝（Verified 机制）→ 该动作等级可能上升，训练结束出现 "New ranks" 列表与 "Rank up" 卡片（Observed）→ Streak 点亮当天（Verified）→ 训练卡片（时长、组数、总容量）进入好友动态流（Verified）。
- **场景 2：好友互动**。好友在动态流看到该用户的 PR 卡片并点击 Respects → 用户的 Respects 计数增加（Observed 的 UI 结构）；官方文案将"PR 后的 friend's respects"定位为强激励（Verified 表述）。没有积分、没有可兑换物。
- **场景 3：年度回顾**。年末，用户看到 "Your 2026 on Symmetry"：训练小时数、举起的重量、等级，并可分享（Verified，8.1.0）。这是"身份叙事型奖励"，而非物质奖励。

### 5.4 奖励系统设计分析

#### 5.4.1 即时奖励与长期奖励如何平衡？

Symmetry 的节奏（Inferred，基于机制时间尺度）：

| 时间尺度 | 反馈 | 性质 |
|---|---|---|
| 秒—分钟（训练中/结束） | 组记录确认、PR 庆祝、Streak 点亮、训练进入 feed | 即时 |
| 天—周 | 动作等级变化、肌肉等级、周 Stats（workouts/sets/time/volume 环比） | 短期 |
| 月—季 | 肌群等级、Global Rank、Best streak 更新 | 中期 |
| 年 | 年度回顾、Symmetric（前 1%） | 长期 |

它没有用"积分"来填充即时反馈，而是用**训练数据本身的即时可视化**（PR、组完成、容量）与**社交曝光**（feed、Respects）承担即时奖励；用 Ranks 承担中长期目标。

#### 5.4.2 如何防止用户为了积分而刷无意义训练？

由于没有积分，**不存在"刷积分"的套利面**。但仍存在"刷等级"的可能路径，Symmetry 的防线（Verified 原则）：

1. 等级由**相对力量表现**决定，不是训练次数/组数——多做几组不会直接提高动作分数（Inferred：分数基于重量×次数或时长）；
2. **85% 保护与平滑**抑制单次爆发；
3. **百分位**意味着必须真的超过社区中的人，而不是达到某个固定次数；
4. **Global Rank 需 ≥10 个有等级的动作**，防止单动作刷全局；
5. **肌肉等级按组数加权**可能被"堆组数"影响，但动作等级仍取决于表现；且肌肉等级受多个动作约束（Inferred）。

#### 5.4.3 如何控制奖励通货膨胀？

- 没有货币 → 没有货币通胀；
- 但有"等级通胀"压力：社区整体变强时，同样的表现对应更低百分位 → 官方通过**手动重校准阈值**维持各等级的含义（Verified："Rank thresholds are recalibrated manually when needed, using real community data."）；
- 代价：可能出现"用户进步但等级下降"（官方承认，Verified），需要通过文案（"你的进步仍记录在历史中"）缓解。

#### 5.4.4 怎样避免奖励机制破坏专业训练行为？

- 奖励的是**力量表现与一致性**，而不是"训练时长"或"打卡次数"；
- 没有"每日登录奖励"、"连续登录送币"等会诱导无意义行为的机制；
- Streak 只要求"完成一次有效训练"点亮一天，且允许连续休息两天（见第 7 节），在制度上承认恢复；
- PR 庆祝鼓励渐进超负荷（专业训练的核心原则），而不是鼓励冒险冲击极限（PR 来自正常训练组，不要求测 1RM，Verified）。

#### 5.4.5 是否需要将奖励与训练质量关联，而非只与训练数量关联？

**这是 Symmetry 做得最明确的一点**（Verified）：Ranks 的分数来自重量 × 次数（或自重/次数/时长），而不是训练次数；组数只在"肌肉等级聚合"时作为权重出现，且动作等级本身仍由表现决定。换言之，**质量（表现）决定等级，数量（组数）只影响聚合权重**。

不过，Streak 维度只检查"是否训练"，不检查训练质量/强度/恢复（Inferred，基于规则只描述"每次训练点亮一天"）——这是 Streak 与 Ranks 在"质量关联"上的差异，也是潜在改进点（见第 10、11 节）。

#### 5.4.6 如果 Symmetry 没有 XP / Rewards，有哪些值得学习的替代机制？（独立建议，非 Symmetry 原有功能）

以下为**本研究提出的替代机制建议**，不是 Symmetry 的功能：

1. **用"相对位置"替代"累积积分"**：把反馈锚定在同类人群百分位，避免积分通胀与刷量。
2. **用"PR + 等级 + Streak + 社交认可"四件套替代货币奖励**：分别覆盖即时成就、长期能力、习惯维持、社会认同。
3. **用"年度回顾"替代"等级奖励"**：把长期投入打包成可分享的身份叙事。
4. **若必须引入 XP**：应把 XP 定位为"参与/成长值"而非"能力值"，与力量等级解耦，并设置每日/每周上限与质量系数（见第 12 节方案 A）。

---

## 6. Achievements 成就系统分析

### 6.1 存在性验证：Symmetry 是否有独立的成就系统？

#### 6.1.1 结论

**没有找到证据表明 Symmetry 拥有独立的成就系统（Achievement System）。** 未发现成就列表、成就进度、成就徽章墙、隐藏成就、成就稀有度、成就排行榜或成就分享页面。App Store / Google Play 描述中的 "achievements" 是社交分享语境下的泛称，不能作为独立成就系统的证据。

#### 6.1.2 概念区分（按用户要求，不混为一谈）

| 概念 | 定义 | 在 Symmetry 中的对应物 | 证据状态 |
|---|---|---|---|
| **Rank（等级）** | 相对力量百分位等级 | 有：9 等级 25 档，四层聚合 | Verified |
| **Achievement（成就）** | 独立系统的里程碑成就 | **无独立系统证据**（前端全量扫描 `achievement`/`logro`/`medal` 均为 0） | Verified（不存在） |
| **Personal Record（PR）** | 个人最佳成绩 | 有：自动检测并庆祝 | Verified |
| **Streak（连续行为）** | 连续训练记录 | 有：当前/最高连续天数、日历 | Verified |
| **Challenge（挑战）** | 阶段性挑战任务 | **有邀请机制**（`/reto/:code` 落地页确认存在"challenge"），但 App 内挑战的规则与形式未知 | **Verified（存在，本轮修正）/ Unknown（规则）** |
| **Badge（徽章）** | 视觉徽章 | 有：等级徽章（9 套）；不是成就徽章 | Observed |

> **本轮修正声明**：第一轮报告将 Challenges 记为"未发现"。第二轮在路由表中发现 `/reto/:code` 挑战邀请落地页，且落地页有完整的"受邀加入挑战"文案（"You're invited to a challenge"）。因此该结论**必须修正为"挑战机制存在邀请入口"**，但挑战的**具体规则（时长、目标、结算、奖励）仍为 Unknown**——落地页只负责拉新与回跳，不承载规则说明。这一修正体现了证据分级机制的作用：**"官网正文没提"不等于"产品不存在"**，路由与落地页是容易被忽略的证据层。

#### 6.1.3 证据核查表

| 核查渠道 | 是否出现独立成就系统 | 说明 |
|---|---|---|
| 官网首页 | 否 | 核心叙事为 Smart Plan / Streak / Ranks / Social |
| 官方 Ranks 页 | 否 | 只有等级与徽章（等级徽章） |
| 官方 Support | 否 | 未提成就 |
| About / Press | 否 | 功能清单为"strength, volume, streaks and personal records"，无 achievements |
| llms-full.txt | 否 | 功能清单第 4 项："strength evolution, training volume, streaks, consistency and personal records" |
| App Store / Google Play 描述 | 仅泛称 | "share your workouts, achievements, and body transformations"——无系统描述 |
| App Store 截图 | 否 | 无成就页面 |
| Google Play 评论 | 否 | 20 条评论无一提及成就系统；提及 rank/leveling/streak |
| **前端代码全量扫描（本轮新增）** | **否** | `achievement` = **0 次**、`logro` = **0 次**、`medal` = **0 次**、`badge` = 1 次（且为 `rankBadge`，指等级徽章）。无任何成就列表、成就进度、成就墙相关代码 |

> 说明：第 8 行是本次新增的**代码层否证**。成就系统若存在，前端必然有成就 ID、进度字段或成就墙组件；全量扫描为 0，且唯一的 `badge` 命中明确指向等级徽章，可作为"独立成就系统不存在"的有力旁证。

### 6.2 成就触发机制核查（逐项回答 5.2 的 10 个问题）

由于不存在独立成就系统，以下问题对"成就"本身**不适用**；但 Symmetry 的"里程碑式事件"（PR、等级晋升、Streak 等）可以逐项对照：

| 问题 | 独立成就系统 | Symmetry 的替代机制（里程碑事件） |
|---|---|---|
| 1. 什么条件触发成就？ | 不适用 | PR：训练中超过历史最佳（Verified）；等级晋升：训练后重算（Verified）；Streak 更新：每次有效训练点亮（Verified）；Best streak 更新：超过历史最高连续天数（Observed，UI 有 Best streak） |
| 2. 自动解锁还是手动领取？ | 不适用 | 自动：PR 自动检测并庆祝（Verified）；等级自动更新（Verified）；Streak 自动点亮（Verified）。无手动领取证据 |
| 3. 是否有隐藏成就？ | 不适用 | 无证据（Unknown） |
| 4. 是否有稀有成就？ | 不适用 | 无成就稀有度；但 Symmetric 为 Top 1%（等级稀有性，Verified） |
| 5. 是否显示完成进度？ | 不适用 | 无成就进度；Stats 显示周训练量等进度（Observed）；Ranks 是否有"距下一等级"进度 Unknown |
| 6. 是否有不同成就等级？ | 不适用 | 无；等级体系有 9 级 25 档（Verified） |
| 7. 成就是否可以重复获得？ | 不适用 | PR 可反复刷新（每次新纪录触发，Inferred）；等级可升降（Verified）；Streak 可重置后重建（Verified 规则） |
| 8. 是否有成就时间限制？ | 不适用 | 无证据（Unknown） |
| 9. 是否有成就排行榜？ | 不适用 | 无全球排行榜（Verified，world rankings 未上线）；Compare 为一对一对比（Observed） |
| 10. 是否向好友展示？ | 不适用 | 训练、PR、容量进入好友 feed（Verified）；Streak 重置好友可见（Verified）；年度回顾可分享（Verified） |

### 6.3 可确认的"里程碑事件"清单（替代成就系统）

> 说明：以下不是"成就系统"的成就列表，而是 Symmetry 中实际存在、承担成就/里程碑功能的事件与展示。官方从未以"成就"命名它们（除 App Store 描述泛称外）。

| # | 里程碑事件 | 触发条件 | 展示形式 | 证据状态 |
|---|---|---|---|---|
| 1 | 首次训练 / 首次记录 | 完成第一次训练 | 训练记录、Streak 第 1 天、Stats 开始累计 | Verified（机制）/ Inferred（首次体验） |
| 2 | 首次获得动作等级 | 首次训练 + 资料完整 + 动作有足够数据 | 动作等级徽章 | Verified |
| 3 | PR（个人最佳） | 某动作重量×次数超过历史最佳 | 自动检测与庆祝；进入 feed | Verified |
| 4 | 动作等级晋升 | 持续表现分数跨过阈值 | "New ranks" 列表 + "Rank up" 卡片 | Verified / Observed |
| 5 | 肌肉 / 肌群等级提升 | 动作等级聚合变化 | Ranks 页肌肉/肌群徽章 | Verified / Observed |
| 6 | Global Rank 解锁 | ≥10 个有等级的动作 | Global Rank 徽章 + "top X% strongest" | Verified |
| 7 | 达到 Symmetric | 进入所在队列前 1% | 最高徽章 | Verified |
| 8 | Best streak 更新 | 连续训练天数超过历史最高 | "Best streak" 卡片 | Observed |
| 9 | Days trained 累计 | 训练天数累计 | "Days trained" 卡片（截图示例 240） | Observed |
| 10 | 年度回顾 | 年度总结 | "Your 2026 on Symmetry"，可分享 | Verified（8.1.0） |

### 6.4 成就系统的心理激励分析

由于 Symmetry 没有独立成就系统，以下分析针对其**替代机制**，并明确标注为分析/推断（Inferred）：

- **首次成就如何降低新手放弃率？** Symmetry 的对应设计是"第一次训练就可能有等级"（Verified）——新手不必等到第 7 天或第 30 天，第一次训练结束就可能看到徽章与"New ranks"，把"首次正反馈"提前到 onboarding 当天。这是比"首次训练成就"更强的即时反馈（Inferred）。
- **中期成就如何避免动力衰减？** PR 是高频事件：只要渐进超负荷，几乎每周都可能刷新某个动作的 PR（Verified 机制：PR 自动检测；频率为推断）。加上动作等级在 I/II/III 之间的细粒度晋升（25 档），中期反馈密度较高（Inferred）。
- **长期成就如何建立身份认同？** Global Rank、Symmetric（Top 1%）、年度回顾（"Your 2026 on Symmetry"）把长期训练转化为可展示的身份符号（Verified 机制 → 身份认同为推断）。
- **稀有成就如何增加荣誉感？** Symmetric 仅前 1%，且"守住它"需要持续对抗社区进步（Verified 表述）；这种稀缺性比"人人可得"的成就更有荣誉感（Inferred）。
- **隐藏成就是否能够带来探索乐趣？** 无证据表明存在隐藏成就（Unknown）；Symmetry 的"探索乐趣"更多来自发现自己的弱项肌肉（Compare 热力图、肌群等级）与解锁 Global Rank 的过程（Inferred）。

### 6.5 场景示例

- **场景 1（新手首次训练，Inferred）**：新用户完成 3 个动作（卧推、高位下拉、腿举），资料完整且这些动作有足够社区数据 → 训练结束可能直接看到 3 个动作的初始等级（可能 Iron II / Bronze I 等，取决于首次表现）；同时 Streak = 1。没有"首次训练成就"弹窗，但等级徽章承担了同样的"首胜"心理作用。
- **场景 2（持续训练者的 PR 周，Inferred）**：用户本周卧推从 80 kg×6 提升到 82.5 kg×6 → PR 触发庆祝；卧推等级从 Silver III 升到 Gold I（假设跨过阈值）→ "Rank up" 卡片；训练进入 feed，好友 Respects 增加。
- **场景 3（年度回顾，Verified 功能）**：年末用户在 "Your 2026 on Symmetry" 看到全年训练小时、举重总量与等级，并分享给朋友——这是 Symmetry 最接近"年度成就"的设计。

---

## 7. Streaks 连续训练系统分析

### 7.1 连续训练的计算规则

#### 7.1.1 官方明确披露的规则（Verified）

官方首页原文：

> "Every workout lights up a day. Rest up to two days in a row; miss a third and the streak resets, and your friends will see it."

拆解为四条规则：

1. **每次训练点亮一天**；
2. **最多允许连续休息两天**（"Rest up to two days in a row"）；
3. **第三天仍未训练则 Streak 重置**（"miss a third and the streak resets"）；
4. **好友可见**（"and your friends will see it"）。

官方 Support 页补充（Verified）："A streak and statistics system helps you stay consistent."；Press 页："shows strength, volume, streaks and personal records over time"；官方文章："A streak system that helps you keep the habit."；"Streaks that reward consistency"。

#### 7.1.1b 规则的独立交叉验证（Observed，前端文案字典）

本轮从首页文案分块 `RankFloat-oO2G4p9y.js` 中提取到与首页正文**逐字一致**的文案字典条目，证明该规则不是页面上的孤立表述，而是站点文案系统里的稳定条目（EN + ES 双语）：

```js
story:{eyebrow:"How it works",beats:[
  {title:"Keep the streak alive.",
   body:"Every workout lights up a day. Rest up to two days in a row; miss a third and the streak resets, and your friends will see it."}
]},
streak:{title:"Workout streak", count:24, days:["MO","TU","WE","TH","FR","SA","SU"],
  motivation:"This streak wants to grow. Feed it tomorrow.",
  learnMore:"How does the streak work?", cta:"Continue"}
```

对应的西语版本同步存在（"Puedes descansar hasta dos días seguidos; al tercero la racha se reinicia, y tus amigos lo verán."），说明这条规则是**产品级确定规则**，而非某个页面的临时营销话术。

此外，同一分块中 `count: 24` 是首页演示卡的**硬编码展示值**（Observed），`motivation` 文案 "This streak wants to grow. Feed it tomorrow." 揭示了官方在 streak 上的**人格化措辞策略**（把 streak 写成一个"想长大的东西"，用"喂它"诱导次日训练）——这属于文案层面的激励设计，不是规则。

#### 7.1.1c 共享 Streak（Shared Streak）：官方存在第二条 streak 产品线（Verified）

本轮在路由表中发现独立落地页 `/racha/:code`，这是**此前报告未覆盖的机制**。其文案（Verified，`RachaPage-D5y9PMbO.js` 中的 EN 版本）明确描述了一种**双人/多人共享 streak**：

> "To a shared streak: **2 training days a week each**, and the streak grows **as long as nobody misses**. Download the app and create your account: the challenge is waiting inside."

页面标题模板为 `"{name} challenges you"`（`pageTitle: a => \`${a} challenges you | Symmetry\``），即邀请方姓名会出现在标题中。链接失效时的文案（Verified）：

> "This streak link is not valid. Download the app anyway and ask whoever challenged you to send it again."

规则解读（这是本节最重要的新结论）：

| 维度 | 个人 Streak（7.1.1） | 共享 Streak（7.1.1c） |
|---|---|---|
| 达标单位 | 每天 | **每周 2 个训练日** |
| 宽限规则 | 最多连休 2 天，第 3 天重置 | 官方文案未给出宽限细节（"as long as nobody misses"） |
| 失败条件 | 个人连续 3 天未训练 | **任一方未达每周 2 天**（Inferred，文案只给了"nobody misses"） |
| 社交压力来源 | "your friends will see it"（可见性） | **共同所有 + 相互问责**（共享同一 streak 计数） |
| 证据状态 | Verified | Verified（存在与每周 2 天）/ Unknown（宽限与失败细则） |

**设计洞察（Inferred，但有强文案支撑）**：Symmetry 把 streak 从"个人自律工具"扩展成"社交契约"时，**刻意降低了单周频率要求**（个人是每天，共享是每周 2 天）。这是一个值得注意的取舍：

- 个人 streak 追求**高频**（每天点亮），适合已经形成习惯的用户；
- 共享 streak 只要求**每周 2 天**，把门槛降到"几乎任何人都能做到"，从而让邀请**不容易因为对方做不到而失败**——这是社交机制设计中典型的"降低被邀请方风险"策略；
- 代价是共享 streak 的激励强度低于个人 streak，它承担的是**拉新与关系绑定**，而非日常坚持。

这条发现修正了本报告第一轮的一个隐含假设（第一轮只把 streak 视为单一机制），并直接影响第 12 章方案设计：**若要同时服务"高频自律"与"社交拉新"，应当做两条独立规则，而不是把个人 streak 直接共享出去**。

#### 7.1.1d Streak 完成弹层的界面文案（Observed）

首页分块中存在一个 streak 完成弹层组件 `Qh({show, copy})`，渲染 7 个星期标签并点亮其中 2 个（`lit: i<2`，`today: i===1`），并展示 `motivation`、`learnMore`（"How does the streak work?"）与 `cta`（"Continue"）。这说明 App/站点在 streak 相关节点上采用**"解释 + 引导"双按钮**结构：既让用户能追问规则，又能一键继续。资源文件为 `streak-check-CmGasY27.svg`（对勾）与 `streak-dumbbell-BnvIJ3xM.svg`（哑铃），与 App 截图 08 中的火焰/月亮/对勾图标体系不同——**站点用哑铃与对勾，App 用火焰与月亮**（Observed，两套视觉并存）。

#### 7.1.2 逐项回答 6.1 的 13 个问题

| # | 问题 | 结论 | 证据状态 |
|---|---|---|---|
| 1 | 怎样才算完成一次有效训练？ | 官方未给出精确阈值（如最少组数/时长）。官方表述是"每次训练点亮一天"；用户评论提示必须勾选已完成的组才计入（"you MUST check your sets in order for it to count"）。 | Verified（"每次训练"）/ Unknown（精确阈值）/ Observed（用户评论） |
| 2 | 一天训练多次是否只计算一天？ | 官方未说明。按"点亮一天"的日历语义推断，同一天多次训练只点亮一天。 | Inferred |
| 3 | 训练多少组才算有效？ | 未知。未发现最少组数规则。 | Unknown |
| 4 | 只记录一组是否能够维持 Streak？ | 未知。官方未说明。 | Unknown |
| 5 | 是否要求完成当天计划？ | 未发现此要求；官方表述为"每次训练"，未限定必须完成计划。 | Unknown（倾向于"不要求"，Inferred） |
| 6 | 是否允许非计划训练日？ | 未发现限制；推断任何记录的训练都点亮一天。 | Inferred / Unknown |
| 7 | 周末和节假日如何处理？ | 未发现特殊规则；"连续休息两天"的宽限本身覆盖了周末。 | Unknown（无特殊规则证据） |
| 8 | 是否允许连续休息两天？ | **是**（官方明确）。 | Verified |
| 9 | 连续休息第三天是否重置？ | **是**（官方明确："miss a third and the streak resets"）。 | Verified |
| 10 | 用户所在时区如何影响日期计算？ | 未披露。 | Unknown |
| 11 | 跨时区旅行是否影响 Streak？ | 未披露。 | Unknown |
| 12 | 训练记录删除或修改后会怎样？ | 未披露；无证据。 | Unknown |
| 13 | 是否有暂停、恢复或冻结机制？ | 未发现任何 freeze / repair / pause 机制的证据；官方唯一提到的宽限是"连续休息两天"。 | Verified（未发现）/ Unknown（是否存在隐藏机制） |

#### 7.1.3 有效训练的间接证据（Observed，来自 Google Play 用户评论）

- **必须勾选完成的组**：1 星评论（2026-12-11）："you MUST check your sets in order for it to count when you finish your workout"。说明训练记录中"完成组"需要被确认，才计入训练（是否直接决定 streak 点亮，评论未明说，Inferred）。
- **不能事后补录过去日期**：1 星评论（2026-11-01）："cant log exercises after you do them, or next day, if you exersize and don't have your phone with you, or just forget to use the app at the time"。说明训练必须在当天/当时记录（至少在该用户版本中），这对 Streak 有直接影响：忘记记录 = 可能错过点亮（Inferred）。
- 这两条是**用户观察**，不是官方规则；官方页面未确认"必须勾选组"或"不能补录"的细节。

#### 7.1.4 规则表（Verified vs Unknown 汇总）

| 规则项 | 结论 | 状态 |
|---|---|---|
| 训练点亮一天 | 是 | Verified |
| 连续休息 2 天允许 | 是 | Verified |
| 第 3 天未训练重置 | 是 | Verified |
| 好友可见 | 是（"your friends will see it"） | Verified |
| 规则文案在站点文案系统中稳定存在（EN/ES 双语） | 是 | Observed（`RankFloat` 文案字典） |
| **存在"共享 Streak"独立机制** | **是**（`/racha/:code` 落地页） | **Verified（本轮新增）** |
| 共享 Streak 达标线 | **每周各 2 个训练日** | **Verified（本轮新增）** |
| 共享 Streak 的宽限/失败细则 | 官方只写"as long as nobody misses" | Unknown（本轮新增待查） |
| 共享 Streak 是否多人（>2）参与 | 未说明 | Unknown |
| 共享 Streak 失败后是否清零 | 未说明 | Unknown |
| 当前 streak 与 Best streak 展示 | 是（截图：98 Day streak、101 Best streak、240 Days trained） | Observed |
| 休息日可视化（月亮图标） | 是（截图 08 周视图 WE 显示月亮） | Observed |
| 站点与 App 使用不同的 streak 图标体系 | 是（站点：对勾/哑铃；App：火焰/月亮） | Observed |
| 一天多次训练计 1 天 | 推断 | Inferred |
| 最少组数/时长 | 未知 | Unknown |
| 必须完成当天计划 | 未发现要求 | Unknown |
| 时区/跨时区 | 未知 | Unknown |
| 删除/修改记录的影响 | 未知 | Unknown |
| 暂停/冻结/恢复 | 未发现 | Unknown |

### 7.2 Streak 状态机

```mermaid
stateDiagram-v2
    [*] --> Active: 首次有效训练（Streak = 1）
    Active --> Active: 当天再次训练（仍计 1 天，推断）
    Active --> Rest1: 次日未训练（休息第 1 天）
    Rest1 --> Rest2: 再次日未训练（休息第 2 天）
    Rest1 --> Active: 训练（连续保持）
    Rest2 --> Active: 第 3 天训练（连续保持）
    Rest2 --> Reset: 第 3 天仍未训练（Streak 重置）
    Reset --> Active: 下次训练（从 1 重新开始）
    note right of Rest1: 休息日以月亮图标显示（Observed）
    note right of Reset: 好友可见（Verified）
```

> 说明：图中"当天再次训练仍计 1 天"为推断（官方只说"每次训练点亮一天"，日历按天展示）；"Reset 后从 1 重新开始"为推断（重置后下次训练点亮新的一天）；"Reset 状态"是否保留历史 Best streak 为 Observed（截图 08 显示 Best streak 101 独立于当前 98 天）。

### 7.2b 共享 Streak 的规则模型（Inferred，基于 Verified 落地页文案）

```mermaid
stateDiagram-v2
    [*] --> Invited: 收到 /racha/:code 邀请
    Invited --> Linked: 被邀请方注册并接受
    Invited --> Invalid: 链接失效/过期
    Invalid --> [*]: 提示"重新索取链接"

    Linked --> WeekActive: 本周开始
    WeekActive --> WeekOK: 双方各 ≥2 个训练日
    WeekOK --> WeekActive: 进入下一周，Streak +1 周
    WeekActive --> WeekRisk: 某一方本周尚未达 2 天
    WeekRisk --> WeekOK: 周末前补足 2 天
    WeekRisk --> Broken: 周结束仍未达 2 天
    Broken --> [*]: 共享 streak 中断（是否清零未知）

    note right of WeekOK: "2 training days a week each"（Verified）
    note right of Broken: "as long as nobody misses"（Verified 措辞；失败细则 Unknown）
```

> 说明：本图的**周粒度结构**与"每周各 2 天"直接来自官方文案（Verified）；"WeekRisk 可在周末前补救"、"Broken 后是否清零"、"是否支持 3 人以上"均为**推断或未知**。个人 streak 的"连休 2 天"宽限是否同样适用于共享 streak，官方未说明——注意这两套规则的**时间单位不同**（天 vs 周），不能直接套用。

### 7.3 Streak 用户界面（基于 App Store 截图 08 与首页截图 02）

#### 7.3.1 截图 08 的完整转录与描述（Observed）

- **页面标题区**：大字 "Keep your streak"，蓝色标签 "STREAKS"。
- **主卡片**：
  - 左上大号数字 **"98"**，下方 "Day streak"；
  - 右上橙色**火焰**图标；
  - 中间一周条：**MO / TU / WE / TH / TODAY / SA / SU**；
    - MO ✓（橙色圆 + 白勾）
    - TU ✓
    - WE：橙色描边圆 + **月亮**图标（休息日）
    - TH ✓
    - TODAY ✓（橙色实心圆 + 白勾）
    - SA / SU：小圆点（未来日期）
  - 底部两张小卡：**"101 Best streak"**（火焰图标）、**"240 Days trained"**（哑铃图标）。
- **月历视图**（主卡片下方露出的手机界面）：
  - 星期列：MO TU WE TH FR SA SU；
  - 日期格：部分显示**火焰**（训练日）、部分显示**月亮**（休息日）、部分显示**对勾**（已点亮/已完成日）、部分为空白/淡显（未来或未记录）；
  - 例如 1–21 日多数有火焰/月亮/对勾标记，22–30 日为空白/淡显。
- **结论**：Streak UI 同时展示"当前连续天数、历史最高、累计训练天数、周视图、月历视图"，并把**休息日显式标为月亮**——这验证了"允许连续休息两天"的规则在 UI 层面的表达（Observed）。

#### 7.3.2 首页的 Streak 展示（Observed，截图 02）

- 首页顶部右侧显示**火焰图标 + 数字 "10"**（即当前 streak 天数）。
- 首页主卡片为 "Your Smart Plan"，包含 "PRO" 徽章与 AI 提示 "Your plan for this week is ready"。

#### 7.3.3 完整交互流程（基于截图与官方描述的推断）

```mermaid
flowchart LR
    A["打开 App 首页<br/>火焰 + 当前 Streak"] --> B["进入训练（Train）"]
    B --> C["记录每组重量/次数<br/>勾选完成的组"]
    C --> D["完成训练（Finish）"]
    D --> E["Streak 点亮当天<br/>（火焰/对勾）"]
    E --> F["训练卡片进入好友 Feed<br/>（时长、组数、容量）"]
    E --> G["Ranks 重算<br/>（New ranks / Rank up）"]
    E --> H["PR 检测与庆祝"]
    D -.-> I["若次日未训练：休息第 1 天<br/>（月亮）"]
    I -.-> J["再次日未训练：休息第 2 天<br/>（月亮）"]
    J -.-> K["第 3 天未训练：Streak 重置<br/>好友可见"]
```

> 说明：虚线部分为"未训练"分支；实线为"训练"分支。图中把 Streak 点亮、Ranks 重算、PR 检测、Feed 发布画成并行事件，是**推断的事件顺序**（官方未明示先后）；但每个事件本身均有官方依据（Verified 或 Observed）。

#### 7.3.4 用户要求的 UI 要点核查

| UI 要点 | 是否存在 / 表现 | 证据 |
|---|---|---|
| 日历展示 | 有：周视图 + 月历（火焰/月亮/对勾） | Observed（截图 08） |
| 连续天数展示 | 有：大号 "98 Day streak" | Observed |
| 当前 Streak | 有：首页火焰 + 数字；Streak 页大号数字 | Observed |
| 历史最高 Streak | 有："101 Best streak" | Observed |
| 每日状态图标 | 有：✓（完成）、月亮（休息）、火焰（训练日）、空白/淡显（未来） | Observed |
| 成功训练反馈 | 有：点亮当天、进入 feed（Inferred 具体动效） | Observed / Verified |
| 即将中断提醒 | 未在公开资料中发现推送/提醒文案 | Unknown |
| Streak 重置提示 | 官方只说"重置，好友会看到"；具体提示 UI 未展示 | Verified（规则）/ Unknown（UI） |
| 好友可见性 | 是（"your friends will see it"；训练进 feed） | Verified |
| 能否恢复中断的 Streak | 未发现恢复/冻结机制 | Unknown（倾向于无） |

### 7.4 Streak 的心理设计分析

#### 7.4.1 为什么连续训练容易形成习惯？

- **可视化进度**：周视图与月历把"连续"变成可见的链条（火焰/对勾），形成"不想打断链条"的损失厌恶（Observed UI → 心理机制为 Inferred）。
- **每日反馈**：每次训练点亮一天，反馈延迟极短（Verified 规则 → 习惯回路为 Inferred）。
- **身份累积**：Days trained（240）、Best streak（101）把"我是坚持训练的人"量化（Observed）。
- **社交承诺**：好友可见 streak 与训练动态，形成轻度的社会承诺（Verified 表述 → 效果为 Inferred）。

#### 7.4.2 为什么允许两天休息，而不是要求每天训练？

- **生理恢复**：力量训练需要恢复（官方文章与计划均强调恢复与渐进超负荷；Inferred 结合运动科学常识）；每天高强度训练不现实也不健康。
- **降低"全有或全无"断裂**：如果要求每天训练，任何一次缺席都会清零，用户更容易放弃；允许 2 天休息给意外情况（生病、出差、疲劳）留出缓冲（Verified 规则 → 心理效果为 Inferred）。
- **把休息纳入节奏**：截图 08 用月亮图标把休息日"合法化"，而不是把休息日显示为"失败"（Observed）。
- **仍保留紧迫感**：第 3 天重置，形成"最多歇两天"的温和压力（Verified）。

#### 7.4.3 如何避免用户为了保住 Streak 而过度训练？

Symmetry 的现有做法（Verified / Observed）：

- 允许连续休息 2 天——用户可以在疲劳时安排休息，而不必"打卡式训练"；
- Streak 只要求"训练"，不要求"高强度"或"大重量"（Inferred，基于规则未限定强度）；用户可以用轻量训练维持；
- 没有"每天必须训练"的规则，也没有"连续天数越多奖励越大"的货币奖励（无 XP/金币），降低了过度训练的经济动机（Inferred）。

潜在风险（分析）：Streak 仍可能诱发"为了不断链而训练"，尤其是已积累很长 streak 的用户（如 98 天、101 天）——损失厌恶可能压过恢复需求。官方未提供"强制休息日"或"恢复日不计入"的机制（Unknown/未发现）。这是第 10 节将讨论的缺点之一。

#### 7.4.4 如何降低因一次中断而放弃整个应用的风险？

- **两天宽限**：一次意外缺席不会立即重置，必须连续 3 天未训练才重置（Verified）。
- **Best streak 独立保留**：重置后历史最高（Best streak）仍然展示（Observed：101 Best streak 与当前 98 天并列），让用户不会"失去一切"（Observed → 心理效果为 Inferred）。
- **停训不降级**：Streak 重置不影响 Ranks（Verified：time off training won't lower your rank）——用户回归后不会面对"双重惩罚"（Inferred）。
- **无冻结机制**：官方未提供 freeze/repair（Unknown/未发现），意味着长期中断后只能重新开始（Inferred）。

#### 7.4.5 如何将休息、恢复和训练规律结合起来？

- 规则层面：允许连续 2 天休息（Verified）；
- 界面层面：休息日以月亮图标显示（Observed）；
- 数据层面：Stats 展示每周 workouts/sets/time/volume 的环比（截图 09：4 workouts +1、23 sets +6、3h 20 time +22m、12,500 kg +8%），帮助用户从"是否训练"转向"训练量是否合理"（Observed）；
- 但：Streak 本身不区分训练强度、不记录恢复行为（睡眠、拉伸、步行），也没有"主动恢复日"概念（Inferred / Unknown）。这是可以改进的方向（见第 11 节）。

### 7.5 场景示例

- **场景 1（截图 08 的真实 UI 示例，Observed）**：用户当前 **98 天 streak**，历史最高 **101 天**，累计 **240 天训练**；本周 MO/TU/TH/TODAY 已训练（✓），WE 为休息日（月亮），SA/SU 尚未到来。说明该用户曾在某次达到 101 天后中断（或当前正处于一次接近历史最高的连续段），Best streak 仍保留 101。
- **场景 2（休息两天后回归，Inferred）**：用户周一训练（点亮），周二、周三休息（月亮），周四训练 → streak 保持连续；若周四也未训练，周五零点后 streak 重置（"miss a third"）。重置后好友可在动态流看到（Verified 表述"your friends will see it"），但 Best streak 保留。
- **场景 3（停训一个月后回归，Inferred）**：Streak 早已重置；Ranks 不降级（Verified）；回归后 85% 历史分数保护仍在（Verified 机制），第一次训练不会因表现下滑而大幅掉级；用户从 Streak = 1 重新开始，但 Best streak 与 Days trained 保留（Observed UI 结构）。

---

## 8. 四套系统的协同关系

> 本章先纠正一个前提：按照第 5、6 节的存在性验证，Symmetry 实际运行的是 **Ranks + Streaks（个人版与共享版）+ PR + 社交（Respects / Compare / Feed）+ 三条邀请增长线** 这批机制，**不存在独立的 XP 与 Achievements 系统，也不存在排行榜**。因此本章的"四套系统关系"按"实际存在的系统"来还原，并在图中明确标出 XP / Achievements 的缺位。
>
> **第二轮 REA 对本章的两处修订**：(1) 第一轮把 Challenges 记为"未发现·不存在"，本轮发现 `/reto/:code` 挑战邀请落地页，已改为"邀请入口存在、规则 Unknown"；(2) 新增共享 Streak、Guest Pass、三套邀请归因三条线，并据此重构 8.2 关系图——把原来的"挑战缺位"节点换成"增长闭环"节点组。

### 8.1 实际存在的系统盘点

| 系统 | 是否独立存在 | 数据基础 | 更新时机 | 证据 |
|---|---|---|---|---|
| **Ranks（等级）** | 是 | 训练记录（动作、重量、次数、组数、自重/辅助、时长） | 训练结束后重算；停训不重算降级；体重修改触发重算 | Verified |
| **Streaks（连续训练）** | 是 | 训练记录的日期序列 | 每次有效训练点亮；第 3 天未训练重置 | Verified |
| **PR（个人最佳）** | 是（功能，不是独立页面） | 每个动作的历史最佳成绩 | 训练中/训练后自动检测并庆祝 | Verified |
| **Stats（统计）** | 是 | 训练记录（workouts、sets、time、volume、per-muscle sets） | 实时/每周汇总 | Verified / Observed |
| **Social（Respects / Feed / Follow）** | 是 | 训练记录 + 用户关系 | 训练完成即发布到 feed；Respects 实时计数 | Verified / Observed |
| **Compare（好友对比）** | 是 | 双方 Ranks 与肌肉数据 | 主动查看 | Observed |
| **AI 教练（Symmetry Intelligence）** | 是 | 训练记录、计划、个人数据 | 对话式/建议式 | Observed |
| **年度回顾** | 是（年度功能） | 全年训练数据与等级 | 年度 | Verified |
| **XP / 积分 / 货币** | **否** | — | — | Verified（未发现，代码全量扫描 0 命中） |
| **Achievements（独立成就）** | **否** | — | — | Verified（未发现，代码全量扫描 0 命中） |
| **Challenges（挑战）** | **是（邀请入口已确认）** | 未公开 | 邀请 → 注册 → 回跳加入 | **Verified（存在邀请入口，本轮修正）/ Unknown（规则）** |
| **共享 Streak（Shared Streak）** | **是** | 双方训练日期（每周各 2 天） | 周结算 | **Verified（本轮新增）** |
| **Guest Pass（免费 PRO 邀请）** | **是（增长机制）** | 邀请 code（base32 6 位） | 注册即生效 | **Verified（本轮新增）** |

### 8.2 系统关系图

```mermaid
flowchart TB
    TR["训练记录<br/>（单一数据源：动作 · 组 · 重量 · 次数 · 时长 · 自重/辅助）"]
    TR --> RK["Ranks 等级系统<br/>动作→肌肉→肌群→全局"]
    TR --> ST["Streaks 连续训练<br/>点亮 / 休息 / 重置"]
    TR --> PR["PR 个人最佳<br/>自动检测与庆祝"]
    TR --> STATS["Stats 统计<br/>workouts / sets / time / volume"]
    TR --> FEED["社交动态 Feed<br/>sets / PRs / volume"]
    TR --> AI["AI 教练 Symmetry Intelligence<br/>解释 / 建议 / 计划调整"]

    RK --> PROFILE["个人主页 / Ranks 页<br/>徽章 · 肌肉热力图"]
    RK --> CMP["Compare 好友对比"]
    FEED --> RESP["Respects 致敬<br/>（社交认可）"]
    CMP --> RESP
    PROFILE --> CMP
    FEED --> PROFILE
    PR --> FEED
    ST --> FEED
    ST --> PROFILE

    ST --> SHST["共享 Streak<br/>每周各 2 天 · 双人契约"]
    SHST --> INV["邀请落地页 /racha/:code"]
    INV --> GROW["新用户注册"]
    INV2["挑战邀请 /reto/:code"] --> GROW
    INV3["Guest Pass /pase/:code<br/>1 个月 PRO"] --> GROW
    GROW --> TR

    XP["XP / 积分 / 货币<br/>（未发现 · 不存在）"]
    ACH["独立成就系统<br/>（未发现 · 不存在）"]
    XP -.->|"缺位"| TR
    ACH -.->|"缺位：由 PR / 等级 / Best streak / 年度回顾替代"| RK
```

### 8.3 训练后事件流图

```mermaid
sequenceDiagram
    autonumber
    participant U as 用户
    participant APP as App（训练界面）
    participant LOG as 训练记录
    participant PR as PR 检测
    participant ST as Streak
    participant RK as Ranks 计算
    participant FD as 好友 Feed
    participant AI as AI 教练

    U->>APP: 记录每组重量/次数并勾选完成
    APP->>LOG: 保存训练（动作、组、重量、次数、时长）
    LOG->>PR: 对比历史最佳，检测 PR
    PR-->>U: PR 庆祝（若触发）
    LOG->>ST: 判断是否有效训练 → 点亮当天
    ST-->>U: Streak +1（首页火焰/日历更新）
    LOG->>RK: 提取动作表现 → 体重调整 → 平滑 → 85% 保护 → 百分位
    RK-->>U: New ranks / Rank up 卡片（若晋升）
    LOG->>FD: 发布训练卡片（时长、组数、总容量、PR）
    FD-->>U: 好友可见，可 Respects / 评论
    U->>AI: 询问上次训练 / 下次重量
    AI-->>U: 基于训练记录的解释与建议
    Note over RK: 阈值重校准为手动、非实时<br/>（官方："recalibrated manually when needed"）
```

> 说明：图中 1–9 步的**存在性**均有官方依据（训练记录、PR 自动检测、Streak 点亮、Ranks 重算、feed 发布、AI 教练），但**先后顺序**（如 PR 检测与 Streak 点亮谁先）为推断（Inferred），官方未披露内部时序。

### 8.4 逐项回答 7 的 9 个问题

| # | 问题 | 结论 | 证据状态 |
|---|---|---|---|
| 1 | 哪些系统共享同一份训练数据？ | Ranks、Streaks、PR、Stats、Feed、AI 教练均以同一份训练记录为数据源（"From every logged session..."） | Verified |
| 2 | 哪些系统分别维护自己的进度？ | Streaks 维护日期序列（当前/最高/累计天数）；Ranks 维护每个动作的分数历史、持续分、历史最高分与各层等级；PR 维护每个动作的最佳成绩；Social 维护关注关系与 Respects 计数；Stats 维护周/肌肉维度统计 | Verified（数据类别）/ Inferred（存储结构） |
| 3 | Rank 和 XP 是否存在关联？ | 不存在 XP，因此无关联；Rank 独立于任何参与度累积 | Verified |
| 4 | Streak 是否影响 XP 或成就？ | 无 XP、无独立成就；Streak 不直接改变 Ranks（停训不降级、Streak 重置不影响等级） | Verified（停训不降级）/ Inferred（无直接耦合） |
| 5 | Achievements 是否影响 Rank？ | 无独立成就系统，故无影响 | Verified |
| 6 | 用户完成一次训练后，哪些数据会立即更新？ | 训练记录、PR 检测、Streak 点亮、动作等级重算（"New ranks"）、Feed 发布、Stats（周统计）；AI 教练可读取最新记录 | Verified（多数）/ Inferred（时序） |
| 7 | 哪些数据需要后台计算？ | Ranks（分数、平滑、百分位、四层聚合）、阈值重校准（手动）、PR 对比、Streak 日期判定（涉及时区）、Feed 分发 | Verified（计算存在）/ Unknown（具体架构） |
| 8 | 是否存在奖励触发优先级？ | 无 XP/货币奖励，故不存在"奖励优先级"；反馈事件的先后顺序官方未披露 | Unknown（时序）/ Verified（无 XP） |
| 9 | 不同系统是否存在相互冲突的激励？ | 存在，见 8.5 冲突矩阵 | Inferred（基于机制分析） |

### 8.5 系统间的冲突与张力矩阵

| 张力 | 一方 | 另一方 | 具体表现 | 缓解机制（现有） | 证据 |
|---|---|---|---|---|---|
| **训练频率 vs 恢复** | Streak：鼓励持续点亮 | 恢复：肌肉需要休息 | 用户可能为保 streak 而过频训练 | 允许连续休息 2 天；月亮图标把休息合法化；无货币奖励降低过度训练动机 | Verified 规则 / Inferred 效果 |
| **大重量 vs 动作安全** | Ranks：奖励相对力量 | 安全：大重量/极限次数有受伤风险 | 用户可能为升等级冒险冲重量 | 不要求测 1RM（正常组即可）；85% 保护 + 平滑降低"一次冲顶"的收益；无"极限挑战"奖励 | Verified |
| **排名压力 vs 新手体验** | 百分位等级：天然有高低 | 新手：可能一开始就是 Iron | 新手挫败、被 Compare 打击 | 首次训练即可有等级；分性别 cohort；体重调整；85% 保护；停训不降级 | Verified 机制 / Inferred 体验 |
| **Global 解锁 vs 专注训练** | Global 需 ≥10 个有等级动作 | 用户可能只想练 2–3 个动作 | 专注训练者长期看不到 Global Rank | 官方 FAQ 明确引导"Train with variety"；动作/肌肉/肌群等级仍可用 | Verified |
| **阈值重校准 vs 公平感** | 社区整体进步 → 阈值上调 | 用户成绩进步却降级 | 用户不理解、觉得被惩罚 | 官方 FAQ 透明解释；"进步仍记录在历史中" | Verified |
| **社交曝光 vs 隐私/羞耻** | Feed/Compare 公开训练与 streak | 用户可能不想公开失败/重置 | streak 重置"好友会看到"可能带来羞耻 | 未发现隐私开关证据（Unknown） | Verified 表述 / Unknown 设置 |
| **记录灵活性 vs 数据有效性** | 需要当天记录（用户报告无法补录） | 用户忘记记录/没带手机 | 漏记 → streak 断、数据缺失 | 未发现补录/恢复机制（Unknown） | Observed（评论） |
| **个人节奏 vs 团队契约**（本轮新增） | 共享 Streak：要求每周各 2 天 | 个人 Streak：要求高频（可连休 2 天） | 两条 streak 并行时，用户可能为共享契约牺牲个人恢复节奏，或反之 | 共享版把门槛降到"每周 2 天"，明显低于个人版强度；两者并行存在本身即是缓冲（Inferred） | Verified（规则存在）/ Inferred（冲突） |
| **社交义务 vs 关系风险**（本轮新增） | 共享 Streak 把断签归因于"某人没练" | 好友关系 | 断签可能引发指责与关系摩擦（"是你害我们断了"） | 文案仅用 "as long as nobody misses"，未做责任归属设计；无证据显示有免责/宽限机制 | Verified 文案 / Unknown 机制 |
| **拉新强度 vs 成本控制**（本轮新增） | Guest Pass：赠 1 个月 PRO | 商业成本 | 无限领取将侵蚀订阅收入 | base32 六位码 + 单码单链 + 落地页声明 "No commitment and no automatic charge"；防刷规则未公开（Unknown） | Observed / Unknown 防刷 |

### 8.6 一次训练触发的数据变化总表

| 数据 | 是否立即变化 | 变化内容 | 证据 |
|---|---|---|---|
| 训练记录 | 是 | 新增一次训练（动作、组、重量、次数、时长） | Verified |
| PR | 是（若刷新） | 该动作个人最佳更新，触发庆祝 | Verified |
| Streak | 是 | 当天点亮；连续天数 +1（若昨天也训练或处于宽限内） | Verified / Inferred |
| 动作等级 | 是（训练结束展示） | 重算分数、平滑、保护、百分位 → 可能晋升/降级 | Verified |
| 肌肉/肌群/全局等级 | 是（随动作等级聚合） | 可能变化 | Verified（机制）/ Inferred（时序） |
| Stats | 是 | 周 workouts / sets / time / volume 累计 | Observed（截图 09） |
| Feed | 是 | 训练卡片发布（sets、PRs、volume） | Verified |
| Respects | 否（等待好友互动） | 好友可对训练/PR 致敬 | Observed |
| 年度回顾 | 否（年度） | 年度汇总 | Verified |
| 共享 Streak（若已绑定） | 否（按周结算） | 本周进度 +1；若本周双方各达 2 天则周达标 | Inferred（基于落地页文案） |
| 邀请归因（若来自落地页） | 否（注册时一次性） | 记录 `source/medium/campaign`（`racha`/`reto`/`pase`） | Observed |

### 8.7 Respects 机制的完整还原（本轮新增，Observed）

第一轮只把 Respects 记录为"点赞式计数"。本轮从首页分块 `CinematicHomePage-D98gMRWK.js` 中提取到其**完整交互实现**，可还原出比"点赞"更具体的设计。

#### 8.7.1 交互结构

```js
// 点击/触摸时生成飞出图标并回调
function Tn({ onRespect }) {
  const [flyers, setFlyers] = useState([]);
  const counter = useRef(0);
  const fire = (e) => {
    const box = e.currentTarget.getBoundingClientRect();
    const id = counter.current++;
    const tilt = (id % 2 ? 1 : -1) * (8 + id % 3 * 6);
    setFlyers(f => [...f.slice(-12), { id, x: e.clientX-box.left, y: e.clientY-box.top, tilt }]);
    onRespect();
  };
  const onPointerDown = e => e.pointerType === "mouse" && fire(e);
  const onTouch = e => e.nativeEvent.pointerType !== "mouse" && fire(e);
}
```

可提取的设计事实：

1. **每次点击都会在指针位置生成一个 respect 图标**，带随机倾斜（±8°、±14°、±20° 三档）与上抛动画——这是"手感"设计，不是计数逻辑。
2. **飞出图标同时存在的上限为 12 个**（`f.slice(-12)`），即连点时旧图标会被丢弃。这是防止 DOM 累积的性能约束，也暗示官方预期用户会**连点**（连点才是"鼓掌"的语义）。
3. **鼠标与触摸走了不同事件路径**（`pointerType === "mouse"` 判断），说明该交互对移动端单独优化过。
4. **自定义鼠标指针**：`url("...respectFill.svg") 13 12, pointer` —— 悬停在 respectable 区域时，光标会变成 respect 图标。这是把"点赞"变成**空间化动作**的细节设计（指针本身在提示"这里可以致敬"）。

#### 8.7.2 计数动画

```js
const F = { facing:.24, beats:[0,.42,.68], live:[.3,.9],
            gained: 544,
            notifications:[.36,.45,.52,.58,.63,.67,.71,.74],
            flyers: 30 };
// 计数从初始值滚动到 初始值+544
T = animate(i, [S, S + F.gained], { clamp:true })
M = [T, j] => Math.round(E + k).toLocaleString(locale)
```

- 演示中计数**从 feed 首条数据的 `respects` 值滚动增加 544**，并做 `toLocaleString` 千分位格式化（例如 `1,872`）。
- `flyers: 30` 是滚动动画期间依次飞出的图标总数；`notifications` 数组的 8 个时间点控制通知卡片**依次弹入**。
- 这些数字（544、30、8）都是**演示编排参数**，不是产品规则。

#### 8.7.3 通知文案样本（Observed，8 条完整枚举）

官方演示用的通知文案揭示了三类社交信号，这是理解其社交设计**最直接的材料**：

| # | 类型 | 文案（原文） | 设计意图 |
|---|---|---|---|
| 1 | Respects | "Mauro gave you their respects" — "on your bench PR" | 认可**具体成就**，非泛泛点赞 |
| 2 | 评论 | "Miguel commented" — "「Beast. Next week, 90.」" | 评论带**下次目标**，把社交反馈变成训练承诺 |
| 3 | Respects | "Diego gave you their respects" — "on your bench PR" | 同上 |
| 4 | Respects | "Miguel gave you their respects" — "on your bench PR" | 同上 |
| 5 | 评论 | "Diego commented" — "「Teach me that bench.」" | 把强者变成**可求教对象**，制造地位感 |
| 6 | 状态 | "Mauro trained today" — "Legs · 1h 05m" | **训练状态可见性**（谁今天练了） |
| 7 | 状态 | "3 friends training" — "right now" | **实时在场感**（正在练的人数） |
| 8 | Respects | "+24 respects" — "on your bench PR" | **聚合计数**（一次告诉你累计获得多少） |

值得注意的三点设计选择：

- **8 条通知中有 4 条是 Respects**，且全部锚定到**同一个具体 PR**（"on your bench PR"）。这说明 Respects 的语义是"针对某次具体表现"，而非"针对人"。这与一般社交产品的"点赞用户"模型不同——**它奖励的是一次具体的力量表达**，天然与 Ranks 系统对齐。
- **评论内容自带进阶目标**（"Next week, 90."）与**求教姿态**（"Teach me that bench."），说明官方在文案层面刻意营造"训练伙伴"关系，而非"观众"关系。
- **"3 friends training · right now"** 是唯一带实时性的信号，承担"现在就去练"的即时召唤功能。

#### 8.7.4 Feed 演示数据结构（Observed，非真实用户）

```js
rh = [
  { name:"diegomoreno",  rank:"diamond",  hours:1, time:"1h 12min", sets:22, volume:12430, streak:48,  respects:1872, comments:35 },
  { name:"maurobotanes", rank:"champion", hours:3, time:"1h 05min", sets:19, volume:18920, streak:104, respects:964,  comments:21 },
  { name:"miguelortiz",  rank:"emerald",  hours:5, time:"58min",    sets:16, volume:9870,  streak:23,  respects:512,  comments:9  }
]
```

这张表本身是假数据，但它**暴露了官方认为一张训练卡片应该携带哪些字段**：等级（rank）、距今时长、训练时长、组数、总容量、streak、respects 数、评论数。**8 个字段中 4 个是游戏化指标**（rank / streak / respects / comments），只有 3 个是训练本身（time / sets / volume）。这是一个清晰的信号：Symmetry 认为**训练卡片的社交价值主要来自游戏化上下文**，而非训练细节。

### 8.8 三条增长落地页：Guest Pass / 挑战邀请 / 共享 Streak（本轮新增，Verified）

本轮在主包路由表中发现三组此前未记录的**独立邀请落地页**，它们构成 Symmetry 的社交增长闭环。三者的 code 规则、归因参数与文案各不相同，说明是三个**独立设计的产品化邀请机制**，而非同一功能的别名。

| 落地页 | 路由 | Code 规则 | 归因参数 | 核心承诺 |
|---|---|---|---|---|
| **Guest Pass** | `/pase/:code` | `^[23456789ABCDEFGHJKMNPQRSTVWXYZ]{6}$`（Crockford 风格 base32，**排除易混字符 0/1/I/O/U**） | `source:"referral", medium:"pase", campaign:"pase"` | **1 个月 PRO 免费** |
| **挑战邀请** | `/reto/:code` | `^[A-Za-z0-9]{4,32}$` | `source:"reto", medium:"reto", campaign:"reto_invite"` | 加入一个挑战 |
| **共享 Streak** | `/racha/:code` | `^[A-Za-z0-9_]{1,50}$` | `source:"referral", medium:"racha", campaign:"racha"` | 与邀请人共享 streak |

**（1）Guest Pass 的完整设计（最值得借鉴的一个）**

英文文案（Verified）：

> 标题：**"1 month of Symmetry PRO, free"**
> 个性化标题：`"{name} gave you 1 month of Symmetry PRO"`
> 正文："Download the app and create your account: **the month turns on by itself.**"
> 代码标签："Your code"；来源标签：`"From {name}"`；提示："If the app asks for it, type it in."
> 三步说明：
> 1. "**Your PRO month starts**" — "The moment you create your account, for free."
> 2. "**Train at your own pace**" — "With a plan built around you from day one."
> 3. "**Decide whether to stay**" — "**No commitment and no automatic charge.**"

设计要点（这是本报告认为**最可直接复用**的增长设计）：

- **零摩擦激活**："the month turns on by itself" —— 不需要输入兑换码、不需要找入口，注册即生效。兑换码只是**兜底**（"if the app asks for it"）。
- **明确消除付费恐惧**：第三步专门写 "No commitment and no automatic charge"，直接回应"免费试用后偷偷扣费"这一用户最大疑虑。
- **个性化来源**：标题与 `From {name}` 让邀请带上具体的人，而非"某平台送你的福利"。
- **名称安全处理**：代码中有 `k(t)` 函数对邀请人姓名做清洗——移除 Unicode 格式字符（`\p{Cf}`）、移除花括号、把控制字符/行分隔符替换为空格、**只取第一个词**、最多 **20 个字符**。这是一个很小的细节，但说明官方对**用户可控文本注入到页面**做了防护（Observed）。
- **code 字符集选择**：排除了 `0/O/1/I/U`，说明这个码可能被**人工抄写**（打印、口述），而非仅靠链接点击。这是一个成熟的产品细节。

**（2）挑战邀请（Reto）**

英文文案（Verified）：

> 标题：**"You're invited to a challenge"**
> 正文："Download Symmetry and create your account. **Then open this link again to join the challenge.**"

关键差异：这个落地页**要求用户回到链接**（"open this link again"），即采用"先装 App 再回跳"的两步流程，而非 Guest Pass 的"注册即生效"。这说明**挑战的参与需要 App 内的账号身份**，不能仅靠注册自动完成。

**（3）共享 Streak（Racha）**

详见 7.1.1c。此处补充其增长属性：它同时承担**社交契约**与**拉新**两个功能，且归因参数用 `referral / racha`（与 Guest Pass 同为 referral 系），而挑战用 `reto / reto_invite`（独立系）。**归因体系的差异暗示官方把"邀请朋友"（referral）与"参加挑战"（challenge）视为两条不同的增长漏斗**，分别度量。

**（4）三者的组合逻辑（Inferred）**

```mermaid
flowchart LR
    U["现有用户"] --> G["Guest Pass<br/>送 1 个月 PRO<br/>（最强激励，成本最高）"]
    U --> R["挑战邀请<br/>/reto/:code"]
    U --> S["共享 Streak<br/>/racha/:code<br/>（最低门槛：每周 2 天）"]
    G --> N["新用户注册<br/>PRO 自动生效"]
    R --> N2["新用户注册<br/>需回跳链接加入"]
    S --> N3["新用户注册<br/>自动进入共享 streak"]
    N --> L["留存：训练 → Ranks → Streak"]
    N2 --> L
    N3 --> L
    L --> U
```

> 三种机制的**激励强度与门槛呈反比**：Guest Pass 给最大利益（1 个月 PRO）但成本最高；共享 Streak 几乎零成本但只要求每周 2 天。官方用**不同强度的钩子覆盖不同关系强度的邀请场景**——这是值得借鉴的分层增长设计（Inferred）。

---

## 9. 用户成长生命周期分析

> **重要声明**：Symmetry 官方没有公开"用户生命周期"数据，本章是基于其已验证机制（首次定级、PR、Streak、四层等级、Global 10 动作解锁、Symmetric Top 1%、85% 保护、停训不降级、年度回顾、Compare、Respects）做的**产品行为推演（Inferred）**，不是 Symmetry 已验证的用户旅程。每个阶段标注所锚定的机制。

### 9.1 生命周期总览图

```mermaid
flowchart LR
    D1["第 1 天<br/>首次训练 · 首个等级<br/>Streak = 1"] --> D7["第 7 天<br/>Streak 周连续性<br/>首批 PR"]
    D7 --> D30["第 30 天<br/>动作等级密集变化<br/>肌肉等级成形"]
    D30 --> D90["第 90 天<br/>多动作覆盖<br/>Global Rank 解锁窗口"]
    D90 --> D180["第 180 天<br/>肌群等级分化<br/>社交对比活跃"]
    D180 --> D365["第 365 天<br/>年度回顾<br/>长期等级与身份"]
```

### 9.2 五类用户 × 六个时间点（推演矩阵）

> 单元格内容为"该阶段用户**可能**看到的进度、反馈、提示与风险"；括号内为锚定的机制。

| 用户类型 | 第 1 天 | 第 7 天 | 第 30 天 | 第 90 天 | 第 180 天 | 第 365 天 |
|---|---|---|---|---|---|---|
| **新手用户** | 完成首次训练；资料完整且动作有数据 → 可能直接获得首个动作等级（Verified 机制）；Streak=1；首次 PR 可能出现 | Streak 约 7 天（若未中断）；1–2 个动作等级变化；开始理解"肌肉/肌群"层级 | 多个动作有等级；首个肌肉等级成形；可能首次经历"降级/持平"（阈值或表现） | 若训练多样化，接近 10 个有等级动作 → Global Rank 解锁（Verified 条件） | 肌群等级分化（强弱项可见）；Compare 可能显示落后 | 年度回顾；长期等级；身份从"新手"转为"训练者"（Inferred） |
| **坚持训练用户** | 首次训练；可能初始等级不高 | Streak 7；首批 PR | Streak 30；PR 频率高；动作等级稳定上升 | Streak 90；肌肉等级明显；Global 解锁 | Streak 180；Best streak 刷新；肌群等级提升 | Streak 365（若未中断）；年度回顾；Symmetric 仍遥远 |
| **高水平用户** | 首次训练可能直接获得较高等级（Verified："first session rank"） | 动作等级较高；晋升速度慢；PR 间隔变长 | 高等级动作多；开始关注弱项肌肉与 Global | Global 等级较高（如 Diamond/Champion）；Compare 领先 | 晋升依赖细节（体重、次数、动作变式）；阈值重校准风险 | 可能接近 Symmetric（Top 1%）；"守住它"的压力（Verified 表述） |
| **停训用户** | —（假设已停训一段时间后回归） | 回归首周：Streak 从 1 开始；Ranks 未降（Verified：停训不降级） | 重建习惯；85% 保护使首次训练不至于掉级 | 恢复训练量；PR 可能重新出现 | 等级逐步回升 | 年度回顾中"中断与回归"成为叙事（Inferred） |
| **社交型用户** | 完成首次训练 → 训练卡片进入 feed（Verified）；获得首批 Respects（Observed 机制） | 关注好友；查看 Compare；被好友 Respects 激励 | 活跃于 feed；Compare 肌肉热力图对比；Streak 可见性 | 组织/参与好友互动；以 Compare 领先为目标 | 社交关系稳定；Respects 累积 | 年度回顾分享；社交身份（Inferred） |

### 9.3 分用户详细描述（含锚定机制与风险）

#### 9.3.1 新手用户

- **第 1 天**：完成首次训练（可能由 Smart Plan 引导）。若资料完整且动作有足够社区数据，训练结束可能出现 "New ranks" 与首个徽章（Verified 机制）。Streak = 1，首页火焰显示 1。**心理点**：把首次正反馈提前到第一天，降低"看不到成果就放弃"的风险（Inferred）。
- **第 7 天**：若保持训练，Streak 约 7；开始出现首批 PR；动作等级可能从 Iron 升到 Bronze（取决于表现）。**风险**：若首次定级较低（Iron I），且看到 Compare 中好友高等级，可能产生挫败（Inferred）。
- **第 30 天**：多个动作有等级，肌肉等级开始成形；可能首次遇到"练了但等级没变"（因为百分位阈值或平滑），需要 AI 教练/文案解释（Inferred）。
- **第 90 天**：若训练覆盖 ≥10 个有等级动作，Global Rank 解锁（Verified 条件）；用户第一次看到"全身等级"与肌肉热力图（Observed UI）。
- **第 180 天**：肌群强弱分化明显（例如腿强胸弱）；Compare 与 Respects 成为社交反馈；可能经历第一次阈值重校准导致的降级（Verified 可能性）。
- **第 365 天**：年度回顾（Verified 功能）；长期等级成为身份标签（Inferred）。

#### 9.3.2 坚持训练用户

- 核心驱动：**Streak 的连续性 + PR 的高频刷新 + 等级细粒度晋升（25 档）**。
- 第 7–30 天：PR 频率最高（新手期线性进步快）；每次训练可能刷新多个动作的 PR（Verified 机制：PR 自动检测）。
- 第 90–180 天：PR 间隔拉长，激励重心从"PR"转向"等级/肌群等级/Global"；Streak 成为主要日常锚点（Inferred）。
- 第 365 天：年度回顾、Best streak、Days trained 提供长期身份；若 Streak 曾中断，Best streak 仍保留（Observed UI 结构）降低"全盘皆输"感。
- **风险**：为保 Streak 而过频训练（见第 7.4.3、10 节）。

#### 9.3.3 高水平用户

- 第 1 天：可能直接获得较高等级（Verified："first session rank"）；这缩短了"从零开始"的挫败期。
- 第 7–30 天：晋升速度明显慢于新手（百分位边际递减）；PR 间隔变长；需要更精细的进步（重量 +2.5 kg、次数 +1、体重变化）。
- 第 90–180 天：Global Rank 与 Compare 成为主要比较维度；弱项肌肉成为训练重点（官方："so at a glance you know what's ahead and what you've been neglecting"，Verified 设计意图）。
- 第 365 天：可能接近 Symmetric（Top 1%）；官方明确"游戏变成守住它"（Verified）；阈值重校准可能让高水平用户"进步却降级"（Verified 风险）。**缺少**：全球排行榜（代码层扫描 `leaderboard`/`ranking` 全为 0，Verified 不存在）、世界排名（官网仅称规划中）。**但并非全无新鲜感机制**：共享 Streak（每周 2 天，低门槛）与挑战邀请（`/reto/:code`）可提供社交型长期目标，只是其结算规则未公开（Unknown）。

#### 9.3.4 停训用户

- 停训期间：Streak 在连续休息第 3 天重置（Verified）；Ranks **不降级**（Verified："time off training won't lower your rank"）。
- 回归首日：Streak 从 1 开始；Best streak 与 Days trained 保留（Observed UI 结构）；85% 历史分数保护仍在（Verified 机制），首次训练不会因表现下滑而大幅掉级（Inferred 效果）。
- 第 7–30 天：重建习惯；PR 可能因"回归红利"重新出现（Inferred）；若体重变化，分数会按新体重重算（Verified）。
- 第 90–365 天：逐步恢复等级；年度回顾可能呈现"中断—回归"叙事（Inferred）。
- **风险**：Streak 重置的"归零感" + 没有 freeze/repair 机制（Unknown/未发现）可能让部分用户回归后不愿再看 Streak 页（Inferred）；官方对停训用户没有专门的"回归任务"或"欢迎回来"机制证据（Unknown）。

#### 9.3.5 社交型用户

- 第 1 天：训练卡片进入 feed（Verified："the moment you finish"）；可能获得首批 Respects（Observed 机制）。
- 第 7–30 天：关注好友、查看 Compare（Observed 截图 03）；肌肉热力图对比成为话题；Respects 计数成为社交货币。
- 第 90–180 天：Compare 的"皇冠"（领先者）与肌肉热力图成为竞争焦点；Feed 的 Following / For you 双流（Observed）提供内容消费。
- 第 365 天：年度回顾可分享（Verified）；Followers/Following 关系沉淀（Observed）。
- **风险**：Compare 直接对比肌肉等级可能放大挫败（Inferred）；官方未提供"隐藏等级/私密训练"的开关证据（Unknown）。

---

## 10. 产品优点与缺点

### 10.1 优点（逐条给出原因与证据）

| # | 优点 | 为什么好（机制原因） | 证据 |
|---|---|---|---|
| 1 | **相对力量百分位等级，公平且可长期比较** | 按性别分队列、按体重做异速缩放、按动作单独统计，使不同体型的人在同一标尺上比较；百分位天然有稀缺性（Symmetric 永远 Top 1%），不会"人人满级" | Verified |
| 2 | **四层聚合（动作→肌肉→肌群→全局）** | 既给即时反馈（动作），又给诊断价值（哪块弱）与长期目标（全局）；"至少 10 个有等级动作"防止单动作代表全身 | Verified |
| 3 | **保护机制降低流失** | 85% 历史分数下限、晋升后坏日子保护、停训不降级，直接缓解"一次失误/停训就掉级"的挫败；官方称停训不降级是"最受用户欢迎的改动" | Verified |
| 4 | **持续表现平滑，抑制单次爆发** | "recent sessions count more than a single spike"；单次超常发挥不能大幅跳级，鼓励稳定训练而非赌一次极限 | Verified（原则） |
| 5 | **动作计分家族适配不同训练类型** | 外部负重、自重、高次自重、计时四类分别计分；自重动作"加负重上调、辅助下调"，让居家/自重用户也能获得等级 | Verified |
| 6 | **数据诚实：最小样本 + 异常过滤** | "We'd rather give you no rank than an invented one." 冷门动作没有足够数据就不发布等级，避免用不可靠样本误导用户 | Verified |
| 7 | **不发行货币，避免奖励通胀与刷分** | 没有 XP/金币/商店，就没有"刷无意义训练换积分"的套利空间；激励来自能力、习惯、社交与身份 | Verified（无 XP）/ Inferred（效果） |
| 8 | **社交设计轻量但有效** | Respects（致敬）、Feed（训练即发布）、Compare（好友对比）把训练变成社交内容；官方文案把"PR 后的 friend's respects"定位为强激励 | Verified / Observed |
| 9 | **透明沟通** | Ranks 页用整页解释机制、FAQ 主动承认"阈值重校准可能导致进步却降级"、"停训不降级"，减少黑箱感 | Verified |
| 10 | **长期身份叙事** | 年度回顾（"Your 2026 on Symmetry"）、Best streak、Days trained 把长期投入打包成可分享的身份故事 | Verified / Observed |

### 10.2 缺点（逐条给出原因与证据）

| # | 缺点 | 为什么是问题（机制原因） | 证据 |
|---|---|---|---|
| 1 | **公式与阈值不透明** | 官方明确"不公开配方"；用户无法理解"为什么我进步了却降级"（官方承认阈值重校准会导致此现象），容易产生不信任 | Verified |
| 2 | **百分位依赖社区样本，冷门动作无等级** | "We only publish ranks when there's enough data"；练冷门动作的用户可能长期看不到等级反馈；新动作/小群体（如女性某些动作）样本更少 | Verified |
| 3 | **新手可能受挫** | 初始等级可能很低（Iron I），Compare 直接对比肌肉热力图；虽然分性别与体重调整，但"相对力量"对体重较大者、年长者、初学者仍可能不友好 | Verified（机制）/ Inferred（体验） |
| 4 | **Streak 可能诱导过度训练** | Streak 只检查"是否训练"，不区分强度、不强制恢复；长 streak 用户的损失厌恶可能压过恢复需求；没有 freeze/repair 机制证据 | Verified（规则）/ Inferred（风险） |
| 5 | **Streak 重置的"归零"打击** | 连续 3 天未训练即重置；没有冻结/恢复机制证据；对出差、生病用户不友好；"好友会看到"可能带来羞耻 | Verified（规则与可见性）/ Unknown（恢复机制） |
| 6 | **缺少独立成就层，长期目标结构仍偏单一** | 除 Ranks 与 Streak 外，**没有**结构化的成就/徽章墙/任务/赛季；虽有挑战邀请（`/reto/:code`）与共享 Streak（`/racha/:code`），但两者都是**社交入口**而非**个人目标系统**——规则层（时长、目标、结算、奖励）完全未公开，且代码层无排行榜（`leaderboard`/`ranking` 全为 0）。PR 仍是随机出现 | Verified（无成就系统、无排行榜）/ Verified（挑战入口存在）/ Inferred（体验） |
| 7 | **记录灵活性不足（用户反馈）** | 用户报告无法事后补录过去日期的训练、必须勾选组才计入；忘记记录可能导致 Streak 断裂与数据缺失 | Observed（Google Play 评论） |
| 8 | **社交比较压力** | Compare 直接对比肌肉等级与热力图；Feed 公开训练与 Streak 重置；缺少隐私/隐藏开关证据 | Observed / Unknown（隐私设置） |
| 9 | **对"偏好收集/成长"的用户激励不足** | 没有 XP、没有可解锁装饰、没有收集要素；对习惯"升级打怪"的用户，Ranks 的百分位反馈可能不够"即时/密集" | Verified（无 XP）/ Inferred（用户偏好） |
| 10 | **阈值重校准的手动性与不透明性** | 官方说阈值"在需要时手动重校准"；用户无法预知何时发生、幅度多大；"进步却降级"即使有解释，仍可能伤害信任 | Verified |
| 11 | **训练质量与 Streak 脱节** | Ranks 关联质量（重量×次数），但 Streak 只关联"是否训练"；可能出现"为保 streak 做极轻量训练"或"忽略恢复"的行为 | Inferred（基于规则） |
| 12 | **缺少年龄/训练年限等分层证据** | 官方只确认性别与体重调整；年龄、训练年限、伤病史是否分层未知；年长用户可能被与年轻用户同队列比较 | Unknown |

### 10.3 总评

Symmetry 的游戏化是**"专业主义 + 轻社交"**路线：用相对力量百分位等级（Ranks）承担"能力表达"，用 Streak 承担"习惯维持"，用 PR / Respects / Compare / 年度回顾承担"里程碑与身份"。它刻意不发行 XP 与货币，避免了奖励通胀与刷分，但也牺牲了"收集/成长"型用户的即时爽感，并留下了 Streak 与恢复之间的张力、阈值不透明、冷门动作无等级等可改进点。

---

## 11. 对我自己的健身应用的设计启示

> 本章是**独立的产品设计分析**，不是照抄 Symmetry。原则：提取可复用的设计思想（相对力量、分层聚合、保护机制、一致性平滑、恢复友好），修正其不足（不透明、Streak 与恢复脱节、缺成就层、缺即时反馈密度）。所有数值建议均为**设计示例**，需用自有产品数据校准。

### 11.1 四个系统的设计建议

#### 11.1.1 Ranks：如何让用户直观感受到力量和身体能力的进步

| 设计要点 | 具体建议 | 借鉴 / 改进 |
|---|---|---|
| 用相对力量而非绝对重量 | 分数 = f(重量, 次数) / 体重^α；按性别、动作建立独立队列；α 用异速生长指数（如 0.67）而非简单线性除体重 | 借鉴 Symmetry（Verified 其使用 allometric scaling） |
| 百分位等级 | 等级 = 社区百分位区间；最高等级只给 Top 1%；每级 3 档（I/II/III）制造细粒度晋升 | 借鉴；但**公开阈值表**（至少公布每级对应的百分位区间），降低黑箱感（改进） |
| 四层聚合 | 动作 → 肌肉 → 肌群 → 全身；肌肉层按训练组数加权；全身层需 ≥N 个有等级动作（建议 8–10 个）并覆盖主要肌群 | 借鉴；建议把"解锁条件"写成可见的任务清单（如"再完成 2 个动作的等级即可解锁全身等级"），把门槛变成目标（改进） |
| 动作计分家族 | 外部负重、自重、高次自重、计时四类分别计分；自重动作"加负上调、辅助下调" | 借鉴 |
| 不要求测 1RM | 用正常训练组估算（如 Epley/Baechle 风格），并在 UI 标注"估算" | 借鉴 |
| 保护机制 | 历史分数 85% 下限；晋升后坏训练日保护；停训不降级 | 借鉴；建议增加"保护说明"文案（"这次没掉分，因为历史保护生效"），让保护被感知（改进） |
| 一致性平滑 | 近期训练权重更高（如 EMA λ=0.7 或近 6–8 次加权平均） | 借鉴；建议向用户展示"持续分 vs 单次分"两条线，解释为何一次爆发没有跳级（改进） |
| 进步可视化 | 每个动作显示"距离下一档还差 X%"（基于当前百分位与下一阈值） | 改进（Symmetry 是否有此进度条 Unknown） |
| 公平分层 | 性别、体重必分层；建议增加**训练年限/年龄**可选分层（新手与新手比、资深与资深比） | 改进（Symmetry 只确认性别与体重） |
| 反偏科 | Global 需覆盖 ≥N 个动作 + 各肌群有最低覆盖；未训练肌群按低分计入 | 借鉴 + 明确规则（改进） |

#### 11.1.2 XP / Rewards：如何让每次训练都产生积极反馈

| 设计要点 | 具体建议 | 理由 |
|---|---|---|
| 若做 XP，必须与力量等级解耦 | XP = 参与/成长值，只用于等级称号、解锁与进度条，**不决定力量等级** | 避免"刷 XP 就能升力量等级"的荒谬（参考 Symmetry 无 XP 的纯粹性） |
| 即时反馈四件套 | 每次训练结束：① 训练完成卡（时长/组数/容量）② PR 庆祝 ③ 等级变化（若有）④ Streak 点亮 | 覆盖即时—短期—长期；参考 Symmetry 的反馈组合 |
| XP 与质量挂钩 | XP = 基础完成分 + 有效组系数 + PR 加分 + 计划完成加分 + 恢复行为加分；设每日/每周上限 | 防止"刷无意义训练"；参考用户第 4.4 节问题 |
| 设上限与递减 | 每日有效组上限（如 20 有效组后 XP 递减 50%）；每周上限；重复低质量组不计 | 控制通胀与刷量 |
| 不做货币/商店 | 或只做"无购买力的装饰解锁"；避免奖励通胀 | 借鉴 Symmetry 的无货币设计 |
| 社交认可 | Respects/点赞、好友对比、动态流；可加"本周最稳定训练者"等轻量荣誉 | 借鉴 Symmetry 的 Respects / Compare / Feed |

#### 11.1.3 Achievements：如何建立短期、中期和长期目标

| 时间尺度 | 成就类型 | 示例（设计建议） | 触发 |
|---|---|---|---|
| 短期（天—周） | 首次与起步 | 首次训练、首次记录 3 个动作、首个 PR、首个 Streak 周 | 自动解锁，进度可见 |
| 短期 | 训练质量 | 本周完成计划 3/3、连续 2 周渐进超负荷、单次训练 3 个 PR | 自动 |
| 中期（月—季） | 力量里程碑 | 动作等级达到 Silver/Gold、首次解锁 Global Rank、肌肉等级达到某档 | 自动 |
| 中期 | 一致性 | Streak 7 / 30 / 90 天、Best streak 刷新、月度训练 12 次 | 自动 |
| 中期 | 平衡 | 6 大肌群全部达到 Bronze 以上、弱项肌肉提升 1 档 | 自动 |
| 长期（半年—年） | 身份 | 年度训练回顾、全年 150 次训练、Symmetric 前 1%、年度最佳进步 | 自动/年度 |
| 隐藏（可选） | 探索 | "在 3 个不同城市/健身房训练"、"尝试 10 个新动作"、"连续 4 周记录恢复日" | 解锁后揭示 |
| 稀有 | 荣誉 | 前 1%、前 5%、社区贡献（如完成 100 次 Respects 给予他人） | 自动 |

设计原则：**成就只做"里程碑"，不重复 Rank 的"能力等级"**；成就提供"完成度"（收集感），Rank 提供"能力位置"（比较感）；成就进度可见、可回溯；不做"每日登录"类无意义成就。

#### 11.1.4 Streaks：如何培养长期规律训练习惯

| 设计要点 | 具体建议 | 理由 |
|---|---|---|
| 承认恢复 | 保留"最多连续休息 2 天"或引入"每周 2 个恢复日（rest token）"；休息日主动记录恢复行为（拉伸/睡眠/步行）可保持"恢复链" | 避免鼓励过度训练；借鉴 Symmetry 的 2 天宽限与月亮图标 |
| 区分训练日与恢复日 | 训练日 = 有效训练（≥1 个动作、≥2 组且勾选完成）；恢复日 = 主动恢复记录 | 比 Symmetry 更明确"有效训练"（Symmetry 该阈值 Unknown） |
| 周达标替代日连击（可选） | 例如"每周 3 次训练"即保持"周达标 Streak"；日连击作为进阶展示 | 更符合健身 3–5 次/周的现实；避免"为保 streak 每天练" |
| 冻结/修复 | 每月 1 次 freeze（如生病/出差），或通过"补记"修复（需审核）；Best streak 永久保留 | 改进 Symmetry 无 freeze 的不足 |
| 防过度训练 | 当用户连续训练 ≥6 天或周训练量超过个人历史 150% 时，提示恢复；不把"每天训练"作为荣誉 | 改进 Streak 与恢复的张力 |
| 社交可见性可选 | 默认好友可见，但提供"仅自己可见"开关 | 改进隐私与羞耻风险（Symmetry 隐私开关 Unknown） |
| 时区明确 | 以用户本地时区为准；跨时区旅行时给出"今日已按当地时间计算"提示 | 消除 Unknown 风险 |
| **双层 Streak：个人高频 + 共享低门槛**（本轮新增，借鉴 Symmetry） | 同时提供两条 streak：（a）**个人 Streak** —— 每日/隔日，宽限 2 天，用于高频用户；（b）**伙伴/团队 Streak** —— 每人每周 2 天，只要全员达标即不断，用于社交绑定 | Symmetry 已验证存在这两条并行产品线（`/racha/:code`）。**关键洞察**：同一个心理机制（损失厌恶 + 社会契约），用**两种强度**覆盖两个人群——高频者怕断签、低频者怕拖累队友。若只做高频版，低频用户会被直接劝退 |
| **共享 Streak 必须显式定义归责与退出**（本轮新增，改进 Symmetry 不足） | 断签时明确"因谁未达 2 天"；提供"退出契约"入口；建议加 1 周宽限（而非立即清零）；不把断签做成对好友的公开羞辱 | Symmetry 文案只有 "as long as nobody misses"，**未定义归责、退出、宽限**（见 13.6 的 44a–44i）。这是共享机制最大的产品风险点：断签会从"我的失败"升级为"我们的失败"，社交压力倍增但责任模糊 |
| **共享 Streak 不计入个人 Best streak**（本轮新增，设计建议） | 两条 streak 的最佳记录分开统计 | 避免"低门槛的共享达标"稀释"个人连续天数"的含金量；Symmetry 是否合并计算为 Unknown（见 44d） |

### 11.2 对用户 10 个重点问题的回答

| # | 问题 | 建议回答 |
|---|---|---|
| 1 | 四套机制如何共存而不复杂重复？ | **分工**：Rank = 能力位置（相对力量百分位）；XP = 参与/成长（可选，只做进度与解锁）；Achievement = 里程碑（完成度）；Streak = 习惯（一致性）。共享同一份训练数据，但**各自只回答一个问题**；UI 上分层展示（首页=Streak+今日训练；Ranks 页=能力；成就页=里程碑；个人页=身份） |
| 2 | 是否需要两个等级体系（力量等级 + 用户经验等级）？ | **可选，但必须解耦**：力量等级（Rank）由表现决定；经验等级（XP Level）由参与与质量决定，只给称号/装饰/解锁，**不影响力量等级**。若团队资源有限，优先做力量等级 + 成就，XP 可后置（Symmetry 证明无 XP 也能成立） |
| 3 | 是否应让训练质量比数量获得更高权重？ | **是**。等级分数只看重量×次数/自重/时长；组数只在肌肉聚合时作为权重；XP 若存在，设"有效组系数"与递减上限；Streak 至少要求"有效训练"而非"打开 App" |
| 4 | 是否需要全身综合等级？ | **需要，但要有解锁门槛**（如 ≥8–10 个有等级动作 + 覆盖主要肌群），否则会鼓励偏科；全身等级的作用是"引导全面发展"，不是"替代局部等级" |
| 5 | 如何照顾不同性别、体重、训练经验的用户？ | 性别分队列、体重做异速缩放是基础；建议增加训练年限分层（新手/中级/高级）与年龄分组（可选）；初始定级用首次表现，避免"人人从 Iron I 开始"的挫败 |
| 6 | 如何避免高手与新手不公平竞争？ | 分队列（性别、体重、训练年限）；Compare 只与同队列好友比；新手保护期（前 4 周不参与公开对比或显示"成长中"）；展示"个人进步"与"百分位"双维度，不只展示排名 |
| 7 | 如何避免用户通过无效训练刷积分？ | 无货币最彻底；若有 XP：有效组定义 + 每日/每周上限 + 质量系数 + 递减 + 异常检测（重量/次数突变、极短间隔、重复组）；等级分数不接受"只记组数不记重量"的刷法；Streak 要求有效训练 |
| 8 | 如何将 AI 教练与游戏化体系结合？ | 见 11.3：AI 读取同一份训练数据，负责"解释、预测、建议、预警、调整"，把冷冰冰的等级变化翻译成"为什么"和"下一步" |
| 9 | AI 是否应根据个人进步情况动态调整挑战？ | **是**：基于个人历史（而非固定标准）设定下周目标（重量 +2.5 kg、次数 +1、周组数 +10%），并考虑恢复（连续训练天数、周容量突增、睡眠/自评恢复）；挑战应"略高于当前能力但可达成"（渐进超负荷原则） |
| 10 | 如何在激励的同时保护恢复与健康？ | Streak 允许休息日/恢复日；过度训练预警（周容量突增 >30–50%、连续训练 ≥6 天）；恢复行为计入 XP/成就；不设"每天必须训练"的荣誉；AI 主动建议休息；把"恢复"做成可见的正向行为，而不是失败 |

### 11.3 AI 教练可以扮演的七个角色

| 角色 | 做什么 | 示例话术（设计示例） | 数据基础 |
|---|---|---|---|
| **解释者** | 解释等级变化原因（分数、百分位、阈值、体重变化） | "你的卧推从 Silver III 升到 Gold I：本次 82.5 kg×6 使估算 1RM 提高 3.1%，在男性卧推队列中进入前 28%。" | 动作分数、历史、百分位 |
| **预测者** | 预测下一个可能达成的成就/等级 | "按当前进步速度，再 2 次卧推训练可达到 Gold II；若本周完成 3 次训练，将解锁 30 天 Streak。" | 趋势、阈值、Streak |
| **推荐者** | 推荐下一阶段训练目标 | "下周卧推尝试 85 kg×5 或 82.5 kg×7；腿举保持当前重量，增加 1 组。" | 渐进超负荷模型 |
| **监测者** | 发现训练量不足或过量 | "你本周胸部有效组 6 组，低于维持所需；小腿 0 组，已连续 3 周未训练。" / "你本周总容量比上周高 62%，建议明天安排恢复日。" | 周容量、肌群组数 |
| **调整者** | 根据个人能力动态调整挑战 | "你已连续 3 次完成目标次数，下一档重量 +2.5 kg；若失败则回退并累积次数。" | 个人历史、成功率 |
| **提醒者** | Streak 即将中断时提醒（有节制） | "今天是连续休息第 2 天，明天若未训练 Streak 将重置；今晚 20 分钟轻量训练即可保持。" | Streak 状态、时区 |
| **叙事者** | 解释"为什么你进步了"，而不只显示数字 | "过去 4 周你深蹲 +7.5 kg，主要来自每周 2 次下肢训练与渐进超负荷；你的腿举相对力量进入前 35%。" | 训练记录、归因分析 |

> 关键原则：AI 的解释必须**基于真实数据与可解释规则**，不能编造"算法说"；对不确定的推断（如"再 2 次可达到 Gold II"）要标注为预测而非保证。

---

## 12. 推荐的游戏化系统方案

> 以下两套方案均为**独立设计建议**，不是 Symmetry 的现有功能。方案中的数值为设计示例，需用自有产品数据校准。

### 12.1 方案 A：双轨制 —— "力量等级（Rank）+ 质量成长值（Quality XP）+ 里程碑徽章 + 弹性 Streak"

#### 12.1.1 设计目标

- 保留 Symmetry 的"相对力量百分位等级"作为能力表达；
- 用 **Quality XP** 解决"每次训练都要有积极反馈"的问题，但把 XP 严格限定为"参与/成长"，与力量等级解耦；
- 用**里程碑徽章**覆盖短中长期目标；
- 用**弹性 Streak** 保护恢复。

#### 12.1.2 系统组成

```mermaid
flowchart TB
    TR["训练记录（单一数据源）"] --> R["力量等级 Rank<br/>相对力量 · 百分位 · 四层聚合"]
    TR --> X["Quality XP<br/>参与/成长值（不影响 Rank）"]
    TR --> A["里程碑徽章<br/>短期/中期/长期/隐藏"]
    TR --> S["弹性 Streak<br/>训练日/恢复日/冻结"]
    R --> P["个人主页 / 对比"]
    X --> L["成长等级（称号/解锁）"]
    A --> P
    S --> P
    AI["AI 教练"] --> TR
    AI --> R
    AI --> X
    AI --> A
    AI --> S
```

#### 12.1.3 Quality XP 规则（设计示例）

| XP 来源 | 计算方式（示例） | 上限 / 限制 | 目的 |
|---|---|---|---|
| 完成一次训练 | +20 XP | 每日 1 次 | 鼓励完成 |
| 有效组 | 每有效组 +2 XP（需勾选完成、重量/次数合理） | 每日前 20 组全额，之后 ×0.5；每周 100 组封顶 | 奖励质量而非数量 |
| PR | 每个 PR +15 XP | 每动作每周最多 2 个 PR 计分 | 奖励突破 |
| 完成计划 | 按计划完成全部动作 +15 XP | 每日 1 次 | 奖励执行 |
| 周目标（如 3 次训练） | +50 XP | 每周 1 次 | 奖励规律 |
| 恢复行为 | 主动记录恢复日（拉伸/睡眠/步行）+5 XP | 每周最多 3 次 | 奖励恢复 |
| 社交认可（被 Respects） | 每个 Respects +1 XP | 每日最多 10 XP | 奖励社交，但防刷 |
| 完善资料/首次定级 | 一次性 +30 XP | 仅一次 | 引导 onboarding |

- **反刷分**：XP 每日/每周上限；有效组需满足"重量>0、次数 1–30、组间间隔合理"；异常数据（1 分钟内 10 组）不计；无货币、无购买力，XP 只用于成长等级与解锁（称号、徽章边框、主题），不用于力量等级。
- **成长等级（示例）**：Lv.1–Lv.50，按累计 XP 解锁称号（"新兵 → 常客 → 老手 → 铁人 → 传奇"）；每级只给称号/装饰，不给力量加成。

#### 12.1.4 力量等级规则（借鉴 + 改进）

- 分数：`S_raw = W × (1 + r/30) / BW^0.67`（示意，按动作家族替换：自重 = (BW + 负重 − 辅助) × (1 + r/30) / BW^0.67；高次自重 = reps / BW^0.67；计时 = seconds / BW^0.67）。
- 平滑：`S_sustained = 0.7 × S_prev + 0.3 × S_protected`（示意）。
- 保护：`S_protected = max(S_raw, 0.85 × 历史最高分)`；停训不降级；晋升后 3 次训练内设"坏日子保护"。
- 百分位：同动作 × 同性别 × 同训练年限（可选）队列；最小样本（如每队列 ≥500 条）才发布等级；异常过滤（IQR 或 MAD 法）。
- 等级：9 级 25 档（或自有命名）；最高级 Top 1%；**公开每档百分位区间**（改进透明度）。
- 四层：动作 → 肌肉（组数加权）→ 肌群（6 区）→ 全身（≥8 个有等级动作 + 覆盖 ≥5 个肌群）。

#### 12.1.5 成就徽章（设计示例）

- 短期：首次训练、首次 PR、首个 7 天 Streak、首周完成计划；
- 中期：动作等级 Silver/Gold、Global Rank 解锁、30/90 天 Streak、6 大肌群全部 Bronze；
- 长期：年度回顾、Symmetric、全年 150 次训练；
- 隐藏：尝试 10 个新动作、连续 4 周记录恢复日、在 3 个不同地点训练；
- 稀有：Top 1%、Top 5%、年度最大进步。

#### 12.1.6 弹性 Streak 规则（设计示例）

- 有效训练：≥1 个动作、≥2 个有效组且勾选完成；
- 允许连续休息 2 天；第 3 天未训练重置；
- 每月 1 次 freeze（自动或手动），保留 streak；
- 主动恢复日（拉伸/睡眠/步行 ≥20 分钟）计入"恢复链"，不点亮训练日但可阻止重置（可选）；
- 连续训练 ≥6 天时提示恢复；周容量突增 >50% 时提示减量；
- 隐私：默认仅自己可见，可选好友可见。

#### 12.1.7 方案 A 的优缺点

| 优点 | 缺点 |
|---|---|
| 即时反馈密度高（XP + PR + Streak + 等级四层） | 系统复杂，开发与运营成本高 |
| XP 与 Rank 解耦，避免"刷分升力量" | XP 上限与系数需要长期调参，易出现通胀或鸡肋 |
| 成就覆盖短中长期，收集感强 | 成就过多会稀释稀缺感，需要控制数量与稀有度 |
| 弹性 Streak 照顾恢复与隐私 | freeze/恢复链规则增加理解成本 |
| 适合大众健身用户、需要强留存的产品 | 硬核用户可能觉得 XP/称号"花哨" |

**适用场景**：面向大众市场、需要高留存与社交传播、团队有较强数据分析与运营能力的健身 App。

---

### 12.2 方案 B：极简专业 —— "进步分（Progress Score）+ 稀有徽章 + 周达标"

#### 12.2.1 设计目标

- 接近 Symmetry 的"专业主义"路线，但**更透明、更恢复友好**；
- 不发行 XP，用"个人进步分"替代"社区百分位"作为日常反馈，用"百分位等级"作为长期能力表达；
- 用"周达标"替代"日连击"，降低 Streak 与恢复的冲突。

#### 12.2.2 系统组成

| 系统 | 设计 |
|---|---|
| **力量等级（Rank）** | 同方案 A 的相对力量百分位（9 级 25 档，四层聚合，85% 保护，停训不降级）；**公开阈值表与计算说明** |
| **进步分（Progress Score）** | 个人维度：`Progress = 0.5 × 力量进步率 + 0.3 × 训练一致性 + 0.2 × 恢复平衡`（示意）；每周更新，显示"本周进步分 +12"；**不与他人比较**，只与自己比 |
| **稀有徽章** | 只做少量（10–15 个）高含金量徽章：首次训练、首个 PR、Global 解锁、Symmetric、年度回顾、90 天达标等；不设每日/每周刷屏成就 |
| **周达标 Streak** | 每周 ≥3 次有效训练即"周达标"；连续 4 周达标 = "月度达标"；允许 1 周宽限（每月 1 次）；日连击作为可选展示 |
| **社交** | Respects + Compare（仅同队列好友）+ Feed；不做全球排行榜 |
| **AI 教练** | 解释进步分构成、预测等级、建议下周目标、监测过量/不足、周达标提醒 |

#### 12.2.3 进步分计算示例（示意）

某用户本周：

- 力量进步率：卧推 e1RM +2.5%、深蹲 +1.8%、硬拉 0% → 平均 +1.4% → 归一化得分 60/100；
- 训练一致性：计划 3 次完成 3 次 → 100/100；
- 恢复平衡：周容量增幅 +12%、睡眠/恢复记录 4 天 → 80/100；
- Progress = 0.5×60 + 0.3×100 + 0.2×80 = 30 + 30 + 16 = **76 分**（上周 64 → 本周 76，+12）。

#### 12.2.4 方案 B 的优缺点

| 优点 | 缺点 |
|---|---|
| 极简、专业、透明（公开阈值与进步分构成） | 即时反馈弱于方案 A（无 XP 弹窗、无高频成就） |
| 周达标 Streak 更符合健身 3–5 次/周的现实，保护恢复 | 对"每日打卡"型用户缺少日连击的紧迫感 |
| 开发成本低，易维护 | 对偏好收集/成长/社交炫耀的用户吸引力较弱 |
| 进步分只与自己比，降低新手挫败 | 需要 AI 解释"进步分为什么涨/跌"，否则可能被误解为"又一个黑箱分数" |

**适用场景**：面向力量训练爱好者、硬核用户、强调专业性与长期主义的健身 App；团队资源有限时优先选择。

---

### 12.3 方案对比与落地路线

| 维度 | 方案 A（双轨制） | 方案 B（极简专业） |
|---|---|---|
| 复杂度 | 高 | 中 |
| 即时反馈 | 强（XP/PR/Streak/等级） | 中（PR/等级/周达标） |
| 防刷分 | 强（上限+质量系数） | 强（无 XP + 质量计分） |
| 恢复友好 | 强（弹性 Streak + 恢复 XP） | 强（周达标 + 宽限） |
| 新手友好 | 强（成就 + 新手保护） | 中（进步分 + 分级队列） |
| 高手挑战 | 强（Symmetric + 稀有徽章） | 强（Symmetric + 百分位） |
| 开发成本 | 高 | 低 |
| 适合人群 | 大众健身 | 力量训练爱好者 |

**落地路线建议（示例）**：

1. **MVP**：相对力量等级（动作级 + 肌肉级）+ PR 检测 + 周达标 Streak + 基础统计（不做 XP/成就）。
2. **V2**：四层聚合 + 全身等级（≥10 动作解锁）+ 85% 保护 + 平滑 + 好友 Respects / Compare。
3. **V3**：Quality XP 或进步分（二选一，按用户调研）+ 稀有徽章 + AI 教练解释/预测/提醒 + 年度回顾。

---

### 12.4 可选变体：社交赛季联赛（仅简要说明）

若产品偏社交竞技，可在方案 A/B 之上增加"赛季联赛"：按同队列（性别、体重、训练年限）分组，赛季内以"进步分"或"有效训练一致性"排名，赛季结束发放稀有徽章。**注意**：联赛应比"进步幅度"而非"绝对力量"，否则会重演高手碾压新手的不公平；且不应与货币奖励挂钩，避免刷分。

### 12.5 三条增长机制的设计取舍（本轮新增，基于 Symmetry 的实现观察）

Symmetry 用三种邀请入口覆盖三个不同的裂变动机，其激励强度与门槛呈**精确的反比关系**。这是一个可直接复用的结构，但每一环都有它未解决的问题。

| 机制 | 入口 | 承诺 | 裂变动机 | 门槛 | 激励强度 | Symmetry 的未解问题 |
|---|---|---|---|---|---|---|
| **Guest Pass** | `/pase/:code` | 1 个月 PRO 免费 | 纯利益赠予（弱社交压力） | 最低（一个 base32 六位码，可口头传） | 最强（真金白银） | 到期行为、防刷、邀请人是否获益（13.7 的 50d–50f） |
| **共享 Streak** | `/racha/:code` | 每周各 2 天，一起不断 | 社会契约（双向义务） | 中（双方都要持续投入） | 中（情感绑定，无物质） | 归责、退出、宽限、是否合并 Best（13.6 的 44a–44i） |
| **挑战邀请** | `/reto/:code` | 一起参加一个挑战 | 竞技对抗（单向邀约） | 中（需接受并参与） | 不明（奖励未公开） | 时长/目标/结算/奖励全套规则（13.7 的 50a–50b） |

**可复用的三条设计判断：**

1. **激励强度必须与门槛成反比**。若把"送 1 个月会员"和"一起打卡"设为同一入口，用户只会领完就走，不会建立关系。Symmetry 把最重的利益放在最低门槛处（拉新），把最轻的利益放在最高门槛处（留存），这是有意的错配。
2. **每条路径需要独立的归因键**。三者分别使用 `medium=racha` / `reto` / `pase`，说明官方要分别度量"利益型""契约型""竞技型"三种裂变的转化率与留存差异。若只用一个 `invite` 归因，就无法判断该砍掉哪条。
3. **共享机制的门槛必须显著低于个人机制**。个人 Streak 要求近乎每日（可连休 2 天），共享 Streak 只要每周 2 天——**约 1/3 的强度**。这不是妥协，而是必要的：社交契约的失败成本远高于个人失败（会连累他人），因此容忍度必须更高。

> **对自有产品的建议**：先做共享/伙伴机制，再做利益型邀请。理由：利益型邀请带来的用户留存最差、成本最高、且难以与自然增长区分；而伙伴机制自带双向留存，且能在不烧钱的前提下提高 D7/D30。但**必须先把归责与退出设计清楚**，否则社交压力会转化为关系摩擦与投诉。

---

## 13. 尚未能够确认的问题

> 以下问题在本次公开资料研究中无法确认（Unknown）。每项标注"为何无法确认"与"若要确认需要什么"。

### 13.1 Ranks 计算细节

| # | 未确认问题 | 为何无法确认 | 若要确认 |
|---|---|---|---|
| 1 | 动作分数的精确公式（重量—次数换算、自重/辅助的系数） | 官方明确不公开配方 | 官方白皮书/专利；或受控实验反推 |
| 2 | 各等级/档位的真实百分位 cutoff 表（除 Symmetric = Top 1%） | 官方仅给示意（Ruby II 60–65 标注 illustrative） | 官方文档；大量账号采样统计 |
| 3 | 组数如何进入动作分数（最佳组/平均/加权） | 未披露 | 实机对照实验（控制变量） |
| 4 | 热身组、失败组、递减组、辅助组是否计分 | 未披露 | 实机对照实验 |
| 5 | 异速生长指数 α 的具体取值（是否 0.67、是否按动作不同） | 只确认"allometric scaling"，无参数 | 官方文档；实验反推 |
| 6 | 平滑算法（EMA？滑动窗口？窗口长度与权重） | 只确认"recent sessions count more than a single spike" | 官方文档；实验反推 |
| 7 | 85% 保护的计算边界（是否含历史最高分更新、是否永久、与平滑的先后） | 官方只给图示（85/100） | 官方文档；实验反推 |
| 8 | "晋升后坏训练日保护"的时长/次数 | 官方仅一句带过 | 官方文档；实机观察 |
| 9 | 首次定级的精确规则（首次训练取哪一组？多动作如何分别定级？） | 官方只说"first session"可获等级 | 实机测试新账号 |
| 10 | 年龄、训练年限、伤病史是否参与分层 | 官方只确认性别与体重 | 官方文档；多账号实验 |
| 11 | 最小样本量的具体阈值 | 只确认"minimum sample" | 官方文档；实验 |
| 12 | 异常数据过滤的具体规则 | 只确认"outlier filters" | 官方文档；实验 |
| 13 | 阈值重校准的频率、幅度与通知方式 | 官方只说"manually when needed" | 长期观察；官方公告 |
| 14 | 体重修改后历史最高分是否保留/重算 | 官方只说"recalculates your score" | 实机实验 |

> 以下 14a–14e 为第二轮 REA 新增：均因"前端构建产物可读，但官方已声明其为示意/概念演示"而产生。此类问题的特点是——**代码是真的，但代码所承载的数值未必是生产值**，因此不能靠再读代码解决，只能靠实机行为反推。

| # | 未确认问题 | 为何无法确认 | 若要确认 |
|---|---|---|---|
| 14a | 前端 `ie`（9 等级）与 `Oe`（25 档）百分位数组，是否是 App 真实 cutoff 的近似、旧版本快照，还是纯粹的图表渲染数据 | 页面自带声明 "Illustrative chart: it explains how percentiles work, but it does not reproduce the real cutoffs used by the app."（见 4.1.3b） | 大量账号采样后做分位统计，与数组逐档比对；若命中率显著高于随机，则可判为近似 |
| 14b | 演示用 EWMA 的 α=0.3，与生产平滑参数的关系 | 页面声明 "Conceptual example: the curve shows the smoothing idea, not the real formula."（见 4.2.15） | 构造"单次爆发 vs 持续爬升"的对照训练序列，观察真实分数响应曲线的半衰期，反解 α |
| 14c | 演示对比器 `X()` 中 `1 + min(reps,15)/20` 的 **15 次上限**，是否为生产计分规则 | 页面声明 "Conceptual demo: this index does not use Symmetry's formula or reproduce real ranks." | 同一重量下做 10/15/20/25 次的等容量对照，观察分数是否在 15 次后停止增长 |
| 14d | 演示对比器"每次 +5% 相对强度"的线性加成，是否为生产逻辑（真实系统更可能取对数或分段） | 同上 | 同 14c 的阶梯实验，检验加成是否线性 |
| 14e | 25 档中 Symmetric 仅 1 档（`division:null`）、Champion 独占 3 档，这种"顶端压缩"是否为真实结构 | 数组可能为渲染便利而简化 | 徽章资源 25 个 webp 已独立印证"25 档"这一数量（见 4.1.8），但档位边界仍需实测 |

### 13.2 Ranks 四层聚合

| # | 未确认问题 | 为何无法确认 |
|---|---|---|
| 15 | 肌肉等级聚合的权重函数（组数线性？平方根？） | 官方只说"more sets → more weight" |
| 16 | 一个动作对多块肌肉的参与权重（如卧推对胸/三头/肩前束的分配） | 未披露 |
| 17 | 肌群等级如何由肌肉等级汇总（6 大区域） | 未披露 |
| 18 | Global Rank 的聚合公式与"全貌"权重 | 未披露 |
| 19 | "10 个有等级动作"的计数口径（是否要求不同肌群？是否含自定义动作？） | 官方只说"at least 10 ranked exercises" |
| 20 | 未训练肌肉在 Global 中如何计分（零分？缺省？） | 未披露 |

### 13.3 Ranks 更新与保护

| # | 未确认问题 | 为何无法确认 |
|---|---|---|
| 21 | 每组的计算时机（实时 vs 训练结束批量） | 官方只说训练结束看到结果 |
| 22 | 训练中删除/修改某组对等级的影响 | 未披露 |
| 23 | 单次训练的最低有效门槛（组数/时长） | 未披露 |
| 24 | 降级是否有缓冲期或提示 | 未披露 |
| 25 | 停训多久后等级是否仍然完全不降 | 官方说"time off training won't lower your rank"，未给边界 |

### 13.4 XP / Rewards

| # | 未确认问题 | 为何无法确认 |
|---|---|---|
| 26 | 是否存在任何隐藏的 XP/积分机制（未在公开渠道展示） | 前端全量扫描 `xp`/`point`/`coin`/`level-up` 均为 0 或 React 噪声（见 5.1.3b），但未做 App 内实机验证 |
| 27 | App Store 描述中的 "achievements" 是否指某个未公开的成就页面 | 描述为泛称；前端扫描 `achievement`/`logro`/`medal` 全为 0，无页面证据 |
| 28 | Respects 的计数规则（每人每天上限、是否可取消、是否可对同一条重复） | 仅见 UI 计数与连点动画；`gained:544` 为演示常量，非真实计数（见 8.7） |
| 29 | Symmetry Pro 是否影响 Ranks/Streak 的某些功能 | 未见说明；但 Guest Pass 赠的就是 PRO（见 8.8），可推测 PRO 至少含完整分析能力 |
| 30 | 是否存在邀请/推荐奖励 | **已部分确认**：存在三套邀请入口（`/racha`、`/reto`、`/pase`），Guest Pass 赠 1 个月 PRO（见 8.8）；但"邀请人是否获得对等奖励"仍未确认 |
| 30a | Respects 是否可撤回、是否有冷却、是否触发对方通知 | 前端 8 条通知文案中 4 条为 Respects 相关（见 8.7.3），但均为演示编排；真实通知策略未知 |
| 30b | `respectFill` 自定义光标（13×12 热区）是否为 App 内也使用 | 仅在 Web 端观察到 |

### 13.5 Achievements

| # | 未确认问题 | 为何无法确认 |
|---|---|---|
| 31 | 是否存在未公开的成就/徽章页面（例如个人主页内的隐藏入口） | 未实机验证；公开资料与前端扫描均无（`achievement`=0、`logro`=0、`medal`=0，`badge` 仅 1 次且为 `rankBadge`，见 6.1.3） |
| 32 | PR 是否有不同等级（如"1RM PR / 次数 PR / 容量 PR"） | 官方只说"personal records detected and celebrated automatically"；前端 8 条通知中 4 条锚定具体 PR（如 Bench Press 100 kg × 5），但未区分 PR 类型 |
| 33 | 年度回顾是否包含"成就式"徽章 | 更新说明只列训练小时、重量、等级 |

### 13.6 Streaks

| # | 未确认问题 | 为何无法确认 |
|---|---|---|
| 34 | "有效训练"的精确阈值（最少组数/时长/动作数） | 官方未定义 |
| 35 | 一天多次训练是否只计 1 天 | 官方未说明 |
| 36 | 只记录 1 组是否维持 Streak | 官方未说明 |
| 37 | 是否允许非计划训练日 | 官方未限制，但未明确 |
| 38 | 周末/节假日是否有特殊规则 | 未发现 |
| 39 | 时区与跨时区旅行的日期计算 | 未披露 |
| 40 | 删除/修改训练记录后 Streak 是否回退 | 未披露 |
| 41 | 是否有 freeze/repair/pause 机制 | 未发现证据 |
| 42 | Streak 重置的具体 UI 与通知 | 官方只说"重置，好友会看到" |
| 43 | 好友可见的范围（所有好友？仅互关？） | 官方只说"your friends will see it" |
| 44 | 是否存在"即将中断"提醒推送 | 未发现 |

> 以下 44a–44i 为第二轮 REA 新增，全部源于**共享 Streak**（`/racha/:code`）这一本轮才发现的机制。它是个人 Streak 的"团队版"，但官方文案没有为它定义任何边界，前端文案字典也只给了承诺句（见 7.1.1c、7.2b）。

| # | 未确认问题 | 为何无法确认 | 若要确认 |
|---|---|---|---|
| 44a | 共享 Streak 的"宽限"规则：是否同样允许"连休"？以**天**还是**周**为单位计算失败 | 前端仅给出 "2 training days a week each, and the streak grows as long as nobody misses"，"misses" 的判定粒度未定义 | 创建双人 Streak 后做受控漏练实验（漏 1 天 / 漏 1 周 / 漏 1 人 1 周） |
| 44b | 共享 Streak 是否支持 3 人及以上 | 落地页为 1v1 邀请码形态（`/racha/:code` 单码单链） | 尝试用同一 code 多次加入；或查 App 内是否有多人选项 |
| 44c | 任一方失败后，共享 Streak 是**整体清零**还是**仅该成员退出** | 文案用 "the streak grows as long as nobody misses"，未说明清零对象 | 受控实验 |
| 44d | 共享 Streak 是否计入个人 "Best streak"（App 截图中的 101 Best streak） | 两套数值是否合并计算未披露 | 对比个人 Best streak 在共享 Streak 增长期间是否同步变化 |
| 44e | 个人 Streak 与共享 Streak 是否**并行存在**（即用户可同时拥有两条） | 前端未出现同时展示两者的界面 | 实机验证 |
| 44f | 共享 Streak 的失败是否通知对方（社交压力强度） | 官方仅对个人 Streak 说"friends will see it" | 实机验证 |
| 44g | 共享 Streak 是否有独立的里程碑/徽章 | 未发现；徽章系统只有 `rankBadge` | 长期观察 |
| 44h | "每周各 2 天"是否为固定值，还是创建时可调 | 落地页把 2 天写成承诺，未提可配置 | 尝试创建流程 |
| 44i | 邀请码是否有有效期、能否重复使用、能否解绑/退出 | 前端仅校验格式 `^[A-Za-z0-9_]{1,50}$`，无生命周期逻辑 | 实机验证 |

### 13.7 社交与 AI

| # | 未确认问题 | 为何无法确认 |
|---|---|---|
| 45 | Compare 的匹配逻辑（只能选好友？是否显示对方全部肌肉等级？） | 仅见截图 03 |
| 46 | Feed 的排序算法（Following / For you） | 仅见 UI |
| 47 | Respects 是否影响 Ranks/推荐 | 未发现；前端 feed 演示数据把 `respects` 与 `rank`/`streak` 并列为同级字段（见 8.7.4），暗示被同等对待，但无算法证据 |
| 48 | AI 教练（Symmetry Intelligence）是否读取 Ranks 数据、是否会影响等级 | 官网只描述对话与建议 |
| 49 | AI 建议是否基于个人历史动态调整（官网称"Adaptive Intelligence"） | 描述性文案，无细节 |
| 50 | 隐私设置（能否隐藏等级、Streak、训练记录） | 未发现相关说明 |

> 以下 50a–50g 为第二轮 REA 新增，聚焦本轮新发现的三套邀请/增长机制与 Respects 的细节。它们共同的特点是：**入口已确证存在，但规则层完全空白**。

| # | 未确认问题 | 为何无法确认 | 若要确认 |
|---|---|---|---|
| 50a | 挑战（`/reto/:code`）的规则：时长、目标类型（次数/重量/容量）、结算方式、有无奖励 | 落地页只有两步式邀请流程与 "You're invited to a challenge"，无任何规则细节（见 8.8） | 实机接受一次挑战 |
| 50b | 挑战是否有排名/排行榜，还是仅"完成/未完成"二元 | 前端扫描 `leaderboard`/`ranking` 均为 0 | 实机验证；或观察挑战页 UI |
| 50c | 三套邀请（`racha`/`reto`/`pase`）的归因是否分别度量 | 三者使用不同 `utm` 组合（`medium=racha` / `reto` / `pase`，`campaign=racha` / `reto_invite` / `pase`），说明已分渠道（见 8.8） | 官方增长数据；或从落地页埋点推断 |
| 50d | Guest Pass 的"1 个月 PRO"是否与邀请人绑定（邀请人是否获得对等时长） | 落地页只承诺被邀请方 "No commitment and no automatic charge"，未提邀请方收益 | 实机走完一次邀请 |
| 50e | Guest Pass 领取后到期是否静默降级、是否有挽回挽留流程 | 文案强调 "the month turns on by itself"，未提到期行为 | 实机等待到期，或查订阅页 |
| 50f | 同一设备/同一 Apple ID 能否重复领取 Guest Pass（防刷规则） | 前端无任何限制逻辑 | 受控实验（注意合规） |
| 50g | 三条落地页的姓名清洗函数 `k(t)`（去零宽字符、取首词、截 20 字符）是否同样用于 App 内邀请 | 该函数位于 Web 落地页，属展示层防护 | 实机输入含控制字符/括号的姓名观察渲染 |

### 13.8 产品与商业

| # | 未确认问题 | 为何无法确认 |
|---|---|---|
| 51 | 官方"363,000+ ratings"与 App Store 美区 7,491 条评分、Google Play 412K 条评论的口径差异 | 统计口径未说明 |
| 52 | 3M+ 下载与 1M+ 活跃用户的地区分布 | 未披露 |
| 53 | Pro 订阅用户占比、留存率、D1/D30 留存 | 未披露 |
| 54 | 是否有 Web 版/桌面端 | 官网只提 iOS/Android |
| 55 | 是否有面向教练/B2B 的功能 | 未发现 |

---

## 14. 参考资料与引用链接

> 所有链接均于 2026-12-15 访问。官方页面内容可能随时间更新（例如阈值、价格、功能），引用时请以访问日期为准。

### 14.1 官方网页

| # | 标题 | URL | 用途 |
|---|---|---|---|
| 1 | Symmetry 官网首页 | https://symmetry.club/en | 产品定位、Streak 规则、Social/Respects、AI 教练、规模数据 |
| 2 | Strength ranks: how they work in Symmetry | https://symmetry.club/en/ranks | 等级架构、四层聚合、计分家族、85% 保护、平滑、FAQ |
| 3 | Support & FAQ | https://symmetry.club/en/support | 产品功能、渐进超负荷、streak 与统计 |
| 4 | About Symmetry | https://symmetry.club/en/about-us | 公司背景、团队、使命、价格、数据 |
| 5 | Press center | https://symmetry.club/en/press | 关键数据、功能清单、等级概述 |
| 6 | How strong am I? Strength standards by bodyweight | https://symmetry.club/en/articles/how-strong-am-i | 相对力量、1RM 估算（Baechle 公式）、Strength Level 百分位参考 |
| 7 | Workout tracking | https://symmetry.club/en/articles/workout-tracker | 追踪指标、PR 自动检测、streak 定位 |
| 8 | llms.txt | https://symmetry.club/llms.txt | 官方为 AI 提供的站点摘要（含 9 等级概述） |
| 9 | llms-full.txt | https://symmetry.club/llms-full.txt | 官方完整摘要（功能清单、FAQ） |
| 10 | sitemap.xml | https://symmetry.club/sitemap.xml | 页面清单核查 |

### 14.1b 前端构建产物（第二轮 REA 新增）

> 以下资源均从 `https://symmetry.club` 的 HTML 入口 `<script type="module">` 与 `<link rel="modulepreload">` 中提取，属**公开可访问的静态资源**。抓取方式为无头 Chrome（`--remote-debugging-port=9222`）+ CDP `Network` 域拦截，或直接按 URL GET。本地缓存副本见下表"本地文件"列（`/tmp/`，仅在本次分析会话内有效）。
>
> **引用纪律**：这些文件是**营销站点的 Web 应用代码**，不是 App 二进制，也不是服务端算法。凡引用其中数值，必须同时引用该页面上的免责声明；凡涉及"是否为生产参数"，一律归入第 13 节 Unknown。

| # | 资源 | URL / 路径 | 体量 | 本地文件 | 提取到的内容 |
|---|---|---|---|---|---|
| 11 | 主包 | `https://symmetry.club/assets/index-BeziNrx_.js` | 272,311 B | `sym_bundle.js` | 路由表、全站关键词扫描（XP/成就/联赛/排行榜的存在性否证） |
| 12 | Ranks 页分块 | `https://symmetry.club/assets/RanksPage-CzuqEtnw.js` | 66,119 B | `sym_rankspage.js` | `ie` 9 等级百分位数组、`Oe` 25 档数组、`He()` EWMA 函数、`X()` 对比器、Acklam probit、85% 保护 UI、全部免责声明原文 |
| 13 | 首页分块 | `https://symmetry.club/assets/CinematicHomePage-D98gMRWK.js` | 144,557 B | `sym_homepage.js` | `story.beats` / `streak` / `ranks` 文案字典（EN+ES）、`count:24` |
| 14 | RankFloat 分块 | `https://symmetry.club/assets/RankFloat-oO2G4p9y.js` | 189,610 B | `sym_rankfloat.js` | Respects 交互 `Tn()`、动画常量 `F`（`gained:544`、8 条通知时间点）、`respectFill` 光标、feed 演示数据 |
| 15 | Racha（共享 Streak）落地页 | `https://symmetry.club/assets/RachaPage-D5y9PMbO.js` | 2,267 B | `sym_RachaPage-D5y9PMbO.js` | `^[A-Za-z0-9_]{1,50}$` 校验、`medium=racha` 归因、"2 training days a week each" 承诺 |
| 16 | Reto（挑战）落地页 | `https://symmetry.club/assets/RetoPage-BF2ZqrAZ.js` | 1,953 B | `sym_RetoPage-BF2ZqrAZ.js` | `^[A-Za-z0-9]{4,32}$` 校验、`medium=reto`、两步式加入流程 |
| 17 | Pase（Guest Pass）落地页 | `https://symmetry.club/assets/PasePage-DYAaebkt.js` | 7,323 B | `sym_PasePage-DYAaebkt.js` | base32 六位码 `^[2-9A-HJ-NP-Z]{6}$`、`medium=pase`、姓名清洗 `k(t)` |
| 18 | InviteLinkLanding | `https://symmetry.club/assets/InviteLinkLanding-BP2LS0g_.js` | — | — | 三条邀请路径的统一入口与路由分发 |

> **编号说明**：本节编号接续 14.1（#1–#10），14.2 接续本节（#19–#21），全章 21 项连续不重叠。3.2 资料清单按"来源类型"另行编号，与本节不构成一一对应。

### 14.1c 官方免责声明原文（引用前端数值时必须同引）

> 这四句是判断"前端代码能否作为算法证据"的唯一权威依据。第二轮报告中每一处引用演示数值的位置，均已在正文紧邻处标注对应句子。

| 所在页面 | 原文 | 它否证了什么 |
|---|---|---|
| `/en/ranks`（百分位图） | "Illustrative chart: it explains how percentiles work, but it does not reproduce the real cutoffs used by the app." | `ie` / `Oe` 数组不能当作真实 cutoff 表 |
| `/en/ranks`（对比器） | "Conceptual demo: this index does not use Symmetry's formula or reproduce real ranks." | `X()` 公式与其 15 次上限不能当作生产计分规则 |
| `/en/ranks`（平滑曲线） | "Conceptual example: the curve shows the smoothing idea, not the real formula." | EWMA α=0.3 不能当作生产平滑参数 |
| `/en/ranks`（85% 保护） | "This protection applies to your score, not to a specific badge." | 保护对象是分数而非徽章，降级仍可能发生 |

### 14.2 应用商店

| # | 来源 | 位置 | 抓取内容 |
|---|---|---|---|
| 19 | App Store（US） | https://apps.apple.com/app/id6474446718 | 应用名 "Symmetry: Gym Workout Tracker"、4.80（7,491 评分）、版本 8.1.0（2026-12-09）、更新说明、描述 |
| 20 | iTunes Lookup API | https://itunes.apple.com/lookup?id=6474446718&country=us | 结构化元数据、10 张截图 URL |
| 21 | Google Play | https://play.google.com/store/apps/details?id=club.symmetry.application | 4.8（412K 评论）、1M+ 下载、2026-12-08 更新、描述、20 条用户评论 |

### 14.3 截图索引（已保存至工作区 `research/screenshots/`）

| 文件 | 对应官方截图主题 | 观察要点 |
|---|---|---|
| `01_01-hero.png.jpg` | "Workouts you won't quit" | 4.8 / 64K+ RATINGS；底部导航 Home / Ranks / Train / Library / Profile |
| `02_02-community.png.jpg` | "Your Smart Plan" | 首页 PRO 徽章、火焰 + "10"（Streak）；"Join 2M+ athletes" |
| `03_03-friends.png.jpg` | "Compete with your friends" | Compare 页面：@david vs @mauro、徽章 II/III、皇冠、肌肉热力图、Ranks/Muscles 切换 |
| `04_04-level.png.jpg` | "Level up every lift" | 9 套等级徽章；"Rank up — Bench press — From Silver I to Gold III" |
| `05_05-exercises.png.jpg` | "300+ guided exercises" | 动作库（Pull-Ups、Military Press、Farmer's Walk、Cable Pulldown 等） |
| `06_06-plan.png.jpg` | "A plan made for you" | Smart Plan：Small Gym Starter、7 Exercises / 68 min、"Why is this workout for me?"、Muscle Distribution（Back 23%、Shoulders 16% 等） |
| `07_07-log.png.jpg` | "Log every set" | 训练记录：SET / PREVIOUS / KG / REPS；Bench Press (Machine) 62.5 kg × 12 |
| `08_08-streak.png.jpg` | "Keep your streak" | 98 Day streak；周条 MO–SU（✓/月亮/✓/TODAY/…）；101 Best streak；240 Days trained；月历火焰/月亮/对勾 |
| `09_09-progress.png.jpg` | "See your progress" | 个人主页 @laura.fit：213 Workouts、319 Followers、33 Following；Your week so far（4 workouts +1、23 sets +6、3h 20 +22m、Volume 12,500 kg +8%） |
| `10_10-physique.png.jpg` | "Build your best body" | Before / After 照片对比 |
| `rea_ranks_page_2026-12-15.png` | **本轮 REA 自摄**：`/en/ranks` 整页截图（无头 Chrome，2880×N） | 百分位钟形曲线与 9 色分段、Ruby II 60–65 的 illustrative 标注、"Conceptual demo" 对比器卡片、85/100 保护图示、平滑曲线示意、四类计分家族图示 |

> 关于第 11 行：该截图由本轮 REA 工具链生成，用于**固定页面当时的呈现状态**。它同时是"免责声明确实存在于页面上"的直接视觉证据——正文引用的四句声明（14.1c）均可在该截图中定位。

### 14.4 引用格式说明

- 报告正文中的 "Verified" 均指上表 1–13 号来源中的官方文字或结构化数据；"Observed" 指官方页面 UI、官方截图（14.3）、**前端构建产物（14.1b）** 或 Google Play 公开评论中的直接观察；"Inferred" 指基于上述证据的推断；"Unknown" 指公开资料无法确认。
- 官方 Ranks 页 FAQ 原文以 JSON-LD（FAQPage）形式存在于页面 HTML 中，本次解析确认了 10 条问答全文。
- Google Play 评论为页面内嵌数据中的 20 条最新评论（2026-10-06 至 2026-12-12），其中与游戏化相关的评论已在正文中引用。

#### 14.4.1 前端演示代码的引用规范（本轮新增）

第二轮 REA 引入了"前端代码可读"这一新证据层，也带来了新的误用风险。为避免后续引用者把演示值当官方算法，本报告确立以下四条引用纪律：

| # | 规则 | 理由 | 反例（现实中已发生） |
|---|---|---|---|
| 1 | 引用前端任何数值时，**必须同时引用该页面的免责声明原文** | 代码可读 ≠ 代码即算法；官方已明确声明为示意 | 已有第三方文章将 `X()` 对比器公式作为"Symmetry 官方计分公式"转述 |
| 2 | 前端证据的最高等级为 **Observed（前端实现观察）**，不得标为 Verified | Verified 要求官方以文字/结构化数据确认；前端演示代码恰好被官方否证 | — |
| 3 | 区分"**结构可复用**"与"**数值不可复用**" | 9 级 25 档的结构被徽章资源独立印证，可信；而具体百分位边界被官方否证 | 把 `Oe` 数组直接抄进自有产品的阈值表 |
| 4 | 引用前先做**自洽性验算** | 演示代码自身可能存在表述瑕疵（如对比器 A/B 示例的次数不一致，见 4.2.15(3)） | 直接引用官方 A=16.77 / B=14.03 而不注明"两人次数不同" |

> **一句话原则**：前端代码是**证伪工具**（能证明"某机制不存在"），不是**证明工具**（不能证明"某机制如何实现"）。本报告中所有"不存在"结论（无 XP、无成就系统、无排行榜）正是靠这一层的全量扫描把文案层的"未发现"升级为代码层的否证；而所有"如何计算"结论仍停留在官方文字描述层面。

---

## 附录 A：独立审查自检清单（对应任务第十二节）

| # | 自检问题 | 结论 | 说明 |
|---|---|---|---|
| 1 | 是否真的研究了四套系统，而不仅仅是浏览官网？ | **是** | 抓取了官网首页、Ranks 页、Support、About、Press、2 篇相关文章、llms.txt / llms-full.txt、App Store 元数据与 10 张截图、Google Play 页面与 20 条评论；对 Ranks 页做了 HTML/JSON-LD/脚本数据级解析 |
| 2 | 是否区分了 Rank、XP、Achievement、PR 和 Streak？ | **是** | 第 5、6 节做了存在性验证与概念区分表；明确 XP 与独立成就系统不存在，PR/Streak/Rank/徽章分别定义 |
| 3 | 是否将推测冒充为事实？ | **否** | 每条重要结论标注 Verified / Observed / Inferred / Unknown；所有公式、伪代码、数值示例均标注"示意，非官方"；未把 Fitonomy 的 XP 描述误记为 Symmetry |
| 4 | 是否遗漏了关键计算逻辑？ | **否（在公开范围内）** | 覆盖了体重调整（allometric scaling）、性别队列、百分位、四类动作计分、85% 保护、平滑、四层聚合、10 动作解锁、阈值重校准；未公开的公式与阈值列入第 13 节 |
| 5 | 是否分析了用户使用过程，而不仅仅是功能列表？ | **是** | 第 4.5 节 UX、第 7.3 节 Streak 交互流程、第 8.3 节训练后事件流、第 9 节五类用户生命周期、第 5.3/6.5/7.5 节场景示例 |
| 6 | 是否分析了四套系统之间的关系？ | **是** | 第 8 节系统关系图、事件流图、9 个关系问题逐项回答、冲突矩阵、数据变化总表 |
| 7 | 是否给出了值得借鉴的设计方案？ | **是** | 第 11 节四个系统建议 + 10 个重点问题 + AI 教练七角色；第 12 节两套完整方案（A 双轨制 / B 极简专业）+ 对比 + 落地路线 |
| 8 | 是否存在没有来源支持的数据？ | **否** | 所有数字均来自官方页面、App Store / Google Play 数据或官方截图；示意数值均标注为设计示例/示意模型；未确认项列入第 13 节 |
| 9 | **（本轮新增）** 是否区分了"演示代码"与"生产算法"？ | **是** | 前端提取内容统一标为 Observed；四句官方免责声明在 14.1c 集中收录，并在正文每处引用紧邻标注；14.4.1 另立四条引用纪律，明确"前端代码是证伪工具而非证明工具" |
| 10 | **（本轮新增）** 新发现的机制是否**回溯修正**了旧结论？ | **是** | 发现 `/reto/:code` 后，将 6.1.2 与 8.1 中"挑战系统未发现"改为"邀请入口存在"，并加"本轮修正声明"；发现共享 Streak 后修正第一轮"只有单一 streak"的隐含假设；8.2 系统关系图同步删除"挑战系统不存在"节点 |
| 11 | **（本轮新增）** 是否对前端代码做了**全量扫描**而非抽样？ | **是** | 对 `index-BeziNrx_.js` 做 11 组关键词正则全量匹配（`xp`/`achievement`/`logro`/`medal`/`badge`/`coin`/`league`/`season`/`leaderboard`/`ranking`/`points`），并对每个非零命中逐条人工核验，剔除 React 内部标识符（`expirationTime`/`exports`/`jsx`）与浏览器 API（`maxTouchPoints`）等假阳性 |
| 12 | **（本轮新增）** 引用前端数值前是否做过自洽性验算？ | **是** | 对 `He()` EWMA 独立复算 12 期曲线（发现 steady 在 S11 反超 spike）；对 `X()` 对比器复算官方 A/B 示例，发现需 factor 1.61 vs 1.31，据此判定"官方示例给了不同次数"，并修正了初稿的错误结论 |

### 自检补充说明

- **关于"实际体验应用"**：本次研究未进行 App 内实际操作（无 iOS/Android 设备或模拟器），已在第 2.3 节明确声明；所有 App 内界面描述均来自官方截图、官网 UI 展示与商店公开信息，未假装体验。
- **关于"完整成就清单"**：因不存在独立成就系统，无法提供成就清单；第 6.3 节提供了可确认的"里程碑事件清单"（10 项），并明确其不是成就系统。
- **关于"完整等级结构图"**：第 4.1.2 与 4.1.3 提供了 9 级 25 档结构图与完整等级表；真实百分位 cutoff 未公开，已在表中标注 Unknown。第 4.1.3b/4.1.3c 进一步给出了前端存在的完整百分位数组，但依官方声明降级为示意，并建立"结构可复用、数值不可复用"的判读框架。
- **关于"公式"**：第 4.2.13 与 4.2.14 提供了示意公式与伪代码，并明确标注不是 Symmetry 真实算法；官方确认的机制要素单独列于第 4.2.11 节。第 4.2.15 另给出前端演示代码的 7 项实现观察，每一项均标注"非生产算法"，并附反模式警告。
- **关于"第二轮 REA 的增量"**：本轮共新增 6 个正文子节（4.1.3b、4.1.3c、4.2.15、7.1.1b–d、7.2b、8.7、8.8）、2 个存在性否证小节（5.1.3b、5.1.3c）、以及本节第 9–12 项自检。所有新增内容均可回溯到 14.1b 的资源列表。

---

## 附录 B：关键结论速查表

| 主题 | 一句话结论 | 证据 |
|---|---|---|
| 等级数量 | 9 级 25 档（前 8 级各 I/II/III，Symmetric 无细分） | Verified |
| 等级依据 | 相对力量（体重调整）+ 同动作同性别社区百分位 | Verified |
| 四层聚合 | 动作 → 肌肉（组数加权）→ 肌群（6 区）→ 全身（≥10 动作解锁） | Verified |
| 保护机制 | 分数不低于历史最高 85%；晋升后坏日子保护；停训不降级 | Verified |
| 降级原因 | 持续表现下降；阈值手动重校准 | Verified |
| 平滑 | 近期训练权重更高，抑制单次爆发 | Verified（原则） |
| 动作计分 | 外部负重 / 自重 / 高次自重 / 计时 四类 | Verified |
| 1RM | 不需要测试；普通组即可 | Verified |
| XP | 不存在（文案层 + **代码层全量扫描**双重否证：`xp` 48 次全为 React 噪声，`points` 仅 1 次浏览器 API） | Verified（不存在） |
| 独立成就系统 | 不存在；由 PR / 等级 / Best streak / 年度回顾替代（`achievement`/`logro`/`medal` 全为 0） | Verified（不存在） |
| Streak | 每次训练点亮一天；可连休 2 天；第 3 天重置；好友可见 | Verified |
| 社交 | Respects、Feed、Compare、Followers | Observed |
| AI 教练 | Symmetry Intelligence：对话、建议、解释 | Observed |
| 年度回顾 | "Your 2026 on Symmetry"（8.1.0） | Verified |
| 价格 | 免费 + Pro €12.99/月 或 €39.99/年 | Verified |

#### 附录 B-2：第二轮 REA 增量结论速查

| 主题 | 一句话结论 | 证据等级 |
|---|---|---|
| 9 等级百分位数组 | 前端存在完整 9 级 `ie` 表（0/10/25/40/55/70/85/95/99/100），但页面声明为 illustrative，**结构可信、数字不可信** | Observed（官方否证数值） |
| 25 档位表 | 前端存在 `Oe` 25 档数组；徽章资源恰好 25 个 `.webp` 独立印证"25 档"这一数量 | Observed / 数量 Verified |
| 顶端结构 | Symmetric 仅 1 档（`division:null`）、Champion 占 3 档，呈"顶端压缩" | Observed |
| 徽章颜色 | 图表色（`ie.colorA/B`）与徽章色（`je`）是**两套不同色值** | Observed |
| 徽章路径 | `/images/ranks/badges/{family}{-1/-2/-3}.webp`，Symmetric 无后缀 | Observed |
| 平滑演示 | EWMA α=0.3；复算显示 12 期后 steady(67.66) 反超 spike(64.01)，S11 完成反超 | Observed（非生产参数） |
| 15 次上限 | 对比器 `1+min(reps,15)/20` 暗示"超过 15 次边际信息趋零"，是可借鉴的设计信号 | Observed（非生产规则） |
| 正态曲线 | Acklam probit + 正态 CDF 仅用于**可视化**，不可用于生成阈值 | Observed |
| 85% 保护对象 | 保护的是 **score 而非 badge**；"分数被保护但阈值重校准仍可致降级"自洽 | Verified |
| **无 XP** | 全量扫描 `xp` 48 次全为 React 噪声、`points` 仅 1 次浏览器 API → **代码层否证** | Verified（不存在） |
| **无成就系统** | `achievement`/`logro`/`medal`/`coin` 全为 0，`badge` 仅 1 次且为 `rankBadge` | Verified（不存在） |
| **无排行榜** | `leaderboard`/`ranking`/`league`/`season` 全为 0（`liga` 2 次为西语词内字母假阳性） | Verified（不存在） |
| **共享 Streak** | 全新机制：`/racha/:code`，双人各每周 2 天，任一方漏练即断 | Observed |
| **挑战邀请** | `/reto/:code` 存在邀请入口，**修正第一轮"挑战不存在"结论**；规则仍 Unknown | Verified（入口存在） |
| **Guest Pass** | `/pase/:code`，1 个月 PRO 免费、注册即生效、不自动扣费；base32 六位码排除易混字符 | Observed |
| **三套归因** | `medium=racha` / `reto` / `pase` 分渠道，说明官方分别度量 | Observed |
| Respects 手感 | 12 个飞出上限、三档倾斜 `(8+id%3*6)`、自定义光标 `respectFill` 13×12 | Observed |
| Respects 通知 | 8 条通知文案，其中 4 条全部锚定**同一具体 PR**（Bench Press 100 kg × 5） | Observed（演示编排） |
| Feed 字段设计 | 演示数据 8 字段中 4 个为游戏化指标（rank/streak/respects/PR） | Observed |
| 层级设计洞察 | 个人 Streak 追高频（每日）、共享 Streak 降门槛（每周 2 天）——**同一心理机制、两种强度** | Inferred（有实现支撑） |

---

*报告完。*

