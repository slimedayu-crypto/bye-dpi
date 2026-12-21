"""Exercise the same gestures on the installed, optimized APK on the CI emulator."""
from pathlib import Path
import math
import re
import subprocess
import sys
import os
import time
import xml.etree.ElementTree as ET

name = sys.argv[1]
package = os.environ.get('LUMA_PACKAGE', 'dev.slimedayu.luma')
out = Path("build/device")


def adb(*args):
    return subprocess.check_output(["adb", "shell", *args], timeout=40).decode("utf-8")


def locate():
    for _ in range(4):
        xml = subprocess.check_output(['adb', 'exec-out', 'uiautomator', 'dump', '/dev/tty'], timeout=20).decode('utf-8')
        if "<?xml" in xml and "</hierarchy>" in xml:
            break
        time.sleep(.5)
    if "<?xml" not in xml:
        raise RuntimeError(f"Missing device layout: {xml[:100]}")
    root = ET.fromstring(xml[xml.index("<?xml"):xml.index("</hierarchy>")+12])
    centers = {}
    for node in root.iter("node"):
        key = node.get("content-desc")
        if key:
            a, b, c, d = map(int, re.findall(r"\d+", node.get("bounds")))
            centers[key] = ((a+c)//2, (b+d)//2)
    return centers


def tap(key):
    x, y = positions[key]
    return f'input tap {x} {y}; sleep 0.45'


def percentile(seq, q):
    return sorted(seq)[math.ceil(len(seq)*q)-1]


def measure(label, commands):
    adb("dumpsys", "gfxinfo", package, "reset")
    adb("; ".join(commands))
    time.sleep(.65)
    raw = adb("dumpsys", "gfxinfo", package, "framestats")
    (out / f'{name}-{label}.txt').write_text(raw)
    print(name, label, flush=True)
    for line in raw.splitlines():
        if re.match(r"(Total frames rendered:|Janky frames:|90th percentile:|50th percentile:|Number Slow UI thread:)", line):
            print(line)
    # Retain raw gfxinfo in the reports. Exclude anomalous flags and uncompleted frames.
    cpu, whole = [], []
    for section in raw.split('---PROFILEDATA---')[1::2]:
        lines = section.strip().splitlines()
        if not lines:
            continue
        columns = lines[0].split(',')
        for line in lines[1:]:
            samples = dict(zip(columns, line.split(',')))
            if samples.get("Flags") != "0":
                continue
            ui = (int(samples['SyncQueued']) - int(samples['HandleInputStart'])) / 1e6
            total = (int(samples["FrameCompleted"]) - int(samples["IntendedVsync"])) / 1e6
            if 0 < ui <= total < 10000:
                cpu.append(ui)
                whole.append(total)
    if cpu:
        print(f'{name} {label} valid={len(cpu)} UI p50={percentile(cpu,.5):.2f}ms '
              f'UI p90={percentile(cpu,.9):.2f}ms total p90={percentile(whole,.9):.2f}ms', flush=True)


time.sleep(2)
positions = locate()
cycle = [tap(tab) for tab in ("Подбор", "Настройки", "Главная")]
adb("; ".join(cycle))
time.sleep(1.5)
measure('tabs', cycle * 3)
assert 'Темы' in locate()
x = positions['Подбор'][0]
height = positions['Главная'][1]
up = f'input swipe {x} {int(height*.82)} {x} {int(height*.32)} 480; sleep .25'
down = f'input swipe {x} {int(height*.32)} {x} {int(height*.82)} 480; sleep .25'
measure('gallery', [tap("Темы"), up, up, up, down, down, down])
gallery = locate()
print(name, 'after scroll', list(gallery), flush=True)
# Beta 3 is only used for timing and is uninstalled directly from its gallery.
# Its header scrolls offscreen. In Beta 4 the header stays visible.
if name != 'beta3':
    assert 'Назад' in gallery, gallery
    adb('input', 'tap', *map(str, gallery['Назад']))
    time.sleep(1)
    returned = locate()
    assert 'Главная' in returned and 'Темы' in returned, returned
