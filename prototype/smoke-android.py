#!/usr/bin/env python3
"""Smoke test an installed prototype on an explicit local emulator."""
import argparse
import json
import re
import shlex
import statistics
import subprocess
import tempfile
import time
import xml.etree.ElementTree as xml

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("serial")
parser.add_argument("target", choices=["tv", "mobile"])
parser.add_argument("capture_prefix", nargs="?")
mode = parser.add_mutually_exclusive_group()
mode.add_argument("--mvp", action="store_true", help="Parcours données et recherche sur un émulateur jetable")
mode.add_argument("--pin", action="store_true", help="Protection d’un profil sur un émulateur jetable")
mode.add_argument("--benchmark-cards", action="store_true", help="5 démarrages à froid et 10 changements de fiche")
mode.add_argument("--soak-seconds", type=int, help="50 transitions réparties sur cette durée")
parser.add_argument("--physical", action="store_true", help="Appareil physique disponible pour le test")
args = parser.parse_args()
if not args.physical and not re.fullmatch(r"emulator-\d+", args.serial):
    parser.error("Sélectionner un émulateur ou ajouter --physical pour un appareil disponible")
if (args.mvp or args.pin) and not re.fullmatch(r"emulator-\d+", args.serial):
    parser.error("Ce scénario crée un profil de test sur un émulateur uniquement")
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


def scroll_to(label):
    width, height = map(int, re.findall(r"(\d+)x(\d+)", run("shell", "wm", "size").decode())[-1])
    for start,end in ((height*4//5,height//4),(height//4,height*4//5)):
        for _ in range(8):
            match = next((node for node in tree()
                          if label in (node.get("text"), node.get("content-desc"))), None)
            if match is not None:
                return match
            run("shell", "input", "swipe", str(width//2), str(start), str(width//2), str(end), "400")
    raise AssertionError(label)


def choose_family():
    tap(find("Famille"))


def run_pin():
    name = f"Phase4-{int(time.time())}"

    def profiles():
        if target == "tv":
            key(19)
        else:
            tap(find("Réglages"))
        tap(find("Profils et critères"))

    def enter(code):
        digits = {node.get("content-desc"): node for node in tree()}
        for digit in code:
            tap(digits[digit])

    profiles()
    tap(scroll_to("Nom du nouveau profil"))
    run("shell", "input", "text", name)
    if b"mInputShown=true" in run("shell", "dumpsys", "input_method"):
        key(4)
    tap(scroll_to("Créer le profil"))
    find("Retour à la fiche")
    key(4)
    find("Big Buck Bunny")
    profiles()
    tap(scroll_to("Gérer le PIN du profil"))
    enter("0123")
    find("Nouveau PIN à quatre chiffres  ••••")
    tap(find("Confirmer le nouveau PIN"))
    enter("0123")
    tap(find("Valider"))
    find("Protection du profil mise à jour.")

    run("shell", "am", "force-stop", package)
    run("shell", "am", "start", "-W", "-n", f"{package}/.MainActivity")
    tap(scroll_to(name))
    enter("9999")
    tap(find("Valider"))
    find("PIN incorrect.")
    assert not any(node.get("text") == "Big Buck Bunny" for node in tree())
    enter("0123")
    tap(find("Valider"))
    find("Big Buck Bunny")

    profiles()
    tap(scroll_to("Gérer le PIN du profil"))
    enter("9999")
    tap(find("Supprimer le PIN"))
    find("PIN incorrect.")
    enter("0123")
    tap(find("Nouveau PIN à quatre chiffres"))
    enter("4321")
    tap(find("Confirmer le nouveau PIN"))
    enter("4321")
    tap(find("Valider"))
    find("Protection du profil mise à jour.")
    tap(scroll_to("Gérer le PIN du profil"))
    enter("4321")
    tap(find("Supprimer le PIN"))
    find("Protection du profil mise à jour.")
    print(f"{target} · création, masque, refus, démarrage à froid, modification et suppression du PIN vérifiés")


def benchmark_cards():
    runs = []
    for _ in range(5):
        run("shell", "am", "force-stop", package)
        launch = run("shell", "am", "start", "-W", "-n", f"{package}/.MainActivity").decode()
        total = re.search(r"TotalTime:\s*(\d+)", launch)
        if not total or "Status: ok" not in launch:
            raise RuntimeError(launch)
        choose_family()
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



def run_mvp():
    def settings():
        if target == "tv":
            key(19)
        else:
            tap(find("Réglages"))
        find("Profils et critères")

    def enter_text(value):
        for index in range(0, len(value), 48):
            chunk = value[index:index + 48].replace(" ", "%s")
            run("shell", "input", "text", shlex.quote(chunk))
            time.sleep(.15)

    def hide_keyboard():
        if b"mInputShown=true" in run("shell", "dumpsys", "input_method"):
            key(4)

    def fill(label, value):
        tap(find(label))
        enter_text(value)
        assert find(label).get("text") == value, f"Saisie de {label} incomplète"
        if target == "tv":
            key(4)

    scroll_to("5 fiche(s) d’avance")
    settings()
    tap(find("Profils et critères"))
    profile_name = "Phase3-" + str(int(time.time()))
    fill("Nom du nouveau profil", profile_name)
    tap(scroll_to("Créer le profil"))
    tap(find("Ajouter aux favoris"))
    find("Retirer des favoris")
    print(f"{target} · profil et favori créés",flush=True)
    tap(find("Favoris"))
    tap(find("Big Buck Bunny"))
    find("Revenir à la découverte")
    if target == "tv":
        key(20)
        settings()
        tap(find("Recherche"))
    else:
        tap(find("Recherche"))
    fill("Titre du film", "bunny")
    tap(find("Rechercher"))
    tap(find("Big Buck Bunny · 2008"))
    find("Revenir à la découverte")
    key(4)
    settings()
    print(f"{target} · recherche locale vérifiée",flush=True)
    archive = {"app":"fr.cinechoix","version":1,"tmdbToken":"fixture-legacy-secret",
               "filters":{"region":"CA","runtime":120,"minYear":0,"maxYear":0,"providers":[8],"genres":[]},
               "history":{"entries":[{"id":42,"title":"FixtureImport","status":"seen","liked":True}],
                          "undoId":0,"undoEntry":None}}
    payload = json.dumps(archive, separators=(",", ":"))
    if target == "mobile":
        filename = f"cineligia-{profile_name}.json"
        with tempfile.NamedTemporaryFile(mode="w") as fixture:
            fixture.write(payload)
            fixture.flush()
            run("push", fixture.name, f"/sdcard/Download/{filename}")

        def preview():
            tap(scroll_to("Ouvrir un fichier JSON"))
            find("Show roots")
            if not any(n.get("text") == filename for n in tree()):
                tap(find("Show roots"))
                tap(find("Downloads"))
            tap(find(filename))
    else:
        tap(scroll_to("Sauvegarde JSON"))
        enter_text(payload)
        hide_keyboard()
        if any(node.get("text") == "Cineligia" for node in tree()):
            settings()
        assert scroll_to("Sauvegarde JSON").get("text") == payload, "La saisie du JSON de test est incomplète"

        def preview():
            tap(scroll_to("Appliquer la sauvegarde"))

    preview()
    scroll_to("Remplacer les données du profil ?")
    tap(scroll_to("Annuler"))
    preview()
    tap(scroll_to("Valider"))
    print(f"{target} · confirmation activée",flush=True)
    scroll_to("Sauvegarde v1 appliquée · CA · 1 films · 1 plateformes")
    run("shell", "am", "force-stop", package)
    run("shell", "am", "start", "-W", "-n", f"{package}/.MainActivity")
    tap(find(profile_name))
    find("Big Buck Bunny")
    settings()
    tap(find("Favoris"))
    find("FixtureImport")
    assert not any(node.get("text") == "Big Buck Bunny" for node in tree())
    print(f"{target} · profil, favoris, recherche, import confirmé et persistance vérifiés")

card_find = find if target == "tv" else scroll_to

if args.benchmark_cards:
    benchmark_cards()
    raise SystemExit(0)

run("shell", "am", "force-stop", package)
run("shell", "am", "start", "-W", "-n", f"{package}/.MainActivity")
choose_family()
find("Big Buck Bunny")
if args.mvp:
    run_mvp()
    raise SystemExit(0)
if args.pin:
    run_pin()
    raise SystemExit(0)
card_find("5 fiche(s) d’avance")
if args.soak_seconds:
    soak(args.soak_seconds)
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
card_find("5 movies ahead")
find("OK  Watch" if target == "tv" else "Watch the Blender film")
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
card_find("5 movies ahead")
run("shell", "am", "force-stop", package)
run("shell", "am", "start", "-W", "-n", f"{package}/.MainActivity")
tap(find("Family"))
card_find("5 movies ahead")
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
card_find("5 fiche(s) d’avance")
print(f"{target} · identité, crédits et changement FR/EN vérifiés")
