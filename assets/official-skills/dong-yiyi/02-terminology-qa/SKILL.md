---
name: 术语库、本地化与翻译质检
description: 管理术语一致性并检查完整性、准确性、语言质量、格式和地区适配
source: https://github.com/microsoft/skills
source_commit: e20084b9d230c6f3b46ce36f011e6c3e50f79f8a
source_path: .github/plugins/azure-sdk-python/skills/azure-ai-translation-document-py/SKILL.md
license: MIT
---
# 术语库、本地化与翻译质检

建立“源术语、目标术语、禁用译法、适用领域、大小写和备注”表。用户提供的官方术语优先；同一术语在相同语境保持一致，不同语义允许不同译法并记录条件。

质检按完整性、准确性、术语、语法、风格、数字单位、格式占位符和地区习惯执行。抽取原文与译文段落对齐，检查漏译、增译、反义、否定、比较级和条件句。

润色不得改变事实和法律含义。机器翻译或模型翻译的关键合同、医疗、财务和安全内容必须提示人工专业复核。
