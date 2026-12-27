# student-time-manage-android

学生时间管理 Android 原生端（Kotlin），对接后端 `student-time-manage-server`。

## 技术基线

- Kotlin 1.9.24、AGP 8.5.2、Gradle 8.9、JDK 17
- minSdk 26 / targetSdk 34 / compileSdk 34
- 网络：OkHttp 4.12.0；序列化：Gson 2.11.0；协程：kotlinx-coroutines-android
- UI：AppCompat / Material / ConstraintLayout / RecyclerView / ViewBinding
- 图片：Coil 2.6.0（后续商品图标复用）

## 目录约定

| 目录 | 职责 |
|---|---|
| `data/Api.kt` | OkHttp 封装、统一响应外壳、鉴权头、各业务接口 |
| `data/Models.kt` | 与后端契约对齐的数据模型 |
| `data/Session.kt` | 本地会话：token、用户标识、家庭归属、角色、设备标识 |
| `ui/` | 登录与主链路页面：概览、今日任务打卡/请假/跳过、家长审核、积分流水与加减分、商品兑换/上下架、目标兑现/取消、兑换发放、成员管理与模板/商品/目标配置表单 |

## 构建

- Gradle 8.7、JDK 17；`local.properties` 仅配置 `sdk.dir`（已被根 `.gitignore` 忽略，不入库）。
- 命令行构建：`gradle assembleDebug --no-daemon`，产物 `app/build/outputs/apk/debug/app-debug.apk`；也可在 Android Studio 中打开本目录同步。
- 后端地址由 `BuildConfig.API_BASE` 注入，默认线上 `https://www.nohub.site/smtm/api/v1`。
- 本地模拟器调试可覆盖：`gradle assembleDebug -PapiBase=http://10.0.2.2:8087/api/v1`。

## 签名与敏感信息

- 签名口令不写进仓库：读取 `local.properties`（本地开发）或环境变量（CI）。
- 支持键：`RELEASE_STORE_FILE`、`RELEASE_STORE_PASSWORD`、`RELEASE_KEY_ALIAS`、`RELEASE_KEY_PASSWORD`。
- `local.properties` 已在根 `.gitignore` 忽略，不入库。

## 业务边界（本期）

- 仅应用内提醒；不接入第三方推送 SaaS、不接厂商离线推送。
- 不做在线支付与物流；不做跨家庭社交排行。
- 接口契约、枚举取值与错误码以后端 [详细设计](../docs/详细设计.md) 为准。
