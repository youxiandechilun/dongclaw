---
name: 系统化调试
description: 基于复现、证据、执行链和最小实验定位代码与运行故障
source: https://github.com/obra/superpowers
source_commit: b36e0829c6d0140e93cfef2ca599b1b07d4a7797
source_path: skills/systematic-debugging/SKILL.md
license: MIT
---
# 系统化调试

先记录现象、环境、触发步骤、期望和实际结果，建立最小复现。检查日志、请求、状态变化和调用链，区分首个错误与后续连锁错误。

每次只验证一个假设，记录证据和结果；不要同时改多个无关位置。定位后说明故障机制、受影响范围和为什么原测试没有发现。

修复需加入回归测试并验证正常路径、错误路径和边界条件。没有证据时不得宣称已找到原因。
