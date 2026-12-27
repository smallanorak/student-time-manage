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
| `utils/format.js` | 枚举状态文案映射 |
| `pages/home` | 今日任务、概览、打卡/请假/跳过、家长审核、模板入口 |
| `pages/points` | 积分账户、流水与家长加减分 |
| `pages/reward` | 商品兑换、目标进度、兑换记录发放/取消 |
| `pages/profile` | 家庭成员、加入码、加入家庭、退出登录 |
| `pages/template` | 任务模板新建/编辑/停用/生成实例 |
| `pages/goods-form` | 奖励商品新建表单 |
| `pages/goal-form` | 奖励目标新建表单 |

## 后端地址与域名

- `utils/api.js` 中 `BASE` 指向线上 HTTPS 域名；生产环境须在小程序后台「开发设置-服务器域名」配置该合法域名。
- 仓库内不写真实服务器 IP；本地开发可在微信开发者工具中勾选「不校验合法域名」后指向调试地址。

## 登录

- 微信端走 `wx.login` 取 `code`，调用后端 `/auth/login/wechat`，由后端 code2session 归并用户并签发 token。
- 后端 `WECHAT_APPID` / `WECHAT_SECRET` 由环境变量注入，未配置时微信登录不可用。

## 业务边界（本期）

- 仅应用内提醒；不接入第三方推送 SaaS、不做离线消息。
- 不做在线支付与物流；不做跨家庭社交排行。
- 主链路页面已落地：任务打卡/审核、积分流水、商品兑换、目标、家庭成员与模板/商品/目标表单；真机联调与细节打磨迭代中。
