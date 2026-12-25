#!/usr/bin/env python3
"""Makes the folder that goes online from site/: the landing page, with its files under a name that changes with them.

GitHub Pages lets a browser keep a file for ten minutes, so after a change somebody could get the new page with the old
styles. So assets/ becomes assets-<hash>/, where the hash is made from every file in it, and the page names that. Only
index.html is written anew: the styles and the scripts find their files from where they stand themselves.

A script is found only once the one that imports it has come. The page asks for all of them at once, with a
modulepreload for each module that assets/js/main.js reaches.

Usage: python3 scripts/build-site.py [output]   (default build/site)
Empties the output first; a folder that is not empty and holds no index.html is refused, and so is the page's source.
Prints "Site: <output> (<n> files, <x> MB)", or a "FAIL site:" line and exits 1, with the output as it was.
"""
import hashlib
import posixpath
import re
import runpy
import shutil
import sys
from pathlib import Path
from typing import NoReturn

ROOT = Path(__file__).resolve().parent.parent
SITE = ROOT / "site"
MAIN = "js/main.js"
OWN_ADDRESS = re.compile(r"""(?<=["'(])assets/""")
SRCSET = re.compile(r'(?<=srcset=")[^"]*')

# What a module imports is read in one way, there and here.
imports = runpy.run_path(str(ROOT / "scripts" / "check-site.py"))["imports"]


def stop(why: str) -> NoReturn:
    print(f"FAIL site: {why}")
    sys.exit(1)


def files_in(folder: Path) -> list[str]:
    """Every file's path in a folder, in an order that is the same on every system."""
    return sorted(path.relative_to(folder).as_posix() for path in folder.rglob("*") if path.is_file())


def hash_of(folder: Path) -> str:
    digest = hashlib.sha256()
    for name in files_in(folder):
        digest.update(name.encode("utf-8") + b"\0" + (folder / name).read_bytes())
    return digest.hexdigest()[:10]


def modules(assets: Path) -> list[str]:
    """Every module that the main one reaches, in the order in which a browser would find them."""
    reached = [MAIN]
    for module in reached:  # it grows with what each module imports
        if not (assets / module).is_file():
            stop(f"no {module} in site/assets")
        for _, name in imports((assets / module).read_text(encoding="utf-8")):
            path = posixpath.normpath(posixpath.join(posixpath.dirname(module), name))
            if path not in reached:
                reached.append(path)
    return reached[1:]


def page_for(folder: str) -> str:
    """index.html with its files in `folder`, and its modules asked for ahead."""
    page = (SITE / "index.html").read_text(encoding="utf-8")
    page = OWN_ADDRESS.sub(f"{folder}/", page)
    page = SRCSET.sub(lambda list_: re.sub(r"(?<=[\s,])assets/", f"{folder}/", list_[0]), page)
    head = re.search(r"^([ \t]*)<script type=\"module\".*?(?=^[ \t]*</head>)", page, re.S | re.M)
    if not head:
        stop("index.html has no module in its <head>")
    links = "".join(f'{head[1]}<link rel="modulepreload" href="{folder}/{module}">\n'
                    for module in modules(SITE / "assets"))
    return page[:head.end()] + links + page[head.end():]


def empty(output: Path) -> None:
    """Empties a folder, which stays itself: a server that has it open goes on."""
    output.mkdir(parents=True, exist_ok=True)
    for path in output.iterdir():
        if path.is_dir() and not path.is_symlink():
            shutil.rmtree(path)
        else:
            path.unlink()


def main(argv: list[str]) -> None:
    sys.stdout.reconfigure(encoding="utf-8", newline="\n")  # Windows would end lines with \r\n, which the shell keeps
    output = Path(argv[1]) if len(argv) > 1 else ROOT / "build" / "site"
    shown = output.as_posix() if len(argv) > 1 else "build/site"
    whole = output.resolve()
    if whole == SITE or SITE in whole.parents or whole in SITE.parents:
        stop(f"{shown} is the page's source, or holds it")
    if whole.exists() and not whole.is_dir():
        stop(f"{shown} is a file")
    if whole.is_dir() and any(whole.iterdir()) and not (whole / "index.html").is_file():
        stop(f"{shown} is not empty and holds no index.html: it is not a page that was built before")
    for name in ("index.html", "share.webp"):
        if not (SITE / name).is_file():
            stop(f"no {name} in site")

    # All that can go wrong with the page does so before the output is touched.
    folder = f"assets-{hash_of(SITE / 'assets')}"
    page = page_for(folder)
    empty(whole)
    (whole / "index.html").write_text(page, encoding="utf-8", newline="\n")
    shutil.copyfile(SITE / "share.webp", whole / "share.webp")
    shutil.copytree(SITE / "assets", whole / folder)

    built = files_in(whole)
    weight = sum((whole / name).stat().st_size for name in built)
    print(f"Site: {shown} ({len(built)} files, {weight / 1e6:.2f} MB)")


if __name__ == "__main__":
    main(sys.argv)
