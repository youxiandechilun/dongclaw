---
name: 测试驱动实现
description: 先用失败测试定义行为，再以最小改动实现并保持回归测试通过
source: https://github.com/obra/superpowers
source_commit: b36e0829c6d0140e93cfef2ca599b1b07d4a7797
source_path: skills/test-driven-development/SKILL.md
license: MIT
---
# 测试驱动实现

为缺陷先写能稳定复现的失败测试，为功能先写体现用户行为的测试。确认测试因目标原因失败，再进行最小实现；不要为了让测试通过而删断言、跳过测试或硬编码样例。

完成一个行为后运行相关测试，再运行受影响模块的完整测试。重构只在行为测试通过后进行，并保持接口、错误语义和数据兼容性。

如果项目没有可运行测试框架，先提供最小可重复验证脚本和人工验收步骤，并清楚说明覆盖缺口。
