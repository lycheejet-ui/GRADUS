# GRADUS 设计规范 v1.0

面向开发 · 对应界面稿 00–14（深色 / 亮色双主题）。所有数值取自界面稿，单位为 px（Android 对应 dp，iOS 对应 pt）。

## 1. 设计原则

- **强调色只给“进步”**：进度条、XP、主按钮、当前选中项。其余全部用中性色。
- **双主题等价**：代码里只引用语义 token，不写死色值。
- **一屏一个主动作**：每个页面只有一个实心强调色按钮。

## 2. 颜色 Token

| Token | 深色 | 亮色 | 用途 |
|---|---|---|---|
| bg | #0B0D10 | #F5F6F2 | 页面背景 |
| surface | #14181D | #FFFFFF | 卡片、输入框、底部操作栏 |
| surface-2 | #1C2128 | #ECEFE8 | 进度条轨道、步进器按钮、分段控件底、关闭状态开关 |
| border | #262D36 | #DCE0D8 | 1px 描边、分割线 |
| text | #F3F5F7 | #12151A | 主要文字 |
| text-muted | #98A1AB | #5C6470 | 次要文字、未选中图标 |
| accent | #D4FF3A | #4F6B00 | 强调色（深色为荧光绿 Volt，亮色为橄榄绿 Moss） |
| on-accent | #0B0D10 | #F5F6F2 | 强调色底上的文字和图标 |
| accent-tint | rgba(212,255,58,.08–.12) | rgba(79,107,0,.08–.12) | 选中项、已完成组的底色 |
| nav-bg | #0F1216 | #FFFFFF | 底部导航栏背景 |
| bar-idle | #3A424C | #C5CABF | 图表中非高亮的柱子 |

排行榜头像占位色：#8A6E9A、#6E7F9A、#6E9A7C、#C9A24A（正式版换成用户头像）。

**对比度**（WCAG 2.x）

| 组合 | 深色 | 亮色 |
|---|---|---|
| text / bg | 17.8 | 16.9 |
| text-muted / surface | 6.8 | 6.0 |
| accent / bg | 16.8 | 5.6 |
| on-accent / accent | 16.8 | 5.6 |

以上均高于正文 4.5 的要求。**亮色下 accent 是深橄榄绿，不要把深色的荧光绿直接用作亮色背景上的文字。**

**建议补充（稿中尚未出现，需设计确认）**：danger（放弃训练、删除）深色 #FF6B6B、亮色 #B3261E；上线前需复核对比度。

## 3. 字体与字号

- **Display 字体**：Space Grotesk 500 / 700，用于字标、页面标题、数字、等级名。
- **正文字体**：Inter 400 / 600，中文回退系统字体（PingFang SC / Noto Sans SC / Noto Sans CJK SC）。
- 字距仅用于拉丁大写字母；中文不加字距。

| Token | 字号 / 行高 | 字重 | 用途 |
|---|---|---|---|
| display | 38 / 自动，字距 +10 | 700 | 启动页字标 |
| title-xl | 28–30 / 38 | 700 | 引导页标题、连续天数等大数字 |
| title | 22–26 | 700 | 计划名、等级名、训练计时 |
| heading | 18，字距 +5，大写 | 700 | 页面标题（RANKS、SETTINGS 等） |
| subheading | 15–16 | 600 | 动作名、列表主文字、按钮文字 |
| body | 14 / 22 | 400 / 600 | 正文、聊天气泡、设置项 |
| caption | 12–13 | 400 | 次要说明、数值单位 |
| eyebrow | 12–13，字距 +2 至 +4，大写 | 500 | RANK IV · ASCENDER 等标签 |
| micro | 11 | 400 | 底部导航标签、表头 |

需支持系统字体放大；界面稿中部分容器为固定高度，实现时应改为随内容撑开。

## 4. 间距、圆角与尺寸

基准栅格 4px；常用间距 4 / 8 / 10 / 12 / 14 / 16 / 20 / 24。

| 项目 | 数值 |
|---|---|
| 页面左右边距 | 20 |
| 内容起点（状态栏下） | 56，实现时用系统 safe area |
| 卡片 | 内边距 16，圆角 20，1px border，卡片间距 14 |
| 列表行高 | 设置 48 · 个人菜单 52 · 排行榜 56 · 动作库 72 |
| 主按钮 | 高 52–54，圆角 14–16 |
| 次要 / 胶囊按钮 | 高 36–48，圆角 14 / 18 |
| Chip | 高 34，圆角 17，水平内边距 14（**可点击热区需扩到 ≥ 44**） |
| 输入框 | 搜索 / 名称：高 46–48，圆角 14；聊天：高 48，圆角 24 |
| 标签 / 徽标 | 圆角 8，内边距 4×8 |
| 进度条 | 高 8（主）/ 6（肌群）/ 4（启动页），圆角等于高度 |
| 开关 | 48 × 28，滑块 22 |
| 步进器按钮 | 32 × 32，圆角 10 |
| 底部导航 | 高 84，5 项，图标 26，标签 11 |
| 应用图标 | 1024 × 1024，圆角约 22%；上架用 fullbleed 直角版，由系统裁切 |

最小触控目标：iOS 44 × 44，Android 48 × 48dp。

## 5. 组件

| 组件 | 规格 |
|---|---|
| Button / Primary | accent 底，on-accent 文字，16 / 600，整行宽或固定宽；每页仅一个 |
| Button / Secondary | surface 底 + 1px border，text 文字 |
| Button / Pill | 高 36，圆角 18，用于“编辑资料”“升级” |
| Card | surface + 1px border，圆角 20，内边距 16；强调卡 border 改为 accent |
| Chip | 默认：surface + border；选中：accent-tint 底 + accent 边 + accent 文字 |
| Progress Bar | 轨道 surface-2，填充 accent |
| Bottom Nav | 训练 / 等级 / 教练 / 洞察 / 我的；选中项图标和文字为 accent |
| List Row | 左文字 + 右侧数值 + “›”，行间 1px border 分割 |
| Set Row | 列宽：组 44 · 上次 弹性 · KG 64 · 次数 64 · 勾选 48；完成行 accent-tint 底；勾选框 28，圆角 8 |
| Rank Row | 高 40：罗马数字（Space Grotesk 700）+ 名称 + 状态；当前级为 accent |
| Stat Card | 数值 22 / 700，标签 11 text-muted，三列等宽 |
| Toggle | 开：accent 底，滑块为 bg 色；关：surface-2 底，滑块为 text-muted；使用 switch 语义 |
| Segmented | 底 surface-2，圆角 13，内边距 3；选中项 accent 底 |
| Stepper | 标签 + [−] 数值 [+]；数值 Space Grotesk 700 |
| Chat Bubble | 用户：accent 底，圆角 18/18/4/18；教练：surface + border，圆角 18/18/18/4；最大宽 300 |
| Leaderboard Row | 高 56；“我”所在行用 accent-tint + accent 边 |
| Exercise Row | 高 72：52 图标块 + 名称 / 肌群 · 器械 + 右侧 1RM |
| Badge | PR 标签：accent 底；XP 胶囊：surface + border + accent 文字 |

**状态（稿中未出，建议）**：pressed = 叠加 8% text 色；disabled = 40% 不透明度；键盘焦点 = 2px accent 描边，偏移 2。

## 6. 图标

24 × 24 栅格，2px 描边，无填充，使用 currentColor。底部导航渲染为 26。主图标：训练（哑铃）、等级（双箭头）、教练（四角星）、洞察（柱状图）、我的（人像）。

## 7. 动效建议（静态稿未体现，需实现时确认）

- 进度条填充 400ms ease-out。
- 完成一组：勾选框 150ms 缩放，加轻触觉反馈。
- 升级或刷新 PR：卡片 accent 描边闪一次，加触觉反馈。
- 页面转场 250ms。
- 系统开启“减少动态效果”时全部关闭。

## 8. 无障碍

- 选中状态不只靠颜色：同时有边框、勾选或圆点。
- 纯图标按钮需要 contentDescription / accessibilityLabel。
- 开关使用 switch 语义并带状态；输入框需要可见标签。

## 9. 界面稿对照

| 编号 | 屏幕 | 编号 | 屏幕 |
|---|---|---|---|
| 00 | 品牌板（仅深色） | 08 | 个人主页 |
| 01 | 首页 | 09 | 启动页 |
| 02 | 训练记录 | 10 | 训练计划编辑 |
| 03 | 等级与成就 | 11 | 新手引导 1/3 目标 |
| 04 | 成长洞察 | 12 | 新手引导 2/3 经验 |
| 05 | AI 教练对话 | 13 | 新手引导 3/3 起点 |
| 06 | 排行榜 | 14 | 设置 |
| 07 | 动作库 | | |

## 10. Design Tokens（JSON）

```json
{
  "color": {
    "dark":  { "bg": "#0B0D10", "surface": "#14181D", "surface2": "#1C2128", "border": "#262D36",
               "text": "#F3F5F7", "textMuted": "#98A1AB", "accent": "#D4FF3A", "onAccent": "#0B0D10",
               "navBg": "#0F1216", "barIdle": "#3A424C" },
    "light": { "bg": "#F5F6F2", "surface": "#FFFFFF", "surface2": "#ECEFE8", "border": "#DCE0D8",
               "text": "#12151A", "textMuted": "#5C6470", "accent": "#4F6B00", "onAccent": "#F5F6F2",
               "navBg": "#FFFFFF", "barIdle": "#C5CABF" }
  },
  "space": [4, 8, 10, 12, 14, 16, 20, 24],
  "radius": { "badge": 8, "button": 14, "input": 14, "chip": 17, "card": 20, "pill": 999 },
  "font": { "display": "Space Grotesk", "body": "Inter" },
  "size": { "display": 38, "titleXl": 30, "title": 24, "heading": 18, "subheading": 16,
            "body": 14, "caption": 13, "micro": 11 }
}
```

## 11. 待确认与未覆盖

- 空状态、加载态、错误态，以及按钮的 pressed / disabled 状态未出稿。
- 横屏与平板未覆盖。
- XP 公式、等级阈值、PR 判定规则需要产品定义；稿中所有数字均为示意。
- 动作库缩略图目前是统一图标，正式版需要肌群示意图或示范动图。
