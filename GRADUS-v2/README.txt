GRADUS — 图标与主界面设计包 v2（琥珀 + 递增柱）
Every rep. One step higher.

icon/                  应用图标（点对称台阶）：SVG + PNG 1024/512/192
                       dark / amber / light 三套；带 -fullbleed 的是直角满版（上架用），其余为圆角版
icon/android/          Android 自适应图标：前景 / 单色 / 背景（#1D1B1A），432×432 SVG + PNG
screens-png/           深色界面稿 PNG（2x）：00 品牌板 · 01 首页 · 02 训练记录 · 03 等级与成就 · 04 洞察
                       05 AI 教练 · 06 个人纪录 · 07 动作库 · 08 我的 · 09 设置 · 10 计划编辑
                       11–13 新手引导 · 14 启动页 · 15 等级页（Apex 状态） · 16 首页（免断卡已使用）
screens-png/light/     亮色界面稿 PNG（2x）：01–16
screens-html/          同样的界面稿 HTML（含 light/ 子目录），浏览器可直接打开
GRADUS-design-spec.md  开发规范：产品规则 / 颜色 / 字号 / 间距 / 递增柱 / 组件 / Design Tokens(JSON)

深色：bg #151312 · surface #1D1B1A · text #EBE2DA · accent #FCBA58
亮色：bg #FFF8F3 · surface #F7EDE3 · text #1F1B16 · accent #825500
字体：Space Grotesk（标题与数字）/ Inter + 系统中文字体；PNG 中标题字体为备用字体，HTML 联网后显示 Space Grotesk
