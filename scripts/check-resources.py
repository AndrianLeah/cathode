#!/usr/bin/env python3
"""No resource of Cathode's has the name of one of the engine's, unless it takes its place on purpose.

An app has one table of resources for all its libraries. Two of the same type and name are one, and Android picks among
their files by configuration: an engine's picture for one density, or its text in one language, takes the place of ours
there, and nothing says so. Every engine library lists what it knows, its own libraries' included, in its R.txt. A value
that is there to replace the engine's says so with Android's tools:override="true", and fails when there is none.

Usage: scripts/check-resources.py [cathode-root engine-repository]
Prints "Resources: OK (<n> names)", or a "FAIL resources:" line per shared name and exits 1. Standard library only.
"""
import glob
import os
import sys
import xml.etree.ElementTree as ET
import zipfile

OVERRIDE = "{http://schemas.android.com/tools}override"
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def own(root):
    """{(type, name): file} of every resource in Cathode's modules, and of those that take the place of the engine's."""
    out, overrides = {}, {}
    for module in ("app", "core/*", "feature/*"):
        for path in glob.glob(os.path.join(root, module, "src", "*", "res", "*", "*")):
            folder = os.path.basename(os.path.dirname(path)).split("-")[0]
            if folder != "values":
                out[folder, os.path.basename(path).split(".")[0]] = path
                continue
            for value in ET.parse(path).getroot():
                kind = value.get("type") if value.tag == "item" else value.tag.split("-")[-1]  # string-array: array
                if value.get("name"):
                    into = overrides if value.get(OVERRIDE) == "true" else out
                    into[kind, value.get("name").replace(".", "_")] = path
    return out, overrides


def engines(repository):
    """{(type, name): library} of every resource the engine's libraries know."""
    out = {}
    for path in glob.glob(os.path.join(repository, "**", "*.aar"), recursive=True):
        with zipfile.ZipFile(path) as aar:
            if "R.txt" not in aar.namelist():
                continue
            for line in aar.read("R.txt").decode("utf-8").splitlines():
                _, kind, name = line.split(" ")[:3]
                out[kind, name] = os.path.basename(path)
    return out


def main(root=ROOT, repository=None):
    (ours, overrides), theirs = own(root), engines(repository or os.path.join(root, "engine", "repo"))
    if not ours or not theirs:
        print(f"FAIL resources: {len(ours)} names of ours and {len(theirs)} of the engine's: nothing to compare")
        return 1
    shared, idle = sorted(ours.keys() & theirs.keys()), sorted(overrides.keys() - theirs.keys())
    for key in shared + idle:
        where = os.path.relpath((ours if key in ours else overrides)[key], root).replace(os.sep, "/")
        what = f"is also a name in the engine's {theirs[key]}: rename ours" if key in theirs \
            else "takes the place of nothing in the engine: look for what it was there to change"
        print(f"FAIL resources: {key[0]}/{key[1]} ({where}) {what}")
    if not shared + idle:
        print(f"Resources: OK ({len(ours) + len(overrides)} names)")
    return 1 if shared + idle else 0


if __name__ == "__main__":
    sys.exit(main(*sys.argv[1:]))
