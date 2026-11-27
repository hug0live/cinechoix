#!/usr/bin/env python3
"""Smoke test an installed prototype on an explicit local emulator."""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as xml

serial, target, *args = sys.argv[1:]
assert re.fullmatch(r"emulator-\d+", serial) and target in ("tv", "mobile")
package = "fr.cinechoix.prototype" + (".tv" if target == "tv" else "")
adb = ["adb", "-s", serial]


def run(*command):
    return subprocess.check_output(adb + list(command), timeout=25)


def tree():
    output = run("exec-out", "uiautomator", "dump", "/dev/tty")
    start, end = output.find(b"<?xml"), output.find(b"</hierarchy>")
    return list(xml.fromstring(output[start:end + 12]).iter("node")) if 0 <= start < end else []


def find(label, timeout=25):
    end = time.monotonic() + timeout
    while time.monotonic() < end:
        for node in tree():
            if label in (node.get("text"), node.get("content-desc")):
                return node
    raise AssertionError(label)


def tap(node):
    x, y, X, Y = (int(part) for part in re.findall(r"\d+", node.get("bounds", "")))
    run("shell", "input", "tap", str((x + X) // 2), str((y + Y) // 2))


def key(code):
    run("shell", "input", "keyevent", str(code))


def screenshot(filename):
    if args:
        with open(f"{args[0]}-{filename}.png", "wb") as file:
            file.write(run("exec-out", "screencap", "-p"))


run("shell", "am", "force-stop", package)
run("shell", "am", "start", "-W", "-n", f"{package}/.MainActivity")
find("Big Buck Bunny")
find("5 fiche(s) d’avance")
screenshot("fiche")
if target == "tv":
    find("OK  Regarder")
    assert find("OK  Regarder").get("focused") == "true"
    key(21)
    find("Valider")
    key(4)
    find("Big Buck Bunny")
    key(22)
    find("Valider")
    key(4)
    find("Big Buck Bunny")
    key(19)
    find("Réglages du prototype")
    key(4)
    find("Big Buck Bunny")
    key(85)
else:
    target_button = find("▶  Bande-annonce")
    _, y, _, Y = (int(part) for part in re.findall(r"\d+", target_button.get("bounds", "")))
    assert Y > y
    tap(target_button)
find("Retour à la fiche")
find("Vidéo en cours")
assert any("Premier rendu vidéo" in node.get("text", "") for node in tree())
time.sleep(3)
screenshot("video")
key(4)
find("Big Buck Bunny")
if target == "tv":
    key(20)
else:
    tap(find("Film suivant"))
find("La ville après minuit")
find("5 fiche(s) d’avance")
print(f"{target} : fiche, commandes, ouverture du lecteur et réapprovisionnement vérifiés")
