# Student Time Manage

**面向家庭的任务打卡与积分激励后端：家长配置任务模板，孩子按计划打卡，家长审核后计分，积分可兑换家长预设的目标与商品。**

`Java 17` · `Spring Boot 3.5` · `spring-jdbc` · `MySQL 8` · `Redis` · `Flyway` · `MIT`

[![License](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
[![Stars](https://img.shields.io/github/stars/smallanorak/student-time-manage?style=social)](https://github.com/smallanorak/student-time-manage/stargazers)

> 如果这套「家庭任务打卡 + 积分激励」的后端模型对你有参考价值，欢迎点个 Star，你的认可对项目很重要。

## 解决什么问题

家长需要一个轻量工具来安排孩子每天的学习、生活与家务任务，并用积分、目标奖励形成正向激励。平台上并存多个独立家庭，家庭之间数据互不可见；孩子完成打卡，家长审核通过后才计分，积分兑换目标与商品的全链路在后端闭环。

## 核心功能

- **家庭与成员**：多孩、多家长共管；创建家庭、生成加入码、凭码加入、主家长确认；成员权限分层与操作审计。
- **任务模板与周期实例**：模板归属孩子与家庭，按周期生成当日实例；模板后续修改不回改已生成实例；停用模板后不再生成新实例。
- **打卡与审核**：打卡进入待审核暂不计分；重复提交不生成重复审核单；审核通过入账，驳回不计分可重新打卡；超时未打卡单独标记。
- **积分账户**：积分账户与不可变流水，支持今日 / 本周 / 本月汇总与连续打卡天数统计。
- **奖励闭环**：目标奖励（进度 / 达成 / 兑现 / 冲正回退）、奖励商品上下架、兑换记录与发放。
- **提醒计划**：提醒记录与到点扫描，终态终止；订阅消息通道预留。

## 模块分包

| 包 | 职责 |
|---|---|
| `common` | 统一返回体、错误码、业务异常、登录上下文、枚举、鉴权过滤器 |
| `account` | 登录、身份归并、凭证口令哈希、会话 token |
| `family` | 家庭、成员、加入码、权限校验、操作审计 |
| `task` | 任务模板、周期实例生成、打卡、审核、请假 / 跳过、超时扫描 |
| `points` | 积分账户、不可变流水、今日 / 本周 / 本月汇总 |
| `reward` | 奖励目标、奖励商品、兑换记录与发放 |
| `reminder` | 提醒计划记录、到点扫描、终态终止（订阅消息通道预留） |
| `statistic` | 当日概览计数、当前积分、连续打卡天数 |

## 快速开始

### 前置条件

- JDK 17、Maven 3.8+
- MySQL 8、Redis（本机或可达实例）

### 配置环境变量

仓库内 `application.yml` 仅保留占位，真实值由环境变量注入，不入库、不进 Git、不打日志。

| 变量 | 用途 |
|---|---|
| `SMTM_SERVER_PORT` | 服务端口 |
| `SMTM_DB_URL` | JDBC 连接串（本机 MySQL） |
| `SMTM_DB_USER` / `SMTM_DB_PASSWORD` | 数据库账号口令 |
| `SMTM_REDIS_HOST` / `SMTM_REDIS_PORT` / `SMTM_REDIS_PASSWORD` | Redis 连接 |
| `SMTM_TOKEN_TTL` | 登录会话有效期（默认 7d） |
| `SMTM_WECHAT_APPID` / `SMTM_WECHAT_SECRET` | 微信小程序凭据（jscode2session） |
| `SMTM_CRYPTO_ITERATIONS` / `SMTM_CRYPTO_PEPPER` | 口令哈希迭代次数与 pepper（参与派生，生产注入非空随机值） |
| `SMTM_TASK_GENERATE_CRON` / `SMTM_TASK_OVERTIME_CRON` / `SMTM_REMINDER_SCAN_CRON` | 定时任务表达式 |

> 口令哈希为 PBKDF2-HMAC-SHA256（16 字节随机盐、256 位）；pepper 参与派生但不落密文、不记日志，迭代次数随密文存放。

### 构建、测试与启动

```bash
# 全量测试（JUnit 5 + Mockito + H2 内存库）
mvn -B test

# 启动
mvn spring-boot:run
```

数据库表结构由 Flyway 在首次启动时自动创建，脚本位于 `student-time-manage-server/src/main/resources/db/migration`。

## 接口约定

- Base Path：`/api/v1`；鉴权头 `Authorization: Bearer <token>`
- 统一返回：`{ "code": 0, "message": "ok", "data": {...} }`，非 0 见错误码
- 错误码：1xxx 鉴权 / 权限，2xxx 参数，3xxx 业务约束，4xxx 系统异常

主要接口见 [后端服务说明](student-time-manage-server/README.md) 与 [详细设计](docs/详细设计.md)。

## 仓库结构

```
student-time-manage/
├── docs/
│   ├── 产品业务重构设计.md      # 需求方向、PRD、产品设计
│   ├── 详细设计.md              # 技术详细设计：架构、模型、契约、实现
│   └── test-cases/              # 研发自测用例台账
├── student-time-manage-server/  # 后端服务（Spring Boot 3 / Java 17）
│   └── src/
│       ├── main/                # 业务代码与迁移脚本
│       └── test/                # JUnit 5 单测
├── student-time-manage-android/ # Android 原生端（Kotlin，主链路页面）
└── student-time-manage-miniprogram/ # 微信小程序端（原生，主链路页面与配置表单）
```

## 路线图

- [x] 后端服务：家庭、任务、积分、奖励、统计、提醒
- [~] 微信小程序端：任务打卡/审核、积分流水、商品兑换、目标、家庭成员与模板/商品/目标表单主链路；真机联调与细节打磨迭代中
- [~] Android 原生端：概览、今日任务打卡/请假/跳过、家长审核、积分与加减分、商品/目标/兑换管理、成员管理与配置表单；真机联调迭代中
- [ ] iOS 端（待免费分发与推送途径就绪后评估）

## 仓库镜像

- GitHub：<https://github.com/smallanorak/student-time-manage>
- Gitee：<https://gitee.com/cxb-work/student-time-manage>

## 联系与咨询

- 联系邮箱：[cxb_work@aliyun.com](mailto:cxb_work@aliyun.com)
- 可承接：软件定制、运维托管、生产问题排查
- 了解更多：[smallanorak.github.io](https://smallanorak.github.io/)

## License

[MIT](LICENSE)

