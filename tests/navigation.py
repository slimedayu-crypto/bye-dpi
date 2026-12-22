"""Exercise the installed, optimized APK via Android accessibility nodes."""
from pathlib import Path
import os
import re
import struct
import subprocess
import time
import xml.etree.ElementTree as ET


def adb(*args):
    return subprocess.check_output(["adb", *args], timeout=40)


def screen(name):
    png = adb("exec-out", "screencap", "-p")
    Path("build/device", name + ".png").write_bytes(png)
    if not png.startswith(b"\x89PNG") or len(png) < 20_000:
        raise AssertionError("Empty emulator screenshot")


def find(name, selected=False, resource=None):
    for attempt in range(4):
        time.sleep(0.5)
        xml = adb("exec-out", "uiautomator", "dump", "/dev/tty").decode("utf-8")
        if "<?xml" not in xml or "</hierarchy>" not in xml:
            continue
        root = ET.fromstring(xml[xml.index("<?xml"):xml.index("</hierarchy>")+12])
        for node in root.iter("node"):
            match = node.get("resource-id") == resource if resource else node.get("content-desc") == name
            if match and (not selected or node.get("selected") == "true"):
                print("Found", name, node.get("bounds"), "selected", node.get("selected"), flush=True)
                return node
    raise AssertionError("Missing or unselected control: " + name)


def tap(name, resource=None):
    node = find(name, resource=resource)
    x, y, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
    adb("shell", "input", "tap", str((x+x2)//2), str((y+y2)//2))


package = os.environ["LUMA_PACKAGE"]
update = os.environ["LUMA_UPDATE"]


def version():
    dump = adb("shell", "dumpsys", "package", package).decode()
    return int(re.search(r'versionCode=(\d+)', dump)[1])


# Select non-default settings before the update and verify them after a fresh process start.
find("Главная", selected=True)
tap("SOCKS5")
find("SOCKS5", selected=True)
tap("Темы")
tap("Полюс")
find("Главная", selected=True)
before = version()
assert b"Success" in adb("install", "-r", update)
after = version()
assert after == before + 1, (before, after)
adb("shell", "am", "start", "-W", "-n", package + "/dev.luma.MainActivity")
find("SOCKS5", selected=True)
adb("shell", "pm", "grant", package, "android.permission.POST_NOTIFICATIONS")
adb("shell", "appops", "set", package, "ACTIVATE_VPN", "allow")


def landscape():
    # Pixel 4 emulator, Android 13, uncompressed screen in RGBA8888.
    time.sleep(1.55)
    raw = adb("exec-out", "screencap")
    width, height, fmt = struct.unpack_from("<III", raw)
    header = len(raw) - width*height*4
    assert fmt in (1, 2) and header in (12, 16), (fmt, header)
    return [raw[k:k+3] for k in range(header+4*width*int(height*.15),
                                     header+4*width*int(height*.30), 4*41)]


def verify_scene(label, prompt):
    off = landscape()
    tap("Подключить")
    if prompt:
        tap("Продолжить", resource="android:id/button1")
    find("Отключить")
    on = landscape()
    screen(label+"-on")
    tap("Отключить")
    find("Подключить")
    rest = landscape()
    screen(label+"-off")

    def delta(a, b):
        return sum(sum(abs(x-y) for x, y in zip(p, q)) for p, q in zip(a, b))/(3*len(a))

    changed, restored = delta(off, on), delta(off, rest)
    print(label, "landscape ON and restored differences", changed, restored, flush=True)
    assert changed > 8 and restored < changed*.6


verify_scene("polar-socks", True)
tap("Темы")
find("Полюс", selected=True)
tap("Отключено")
find("Отключено", selected=True)
tap("При подключении")
find("При подключении", selected=True)
tap("Перевал")
tap("VPN")
find("VPN", selected=True)
print("Updated in place", package, before, after, "preserved theme and SOCKS5", flush=True)
time.sleep(1)
screen("preview")
verify_scene("sunrise-vpn", True)
tap("Темы")
find("Назад")
adb("shell", "input", "keyevent", "KEYCODE_BACK")
find("Главная", selected=True)
tap("Настройки")
find("Настройки", selected=True)
tap("Главная")
find("Главная", selected=True)
tap("Темы")
find("Полюс")
screen("themes")
tap("Полюс")
find("Главная", selected=True)
screen("polar")
assert Path("build/device/preview.png").read_bytes() != Path("build/device/polar.png").read_bytes()


def count_idle_frames(name):
    time.sleep(2)  # Wait for transitions and asynchronous loading.
    adb("shell", "dumpsys", "gfxinfo", package, "reset")
    time.sleep(2)
    raw = adb("shell", "dumpsys", "gfxinfo", package, "framestats").decode("utf-8")
    Path("build/device", name + ".txt").write_text(raw)
    count = int(re.search(r'Total frames rendered:\s*(\d+)', raw).group(1))
    print("Scene frames", name, count, flush=True)
    return count


tap("Темы")
tap("Новые")
tap("Каппадокия")
find("Главная", selected=True)
moving = count_idle_frames("balloons")
screen("balloons")
tap("Темы")
tap("Анимация, включено")
find("Анимация, выключено")
tap("Новые")
tap("Каппадокия")
find("Главная", selected=True)
still = count_idle_frames("paused")
assert moving > 2 and still <= 2, (moving, still)
verify_scene("balloons-static", False)
