#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
接口爬取器：从 13.14.52:0000 的前端产物里抽出全部 HTTP 接口。

流程（与人工逆向一致）：
  1. GET <ENTRY>（环境变量 BYJ_ENTRY 指定） -> 取 <script>/<link> 里的 /assets/*.js
  2. GET /assets/site-*.js          -> 里面 __vite__mapDeps 列了全部懒加载 chunk
  3. 并发拉取所有 chunk，正则抽 (get|post|put|delete|patch)(`/path`)
  4. 归一化 /${var}/... 模板路径，按首段分组写 docs/api_inventory.json

用法：
    python crawl_api.py
    python crawl_api.py --out ../docs/api_inventory.json -j 16
"""

from __future__ import annotations

import argparse
import json
import os
import re
import sys
from collections import defaultdict
from concurrent.futures import ThreadPoolExecutor, as_completed
from typing import Dict, Iterable, List, Set, Tuple

import requests

BASE = "http://13.14.52:0000"
ENTRY = os.environ.get("BYJ_ENTRY", "/app/login")
UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/124 Safari/537.36"

NOISE_HOSTS = (
    "align", "animation", "appendTo", "backgroundColor", "border", "color",
    "content", "cursor", "data", "default", "disabled", "display", "duration",
    "focus", "font", "formatter", "icon", "left", "legend", "lineHeight",
    "max", "menu", "min", "name", "offset", "order", "padding", "position",
    "radius", "right", "series", "shadow", "show", "sign", "signature", "silent",
    "size", "smooth", "source", "stack", "status", "symbol", "target", "text",
    "tooltip", "top", "type", "value", "zlevel", "scale", "symbolRotate",
)


def fetch(session: requests.Session, path: str, timeout: float = 20.0) -> str:
    url = path if path.startswith("http") else BASE + path
    r = session.get(url, timeout=timeout)
    r.raise_for_status()
    return r.text


def collect_chunks(session: requests.Session) -> List[str]:
    html = fetch(session, ENTRY)
    assets = set(re.findall(r"/assets/[A-Za-z0-9_.\-]+\.js", html))

    site = next((a for a in assets if "/site-" in a), None)
    if site:
        js = fetch(session, site)
        for name in re.findall(r'"assets/([A-Za-z0-9_.\-]+\.js)"', js):
            assets.add("/assets/" + name)
    return sorted(assets)


CALL_RE = re.compile(
    r"""\.(get|post|put|delete|patch)\(\s*[`'"]([^`'"]{2,120})[`'"]""",
    re.IGNORECASE,
)


def extract(js: str) -> Set[Tuple[str, str]]:
    out: Set[Tuple[str, str]] = set()
    for method, path in CALL_RE.findall(js):
        if not path.startswith("/"):
            continue
        if "${" in path:  # 归一化模板变量，保留结构
            path = re.sub(r"\$\{[^}]*\}", "{param}", path)
        first = path.lstrip("/").split("/")[0].split("?")[0]
        if first in NOISE_HOSTS and "/" not in path.lstrip("/")[5:]:
            continue
        if first and first[0].isupper() and first[0].isascii():
            continue
        out.add((method.upper(), path))
    return out


def main(argv: List[str] | None = None) -> int:
    here = os.path.dirname(os.path.abspath(__file__))
    ap = argparse.ArgumentParser("crawl_api")
    ap.add_argument("--out", default=os.path.join(here, "..", "docs", "api_inventory.json"))
    ap.add_argument("-j", "--jobs", type=int, default=12)
    args = ap.parse_args(argv)

    s = requests.Session()
    s.headers["User-Agent"] = UA

    print("[1/3] 抓入口页 + 收集 chunk")
    chunks = collect_chunks(s)
    print(f"      {len(chunks)} 个 js")

    found: Dict[str, Set[Tuple[str, str]]] = defaultdict(set)
    errors: List[str] = []

    def work(path: str) -> Tuple[str, Set[Tuple[str, str]]]:
        try:
            js = fetch(s, path, timeout=25)
        except Exception as e:  # noqa: BLE001
            errors.append(f"{path}: {e}")
            return path, set()
        return path, extract(js)

    print("[2/3] 并发抽取接口")
    with ThreadPoolExecutor(max_workers=args.jobs) as ex:
        futs = [ex.submit(work, c) for c in chunks]
        for i, f in enumerate(as_completed(futs), 1):
            path, eps = f.result()
            if eps:
                found[path] = eps
            if i % 40 == 0:
                print(f"      {i}/{len(chunks)}")

    by_module: Dict[str, List[Dict[str, str]]] = defaultdict(list)
    for chunk, eps in found.items():
        for method, path in eps:
            by_module[path.lstrip("/").split("/")[0] or "root"].append(
                {"method": method, "path": path, "chunk": os.path.basename(chunk)}
            )

    total = sum(len(v) for v in by_module.values())
    inventory = {
        "base": BASE + "/api",
        "auth": "Authorization: Bearer <token>",
        "entry": ENTRY,
        "chunks": len(chunks),
        "endpoints_total": total,
        "modules": {
            k: sorted(v, key=lambda x: x["path"])
            for k, v in sorted(by_module.items())
        },
    }

    out = os.path.abspath(args.out)
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with open(out, "w", encoding="utf-8") as f:
        json.dump(inventory, f, ensure_ascii=False, indent=2)

    print(f"[3/3] 写入 {out}")
    print(f"      接口 {total} 个，模块 {len(by_module)} 个")
    for k, v in sorted(by_module.items(), key=lambda kv: -len(kv[1])):
        print(f"      {k:<14} {len(v):>4}")
    if errors:
        print(f"      抓取失败 {len(errors)} 个（不影响结果）")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
