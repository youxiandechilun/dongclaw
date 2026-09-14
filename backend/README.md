# 云端后端

后端采用 Java 21、Spring Boot、MyBatis 和 MySQL 8，负责账户、U 盘授权、积分、充值订单、AI 任务状态、模型调度和客户端版本管理。

客户端只能通过 HTTPS API 访问后端，不允许直接连接 MySQL。

## 当前状态

当前已经实现公共基础设施、`GET /api/v1/health`、管理员认证与会话、首批用户/U 盘/积分运营、
不可回读安全凭据、消息通道与验证码、用户登录配置、手机号登录和个人会话，以及支付与充值账务接口：

- `POST /api/admin/v1/auth/login`
- `POST /api/admin/v1/auth/refresh`
- `POST /api/admin/v1/auth/logout`
- `POST /api/admin/v1/auth/logout-others`
- `GET /api/admin/v1/auth/me`
- `GET /api/admin/v1/users`
- `GET /api/admin/v1/users/{userId}`
- `POST /api/admin/v1/users/{userId}/freeze`
- `POST /api/admin/v1/users/{userId}/unfreeze`
- `GET /api/admin/v1/users/{userId}/point-transactions`
- `POST /api/admin/v1/users/{userId}/point-adjustments`
- `GET /api/admin/v1/users/{userId}/device-bindings`
- `POST /api/admin/v1/users/{userId}/device-bindings/{bindingId}/freeze`
- `POST /api/admin/v1/users/{userId}/device-rebinding-approvals`
- `GET /api/admin/v1/point-transactions`
- `GET /api/admin/v1/security/credentials`
- `POST /api/admin/v1/security/credentials`
- `POST /api/admin/v1/security/credentials/{credentialId}/rotations`
- `GET /api/admin/v1/message-providers`
- `GET /api/admin/v1/message-provider-configurations`
- `POST /api/admin/v1/message-provider-configurations`
- `GET /api/admin/v1/message-provider-configurations/{configId}`
- `PATCH /api/admin/v1/message-provider-configurations/{configId}`
- `POST /api/admin/v1/message-provider-configurations/{configId}/validate`
- `POST /api/admin/v1/message-provider-configurations/{configId}/publish`
- `POST /api/admin/v1/message-provider-configurations/{configId}/disable`
- `POST /api/admin/v1/message-provider-configurations/{configId}/test-sends`
- `GET /api/admin/v1/message-templates`
- `GET /api/admin/v1/message-deliveries`
- `GET /api/admin/v1/user-auth/methods`
- `GET /api/admin/v1/user-auth/configurations`
- `POST /api/admin/v1/user-auth/configurations`
- `GET /api/admin/v1/user-auth/configurations/{configId}`
- `PATCH /api/admin/v1/user-auth/configurations/{configId}`
- `POST /api/admin/v1/user-auth/configurations/{configId}/validate`
- `POST /api/admin/v1/user-auth/configurations/{configId}/publish`
- `POST /api/admin/v1/user-auth/configurations/{configId}/restore-as-draft`
- `GET /api/client/v1/auth/login-methods`
- `POST /api/client/v1/auth/verification-codes`
- `POST /api/client/v1/auth/login/phone`
- `POST /api/client/v1/auth/refresh`
- `POST /api/client/v1/auth/logout`
- `GET /api/client/v1/auth/me`
- `POST /api/client/v1/auth/registration/profile`
- `GET /api/client/v1/points/recharge-catalog`
- `POST /api/client/v1/points/orders`
- `GET /api/client/v1/points/orders`
- `POST /api/client/v1/points/orders/{orderId}/payment-intent`
- `GET /api/client/v1/points/orders/{orderId}/status`
- `POST /api/client/v1/points/orders/{orderId}/close`
- `GET /api/client/v1/points/overview`
- `GET /api/client/v1/points/balance`
- `GET /api/client/v1/points/flows`
- `POST /api/client/v1/points/invoice-requests`
- `GET /api/admin/v1/payment-channels`
- `GET /api/admin/v1/payment-channels/{channelCode}`
- `GET /api/admin/v1/recharge-orders`
- `GET /api/admin/v1/recharge-orders/{orderId}`
- `POST /api/admin/v1/recharge-orders/{orderId}/refunds`
- `POST /api/admin/v1/payment-refunds/{refundId}/synchronize`
- `GET /api/admin/v1/payment-callbacks`
- `GET /api/admin/v1/payment-callbacks/{callbackId}`
- `POST /api/admin/v1/payment-callbacks/{callbackId}/reprocess`
- `GET /api/admin/v1/invoice-requests`
- `GET /api/admin/v1/invoice-requests/{requestId}`
- `POST /api/admin/v1/invoice-requests/{requestId}/accept`
- `POST /api/admin/v1/invoice-requests/{requestId}/issue-records`
- `POST /api/admin/v1/invoice-requests/{requestId}/reversal-records`
- `GET /api/admin/v1/reconciliations`
- `GET /api/admin/v1/reconciliations/{reconciliationId}`
- `POST /api/admin/v1/reconciliations`
- `POST /api/payment/v1/callbacks/wechat/{configurationId}`
- `POST /api/payment/v1/callbacks/alipay/{configurationId}`

管理员认证已经通过后端单元测试、控制器测试和真实 MySQL Mapper 测试，管理员前端尚未完成真实登录联调。
上述接口已经通过真实 MySQL 事务测试。用户认证测试覆盖配置版本状态流转、首次手机号自动注册、
零余额积分账户、协议校验、冻结用户、会话创建、Refresh Token 单次轮换、旧令牌失效、资料补充与退出；
消息模块覆盖供应商拒绝后的失败记录、手机号和 IP 频率限制、不可逆验证码摘要与一次性消费。
阿里云短信使用真实 RPC 签名和请求协议；仓库没有真实供应商账号，
因此外部连通性、签名审核状态和实际计费仍需使用部署方凭据执行校验与测试发送接口确认。
微信扫码登录尚未实现真实微信开放平台回调，接口不会返回占位二维码或假成功状态。
微信支付、支付宝的预下单、关单、回调验签、退款与逐笔订单对账均使用真实供应商协议；
没有部署方商户凭据时，只能由受控协议测试验证签名和状态处理，不能据此表述为外部商户已联通。
退款网络结果不确定或供应商暂未查到时保持待确认和积分冻结，可由管理员主动同步；人工开票只登记真实发票号和红冲号，
尚未接入电子发票供应商。管理员前端和 Windows 客户端仍未完成对应页面联调。
AI 任务、助手、Skill、手机连接和其他管理员业务接口仍是目标契约，不能描述成已经联通。

开发依据：

- 接口契约、统一响应、状态码和接口清单：`docs/管理员前端/管理员前端接口与开发规范.md`。
- 包结构、分层、MyBatis 注解写法、配置、复用与风格：`docs/后端/后端开发规范.md`。
- 表结构、字段类型与迁移：`docs/数据库/数据库开发规范.md`。
- 状态词：`docs/项目基线/项目状态与术语.md`。

## 实现约束

- 只用 MyBatis，不引入 mybatis-plus 或其他 ORM。
- 没有映射 XML，SQL 写在 Mapper 接口注解里。
- SQL 只出现在 Mapper 层。
- 分层是 Controller、Service、Mapper 三层，不设 `ServiceImpl`。
- 只有一个配置文件 `src/main/resources/application.yml`。

## 配置

数据库连接、账号和端口都在 `src/main/resources/application.yml` 中，开发环境使用本机 `dongclaw` 库、账号 `root`、口令 `123456` 明文配置。开发库不放真实用户数据，这套口令也不得用于测试或生产环境。

`DONGCLAW_LOG_DIR` 由开发脚本设置，只影响 `logback-spring.xml` 的日志输出目录。

安全凭据创建与轮换需要部署环境提供 `DONGCLAW_CREDENTIAL_MASTER_KEY`。该值必须是 32 字节随机数的
Base64 编码，不写入 `application.yml`、数据库、日志或交付包。可使用 Python 生成：

```powershell
python -c "import base64,secrets; print(base64.b64encode(secrets.token_bytes(32)).decode())"
```

主密钥缺失或格式错误时，凭据创建、轮换和解密返回明确的 503 错误，不改用固定密钥或保存明文。

## 开发运行

在项目根目录执行：

```powershell
python scripts\manage.py start backend
python scripts\manage.py test backend
python scripts\manage.py build backend
```

首次启用管理员登录前，先按顺序执行数据库迁移，再通过交互式脚本创建唯一的初始管理员：

```powershell
$env:DONGCLAW_DB_PASSWORD = "本机开发库口令"
python scripts\database.py apply 001
python scripts\database.py apply 002
python scripts\database.py apply 003
python scripts\database.py apply 004
python scripts\database.py apply 005
python scripts\database.py apply 006
python scripts\database.py apply 007
python scripts\admin.py create
```

管理员初始化脚本通过终端安全输入口令，不把口令放入命令行参数或日志。迁移文件不写入默认管理员或默认角色业务数据。

运行日志默认写入项目根目录 `logs/backend.log`。日志不得记录密码、令牌、模型密钥、支付凭据或完整用户办公内容。
