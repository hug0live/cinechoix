#!/usr/bin/env python3
"""Smoke test an installed prototype on an explicit local emulator."""
import argparse
import json
import re
import statistics
import subprocess
import time
import xml.etree.ElementTree as xml

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("serial")
parser.add_argument("target", choices=["tv", "mobile"])
parser.add_argument("capture_prefix", nargs="?")
mode = parser.add_mutually_exclusive_group()
mode.add_argument("--benchmark-cards", action="store_true", help="5 démarrages à froid et 10 changements de fiche")
mode.add_argument("--soak-seconds", type=int, help="50 transitions réparties sur cette durée")
mode.add_argument("--youtube-trials", type=int, choices=range(1, 11), help="Essais du lecteur YouTube officiel")
parser.add_argument("--physical", action="store_true", help="Appareil physique disponible pour le test")
args = parser.parse_args()
if not args.physical and not re.fullmatch(r"emulator-\d+", args.serial):
    parser.error("Sélectionner un émulateur ou ajouter --physical pour un appareil disponible")
if args.soak_seconds is not None and args.soak_seconds < 1:
    parser.error("--soak-seconds doit être positif")

target = args.target
package = "fr.cinechoix.prototype" + (".tv" if target == "tv" else "")
adb = ["adb", "-s", args.serial]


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
    if args.capture_prefix:
        with open(f"{args.capture_prefix}-{filename}.png", "wb") as file:
            file.write(run("exec-out", "screencap", "-p"))


def advance():
    if target == "tv":
        key(20)
    else:
        tap(find("Film suivant"))


def memory_snapshot():
    report = run("shell", "dumpsys", "meminfo", package).decode()
    match = re.search(r"TOTAL PSS:\s*(\d+)", report) or re.search(r"^\s*TOTAL\s+(\d+)", report, re.M)
    if not match:
        raise RuntimeError("PSS introuvable")
    webviews = re.search(r"WebViews:\s*(\d+)", report)
    return {"pss_kib": int(match[1]), "webviews": int(webviews[1]) if webviews else None}


def memory_sample(started, transitions):
    pid = run("shell", "pidof", package).decode().strip()
    print(json.dumps({"elapsed_s": round(time.monotonic() - started, 2),
                      "transitions": transitions, **memory_snapshot(), "pid": pid}), flush=True)
    return pid


def next_titles():
    known = ["La ville après minuit", "Le dernier départ", "Un été en montagne",
             "Les chemins de traverse", "Le grand large", "Un retour inattendu"]
    return known + [f"Film de test {i}" for i in range(8, 52)]


def soak(seconds):
    titles = next_titles()
    started = time.monotonic()
    pid = memory_sample(started, 0)
    run("shell", "dumpsys", "gfxinfo", package, "reset")
    for index, title in enumerate(titles, start=1):
        time.sleep(max(0, started + (index - 1) * seconds / len(titles) - time.monotonic()))
        advance()
        find(title)
        find("5 fiche(s) d’avance")
        if index % 5 == 0 and memory_sample(started, index) != pid:
            raise RuntimeError("Le processus a redémarré")
    time.sleep(max(0, started + seconds - time.monotonic()))
    find(titles[-1])
    if memory_sample(started, len(titles)) != pid:
        raise RuntimeError("Le processus a redémarré au repos")
    screenshot("soak-fin")


def youtube_trials(count):
    print(json.dumps({"phase": "before", **memory_snapshot()}), flush=True)
    for attempt in range(1, count + 1):
        if target == "tv":
            key(19)
        else:
            tap(find("Réglages"))
        find("Langue de l’interface · Français")
        tap(find("Essayer le lecteur officiel YouTube"))
        deadline = time.monotonic() + 35
        outcome = "aucun événement PLAYING dans le délai"
        prefixes = ("YouTube en lecture", "Erreur du lecteur YouTube", "Lecture automatique refusée")
        while time.monotonic() < deadline:
            status = next((n.get("text", "") for n in tree()
                           if n.get("text", "").startswith(prefixes)), None)
            if status:
                outcome = status
                break
        value = re.search(r"(\d+) ms$", outcome)
        if attempt == 1 or not value:
            screenshot(f"youtube-{attempt}")
        key(4)
        find("Big Buck Bunny")
        time.sleep(3)
        print(json.dumps({"attempt": attempt, "outcome": outcome,
                          "playing_ms": int(value[1]) if value else None,
                          "after_close": memory_snapshot()}, ensure_ascii=False), flush=True)
        if not value:
            break


def benchmark_cards():
    runs = []
    for _ in range(5):
        run("shell", "am", "force-stop", package)
        launch = run("shell", "am", "start", "-W", "-n", f"{package}/.MainActivity").decode()
        total = re.search(r"TotalTime:\s*(\d+)", launch)
        if not total or "Status: ok" not in launch:
            raise RuntimeError(launch)
        time.sleep(5)
        runs.append({"activity_ms": int(total[1]), **memory_snapshot()})
    find("Big Buck Bunny")
    titles = next_titles()[:10]
    pid = run("shell", "pidof", package).strip()
    run("shell", "dumpsys", "gfxinfo", package, "reset")
    for title in titles:
        advance()
        find(title)
        find("5 fiche(s) d’avance")
    if run("shell", "pidof", package).strip() != pid:
        raise RuntimeError("Le processus a redémarré")
    graphics = run("shell", "dumpsys", "gfxinfo", package).decode()
    metrics = [line.strip() for line in graphics.splitlines()
               if line.startswith(("Total frames rendered:", "Janky frames:", "50th percentile:", "95th percentile:"))]
    print(json.dumps({"launches": runs,
                      "median_activity_ms": statistics.median(r["activity_ms"] for r in runs),
                      "median_pss_kib": statistics.median(r["pss_kib"] for r in runs),
                      "transitions": len(titles), "graphics": metrics,
                      "final": memory_snapshot()}, indent=2))


if args.benchmark_cards:
    benchmark_cards()
    raise SystemExit(0)

run("shell", "am", "force-stop", package)
run("shell", "am", "start", "-W", "-n", f"{package}/.MainActivity")
find("Big Buck Bunny")
find("5 fiche(s) d’avance")
if args.soak_seconds:
    soak(args.soak_seconds)
    raise SystemExit(0)
if args.youtube_trials:
    youtube_trials(args.youtube_trials)
    raise SystemExit(0)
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
    find("Langue de l’interface · Français")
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
frame = next(node.get("text") for node in tree() if "Premier rendu vidéo" in node.get("text", ""))
print(frame)
time.sleep(3)
screenshot("video")
key(4)
find("Big Buck Bunny")
if target == "tv":
    assert find("OK  Regarder").get("focused") == "true"
    key(19)
else:
    tap(find("Réglages"))
find("Langue de l’interface · Français")
if target == "tv":
    key(22)
    assert find("À propos").get("focused") == "true"
    key(23)
else:
    tap(find("À propos"))
find("Moins de recherche, plus de cinéma.")
screenshot("a-propos")
key(4)
find("English")
if target == "tv":
    key(20)
    assert find("English").get("focused") == "true"
    key(23)
else:
    tap(find("English"))
find("Interface language · English")
key(4)
find("Big Buck Bunny")
find("5 movies ahead")
find("OK  Watch" if target == "tv" else "Open Netflix")
screenshot("fiche-en")
if target == "tv":
    assert find("OK  Watch").get("focused") == "true"
    key(20)
else:
    tap(find("Next movie"))
find("The City After Midnight")
assert find("▶  Trailer").get("enabled") == "false"
if target == "tv":
    key(85)
    find("The City After Midnight")
    assert not any(node.get("content-desc") == "Back to film" for node in tree())
find("5 movies ahead")
run("shell", "am", "force-stop", package)
run("shell", "am", "start", "-W", "-n", f"{package}/.MainActivity")
find("5 movies ahead")
if target == "tv":
    key(19)
    find("Interface language · English")
    key(20)
    assert find("Français").get("focused") == "true"
    key(23)
else:
    tap(find("Settings"))
    tap(find("Français"))
find("Langue de l’interface · Français")
key(4)
find("5 fiche(s) d’avance")
print(f"{target} · identité, crédits et changement FR/EN vérifiés")
