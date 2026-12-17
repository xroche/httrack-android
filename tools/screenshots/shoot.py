#!/usr/bin/env python3
"""Walk the HTTrack Android wizard on a running emulator/device and screenshot
every step. Navigation is by resource-id / visible text (resolution-independent),
so it survives a different screen size or a relabeled build.

Usage: ANDROID_HOME must be set (or adb on PATH). Emulator/device already booted
and the debug APK installed. Output PNGs land in $SHOTS_DIR/NN_label.png.
"""
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PKG = "com.httrack.android"
ACT = f"{PKG}/.HTTrackActivity"
ADB = os.path.join(os.environ.get("ANDROID_HOME", ""), "platform-tools", "adb")
if not os.path.exists(ADB):
    ADB = "adb"  # fall back to PATH
SHOTS = os.environ.get("SHOTS_DIR") or os.path.join(os.getcwd(), "shots")

_counter = 0


def adb(*args, capture=True, check=True):
    r = subprocess.run([ADB, *args], capture_output=capture, check=False)
    if check and r.returncode != 0:
        sys.stderr.write(
            f"adb {' '.join(args)} -> {r.returncode}\n{r.stderr.decode(errors='replace')}\n"
        )
    return r.stdout if capture else None


def shell(cmd):
    return adb("shell", cmd).decode(errors="replace")


def settle(sec=1.2):
    time.sleep(sec)


def dump_nodes():
    """Return list of (node dict) from the current view hierarchy. Retries the
    occasional 'could not get idle state' failure uiautomator throws."""
    for _ in range(6):
        adb("shell", "uiautomator", "dump", "/sdcard/_d.xml", check=False)
        xml = adb("shell", "cat", "/sdcard/_d.xml")
        try:
            root = ET.fromstring(xml.decode(errors="replace"))
        except ET.ParseError:
            settle(0.8)
            continue
        nodes = []
        for n in root.iter("node"):
            b = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds", ""))
            if not b:
                continue
            x1, y1, x2, y2 = map(int, b.groups())
            nodes.append(
                {
                    "id": n.get("resource-id", ""),
                    "text": n.get("text", ""),
                    "desc": n.get("content-desc", ""),
                    "cls": n.get("class", ""),
                    "center": ((x1 + x2) // 2, (y1 + y2) // 2),
                }
            )
        if nodes:
            return nodes
        settle(0.8)
    raise RuntimeError("uiautomator dump failed repeatedly")


def find(pred):
    for n in dump_nodes():
        if pred(n):
            return n
    return None


def id_is(suffix):
    return lambda n: n["id"].endswith(":id/" + suffix)


def text_is(t):
    return lambda n: n["text"] == t


def tap(node, what=""):
    if not node:
        raise RuntimeError(f"tap target not found: {what}")
    x, y = node["center"]
    adb("shell", "input", "tap", str(x), str(y))
    settle()


def tap_pred(pred, what):
    tap(find(pred), what)


_viewport = None


def viewport():
    """Current display size in pixels. Rotation changes it and `wm size` does not,
    so the scrolls read it from the display rather than assuming a phone."""
    global _viewport
    if _viewport is None:
        m = re.search(r"cur=(\d+)x(\d+)", shell("dumpsys window displays"))
        if not m:
            sys.exit("no cur=WxH in dumpsys window displays")
        _viewport = (int(m.group(1)), int(m.group(2)))
    return _viewport


def scroll_down(x=None):
    """Reveal what is below the fold. Pass x to scroll one pane of a split layout."""
    w, h = viewport()
    x = w // 2 if x is None else x
    adb(
        "shell",
        "input",
        "swipe",
        str(x),
        str(int(h * 0.75)),
        str(x),
        str(int(h * 0.25)),
    )


def scroll_up(x=None):
    w, h = viewport()
    x = w // 2 if x is None else x
    adb(
        "shell",
        "input",
        "swipe",
        str(x),
        str(int(h * 0.25)),
        str(x),
        str(int(h * 0.75)),
    )


def ime_shown():
    out = shell("dumpsys input_method | grep mInputShown")
    return "mInputShown=true" in out


def hide_keyboard():
    """The IME covers the wizard's Next button; a single blind BACK isn't reliable,
    so poll until it's actually down (BACK closes the IME before it navigates)."""
    for _ in range(4):
        if not ime_shown():
            return
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        settle(0.6)


def clear_field():
    """Field may carry a default/remembered value; wipe it so typing replaces
    rather than appends. MOVE_END only reaches the end of the current line, so a
    multi-line field keeps a tail the backspaces never see: delete forwards too."""
    adb("shell", "input", "keyevent", "KEYCODE_MOVE_END")
    adb("shell", "input", "keyevent", *(["67"] * 120))  # 67 = KEYCODE_DEL
    adb("shell", "input", "keyevent", *(["112"] * 120))  # 112 = KEYCODE_FORWARD_DEL


def type_into(id_suffix, value):
    tap_pred(id_is(id_suffix), f"field {id_suffix}")
    clear_field()
    # `input text` splits on spaces and chokes on shell metachars -> encode them.
    enc = value.replace("%", "%%").replace(" ", "%s")
    enc = re.sub(r"([&<>|;()*\\\"'`$])", r"\\\1", enc)
    adb("shell", "input", "text", enc)
    settle(0.5)
    hide_keyboard()
    # IME autocorrect may append a trailing space; compare trimmed.
    if not find(
        lambda n: n["id"].endswith(":id/" + id_suffix) and n["text"].strip() == value
    ):
        raise RuntimeError(f"text did not land in {id_suffix}: expected {value!r}")


def back():
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    settle()


def shot(label, stem=None):
    """Save the screen as NN_label.png in walk order, or as stem.png outside the count."""
    global _counter
    os.makedirs(SHOTS, exist_ok=True)
    path = os.path.join(SHOTS, (stem or f"{_counter:02d}_{label}") + ".png")
    png = adb("exec-out", "screencap", "-p")
    with open(path, "wb") as f:
        f.write(png)
    if not png.startswith(b"\x89PNG"):
        sys.exit(f"screencap returned no PNG for {path}")
    print(f"  shot {os.path.basename(path)} ({len(png)} bytes)")
    if stem is None:
        _counter += 1


def present(pred):
    return find(pred) is not None
