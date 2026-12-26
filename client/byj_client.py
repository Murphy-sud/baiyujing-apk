#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
白玉京（13.14.52:0000）移动端协议客户端 / 爬虫 SDK

只用 requests。接口路径、请求体、序列化规则均来自前端 chunk 逆向：
    assets/site-DLtjX-WC.js + order-BGA6jiKm.js + course-BVB6fnhN.js
    + query-submit-DRd0d5QN.js + orders-wyQ8BXnr.js

用法：
    from byj_client import ByjClient
    c = ByjClient(verbose=True)
    cap = c.captcha()
    c.login("账号", "密码", code="1234", uuid=cap["uuid"])
    print(c.orders(page_num=1, page_size=20))

命令行：
    python byj_client.py --base http://127.0.0.1:8899 demo
    python byj_client.py --base http://13.14.52:0000 login -u 账号 -p 密码
    python byj_client.py orders --status 进行中
"""

from __future__ import annotations

import argparse
import base64
import json
import os
import random
import re
import sys
import time
from typing import Any, Dict, Iterable, List, Optional

import requests

DEFAULT_BASE = "http://13.14.52:0000"
UA = (
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 "
    "(KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
)


class ByjError(Exception):
    """业务错误：code != 200（401 表示登录失效）。"""

    def __init__(self, code: int, msg: str, payload: Any = None):
        super().__init__(f"[{code}] {msg}")
        self.code = code
        self.msg = msg
        self.payload = payload


class ByjClient:
    def __init__(
        self,
        base: str = DEFAULT_BASE,
        token: Optional[str] = None,
        timeout: float = 20.0,
        verbose: bool = False,
        token_file: Optional[str] = None,
    ):
        self.base = base.rstrip("/")
        self.timeout = timeout
        self.verbose = verbose
        self.token_file = token_file or os.path.join(
            os.path.dirname(os.path.abspath(__file__)), ".token"
        )
        self.s = requests.Session()
        self.s.headers.update(
            {
                "User-Agent": UA,
                "Accept": "application/json, text/plain, */*",
                "Origin": self.base,
                "Referer": self.base + "/app/login",
            }
        )
        self.token = token or self._load_token()
        if self.token:
            self.s.headers["Authorization"] = f"Bearer {self.token}"

    # ------------------------------------------------------------------ core

    def _load_token(self) -> Optional[str]:
        try:
            with open(self.token_file, "r", encoding="utf-8") as f:
                return f.read().strip() or None
        except OSError:
            return None

    def _save_token(self, token: Optional[str]) -> None:
        self.token = token
        if token:
            self.s.headers["Authorization"] = f"Bearer {token}"
            try:
                with open(self.token_file, "w", encoding="utf-8") as f:
                    f.write(token)
            except OSError:
                pass
        else:
            self.s.headers.pop("Authorization", None)
            try:
                os.remove(self.token_file)
            except OSError:
                pass

    def _log(self, msg: str) -> None:
        if self.verbose:
            print(msg, file=sys.stderr)

    def request(
        self,
        method: str,
        path: str,
        params: Optional[Dict[str, Any]] = None,
        json_body: Any = None,
        retries: int = 1,
        full: bool = False,
    ) -> Any:
        url = f"{self.base}/api{path}"
        q = {k: v for k, v in (params or {}).items() if v is not None and v != ""}
        last: Optional[Exception] = None
        for attempt in range(retries + 1):
            try:
                self._log(f"{method} {url} {q or ''} {json_body or ''}")
                r = self.s.request(
                    method,
                    url,
                    params=q or None,
                    json=json_body,
                    timeout=self.timeout,
                )
                return self._unwrap(r, full)
            except ByjError as e:
                if e.code == 401:
                    self._save_token(None)
                raise
            except requests.RequestException as e:
                last = e
                if attempt < retries:
                    time.sleep(0.6 * (attempt + 1))
        raise ByjError(-1, f"网络异常: {last}")

    @staticmethod
    def _unwrap(r: requests.Response, full: bool = False) -> Any:
        try:
            body = r.json()
        except ValueError:
            raise ByjError(r.status_code, f"非 JSON 响应: {r.text[:200]}")
        if not isinstance(body, dict):
            raise ByjError(r.status_code, "响应格式错误")
        code = int(body.get("code") or r.status_code)
        if code != 200:
            raise ByjError(code, body.get("msg") or "请求失败", body.get("data"))
        return body if full else body.get("data")

    # --------------------------------------------------------------- 公共接口

    def site_config(self) -> Dict[str, Any]:
        return self.request("GET", "/system/site-config")

    def captcha(self) -> Dict[str, Any]:
        return self.request("GET", "/auth/captcha")

    def captcha_plain(self) -> str:
        """拉验证码并落盘，返回识别结果（需 ddddocr；未安装则抛错）。"""
        data = self.captcha()
        if not data.get("captchaEnabled"):
            return ""
        raw = base64.b64decode(data["img"])
        p = os.path.join(os.path.dirname(os.path.abspath(__file__)), "captcha.png")
        with open(p, "wb") as f:
            f.write(raw)
        try:
            import ddddocr  # type: ignore

            ocr = ddddocr.DdddOcr(show_ad=False)
            text = ocr.classification(raw)
            self._log(f"captcha -> {text}")
            return text
        except ImportError:
            raise ByjError(-1, f"验证码已保存到 {p}，请安装 ddddocr 或手动填写")

    # ------------------------------------------------------------------ 登录

    def login(
        self,
        account: str,
        password: str,
        code: Optional[str] = None,
        uuid: Optional[str] = None,
        remember_device: bool = False,
        admin_verification: Optional[str] = None,
    ) -> Dict[str, Any]:
        """
        先 GET /auth/captcha 拿 uuid，识别后传 code。
        成功后自动保存 token，并返回 {token, ...}。
        """
        body = {
            "account": account,
            "password": password,
            "code": code,
            "uuid": uuid,
            "adminVerification": admin_verification,
            "rememberDevice": remember_device,
        }
        data = self.request("POST", "/auth/login", json_body=body) or {}
        token = data.get("token") or data.get("accessToken")
        if not token:
            raise ByjError(-1, f"登录响应缺少 token: {data}")
        self._save_token(token)
        return data

    def login_with_captcha(self, account: str, password: str) -> Dict[str, Any]:
        cap = self.captcha()
        code = self.captcha_plain() if cap.get("captchaEnabled") else None
        return self.login(account, password, code=code, uuid=cap.get("uuid"))

    def login_by_code(self, account: str, email_code: str) -> Dict[str, Any]:
        data = self.request(
            "POST",
            "/auth/login-by-code",
            json_body={"account": account, "emailCode": email_code},
        ) or {}
        if data.get("token"):
            self._save_token(data["token"])
        return data

    def send_email_code(self, account: str) -> Any:
        return self.request("POST", "/auth/email-code", json_body={"account": account})

    def logout(self) -> Any:
        try:
            return self.request("POST", "/auth/logout", json_body={})
        finally:
            self._save_token(None)

    # -------------------------------------------------------------- 账户/首页

    def info(self) -> Dict[str, Any]:
        return self.request("GET", "/auth/info")

    def user_center(self) -> Dict[str, Any]:
        return self.request("GET", "/user/center")

    def order_stats(self) -> Dict[str, Any]:
        return self.request("GET", "/home/order-stats")

    def todo(self) -> Dict[str, Any]:
        return self.request("GET", "/home/todo")

    def rank(self, period: str = "month") -> List[Dict[str, Any]]:
        return self.request("GET", "/home/rank", params={"period": period}) or []

    def notices(self, page_num: int = 1, page_size: int = 10) -> Dict[str, Any]:
        return self.request(
            "GET", "/notice/page", params={"pageNum": page_num, "pageSize": page_size}
        )

    def notice(self, notice_id: Any) -> Dict[str, Any]:
        return self.request("GET", f"/system/page-notice/{notice_id}")

    # ------------------------------------------------------------------ 课程

    def categories(self, scope: Optional[str] = None) -> List[Dict[str, Any]]:
        return self.request("GET", "/course/categories", params={"scope": scope}) or []

    def course_page(
        self,
        category: Any = "all",
        keyword: Optional[str] = None,
        offset: int = 0,
        limit: int = 100,
        scope: Optional[str] = None,
    ) -> Dict[str, Any]:
        return self.request(
            "GET",
            "/course/query-courses/page",
            params={
                "category": category,
                "keyword": keyword,
                "offset": offset,
                "limit": limit,
                "scope": scope,
            },
        )

    def direct_courses(self) -> List[Dict[str, Any]]:
        return self.request("GET", "/course/direct-courses") or []

    def course_params(self, cid: Any) -> List[Dict[str, Any]]:
        return self.request("GET", f"/course/{cid}/params") or []

    def course_expand(self, cid: Any) -> Dict[str, Any]:
        return self.request("GET", f"/course/{cid}/expand") or {}

    def collect(self, cid: Any) -> Dict[str, Any]:
        return self.request("POST", f"/course/{cid}/collect", json_body={})

    # ------------------------------------------------------------- 下单参数

    @staticmethod
    def default_params(defs: List[Dict[str, Any]]) -> Dict[str, Any]:
        """按前端 B() 规则生成初始值。"""
        out: Dict[str, Any] = {}
        for d in defs:
            name, typ = d.get("name"), d.get("type")
            defval = d.get("defVal")
            if typ == "switch":
                out[name] = "1" if str(defval) == "1" else "0"
            elif typ == "number" and ByjClient._is_range_number(d):
                a, _, b = str(defval or "").partition("~")
                out[name] = [int(a or 0), int(b or d.get("maxVal") or 100)]
            elif typ == "number":
                out[name] = defval if defval not in (None, "") else None
            elif typ == "dual":
                a, _, b = str(defval or "").partition("-")
                out[name] = [int(a or 0), int(b or d.get("min2") or 0)]
            elif typ == "seq":
                out[name] = "" if ByjClient._is_single_select(d) else []
            else:
                out[name] = ""
        return out

    @staticmethod
    def _is_range_number(d: Dict[str, Any]) -> bool:
        return str(d.get("style") or "").endswith("2") or "~" in str(d.get("defVal") or "")

    @staticmethod
    def _is_single_select(d: Dict[str, Any]) -> bool:
        return d.get("type") == "seq" and d.get("style") == "select"

    @staticmethod
    def _encode_param(d: Dict[str, Any], v: Any) -> str:
        typ = d.get("type")
        if typ == "switch":
            return "1" if str(v) == "1" else "0"
        if typ == "number" and ByjClient._is_range_number(d):
            if isinstance(v, (list, tuple)) and len(v) == 2 and all(x not in (None, "") for x in v):
                return f"{v[0]}~{v[1]}"
            return ""
        if typ == "number":
            return "" if v is None else str(v)
        if typ == "dual":
            if isinstance(v, (list, tuple)) and len(v) == 2 and all(x not in (None, "") for x in v):
                return f"{v[0]}-{v[1]}"
            return ""
        if typ == "seq" and isinstance(v, list):
            return "&".join(str(x) for x in v)
        return str("" if v is None else v).strip()

    @classmethod
    def build_params(
        cls, defs: List[Dict[str, Any]], values: Dict[str, Any]
    ) -> Dict[str, str]:
        """过滤空值 / 默认值，得到最终 params。"""
        out: Dict[str, str] = {}
        for d in defs:
            name = d.get("name")
            enc = cls._encode_param(d, values.get(name))
            if not enc:
                continue
            if d.get("type") not in ("seq", "text"):
                default = cls._encode_param(d, cls.default_params([d]).get(name))
                if enc == default:
                    continue
            out[name] = enc
        return out

    # --------------------------------------------------------------- 下单流程

    @staticmethod
    def parse_accounts(text: str) -> List[Dict[str, str]]:
        """
        前端 Ht() 同款：按行解析
            3 段以上 -> 学校 账号 密码
            2 段     -> 账号 密码
        """
        rows: List[Dict[str, str]] = []
        for i, line in enumerate(re.split(r"\r\n|\r|\n", text or ""), 1):
            parts = [p for p in re.split(r"\s+", line.strip()) if p]
            if not parts:
                continue
            if len(parts) < 2:
                raise ByjError(-1, f"第 {i} 行格式错误，至少要有账号和密码")
            if len(parts) >= 3:
                school, account, password = parts[0], parts[1], parts[2]
            else:
                school, account, password = "", parts[0], parts[1]
            rows.append({"school": school, "account": account, "password": password})
        if not rows:
            raise ByjError(-1, "请填写下单信息")
        if len(rows) > 200:
            raise ByjError(-1, "一次最多查询 200 个账号")
        return rows

    def query_account(
        self, cid: Any, school: str, account: str, password: str
    ) -> Dict[str, Any]:
        return self.request(
            "POST",
            "/order/query-courses",
            json_body={
                "cid": cid,
                "school": school,
                "account": account,
                "password": password,
            },
        )

    def submit(
        self,
        cid: Any,
        accounts: List[Dict[str, Any]],
        params: Optional[Dict[str, str]] = None,
        remarks: Optional[List[str]] = None,
        city: Optional[str] = None,
        config: Optional[Dict[str, Any]] = None,
    ) -> str:
        """查课后提交。accounts 需含 subjects:[{id,name}]。"""
        clean = [a for a in accounts if a.get("subjects")]
        if not clean:
            raise ByjError(-1, "请选择科目")
        body: Dict[str, Any] = {"cid": cid, "accounts": clean, "params": params or {}}
        if remarks:
            body["remarks"] = remarks
        if city:
            body["city"] = city
        if config:
            body["config"] = config
        return self.request("POST", "/order/submit", json_body=body, full=True).get("msg")

    def submit_direct(
        self,
        cid: Any,
        content: str,
        params: Optional[Dict[str, str]] = None,
        remarks: Optional[List[str]] = None,
        city: Optional[str] = None,
        config: Optional[Dict[str, Any]] = None,
    ) -> str:
        body: Dict[str, Any] = {"cid": cid, "content": content, "params": params or {}}
        if remarks:
            body["remarks"] = remarks
        if city:
            body["city"] = city
        if config:
            body["config"] = config
        return self.request("POST", "/order/submit-direct", json_body=body, full=True).get("msg")

    # ------------------------------------------------------------------ 订单

    def orders(
        self,
        page_num: int = 1,
        page_size: int = 20,
        status: Optional[str] = None,
        account: Optional[str] = None,
        course_name: Optional[str] = None,
        oid: Optional[str] = None,
    ) -> Dict[str, Any]:
        return self.request(
            "GET",
            "/order/page",
            params={
                "pageNum": page_num,
                "pageSize": page_size,
                "status": status,
                "account": account,
                "courseName": course_name,
                "oid": oid,
            },
        )

    def order(self, oid: Any) -> Dict[str, Any]:
        return self.request("GET", f"/order/{oid}")

    def order_logs(self, oid: Any) -> List[Dict[str, Any]]:
        return self.request("GET", f"/order/{oid}/logs") or []

    def refresh_orders(self, oids: Iterable[Any]) -> Any:
        return self.request("POST", "/order/refresh", json_body={"oids": list(oids)})

    def retry_orders(self, oids: Iterable[Any]) -> Any:
        return self.request("POST", "/order/retry", json_body={"oids": list(oids)})

    def cancel_orders(self, oids: Iterable[Any]) -> Any:
        return self.request("POST", "/order/cancel", json_body={"oids": list(oids)})

    # ------------------------------------------------------------------ 财务

    def card_use(self, content: str) -> Dict[str, Any]:
        return self.request("POST", "/finance/card/use", json_body={"content": content})

    def card_query(self, content: str) -> Dict[str, Any]:
        return self.request("POST", "/finance/card/query", json_body={"content": content})

    # -------------------------------------------------------------- 抽奖转盘

    def wheel(self) -> Dict[str, Any]:
        """GET /wheel：转盘配置、奖池、余额、今日统计、中奖播报与我的记录。"""
        return self.request("GET", "/wheel")

    def wheel_spin(self) -> Dict[str, Any]:
        """POST /wheel/spin：单次抽奖，返回 {balance, index, name, amount}。"""
        return self.request("POST", "/wheel/spin", json_body={})

    def wheel_spin_ten(self) -> Dict[str, Any]:
        """POST /wheel/spin-ten：十连抽，返回 {balance, items[], totalAmount, totalPrice}。"""
        return self.request("POST", "/wheel/spin-ten", json_body={})


# ---------------------------------------------------------------------- CLI


def _print(obj: Any) -> None:
    print(json.dumps(obj, ensure_ascii=False, indent=2))


def main(argv: Optional[List[str]] = None) -> int:
    ap = argparse.ArgumentParser("byj_client")
    ap.add_argument("--base", default=os.getenv("BYJ_BASE", DEFAULT_BASE))
    ap.add_argument("-v", "--verbose", action="store_true")
    sub = ap.add_subparsers(dest="cmd", required=True)

    sub.add_parser("demo")
    sub.add_parser("site")
    sub.add_parser("me")
    sub.add_parser("orders")
    sub.add_parser("category")

    p = sub.add_parser("login")
    p.add_argument("-u", "--user", required=True)
    p.add_argument("-p", "--password", required=True)
    p.add_argument("--code")
    p.add_argument("--uuid")

    p = sub.add_parser("course")
    p.add_argument("-k", "--keyword", default=None)
    p.add_argument("--scope", default=None)

    p = sub.add_parser("order")
    p.add_argument("oid")

    p = sub.add_parser("wheel")
    p.add_argument("--spin", action="store_true", help="单次抽奖")
    p.add_argument("--ten", action="store_true", help="十连抽")

    args = ap.parse_args(argv)
    c = ByjClient(base=args.base, verbose=args.verbose)

    try:
        if args.cmd == "site":
            _print(c.site_config())
        elif args.cmd == "login":
            if args.code:
                _print(c.login(args.user, args.password, args.code, args.uuid))
            else:
                _print(c.login_with_captcha(args.user, args.password))
        elif args.cmd == "me":
            _print(c.user_center())
        elif args.cmd == "orders":
            _print(c.orders())
        elif args.cmd == "order":
            _print(c.order(args.oid))
        elif args.cmd == "category":
            _print(c.categories())
        elif args.cmd == "course":
            page = c.course_page(keyword=args.keyword, scope=args.scope)
            for row in (page.get("rows") or [])[:20]:
                print(f'{row.get("cid"):>8}  {row.get("name")}  ¥{row.get("price")}')
        elif args.cmd == "wheel":
            if args.spin:
                _print(c.wheel_spin())
            elif args.ten:
                _print(c.wheel_spin_ten())
            else:
                _print(c.wheel())
        elif args.cmd == "demo":
            site = c.site_config()
            print("站点:", site.get("siteName"))
            cap = c.captcha()
            print("验证码开启:", cap.get("captchaEnabled"), "uuid:", cap.get("uuid"))
            try:
                page = c.course_page(limit=5)
                for row in page.get("rows") or []:
                    print("课程:", row.get("cid"), row.get("name"), row.get("price"))
            except ByjError as e:
                print("课程接口需要登录或换真实后端:", e)
        return 0
    except ByjError as e:
        print("ERROR", e, file=sys.stderr)
        return 2


if __name__ == "__main__":
    raise SystemExit(main())
