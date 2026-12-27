# student-time-manage-miniprogram

学生时间管理微信小程序端（微信原生），对接后端 `student-time-manage-server`。

## 技术基线

- 微信原生小程序（WXML / WXSS / JS），无第三方运行时框架
- 网络层：`wx.request` 封装；会话 token 存本地 Storage
- 后端契约、枚举取值、错误码以后端 [详细设计](../docs/详细设计.md) 为准

## 目录约定

| 目录 | 职责 |
|---|---|
| `utils/api.js` | 网络封装、token 存取、登录与各业务接口映射 |
| `utils/constants.js` | 角色、状态、流水类型等枚举常量 |
| `pages/home` | 今日任务（骨架） |
| `pages/points` | 积分账户与流水（骨架） |
| `pages/reward` | 奖励商品与目标（骨架） |
| `pages/profile` | 我的、退出登录 |

## 后端地址与域名

- `utils/api.js` 中 `BASE` 为后端服务地址；生产环境须在小程序后台「开发设置-服务器域名」配置合法 HTTPS 域名。
- 仓库内不写真实服务器 IP；本地开发可在微信开发者工具中勾选「不校验合法域名」后指向调试地址。

## 登录

- 微信端走 `wx.login` 取 `code`，调用后端 `/auth/login/wechat`，由后端 code2session 归并用户并签发 token。
- 后端 `WECHAT_APPID` / `WECHAT_SECRET` 由环境变量注入，未配置时微信登录不可用。

## 业务边界（本期）

- 仅应用内提醒；不接入第三方推送 SaaS、不做离线消息。
- 不做在线支付与物流；不做跨家庭社交排行。
- 任务、积分、商品、目标的完整页面在后续迭代接入，当前为脚手架骨架。
