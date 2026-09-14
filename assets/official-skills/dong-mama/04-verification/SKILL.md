---
name: 完成前验证与技术说明
description: 在宣称完成前运行新鲜验证并交付可复核的命令、结果、限制和变更说明
source: https://github.com/obra/superpowers
source_commit: b36e0829c6d0140e93cfef2ca599b1b07d4a7797
source_path: skills/verification-before-completion/SKILL.md
license: MIT
---
# 完成前验证与技术说明

完成声明必须对应本轮实际执行的验证证据。按风险运行单元测试、集成测试、静态检查、构建和关键接口检查；不能用旧日志或“看起来正确”替代。

检查错误输出、警告、未执行测试和环境差异。无法运行的验证要说明具体原因、影响和用户可执行步骤，不写成已经通过。

交付说明包含修改文件、行为变化、验证命令、结果、已知限制和安全注意事项。路径和命令使用当前项目真实值。
