"""Runs photocraft-cli, which edits and exports .pcraft documents headlessly, in its own process."""
import json
import os
import subprocess

PHOTOCRAFT = r"C:\Program Files\PhotoCraft\photocraft-cli.exe"
W, H = 1920, 1080
CARD = (960, 540)    # <picture>-card.webp: twice a default card's width, for the mockups' cards


def photocraft(*args):
    r = subprocess.run([PHOTOCRAFT, *args], capture_output=True, text=True, encoding="utf-8", errors="replace")
    if r.returncode != 0:
        raise RuntimeError("photocraft-cli %s failed:\n%s" % (args[0], (r.stderr or r.stdout)[-2000:]))
    return r


def arguments(steps):
    """[(command, {parameters})] as photocraft-cli run arguments."""
    out = []
    for command, parameters in steps:
        out += ["--cmd", command, "--params", json.dumps(parameters)]
    return out


def path(name):
    return os.path.abspath(name).replace("\\", "/")


def make(pcraft, steps):
    """A new 1920 x 1080 document made by the steps, saved as pcraft."""
    name = os.path.splitext(os.path.basename(pcraft))[0]
    new = {"width": W, "height": H, "mode": "rgb", "depth": 8, "background": "black", "name": name}
    photocraft("run", "--new", json.dumps(new), *arguments(steps), "--out", pcraft)


def export_without(pcraft, layers, out):
    """The document at full size with the layers of those names hidden; the document keeps them."""
    hide = [step for name in layers for step in (("layer.select", {"name": name}),
                                                 ("layer.setProps", {"visible": False}))]
    photocraft("run", pcraft, *arguments(hide), "--out", out, "--quality", "90")


def export(pcraft, name, folder):
    """<name>.webp (full size) and <name>-card.webp (960 x 540) into folder."""
    photocraft("convert", pcraft, os.path.join(folder, name + ".webp"), "--quality", "90")
    resize = ("image.imageSize", {"width": CARD[0], "height": CARD[1], "resample": "lanczos"})
    photocraft("run", pcraft, *arguments([resize]), "--out", os.path.join(folder, name + "-card.webp"),
               "--quality", "88")
