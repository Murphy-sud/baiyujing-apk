# 白玉京 移动端接口协议（已实测 / 逆向自前端产物）

> 目标：`http://13.14.52:0000/<站点入口>`（入口路径已隐去）
> 前端：Vue3 + Element Plus + Vite/rolldown 产物（`/assets/site-*.js` 及各懒加载 chunk）
> 本文接口均从 chunk 中提取，公共接口已于 2026-12 实测返回。

## 1. 传输层

| 项 | 值 |
| --- | --- |
| BaseURL | `http://13.14.52:0000/api` |
| 鉴权头 | `Authorization: Bearer <token>` |
| Token 来源 | `POST /auth/login` 返回 `data.token`；前端存 `localStorage["token"]` |
| 签名 | **无**（无 sign / nonce / timestamp / 设备指纹） |
| 请求体 | `application/json`（文件类除外，`multipart/form-data`） |
| 超时 | 前端 20s（登录、用户中心个别 15s） |

响应信封：

```json
{ "code": 200, "msg": "操作成功", "data": {} }
```

`code`：`200` 成功；`401` 未登录/失效；`403` 无权限；`500` 业务失败；`503` 维护中。
HTTP 状态恒为 200（业务码在 body 内），故客户端只看 `code`。

前端 axios 关键实现（原样）：

```js
var WP = axios.create({ baseURL: "/api" });
WP.interceptors.request.use(e => {
  const t = getToken();
  if (t) e.headers.Authorization = `Bearer ${t}`;
  return e;
});
WP.interceptors.response.use(e => {
  const code = e.data?.code;
  if (code === 401) logoutAndRedirect();
  if (code && code !== 200) throw new ApiError(e.data.msg);
  return e;
});
```

## 2. 公共接口（免登录）

### 2.1 站点配置

`GET /system/site-config`

```json
{ "siteName":"白玉京", "keywords":"白玉京", "description":"", "logo":"/api/uploads/202611/xxx.jpg",
  "recordNo":"严禁截图，内部使用", "popupNotice":"...", "watermarkEnabled":false,
  "maintenanceEnabled":false, "superiorMigrationEnabled":true,
  "loginImage":"/api/uploads/202611/xxx.png", "loginCardOpacity":98 }
```

### 2.2 图形验证码

`GET /auth/captcha`

```json
{ "captchaEnabled": true, "uuid": "e3b0...", "img": "iVBORw0KGgo..." }
```

`img` 为 **base64（无 data: 前缀）PNG**。登录时回传 `uuid` + 用户识别的 `code`。

### 2.3 登录

`POST /auth/login`

```json
{ "account":"账号", "password":"密码", "code":"1234", "uuid":"e3b0...",
  "adminVerification": null, "rememberDevice": false }
```

成功 `data` 至少含 `token`（若有 `rememberDevice` 还会带设备凭据）。验证码关闭时 `captchaEnabled=false`，`code/uuid` 可省略。

其他登录方式：

| 接口 | 体 |
| --- | --- |
| `POST /auth/login-by-code` | `{account, emailCode, adminVerification?}` 邮箱验证码登录 |
| `POST /auth/email-code` | `{account}` 发送邮箱验证码 |
| `POST /auth/quick-login` | `{token, adminVerification?}` 一键登录 |
| `POST /auth/logout` | 无体 |

### 2.4 注册 / 找回（站点可能关闭）

`GET /auth/register/config` → `{registerEnabled, emailVerifyEnabled, captchaEnabled, registerFee, payTypes[]}`
`POST /auth/register/email-code` `{email}`
`POST /auth/register` `{account, password, emailCode?, inviteCode?, ...}`
`POST /auth/password/email-code` `{account}`
`POST /auth/password/verify` `{account, code, uuid}`
`POST /auth/password/reset` `{account, password, token}`

## 3. 登录后：账户与首页

| 接口 | 说明 | 返回 data |
| --- | --- | --- |
| `GET /auth/info` | 当前登录态校验 + 用户信息 | 用户对象（见下） |
| `GET /user/center` | 用户中心详情 | `{uid, account, name, money, totalRecharge, email, apiKey?, inviteRate?, ...}` |
| `POST /user/center/api-key` | 生成对接密钥 | `{key}` |
| `POST /user/center/api-key/reset` | 重置密钥 | `{key}` |
| `PUT /user/center/password` | 改密 | `{oldPassword, newPassword}` |
| `PUT /user/center/email` | 绑定邮箱 | `{email, code}` |
| `POST /user/center/email/code` | 邮箱验证码 | `{email}` |
| `POST /user/center/email/unbind` | 解绑邮箱 | `{password}` |
| `PUT /user/center/dock-ip` | 对接 IP 白名单 | `{ip}` |
| `GET /user/center/superior` | 上级联系方式 | `{account, qq, wechat, ...}` |
| `GET /user/center/migrate/fee` | 迁移费用 | 金额 |
| `POST /user/center/migrate` | 迁移上级 | `{parentUid, inviteCode}` |
| `PUT /user/center/notice` | 站内通知开关 | `{notice}` |

首页聚合：

| 接口 | 说明 | 关键字段 |
| --- | --- | --- |
| `GET /home/order-stats` | 订单统计 | `thisMonth, today, inProgress, pendingTickets` |
| `GET /home/todo` | 待办 | `{count, items[]}` |
| `GET /home/inbox` | 站内信 | `{rows[], unread}` |
| `GET /home/rank?period=month` | 热销课程榜 | `[{cid, name, price, ...}]` |
| `GET /home/dashboard?days=7` | 管理端面板 | — |
| `GET /home/price-changes` | 价格变动 | — |
| `GET /home/source-stats?…` | 来源统计 | — |
| `GET /notice/page?pageNum=1&pageSize=5` | 公告分页 | `{rows:[{id,title,time,content}], total}` |
| `GET /system/page-notice/{id}` | 公告详情 | `{title, content, time}` |
| `GET /system/menus` | 后台菜单（移动端不用） | — |

## 4. 课程（查课下单）

### 4.1 课程分类

`GET /course/categories?scope=` → `[{id, label, value, badge?, badgePos?, badgeColor?, categoryId?}]`

`scope` 取值：`jijiao`（继教）/ 省略（普通）。前端另有伪分类 `all`、`collect`（我收藏的）。

### 4.2 课程分页（下单选择器）

`GET /course/query-courses/page`

| 参数 | 说明 |
| --- | --- |
| `category` | `all` / `collect` / 分类 id |
| `keyword` | 课程名或 cid |
| `offset` | 偏移（前端非页码，`0,50,100…`） |
| `limit` | 默认 100 |
| `scope` | `jijiao` 或省略 |

返回 `{rows:[Course], hasMore:Boolean}`：

```json
{ "cid": 1042, "name": "高等数学（上）", "price": 25.0, "priceLabel": "¥",
  "categoryId": 3, "noticeType": "1", "noCheck": false, "collected": false,
  "teacherName": "…", "school": "…" }
```

- `noCheck=true`：该课无需查课，直接文本下单（`/order/submit-direct`）
- `noticeType`：`1` 表示下单时需要弹出课程提示（`/course/{cid}/tips` 类文案由前端组件渲染）

### 4.3 下单附加参数定义

`GET /course/{cid}/params` → `[ParamDef]`

```json
{ "name":"examType", "title":"考试类型", "type":"seq", "style":"select",
  "options":[{"label":"线上","value":"1"}], "defVal":"1",
  "minVal":"0", "maxVal":"100", "min2":"0", "unit":"", "unit2":"" }
```

`type`：`text` | `number` | `switch` | `dual`（区间）| `seq`（多选/单选）
序列化规则（前端原样，提交时必须一致）：

| 类型 | 提交格式 |
| --- | --- |
| `switch` | `"1"` / `"0"` |
| `number`（普通） | 字符串数字 |
| `number` + `style` 以 `2` 结尾 或 `defVal` 含 `~` | `"a~b"` |
| `dual` | `"a-b"` |
| `seq` | 多选 `join("&")`；`style=select` 时单值 |
| `text` | 原字符串 |

**等于默认值或空值不下发**（前端 `H()` 过滤）。

### 4.4 高级参数（备注/省份/配置项）

`GET /course/{cid}/expand` →

```json
{ "remarks":["无","急单"], "cities":["湖南","广东"],
  "config":[{"label":"代理地区","value":"mogo_proxy","defaultValue":"", "type":"seq","options":[…]}] }
```

提交时组装：`{remarks?: string[], city?: string, config?: {name: value}}`，值为默认值时不带；
`mogo_proxy_mode != "specified"` 时同时删除 `mogo_proxy` / `mogo_proxy_label`。

### 4.5 课件收藏

`POST /course/{cid}/collect` → `{collected: Boolean, msg}`

## 5. 下单

### 5.1 逐账号查课（正式下单前置）

`POST /order/query-courses`

```json
{ "cid": 1042, "school": "中南大学", "account": "18888888888", "password": "a123456" }
```

返回：

```json
{ "school":"中南大学", "success":true, "msg":"查询成功",
  "studentName":"张三",
  "subjects":[{"id":"s1","name":"第一章 函数","teacherName":"李老师"}] }
```

失败时 `success=false`，`msg` 为原因；前端按行并发（每行一个账号，上限 200 行）。

文本行解析规则（前端原样，3 段以上视为 `学校 账号 密码`，否则 `账号 密码`）：

```js
const t = line.trim().split(/\s+/).filter(Boolean);
if (t.length >= 3) return { school: t[0], account: t[1], password: t[2] };
return { school: "", account: t[0], password: t[1] };
```

### 5.2 查课后提交（带科目勾选）

`POST /order/submit`

```json
{ "cid": 1042,
  "accounts": [
    { "school":"中南大学", "account":"18888888888", "password":"a123456",
      "studentName":"张三",
      "subjects":[{"id":"s1","name":"第一章 函数"},{"id":"s2","name":"第二章 极限"}] }
  ],
  "params": { "examType":"1", "range":"1~10" },
  "remarks": ["无"], "city": "湖南", "config": { "mogo_proxy":"1" } }
```

`data` 为空，成功提示取 `msg`。`accounts` 为空的条目会被前端过滤。

### 5.3 免查/文本提交

`POST /order/submit-direct`

```json
{ "cid": 1042, "content": "中南大学 18888888888 a123456 高等数学",
  "params": {}, "remarks": [], "city": "湖南", "config": {} }
```

格式化文案（前端 placeholder）：

```
一行一条账号信息，请务必保证课程名正确
下单格式1：学校 学号 密码 下单课程（中间用空格分隔）
下单格式2：手机 密码 下单课程（中间用空格分隔）
一行可以写多门课程，每门课程单独计费
```

### 5.4 Excel 批量

`POST /order/submit-excel`（multipart：`file` + `cid` + `params…`）

## 6. 订单

| 接口 | 说明 |
| --- | --- |
| `GET /order/page` | 分页：`pageNum, pageSize, status?, account?, courseName?, oid?` |
| `GET /order/{oid}` | 详情 |
| `GET /order/{oid}/logs` | 处理日志 |
| `GET /order/{oid}/client-logs` | 客户端日志 |
| `GET /order/{oid}/expand` | 订单高级参数 |
| `POST /order/{oid}/expand` | 修改高级参数（值对象） |
| `POST /order/refresh` | 刷新状态 `{oids:[...]}` |
| `POST /order/retry` | 补学/重试 `{oids:[...]}` |
| `POST /order/cancel` | 取消 `{oids:[...]}` |
| `POST /order/delete` | 删除 `{oids:[...]}` |
| `POST /order/refund` | 退款 `{oids:[...]}` |
| `PUT /order/status` | 批量改字段 `{oids, field, value}` |
| `POST /order/{oid}/stop` | 停止 |
| `POST /order/{oid}/password` | 补密码 `{password}` |
| `POST /order/{oid}/priority` | 加急 |
| `POST /order/{oid}/priority-level` | 加急档位 `{value}` |
| `POST /order/{oid}/instant` | 秒传/秒开 |
| `POST /order/{oid}/fast-flush` | 快速刷新 |
| `POST /order/{oid}/exam-retry` | 考试重试 |
| `POST /order/{oid}/project` | 关联项目 `{value}` |
| `POST /order/{oid}/proxy` | 代理地区 `{value}` |
| `POST /order/{oid}/dock` | 对接上游 |
| `POST /order/{oid}/{action}` | 通用动作（`value`） |
| `GET /order/{oid}/proxy-regions` | 可用代理地区 |
| `GET /order/suppliers` | 上游列表 |
| `GET /order/export?format=xlsx` | 导出 |

`GET /order/page` 返回 `{rows:[OrderRow], total}`，移动端行字段：

```
oid, courseName, subjectName, school, account, status, process(0-100,含"%"字符串), createTime, fee
```

`status` 枚举（移动端筛选项）：`""`(全部)`待处理` `进行中` `已完成` `补刷中` `异常` `异常中` `已取消` `已暂停` `已停止` `已退款`。

## 7. 工单

| 接口 | 说明 |
| --- | --- |
| `GET /work/page` | 我的工单分页 `{pageNum,pageSize,status?}` |
| `GET /work/{id}` | 详情 |
| `POST /work` | 新建 `{type, orderId?, content}` |
| `POST /work/{id}/answer` | 回复 |
| `POST /work/{id}/append` | 追加 |
| `POST /work/{id}/close` | 关闭 |
| `POST /work/{id}/ignore` | 忽略 |
| `POST /work/{id}/refund` | 转退款 |
| `POST /work/{id}/sync` | 同步上游 |
| `GET /work/quick-replies` / `PUT /work/quick-replies` | 快捷回复 |
| `GET /support/messages` / `POST /support/messages` | 客服会话 |
| `POST /file/upload/ticket-image` | 工单图片（multipart） |

工单状态：`待回复` `处理中` `已回复` `已驳回` `已关闭` `不做处理`。

## 8. 财务 / 充值

| 接口 | 说明 |
| --- | --- |
| `GET /finance/recharge/config` | 充值方式/档位/赠送（`payTypes[]`, `usdt`, `giftRules`, `minAmount`） |
| `POST /finance/recharge/pay` | 创建在线支付 `{money, type, returnUrl}` → `{outTradeNo, payUrl/qrCode, ...}` |
| `POST /finance/recharge/usdt` | 创建 USDT 支付 `{money, network, returnUrl}` |
| `GET /finance/recharge/{id}/status?outTradeNo=` | 轮询支付状态 |
| `POST /finance/recharge/{id}/check` | 手动查单 |
| `GET /finance/recharge/records` | 充值记录 |
| `POST /finance/card/query` | 卡密查询 `{content}` |
| `POST /finance/card/use` | 卡密充值 `{content}` → `{msg, money?, ...}` |
| `GET /finance/card/records` | 卡密使用记录 |
| `GET /finance/my-pay` | 收款信息 |
| `POST /finance/my-pay/withdraw` | 提现 `{amount}` |
| `GET /finance/my-pay/withdraw/info` / `…/page` | 提现配置/记录 |

## 9. 抽奖转盘

来源：`assets/wheel-BHfK1pzC.js`（页面）与 `assets/wheel-mZMDz9Pa.js`（接口封装）。
前端路由页面会先 `GET /wheel` 取全部状态；抽奖结果里的 `index` 是 `prizes` 数组下标（0 起）。

### 9.1 转盘状态

`GET /wheel`

```json
{
  "enabled": true,
  "price": 2.0,
  "prizes": [
    {"id": 1, "name": "谢谢参与", "amount": 0},
    {"id": 2, "name": "0.2 元", "amount": 0.2},
    {"id": 3, "name": "0.5 元", "amount": 0.5}
  ],
  "logs": [
    {"name": "0.5 元", "time": "12-26 09:41:26", "price": 2.0, "amount": 0.5}
  ],
  "feed": [
    {"who": "138****6621", "name": "1 元红包"}
  ],
  "poolEmpty": false,
  "balance": 888.5,
  "stats": {
    "todayCount": 2, "todayCost": 4.0, "todayWin": 1.5,
    "todayIncome": -2.5, "yesterdayCount": 7, "yesterdayIncome": -4.2
  }
}
```

| 字段 | 说明 |
| --- | --- |
| `enabled` | 活动是否开启；关闭时展示「转盘还没开放」 |
| `price` | 单次费用（元）；十连抽按钮展示 `price * 10` |
| `prizes` | 转盘奖项，`amount` 为奖金（0 表示未中奖/谢谢参与） |
| `logs` | 我的最近抽奖记录（前端标注「最近 20 次」） |
| `feed` | 全站中奖播报，`who` 为脱敏昵称，`name` 为奖项名 |
| `poolEmpty` | 当日奖池是否已抽完；为 true 时展示「今天的奖池已经抽完」 |
| `balance` | 当前可用余额，抽奖后以接口返回的 `balance` 为准 |
| `stats` | 今日/昨日统计；`todayIncome` 为净收益（奖金 - 花费），可为负 |

### 9.2 单次抽奖

`POST /wheel/spin`（无请求体）

```json
{
  "balance": 889.3,
  "index": 5,
  "name": "2 元红包",
  "amount": 2.0
}
```

前端根据 `index` 在转盘上定位奖项，旋转约 4.2 秒后提示：`抽中{name}，{amount} 元已打进余额`
（`amount=0` 时只提示 `抽中{name}`），随后重新 `GET /wheel` 刷新余额、统计、记录与播报。

### 9.3 十连抽

`POST /wheel/spin-ten`（无请求体）

```json
{
  "balance": 890.1,
  "items": [
    {"index": 1, "name": "0.2 元", "amount": 0.2},
    {"index": 0, "name": "谢谢参与", "amount": 0.0}
  ],
  "totalAmount": 0.2,
  "totalPrice": 4.0
}
```

`items` 为每次抽奖结果（通常 10 条；奖池不足时少于 10 条，前端标题显示「奖池已经抽完」）；
`totalPrice` 为本次实际扣除总额，`totalAmount` 为本次奖金合计。弹窗中按顺序展示每次结果，
并用最后一条的 `index` 定位转盘最终停靠位置，随后同样重新 `GET /wheel`。

### 9.4 管理端（App 未使用）

| 接口 | 说明 |
| --- | --- |
| `GET /wheel/admin` | 转盘配置（奖池、概率、开关等） |
| `PUT /wheel/admin` | 修改转盘配置 |
| `GET /wheel/admin/logs` | 全站抽奖记录分页 |

业务失败统一返回 `code=500` + `msg`（如「余额不足」「今天的奖池已经抽完」）；未登录返回 `401`。

## 10. 系统

| 接口 | 说明 |
| --- | --- |
| `GET /system/mobile-manifest.webmanifest` | PWA 清单 |
| `GET /system/mobile-icon` | 桌面图标 |
| `GET /system/settings` / `PUT` | 站点设置（管理端） |
| `POST /common/upload` / `POST /file/upload/image` | 通用上传 |
| `GET /system/update/check` | 版本检查 |

## 11. 移动端路由（复刻对照）

| 路由 | 页面 | 依赖接口 |
| --- | --- | --- |
| `/app/login` | 登录 | captcha, login, info, site-config |
| `/app/home` | 首页 | order-stats, todo, rank, notice/page |
| `/app/place` | 服务入口 | — |
| `/app/course` | 查课下单 | course/query-courses/page, course/{cid}/params|expand, order/query-courses, order/submit |
| `/app/jijiao` | 继教下单 | 同上（scope=jijiao） |
| `/app/direct` | 无查下单 | course/direct-courses, order/submit-direct |
| `/app/orders` | 我的订单 | order/page, order/{oid}, order/refresh, order/retry |
| `/app/pay` | 充值中心 | finance/recharge/*, finance/card/* |
| `/app/tickets` | 我的工单 | work/*, support/messages |
| `/app/profile` | 个人资料 | user/center/* |
| `/app/superior` | 联系上级 | user/center/superior |
| `/app/mine` | 我的 | user/center, auth/logout |

## 12. 实测记录（2026-12，未登录）

```
GET  /api/system/site-config  → 200 {"code":200,"data":{"siteName":"白玉京",...}}
GET  /api/auth/captcha        → 200 {"code":200,"data":{"captchaEnabled":true,"uuid":"…","img":"iVBOR…"}}
POST /api/auth/login {test}   → 200 {"code":500,"msg":"请输入验证码","data":null}
GET  /api/auth/info (无token) → 200 {"code":401,"msg":"登录已失效，请重新登录","data":null}
```
