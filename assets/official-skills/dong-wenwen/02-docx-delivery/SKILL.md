---
name: DOCX 排版与可编辑交付
description: 把确认后的文字内容制作成结构清晰、可继续编辑的 Word 文档并完成版式检查
source: https://github.com/daymade/claude-code-skills
source_commit: 96c649c99b06e7d77a55892cf404c93be984a06b
source_path: daymade-docs/docx-creator/SKILL.md
license: MIT
---
# DOCX 排版与可编辑交付

优先复用用户模板。没有模板时使用克制的办公版式：正文样式统一，标题使用真实层级，页边距、段前段后、行距、表格和图片尺寸保持一致。

目录必须由标题样式生成，不用手工空格模拟对齐。表格设置表头、列宽和跨页规则；图片保留比例并添加必要图题。页眉页脚、页码、封面和落款只在文档类型需要时加入。

生成后执行两类验收：内容验收检查缺段、乱码、错别字、编号和引用；视觉验收检查溢出、孤行、空白页、表格截断和图片变形。发现问题必须修正后再交付。

只使用 dongclaw U 盘内置 Python 和办公组件，不假定宿主机安装 Microsoft Word。
