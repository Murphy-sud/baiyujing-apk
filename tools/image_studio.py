#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""白玉京 · 图像工坊 —— 单文件 Tkinter 图像生成客户端

依赖：Python 3.9+、tkinter（自带）、Pillow（pip install pillow）
用法：python tools/image_studio.py

调用 OpenAI 兼容接口：
  GET  {base_url}/models
  POST {base_url}/images/generations
配置保存在同目录 image_studio_config.json，出图保存在同目录 image_outputs/。
"""
from __future__ import annotations

import base64
import io
import json
import queue
import threading
import time
import urllib.error
import urllib.request
from datetime import datetime
from pathlib import Path

import tkinter as tk
from tkinter import filedialog, messagebox, ttk

try:
    from PIL import Image, ImageTk
except ImportError:  # pragma: no cover
    print("缺少 Pillow，请先执行: pip install pillow")
    raise SystemExit(1)

APP_DIR = Path(__file__).resolve().parent
CFG_PATH = APP_DIR / "image_studio_config.json"
OUT_DIR = APP_DIR / "image_outputs"

DEFAULT_BASE_URL = "http://13.14.52:0000/v1"
DEFAULT_API_KEY = "sk-7892da6c67541ebd7e42e210a550c22ed2f109b53d8b390506ebd21ea03777af"
DEFAULT_MODELS = [
    "gpt-image-2.5-5pro",
    "gpt-image-2",
    "gpt-image-2.5",
    "gpt-image-2.6",
]
SIZES = ["1024x1024", "1024x1536", "1536x1024", "1792x1024", "1024x1792", "512x512", "auto"]
PREVIEW_W, PREVIEW_H = 760, 620


def load_cfg() -> dict:
    cfg = {
        "base_url": DEFAULT_BASE_URL,
        "api_key": DEFAULT_API_KEY,
        "model": DEFAULT_MODELS[0],
        "models": list(DEFAULT_MODELS),
        "size": SIZES[0],
        "n": 1,
    }
    if CFG_PATH.exists():
        try:
            data = json.loads(CFG_PATH.read_text(encoding="utf-8"))
            if isinstance(data, dict):
                cfg.update({k: data[k] for k in cfg if k in data})
        except Exception:
            pass
    return cfg


def save_cfg(cfg: dict) -> None:
    try:
        CFG_PATH.write_text(json.dumps(cfg, ensure_ascii=False, indent=2), encoding="utf-8")
    except Exception:
        pass


def http_json(url: str, api_key: str, payload: dict | None = None, timeout: int = 60):
    headers = {"Authorization": f"Bearer {api_key}", "Accept": "application/json"}
    data = None
    if payload is not None:
        headers["Content-Type"] = "application/json"
        data = json.dumps(payload).encode("utf-8")
    req = urllib.request.Request(url, data=data, headers=headers,
                                 method="POST" if data is not None else "GET")
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            body = resp.read().decode("utf-8", "replace")
            return json.loads(body)
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", "replace")
        msg = raw
        try:
            j = json.loads(raw)
            err = j.get("error") or j
            if isinstance(err, dict):
                msg = err.get("message") or err.get("code") or raw
            else:
                msg = str(err)
        except Exception:
            pass
        raise RuntimeError(f"HTTP {e.code}: {msg}") from None
    except urllib.error.URLError as e:
        raise RuntimeError(f"网络错误: {e.reason}") from None


def fetch_bytes(url: str, timeout: int = 120) -> bytes:
    req = urllib.request.Request(url, headers={"User-Agent": "byj-image-studio/1.0"})
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return resp.read()


class ImageStudio(tk.Tk):
    def __init__(self):
        super().__init__()
        self.title("白玉京 · 图像工坊")
        self.geometry("1220x800")
        self.minsize(1040, 700)
        self.configure(bg="#f4f1ea")

        self.cfg = load_cfg()
        self.q: queue.Queue = queue.Queue()
        self.images: list[dict] = []
        self.idx = 0
        self.photo = None
        self.busy = False
        self._style()
        self._build()
        self._apply_cfg()
        self.after(80, self._poll)
        if self.var_key.get().strip():
            self.fetch_models(silent=True)

    # ---------- 样式 ----------
    def _style(self):
        s = ttk.Style(self)
        try:
            s.theme_use("clam")
        except tk.TclError:
            pass
        bg, panel, accent, ink = "#f4f1ea", "#fffdf8", "#8c2f24", "#2b2723"
        self.bg, self.panel, self.accent, self.ink = bg, panel, accent, ink
        s.configure(".", background=bg, foreground=ink, font=("Microsoft YaHei UI", 10))
        s.configure("TFrame", background=bg)
        s.configure("Panel.TFrame", background=panel, relief="flat")
        s.configure("TLabel", background=bg, foreground=ink)
        s.configure("Panel.TLabel", background=panel, foreground=ink)
        s.configure("Title.TLabel", background=panel, foreground=accent,
                    font=("Microsoft YaHei UI", 15, "bold"))
        s.configure("Hint.TLabel", background=panel, foreground="#8a8178",
                    font=("Microsoft YaHei UI", 9))
        s.configure("TButton", padding=(10, 6))
        s.configure("Accent.TButton", background=accent, foreground="#ffffff",
                    padding=(12, 8), font=("Microsoft YaHei UI", 10, "bold"))
        s.map("Accent.TButton",
              background=[("disabled", "#c9b8b4"), ("active", "#a83a2d")],
              foreground=[("disabled", "#f1e9e6")])
        s.configure("TCombobox", padding=3)
        s.configure("TSpinbox", padding=3)
        s.configure("TCheckbutton", background=panel)
        s.configure("TRadiobutton", background=panel)

    # ---------- 布局 ----------
    def _build(self):
        root = ttk.Frame(self, padding=12)
        root.pack(fill="both", expand=True)
        root.columnconfigure(0, weight=0, minsize=400)
        root.columnconfigure(1, weight=1)
        root.rowconfigure(0, weight=1)

        # 左侧控制面板
        left = ttk.Frame(root, style="Panel.TFrame", padding=16)
        left.grid(row=0, column=0, sticky="nsew", padx=(0, 12))
        left.columnconfigure(0, weight=1)

        ttk.Label(left, text="图像工坊", style="Title.TLabel").grid(row=0, column=0, sticky="w")
        ttk.Label(left, text="OpenAI 兼容接口 · /images/generations", style="Hint.TLabel")\
            .grid(row=1, column=0, sticky="w", pady=(0, 12))

        r = 2
        self._e_base = ttk.Entry(left)
        r = self._field(left, r, "接口地址 Base URL", self._e_base)
        keyrow = ttk.Frame(left, style="Panel.TFrame")
        keyrow.grid(row=r, column=0, sticky="ew", pady=(0, 8))
        keyrow.columnconfigure(0, weight=1)
        ttk.Label(keyrow, text="API Key", style="Panel.TLabel").grid(row=0, column=0, sticky="w")
        self.var_showkey = tk.BooleanVar(value=False)
        ttk.Checkbutton(keyrow, text="显示", variable=self.var_showkey,
                        command=self._toggle_key).grid(row=0, column=1, sticky="e")
        self._e_key = ttk.Entry(keyrow, show="•")
        self._e_key.grid(row=1, column=0, columnspan=2, sticky="ew", pady=(4, 0))
        r += 1

        mrow = ttk.Frame(left, style="Panel.TFrame")
        mrow.grid(row=r, column=0, sticky="ew", pady=(0, 8))
        mrow.columnconfigure(0, weight=1)
        ttk.Label(mrow, text="模型", style="Panel.TLabel").grid(row=0, column=0, sticky="w")
        self._btn_models = ttk.Button(mrow, text="刷新模型", command=self.fetch_models)
        self._btn_models.grid(row=0, column=1, sticky="e")
        self.var_model = tk.StringVar()
        self._cb_model = ttk.Combobox(mrow, textvariable=self.var_model, state="readonly")
        self._cb_model.grid(row=1, column=0, columnspan=2, sticky="ew", pady=(4, 0))
        r += 1

        ttk.Label(left, text="提示词 Prompt", style="Panel.TLabel").grid(row=r, column=0, sticky="w")
        r += 1
        self._txt_prompt = tk.Text(left, height=7, wrap="word", relief="solid", bd=1,
                                   font=("Microsoft YaHei UI", 10), bg="#ffffff", fg=self.ink,
                                   insertbackground=self.ink, padx=8, pady=6)
        self._txt_prompt.grid(row=r, column=0, sticky="ew", pady=(4, 8))
        r += 1

        opts = ttk.Frame(left, style="Panel.TFrame")
        opts.grid(row=r, column=0, sticky="ew", pady=(0, 8))
        opts.columnconfigure(1, weight=1)
        opts.columnconfigure(3, weight=1)
        ttk.Label(opts, text="尺寸", style="Panel.TLabel").grid(row=0, column=0, sticky="w", padx=(0, 6))
        self.var_size = tk.StringVar()
        ttk.Combobox(opts, textvariable=self.var_size, values=SIZES, width=12)\
            .grid(row=0, column=1, sticky="ew", padx=(0, 12))
        ttk.Label(opts, text="数量", style="Panel.TLabel").grid(row=0, column=2, sticky="w", padx=(0, 6))
        self.var_n = tk.IntVar(value=1)
        ttk.Spinbox(opts, from_=1, to=4, textvariable=self.var_n, width=6)\
            .grid(row=0, column=3, sticky="ew")
        r += 1

        self._btn_gen = ttk.Button(left, text="生成图片", style="Accent.TButton",
                                   command=self.generate)
        self._btn_gen.grid(row=r, column=0, sticky="ew", pady=(4, 6))
        r += 1

        self.var_status = tk.StringVar(value="就绪")
        ttk.Label(left, textvariable=self.var_status, style="Hint.TLabel", wraplength=360)\
            .grid(row=r, column=0, sticky="w", pady=(0, 8))
        r += 1

        logf = ttk.Frame(left, style="Panel.TFrame")
        logf.grid(row=r, column=0, sticky="nsew")
        left.rowconfigure(r, weight=1)
        logf.columnconfigure(0, weight=1)
        logf.rowconfigure(0, weight=1)
        self._txt_log = tk.Text(logf, height=8, wrap="word", relief="solid", bd=1,
                                font=("Consolas", 9), bg="#fbf9f4", fg="#4a443d",
                                state="disabled", padx=6, pady=4)
        self._txt_log.grid(row=0, column=0, sticky="nsew")
        sb = ttk.Scrollbar(logf, orient="vertical", command=self._txt_log.yview)
        sb.grid(row=0, column=1, sticky="ns")
        self._txt_log.configure(yscrollcommand=sb.set)

        # 右侧预览
        right = ttk.Frame(root, style="Panel.TFrame", padding=12)
        right.grid(row=0, column=1, sticky="nsew")
        right.columnconfigure(0, weight=1)
        right.rowconfigure(1, weight=1)

        self.var_meta = tk.StringVar(value="")
        bar = ttk.Frame(right, style="Panel.TFrame")
        bar.grid(row=0, column=0, sticky="ew", pady=(0, 8))
        bar.columnconfigure(3, weight=1)
        self._btn_prev = ttk.Button(bar, text="◀ 上一张", command=lambda: self.step(-1))
        self._btn_prev.grid(row=0, column=0)
        self.var_counter = tk.StringVar(value="0 / 0")
        ttk.Label(bar, textvariable=self.var_counter, style="Panel.TLabel", width=9,
                  anchor="center").grid(row=0, column=1, padx=6)
        self._btn_next = ttk.Button(bar, text="下一张 ▶", command=lambda: self.step(1))
        self._btn_next.grid(row=0, column=2)
        ttk.Label(bar, textvariable=self.var_meta, style="Hint.TLabel")\
            .grid(row=0, column=3, sticky="e", padx=(12, 12))
        ttk.Button(bar, text="另存为…", command=self.save_as).grid(row=0, column=4)
        ttk.Button(bar, text="打开输出目录", command=self.open_out)\
            .grid(row=0, column=5, padx=(6, 0))

        self._preview = tk.Canvas(right, bg="#ebe6dc", highlightthickness=0)
        self._preview.grid(row=1, column=0, sticky="nsew")
        self._preview.bind("<Configure>", lambda e: self._render())

        # 初始化模型下拉
        self._cb_model["values"] = self.cfg.get("models") or DEFAULT_MODELS

    def _field(self, parent, row, label, entry):
        ttk.Label(parent, text=label, style="Panel.TLabel").grid(row=row, column=0, sticky="w")
        row += 1
        entry.grid(row=row, column=0, sticky="ew", pady=(4, 8))
        return row + 1

    def _toggle_key(self):
        self._e_key.configure(show="" if self.var_showkey.get() else "•")

    def _apply_cfg(self):
        self.var_base = tk.StringVar(value=self.cfg["base_url"])
        self._e_base.configure(textvariable=self.var_base)
        self.var_key = tk.StringVar(value=self.cfg["api_key"])
        self._e_key.configure(textvariable=self.var_key)
        self.var_model.set(self.cfg.get("model") or DEFAULT_MODELS[0])
        self.var_size.set(self.cfg.get("size") or SIZES[0])
        try:
            self.var_n.set(int(self.cfg.get("n") or 1))
        except Exception:
            self.var_n.set(1)

    # ---------- 日志 / 状态 ----------
    def log(self, msg: str):
        ts = datetime.now().strftime("%H:%M:%S")
        self._txt_log.configure(state="normal")
        self._txt_log.insert("end", f"[{ts}] {msg}\n")
        self._txt_log.see("end")
        self._txt_log.configure(state="disabled")

    # ---------- 配置读写 ----------
    def _current_cfg(self) -> dict:
        try:
            n = int(self.var_n.get())
        except Exception:
            n = 1
        return {
            "base_url": self.var_base.get().strip().rstrip("/") or DEFAULT_BASE_URL,
            "api_key": self.var_key.get().strip(),
            "model": self.var_model.get().strip(),
            "models": list(self._cb_model["values"] or DEFAULT_MODELS),
            "size": self.var_size.get().strip() or SIZES[0],
            "n": max(1, min(4, n)),
        }

    # ---------- 模型列表 ----------
    def fetch_models(self, silent: bool = False):
        if self.busy:
            return
        cfg = self._current_cfg()
        if not cfg["api_key"]:
            if not silent:
                messagebox.showwarning("提示", "请先填写 API Key")
            return
        self._set_busy(True, "正在拉取模型列表…")

        def work():
            try:
                j = http_json(cfg["base_url"] + "/models", cfg["api_key"], timeout=30)
                items = j.get("data") or []
                ids = [str(m.get("id")) for m in items if isinstance(m, dict) and m.get("id")]
                if not ids:
                    raise RuntimeError("接口未返回任何模型")
                self.q.put(("models", ids))
            except Exception as e:
                self.q.put(("error", f"拉取模型失败: {e}"))
            finally:
                self.q.put(("idle", None))

        threading.Thread(target=work, daemon=True).start()

    # ---------- 生成 ----------
    def generate(self):
        if self.busy:
            return
        cfg = self._current_cfg()
        prompt = self._txt_prompt.get("1.0", "end").strip()
        if not cfg["api_key"]:
            messagebox.showwarning("提示", "请先填写 API Key")
            return
        if not cfg["model"]:
            messagebox.showwarning("提示", "请选择模型")
            return
        if not prompt:
            messagebox.showwarning("提示", "请填写提示词")
            return
        save_cfg(cfg)
        self._set_busy(True, f"正在生成（{cfg['model']} · {cfg['size']} × {cfg['n']}）…")
        self.log(f"POST {cfg['base_url']}/images/generations  model={cfg['model']} size={cfg['size']} n={cfg['n']}")

        def work():
            t0 = time.time()
            try:
                payload = {"model": cfg["model"], "prompt": prompt,
                           "n": cfg["n"], "size": cfg["size"]}
                j = http_json(cfg["base_url"] + "/images/generations", cfg["api_key"],
                              payload, timeout=300)
                data = j.get("data") or []
                if not data:
                    msg = j.get("message") or j.get("error") or j
                    raise RuntimeError(f"接口未返回图片: {msg}")
                OUT_DIR.mkdir(parents=True, exist_ok=True)
                stamp = datetime.now().strftime("%Y%m%d_%H%M%S")
                safe_model = "".join(c if c.isalnum() or c in "-_." else "_" for c in cfg["model"])
                results = []
                for i, item in enumerate(data):
                    raw = None
                    if item.get("b64_json"):
                        raw = base64.b64decode(item["b64_json"])
                    elif item.get("url"):
                        raw = fetch_bytes(item["url"])
                    if not raw:
                        continue
                    img = Image.open(io.BytesIO(raw))
                    img.load()
                    path = OUT_DIR / f"{stamp}_{safe_model}_{i + 1}.png"
                    img.save(path, "PNG")
                    results.append({"img": img.convert("RGB"), "path": path})
                if not results:
                    raise RuntimeError("响应里没有可解析的图片数据")
                self.q.put(("done", {"items": results, "elapsed": time.time() - t0,
                                     "model": cfg["model"], "size": cfg["size"]}))
            except Exception as e:
                self.q.put(("error", f"生成失败: {e}"))
            finally:
                self.q.put(("idle", None))

        threading.Thread(target=work, daemon=True).start()

    # ---------- 队列轮询 ----------
    def _poll(self):
        try:
            while True:
                kind, payload = self.q.get_nowait()
                if kind == "log":
                    self.log(payload)
                elif kind == "models":
                    self._on_models(payload)
                elif kind == "done":
                    self._on_done(payload)
                elif kind == "error":
                    self.var_status.set(payload.splitlines()[0])
                    self.log("✗ " + payload)
                    messagebox.showerror("出错了", payload)
                elif kind == "idle":
                    self._set_busy(False)
        except queue.Empty:
            pass
        self.after(80, self._poll)

    def _on_models(self, ids: list[str]):
        cur = self.var_model.get()
        self._cb_model["values"] = ids
        if cur in ids:
            self.var_model.set(cur)
        else:
            self.var_model.set(ids[0])
        self.log(f"模型列表已更新：{', '.join(ids)}")
        save_cfg(self._current_cfg())

    def _on_done(self, res: dict):
        self.images = res["items"]
        self.idx = 0
        self._render()
        for it in self.images:
            self.log(f"✓ 已保存 {it['path']}")
        self.log(f"完成，用时 {res['elapsed']:.1f}s，共 {len(self.images)} 张")
        self.var_status.set(f"完成：{len(self.images)} 张，用时 {res['elapsed']:.1f}s")

    def _set_busy(self, busy: bool, status: str | None = None):
        self.busy = busy
        state = "disabled" if busy else "normal"
        for b in (self._btn_gen, self._btn_models, self._btn_prev, self._btn_next):
            try:
                b.configure(state=state)
            except tk.TclError:
                pass
        if status:
            self.var_status.set(status)
        elif not busy and self.var_status.get().startswith("正在"):
            self.var_status.set("就绪")

    # ---------- 预览 ----------
    def step(self, delta: int):
        if not self.images:
            return
        self.idx = (self.idx + delta) % len(self.images)
        self._render()

    def _render(self):
        cw = max(200, self._preview.winfo_width() - 8)
        ch = max(200, self._preview.winfo_height() - 8)
        self._preview.delete("all")
        if not self.images:
            self.var_counter.set("0 / 0")
            self.var_meta.set("")
            self._preview.create_text(cw // 2 + 4, ch // 2 + 4, text="生成的图片会显示在这里",
                                      fill="#9a9288", font=("Microsoft YaHei UI", 12))
            return
        item = self.images[self.idx]
        img = item["img"].copy()
        img.thumbnail((min(PREVIEW_W, cw), min(PREVIEW_H, ch)), Image.LANCZOS)
        self.photo = ImageTk.PhotoImage(img)
        self._preview.create_image(cw // 2 + 4, ch // 2 + 4, image=self.photo, anchor="center")
        self.var_counter.set(f"{self.idx + 1} / {len(self.images)}")
        try:
            w, h = item["img"].size
            self.var_meta.set(f"{w}×{h}  ·  {item['path'].name}")
        except Exception:
            self.var_meta.set(item["path"].name)

    # ---------- 导出 ----------
    def save_as(self):
        if not self.images:
            messagebox.showinfo("提示", "还没有可保存的图片")
            return
        cur = self.images[self.idx]
        path = filedialog.asksaveasfilename(
            title="另存为", defaultextension=".png",
            initialfile=cur["path"].name,
            filetypes=[("PNG 图片", "*.png"), ("JPEG 图片", "*.jpg;*.jpeg"), ("所有文件", "*.*")])
        if not path:
            return
        try:
            img = cur["img"]
            p = Path(path)
            if p.suffix.lower() in (".jpg", ".jpeg"):
                img.save(p, "JPEG", quality=95)
            else:
                img.save(p, "PNG")
            self.log(f"已另存为 {p}")
        except Exception as e:
            messagebox.showerror("保存失败", str(e))

    def open_out(self):
        OUT_DIR.mkdir(parents=True, exist_ok=True)
        try:
            import os
            os.startfile(str(OUT_DIR))  # type: ignore[attr-defined]
        except Exception:
            messagebox.showinfo("输出目录", str(OUT_DIR))


if __name__ == "__main__":
    ImageStudio().mainloop()
