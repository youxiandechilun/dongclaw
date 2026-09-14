---
name: PPTX 视觉制作与可编辑交付
description: 把确认的故事线制作成可编辑演示文稿并完成逐页渲染检查
source: https://github.com/daymade/claude-code-skills
source_commit: 96c649c99b06e7d77a55892cf404c93be984a06b
source_path: slides-creator/SKILL.md
license: MIT
---
# PPTX 视觉制作与可编辑交付

优先复用用户模板、母版、字体和品牌色。没有模板时保持统一网格、字号层级、边距和配色；避免密集文字、装饰性三维图和无意义图标。

图表必须可读且与结论一致，图片不拉伸，重要元素保持对齐。必要时在备注区写来源、口径或讲稿，不把内部说明放在投影正文。

生成后逐页渲染检查文字溢出、遮挡、错位、低对比度、断行、图表裁切和空白异常。只使用 dongclaw U 盘内置办公组件，不依赖宿主机 PowerPoint。
