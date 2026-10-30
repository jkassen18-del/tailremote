"""Thin wrapper around adb.exe for Fire TV / Android TV sticks reached over Tailscale."""
import os
import shutil
import subprocess
import sys
from pathlib import Path

_NO_WINDOW = 0x08000000 if sys.platform == "win32" else 0
BASE = Path(__file__).resolve().parent

KEYCODES = {
    "up": 19, "down": 20, "left": 21, "right": 22, "ok": 23,
    "back": 4, "home": 3, "menu": 82, "power": 26, "sleep": 223, "wakeup": 224,
    "vol_up": 24, "vol_down": 25, "mute": 164,
    "play_pause": 85, "stop": 86, "next": 87, "prev": 88, "rewind": 89, "ffwd": 90,
    "search": 84, "settings": 176, "del": 67, "enter": 66, "tab": 61,
}


class AdbError(Exception):
    pass


def adb_path(configured=""):
    for cand in [configured, str(BASE / "platform-tools" / "adb.exe"),
                 str(BASE / "platform-tools" / "adb"), shutil.which("adb") or ""]:
        if cand and os.path.exists(cand):
            return cand
    raise AdbError("adb not found. Run install.ps1 (it downloads Android platform-tools) "
                   "or set adb_path in config.json.")


def normalize(addr):
    addr = addr.strip()
    if not addr:
        raise AdbError("no device address")
    return addr if ":" in addr else f"{addr}:5555"


class Adb:
    def __init__(self, configured_path=""):
        self.configured = configured_path

    def run(self, args, timeout=20, binary=False):
        exe = adb_path(self.configured)
        try:
            p = subprocess.run([exe, *args], capture_output=True, timeout=timeout,
                               creationflags=_NO_WINDOW)
        except subprocess.TimeoutExpired:
            raise AdbError(f"adb timed out: {' '.join(args[:3])}")
        if binary:
            if p.returncode != 0:
                raise AdbError(p.stderr.decode(errors="replace").strip() or "adb failed")
            return p.stdout
        out = (p.stdout + p.stderr).decode(errors="replace").strip()
        return p.returncode, out

    def devices(self):
        _, out = self.run(["devices", "-l"], timeout=10)
        result = []
        for line in out.splitlines()[1:]:
            parts = line.split()
            if len(parts) >= 2:
                info = dict(p.split(":", 1) for p in parts[2:] if ":" in p)
                result.append({"serial": parts[0], "state": parts[1],
                               "model": info.get("model", "")})
        return result

    def state(self, addr):
        for d in self.devices():
            if d["serial"] == addr:
                return d["state"]
        return None

    def connect(self, addr):
        addr = normalize(addr)
        st = self.state(addr)
        if st == "device":
            return addr
        if st in ("offline", "unauthorized"):
            self.run(["disconnect", addr], timeout=8)
        _, out = self.run(["connect", addr], timeout=15)
        st = self.state(addr)
        if st == "device":
            return addr
        if st == "unauthorized":
            raise AdbError("TV is asking for permission — on the TV, tick 'Always allow' "
                           "and press OK on the USB debugging prompt, then try again.")
        raise AdbError(f"Could not connect to {addr}: {out or st}. Check ADB/Network "
                       "debugging is on in the TV's Developer options.")

    def shell(self, addr, cmd, timeout=20):
        addr = self.connect(addr)
        code, out = self.run(["-s", addr, "shell", cmd], timeout=timeout)
        return code, out

    def key(self, addr, name, long=False):
        code = KEYCODES.get(name)
        if code is None:
            if str(name).isdigit():
                code = int(name)
            else:
                raise AdbError(f"unknown key {name}")
        flag = "--longpress " if long else ""
        return self.shell(addr, f"input keyevent {flag}{code}")

    def text(self, addr, text):
        special = set("\\'\"()&<>;|*~$`!?#[]{}")
        out = []
        for ch in text:
            if ch == " ":
                out.append("%s")
            elif ch in special:
                out.append("\\" + ch)
            elif ord(ch) < 128:
                out.append(ch)
        if not out:
            raise AdbError("only plain English characters can be typed on the TV")
        return self.shell(addr, "input text " + "".join(out))

    def apps(self, addr):
        _, out = self.shell(addr, "pm list packages -3", timeout=20)
        pk = sorted(l.split(":", 1)[1].strip() for l in out.splitlines() if l.startswith("package:"))
        return pk

    def launch(self, addr, pkg):
        if not all(c.isalnum() or c in "._" for c in pkg):
            raise AdbError("bad package name")
        return self.shell(addr, f"monkey -p {pkg} 1")

    def stop_app(self, addr, pkg):
        if not all(c.isalnum() or c in "._" for c in pkg):
            raise AdbError("bad package name")
        return self.shell(addr, f"am force-stop {pkg}")

    def uninstall(self, addr, pkg):
        addr = self.connect(addr)
        return self.run(["-s", addr, "uninstall", pkg], timeout=60)

    def install(self, addr, apk_path):
        addr = self.connect(addr)
        return self.run(["-s", addr, "install", "-r", "-g", apk_path], timeout=600)

    def screencap(self, addr):
        addr = self.connect(addr)
        return self.run(["-s", addr, "exec-out", "screencap", "-p"], timeout=20, binary=True)

    def info(self, addr):
        _, model = self.shell(addr, "getprop ro.product.model")
        _, ver = self.shell(addr, "getprop ro.build.version.release")
        return {"model": model.strip(), "android": ver.strip()}
