"""Windows mouse / keyboard / power control via ctypes (no extra packages).

On non-Windows systems every function is a harmless no-op so the hub can be
developed and tested anywhere.
"""
import ctypes
import subprocess
import sys

IS_WIN = sys.platform == "win32"

if IS_WIN:
    from ctypes import wintypes

    user32 = ctypes.WinDLL("user32", use_last_error=True)
    # Make coordinates match real pixels on scaled (125%/150%) displays.
    try:
        ctypes.windll.shcore.SetProcessDpiAwareness(2)
    except Exception:
        try:
            user32.SetProcessDPIAware()
        except Exception:
            pass

    INPUT_MOUSE, INPUT_KEYBOARD = 0, 1
    KEYEVENTF_EXTENDEDKEY, KEYEVENTF_KEYUP, KEYEVENTF_UNICODE = 0x1, 0x2, 0x4
    MOUSEEVENTF_MOVE = 0x0001
    MOUSE_FLAGS = {
        "left": (0x0002, 0x0004),
        "right": (0x0008, 0x0010),
        "middle": (0x0020, 0x0040),
    }
    MOUSEEVENTF_WHEEL, MOUSEEVENTF_HWHEEL = 0x0800, 0x1000

    class MOUSEINPUT(ctypes.Structure):
        _fields_ = [("dx", wintypes.LONG), ("dy", wintypes.LONG),
                    ("mouseData", wintypes.DWORD), ("dwFlags", wintypes.DWORD),
                    ("time", wintypes.DWORD), ("dwExtraInfo", ctypes.c_size_t)]

    class KEYBDINPUT(ctypes.Structure):
        _fields_ = [("wVk", wintypes.WORD), ("wScan", wintypes.WORD),
                    ("dwFlags", wintypes.DWORD), ("time", wintypes.DWORD),
                    ("dwExtraInfo", ctypes.c_size_t)]

    class HARDWAREINPUT(ctypes.Structure):
        _fields_ = [("uMsg", wintypes.DWORD), ("wParamL", wintypes.WORD),
                    ("wParamH", wintypes.WORD)]

    class _UNION(ctypes.Union):
        _fields_ = [("mi", MOUSEINPUT), ("ki", KEYBDINPUT), ("hi", HARDWAREINPUT)]

    class INPUT(ctypes.Structure):
        _anonymous_ = ("u",)
        _fields_ = [("type", wintypes.DWORD), ("u", _UNION)]

    def _send(*inputs):
        arr = (INPUT * len(inputs))(*inputs)
        user32.SendInput(len(inputs), arr, ctypes.sizeof(INPUT))

    def _mouse(flags, dx=0, dy=0, data=0):
        i = INPUT(type=INPUT_MOUSE)
        i.mi = MOUSEINPUT(int(dx), int(dy), data & 0xFFFFFFFF, flags, 0, 0)
        return i

    def _key(vk=0, scan=0, flags=0):
        i = INPUT(type=INPUT_KEYBOARD)
        i.ki = KEYBDINPUT(vk, scan, flags, 0, 0)
        return i


# Virtual-key codes. Extended keys need KEYEVENTF_EXTENDEDKEY.
VK = {
    "enter": 0x0D, "backspace": 0x08, "tab": 0x09, "esc": 0x1B, "space": 0x20,
    "pgup": 0x21, "pgdn": 0x22, "end": 0x23, "home": 0x24,
    "left": 0x25, "up": 0x26, "right": 0x27, "down": 0x28,
    "printscreen": 0x2C, "insert": 0x2D, "delete": 0x2E,
    "win": 0x5B, "apps": 0x5D, "shift": 0x10, "ctrl": 0x11, "alt": 0x12,
    "capslock": 0x14,
    "vol_mute": 0xAD, "vol_down": 0xAE, "vol_up": 0xAF,
    "media_next": 0xB0, "media_prev": 0xB1, "media_stop": 0xB2, "media_play": 0xB3,
}
for _n in range(1, 13):
    VK[f"f{_n}"] = 0x6F + _n
for _c in "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789":
    VK[_c.lower()] = ord(_c)

EXTENDED = {"pgup", "pgdn", "end", "home", "left", "up", "right", "down",
            "insert", "delete", "win", "apps", "printscreen",
            "vol_mute", "vol_down", "vol_up",
            "media_next", "media_prev", "media_stop", "media_play"}


def move(dx, dy):
    if IS_WIN:
        _send(_mouse(MOUSEEVENTF_MOVE, dx, dy))


def move_abs(fx, fy):
    """Move to a fraction (0..1) of the primary screen."""
    if IS_WIN:
        w, h = user32.GetSystemMetrics(0), user32.GetSystemMetrics(1)
        user32.SetCursorPos(int(max(0, min(1, fx)) * (w - 1)),
                            int(max(0, min(1, fy)) * (h - 1)))


def button(name="left", action="click"):
    if not IS_WIN:
        return
    down, up = MOUSE_FLAGS.get(name, MOUSE_FLAGS["left"])
    if action == "down":
        _send(_mouse(down))
    elif action == "up":
        _send(_mouse(up))
    elif action == "dblclick":
        _send(_mouse(down), _mouse(up), _mouse(down), _mouse(up))
    else:
        _send(_mouse(down), _mouse(up))


def scroll(dy=0, dx=0):
    if not IS_WIN:
        return
    if dy:
        _send(_mouse(MOUSEEVENTF_WHEEL, data=int(dy)))
    if dx:
        _send(_mouse(MOUSEEVENTF_HWHEEL, data=int(dx)))


def _vk_events(name, up=False):
    vk = VK.get(name.lower())
    if vk is None:
        raise ValueError(f"unknown key: {name}")
    flags = KEYEVENTF_EXTENDEDKEY if name.lower() in EXTENDED else 0
    if up:
        flags |= KEYEVENTF_KEYUP
    return _key(vk=vk, flags=flags)


def key(name):
    if IS_WIN:
        _send(_vk_events(name), _vk_events(name, up=True))
    else:
        _vk_check(name)


def combo(names):
    """Press e.g. ["ctrl", "alt", "delete"] together (Ctrl+Alt+Del itself is blocked by Windows)."""
    if not IS_WIN:
        for n in names:
            _vk_check(n)
        return
    downs = [_vk_events(n) for n in names]
    ups = [_vk_events(n, up=True) for n in reversed(names)]
    _send(*downs, *ups)


def _vk_check(name):
    if name.lower() not in VK:
        raise ValueError(f"unknown key: {name}")


def type_text(text):
    if not IS_WIN:
        return
    events = []
    for ch in text:
        if ch == "\n":
            events += [_vk_events("enter"), _vk_events("enter", up=True)]
            continue
        units = ch.encode("utf-16-le")
        for i in range(0, len(units), 2):
            code = int.from_bytes(units[i:i + 2], "little")
            events.append(_key(scan=code, flags=KEYEVENTF_UNICODE))
            events.append(_key(scan=code, flags=KEYEVENTF_UNICODE | KEYEVENTF_KEYUP))
    if events:
        _send(*events)


def screen_size():
    if IS_WIN:
        return user32.GetSystemMetrics(0), user32.GetSystemMetrics(1)
    return 1920, 1080


# ---- power / system ---------------------------------------------------------
_NO_WINDOW = 0x08000000 if IS_WIN else 0


def _run(args):
    subprocess.Popen(args, creationflags=_NO_WINDOW)


def power(action):
    if action in {"vol_up", "vol_down", "vol_mute", "media_play",
                  "media_next", "media_prev", "media_stop"}:
        key(action)
        return f"sent {action}"
    if not IS_WIN:
        return f"(not Windows) would do: {action}"
    if action == "lock":
        user32.LockWorkStation()
    elif action == "monitor_off":
        user32.PostMessageW(0xFFFF, 0x0112, 0xF170, 2)
    elif action == "sleep":
        _run(["rundll32.exe", "powrprof.dll,SetSuspendState", "0,1,0"])
    elif action == "shutdown":
        _run(["shutdown", "/s", "/t", "15"])
    elif action == "restart":
        _run(["shutdown", "/r", "/t", "15"])
    elif action == "cancel_shutdown":
        _run(["shutdown", "/a"])
    else:
        raise ValueError(f"unknown action: {action}")
    return f"done: {action}"
