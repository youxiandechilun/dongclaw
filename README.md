# dongclaw（dong虾）：便携式 AI 办公工作台

| 项目 | 内容 |
|---|---|
| 仓库 | `DongAI-API-transfer-station/dongclaw`（私有仓库） |
| 默认分支 | `master` |
| 文档性质 | 基于当前源码实现整理的仓库说明 |
| 文档依据 | 直接读取仓库内源码、SQL 迁移、构建脚本与部署脚本后编写 |
| 产品基线 | `PRODUCT.md`（精简产品基线，2026-08-15） |

> 本文出现的接口路径、类名、表名、端口、命令行参数均取自仓库内真实文件。凡无法在代码中验证的内容一律标注「待确认」或直接省略；不虚构功能、接口、表或命令。

---

## 一、项目简介与产品定位

dongclaw（中文名「dong虾」）是一套**从指定 U 盘运行的便携式 AI 工作台**。用户不选择底层模型，而是选择一只岗位明确的「dong虾」助手，通过聊天、上传资料、确认积分消耗来完成任务，并尽量得到可继续编辑的 Word、Excel、PPT、PDF、图片或视频成果。

产品定位与关键边界（依据 `PRODUCT.md`、`docs/总体架构/总体架构.md`、`client/README.md`）：

- **运行载体**：Windows 10/11 64 位 Electron 桌面客户端，界面使用 Web 技术实现。
- **便携性**：客户端、运行环境（Python / ripgrep / FFmpeg）、会话、资料和成果随 U 盘携带；用户电脑不需要预装 Python、rg 或其他 dongclaw 工具（`docs/客户端前端/U盘便携工具说明.md`，工具实际位于 `client/runtime/tools/`）。
- **以助手为用户界面单位**：官方提供十只 dong虾，用户也可以创建自定义 dong虾（名称必须以 `dong` 开头，见 `backend/.../assistant/service/custom/AssistantNameService`）。
- **成果导向**：任务完成标准是可继续编辑的 Office/PDF/图片/视频成果，聊天只是过程。
- **数据边界**：会话、用户资料与成果默认只保存在 U 盘（`dongclaw-data/`）；云端 MySQL 只保存账号、授权、计费、任务状态与必要元数据，不永久保存完整聊天与用户办公文件（`database/README.md`、`database/migrations/024_chat_message_content_retention.sql`）。
- **只显示积分**：用户端不显示模型名称、Token 数或上游余额（`client/src/api/contract/common.ts`、`client/src/api/modules/task.ts` 注释）。

十只官方 dong虾（真实配置见 `assets/official-skills/catalog.csv` 与 `assets/角色说明.txt`）：

| 助手 | 代码 | 场景代码 | 岗位 |
|---|---|---|---|
| dong文文 | `DONG_WENWEN` | `DOCUMENT_WORK` | Word 文档与文字处理 |
| dong表表 | `DONG_BIAOBIAO` | `SPREADSHEET_WORK` | Excel 与数据整理 |
| dong财财 | `DONG_CAICAI` | `FINANCE_WORK` | 会计与财务 |
| dong码码 | `DONG_MAMA` | `CODE_WORK` | 编程与自动化 |
| dong演演 | `DONG_YANYAN` | `PRESENTATION_WORK` | PPT 与汇报 |
| dong研研 | `DONG_YANYAN_RESEARCH` | `RESEARCH_WORK` | 资料研究与分析 |
| dong策策 | `DONG_CECE` | `PLANNING_WORK` | 策划与项目管理 |
| dong邮邮 | `DONG_YOUYOU` | `COMMUNICATION_WORK` | 邮件、日程与协作 |
| dong译译 | `DONG_YIYI` | `TRANSLATION_WORK` | 翻译与语言润色 |
| dong创创 | `DONG_CHUANGCHUANG` | `CREATIVE_WORK` | 视觉创意与新媒体 |

每位助手对应一条积分规则键（`OFFICIAL_*_STANDARD`，例如 `OFFICIAL_DOCUMENT_STANDARD`），并内置若干 Skill；`assets/official-skills/` 共 35 个 `SKILL.md`（34 个助手专属 + 1 个共享的 `shared/produce-long-video`），按目录清单折算为 44 条内置 Skill 安装记录。

---

## 二、核心功能

按代码实现的能力清单（括号内为可验证的实现位置）：

1. **启动自检与 U 盘授权**
   `client/src/electron/self-check/checks.ts` 实现 12 项本地自检；`scripts/verify_portable.py` 的 `LOCAL_KEYS` 与之对应：
   `DEVICE_AUTHORIZATION`、`PORTABLE_ROOT`、`WORKSPACE_WRITABLE`、`RESULT_STORAGE`、`FREE_SPACE`、`CLIENT_COMPONENTS`、`FILE_INTEGRITY`、`PYTHON_RUNTIME`、`RIPGREP`、`OFFICE_PYTHON_PACKAGES`、`MEDIA_TOOLS`、`TOOL_INTEGRITY`。
   后端侧对应 `backend/.../module/boot/controller/ClientBootSelfCheckController`（`/api/client/v1/boot`）。

2. **账号与登录**
   手机号验证码登录、开发登录（仅开关开启时注册）、微信扫码登录、协议确认与首次注册资料补充。
   实现：`module/userauth/**`（`ClientAuthenticationController`、`ClientLoginMethodController`、`WechatLoginController`、`DevelopmentAuthenticationController`）、`module/message/**`（验证码）。

3. **官方与自定义 dong虾**
   官方助手与清单发布（`OfficialAssistantController`、`OfficialAssistantManifestController`）、自定义助手 AI 创建向导（`module/assistant/service/custom/AssistantWizardService`）、头像候选与头像库（`module/avatar/**`）。

4. **会话与消息**
   会话增删改、置顶、导出、开场白、消息发送与中断、上下文压缩。
   实现：`module/conversation/controller/ClientConversationController`（`/api/client/v1/sessions`）、`ClientSessionContextService`。

5. **AI 任务生命周期与积分结算**
   任务状态机（`module/ai/model/task/AiTaskStatus`）：
   `CREATED → POINTS_RESERVED → RUNNING → (WAITING_LOCAL / WAITING_DOWNLOAD) → SUCCEEDED / FAILED / CANCELLED → SETTLED`。
   用户确认后才执行，幂等键防止重复扣费（`ClientAiTaskController`、`ClientAiTaskCreationService`、`ClientAiTaskLifecycleService`）。

6. **本地工作区任务协议**
   云端只生成结构化相对路径动作，由 Windows 客户端在会话绑定工作区内执行并回传真实结果；客户端可读取、搜索、写入文件并运行工作区内的 `.py` 脚本。
   实现：`module/local/**`（`ClientLocalActionService`、`WorkspaceActionPlanService`）、`client/src/electron/workspace-runtime.ts`、`workspace-python-policy.ts`。

7. **任务事件流**
   `GET /api/client/v1/tasks/{taskId}/events` 使用 SSE（`SseEmitter`，超时 10 分钟，`produces = text/event-stream`），事件类型包含 `SNAPSHOT` / `DELTA` / `PROVIDER_FINISHED`（`ClientAiTaskController`、`ClientTaskStreamService`、`client/src/api/modules/task.ts`）。

8. **成果管理**
   成果生成、预览、下载、引用与删除；本地索引为 `dongclaw-data/results/.results-index.json`。
   实现：`client/src/electron/results/**`（`service.ts`、`generator.ts`、`media-importer.ts`、`video-producer.ts`、`office-preview.ts`）、`module/local/service/PortableArtifactPlanService`。

9. **Skill 大厅**
   分类浏览、安装目标选择、安装批次与进度、启用/停用、更新、批量更新、卸载。
   实现：`module/skill/**`（`ClientSkillController`、`SkillCatalogService`、`SkillInstallationService`）。

10. **积分、充值与发票**
    余额、积分流水、充值目录与下单、支付意图、订单状态与关单、开票申请。
    实现：`module/point/**`、`module/payment/**`（支付宝、微信支付协议实现）。

11. **手机聊天渠道**
    飞书、钉钉、QQ、微信公众号/服务号、企业微信一次性二维码绑定，以及渠道任务回传。
    实现：`module/channel/**`（`ChannelEnums.PlatformKey`、`ClientChannelController`、`ChannelGatewayCallbackController`、`ChannelGatewayTaskController`）。

12. **管理员后台**
    26 个页面：经营仪表盘、异常中心、用户与账务（7 项）、AI 运营（4 项）、产品配置（7 项）、系统管理（6 项）。见 `admin/src/config/navigation.ts`。

13. **安全与审计**
    管理员会话与操作日志、不可回读安全凭据（AES-GCM 密文）、安全策略与登录/风险事件、积分成本核对、系统异常中心。

---

## 三、整体架构

系统由四部分组成，全部在本仓库内：Windows 客户端、云端后端、管理员前端、MySQL 数据库。手机聊天渠道网关与支付回调也注册在同一个 Spring Boot 应用内，不是独立服务。

```text
                    ┌──────────────────────────────────────┐
                    │      Windows 客户端（从 U 盘运行）      │
                    │  Electron 主进程 + Vue 3 渲染进程      │
                    │  ├─ 本地工作区 / 成果 / 资料           │
                    │  ├─ 内置 Python 3.12 / rg / FFmpeg    │
                    │  └─ dongclaw-data/ 本地数据与索引      │
                    └───────────────┬──────────────────────┘
                                    │ HTTPS JSON（统一响应封装）
                                    │ SSE / 轮询（任务事件、扫码、支付）
                                    ▼
  ┌──────────────────┐   HTTPS    ┌────────────────────────────────────┐
  │  管理员前端        │───────────▶│        云端后端（Spring Boot 3）    │
  │  Vue 3 + Element  │  /api/admin│  Controller → Service → Mapper     │
  │  Plus（静态站点）  │    /v1/**  │  ├─ /api/admin/v1/**  管理端 46 个 │
  └──────────────────┘            │  ├─ /api/client/v1/** 客户端 25 个 │
                                  │  ├─ /api/public/v1/** 公开资源     │
  ┌──────────────────┐            │  ├─ /api/channel-gateway/v1/** 网关│
  │ 飞书 / 钉钉 / QQ   │  签名回调  │  ├─ /api/payment/v1/callbacks 支付 │
  │ 微信服务号 / 企业微信│──────────▶│  └─ /api/v1/health + /actuator     │
  └──────────────────┘            └───────────┬────────────┬───────────┘
                                              │            │
                             JDBC (MyBatis)   │            │ 服务端持有凭据
                                              ▼            ▼
                                   ┌──────────────┐  ┌──────────────────────┐
                                   │  MySQL 8     │  │ 上游 AI 服务          │
                                   │  115 张表     │  │ OpenAI / Anthropic   │
                                   └──────────────┘  │ 兼容协议（含火山方舟） │
                                                     └──────────────────────┘
```

架构约束（来自 `docs/总体架构/总体架构.md` 且与代码一致）：

- 客户端与管理员前端**只能**通过 HTTP API 访问后端，不直连 MySQL，不保存模型密钥、支付私钥或数据库凭据。
- 后端 SQL 只出现在 Mapper 接口注解中：仓库内**没有 MyBatis 映射 XML**，也没有引入 mybatis-plus（`backend/pom.xml` 依赖列表可验证）。
- 分层固定为 `Controller` → `Service` → `Mapper` 三层，不设 `ServiceImpl`（`backend/src/main/java/com/dongclaw/backend/module/**` 目录结构可验证）。
- 统一响应封装 `ApiResponse<T>(code, message, data, errors, requestId, timestamp)`（`backend/.../common/api/ApiResponse.java`）。

---

## 四、技术栈

| 层 | 技术 | 真实版本 / 依据 |
|---|---|---|
| 后端语言 | Java | 21（`backend/pom.xml` → `<java.version>21</java.version>`） |
| 后端框架 | Spring Boot | 3.5.4（`backend/pom.xml` parent） |
| 后端 Web | spring-boot-starter-web / validation / actuator | 随 Boot 3.5.4 |
| 密码学 | spring-security-crypto（仅加密工具，非完整 Spring Security 过滤器链） | `backend/pom.xml` |
| 持久化 | MyBatis（mybatis-spring-boot-starter） | 3.0.5，注解式 Mapper |
| 数据库 | MySQL 8 + mysql-connector-j | `database/README.md`、`backend/pom.xml`（runtime） |
| 接口文档 | springdoc-openapi-starter-webmvc-api | 2.8.9，文档路径 `/api/openapi.json` |
| 二维码 | ZXing core / javase | 3.5.3 |
| HTML 抽取 | jsoup | 1.21.1（联网研究能力 `WebResearchService`） |
| 后端构建 | Maven + spring-boot-maven-plugin | `backend/pom.xml` |
| 管理员前端 | Vue 3 + Element Plus + Pinia + Vue Router + TypeScript + Vite | vue ^3.5.18、element-plus ^2.11.1、pinia ^3.0.3、vue-router ^4.5.1、typescript ^5.9.2、vite ^7.1.1（`admin/package.json`） |
| 管理员接口客户端 | openapi-fetch + openapi-typescript | ^0.14.0 / ^7.9.1（`admin/package.json`） |
| 客户端 | Electron + Vue 3 + TypeScript + Vite | electron ^43.4.0、electron-builder ^26.0.12、vite ^7.1.1、vite-plugin-electron ^0.29.0、vue ^3.5.18（`client/package.json`） |
| 前端测试 | Vitest + jsdom + @vue/test-utils | vitest ^3.2.4、jsdom ^26.1.0、@vue/test-utils ^2.4.6 |
| 类型检查 | vue-tsc | ^3.0.5；`tsconfig` target `ES2022`、`strict: true` |
| U 盘运行时 | Python Embeddable / ripgrep / FFmpeg | 3.12.10 / 14.1.1 / `ffmpeg version`（`client/runtime/tools/tool-probes.json`、`scripts/package_portable.py`） |
| U 盘办公库 | openpyxl / python-docx / python-pptx / reportlab / pypdf / Pillow | 见 `client/runtime/tools/python/office-packages.json` 与已跟踪的 `Lib/site-packages` |
| 开发脚本 | Python 3.11+ | `scripts/*.py`（`docs/开发指南/开发指南.md` 声明 3.11+） |

`client/runtime/tools/python/**`（含 `python.exe`、`Lib/site-packages`）与 `client/runtime/tools/rg/rg.exe`、`ffmpeg/` 都已提交进 Git（`git ls-files` 可查），因此克隆后即有 U 盘工具链，但仓库体积较大。

---

## 五、目录结构

```text
dongclaw/
├─ README.md                     本文
├─ PRODUCT.md                    精简产品基线（平台、用户、定位、品牌承诺）
├─ .gitignore                    忽略 logs/、.runtime/、target/、dist/、node_modules/、build/ 等
├─ backend/                      云端业务后端（Java 21 + Spring Boot 3.5.4）
│  ├─ pom.xml
│  ├─ README.md
│  └─ src/
│     ├─ main/java/com/dongclaw/backend/
│     │  ├─ DongclawBackendApplication.java   入口（@EnableAsync/@EnableScheduling）
│     │  ├─ common/                          统一响应、异常、CORS、请求上下文、加密与摘要工具
│     │  └─ module/                          23 个业务模块（见「后端」章节）
│     ├─ main/resources/
│     │  ├─ application.yml                  唯一配置文件
│     │  └─ logback-spring.xml               日志滚动策略
│     └─ test/java/...                       84 个测试类
├─ admin/                        管理员前端（Vue 3 + Element Plus，独立 npm 工程）
│  ├─ package.json / vite.config.ts / tsconfig.json / index.html
│  └─ src/
│     ├─ main.ts, App.vue
│     ├─ api/                    契约客户端（core / modules / generated/schema.d.ts）
│     ├─ config/navigation.ts    5 个导航分组、26 个页面键
│     ├─ layouts/AdminShell.vue
│     ├─ pages/                  dashboard / resources / details / audit / ai-services / auth
│     ├─ router/index.ts
│     ├─ stores/auth.ts
│     ├─ styles/, tests/, utils/
├─ client/                       Windows 客户端（Electron + Vue 3）
│  ├─ package.json / vite.config.ts / tsconfig.json / index.html
│  ├─ README.md
│  ├─ design-qa.md               客户端视觉验收记录
│  ├─ public/brand/              品牌资源
│  ├─ runtime/tools/             已提交的 U 盘工具链（python / rg / ffmpeg / artifact）
│  └─ src/
│     ├─ electron/               主进程：便携布局、自检、成果、资料、工作区
│     ├─ renderer/               渲染进程：pages / components / layouts / composables / router / styles
│     ├─ api/                    真实接口客户端（endpoints.ts / contract / modules / core）
│     ├─ stores/                 7 个 Pinia store
│     └─ shared/
├─ database/
│  ├─ README.md                  数据边界与迁移状态
│  └─ migrations/                54 个顺序迁移文件（001–055，无 004），共 115 张表
├─ scripts/                      统一开发、迁移、打包、部署与验收入口
│  ├─ manage.py / .sh            统一入口：check / start / stop / test / build / export / contract
│  ├─ admin.py                   创建初始管理员
│  ├─ database.py                按编号执行迁移、校验助手路由
│  ├─ database_transfer.py       开发库 → 生产库整库迁移
│  ├─ deploy_server.py           云服务器审计、部署、客户端来源配置与验证
│  ├─ package_portable.py        U 盘工具准备与 Windows Portable 打包
│  ├─ deploy_portable.py         部署到目标 U 盘卷并生成交付清单
│  ├─ verify_portable.py         U 盘交付验收
│  ├─ restart_portable.py        重启 / 停止便携客户端进程
│  ├─ smoke_word.py              端到端冒烟：真实链路生成 Word 成果
│  ├─ smoke_word_artifact.py     冒烟用成果文件生成器
│  ├─ configure_official_assistants.py / import_official_assistants.py
│  ├─ marketplace_skills.py      导入 Skill 大厅内置数据
│  ├─ volcengine.py              火山方舟模型接入探测与配置
│  ├─ probe_model_endpoints.py   国产多模态模型端点探测
│  ├─ portable_office_tools.py / portable_tool_probes.py   U 盘办公包与工具探针
│  ├─ gen_ui.py / build_ui_spec.py                        UI 设计稿与提示词生成
│  └─ server/                    nginx.conf / dongclaw.service / provision.sh / ssh_transfer.py
├─ docs/                         24 份中文正式文档
│  ├─ README.md                  文档导航与效力说明
│  ├─ 项目基线/                   项目状态与术语
│  ├─ 总体架构/                   系统组成与数据边界
│  ├─ 后端/                       后端开发规范、接口补充清单、任务提示词
│  ├─ 管理员前端/                 导航设计、接口规范、01–06 号接口文档
│  ├─ 客户端前端/                 UI 规范、任务提示词、本地工作区任务协议、U 盘便携工具说明
│  ├─ 数据库/                     数据库开发规范
│  ├─ 模型接入/                   国产多模态模型接入规范
│  ├─ 开发指南/                   环境、启动、测试与构建
│  └─ 部署/                       云服务器部署说明
├─ assets/                       品牌与官方助手资源
│  ├─ logo.png / logo.ico
│  ├─ 01-dong文文-Word文档.png … 10-dong创创-视觉创意.png（512×512 PNG）
│  ├─ 角色说明.txt
│  └─ official-skills/           catalog.csv + 34 个助手 Skill 目录 + shared/produce-long-video
├─ demo/                         管理员后台静态视觉样稿
│  ├─ demo-2-airy.html / demo-3-console.html
│  └─ _gen/                      build.js / core.js / themes.js / serve.js（4 套主题定义）
├─ discuss/                      国产多模态模型端点探测.json（探测记录，非运行时依赖）
└─ .runtime/                     本地运行态，已被 .gitignore 忽略，不入库
   ├─ processes.json             manage.py start/stop 的进程记录
   ├─ secrets/                   安全凭据主密钥（敏感，勿提交）
   ├─ database-backups/          数据库备份（敏感，勿提交）
   ├─ portable-downloads/        Python / rg / FFmpeg 安装包缓存
   ├─ server-deploy/             SSH 部署凭据与 known_hosts（敏感，勿提交）
   └─ admin-headless-profile/    管理员端无头浏览器 profile
```

---

## 六、各端说明

### 6.1 后端（`backend/`）

- 入口：`backend/src/main/java/com/dongclaw/backend/DongclawBackendApplication.java`
  带 `@SpringBootApplication`、`@EnableAsync`、`@Scheduling`；若启动参数含 `dongclaw.command`，则在执行一次性命令后自动关闭上下文。
- 规模（实测）：主代码 910 个 Java 文件、75 个 `*Controller` 类、134 个 `*Service` 类、80 个 `*Mapper` 接口；测试 84 个类、207 个测试方法。
- 包结构：`common/`（横切基础设施）+ `module/<业务域>/{controller,service,mapper,model,support,provider}`，共 22 个业务模块目录（`ai` 内还嵌套 `ai/integration`）。
- 横切基础设施（`common/`）：

| 类 | 作用 |
|---|---|
| `common/api/ApiResponse.java` | 统一响应：`code` / `message` / `data` / `errors` / `requestId` / `timestamp` |
| `common/api/PageQuery.java`、`PageResult.java`、`ApiFieldError.java` | 分页入参与结果、字段级错误 |
| `common/error/BusinessCode.java`、`BusinessException.java`、`GlobalExceptionHandler.java` | 业务码、业务异常与全局异常转换 |
| `common/web/RequestIdFilter.java`、`RequestContext.java` | 请求 ID 注入与请求级上下文 |
| `common/web/AdminPrincipal.java`、`UserPrincipal.java` | 管理端 / 客户端身份主体 |
| `common/web/ApiCorsConfiguration.java` | `/api/**` CORS，允许来源由 `dongclaw.web.allowed-origins` 决定 |
| `common/web/AdminOpenApiConfiguration.java` | springdoc 分组：`admin`、`client` |
| `common/web/ClientIpResolver.java` | 真实客户端 IP 解析（供限流与风控） |
| `common/security/DigestService.java`、`IdentityProtection.java` | 摘要与身份保护 |
| `common/media/QrCodeDataUriService.java` | 二维码 Data URI（渠道绑定、微信登录） |
| `common/util/PublicIdGenerator.java` | 对外 ID 生成 |

- 业务模块清单（目录名 → 关键类）：

| 模块 | 关键 Controller | 关键 Service（节选） | 职责 |
|---|---|---|---|
| `ai` | `AiConnectionController`、`AiModelController`、`AiSceneRouteController`、`AiModelPriceController`、`PointBillingRuleController`、`AiTaskController`、`AiUsageController`、`AiMonitoringController`、`ClientAiTaskController` | `AiConnectionService`、`AiModelService`、`AiSceneRouteService`、`AiModelPriceService`、`PointBillingRuleService`、`PointBillingFormulaService`、`AiTaskService`、`ClientAiTaskCreationService`、`ClientAiTaskExecutionService`、`ClientAiTaskLifecycleService`、`ClientMultimodalTaskExecutionService`、`ClientTaskStreamService`、`ClientVideoProductionPlanService`、`AiTextProviderService`、`AiMediaProviderService`、`AiUsageService`、`WebResearchService`、`AiConnectionSynchronizationService`、`AiMonitoringService` | 模型连接、模型目录、场景路由、价格、积分规则、任务执行与用量监控 |
| `ai.integration` | `AiIntegrationController` | `AiIntegrationService` | 一键式 AI 服务接入编排与校验 |
| `assistant` | `OfficialAssistantController`、`ClientOfficialAssistantController`、`ClientCustomAssistantController`、`AdminCustomAssistantController`、`OfficialAssistantManifestController` | `OfficialAssistantService`、`OfficialAssistantImportService`、`OfficialAssistantManifestService`、`CustomAssistantService`、`AssistantWizardService`、`AssistantWizardAiService`、`AssistantWizardSettlementService`、`AssistantNameService`、`AssistantExecutionProfileService`、`CustomAssistantMetricsService` | 官方助手、清单发布、自定义助手与 AI 创建向导、执行画像 |
| `audit` | `PointCostAuditController` | `PointCostAuditService` | 积分成本核对（明细与项目） |
| `auth` | `AdminAuthController`、`AdminOperationLogController` | `AdminAuthenticationService`、`AdminLoginFailureService`、`AdminOperationLogService`、`AdminProvisioningService` | 管理员认证、会话、失败锁定、操作日志、初始管理员创建 |
| `avatar` | `AdminAvatarLibraryController`、`ClientAvatarController`、`PublicAvatarController` | `AvatarLibraryService`、`AvatarGroupService`、`AvatarResourceAdminService`、`AvatarReviewService`、`AvatarSettingsService` | 头像库、上传设置、审核与公开资源 |
| `boot` | `ClientBootSelfCheckController` | `BootSelfCheckService` | 客户端启动自检与版本检查（`/api/client/v1/boot`） |
| `channel` | `AdminChannelController`、`AdminChannelBindingController`、`AdminChannelTaskController`、`ClientChannelController`、`ClientChannelTaskController`、`ChannelGatewayCallbackController`、`ChannelGatewayTaskController` | `ChannelTaskService`、`ClientChannelBindingService`、`ClientPresenceService`、`AdminChannelService`、`AdminChannelBindingService`、`AdminChannelQueryService`、`ChannelBindingCallbackService`、`ChannelGatewaySecurityService` | 五个手机聊天渠道的配置、绑定、任务与网关联调 |
| `content` | `AdminLegalDocumentController`、`AdminAnnouncementController`、`ClientAgreementController`、`ClientAnnouncementController` | `LegalDocumentService`、`AnnouncementService` | 协议版本、公告与确认 |
| `conversation` | `ClientConversationController` | `ClientSessionService`、`ClientMessageService`、`ClientSessionContextService`、`MessageContentRetentionService` | 会话、消息、上下文压缩与正文限期保留 |
| `dashboard` | `DashboardController` | `DashboardService` | 经营仪表盘统计（支持 `DashboardRange`） |
| `exception` | `SystemExceptionController` | `SystemExceptionService` | 系统异常中心与处理动作 |
| `local` | `ClientLocalFileController` | `ClientLocalActionService`、`ClientLocalCapabilityService`、`WorkspaceActionPlanService`、`PortableArtifactPlanService`、`ArtifactFileNameService` | 本地工作区动作计划、能力边界与成果文件命名 |
| `message` | `MessageConfigurationController`、`MessageQueryController`、`VerificationCodeController` | `MessageConfigurationService`、`MessageDeliveryService`、`MessageQueryService`、`MessageTestSendService`、`MessageValidationService`、`MessageAvailabilityService`、`VerificationCodeService` | 短信通道配置、发送、投递查询与验证码 |
| `payment` | `ClientRechargeController`、`ClientInvoiceController`、`AdminInvoiceController`、`AdminPaymentQueryController`、`PaymentCallbackController`、`PaymentConfigurationController`、`PaymentRefundController`、`RechargePackageController`、`InvoiceConfigurationController`、`PaymentReconciliationController` | `RechargeOrderService`、`PaymentOrderProviderService`、`PaymentConfigurationService`、`PaymentProviderValidationService`、`PaymentCallbackService`、`PaymentCallbackSettlementService`、`PaymentQueryService`、`PaymentRefundService`、`PaymentRefundProviderService`、`PaymentRefundTransactionService`、`PaymentReconciliationService`、`PaymentInvoiceService`、`InvoiceConfigurationService` | 充值、支付、回调验签、退款、对账、开票 |
| `point` | `AdminPointController`、`ClientPointController`、`GiftRuleController` | `AdminPointService`、`ClientPointService`、`GiftRuleService`、`RegistrationGiftService` | 积分账户、流水、调整、赠送规则 |
| `security` | `SecurityCredentialController`、`SecurityPolicyController`、`SecurityEventController` | `SecurityPolicyService`、`SecurityEventService`、`CredentialCipherService` | 安全凭据（密文）、安全策略、登录与风险事件 |
| `settings` | `ClientSettingsController`、`ClientNotificationController` | `ClientSettingsService` | 客户端偏好、隐私、临时存储、通知 |
| `skill` | `AdminSkillController`、`AdminUserSkillController`、`ClientSkillController` | `SkillAdminService`、`SkillVersionAdminService`、`SkillMarkdownImportService`、`SkillCatalogService`、`SkillInstallationService`、`SkillInstallationQueryService`、`SkillExecutionContextService`、`SkillInstallationAdminQueryService` | Skill 市场、版本、安装批次、执行上下文 |
| `supportrequest` | `AdminUserServiceRequestController`、`ClientCancellationRequestController` | `UserServiceRequestService` | 用户服务请求与注销申请 |
| `system` | `HealthController`、`AdminSystemStatusController`、`AdminSystemMetadataController` | `SystemStatusService`、`SystemMetadataService` | 健康检查、系统状态与元数据 |
| `user` | `AdminUserController`、`AdminUserAssociationController`、`AdminDeviceBindingController`、`ClientDeviceController` | `AdminUserService`、`AdminUserAssociationService`、`ClientDeviceBindingService`、`DeviceBindingService` | 用户、设备（U 盘）绑定、解绑与重绑审批 |
| `userauth` | `ClientAuthenticationController`、`ClientLoginMethodController`、`WechatLoginController`、`DevelopmentAuthenticationController`、`UserAuthConfigurationController` | `UserAuthenticationService`、`UserSessionIssuanceService`、`UserAuthConfigurationService`、`UserAuthDependencyValidationService`、`WechatLoginService`、`WechatLoginCompletionService`、`DevelopmentUserLoginService` | 用户认证、会话签发、登录方式配置、微信扫码登录 |

- AI 协议适配器（`module/ai/provider/`）：
  - `AiConnectionProtocol` 仅两个取值：`OPENAI_COMPATIBLE`、`ANTHROPIC_COMPATIBLE`（`module/ai/model/connection/AiConnectionProtocol.java`）。
  - `AiAdapterRegistry` 按协议查找适配器；实现类为 `OpenAiCompatibleAdapter`、`OpenAiMediaCompatibleClient`（图片/视频生成）、`AnthropicCompatibleAdapter`、`OpenAiStreamDecoder`、`OpenAiTimedStreamReader`。
  - 两个适配器均以 `Accept: text/event-stream` 读取上游流式响应。
  - 场景能力枚举 `AiSceneCapability`：`TEXT_GENERATION`、`IMAGE_UNDERSTANDING`、`IMAGE_GENERATION`、`VIDEO_GENERATION`。
  - 火山方舟接入由 `module/ai/support/bootstrap/VolcengineAiBootstrapRunner` 以 `dongclaw.command=configure-volcengine-ai` 一次性写入。
- 支付供应商实现：`payment/provider/WechatPayClient.java`、`AlipayClient.java`、`PaymentCallbackVerifier.java`、`PaymentTradeQueryClient.java`、`PaymentOrderCloseClient.java`、`PaymentKeySupport.java`。
- 短信供应商实现：`message/provider/AliyunSmsClient.java`；`MessageProviderCode` 目前只有 `ALIYUN_SMS`（阿里云短信）。
- 渠道网关安全：`channel/support/ChannelGatewaySecurityService` 使用 HMAC 校验回调签名，时间窗口 300 秒，密钥取自 `SecurityCredentialPurpose.CHAT_CHANNEL_SECRET` 凭据。
- 一次性命令（`dongclaw.command` 启动参数）：

| 命令 | 实现类 |
|---|---|
| `create-admin` | `module/auth/support/AdminProvisioningRunner` |
| `reset-admin-password` | `module/auth/support/AdminProvisioningRunner` |
| `import-official-assistants` | `module/assistant/support/OfficialAssistantBootstrapRunner` |
| `configure-marketplace-skills` | `module/skill/support/bootstrap/MarketplaceSkillBootstrapRunner` |
| `configure-volcengine-ai` | `module/ai/support/bootstrap/VolcengineAiBootstrapRunner` |

### 6.2 Admin 控制台（`admin/`）

- 独立 npm 工程，Vue 3 + Element Plus，源码在 `admin/src/`。
- 导航结构（`admin/src/config/navigation.ts`，5 组 26 个页面键）：

| 分组 | 页面 |
|---|---|
| 数据中心 | 经营仪表盘 `/dashboard`、异常中心 `/exceptions` |
| 用户与账务 | 用户列表 `/users`、充值订单 `/billing/orders`、积分流水 `/billing/points`、套餐与赠送 `/billing/packages`、支付渠道 `/billing/payments`、发票管理 `/billing/invoices`、用户请求 `/billing/requests` |
| AI 运营 | 任务记录 `/ai/tasks`、用量与成本 `/ai/usage`、积分成本核对 `/ai/point-audit`、AI 服务监控 `/ai/monitoring` |
| 产品配置 | 官方 dong虾 `/product/official-assistants`、用户头像库 `/product/avatars`、Skill 大厅管理 `/product/skills`、AI 服务接入 `/product/ai-services`、手机聊天渠道 `/product/channels`、客户端版本 `/product/releases`、协议与公告 `/product/content` |
| 系统管理 | 账号与登录 `/system/account-login`、消息与验证码 `/system/messages`、安全与风控 `/system/security`、系统状态 `/system/status`、操作记录 `/system/operation-logs`、基础设置 `/system/settings` |

- 路由与守卫：`admin/src/router/index.ts` 用 `createWebHistory()`；除 `/login` 外全部挂在 `AdminShell` 下并受 `useAuthStore().authenticated` 守卫。
- 页面实现模式：`pages/resources/ResourcePage.vue` + `pages/resources/descriptors/**` 描述符驱动（表格、表单、行内动作），详情页走 `pages/details/EntityDetailPage.vue` + `pages/details/definitions/**`；AI 服务接入与积分成本核对有专属页面。
- 接口层：`api/core/http.ts` 基于 `openapi-fetch`，`baseUrl` 取 `import.meta.env.VITE_API_BASE_URL || window.location.origin`，`credentials: "include"`；请求注入 `Authorization: Bearer`、`Accept-Language: zh-CN`、`X-Client-Version: admin-ui/0.1.0`、`X-Request-Id`；401 时带 `X-CSRF-Token` 调用 `POST /api/admin/v1/auth/refresh` 后重试一次，仍失败则跳转 `/login`。
- 契约生成：`npm run generate:api` 用 `openapi-typescript` 从后端 `http://127.0.0.1:18080/api/openapi.json/admin` 生成 `admin/src/api/generated/schema.d.ts`。
- 构建/检查：`npm run type-check`（vue-tsc）、`npm run test`（`vitest run && npm run type-check`）、`npm run build`（先 type-check 再 `vite build`）。
- 开发服务器：`admin/vite.config.ts` 固定 `host: 127.0.0.1`、`port: 5173`，`/api` 代理到 `http://127.0.0.1:18080`；`publicDir` 指向 `../client/public`（与客户端共用品牌资源）；测试环境为 `jsdom`。
- 尚未提供 `admin/README.md`（`docs/README.md` 中提到的该文件当前不存在，待确认是否为缺失）。

### 6.3 客户端（`client/`）

- 独立 npm 工程，Electron 主进程 + Vue 3 渲染进程，源码在 `client/src/`。
- 进程划分：
  - `src/electron/main.ts` 注册三个自定义协议（`dongclaw-app`、`dongclaw-material`、`dongclaw-result`）、把 `userData` 指向 `dongclaw-data/app-state`，并注册 40 余个 `dongclaw:*` IPC 处理器（设备指纹、U 盘授权、存储、成果、资料、工作区、自检、日志、版本等）。
  - `src/renderer/**` 提供 61 个 `.vue` 页面与 37 个组件文件。
- 便携目录布局（`client/src/electron/self-check/portable.ts`）：

```text
<U 盘>\dongclaw\
├─ dongclaw-<version>-windows-portable.exe
├─ license.key
├─ delivery-manifest.json
├─ tools-manifest.json
├─ 工具说明.md
├─ tools\                      # 由 client/runtime/tools 部署而来
│  ├─ tool-probes.json
│  ├─ python\  rg\  ffmpeg\  artifact\
└─ dongclaw-data\
   ├─ app-state\               # Electron userData
   ├─ workspaces\
   ├─ materials\
   ├─ results\                 # 含 .results-index.json
   ├─ temp\
   └─ logs\self-check-latest.json
```

  便携根目录解析顺序：`DONGCLAW_PORTABLE_ROOT` → `PORTABLE_EXECUTABLE_DIR` → 打包后 EXE 所在目录 → 开发模式 `client/.portable-dev`。客户端不把盘符写死。
- 品牌功能栏（`src/renderer/components/shell/FunctionRail.vue`）：四个主入口 **工作台 / 成果 / Skill 大厅 / 手机连接**，底部为 U 盘状态、积分、用户；离线时 Skill 大厅与积分置灰并给出原因。
- 页面路由（`src/renderer/router/index.ts`，hash 模式）覆盖 13 组：启动与授权、登录注册、工作台与会话、会话资料、助手创建、Skill 大厅、成果区、积分、手机渠道、设置、U 盘授权、关于与法务、错误页。
- 状态管理：`src/stores/` 下 7 个 Pinia store（`assistant-store`、`connection-store`、`device-store`、`points-store`、`preferences-store`、`session-store`、`workspace-store`）。
- 接口层：`src/api/core/http.ts` 要求 `VITE_DC_API_BASE_URL`，缺失时直接抛出 `CLIENT_API_BASE_URL_MISSING`，代码中不写死域名或端口；默认超时 20 秒；只有 `GET` 会按 `retry` 参数重试，非幂等请求不自动重试以免重复扣费；统一注入 `Authorization`、`Accept-Language: zh-CN`、`X-Request-Id`、`X-Client-Version`、`Idempotency-Key`。
- 等待类流程抽象：`src/api/core/live-channel.ts` 由后端返回的 `nextPollAfterMs` 驱动轮询，并为后续替换为 WSS 保留同一调用面。
- 本地工作区执行边界（`src/electron/workspace-runtime.ts`、`workspace-python-policy.ts`、`docs/客户端前端/本地工作区任务协议.md`）：动作类型 `READ_TEXT` / `WRITE_TEXT` / `SEARCH_TEXT` / `RUN_PYTHON`，每批最多 20 个动作，仅允许工作区相对路径，禁止绝对路径、UNC 与 `..` 穿越，写入上限 2 MiB，Python 使用内置解释器并启用隔离模式与审计策略。
- 打包：`electron-builder --win portable`（`npm run package:portable`），`appId: com.dongclaw.client`，`productName: dongclaw`，`asar: true`，产物 `dongclaw-${version}-windows-portable.exe`，输出到 `client/release/`。
  ⚠️ `client/package.json` 的 `build.afterPack` 指向 `build/after-pack.mjs`，但该目录不存在于仓库，且 `.gitignore` 中的 `build/` 规则会忽略它 —— **新克隆执行打包前需确认此文件来源（待确认）**。

---

## 七、数据库设计

- 目标库：MySQL 8，库名 `dongclaw`，字符集在建库脚本中为 `utf8mb4` / `utf8mb4_0900_ai_ci`（`scripts/server/provision.sh`）。
- 迁移：`database/migrations/` 共 **54 个**顺序 SQL 文件，编号 `001`–`055`（**没有 `004`**）。`database/README.md` 仍写着「连续到 048」，与仓库实际文件不一致（文档滞后，以文件为准）。
- 表数量：迁移中 `CREATE TABLE` 合计 **115 张**。
- 迁移按能力分组：

| 编号 | 主题 | 新建表（真实表名） |
|---|---|---|
| `001` | 核心账户与设备 | `users`、`usb_devices`、`device_bindings`、`point_accounts`、`point_transactions`、`recharge_orders`、`ai_tasks`、`client_releases` |
| `002` | 管理员认证与审计 | `admin_roles`、`administrators`、`administrator_role_assignments`、`admin_sessions`、`admin_operation_logs` |
| `003` | 用户积分运营 | `point_adjustment_requests`、`device_rebinding_approvals` |
| `005` | 消息与验证码 | `message_providers`、`message_provider_configurations`、`message_templates`、`message_deliveries`、`verification_codes` |
| `006` | 用户认证会话 | `user_auth_configurations`、`user_auth_required_agreements`、`user_sessions`、`user_agreement_acceptances`、`wechat_login_sessions` |
| `007` | 支付与账务 | `payment_channels`、`payment_channel_configurations`、`recharge_packages`、`payment_callbacks`、`payment_refunds`、`invoice_requests`、`invoice_issue_records`、`payment_reconciliations` |
| `008` | AI 服务与计费 | `ai_service_connections`、`ai_service_connection_versions`、`ai_models`、`ai_model_price_versions`、`ai_scene_routes`、`point_billing_rules`、`ai_task_stages`、`ai_usage_records`、`ai_connection_snapshots`、`ai_task_point_refunds` |
| `009`–`015` | 场景路由能力、退款幂等、助手/会话/任务上下文、清单、消息幂等、任务生命周期与兼容 | 仅结构变更 |
| `011` | 助手与会话 | `official_assistants`、`official_assistant_versions`、`chat_sessions`、`chat_messages` |
| `012` | 官方助手清单 | `official_assistant_manifests`、`official_assistant_manifest_items` |
| `016` | 头像库 | `avatar_groups`、`avatar_resources`、`avatar_upload_settings`、`avatar_allowed_media_types`、`avatar_reviews`、`avatar_library_revisions` |
| `017` | 自定义助手 | `custom_assistant_creation_settings`、`assistant_wizard_sessions`、`assistant_wizard_turns`、`assistant_wizard_suggested_replies`、`assistant_wizard_confirmed_fields`、`custom_assistants`、`custom_assistant_role_versions`、`custom_assistant_role_items`、`custom_assistant_role_examples`、`custom_assistant_creation_requests` |
| `018` | 创建向导 AI 草稿 | `assistant_wizard_role_items`、`assistant_wizard_role_examples`、`assistant_wizard_ai_calls` |
| `019`、`022` | 自定义助手会话任务上下文、安装更新上下文 | 仅结构变更 |
| `020` | Skill 市场 | `skill_categories`、`skills`、`skill_versions`、`skill_version_items`、`skill_version_examples`、`skill_version_permissions`、`skill_version_relations`、`skill_installations`、`skill_installation_steps` |
| `021`、`023` | 安装批次与批次历史 | `skill_installation_batches`、`skill_installation_batch_items` |
| `024` | 聊天正文限期保留 | 仅结构变更 |
| `025` | 手机聊天渠道 | `chat_channels`、`chat_channel_versions`、`chat_channel_permissions`、`chat_binding_sessions`、`chat_bindings`、`chat_channel_events`、`client_presence_sessions` |
| `026` | 渠道任务元数据 | `chat_channel_tasks` |
| `027` | 客户端版本、协议与公告 | `client_release_components`、`legal_documents`、`client_announcements`、`announcement_acknowledgements` |
| `028` | 用户服务请求 | `user_service_requests`、`user_service_request_records` |
| `029` | 微信登录回调安全 | `wechat_login_session_agreements` |
| `030` | 客户端设置与通知 | `user_preferences`、`user_notifications` |
| `031` | 系统设置 | `system_settings` |
| `032` | 安全策略与事件 | `security_policy_versions`、`security_policy_ip_ranges`、`security_login_events`、`security_risk_events` |
| `033` | 系统异常中心 | `system_exceptions`、`system_exception_actions` |
| `034` | 赠送规则与开票配置 | `gift_rule_versions`、`gift_grants`、`invoice_configuration_versions` |
| `035` | 设备绑定冲突 | `device_binding_conflicts` |
| `036` | 本地工作区动作 | `ai_local_action_batches`、`ai_local_actions` |
| `037`–`043` | 官方多 Skill、任务 Skill 上下文、积分成本核对、套餐删除、内置 Skill、计费规则显示名 | `ai_task_skill_contexts`、`point_cost_audits`、`point_cost_audit_items`、`official_assistant_builtin_skills` |
| `044` | 多模态任务输入 | `ai_task_media_inputs` |
| `045`—`055` | 火山方舟价格、会话上下文压缩、向导默认值、Skill 大厅清理、多模态场景路由、积分预留可见性、积分限额与流式预算、只读本地路径等 | `chat_session_contexts` 等 |

- 支持性表（无独立 `CREATE TABLE`，只做列/约束变更）：`009`、`010`、`013`、`014`、`015`、`019`、`022`、`024`、`037`、`038`（部分）、`040`、`042`、`043`、`045`、`047`–`055`。
- 账务与并发规则：积分使用不可变流水；退款待确认期间积分冻结，仅在供应商给出明确结果时扣减或释放；任务、消息、支付回调均带幂等键/幂等结构（`003`、`010`、`013`、`015`、`007`）。
- 数据边界（`database/README.md` 与迁移结构一致）：
  - Access Token、Refresh Token、验证码、幂等键、硬件组合指纹只保存摘要或带盐不可逆摘要。
  - 支付、消息、AI、聊天平台 Secret 以安全凭据密文存储，数据库不保存主密钥或可回读明文。
  - 聊天正文只在明确保留窗口内中转，不永久保存；U 盘绝对路径、原始硬件指纹、容量与剩余空间不进入云端库。

---

## 八、REST API 一览

- API 文档：springdoc 在 `/api/openapi.json` 暴露整体契约，并分为 `admin`（`/api/admin/v1/**`）与 `client`（`/api/client/v1/**`、`/api/public/v1/**`）两组（`common/web/AdminOpenApiConfiguration.java`）。
- 统一响应体：`{ code, message, data, errors, requestId, timestamp }`，成功码为 `COMMON_SUCCESS`。
- 实测规模（对 75 个 `*Controller` 类统计方法级映射注解）：
  - 管理端：**46 个控制器、206 个方法映射**（`docs/管理员前端/管理员前端接口文档总览.md` 记为 210 个，存在口径差异）。
  - 客户端 + 公开：**25 个控制器、123 个方法映射**（`client/README.md` / `docs/开发指南/开发指南.md` 记为 118 个）。
  - 网关、支付回调与健康检查：3 个控制器、4 个方法映射。
- 真实基础路径（每个路径都对应仓库内真实控制器）：

| 基础路径 | 控制器 | 说明 |
|---|---|---|
| `/api/v1/health` | `module/system/controller/HealthController` | 运维探活 |
| `/api/admin/v1/auth` | `module/auth/controller/AdminAuthController` | 管理员登录/刷新/登出/当前身份 |
| `/api/admin/v1/operation-logs` | `module/auth/controller/AdminOperationLogController` | 操作记录 |
| `/api/admin/v1/dashboard` | `module/dashboard/controller/DashboardController` | 经营仪表盘 |
| `/api/admin/v1/users`、`/api/admin/v1/users/{userId}` | `AdminUserController`、`AdminUserAssociationController`、`AdminDeviceBindingController` | 用户、关联、设备绑定 |
| `/api/admin/v1/point-transactions`、`/api/admin/v1/point-adjustments` | `module/point/controller/AdminPointController` | 积分运营 |
| `/api/admin/v1/gift-rules` | `GiftRuleController` | 赠送规则 |
| `/api/admin/v1/point-billing-rules` | `module/ai/controller/PointBillingRuleController` | 积分计费规则 |
| `/api/admin/v1/point-cost-audits` | `module/audit/controller/PointCostAuditController` | 积分成本核对 |
| `/api/admin/v1/ai-service-connections` | `module/ai/controller/AiConnectionController` | AI 服务连接 |
| `/api/admin/v1/models`、`/api/admin/v1/model-price-versions` | `AiModelController`、`price/AiModelPriceController` | 模型与价格版本 |
| `/api/admin/v1/scene-routes` | `AiSceneRouteController` | 场景路由 |
| `/api/admin/v1/ai-tasks`、`/api/admin/v1/ai-service-usage-records` | `AiTaskController`、`AiUsageController` | 任务与用量 |
| `/api/admin/v1`（监控） | `AiMonitoringController` | AI 服务监控 |
| `/api/admin/v1/ai-integrations` | `module/ai/integration/controller/AiIntegrationController` | AI 服务接入编排 |
| `/api/admin/v1/official-assistants`、`/api/admin/v1/official-assistants/manifest` | `OfficialAssistantController`、`OfficialAssistantManifestController` | 官方助手与清单 |
| `/api/admin/v1/custom-assistants` | `AdminCustomAssistantController` | 自定义助手 |
| `/api/admin/v1/avatar-library` | `AdminAvatarLibraryController` | 头像库 |
| `/api/admin/v1/skills`、`/api/admin/v1/skill-categories`（`AdminSkillController` 类级基础路径为 `/api/admin/v1`）、`/api/admin/v1/users/{userId}/skill-installations` | `AdminSkillController`、`AdminUserSkillController` | Skill 管理与用户安装 |
| `/api/admin/v1/chat-channels`、`/api/admin/v1/chat-bindings`、`/api/admin/v1/chat-tasks` | `AdminChannelController`、`AdminChannelBindingController`、`AdminChannelTaskController` | 手机聊天渠道 |
| `/api/admin/v1/payment-channel-configurations`、`/api/admin/v1/recharge-packages`、`/api/admin/v1/invoice-configurations` | `PaymentConfigurationController`、`RechargePackageController`、`invoice/InvoiceConfigurationController` | 支付与开票配置 |
| `/api/admin/v1`（支付查询/退款） | `AdminPaymentQueryController`、`PaymentRefundController` | 订单、回调、退款 |
| `/api/admin/v1/invoice-requests` | `AdminInvoiceController` | 发票处理 |
| `/api/admin/v1/reconciliations` | `reconciliation/PaymentReconciliationController` | 逐笔对账 |
| `/api/admin/v1/message-provider-configurations`、`/api/admin/v1`（消息查询） | `MessageConfigurationController`、`MessageQueryController` | 消息通道 |
| `/api/admin/v1/user-auth` | `UserAuthConfigurationController` | 用户登录方式配置 |
| `/api/admin/v1/security/credentials`、`/api/admin/v1/security/policies`、`/api/admin/v1/security` | `SecurityCredentialController`、`SecurityPolicyController`、`SecurityEventController` | 安全凭据、策略与事件 |
| `/api/admin/v1/legal-documents`、`/api/admin/v1/announcements` | `AdminLegalDocumentController`、`AdminAnnouncementController` | 协议与公告 |
| `/api/admin/v1/user-service-requests` | `AdminUserServiceRequestController` | 用户服务请求 |
| `/api/admin/v1/exceptions` | `SystemExceptionController` | 异常中心 |
| `/api/admin/v1/system` | `AdminSystemStatusController`、`AdminSystemMetadataController` | 系统状态与元数据 |
| `/api/client/v1/auth` | `ClientAuthenticationController`（另有 `DevelopmentAuthenticationController` 同路径） | 登录、验证码登录、刷新、登出、当前身份 |
| `/api/client/v1/auth/login-methods` | `ClientLoginMethodController` | 可用登录方式 |
| `/api/client/v1/auth/verification-codes` | `VerificationCodeController` | 下发验证码 |
| `/api/client/v1/auth/login/wechat` | `WechatLoginController` | 微信扫码登录 |
| `/api/client/v1/agreements` | `ClientAgreementController` | 协议版本与确认 |
| `/api/client/v1/boot` | `ClientBootSelfCheckController`、`ClientAnnouncementController` | 启动自检、版本检查、公告 |
| `/api/client/v1/devices` | `ClientDeviceController` | U 盘绑定、冲突、授权核验、存储 |
| `/api/client/v1/assistants`、`/api/client/v1/assistants/official` | `ClientCustomAssistantController`、`ClientOfficialAssistantController` | 助手目录、创建向导、角色说明 |
| `/api/client/v1/avatars`、`/api/public/v1/avatar-resources` | `ClientAvatarController`、`PublicAvatarController` | 头像候选与公开资源 |
| `/api/client/v1/sessions` | `ClientConversationController` | 会话、消息、导出、上下文压缩、搜索 |
| `/api/client/v1/sessions/{sessionId}/materials` | 同上（资料子资源） | 资料上传、列表、删除 |
| `/api/client/v1/tasks` | `ClientAiTaskController` | 任务创建、积分预估、确认、状态、事件流、取消、重试、本地动作、Skill 权限提示 |
| `/api/client/v1/results` | 成果接口 | 成果列表、详情、预览、下载、引用、删除 |
| `/api/client/v1/skills` | `ClientSkillController` | Skill 大厅、安装、启用、更新、卸载 |
| `/api/client/v1/points` | `ClientPointController`、`ClientRechargeController` | 余额、流水、充值下单、支付意图、订单状态 |
| `/api/client/v1/points/invoice-requests` | `ClientInvoiceController` | 开票申请 |
| `/api/client/v1/chat-channels`、`/api/client/v1/chat-channel-tasks` | `ClientChannelController`、`ClientChannelTaskController` | 渠道绑定与任务 |
| `/api/client/v1/settings`（含注销申请） | `ClientSettingsController`、`ClientCancellationRequestController` | 偏好、隐私、账号安全、临时存储、安全退出、注销 |
| `/api/client/v1/notifications` | `ClientNotificationController` | 通知与已读 |
| `/api/client/v1`（本地文件） | `module/local/controller/ClientLocalFileController` | 客户端本地文件与动作协同 |
| `/api/channel-gateway/v1/callbacks`、`/api/channel-gateway/v1/tasks` | `ChannelGatewayCallbackController`、`ChannelGatewayTaskController` | 手机渠道网关回调与任务，按渠道密钥 HMAC 验签 |
| `/api/payment/v1/callbacks/wechat/{configurationId}`、`/api/payment/v1/callbacks/alipay/{configurationId}` | `module/payment/controller/PaymentCallbackController` | 支付结果回调：微信走 JSON + `Wechatpay-Timestamp/Nonce/Signature` 头，支付宝走 form-urlencoded 并回 `text/plain` |

- 客户端侧接口常量清单位于 `client/src/api/endpoints.ts`（按 `authEndpoints` / `agreementEndpoints` / `deviceEndpoints` / `bootEndpoints` / `assistantEndpoints` / `avatarEndpoints` / `sessionEndpoints` / `taskEndpoints` / `fileEndpoints` / `skillEndpoints` / `pointsEndpoints` / `channelEndpoints` / `settingsEndpoints` 分组），该文件注释明确要求「每个页面按钮都必须能在这里找到唯一的目标接口路径」。
- 请求头约定（`common/web/ApiCorsConfiguration.java` 允许列表可验证）：`Authorization`、`Accept-Language`、`Content-Type`、`Idempotency-Key`、`X-Client-Version`、`X-Connection-Token`、`X-CSRF-Token`、`X-Idempotency-Key`、`X-Release-Channel`、`X-Request-Id`；响应暴露 `X-CSRF-Token` 与 `X-Request-Id`。
- `credentials` 允许携带：CORS `allowCredentials(true)`，`maxAge 3600`。

---

## 九、配置项与环境变量

### 9.1 后端 `application.yml`（唯一配置文件）

| 配置键 / 环境变量 | 默认值或说明 |
|---|---|
| `server.port` / `SERVER_PORT` | 默认 `18080`；生产部署时 Nginx 反代到 `18081`（`scripts/server/nginx.conf`） |
| `server.forward-headers-strategy` | `framework` |
| `spring.application.name` | `dongclaw-backend` |
| `spring.application.version` | `@project.version@`（构建期注入，供系统状态页显示） |
| `spring.datasource.driver-class-name` | `com.mysql.cj.jdbc.Driver` |
| `SPRING_DATASOURCE_URL` | JDBC 连接串，默认指向本机 `127.0.0.1:3306/dongclaw`（`utf8`、`Asia/Shanghai`、`useSSL=false`） |
| `SPRING_DATASOURCE_USERNAME` | 数据库账号 |
| `SPRING_DATASOURCE_PASSWORD` | 数据库口令（**配置文件内含仅用于本机开发库的默认占位值，见第十章**） |
| `mybatis.configuration.map-underscore-to-camel-case` | `true` |
| `mybatis.configuration.default-enum-type-handler` | `org.apache.ibatis.type.EnumTypeHandler` |
| `management.endpoints.web.exposure.include` | `health,info` |
| `springdoc.api-docs.path` | `/api/openapi.json` |
| `springdoc.default-flat-param-object` | `true` |
| `logging.config` | `classpath:logback-spring.xml` |
| `DONGCLAW_LOG_DIR` | 日志目录，`logback-spring.xml` 中 `${DONGCLAW_LOG_DIR:-../logs}`，按天滚动、保留 14 天 |
| `dongclaw.web-research.enabled` / `DONGCLAW_WEB_RESEARCH_ENABLED` | 默认 `true`，联网研究能力开关 |
| `dongclaw.development-login.enabled` / `DONGCLAW_DEVELOPMENT_LOGIN_ENABLED` | 默认 `false`；开启时才注册开发登录接口（`UserAuthConfigurationService` 读取） |
| `dongclaw.web.allowed-origins` / `DONGCLAW_ALLOWED_ORIGINS` | CORS 允许来源，默认含 `http://127.0.0.1:5173`、`http://127.0.0.1:5174` 及对应 `localhost` |
| `DONGCLAW_CREDENTIAL_MASTER_KEY` | 安全凭据主密钥：32 字节随机数的 Base64（AES-256-GCM）；未配置或格式错误时凭据相关接口返回明确 503 |

### 9.2 脚本与其他环境变量

| 变量 | 使用位置 | 用途 |
|---|---|---|
| `DONGCLAW_DB_NAME` | `scripts/database.py` | 迁移目标库名，默认 `dongclaw` |
| `DONGCLAW_DB_USER` | `scripts/database.py` | 迁移使用的数据库账号，回退到 `SPRING_DATASOURCE_USERNAME`，再回退 `root` |
| `DONGCLAW_DB_PASSWORD` | `scripts/database.py`、`scripts/database_transfer.py` | 迁移口令；未设置时回退 `SPRING_DATASOURCE_PASSWORD` |
| `DONGCLAW_LOCAL_DB_PASSWORD` | `scripts/database_transfer.py` | 整库迁移时的本机库口令 |
| `DONGCLAW_ADMIN_USERNAME` / `DONGCLAW_ADMIN_PASSWORD` | `scripts/configure_official_assistants.py`、`scripts/database_transfer.py` | 自动化脚本使用的管理员账号 |
| `DONGCLAW_SSH_PASSWORD` | `scripts/database_transfer.py` | 数据库迁移用 SSH 口令（未设置则交互输入） |
| `DONGCLAW_ADMIN_RESET` | `scripts/server/provision.sh` | 为 `true` 时在部署阶段重置管理员口令 |
| `DONGCLAW_NPM_REGISTRY` | `scripts/package_portable.py` | 打包时使用的 npm registry |
| `DONGCLAW_IMG_BASE` / `DONGCLAW_IMG_KEY` | `scripts/gen_ui.py` | UI 设计稿生成服务的地址与密钥（**只从环境读取，未硬编码**） |
| `DONGCLAW_PORTABLE_ROOT` / `PORTABLE_EXECUTABLE_DIR` / `PORTABLE_EXECUTABLE_FILE` | `client/src/electron/**` | 便携根目录与 EXE 定位 |
| `VITE_DC_API_BASE_URL` | `client/src/api/core/http.ts` | 客户端后端地址（必填，代码不写死） |
| `VITE_DC_DEV_LOGIN` | `client/vite.config.ts` | 置为 `true` 时**生产构建直接抛错**，防止开发登录进入发布包 |
| `VITE_DEV_SERVER_URL` | `client/src/electron/main.ts` | Electron 开发模式加载的渲染地址 |
| `VITE_API_BASE_URL` | `admin/src/api/core/http.ts` | 管理员端 API 地址，缺省取 `window.location.origin` |
| `ELECTRON_BUILDER_NSIS_DIR` / `ELECTRON_BUILDER_NSIS_RESOURCES_DIR` | `scripts/package_portable.py` | 打包时自动探测并设置 |

> 仓库内**没有** `.env`、`.env.example`、Dockerfile 或 CI 配置；也没有根 `package.json`。配置来源只有 `application.yml`、systemd 的 `/etc/dongclaw/dongclaw.env`（`scripts/server/dongclaw.service` 的 `EnvironmentFile`）以及上述环境变量。

---

## 十、构建与运行

### 10.1 环境要求

- Python 3.11+（统一脚本）、Java 21、Maven 3.9+、Node.js 22+、npm 10+、MySQL 8、ripgrep。（`docs/开发指南/开发指南.md`；`scripts/manage.py check` 会实际尝试 `python / java / mvn / node / npm / rg` 并报告可用性。）

### 10.2 统一入口（`scripts/manage.py` / `scripts/manage.sh`）

```powershell
# 结构与本机工具检查
python scripts\manage.py check

# 启动 / 停止（backend、client、admin、all）
python scripts\manage.py start backend
python scripts\manage.py start admin
python scripts\manage.py start client
python scripts\manage.py stop all

# 测试与构建
python scripts\manage.py test all
python scripts\manage.py build all
python scripts\manage.py test backend --test-class PointBillingRuleServiceTest
python scripts\manage.py build admin

# 导出不含依赖与日志的源码包到 exports/
python scripts\manage.py export

# 生成管理员 OpenAPI 契约（等价于 admin 目录下 npm run generate:api）
python scripts\manage.py contract admin
```

Linux / macOS / Git Bash / WSL：

```bash
sh scripts/manage.sh check
sh scripts/manage.sh start backend
```

`manage.py` 内部实际执行的命令（`scripts/manage.py` 的 `SERVICES` 定义）：

| 目标 | start | test | build |
|---|---|---|---|
| `backend` | `mvn spring-boot:run` | `mvn test` | `mvn package` |
| `client` | `npm run dev` | `npm run test` | `npm run build` |
| `admin` | `npm run dev` | `npm run test` | `npm run build` |

`start` 会把 PID 记录到 `.runtime/processes.json`，日志写入 `logs/<service>.log`；`backend` 启动时脚本会自动置 `DONGCLAW_DEVELOPMENT_LOGIN_ENABLED=true`，并在 `.runtime/secrets/credential-master.key` 存在时注入 `DONGCLAW_CREDENTIAL_MASTER_KEY`。

> `docs/开发指南/开发指南.md` 仍写着「后端端口 8080」「管理员前端工程尚未建立」「`manage.py` 没有 `admin` 服务定义」，这三条都已与代码不符（代码中为 `18080`、`admin/` 工程存在、`SERVICES` 含 `admin`）。以代码为准。

### 10.3 依赖安装与数据库准备

```powershell
# 前端依赖（开发环境准备）
Set-Location client;  npm install; Set-Location ..
Set-Location admin;   npm install; Set-Location ..
```

```powershell
# 按编号顺序执行迁移（001 → 055，跳过 004）
python scripts\database.py apply 001
python scripts\database.py apply 002
# …依次执行
python scripts\database.py apply 055

# 校验全部活动助手的四能力场景路由是否配置完整
python scripts\database.py verify-assistant-routes

# 创建初始管理员（交互式输入，不把口令放入命令行或日志）
python scripts\admin.py create
```

### 10.4 服务地址

| 服务 | 地址 | 依据 |
|---|---|---|
| 后端 API | `http://127.0.0.1:18080` | `application.yml` `server.port` |
| OpenAPI 契约 | `http://127.0.0.1:18080/api/openapi.json`（分组 `/admin`、`/client`） | `application.yml` + `AdminOpenApiConfiguration` |
| 健康检查（应用） | `GET http://127.0.0.1:18080/api/v1/health` | `HealthController` |
| 健康检查（Actuator） | `http://127.0.0.1:18080/actuator/health` | `management.endpoints.web.exposure.include` |
| 管理员前端（开发） | `http://127.0.0.1:5173`，`/api` 代理到 `18080` | `admin/vite.config.ts` |
| 客户端渲染进程（开发） | `http://127.0.0.1:5174` | `client/vite.config.ts` |

---

## 十一、部署

### 11.1 云服务器（Nginx + systemd + MySQL 8 + Java 21）

服务器侧文件：`scripts/server/provision.sh`、`scripts/server/dongclaw.service`、`scripts/server/nginx.conf`、`scripts/server/ssh_transfer.py`。

```powershell
python scripts\deploy_server.py audit   --host <服务器IP> --port 22 --username root --domain example.com
python scripts\deploy_server.py deploy  --host <服务器IP> --port 22 --username root --domain example.com
python scripts\deploy_server.py verify  --host <服务器IP> --port 22 --username root --domain example.com
python scripts\deploy_server.py configure-client-origin --host <服务器IP> --port 22 --username root --domain example.com
```

- 可选参数：`--skip-build`（复用已校验的本地构建产物）、`--reset-admin-password`（部署时重置 admin 口令）。
- `audit`、`deploy`、`verify`、`configure-client-origin` 相互独立；`deploy` 不会自动执行 `audit`。
- 部署形态（脚本可验证）：
  - 应用目录 `/opt/dongclaw/releases/<releaseId>`，`/opt/dongclaw/current` 软链接指向当前版本。
  - systemd 单元 `dongclaw.service`：`User/Group=dongclaw`，`EnvironmentFile=/etc/dongclaw/dongclaw.env`，`ExecStart=…/java -jar /opt/dongclaw/current/backend.jar`，`Restart=on-failure`，`ProtectSystem=full`，`ReadWritePaths=/var/log/dongclaw`。
  - Nginx 站点（模板中 `__DOMAIN__` 由域名替换）：静态根 `/opt/dongclaw/current/admin`，`/api/` 与 `/actuator/` 反代 `http://127.0.0.1:18081`（`proxy_buffering off`、`proxy_read_timeout 300s`），其余 `try_files` 回落 `index.html`。
  - 依赖安装：`nginx`、`mysql-server`、`java-21-openjdk-headless`、`certbot python3-certbot-nginx`、`curl`（要求 CentOS Stream 9 / RHEL 9 的 `dnf`）。
  - 证书：`certbot --nginx -d $DOMAIN`，并在部署末尾校验 `https://$DOMAIN/actuator/health`。
  - 数据库：`CREATE DATABASE IF NOT EXISTS dongclaw`、创建 `'dongclaw'@'127.0.0.1'` 账号（口令取自 `SPRING_DATASOURCE_PASSWORD`）。
  - 首次部署（表数为 0）执行全部迁移；已有库升级时脚本仅对特定遗留索引场景执行 `055_read_only_local_paths.sql`，并在执行前 `mysqldump` 备份到 `/opt/dongclaw/backups/`。
  - 空库时通过 `java -jar backend.jar --spring.main.web-application-type=none --dongclaw.command=create-admin` 创建初始管理员；`DONGCLAW_ADMIN_RESET=true` 时改为 `reset-admin-password`。
  - SELinux 为 Enforcing 时会设置 `httpd_can_network_connect` 并给管理员静态目录打 `httpd_sys_content_t` 标签。
- 生产环境 CORS：`DONGCLAW_ALLOWED_ORIGINS` 必须同时包含管理员站点 HTTPS 来源与客户端来源 `dongclaw-app://app`，不使用宽泛的 `null` 来源（`docs/部署/云服务器部署说明.md`、`scripts/deploy_server.py` 中的 `CLIENT_APPLICATION_ORIGIN`）。
- 开发库 → 云端整库迁移：

```powershell
python scripts\database_transfer.py migrate --host <服务器IP> --port 22 --username root --domain example.com
```

  脚本会备份本机库到 `.runtime/database-backups/`、备份云端库到 `/opt/dongclaw/backups/` 并取回副本、断点续传、停服替换数据库、同步 `.runtime/secrets/credential-master.key`（保证已加密凭据仍可解密），最后重置云端管理员口令并检查健康状态与关键表行数。备份含真实业务数据，**不得放入交付 U 盘、源码仓库或公开网盘**。

### 11.2 U 盘 Portable 客户端

```powershell
# 1. 准备工具链并打包（Python embed / rg / FFmpeg 缓存于 .runtime/portable-downloads/）
python scripts\package_portable.py
python scripts\package_portable.py --prepare-only   # 只准备并校验工具
python scripts\package_portable.py --package-only   # 跳过工具准备与 npm install
python scripts\package_portable.py --verify-only    # 只校验已生成产物

# 2. 部署到目标卷（生成 delivery-manifest.json / tools-manifest.json / license.key / 工具说明.md）
python scripts\deploy_portable.py --target-root H:\
python scripts\deploy_portable.py --target-root H:\ --replace
python scripts\deploy_portable.py --target-root H:\ --copy-to "$env:USERPROFILE\Desktop\dongclaw.exe"

# 3. 交付验收
python scripts\verify_portable.py --delivery-root H:\dongclaw --api-base http://127.0.0.1:18080

# 4. 重启 / 停止便携客户端
python scripts\restart_portable.py --executable H:\dongclaw\dongclaw-0.1.0-windows-portable.exe
python scripts\restart_portable.py --executable <路径> --stop-only
```

- 交付清单记录 EXE 的 SHA-256、体积、卷指纹（`drive_type|serial` 的 SHA-256）、工具树摘要与文件数、`license.key` 摘要、工具说明摘要；`license.key` 绑定当前 U 盘卷指纹，换盘即失效。
- 客户端每套 `.sh` 都有对应的 `.py` 入口（`scripts/*.sh` 仅做解释器转发）。

### 11.3 模型与官方数据初始化

```powershell
python scripts\volcengine.py probe      --base-url https://ark.cn-beijing.volces.com/api/v3
python scripts\volcengine.py configure  --primary-model-id <model> --fallback-model-id <model> --admin-username admin
python scripts\volcengine.py reconfigure --primary-model-id <model> --fallback-model-id <model> --admin-username admin

python scripts\import_official_assistants.py --administrator admin
python scripts\marketplace_skills.py --administrator admin
python scripts\configure_official_assistants.py --api-base http://127.0.0.1:18080

python scripts\probe_model_endpoints.py --timeout 15
```

- `probe_model_endpoints.py` 的报告写入 `discuss/国产多模态模型端点探测.json`，当前记录的是端点可达但缺少凭据时的 `401` 结果，属于连通性探测而非成功调用。
- 官方助手导入受真实发布约束：模型、AI 连接、场景路由与积分规则未配置时只能导入为草稿，不能发布到客户端清单（`assets/official-skills/README.md`、`database.py verify-assistant-routes`）。

---

## 十二、测试与验证

| 目标 | 命令 | 真实规模 |
|---|---|---|
| 后端单元/集成测试 | `python scripts\manage.py test backend`（底层 `mvn test`） | 84 个测试类、207 个 `@Test`/`@ParameterizedTest`；报告输出到 `backend/target/surefire-reports/` |
| 后端单类测试 | `python scripts\manage.py test backend --test-class <类名>#<方法名>` | `--test-class` 仅对 backend 生效，脚本会校验名称格式 |
| 客户端测试与类型检查 | `python scripts\manage.py test client` | 12 个 `*.spec.ts` + `vue-tsc --noEmit` |
| 管理员端测试与类型检查 | `python scripts\manage.py test admin` | 7 个 `*.spec.ts` + `vue-tsc --noEmit`（含 `api-coverage`、`navigation`、`resource-actions` 等） |
| 前端构建 | `python scripts\manage.py build client` / `build admin` | 先类型检查再 `vite build` |
| 管理员契约一致性 | `npm run generate:api` 后跑 `admin/src/tests/api-coverage.spec.ts` | 校验页面用到的接口都在生成契约内 |
| 端到端冒烟 | `python scripts\smoke_word.py --api-base http://127.0.0.1:18080 --portable-root H:/dongclaw` | 真实链路生成 Word 成果并写回 `.results-index.json` |
| U 盘交付验收 | `python scripts\verify_portable.py --delivery-root H:\dongclaw` | 校验 `license.key`、交付清单、工具探针与 12 项自检 |
| AI 路由完整性 | `python scripts\database.py verify-assistant-routes` | 校验所有活动 dong虾文本场景已配置文本/图片理解/图片生成/视频生成四能力路由 |

测试数据的真实边界（与代码一致，不应被 Mock 绕过）：

- 缺少真实供应商凭据时，接口返回明确错误码（例如电子发票 `ELECTRONIC_INVOICE_PROVIDER_NOT_CONNECTED`、AI 头像生成与 Skill 本地执行 `SYSTEM_DEPENDENCY_UNAVAILABLE`）。
- 依赖 Windows 本地服务的能力（U 盘容量、本地成果与资料、预览、下载、会话导出）在纯云端环境下返回不可用。
- 未产生业务数据的库，列表与统计返回真实空结果，不使用演示数据补成功态。

---

## 十三、常见问题与故障排查

| 现象 | 排查方向 |
|---|---|
| `python scripts\manage.py check` 报缺少必要路径 | 对照 `manage.py` 的 `REQUIRED_PATHS`：`backend/pom.xml`、`database/migrations/001_core_schema.sql`、`client/package.json`、`admin/package.json`、`docs/总体架构/总体架构.md`、`manage.py/.sh`、`admin.py/.sh`、`database.py/.sh`。结构完整但工具缺失只警告、退出码 0。 |
| 后端启动即失败，数据源初始化报错 | 本机 MySQL `root` 口令必须与 `application.yml` 中数据源配置一致；也可用 `SPRING_DATASOURCE_URL/USERNAME/PASSWORD` 覆盖。 |
| 迁移执行报「迁移编号 XXX 必须唯一」 | `database/migrations/` 中同一编号只允许一个文件；不要新增重复编号，也不要修改已执行过的历史迁移。 |
| 管理端 401 后无限跳登录 | 检查 `X-CSRF-Token` 是否由登录响应写入（`admin/src/api/core/session.ts`），以及 `POST /api/admin/v1/auth/refresh` 是否成功；跨站部署时 `allowCredentials` 需要正确的 CORS 来源与 `credentials: 'include'`。 |
| 客户端报 `CLIENT_API_BASE_URL_MISSING` | 未配置 `VITE_DC_API_BASE_URL`；客户端代码不写死地址，必须显式提供。 |
| 生产构建被拒绝：`生产构建禁止开启 VITE_DC_DEV_LOGIN` | `client/vite.config.ts` 的构建期保护，`VITE_DC_DEV_LOGIN=true` 时 build 直接抛错，发布包必须关闭开发登录。 |
| 任务长期停在 `CREATED`/`POINTS_RESERVED` | 检查积分账户、计费规则与 AI 场景路由是否已发布为 `ACTIVE`；`database.py verify-assistant-routes` 可确认四能力路由是否齐全。 |
| 任务停在 `WAITING_LOCAL` | 该状态表示云端动作批次已持久化、等待 Windows 客户端执行；检查客户端是否在线、会话是否绑定了工作区，以及 `GET /api/client/v1/tasks/{taskId}/local-actions` 是否被正确拉取（`ai_local_action_batches`）。 |
| 任务事件流收不到增量 | 事件流为 SSE（`text/event-stream`，`SseEmitter` 超时 10 分钟），反向代理必须关闭缓冲：`scripts/server/nginx.conf` 对 `/api/` 设置了 `proxy_buffering off`。 |
| 渠道回调被拒 | `ChannelGatewaySecurityService` 校验 HMAC 签名并要求时间戳在 300 秒窗口内；确认渠道密钥已作为 `CHAT_CHANNEL_SECRET` 安全凭据入库，且服务端与平台时间同步。 |
| 安全凭据接口返回 503 / 主密钥不可用 | `DONGCLAW_CREDENTIAL_MASTER_KEY` 未配置或不是 32 字节的 Base64；主密钥丢失后已密文数据无法解密，需从受控位置恢复，不能改用固定密钥。 |
| 新克隆执行 `npm run package:portable` 失败 | `client/package.json` 的 `afterPack` 指向 `build/after-pack.mjs`，该文件不在仓库且被 `.gitignore` 的 `build/` 规则忽略，**待确认**其来源。 |
| 部署后 502 | 检查 `systemctl status dongclaw`、`journalctl -u dongclaw -n 120`、`/var/log/dongclaw/`、Nginx `upstream 127.0.0.1:18081` 监听情况，以及 SELinux 布尔值与静态目录标签。 |
| 端口被占用 / `stop` 报进程不存在 | 先查 `.runtime/processes.json`、`logs/<service>.log` 与端口监听进程；目标不明确时不要删除运行记录或结束其他程序。 |
| 前端出现空列表 | 优先确认数据库是否为真实空库；本项目明确禁止用 Mock、随机数或本地数组伪造业务成功态。 |

---

## 十四、安全与敏感信息说明

**仓库内的真实敏感信息（本 README 不记录其取值）：**

| 类型 | 位置 | 说明 |
|---|---|---|
| 数据库口令（开发默认值） | `backend/src/main/resources/application.yml` | 数据源口令键 `SPRING_DATASOURCE_PASSWORD` 带有随仓库公开的本机开发库默认值；**已被 Git 跟踪**。仅可用于开发者自建数据的本机库，测试与生产必须改用独立凭据并由部署环境注入（`database/README.md`、`backend/README.md` 也如此声明）。 |
| 安全凭据主密钥 | `.runtime/secrets/credential-master.key`（本地文件，未被 Git 跟踪） | 32 字节随机数的 Base64，用于 AES-256-GCM 加解密支付/消息/AI/渠道 Secret。 |
| SSH 私钥归档 | `.runtime/server-deploy/ssh/`（未被 Git 跟踪） | ed25519 部署私钥及 `known_hosts`。 |
| 数据库备份 | `.runtime/database-backups/*.sql`（未被 Git 跟踪） | 含真实用户与业务数据，只允许保存在受控位置。 |

上述 `.runtime/` 下内容均被 `.gitignore` 的 `.runtime/` 规则排除（`git ls-files -- '.runtime/*'` 返回 0 个文件）。已跟踪文件中也未检出高熵密钥/私钥/Token 形态的字符串，但仍应在每次提交前自查。

**凭据处理机制（代码可验证）：**

- 安全凭据（支付、消息、AI、聊天平台 Secret）通过 `CredentialCipherService` 加密存储：`AES/GCM/NoPadding`、32 字节密钥、12 字节随机 nonce、128 位认证标签、密钥版本 `v1`，附加认证数据为 `credentialPublicId + "\n" + purpose`。主密钥不写入 `application.yml`、数据库、日志或交付包。
- 日志：`logback-spring.xml` 只输出时间、级别、线程、logger 与消息；后端开发规范要求不得记录密码、令牌、模型密钥、支付凭据或完整用户办公内容。日志目录 `logs/` 与 `.runtime/` 不入库。
- 令牌与会话：Access/Refresh Token、验证码、幂等键只保存摘要；管理员端刷新需携带 `X-CSRF-Token`。
- 客户端边界：不保存模型 API 密钥、支付私钥或数据库凭据；USB 授权（`license.key`）与用户账号不互相绑定；本地 Python 执行启用隔离模式与审计策略（应用级边界，**不等同于** AppContainer 或虚拟机，见 `docs/客户端前端/本地工作区任务协议.md` 第五节）。
- U 盘交付：`tools-manifest.json` 逐文件记录大小与 SHA-256；`delivery-manifest.json` 绑定卷指纹；任一工具缺失或被修改即自检失败，不会静默降级。
- 提交前自查建议：确认没有新增 `*.env`、`application-*.yml`、数据库导出、日志、Cookie、Token 或密钥；`.gitignore` 已覆盖 `.runtime/`、`logs/`、`exports/`、`target/`、`dist/`、`node_modules/`、`build/`、`*.env*`、`*credentials*`、`*secret*`、`*token*`。

---

## 十五、仓库来源与维护说明

- **来源**：本仓库是 `dongclaw` 项目的源码工作副本，只保存源码与工程配置，不包含运行缓存、依赖目录、日志与敏感配置。
- **维护原则**：
  1. 新增或调整数据库结构必须创建**新的顺序迁移**，不覆盖已执行过的迁移文件（`database/README.md`、`docs/数据库/数据库开发规范.md`）。
  2. 后端保持「只有 MyBatis、无映射 XML、SQL 只在 Mapper、Controller/Service/Mapper 三层、单一 `application.yml`」的实现约束。
  3. 前端不得用 Mock、随机数、内存数组或本地存储伪造业务成功态；页面按钮必须能在 `client/src/api/endpoints.ts` 找到唯一目标接口（管理端同理，见 `admin/src/tests/api-coverage.spec.ts`）。
  4. 所有启动、停止、测试、构建、导出统一通过 `scripts/manage.py` / `scripts/manage.sh`，日志统一写入 `logs/`。
  5. 提交前分别执行后端测试、前端类型检查与构建，以及必要的 Portable 冒烟验证。
- **文档效力**：产品意图以 `PRODUCT.md` 与 `docs/产品想法/` 为基础；接口契约以 `docs/管理员前端/管理员前端接口与开发规范.md` 为准；后端实现方式以 `docs/后端/后端开发规范.md` 为准；数据库结构与迁移以 `docs/数据库/数据库开发规范.md` 为准（`docs/README.md`）。
- **已知文档与代码不一致（本次核对结果，均以代码为准）**：

| 文档陈述 | 代码事实 | 依据 |
|---|---|---|
| `docs/开发指南/开发指南.md`：后端端口 `8080` | 默认 `18080` | `backend/src/main/resources/application.yml` |
| 同上：`manage.py` 没有 `admin` 目标、管理员前端工程尚未建立 | `SERVICES` 已含 `admin`，`admin/` 工程存在且可构建 | `scripts/manage.py`、`admin/package.json` |
| 同上、`client/README.md`：客户端接口 118 个 | 方法级映射 123 个 | 对 `*Controller` 注解统计 |
| `docs/管理员前端/管理员前端接口文档总览.md`：210 个管理员接口 | 方法级映射 206 个（口径可能不同） | 对 `*Controller` 注解统计 |
| `database/README.md`：迁移连续到 `048` | 实际到 `055`，共 54 个文件（无 `004`） | `database/migrations/` |
| `docs/README.md` 提到 `admin/README.md` | 该文件不存在 | `admin/` 目录列表 |
| `assets/official-skills/README.md`：44 个内置 Skill | 35 个 `SKILL.md`（34 个助手专属 + 1 个共享），按共享 Skill 复制到十只助手折算为 44 条 | `catalog.csv`、`SKILL.md` 计数 |
| `docs/总体架构/总体架构.md`：客户端通过 WSS 接收手机任务 | 任务事件当前以 SSE 实现，等待类流程为带 `nextPollAfterMs` 的轮询；传输层已抽象以便后续替换 | `ClientAiTaskController`、`client/src/api/core/live-channel.ts` |

- **仍未确认（待确认）**：
  - `client/build/after-pack.mjs`（`package.json` 的 `afterPack` 目标）不在仓库且被忽略规则覆盖，打包流程的该步骤来源不明。
  - 上游模型的真实可用性与计费需由部署方凭据验证；仓库内所有外部连通性说明均为协议级实现，不代表已完成生产商户/平台验收。
  - `admin/src/api/generated/schema.d.ts`（约 399 KB，由 `openapi-typescript` 生成）与后端当前接口的差异需在后端运行时执行 `npm run generate:api` 重新生成后逐项核对；该文件不可手工修改。
