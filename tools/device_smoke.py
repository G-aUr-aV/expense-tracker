"""UI smoke test. Only runs on the fresh, disposable GitHub Actions emulator."""
import os
import re
import subprocess
import time
from pathlib import Path
from xml.etree import ElementTree as ET

package = "dev.gaurav.cointrack"
apk = "app/build/outputs/apk/debug/app-debug.apk"
folder = Path("app/build/reports/grove/device")
folder.mkdir(parents=True, exist_ok=True)


def adb(*args):
    return subprocess.check_output(["adb", *args], timeout=60)


def shell(*args):
    return adb("shell", *args).decode().strip()


def nodes(label):
    deadline = time.monotonic() + 35
    labels = {}
    while time.monotonic() < deadline:
        dump = adb("exec-out", "uiautomator", "dump", "/dev/tty").decode()
        if "</hierarchy>" not in dump:
            continue
        root = ET.fromstring(dump[dump.index("<hierarchy"):dump.index("</hierarchy>") + 12])
        labels = {}
        for node in root.iter("node"):
            text = node.get("text") or node.get("content-desc")
            if text and node.get("package") == package:
                x, y, right, bottom = map(int, re.findall(r"\d+", node.get("bounds")))
                labels.setdefault(text, (str((x + right) // 2), str((y + bottom) // 2)))
        if label in labels:
            return labels
    raise AssertionError((label, list(labels)))


def tap(*names):
    positions = nodes(names[0])
    for name in names:
        shell("input", "tap", *positions[name])
        time.sleep(0.2)


def capture(name):
    (folder / (name + ".png")).write_bytes(adb("exec-out", "screencap", "-p"))


def start():
    shell("am", "start", "-W", "-n", package + "/.MainActivity")


def smoke():
    shell("wm", "size", "780x1688")
    shell("wm", "density", "320")
    shell("cmd", "uimode", "night", "no")
    upgrade = shell("getprop", "ro.build.version.sdk") == "36"
    adb("install", "previous/" + apk if upgrade else apk)
    start()
    nodes("Get started")
    capture("welcome")
    tap("Get started")
    tap("Add expense")
    tap("2", "4", "0")
    nodes("Save ₹240")
    capture("entry")
    tap("Save ₹240")
    nodes("−₹240")
    capture("saved")
    shell("am", "force-stop", package)
    if upgrade:
        adb("install", "-r", apk)
    start()
    nodes("−₹240")
    capture("reopened")
    tap("Repeat Dining out")
    tap("Save ₹240")
    repeated = nodes("₹480")
    shell("input", "tap", *repeated["Undo"])
    nodes("₹240")
    tap("Review")
    nodes("Entries")
    capture("review")
    tap("Budgets")
    nodes("Add a budget")
    capture("budgets")

    # Create a bank without leaving a partially entered purchase.
    tap("Add expense")
    tap("6", "8", "4")
    tap("Add")
    tap("HDFC Bank")
    tap("Add and use")
    nodes("HDFC Bank")
    tap("Merchant")
    tap("Amazon Now")
    nodes("Groceries")
    tap("Calculator")
    tap("÷", "2")
    nodes("Use ₹342")
    capture("calculator")
    tap("Use ₹342")
    tap("Save ₹342")
    tap("Today")
    nodes("−₹342")
    shell("am", "force-stop", package)
    start()
    saved = nodes("−₹342")
    for label in ("Amazon Now", "HDFC Bank · UPI", "−₹240"):
        if label not in saved:
            raise AssertionError((label, list(saved)))
    tap("Amazon Now")
    nodes("Edit entry")
    capture("bank-purchase")

    # The host is light. A cold launch into a saved dark scene exercises the change
    # from bootstrap colors to the stored palette while Android dispatches insets.
    shell("am", "force-stop", package)
    start()
    tap("Settings")
    tap("Appearance")
    tap("Christmas")
    tap("Dark")
    tap("Close")
    nodes("Christmas · Dark")
    shell("am", "force-stop", package)
    start()
    nodes("₹582")
    capture("dark-on-light")
    tap("Settings")
    nodes("Christmas · Dark")


if __name__ == "__main__":
    if os.environ.get("GITHUB_ACTIONS") != "true" or shell("getprop", "ro.kernel.qemu") != "1":
        raise SystemExit("This test requires a fresh Actions emulator.")
    try:
        smoke()
    except Exception:
        capture("failure")
        raise
