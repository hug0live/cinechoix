#!/usr/bin/env python3
"""Cold launch and idle memory measurements on an explicitly selected device."""
import argparse
import json
import re
import statistics
import subprocess
import time

parser = argparse.ArgumentParser()
parser.add_argument("serial")
parser.add_argument("--runs", type=int, default=5, choices=range(1, 11))
parser.add_argument("--prototype", default="fr.cinechoix.prototype.tv",
                    choices=["fr.cinechoix.prototype", "fr.cinechoix.prototype.tv"])
args = parser.parse_args()
packages = {"java": "fr.cinechoix", "react_native": args.prototype}
series = {label: [] for label in packages}


def adb(*command):
    return subprocess.check_output(["adb", "-s", args.serial, *command], text=True, timeout=45)


for pkg in packages.values():
    if "package:" not in adb("shell", "pm", "path", pkg):
        raise SystemExit(f"Paquet absent : {pkg}")


def get_pss(package):
    report = adb("shell", "dumpsys", "meminfo", package)
    value = re.search(r"TOTAL PSS:\s*(\d+)", report) or re.search(r"^\s*TOTAL\s+(\d+)", report, re.M)
    if not value:
        raise RuntimeError(f"PSS introuvable pour {package}")
    return int(value[1])


for i in range(args.runs):
    order = list(packages) if i % 2 == 0 else list(reversed(packages))
    for label in order:
        package = packages[label]
        for other in packages.values():
            adb("shell", "am", "force-stop", other)
        report = adb("shell", "am", "start", "-W", "-n", f"{package}/fr.cinechoix.MainActivity" if label == "java" else f"{package}/.MainActivity")
        total = re.search(r"TotalTime:\s*(\d+)", report)
        if not total or "Status: ok" not in report:
            raise SystemExit(f"Démarrage non mesurable : {package}")
        time.sleep(5)
        series[label].append({"activity_ms": int(total[1]), "idle_pss_kib": get_pss(package)})

print(json.dumps({
    label: {"runs": rows, "median_activity_ms": statistics.median(x["activity_ms"] for x in rows),
            "median_idle_pss_kib":statistics.median(x["idle_pss_kib"] for x in rows)}
    for label,rows in series.items()
}, indent=2))
