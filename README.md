# 白玉京（13.14.52:0000）移动端协议复刻 + 原生 App

对 `http://13.14.52:0000/<站点入口>`（入口路径已隐去）的前端产物做了静态拆包 + 运行时验证，
还原出移动端 H5（`/app/*`）所用的全部接口、鉴权方式、下单编排逻辑，并给出：

| 目录 | 内容 |
| --- | --- |
| `docs/API.md` | 接口清单、请求/响应结构、错误码、鉴权、下单时序 |
| `docs/verification.md` | 线上实测、Mock 全链路、Android 构建与模拟器验证记录 |
| `docs/api_inventory.json` | 由 `client/crawl_api.py` 自动从 JS 产物抽取的全站接口（去噪后 610 条，含后台接口） |
| `client/byj_client.py` | Python 协议客户端（登录/验证码/查课/下单/订单/卡密），可直接当爬虫 SDK 用 |
| `client/crawl_api.py` | 接口爬取器：拉 index → site bundle → 全部 chunk，正则抽取 `GET/POST/PUT/DELETE` 路径 |
| `server/mock_api.py` | 零依赖 Mock 后端，离线跑通 App 全流程（默认 `127.0.0.1:8899`） |
| `android/` | 原生 Android App（Kotlin + Jetpack Compose + OkHttp，无 WebView；含抽奖转盘单抽/十连抽） |

## 界面展示

> 截图已对账号、密码、余额、订单与公告等敏感信息做脱敏处理。

| 首页 | 我的 |
| --- | --- |
| ![首页](docs/screenshots/home.png) | ![我的](docs/screenshots/mine.png) |

## 结论先行：协议要点

- 入口 `http://13.14.52:0000/<站点入口>` 只是 SPA 的前端路由壳（路径为站点/代理标识，此处已隐去），**接口不依赖该路径**，直接打 `/api/*` 即可（已实测）
- 基地址：`http://13.14.52:0000`，接口前缀 `/api`
- 鉴权：`Authorization: Bearer <token>`；`token` 由 `/api/auth/login` 返回，前端存 `localStorage.token`
- 无签名、无时间戳、无设备指纹。仅图形验证码（`/api/auth/captcha` 返回 `uuid + base64 png`）
- 响应统一信封：`{"code":200,"msg":"操作成功","data":...}`；`code!=200` 即业务失败；`401` 登录失效
- GET 查询参数由前端拼到 URL（axios 拦截器把 `params` 手动序列化），写法与普通 query 一致
- 下单两段式：`POST /api/order/query-courses` 按行查账号 → 勾选科目 → `POST /api/order/submit`
  免查课程走 `POST /api/order/submit-direct`（纯文本 content）

## 跑起来

### 1. 本地 Mock（不碰线上账号）

```bash
python server/mock_api.py            # 监听 0.0.0.0:8899
python client/byj_client.py --base http://127.0.0.1:8899 demo
```

### 2. 真机 / 模拟器

已在本机用 **Gradle 8.9 + JDK 21 + Android SDK 34** 完整构建并安装验证：

```bash
cd android
# 方式 A：Android Studio 打开 android/ 目录（自动下载依赖）
# 方式 B：命令行（AGP 8.5.2 / Kotlin 2.0.21 / Compose BOM 2024.09.00）
gradle :app:assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk（约 10 MB）

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.byj.app/.MainActivity
```

或者用一键脚本（自动找 SDK/JDK/Gradle、写 `local.properties`、可选安装并建立 `adb reverse`）：

```powershell
# 依赖已缓存时指定 GRADLE_USER_HOME，可离线复用
powershell -ExecutionPolicy Bypass -File tools\build_android.ps1 -GradleHome "D:\mcp\gradle-home" -Install -Mock -Device emulator-5554
```

App 登录页右上角「服务器」可改 BaseURL，也可以直接改 `byj_session.xml`：

| 场景 | BaseURL |
| --- | --- |
| 模拟器连本机 Mock（常规） | `http://10.0.2.2:8899` |
| 模拟器连本机 Mock（无 NAT/离线） | `http://127.0.0.1:8899` + `adb reverse tcp:8899 tcp:8899` |
| 真机连 PC | `http://<PC 局域网 IP>:8899` |
| 线上 | `http://13.14.52:0000` |

> 工程在中文路径（如 `D:\Desktop\白玉京`）下构建时，AGP 会拒绝执行；已在 `android/gradle.properties` 写入
> `android.overridePathCheck=true` 解决。

### 3. 已实测的界面与流程

以下截图来自模拟器（`1080x2340`）连接 `server/mock_api.py` 的真实运行结果：

| 截图 | 验证点 |
| --- | --- |
| `docs/screen_login.png` | 站点配置加载、验证码图片 base64 解码、接口地址可切换 |
| `docs/screen_home.png` | `/user/center`、`/home/order-stats`、公告、底部导航 |
| `docs/screen_course.png` | 分类、搜索、课程分页列表 |
| `docs/screen_course_detail.png` | `/course/{cid}/params` 动态参数（单选/数字/开关/区间） |
| `docs/screen_course_accounts.png` | `/course/{cid}/expand` 备注、省份、config 参数 |
| `docs/screen_course_query.png` | `/order/query-courses` 账号行解析与查课结果 |
| `docs/screen_course_subjects.png` | 科目勾选、全选 |
| `docs/screen_orders.png` | `/order/page` 新订单落库、状态/进度/金额 |
| `docs/screen_order_detail.png` | `/order/{oid}` 详情与处理日志 |
| `docs/screen_mine.png` | 余额、卡密入口、服务器切换、退出登录 |
| `docs/screen_401.png` | 失效 token 触发 401，自动回登录页 |

### 4. Python 客户端

```python
from byj_client import ByjClient
c = ByjClient()
cap = c.captcha()                       # {"captchaEnabled":True,"uuid":...,"img":"<base64>"}
c.login("账号", "密码", code="1234", uuid=cap["uuid"])
print(c.user_center())
print(c.course_page(keyword="高等数学")["rows"][:3])
```

验证码识别可接 `ddddocr`（脚本内已留 hook，安装后自动使用）。

> Mock 的验证码由标准库实时绘制（120×40 PNG，4 位数字），响应里额外带 `code` 字段便于自动化；
> 登录时任意非空验证码都通过，真实站点则严格校验 `uuid + code`。

## 目录结构

```
白玉京/
├─ README.md
├─ docs/
│  ├─ API.md
│  ├─ verification.md
│  ├─ api_inventory.json
│  ├─ captcha_sample.png
│  └─ screen_*.png
├─ client/
│  ├─ byj_client.py
│  └─ crawl_api.py
├─ server/
│  └─ mock_api.py
├─ tools/
│  └─ build_android.ps1
└─ android/
   ├─ settings.gradle.kts
   ├─ build.gradle.kts
   ├─ gradle.properties
   ├─ local.properties          # sdk.dir，本地生成，已 gitignore
   └─ app/
      ├─ build.gradle.kts
      ├─ proguard-rules.pro
      └─ src/main/
         ├─ AndroidManifest.xml
         ├─ res/values/{strings,themes}.xml
         └─ java/com/byj/app/
            ├─ MainActivity.kt
            ├─ data/{Api,Models,Repo}.kt
            └─ ui/{Root,Login,Home,Course,Orders,Mine,Pay,Tickets,ChatHall,Wheel,Common,Theme}.kt
```
