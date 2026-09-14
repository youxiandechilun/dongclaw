---
name: Excel 公式、透视与汇总
description: 根据业务口径建立可复算公式、透视表、分类汇总和台账结构
source: https://github.com/daymade/claude-code-skills
source_commit: 96c649c99b06e7d77a55892cf404c93be984a06b
source_path: excel-automation/SKILL.md
license: MIT
---
# Excel 公式、透视与汇总

先确认统计口径、时间范围、分组维度和单位。优先使用可读、可维护的公式与结构化引用，避免把可计算结果写死为数值。

公式需处理空值、除零、错误值和日期边界。透视分析必须说明行字段、列字段、筛选字段和值汇总方式；同一指标不能混用求和、计数和平均值。

保留“说明/口径”页，列出字段定义、公式逻辑、刷新方式和数据截止时间。生成后重新打开文件，检查公式错误、命名范围、合并单元格、筛选和冻结窗格。
