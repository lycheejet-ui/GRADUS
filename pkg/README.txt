GRADUS — 图标与主界面设计包
Every rep. One step higher.

icon/                  应用图标（v2，点对称台阶）：SVG（矢量源文件）+ PNG 1024/512/192
                       dark（深色）/ volt（荧光绿）/ light（亮色）三套；
                       带 -fullbleed 的是直角满版（上架 iOS / 安卓自适应图标用），其余为圆角版
icon/android/          Android 自适应图标：前景 / 单色（Android 13 主题图标）/ 背景（#14181D），432×432 SVG + PNG
screens-png/           深色主题界面稿 PNG（2x）：
                       00 品牌板 · 01 首页 · 02 训练记录 · 03 等级与成就 · 04 成长洞察
                       05 AI 教练 · 06 排行榜 · 07 动作库 · 08 个人主页 · 09 启动页
                       10 训练计划编辑 · 11–13 新手引导 · 14 设置
screens-png/light/     亮色主题界面稿 PNG（2x）：01–14（不含品牌板）
screens-html/          同样的界面稿 HTML（含 light/ 子目录），浏览器可直接打开

深色配色：Ink #0B0D10 · Surface #14181D · Text #F3F5F7 · Volt #D4FF3A
亮色配色：Paper #F5F6F2 · Surface #FFFFFF · Text #12151A · Moss #4F6B00（亮色下的强调色）
字体：Space Grotesk（标题）/ Inter + 系统中文字体（正文）；PNG 中标题字体为备用字体，HTML 联网后显示 Space Grotesk

GRADUS-design-spec.md  开发规范：颜色 / 字号 / 间距 / 组件 / Design Tokens(JSON)
