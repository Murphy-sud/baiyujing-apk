# 复刻验证记录

所有结论都可用仓库内脚本复现；以下为实际执行结果。

## 1. 线上接口实测（`http://13.14.52:0000/api`）

| 请求 | 结果 |
| --- | --- |
| `GET /system/site-config` | `code=200`；`data` 键：`siteName, keywords, description, logo, recordNo, popupNotice, watermarkEnabled, maintenanceEnabled, loginImage, loginCardOpacity, superiorMigrationEnabled` |
| `GET /auth/captcha` | `code=200`；`data` 键：`captchaEnabled=True, uuid, img`（`img` 为**裸 base64 PNG**，无 `data:` 前缀） |
| `POST /auth/login`（无 code） | `{"code":500,"msg":"请输入验证码","data":null}` |
| `POST /auth/login`（错误 code） | `{"code":500,"msg":"验证码错误","data":null}` |
| `GET /auth/info`（无 token） | `{"code":401,...}` |

```bash
python -c "
import json,urllib.request
for p in ['/system/site-config','/auth/captcha']:
    d=json.loads(urllib.request.urlopen('http://13.14.52:0000/api'+p).read())
    print(p, d['code'], sorted((d.get('data') or {}).keys()))
"
```

## 2. Python 客户端 + Mock 全链路

`python server/mock_api.py` 后执行：

```bash
python -c "
import sys; sys.path.insert(0,'client')
from byj_client import ByjClient
c=ByjClient(base='http://127.0.0.1:8899')
cap=c.captcha(); c.login('demo','1',code=cap['code'],uuid=cap['uuid'])
print(c.user_center())
print(c.order_stats())
print(c.course_params(1001))
q=c.query_account(1001,'','18800000001','pw')
print(q)
print(c.submit(1001,[q],{'examType':'2'},['急单'],'湖南'))
print(c.orders()['total'], c.order('20261214001')['status'])
print(c.card_use('CARD-1'))
"
```

实测输出（节选）：`submit -> 下单成功，共 1 单`、`orders -> 3`、`card_use -> 充值成功`。
未登录时调用受保护接口返回 `401 登录已失效，请重新登录`。

## 3. Android 构建

```text
Gradle 8.9 / JDK 21 / AGP 8.5.2 / Kotlin 2.0.21 / Compose BOM 2024.09.00
compileSdk 34, minSdk 24, targetSdk 34
BUILD SUCCESSFUL
app/build/outputs/apk/debug/app-debug.apk  ≈ 10.4 MB
```

## 4. 模拟器运行（Mock 后端）

设备 `1080x2340`，通过 `adb reverse tcp:8899 tcp:8899` 连接本机 Mock，BaseURL=`http://127.0.0.1:8899`。

已验证流程：

1. 登录页：站点名/公告来自 `/system/site-config`，验证码图片正常渲染（`docs/screen_login.png`）
2. 登录成功 → 首页余额、本月单量、公告、热门课程（`docs/screen_home.png`）
3. 下单页：分类 + 搜索 + 分页列表（`docs/screen_course.png`）
4. 课程详情：`params` 渲染单选/数字/开关/区间，`expand` 渲染备注/省份/代理配置（`docs/screen_course_detail.png`、`docs/screen_course_accounts.png`）
5. 账号行 `hnu 18800000001 pw` → `POST /order/query-courses` 成功返回学生姓名与 4 个科目（`docs/screen_course_query.png`）
6. 勾选/全选科目 → `POST /order/submit` 成功，清空已查结果（`docs/screen_course_subjects.png`）
7. 订单列表出现新订单 `20261214009`，状态「待处理」，金额 ¥25（`docs/screen_orders.png`）
8. 订单详情 + 处理日志（`docs/screen_order_detail.png`）
9. 我的：余额、卡密入口、接口切换、退出登录（`docs/screen_mine.png`）
10. 失效 token 启动：`/user/center` 返回 401 → 自动清除 token 并回到登录页（`docs/screen_401.png`）

## 5. 环境坑位

- **中文路径**：AGP 直接拒绝构建，`android/gradle.properties` 已加 `android.overridePathCheck=true`
- **模拟器无默认路由**（本次环境）：改用 `adb reverse tcp:8899 tcp:8899` + `http://127.0.0.1:8899`
- **真机 USB 安装被拦截**（MIUI/HyperOS）：需在开发者选项打开「USB 安装」，或换模拟器
- **验证码**：真实站点返回裸 base64；Android 端用 `Base64.DEFAULT` 解码，不要拼 `data:image/png;base64,`
