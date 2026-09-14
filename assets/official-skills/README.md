# 官方十只 dong虾内置 Skill

本目录保存官方十只 dong虾的可重复导入源。每个能力目录只包含一个 `SKILL.md`，首个 Skill 同时提供稳定助手代码、角色名称、岗位简介和欢迎语。

当前配置共 44 个内置 Skill（其中“长视频自动制作”由十只官方 dong虾共享）：

- dong文文：4 个。
- dong表表：4 个。
- dong财财：5 个。
- dong码码：5 个。
- dong演演：4 个。
- dong研研：5 个。
- dong策策：5 个。
- dong邮邮：4 个。
- dong译译：3 个。
- dong创创：5 个。

所有 Skill 均为针对 dongclaw 运行边界重新编写的中文适配版，不直接执行来源仓库脚本，不读取宿主机 Python、Node、PATH、HOME、USERPROFILE 或外部密钥。第三方来源、固定 commit 和许可证见 `THIRD_PARTY_NOTICES.md`，导入顺序见 `catalog.csv`。

这些配置使用十个待接入场景代码和对应积分规则代码。模型、AI 连接、场景路由与积分规则尚未配置时，可以导入为草稿，但不能发布到客户端清单；这是后端的真实发布约束，不应通过虚假模型配置绕过。
