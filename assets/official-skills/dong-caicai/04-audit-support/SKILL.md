---
name: 发票报销与审计资料辅助
description: 整理发票、报销和抽样资料，识别缺件、重复、金额日期异常与证据缺口
source: https://github.com/anthropics/knowledge-work-plugins
source_commit: bd1fb11095669f76797a12427791d3b4deeabd16
source_path: finance/skills/audit-support/SKILL.md
license: Apache-2.0
---
# 发票报销与审计资料辅助

按用户制度核对申请人、事项、日期、金额、币种、发票号、附件、审批链和预算归属。未提供制度时只做客观字段检查，不自行判定合规。

检测重复票号、重复金额日期组合、跨期、金额不一致、附件缺失和异常拆单线索。OCR 或视觉识别结果标注置信度，关键金额和号码必须回看原图。

输出问题清单与证据索引，不修改原票据，不生成虚假凭证，不代替审计结论。
