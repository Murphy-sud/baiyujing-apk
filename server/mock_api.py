#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
白玉京 移动端 Mock 后端（零依赖，仅标准库）

用途：不碰线上真实账号，跑通原生 App / Python 客户端的全流程。
     python server/mock_api.py            # 0.0.0.0:8899
     App 里把 BaseURL 改成 http://10.0.2.2:8899（模拟器）或 http://<PC-IP>:8899

已实现接口与 docs/API.md 一致，响应信封 {code,msg,data}。
"""

from __future__ import annotations

import base64
import json
import random
import re
import struct
import threading
import time
import zlib
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlparse

TOKEN = "mock-token-1"

# --------------------------------------------------------------- 验证码（纯标准库）

_FONT = {
    "0": ("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
    "1": ("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
    "2": ("01110", "10001", "00001", "00010", "00100", "01000", "11111"),
    "3": ("11111", "00010", "00100", "00010", "00001", "10001", "01110"),
    "4": ("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
    "5": ("11111", "10000", "11110", "00001", "00001", "10001", "01110"),
    "6": ("00110", "01000", "10000", "11110", "10001", "10001", "01110"),
    "7": ("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
    "8": ("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
    "9": ("01110", "10001", "10001", "01111", "00001", "00010", "01100"),
}


def _png(width: int, height: int, pixels: list[list[tuple[int, int, int]]]) -> bytes:
    """最小 PNG 编码器：RGB8、无滤波。"""
    raw = b"".join(
        b"\x00" + bytes(c for px in row for c in px) for row in pixels
    )

    def chunk(tag: bytes, data: bytes) -> bytes:
        return (
            struct.pack(">I", len(data))
            + tag
            + data
            + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
        )

    header = struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)
    return (
        b"\x89PNG\r\n\x1a\n"
        + chunk(b"IHDR", header)
        + chunk(b"IDAT", zlib.compress(raw, 9))
        + chunk(b"IEND", b"")
    )


def captcha_png(text: str, width: int = 120, height: int = 40) -> str:
    bg = (247, 245, 251)
    pixels = [[bg for _ in range(width)] for _ in range(height)]
    rnd = random.Random(text)

    # 干扰线
    for _ in range(3):
        y0, y1 = rnd.randrange(height), rnd.randrange(height)
        for x in range(width):
            y = y0 + (y1 - y0) * x // width
            if 0 <= y < height:
                pixels[y][x] = (205, 190, 235)

    # 5x7 点阵字，放大 4 倍
    scale, top = 4, 6
    x = 8
    for ch in text:
        glyph = _FONT.get(ch, _FONT["8"])
        color = (rnd.randrange(40, 90), rnd.randrange(40, 90), rnd.randrange(120, 190))
        for gy, line in enumerate(glyph):
            for gx, bit in enumerate(line):
                if bit != "1":
                    continue
                for dy in range(scale):
                    for dx in range(scale):
                        px, py = x + gx * scale + dx, top + gy * scale + dy
                        if 0 <= px < width and 0 <= py < height:
                            pixels[py][px] = color
        x += len(glyph[0]) * scale + 8

    return base64.b64encode(_png(width, height, pixels)).decode("ascii")


USER = {
    "uid": 10086,
    "account": "demo001",
    "name": "测试代理",
    "money": 888.5,
    "totalRecharge": 2000.0,
    "email": "demo@example.com",
    "vip": 1,
}

COURSES = [
    {"cid": 1001, "name": "高等数学（上）", "price": 25.0, "priceLabel": "¥", "categoryId": 1,
     "noCheck": False, "noticeType": "1", "collected": False, "teacherName": "李老师"},
    {"cid": 1002, "name": "大学英语（二）", "price": 20.0, "priceLabel": "¥", "categoryId": 1,
     "noCheck": False, "noticeType": "", "collected": True, "teacherName": "王老师"},
    {"cid": 1003, "name": "计算机基础", "price": 30.0, "priceLabel": "¥", "categoryId": 2,
     "noCheck": False, "noticeType": "", "collected": False, "teacherName": "赵老师"},
    {"cid": 1004, "name": "形势与政策（免查）", "price": 12.0, "priceLabel": "¥", "categoryId": 3,
     "noCheck": True, "noticeType": "", "collected": False, "teacherName": "孙老师"},
    {"cid": 1005, "name": "线性代数", "price": 22.0, "priceLabel": "¥", "categoryId": 1,
     "noCheck": False, "noticeType": "", "collected": False, "teacherName": "周老师"},
    {"cid": 1006, "name": "毛泽东思想和中国特色社会主义理论体系概论", "price": 18.0,
     "priceLabel": "¥", "categoryId": 3, "noCheck": False, "noticeType": "", "collected": False,
     "teacherName": "吴老师"},
    {"cid": 1007, "name": "大学物理", "price": 26.0, "priceLabel": "¥", "categoryId": 2,
     "noCheck": False, "noticeType": "", "collected": False, "teacherName": "郑老师"},
    {"cid": 1008, "name": "职业生涯规划（继教）", "price": 15.0, "priceLabel": "¥", "categoryId": 4,
     "noCheck": False, "noticeType": "", "collected": False, "teacherName": "冯老师"},
]

PARAMS = [
    {"name": "examType", "title": "考试类型", "type": "seq", "style": "select",
     "options": [{"label": "线上考试", "value": "1"}, {"label": "线下考试", "value": "2"}],
     "defVal": "1"},
    {"name": "range", "title": "章节范围", "type": "number", "style": "range2", "defVal": "1~10",
     "minVal": 0, "maxVal": 100, "unit": "章"},
    {"name": "speed", "title": "速度倍率", "type": "number", "defVal": "1", "minVal": 1,
     "maxVal": 8, "unit": "x"},
    {"name": "autoExam", "title": "自动考试", "type": "switch", "defVal": "1"},
    {"name": "note", "title": "备注说明", "type": "text", "defVal": ""},
    {"name": "score", "title": "目标分数", "type": "dual", "defVal": "60-100", "minVal": 0,
     "maxVal": 100, "min2": 0},
]

EXPAND = {
    "remarks": ["无", "急单", "先刷主课"],
    "cities": ["湖南", "广东", "北京", "上海"],
    "config": [
        {"label": "代理地区", "value": "mogo_proxy", "defaultValue": "",
         "type": "seq", "options": [{"label": "自动", "value": ""},
                                    {"label": "湖南", "value": "hn"},
                                    {"label": "广东", "value": "gd"}]},
        {"label": "代理模式", "value": "mogo_proxy_mode", "defaultValue": "auto",
         "type": "seq", "options": [{"label": "自动", "value": "auto"},
                                    {"label": "指定", "value": "specified"}]},
    ],
}

ORDERS = [
    {"oid": "20261214001", "courseName": "高等数学（上）", "subjectName": "第一章 函数与极限",
     "school": "中南大学", "account": "18800000001", "status": "进行中", "process": "42%",
     "createTime": "2026-12-14 09:12:33", "fee": 25.0,
     "password": "a123456", "remark": "自动识别学校", "source": "本站"},
    {"oid": "20261214002", "courseName": "大学英语（二）", "subjectName": "Unit 1-4",
     "school": "", "account": "18800000002", "status": "已完成", "process": "100%",
     "createTime": "2026-12-13 20:03:10", "fee": 20.0,
     "password": "b123456", "remark": "", "source": "本站"},
    {"oid": "20261214003", "courseName": "计算机基础", "subjectName": "全部章节",
     "school": "湖南大学", "account": "18800000003", "status": "待处理", "process": "0%",
     "createTime": "2026-12-14 10:40:00", "fee": 30.0,
     "password": "c123456", "remark": "", "source": "本站"},
]

LOGS = [
    {"time": "2026-12-14 09:12:35", "content": "订单已提交上游"},
    {"time": "2026-12-14 09:15:02", "content": "开始处理：第一章 函数与极限"},
    {"time": "2026-12-14 09:31:44", "content": "进度 42%"},
]

# ------------------------------------------------------------------ 抽奖转盘
# 字段与前端 wheel-BHfK1pzC.js / wheel-mZMDz9Pa.js 对齐：
#   GET  /api/wheel             -> enabled, price, prizes[], logs[], feed[], poolEmpty, balance, stats
#   POST /api/wheel/spin        -> balance, index, name, amount
#   POST /api/wheel/spin-ten    -> balance, items[], totalAmount, totalPrice

WHEEL_PRICE = 2.0
WHEEL_PRIZES = [
    {"id": 1, "name": "谢谢参与", "amount": 0.0},
    {"id": 2, "name": "0.2 元", "amount": 0.2},
    {"id": 3, "name": "0.5 元", "amount": 0.5},
    {"id": 4, "name": "1 元红包", "amount": 1.0},
    {"id": 5, "name": "谢谢参与", "amount": 0.0},
    {"id": 6, "name": "2 元红包", "amount": 2.0},
    {"id": 7, "name": "0.1 元", "amount": 0.1},
    {"id": 8, "name": "5 元红包", "amount": 5.0},
]
WHEEL_WEIGHTS = [26, 18, 16, 12, 16, 4, 6, 2]
WHEEL_LOCK = threading.Lock()
WHEEL = {
    "pool": 200,
    "stats": {
        "todayCount": 2,
        "todayCost": 4.0,
        "todayWin": 1.5,
        "todayIncome": -2.5,
        "yesterdayCount": 7,
        "yesterdayIncome": -4.2,
    },
    "logs": [
        {"name": "1 元红包", "time": "12-26 10:12:08", "price": 2.0, "amount": 1.0},
        {"name": "0.5 元", "time": "12-26 09:41:26", "price": 2.0, "amount": 0.5},
    ],
    "feed": [
        {"who": "138****6621", "name": "1 元红包"},
        {"who": "demo***", "name": "0.5 元"},
        {"who": "a***9", "name": "0.2 元"},
        {"who": "wind***", "name": "0.1 元"},
    ],
}


def _round2(v):
    return round(float(v) + 1e-9, 2)


def _wheel_payload():
    with WHEEL_LOCK:
        st = WHEEL["stats"]
        return {
            "enabled": True,
            "price": WHEEL_PRICE,
            "prizes": WHEEL_PRIZES,
            "logs": list(WHEEL["logs"][:20]),
            "feed": list(WHEEL["feed"][:10]),
            "poolEmpty": WHEEL["pool"] <= 0,
            "balance": _round2(USER["money"]),
            "stats": {
                "todayCount": st["todayCount"],
                "todayIncome": _round2(st["todayIncome"]),
                "todayCost": _round2(st["todayCost"]),
                "todayWin": _round2(st["todayWin"]),
                "yesterdayCount": st["yesterdayCount"],
                "yesterdayIncome": _round2(st["yesterdayIncome"]),
            },
        }


def _pick_wheel_index():
    roll = random.uniform(0, sum(WHEEL_WEIGHTS))
    acc = 0.0
    for i, w in enumerate(WHEEL_WEIGHTS):
        acc += w
        if roll <= acc:
            return i
    return len(WHEEL_WEIGHTS) - 1


def _wheel_spin(count):
    with WHEEL_LOCK:
        if WHEEL["pool"] <= 0:
            return err(500, "今天的奖池已经抽完")
        n = min(count, WHEEL["pool"])
        total_price = _round2(WHEEL_PRICE * n)
        if USER["money"] + 1e-9 < total_price:
            return err(500, "余额不足")
        items = []
        now = time.strftime("%m-%d %H:%M:%S")
        st = WHEEL["stats"]
        for _ in range(n):
            idx = _pick_wheel_index()
            prize = WHEEL_PRIZES[idx]
            amount = float(prize["amount"])
            USER["money"] = _round2(USER["money"] - WHEEL_PRICE + amount)
            WHEEL["pool"] -= 1
            st["todayCount"] += 1
            st["todayCost"] = _round2(st["todayCost"] + WHEEL_PRICE)
            st["todayWin"] = _round2(st["todayWin"] + amount)
            st["todayIncome"] = _round2(st["todayWin"] - st["todayCost"])
            items.append({"index": idx, "name": prize["name"], "amount": amount})
            WHEEL["logs"].insert(0, {
                "name": prize["name"], "time": now,
                "price": WHEEL_PRICE, "amount": amount,
            })
            del WHEEL["logs"][20:]
            WHEEL["feed"].insert(0, {"who": "demo***", "name": prize["name"]})
            del WHEEL["feed"][20:]
        if count == 1:
            it = items[0]
            return ok({
                "balance": _round2(USER["money"]),
                "index": it["index"],
                "name": it["name"],
                "amount": it["amount"],
            })
        return ok({
            "balance": _round2(USER["money"]),
            "items": items,
            "totalAmount": _round2(sum(x["amount"] for x in items)),
            "totalPrice": total_price,
        })


def ok(data=None, msg="操作成功"):
    return {"code": 200, "msg": msg, "data": data}


def err(code, msg):
    return {"code": code, "msg": msg, "data": None}


class Handler(BaseHTTPRequestHandler):
    server_version = "ByjMock/1.0"

    # ------------------------------------------------------------- utilities

    def _send(self, obj, status=200):
        raw = json.dumps(obj, ensure_ascii=False).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(raw)))
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Access-Control-Allow-Headers", "Authorization,Content-Type")
        self.send_header("Access-Control-Allow-Methods", "GET,POST,PUT,DELETE,OPTIONS")
        self.end_headers()
        self.wfile.write(raw)

    def _body(self):
        n = int(self.headers.get("Content-Length") or 0)
        if not n:
            return {}
        raw = self.rfile.read(n)
        try:
            return json.loads(raw.decode())
        except Exception:  # noqa: BLE001
            return {}

    def _auth(self):
        h = self.headers.get("Authorization") or ""
        return h == f"Bearer {TOKEN}"

    def log_message(self, fmt, *args):  # 精简日志
        print(f"{self.command} {self.path.split('?')[0]} -> {args[1] if len(args) > 1 else ''}")

    # ---------------------------------------------------------------- routing

    def do_OPTIONS(self):  # noqa: N802
        self._send(ok(None))

    def do_GET(self):  # noqa: N802
        self.route("GET")

    def do_POST(self):  # noqa: N802
        self.route("POST")

    def do_PUT(self):  # noqa: N802
        self.route("PUT")

    def do_DELETE(self):  # noqa: N802
        self.route("DELETE")

    def route(self, method):
        u = urlparse(self.path)
        path = u.path
        q = {k: v[0] for k, v in parse_qs(u.query).items()}

        if path in ("/", "/app/login"):
            return self._send(ok({"mock": True, "hint": "这是 Mock 后端，接口前缀 /api"}))

        if path == "/api/system/site-config":
            return self._send(ok({
                "siteName": "白玉京 · Mock",
                "keywords": "白玉京",
                "description": "本地联调用 Mock 后端",
                "logo": "",
                "recordNo": "仅供本地联调",
                "popupNotice": "当前连接的是本地 Mock 服务，数据均为演示数据。",
                "watermarkEnabled": False,
                "maintenanceEnabled": False,
                "loginImage": "",
                "loginCardOpacity": 98,
            }))

        if path == "/api/auth/captcha":
            code = "".join(random.choice("0123456789") for _ in range(4))
            return self._send(ok({
                "captchaEnabled": True,
                "uuid": "mock-uuid-" + str(int(time.time())),
                "img": captcha_png(code),
                # Mock 额外回传答案，方便自动化；真实接口没有该字段，客户端会忽略
                "code": code,
            }))

        if path == "/api/auth/login" and method == "POST":
            body = self._body()
            if not (body.get("code") or "").strip():
                return self._send(err(500, "请输入验证码"))
            if not body.get("account") or not body.get("password"):
                return self._send(err(500, "请输入账号和密码"))
            return self._send(ok({"token": TOKEN, "expiresIn": 86400}))

        if path == "/api/auth/logout":
            return self._send(ok(None, "退出成功"))

        # 下面全部需要登录
        if not self._auth():
            return self._send(err(401, "登录已失效，请重新登录"))

        if path == "/api/auth/info":
            return self._send(ok(USER))
        if path == "/api/user/center":
            return self._send(ok(USER))
        if path == "/api/home/order-stats":
            return self._send(ok({"thisMonth": 128, "today": 9, "inProgress": 23,
                                  "pendingTickets": 1, "total": 1024}))
        if path == "/api/home/todo":
            return self._send(ok({"count": 3, "items": [
                {"title": "有 2 个订单异常", "type": "order"},
                {"title": "工单待回复", "type": "ticket"},
            ]}))
        if path == "/api/home/rank":
            rows = [{"cid": c["cid"], "name": c["name"], "price": c["price"],
                     "count": 1000 - i * 90} for i, c in enumerate(COURSES[:5])]
            return self._send(ok(rows))
        if path == "/api/notice/page":
            return self._send(ok({"total": 2, "rows": [
                {"id": 1, "title": "关于近期订单处理时效的说明", "time": "2026-12-13 18:00:00",
                 "content": "<p>高峰时段订单按提交顺序处理，请耐心等待。</p>"},
                {"id": 2, "title": "系统维护通知", "time": "2026-12-10 09:00:00",
                 "content": "<p>12 月 15 日 02:00-03:00 维护。</p>"},
            ]}))
        if path.startswith("/api/system/page-notice/"):
            nid = path.rsplit("/", 1)[-1]
            return self._send(ok({"id": nid, "title": "公告 " + nid,
                                  "time": "2026-12-13 18:00:00",
                                  "content": "<p>Mock 公告正文</p>"}))

        if path == "/api/course/categories":
            return self._send(ok([
                {"id": 1, "label": "数学类", "value": "1", "badge": "热", "badgePos": "inline"},
                {"id": 2, "label": "计算机", "value": "2"},
                {"id": 3, "label": "公共课", "value": "3"},
                {"id": 4, "label": "继教", "value": "4"},
            ]))

        if path == "/api/course/query-courses/page":
            cat = q.get("category", "all")
            kw = (q.get("keyword") or "").strip().lower()
            off = int(q.get("offset") or 0)
            lim = int(q.get("limit") or 100)
            rows = [c for c in COURSES if not kw or kw in c["name"].lower() or kw == str(c["cid"])]
            if cat == "collect":
                rows = [c for c in rows if c["collected"]]
            elif cat not in ("all", "", None):
                rows = [c for c in rows if str(c["categoryId"]) == str(cat)]
            page = rows[off: off + lim]
            return self._send(ok({"rows": page, "hasMore": off + lim < len(rows),
                                  "total": len(rows)}))

        if path == "/api/course/direct-courses":
            return self._send(ok([c for c in COURSES if c["noCheck"]]))

        m = re.match(r"^/api/course/(\d+)/(params|expand)$", path)
        if m:
            return self._send(ok(PARAMS if m.group(2) == "params" else EXPAND))

        m = re.match(r"^/api/course/(\d+)/collect$", path)
        if m:
            cid = int(m.group(1))
            for c in COURSES:
                if c["cid"] == cid:
                    c["collected"] = not c["collected"]
                    return self._send(ok(c["collected"], "已收藏" if c["collected"] else "已取消"))
            return self._send(err(500, "课程不存在"))

        if path == "/api/order/query-courses" and method == "POST":
            b = self._body()
            acc = b.get("account") or ""
            if acc.endswith("0"):
                return self._send(ok({"school": b.get("school") or "中南大学", "success": False,
                                      "msg": "账号或密码错误", "studentName": "", "subjects": []}))
            return self._send(ok({
                "school": b.get("school") or "中南大学",
                "success": True,
                "msg": "查询成功",
                "studentName": "张三",
                "subjects": [
                    {"id": "s1", "name": "第一章 函数与极限", "teacherName": "李老师"},
                    {"id": "s2", "name": "第二章 导数与微分", "teacherName": "李老师"},
                    {"id": "s3", "name": "第三章 不定积分", "teacherName": "李老师"},
                    {"id": "s4", "name": "第四章 定积分", "teacherName": "李老师"},
                ],
            }))

        if path in ("/api/order/submit", "/api/order/submit-direct") and method == "POST":
            b = self._body()
            cid = b.get("cid")
            name = next((c["name"] for c in COURSES if str(c["cid"]) == str(cid)), "未知课程")
            n = len(b.get("accounts") or []) or len(
                [x for x in str(b.get("content") or "").splitlines() if x.strip()])
            oid = "20261214" + str(len(ORDERS) + 1).zfill(3)
            ORDERS.insert(0, {
                "oid": oid, "courseName": name,
                "subjectName": f"{n} 个科目" if n else "未填写科目",
                "school": "", "account": (b.get("accounts") or [{}])[0].get("account", "18800000999"),
                "status": "待处理", "process": "0%",
                "createTime": time.strftime("%Y-%m-%d %H:%M:%S"), "fee": 25.0 * max(n, 1),
                "password": "", "remark": "", "source": "本站",
            })
            return self._send(ok(None, f"下单成功，共 {n} 条"))

        if path == "/api/order/page":
            status = q.get("status")
            acc = q.get("account")
            oid = q.get("oid")
            rows = ORDERS
            if status:
                rows = [o for o in rows if o["status"] == status]
            if acc:
                rows = [o for o in rows if acc in o["account"]]
            if oid:
                rows = [o for o in rows if o["oid"] == oid]
            pn = int(q.get("pageNum") or 1)
            ps = int(q.get("pageSize") or 20)
            return self._send(ok({"total": len(rows), "rows": rows[(pn - 1) * ps: pn * ps]}))

        if path in ("/api/order/refresh", "/api/order/retry"):
            b = self._body()
            return self._send(ok(None, f"已提交 {len(b.get('oids') or [])} 个订单"))

        m = re.match(r"^/api/order/(\w+)/logs$", path)
        if m:
            return self._send(ok(LOGS))

        m = re.match(r"^/api/order/(\w+)$", path)
        if m:
            oid = m.group(1)
            o = next((x for x in ORDERS if x["oid"] == oid), None)
            if not o:
                return self._send(err(500, "订单不存在"))
            detail = dict(o)
            detail.update({"logs": LOGS, "upstreamId": None, "syncState": "idle",
                           "price": o["fee"], "createTime": o["createTime"]})
            return self._send(ok(detail))

        if path == "/api/wheel" and method == "GET":
            return self._send(ok(_wheel_payload()))

        if path == "/api/wheel/spin" and method == "POST":
            self._body()
            return self._send(_wheel_spin(1))

        if path == "/api/wheel/spin-ten" and method == "POST":
            self._body()
            return self._send(_wheel_spin(10))

        if path == "/api/finance/card/use" and method == "POST":
            b = self._body()
            content = (b.get("content") or "").strip()
            if not content:
                return self._send(err(500, "请输入卡密"))
            return self._send(ok({"money": 10.0, "balance": USER["money"] + 10},
                                 "充值成功 +10 元"))

        if path == "/api/finance/card/query" and method == "POST":
            b = self._body()
            return self._send(ok({"content": b.get("content"), "money": 10.0, "used": False}))

        return self._send(err(404, f"Mock 未实现: {method} {path}"))


def main():
    import argparse

    ap = argparse.ArgumentParser()
    ap.add_argument("--host", default="0.0.0.0")
    ap.add_argument("--port", type=int, default=8899)
    a = ap.parse_args()

    srv = ThreadingHTTPServer((a.host, a.port), Handler)
    print(f"Mock 已启动: http://{a.host}:{a.port}   登录任意账号 + 任意验证码")
    print(f"token = {TOKEN}")
    try:
        srv.serve_forever()
    except KeyboardInterrupt:
        srv.shutdown()


if __name__ == "__main__":
    main()
