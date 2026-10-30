"""TailRemote hub — runs on your Windows PC and lets your phone control
the PC and your Android/Fire TV sticks over Tailscale.

    python server.py            # uses config.json (created on first run)
"""
import io
import json
import os
import secrets
import shutil
import socket
import string
import subprocess
import sys
import tempfile
import time
import urllib.request
from pathlib import Path

import uvicorn
from fastapi import (Depends, FastAPI, File, Form, HTTPException, Request,
                     UploadFile, WebSocket, WebSocketDisconnect)
from fastapi.responses import FileResponse, JSONResponse, Response
from fastapi.staticfiles import StaticFiles

import wininput as wi
from adbctl import Adb, AdbError

BASE = Path(__file__).resolve().parent
WEB = BASE.parent / "web"
CONFIG_PATH = BASE / "config.json"
IS_WIN = sys.platform == "win32"
_NO_WINDOW = 0x08000000 if IS_WIN else 0

DEFAULT_SHORTCUTS = [
    {"name": "IP addresses", "cmd": "Get-NetIPAddress -AddressFamily IPv4 | Select IPAddress,InterfaceAlias | Format-Table -Auto"},
    {"name": "Top processes (CPU)", "cmd": "Get-Process | Sort CPU -Desc | Select -First 15 Name,Id,CPU,WS | Format-Table -Auto"},
    {"name": "Disk space", "cmd": "Get-PSDrive -PSProvider FileSystem | Format-Table -Auto"},
    {"name": "Tailscale status", "cmd": "tailscale status"},
    {"name": "Open Jellyfin", "cmd": "Start-Process 'http://localhost:8096'"},
]


def load_config():
    cfg = {}
    if CONFIG_PATH.exists():
        cfg = json.loads(CONFIG_PATH.read_text(encoding="utf-8"))
    changed = False
    if not cfg.get("token"):
        cfg["token"] = secrets.token_urlsafe(12)
        changed = True
    for k, v in {"host": "127.0.0.1", "port": 8765, "adb_path": "",
                 "shortcuts": DEFAULT_SHORTCUTS, "upload_dir": ""}.items():
        if k not in cfg:
            cfg[k] = v
            changed = True
    if changed:
        CONFIG_PATH.write_text(json.dumps(cfg, indent=2), encoding="utf-8")
    return cfg


CFG = load_config()
adb = Adb(CFG.get("adb_path", ""))
app = FastAPI(title="TailRemote", docs_url=None, redoc_url=None)


# ---- auth -------------------------------------------------------------------
def _token_ok(tok):
    return bool(tok) and secrets.compare_digest(str(tok), CFG["token"])


def auth(request: Request):
    tok = request.headers.get("x-token") or request.query_params.get("token")
    if not _token_ok(tok):
        raise HTTPException(401, "bad token")


@app.exception_handler(AdbError)
async def _adb_err(_, exc):
    return JSONResponse({"error": str(exc)}, status_code=400)


@app.exception_handler(ValueError)
async def _val_err(_, exc):
    return JSONResponse({"error": str(exc)}, status_code=400)


# ---- general ----------------------------------------------------------------
@app.get("/api/ping", dependencies=[Depends(auth)])
def ping():
    w, h = wi.screen_size()
    return {"ok": True, "host": socket.gethostname(), "os": sys.platform,
            "screen": [w, h], "shortcuts": CFG.get("shortcuts", [])}


def _tailscale_exe():
    for c in [shutil.which("tailscale"), r"C:\Program Files\Tailscale\tailscale.exe"]:
        if c and os.path.exists(c):
            return c
    return None


@app.get("/api/tailnet", dependencies=[Depends(auth)])
def tailnet():
    exe = _tailscale_exe()
    if not exe:
        return {"devices": [], "error": "tailscale CLI not found on the hub"}
    p = subprocess.run([exe, "status", "--json"], capture_output=True, timeout=10,
                       creationflags=_NO_WINDOW)
    data = json.loads(p.stdout.decode("utf-8", "replace") or "{}")
    out = []

    def add(node, is_self=False):
        ips = node.get("TailscaleIPs") or []
        out.append({
            "name": node.get("HostName", "?"),
            "dns": (node.get("DNSName") or "").rstrip("."),
            "ip": next((i for i in ips if "." in i), ips[0] if ips else ""),
            "os": node.get("OS", ""),
            "online": bool(node.get("Online", is_self)),
            "self": is_self,
        })

    if data.get("Self"):
        add(data["Self"], True)
    for node in (data.get("Peer") or {}).values():
        add(node)
    out.sort(key=lambda d: (not d["self"], not d["online"], d["name"].lower()))
    return {"devices": out}


# ---- PC: live input over websocket -----------------------------------------
@app.websocket("/ws/input")
async def ws_input(ws: WebSocket):
    if not _token_ok(ws.query_params.get("token")):
        await ws.close(code=4401)
        return
    await ws.accept()
    try:
        while True:
            m = json.loads(await ws.receive_text())
            t = m.get("t")
            try:
                if t == "move":
                    wi.move(m.get("dx", 0), m.get("dy", 0))
                elif t == "abs":
                    wi.move_abs(m["x"], m["y"])
                    if m.get("click"):
                        wi.button(m.get("b", "left"), m.get("click"))
                elif t == "btn":
                    wi.button(m.get("b", "left"), m.get("a", "click"))
                elif t == "scroll":
                    wi.scroll(m.get("dy", 0), m.get("dx", 0))
                elif t == "text":
                    wi.type_text(m.get("s", ""))
                elif t == "key":
                    wi.key(m["k"])
                elif t == "combo":
                    wi.combo(m["keys"])
                elif t == "ping":
                    await ws.send_text('{"t":"pong"}')
            except Exception as e:  # keep the socket alive on bad input
                await ws.send_text(json.dumps({"t": "err", "msg": str(e)}))
    except WebSocketDisconnect:
        pass


@app.post("/api/pc/input", dependencies=[Depends(auth)])
async def pc_input(body: dict):
    """HTTP fallback for the same messages the websocket accepts."""
    t = body.get("t")
    if t == "key":
        wi.key(body["k"])
    elif t == "combo":
        wi.combo(body["keys"])
    elif t == "text":
        wi.type_text(body.get("s", ""))
    elif t == "btn":
        wi.button(body.get("b", "left"), body.get("a", "click"))
    else:
        raise ValueError("unsupported")
    return {"ok": True}


@app.post("/api/pc/power", dependencies=[Depends(auth)])
def pc_power(body: dict):
    return {"ok": True, "msg": wi.power(body.get("action", ""))}


_last_shot = {"t": 0.0, "key": None, "data": b""}


@app.get("/api/pc/screen", dependencies=[Depends(auth)])
def pc_screen(w: int = 1280, q: int = 60):
    key = (w, q)
    now = time.time()
    if _last_shot["key"] == key and now - _last_shot["t"] < 0.25:
        data = _last_shot["data"]
    else:
        try:
            from PIL import ImageGrab
            img = ImageGrab.grab()
        except Exception as e:
            raise HTTPException(500, f"screenshot failed: {e}")
        data = _jpeg(img, w, q)
        _last_shot.update(t=now, key=key, data=data)
    return Response(data, media_type="image/jpeg", headers={"Cache-Control": "no-store"})


def _jpeg(img, w, q):
    img = img.convert("RGB")
    if w and img.width > w:
        img = img.resize((w, int(img.height * w / img.width)))
    buf = io.BytesIO()
    img.save(buf, "JPEG", quality=max(20, min(90, q)))
    return buf.getvalue()


@app.post("/api/pc/run", dependencies=[Depends(auth)])
def pc_run(body: dict):
    cmd = body.get("cmd", "")
    shell = body.get("shell", "powershell")
    if not cmd.strip():
        raise ValueError("empty command")
    if IS_WIN:
        args = (["powershell", "-NoProfile", "-ExecutionPolicy", "Bypass", "-Command", cmd]
                if shell == "powershell" else ["cmd", "/c", cmd])
    else:
        args = ["sh", "-c", cmd]
    t0 = time.time()
    try:
        p = subprocess.run(args, capture_output=True, timeout=int(body.get("timeout", 60)),
                           creationflags=_NO_WINDOW)
        out = (p.stdout + (b"\n" + p.stderr if p.stderr else b"")).decode("utf-8", "replace")
        code = p.returncode
    except subprocess.TimeoutExpired:
        out, code = "(timed out)", -1
    return {"code": code, "out": out[-60000:], "secs": round(time.time() - t0, 2)}


# ---- PC: files --------------------------------------------------------------
def _roots():
    if IS_WIN:
        return [f"{d}:\\" for d in string.ascii_uppercase if os.path.exists(f"{d}:\\")]
    return ["/"]


@app.get("/api/pc/files", dependencies=[Depends(auth)])
def pc_files(path: str = ""):
    if not path:
        home = str(Path.home())
        return {"path": "", "parent": None,
                "items": [{"name": "🏠 Home", "path": home, "dir": True}] +
                         [{"name": r, "path": r, "dir": True} for r in _roots()]}
    p = Path(path)
    if not p.is_dir():
        raise HTTPException(404, "not a folder")
    items = []
    try:
        for e in os.scandir(p):
            try:
                is_dir = e.is_dir()
                st = e.stat()
                items.append({"name": e.name, "path": e.path, "dir": is_dir,
                              "size": 0 if is_dir else st.st_size, "mtime": int(st.st_mtime)})
            except OSError:
                continue
    except PermissionError:
        raise HTTPException(403, "permission denied")
    items.sort(key=lambda i: (not i["dir"], i["name"].lower()))
    parent = str(p.parent) if p.parent != p else ""
    return {"path": str(p), "parent": parent, "items": items}


@app.get("/api/pc/download", dependencies=[Depends(auth)])
def pc_download(path: str):
    p = Path(path)
    if not p.is_file():
        raise HTTPException(404, "not found")
    return FileResponse(p, filename=p.name)


@app.post("/api/pc/upload", dependencies=[Depends(auth)])
async def pc_upload(dest: str = Form(""), file: UploadFile = File(...)):
    folder = Path(dest or CFG.get("upload_dir") or (Path.home() / "Downloads"))
    folder.mkdir(parents=True, exist_ok=True)
    target = folder / Path(file.filename or "upload.bin").name
    with open(target, "wb") as f:
        while chunk := await file.read(1 << 20):
            f.write(chunk)
    return {"ok": True, "saved": str(target)}


# ---- TV sticks via adb ------------------------------------------------------
@app.get("/api/adb/devices", dependencies=[Depends(auth)])
def adb_devices():
    return {"devices": adb.devices()}


@app.post("/api/adb/connect", dependencies=[Depends(auth)])
def adb_connect(body: dict):
    addr = adb.connect(body["addr"])
    return {"ok": True, "serial": addr, **adb.info(addr)}


@app.post("/api/adb/key", dependencies=[Depends(auth)])
def adb_key(body: dict):
    adb.key(body["addr"], body["key"], bool(body.get("long")))
    return {"ok": True}


@app.post("/api/adb/text", dependencies=[Depends(auth)])
def adb_text(body: dict):
    adb.text(body["addr"], body.get("text", ""))
    return {"ok": True}


@app.get("/api/adb/apps", dependencies=[Depends(auth)])
def adb_apps(addr: str):
    return {"apps": adb.apps(addr)}


@app.post("/api/adb/app", dependencies=[Depends(auth)])
def adb_app(body: dict):
    action, addr, pkg = body.get("action"), body["addr"], body["pkg"]
    if action == "launch":
        adb.launch(addr, pkg)
    elif action == "stop":
        adb.stop_app(addr, pkg)
    elif action == "uninstall":
        code, out = adb.uninstall(addr, pkg)
        return {"ok": code == 0, "out": out}
    else:
        raise ValueError("unknown action")
    return {"ok": True}


@app.post("/api/adb/shell", dependencies=[Depends(auth)])
def adb_shell(body: dict):
    code, out = adb.shell(body["addr"], body["cmd"], timeout=60)
    return {"code": code, "out": out[-60000:]}


def _install(addr, path):
    code, out = adb.install(addr, path)
    return {"ok": code == 0 and "Success" in out, "out": out[-4000:]}


@app.post("/api/adb/install", dependencies=[Depends(auth)])
async def adb_install(addr: str = Form(...), file: UploadFile = File(...)):
    fd, tmp = tempfile.mkstemp(suffix=".apk")
    try:
        with os.fdopen(fd, "wb") as f:
            while chunk := await file.read(1 << 20):
                f.write(chunk)
        from starlette.concurrency import run_in_threadpool
        return await run_in_threadpool(_install, addr, tmp)
    finally:
        try:
            os.remove(tmp)
        except OSError:
            pass


@app.post("/api/adb/install_url", dependencies=[Depends(auth)])
def adb_install_url(body: dict):
    url = body.get("url", "")
    if not url.startswith(("http://", "https://")):
        raise ValueError("URL must start with http:// or https://")
    fd, tmp = tempfile.mkstemp(suffix=".apk")
    os.close(fd)
    try:
        req = urllib.request.Request(url, headers={"User-Agent": "TailRemote"})
        with urllib.request.urlopen(req, timeout=120) as r, open(tmp, "wb") as f:
            shutil.copyfileobj(r, f)
        return _install(body["addr"], tmp)
    finally:
        try:
            os.remove(tmp)
        except OSError:
            pass


@app.get("/api/adb/screen", dependencies=[Depends(auth)])
def adb_screen(addr: str, w: int = 960):
    png = adb.screencap(addr)
    from PIL import Image
    img = Image.open(io.BytesIO(png))
    return Response(_jpeg(img, w, 60), media_type="image/jpeg",
                    headers={"Cache-Control": "no-store"})


# ---- web app ----------------------------------------------------------------
app.mount("/", StaticFiles(directory=WEB, html=True), name="web")


if __name__ == "__main__":
    host = os.environ.get("TAILREMOTE_HOST", CFG["host"])
    port = int(os.environ.get("TAILREMOTE_PORT", CFG["port"]))
    print(f"TailRemote hub on http://{host}:{port}  token: {CFG['token']}")
    uvicorn.run(app, host=host, port=port, log_level="warning")
