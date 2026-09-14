# Windows 客户端

客户端采用 Electron、Vue 3、TypeScript 和 Vite，面向指定 dongclaw U 盘硬件运行。

首版负责启动自检、登录与授权、dong虾选择、独立会话、任务状态、成果管理、积分充值、手机连接和安全退出。

当前客户端采用冷白主画布、带图标与文字的四个主入口，并把工作台和会话区保持为低干扰单列内容。开发预览与网络状态不占据顶部整行，手机连接通过服务端下发渠道和一次性二维码完成绑定。

客户端不得直接连接 MySQL，也不得保存模型供应商 API 密钥。

在项目根目录执行：

```powershell
python scripts\manage.py start client
python scripts\manage.py test client
python scripts\manage.py build client
```

本地渲染地址默认是 `http://127.0.0.1:5174/`。后端客户端接口已经实现，共 118 个，其中 1 个开发登录接口仅在 `dongclaw.development-login.enabled=true` 时注册。

依赖 Windows 本地服务的能力仍未接入：真实硬件指纹读取、U 盘容量、本地成果与资料、预览、下载和会话导出。这些页面显示真实的不可用或错误状态；客户端不使用假数据补齐成功态。

开发前阅读：

- `docs/项目基线/项目状态与术语.md`
- `docs/产品想法/dongclaw产品想法.md` 第 16 章
- `docs/客户端前端/客户端前端开发任务提示词.md`
- `docs/客户端前端/UI/README.md`
- `client/design-qa.md`
