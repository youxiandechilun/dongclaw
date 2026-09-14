# DongClaw：AI Agent 聚合平台

## 文档状态

- 文档类型：当前源码实现说明
- 适用版本：当前仓库 `master`
- 来源：本地 `D:\dongclaw`
- 更新时间：2026-09-14

## 产品定位

DongClaw 是面向多 Agent 工作流的聚合平台，提供客户端工作区、后端 API、管理端、技能与资源管理、模型接入和部署工具。项目同时包含桌面客户端和服务端相关代码。

## 架构与目录

- `backend/`：业务 API、认证、数据访问和 Agent 编排。
- `client/`：桌面客户端、工作区界面及前端状态管理。
- `admin/`：管理端页面和运营接口。
- `database/`：数据库初始化、迁移和维护脚本。
- `scripts/`：开发、测试、打包、部署和诊断工具。
- `docs/`：产品、接口、部署和验收文档。

典型链路为：客户端 → 后端 API → 数据库/模型服务/外部工具。具体端口和环境变量以部署文件及各子项目 README 为准。

## 开发与验证

先阅读根目录 `README.md` 和 `PRODUCT.md`，再按 `backend/`、`client/` 的说明安装依赖。提交前应分别执行后端测试、前端构建和必要的桌面冒烟验证。

## 数据与安全边界

本仓库只保存源码和工程配置。环境变量、API Key、账号 Cookie、日志、缓存、便携运行数据和构建产物不属于源码交付范围。生产部署前必须使用独立密钥和独立数据目录，并核对 CORS、认证和反向代理配置。

## 上传说明

这是从本地项目建立的清理副本；未上传本地运行缓存、依赖目录、日志和敏感配置。大体积发行归档应优先使用发布制品或 Git LFS。
## 技术架构

系统由客户端、后端 API、管理端、数据库和外部 Agent/模型适配层组成。客户端负责会话、工作区和结果展示；后端负责认证、任务编排、工具调用、持久化和审计；管理端负责用户、模型、技能、任务和系统状态管理。

```text
客户端 / 管理端
        │ HTTPS / 本地 IPC
        ▼
后端 API ── 会话与任务状态
   │       ├─ Agent 编排
   │       ├─ 模型路由
   │       ├─ 技能与工具
   │       └─ 审计与成本
   ▼
数据库 / 文件存储 / 外部模型服务
```

## 模块职责

| 模块 | 职责 | 维护重点 |
|---|---|---|
| backend | API、认证、任务和业务规则 | 输入校验、幂等、错误脱敏 |
| client | 工作区、会话、结果和设置 | 页面恢复、状态一致性、权限提示 |
| admin | 运营管理和系统配置 | 管理操作审计、危险操作确认 |
| database | 表结构和迁移 | 兼容升级、备份和回滚 |
| scripts | 构建、部署、诊断和迁移 | 参数显式、禁止携带生产密钥 |

## 典型数据流

1. 用户在客户端创建 Agent 任务并提交结构化输入。
2. 后端生成 request ID 和幂等键，校验权限与资源配额。
3. 编排层选择 Agent、模型和工具，记录每次调用的 provider、model、耗时和 usage。
4. 工具结果经过格式校验和安全过滤后写入任务记录。
5. 客户端轮询或订阅任务状态，用户确认后保存为正式内容或导出结果。

## 配置与环境

开发配置使用 `.env.example` 或项目文档中的占位值。生产配置应通过环境变量或部署平台注入，数据库、对象存储、模型密钥和会话签名必须独立管理。不要把真实 `.env`、Cookie、数据库快照或用户数据提交到 Git。

## 部署建议

部署前执行数据库迁移、健康检查和静态资源构建；服务通过 Nginx 或同类反向代理提供 HTTPS。应用进程使用专用系统用户、最小文件权限和独立日志目录。升级采用备份、迁移、健康检查、切换和回滚顺序。

## 测试与验收

至少覆盖认证、权限、Agent 任务幂等、模型超时、工具失败、任务恢复、数据库迁移和前端构建。真实模型调用和生产发布不应作为普通单元测试的一部分，应使用授权环境单独验收。

## 故障排查

- 任务长期 pending：检查 worker、队列、数据库连接和最近一次 request ID。
- 模型调用失败：核对 provider、endpoint、model、额度和脱敏后的错误分类。
- 页面状态不一致：以服务端任务记录为准，检查客户端缓存和 API 返回版本。
- 部署后 502：检查进程监听地址、反向代理 upstream、SELinux 和服务日志。


---

## 原始 README 内容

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


## 详细技术说明

### 请求与任务流

客户端提交结构化任务后，后端先完成认证、权限、输入边界和幂等键校验，再创建任务记录。Agent 编排层按能力选择模型、技能和工具，逐步保存事件、结果摘要、usage 和错误状态。客户端以服务端任务记录为准恢复状态，不能因为页面刷新再次执行付费调用。

### 数据与接口

核心数据包括用户、工作区、Agent、技能、模型配置、会话、任务、工具调用、文件和审计事件。API 应使用明确的版本、request ID 和状态码；写操作需要幂等键，取消和重试必须记录操作者及原任务关系。数据库迁移必须可重复执行并保留历史记录。

### 配置、部署与测试

开发时使用示例环境变量和本地数据库；生产时通过密钥管理注入模型 Key、数据库密码和会话签名。部署流程为备份、迁移、构建、健康检查、灰度切换和回滚。测试覆盖认证授权、Agent 调度、工具权限、模型超时、任务恢复、前端构建和数据库迁移；真实模型与生产工具只在授权环境验证。

### 安全与故障排查

工具执行必须有白名单、超时、输出大小和文件路径边界。日志只记录脱敏元数据，不记录 API Key、Cookie 和完整敏感正文。任务卡住时检查 worker、队列、数据库和最后一个事件；模型失败时核对 provider、endpoint、model、额度和 request ID；502 错误时检查进程监听、反向代理和服务日志。

## 源码审计记录（2026-09-14）

以下内容来自实际源码，而非目录推测：

- 后端入口是 `backend/src/main/java/com/dongclaw/backend/DongclawBackendApplication.java`，使用 Spring Boot 3.5.4、Java 21、MyBatis；启用 `@EnableAsync` 和 `@EnableScheduling`。
- 后端源码位于 `backend/src/main/java/com/dongclaw/backend/module`，当前统计 77 个 Controller，覆盖 AI 连接/模型/任务/计费、助手、认证、设备、会话、文件、积分、支付、Skill、设置、系统和用户等模块。
- `database/migrations/` 包含 001–055 迁移。核心表包括 `users`、`usb_devices`、`device_bindings`、`point_accounts`、`point_transactions`、`recharge_orders`、`ai_tasks` 和 `client_releases`，另有验证码、会话、支付、模型价格、助手、Skill、文件和成果相关表。
- `backend/src/main/resources/application.yml` 默认 API 端口为 18080，开发数据库为 `127.0.0.1:3306/dongclaw`，前端 CORS 默认允许 5173/5174。
- 客户端是 Electron 43 + Vue 3 + TypeScript + Vite，入口和 IPC 逻辑在 `client/src/electron/main.ts`；包含便携布局、设备指纹、授权、存储、成果导入导出、视频生成、自检和发布迁移。
- `scripts/manage.py` 的真实入口是 `check`、`start backend/client`、`test all` 和 `build all`；客户端默认预览端口为 5174。

根目录旧 README 中关于“管理员前端尚未建立”的文字与当前目录状态存在历史漂移，应以 Controller 和实际文件为准；手机渠道生产连通性、上游 AI、支付和管理员页面完整联调仍需外部凭据或进一步验收。
