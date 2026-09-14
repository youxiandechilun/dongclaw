# dongclaw（dong虾）

dongclaw 是面向 Windows 个人办公用户的 U 盘便携 AI 工作台。本仓库采用单仓库结构，包含云端后端、MySQL 数据库资产、管理员前端、Windows 客户端和中文项目文档。

当前云端后端已实现 210 个管理员接口和 118 个客户端接口，数据库迁移 `001` 至 `035` 已在本机开发库执行；Windows 客户端已建立界面与真实接口调用骨架；管理员前端工程尚未建立，`admin/` 目录当前只有一份工程说明。真实供应商连通性与逐页联调验收仍待推进。准确状态见 `docs/项目基线/项目状态与术语.md`，待补后端接口见 `docs/后端/后端接口补充清单.md`。

## 项目组成

- `backend/`：Spring Boot + MyBatis 云端后端。
- `database/`：MySQL 8 数据库迁移与说明。
- `admin/`：管理员前端，规划技术栈为 Vue 3 + Element Plus + TypeScript + Vite；工程尚未建立。
- `client/`：Electron + Vue 3 + TypeScript Windows 客户端。
- `docs/`：架构、开发和产品边界文档。
- `scripts/`：启动、停止、检查、测试、构建和导出入口。
- `logs/`：开发运行日志目录。

## 开发入口

Windows 环境优先使用：

```powershell
python scripts\manage.py check
python scripts\manage.py start backend
python scripts\manage.py start client
python scripts\manage.py test all
python scripts\manage.py build all
```

`start`、`test` 和 `build` 当前支持 `backend`、`client` 和 `all`。管理员前端工程建立后，需要在 `scripts/manage.py` 的服务定义中补上 `admin`，届时才能使用 `start admin`。

创建初始管理员账号使用独立入口，它不是启动命令：

```powershell
python scripts\admin.py create
```

Linux、macOS、Git Bash 或 WSL 可以使用：

```bash
sh scripts/manage.sh check
```

## 文档入口

- 文档中心：`docs/README.md`。
- 当前项目状态与统一术语：`docs/项目基线/项目状态与术语.md`。
- 产品边界：`docs/产品想法/dongclaw产品想法.md`。
- 总体架构：`docs/总体架构/总体架构.md`。
- 开发与运行：`docs/开发指南/开发指南.md`。
- 待补后端接口：`docs/后端/后端接口补充清单.md`。
- 管理员接口清单：`docs/管理员前端/管理员前端接口文档总览.md`。

客户端本地预览默认地址为 `http://127.0.0.1:5174/`；管理员前端工程建立后规划使用 `http://127.0.0.1:5173/`。端口占用时 Vite 可能选择其他端口，应以 `logs/` 下对应日志为准。
