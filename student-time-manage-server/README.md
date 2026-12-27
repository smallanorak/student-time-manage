# student-time-manage-server

学生时间管理后端：家长-孩子任务打卡与积分激励。Spring Boot 3 + Java 17 + spring-jdbc + MySQL 8 + Redis，单服务内按业务模块分包。

## 技术基线

- Java 17、Spring Boot 3.5.x、Maven
- 持久层：spring-jdbc（JdbcTemplate），不引入 ORM
- 缓存：Redis（会话 token、家庭加入码）
- 迁移：Flyway，脚本位于 `src/main/resources/db/migration`
- 测试：JUnit 5 + Mockito + H2（test scope）

## 分包

| 包 | 职责 |
|---|---|
| `common` | 统一返回体、错误码、业务异常、登录上下文、枚举、鉴权过滤器 |
| `account` | 登录、身份归并、凭证口令哈希、会话 token |
| `family` | 家庭、成员、加入码、权限校验、操作审计 |
| `task` | 任务模板、周期实例生成、打卡、审核、请假/跳过、超时扫描 |
| `points` | 积分账户、不可变流水、今日/本周/本月汇总 |
| `reward` | 奖励目标（进度/达成/兑现/冲正回退）、奖励商品、兑换记录与发放 |
| `reminder` | 提醒计划记录、到点扫描、终态终止（订阅消息通道预留） |
| `statistic` | 当日概览计数、当前积分、连续打卡天数 |

## 环境变量

仓库内 `application.yml` 仅保留占位，真实值由服务器环境变量注入，不入库、不进 Git、不打日志。

| 变量 | 用途 |
|---|---|
| `SMTM_SERVER_PORT` | 服务端口 |
| `SMTM_DB_URL` | JDBC 连接串（本机 MySQL） |
| `SMTM_DB_USER` / `SMTM_DB_PASSWORD` | 数据库账号口令 |
| `SMTM_DB_POOL_MAX` / `SMTM_DB_POOL_MIN_IDLE` 等 | 连接池参数 |
| `SMTM_REDIS_HOST` / `SMTM_REDIS_PORT` / `SMTM_REDIS_PASSWORD` | Redis 连接 |
| `SMTM_TOKEN_TTL` | 登录会话有效期（默认 7d） |
| `SMTM_WECHAT_APPID` / `SMTM_WECHAT_SECRET` | 微信小程序凭据（jscode2session） |
| `SMTM_CRYPTO_ITERATIONS` / `SMTM_CRYPTO_PEPPER` | 口令哈希迭代次数与 pepper（参与派生，生产注入非空随机值） |
| `SMTM_TASK_GENERATE_CRON` | 实例周期生成定时任务 |
| `SMTM_TASK_OVERTIME_CRON` | 超时未打卡扫描定时任务 |
| `SMTM_REMINDER_SCAN_CRON` | 到点待发送提醒扫描定时任务 |

> 口令哈希为 PBKDF2-HMAC-SHA256（16 字节随机盐、256 位）；pepper 参与派生但不落密文、不记日志，迭代次数随密文存放。

## 本地开发

1. 本机启动 MySQL 8 与 Redis，按上表配置环境变量；库由 Flyway 首次启动自动建表。
2. 构建与测试：`mvn test`
3. 启动：`mvn spring-boot:run`

## 接口约定

- Base Path：`/api/v1`；鉴权头 `Authorization: Bearer <token>`
- 统一返回：`{ "code": 0, "message": "ok", "data": {...} }`，非 0 见错误码
- 错误码：1xxx 鉴权/权限，2xxx 参数，3xxx 业务约束，4xxx 系统异常

### 接口清单

**账号 / 家庭**
- `POST /auth/login/wechat`、`POST /auth/login/android` 登录；响应含 `token`、`user`，已入家庭时附带 `member`（familyId/role/status/alias），未入家庭 member 为空
- `POST /families` 建家庭；`POST /families/join-code` 取加入码；`POST /families/join` 凭码加入
- `POST /families/members/{userId}/confirm` 主家长确认；`GET /families/members` 成员列表；`DELETE /families/members/{userId}` 移除

**任务**
- `GET /templates`、`POST /templates`、`PUT /templates/{id}`、`POST /templates/{id}/enable|disable`、`POST /templates/{id}/generate`
- `GET /tasks/today`、`GET /tasks` 与 `GET /tasks/calendar`（区间实例）、`POST /tasks/{id}/check-in`、`POST /tasks/{id}/review`、`POST /tasks/{id}/leave`、`POST /tasks/{id}/skip`

**积分**
- `GET /points/account`、`GET /points/details`、`POST /points/adjust`（家长手动加减分，记流水与审计）

**目标 / 商品 / 兑换**
- `GET /goals`、`POST /goals`、`PUT /goals/{id}`、`POST /goals/{id}/fulfill`、`POST /goals/{id}/cancel`
- `GET /goods`、`POST /goods`、`PUT /goods/{id}`、`POST /goods/{id}/on-shelf|off-shelf`、`POST /goods/{id}/exchange`
- `GET /exchanges`、`POST /exchanges/{id}/deliver`、`POST /exchanges/{id}/cancel`

**统计**
- `GET /stat/overview`
