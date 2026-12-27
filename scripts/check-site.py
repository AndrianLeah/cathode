#!/usr/bin/env python3
"""The site is whole: what its pages load is its own, is there, is used and is light, and its values are the app's.

A page online says nothing when a file is missing or another site is asked for one, so this reads each as a browser
would, from its .html to every file that it, its styles and its scripts name. It fails when:

- something is loaded from another site. A link may lead anywhere; the page's own address, in the canonical link and in
  what other sites show of the page (og: and twitter:), is written in full, always the same way;
- a file that is named isn't there (small and capital letters count, as they do online), or a file is never named;
- a page weighs 2 MB or more with all it loads, or the report's, which is opened on a phone, 160 kB (100 are the fonts);
- a line in a style or a script whose comment says "token <name>" has another value than design/tokens.json gives it.
  The comment stands beside the value; "in seconds" after the name is for a token in milliseconds;
- an id is used twice or is named and isn't there, there isn't exactly one <h1>, or an <img> has no alt, or no size.
  Its size is its width and height, or comes from a style, so that the page doesn't move when the picture comes.

The pages' own tests (site/tests) aren't put online and aren't read.

Usage: python3 scripts/check-site.py [site] [export]   (defaults site, design/tokens.json)
Prints "Site: OK (<n> files, <x> MB, <n> design tokens)", or one "FAIL site: <file>[:<line>]: <what>" line per problem
and exits 1.
"""
import json
import posixpath
import re
import runpy
import sys
from html.parser import HTMLParser
from pathlib import Path
from urllib.parse import unquote

ROOT = Path(__file__).resolve().parent.parent
HOME = "https://andrianleah.github.io/cathode/"
LIMIT = 2_000_000
LIMITS = {"report/index.html": 160_000}

ADDRESS = re.compile(
    r"""\b(?:https?|wss?|ftp)://[^\s"'`<>()]*"""
    r"""|(?<![\w:/])//[\w-]+(?:\.[\w-]+)+[^\s"'`<>()]*|^//\S+""", re.I)
# These are names, not addresses: nothing is loaded from them.
NAMESPACES = {"http://www.w3.org/2000/svg", "http://www.w3.org/1999/xhtml", "http://www.w3.org/1999/xlink"}

STRING = r"""'(?:\\.|[^'\\\n])*'|"(?:\\.|[^"\\\n])*\""""
IN_HOLE = r"(?:[^{}`]|`[^`]*`|\{[^{}]*\})*"
TEMPLATE = r"`(?:\\.|\$\{" + IN_HOLE + r"\}|\$(?!\{)|[^`\\$])*`"
HOLE = re.compile(r"\$\{(" + IN_HOLE + r")\}")
# A regular expression can only stand where a value can, and may hold quotes.
REGEX = r"(?:(?<=[(,=>:\[!&|?{};])|(?<=\breturn))\s*/(?![/*])(?:\\.|\[(?:\\.|[^\]\\\n])*\]|[^/\\\n\[])+/"
SCRIPT = re.compile(rf"(?P<comment>//[^\n]*|/\*.*?\*/)|(?P<text>{STRING}|{TEMPLATE})|{REGEX}", re.S)
IMPORT = re.compile(r"""(?:\bimport\s*\(?|\b(?:import|export)\b[^'"`;]*?\bfrom)\s*['"]([^'"\n]+)['"]""")
FILE = re.compile(r"(?:[\w.-]+/)*[\w-][\w.-]*\.(?:avif|css|gif|ico|jpe?g|js|json|mjs|mp4|png|svg|ttf|txt|webm|webp|woff2?)")

STYLE_COMMENT = re.compile(r"/\*.*?\*/", re.S)
STYLE_FILE = re.compile(r"""(?:\burl\(\s*|@import\s+(?!url))(?:"([^"]*)"|'([^']*)'|([^\s"');]+))""")
STYLE_BLOCK = re.compile(r"@[^{};]+\{(?:[^{}]*\{[^{}]*\})*[^{}]*\}")  # @media and the like, with the rules inside
STYLE_RULE = re.compile(r"([^{};]+)\{([^{}]*)\}")

TOKEN = re.compile(r"\btoken\s+([\w./-]*[\w-])(, in seconds)?")
VALUE = re.compile(r"#[0-9A-Fa-f]{3,8}\b|(?<![\w#.-])-?\d*\.?\d+")

SCHEME = re.compile(r"[a-z][a-z0-9+.-]*:", re.I)
VOID = {"area", "base", "br", "col", "embed", "hr", "img", "input", "link", "meta", "source", "track", "wbr"}


class Unclear(Exception):
    """What a name in a script can be isn't to be seen in its file."""


class Found:
    """What a file of the page says, each with its line: the files it names, the tokens it follows, what is wrong."""

    def __init__(self):
        self.files: list[tuple[int, str]] = []
        self.tokens: list[tuple[int, str, str | None, bool]] = []  # the name, the value beside it, whether in seconds
        self.problems: list[tuple[int, str]] = []

    def loads(self, line: int, text: str) -> None:
        """Every address in a text that is loaded; one in there leads to another site."""
        for address in ADDRESS.findall(text.replace("\\/", "/")):
            if address not in NAMESPACES:
                self.problems.append((line, f"loads {address}: only the page's own files are loaded, each by its "
                                            "relative address"))

    def names(self, line: int, name: str, folder: str = "") -> None:
        """A file, named from a folder. An address with a scheme, or of a place in the same page, names none."""
        if name and not name.startswith(("#", "//")) and not SCHEME.match(name):
            path = posixpath.normpath(posixpath.join(folder, unquote(re.split("[?#]", name)[0])))
            self.files.append((line, "index.html" if path == "." else path))


def line_at(text: str, at: int) -> int:
    return text.count("\n", 0, at) + 1


def blank(comment: re.Match) -> str:
    """Spaces in place of a comment, so that everything after it stays where it is."""
    return re.sub(r"[^\n]", " ", comment[0])


# ---- scripts ----

def without_comments(script: str) -> str:
    return SCRIPT.sub(lambda part: blank(part) if part["comment"] else part[0], script)


def imports(script: str) -> list[tuple[int, str]]:
    """Every module a script imports, as it is written, with its line."""
    code = without_comments(script)
    return [(line_at(code, found.start(1)), found[1]) for found in IMPORT.finditer(code)]


def texts(script: str, at: int = 0):
    """Every string and template of a script with its place, those inside a template's holes too."""
    for part in SCRIPT.finditer(script):
        if part["text"]:
            yield at + part.start(), part["text"]
        if part["text"] and part["text"][0] == "`":
            for hole in HOLE.finditer(part["text"]):
                yield from texts(hole[1], at + part.start() + hole.start(1))


def can_be(written: str, code: str, at: int, followed: tuple[int, ...] = ()) -> set[str]:
    """Every text that a string, a template or a name can be where it stands in a script.

    The page builds a file's path from its name in two ways, and a name is followed back along both: through the list
    whose map() gives it, and through the calls, in the same file, of the function that gets it first. Any other way
    is Unclear.
    """
    if written[0] in "'\"":
        return {written[1:-1]}
    if written[0] == "`":
        whole = {""}
        for i, part in enumerate(HOLE.split(written[1:-1])):
            choices = can_be(part.strip(), code, at, followed) if i % 2 else {part}
            whole = {before + choice for before in whole for choice in choices}
        return whole
    if not re.fullmatch(r"[\w$]+", written):
        raise Unclear
    name = re.escape(written)
    declared = list(re.finditer(
        rf"\[([^\[\]]*)\]\.map\(\(?{name}\b"
        rf"|(?:\bfunction\s+(\w+)\s*|\b(\w+)\s*=\s*(?:async\s*)?)\({name}\b[^()]*\)\s*(?:=>|\{{)", code[:at]))
    if not declared:
        raise Unclear
    nearest = declared[-1]
    if nearest[1] is not None:
        if re.sub(STRING, "", nearest[1]).strip(", \n"):
            raise Unclear
        return {text[1:-1] for text in re.findall(STRING, nearest[1])}
    if nearest.start() in followed:  # a function that calls itself brings nothing new
        return set()
    function = 2 if nearest[2] else 3
    given = set()
    for use in re.finditer(rf"(?<![\w.$]){nearest[function]}\b(?:\(\s*({STRING}|{TEMPLATE}|[\w$]+)\s*[,)])?", code):
        if use.start() == nearest.start(function):
            continue
        if not use[1]:  # handed on, or called with something else
            raise Unclear
        given |= can_be(use[1], code, use.start(), (*followed, nearest.start()))
    return given


def read_script(found: Found, script: str, file: str, folder: str) -> None:
    """A script names the modules it imports from where it stands, and pictures from `folder`, as asset() does.

    A path put together in a way that isn't seen here shows as a file that nothing names.
    """
    code = without_comments(script)
    here = posixpath.dirname(file)
    for line, name in imports(script):
        found.names(line, name, here)
    for at, written in texts(script):
        line = line_at(script, at)
        found.loads(line, written[1:-1])
        # A text without a file's ending, as the one in asset(), is only a piece: who calls it says the rest.
        if not FILE.fullmatch(HOLE.sub("x", written[1:-1])):
            continue
        try:
            for name in can_be(written, code, at):
                found.names(line, name, here if name.startswith(".") else folder)
        except Unclear:
            found.problems.append((line, f"can't tell which files {written} names: write their paths out, or take the "
                                         "names from a list or from calls in the same file"))
    for part in SCRIPT.finditer(script):
        if part["comment"]:
            read_tokens(found, part, script, code)


# ---- styles ----

def read_style(found: Found, style: str, file: str) -> None:
    code = STYLE_COMMENT.sub(blank, style)
    for named in STYLE_FILE.finditer(code):
        line, name = line_at(code, named.start()), named[1] or named[2] or named[3] or ""
        found.loads(line, name)
        found.names(line, name, posixpath.dirname(file))
    for number, line in enumerate(code.splitlines(), 1):
        found.loads(number, line)
    for comment in STYLE_COMMENT.finditer(style):
        read_tokens(found, comment, style, code)


def read_tokens(found: Found, comment: re.Match, text: str, code: str) -> None:
    """The tokens a comment names, each with the value that has its place on the line, outside comments."""
    for place, token in enumerate(TOKEN.finditer(comment[0])):
        line = line_at(text, comment.start() + token.start())
        values = VALUE.findall(code.split("\n")[line - 1])
        found.tokens.append((line, token[1], values[place] if place < len(values) else None, bool(token[2])))


def sizes_it(style: str, chain: list[set[str]]) -> bool:
    """Whether a style gives an image its room before it comes: both its sides, or a place apart from the rest.

    `chain` is the image and what stands around it, from the outside in, each as its tag, its classes and its id. A
    rule under a condition (@media, :hover) doesn't count, since it isn't always there.
    """
    for selectors, body in STYLE_RULE.findall(STYLE_BLOCK.sub("", STYLE_COMMENT.sub("", style))):
        said = {name.strip(): value.strip() for name, _, value in (line.partition(":") for line in body.split(";"))}
        apart = said.get("position") in ("absolute", "fixed")
        if not apart and "auto" in (said.get("width", "auto"), said.get("height", "auto")):
            continue
        for selector in selectors.split(","):
            if not re.fullmatch(r"[\w.#\s-]+", selector):
                continue
            *around, last = [set(re.findall(r"[.#]?[\w-]+", one)) for one in selector.split()]
            outwards = iter(reversed(chain[:-1]))
            if last <= chain[-1] and all(any(one <= element for element in outwards) for one in reversed(around)):
                return True
    return False


# ---- pages and drawings ----

class Markup(HTMLParser):
    """Reads a page, or an SVG drawing."""

    def __init__(self, found: Found, file: str):
        super().__init__()
        self.found = found
        self.file = file
        self.chain: list[set[str]] = []  # the elements that are open, each as its tag, its classes and its id
        self.text = ""
        self.text_line = 0
        self.ids: dict[str, int] = {}
        self.id_uses: list[tuple[int, str, str]] = []
        self.images: list[tuple[int, dict, list[set[str]]]] = []
        self.styles: list[str] = []
        self.titles = 0

    def handle_starttag(self, tag, attrs):
        line = self.getpos()[0]
        said = {name: value or "" for name, value in attrs}
        element = {tag, *("." + name for name in said.get("class", "").split())}
        own = said.get("id")
        if own:
            element.add("#" + own)
            if own in self.ids:
                self.found.problems.append((line, f"the id {own} is used twice (line {self.ids[own]} too)"))
            self.ids.setdefault(own, line)
        for name, value in said.items():
            self.read_attribute(line, tag, said, name, value)
        if tag == "h1":
            self.titles += 1
        if tag == "img":
            self.images.append((line, said, [*self.chain, element]))
        if tag == "link" and said.get("rel") == "stylesheet" and not any("noscript" in one for one in self.chain):
            self.styles.append(posixpath.normpath(said.get("href", "")))
        if tag not in VOID:
            self.chain.append(element)
        if tag in ("script", "style"):
            self.text, self.text_line = "", line

    def read_attribute(self, line, tag, said, name, value):
        label = said.get("property") or said.get("name") or ""
        if tag == "link" and name == "href" and said.get("rel") == "canonical":
            self.read_own_address(line, "the canonical link", value)
        elif tag == "meta" and name == "content" and label.startswith(("og:", "twitter:")):
            if ADDRESS.search(value) or label.split(":")[-1] in ("url", "image"):
                self.read_own_address(line, label, value)
        elif name.startswith("xmlns"):
            pass
        elif name == "style":
            read_style(self.found, "\n" * (line - 1) + value, self.file)
        else:
            if (tag, name) != ("a", "href"):
                self.found.loads(line, value)
            elif value.startswith(HOME):
                self.found.names(line, value[len(HOME):] or ".")
        if name in ("src", "href", "data-src", "poster"):
            self.found.names(line, value, posixpath.dirname(self.file))
        if name in ("srcset", "imagesrcset"):
            for one in value.split(","):
                self.found.names(line, one.split()[0] if one.strip() else "", posixpath.dirname(self.file))
        if name in ("href", "xlink:href") and len(value) > 1 and value[0] == "#":
            self.id_uses.append((line, name, value[1:]))
        if name in ("aria-controls", "aria-labelledby", "aria-describedby", "for"):
            self.id_uses += [(line, name, one) for one in value.split()]

    def read_own_address(self, line, label, value):
        if value.startswith(HOME):
            self.found.names(line, value[len(HOME):] or ".")
        else:
            self.found.problems.append((line, f"{label} is {value}, which doesn't start with {HOME}"))

    def handle_data(self, data):
        self.text += data

    def handle_endtag(self, tag):
        if tag in ("script", "style"):
            text = "\n" * (self.text_line - 1) + self.text  # so that its lines are the page's
            if tag == "script":
                read_script(self.found, text, self.file, posixpath.dirname(self.file))
            else:
                read_style(self.found, text, self.file)
        while any(tag in element for element in self.chain):
            if tag in self.chain.pop():
                break


def read_page(found: Found, page: str, file: str, text_of) -> None:
    markup = Markup(found, file)
    markup.feed(page)
    markup.close()
    found.problems += [(line, f"{name} names the id {one}, which is not there")
                       for line, name, one in markup.id_uses if one not in markup.ids]
    style = "\n".join(text_of(name) for name in markup.styles)
    for line, said, chain in markup.images:
        needed = ["alt"] if sizes_it(style, chain) else ["alt", "width", "height"]
        lacking = [name for name in needed if name not in said]
        if lacking:
            found.problems.append((line, f"an <img> has no {', '.join(lacking)}"))
    if markup.titles != 1:
        found.problems.append((0, f"has {markup.titles} <h1>, not one"))


# ---- the whole ----

def published(site: Path) -> dict[str, int]:
    """The weight of every file of the page, by its path in the folder."""
    return {
        path.relative_to(site).as_posix(): path.stat().st_size
        for top in site.iterdir() if top.name != "tests"
        for path in (top.rglob("*") if top.is_dir() else [top]) if path.is_file()
    }


def design_tokens(export: Path) -> dict[str, str]:
    """Every value of the design by name, an alias followed to what it stands for. A dot and a slash are one."""
    export_values = runpy.run_path(str(ROOT / "scripts" / "check-tokens.py"))["export_values"]
    values = export_values(json.loads(export.read_text(encoding="utf-8")))

    def followed(value: str) -> str:
        return followed(values[value[2:]]) if value.startswith("= ") else value

    return {name.replace("/", "."): followed(value) for name, value in values.items()}


def plain(value: str, divided_by: int = 1) -> str:
    """A colour or a number in the one form both sides are compared in."""
    if value.startswith("#"):
        digits = value[1:].upper()
        if len(digits) < 6:
            digits = "".join(digit * 2 for digit in digits)
        return "#" + (digits[:6] if digits[6:] == "FF" else digits)
    if re.fullmatch(r"-?\d*\.?\d+", value):
        return f"{float(value) / divided_by:g}"
    return value


def token_problem(tokens: dict[str, str], name: str, value: str | None, in_seconds: bool) -> str | None:
    if name.replace("/", ".") not in tokens:
        return f"there is no token {name}"
    if value is None:
        return f"nothing beside the comment to compare with the token {name}"
    wanted = plain(tokens[name.replace("/", ".")], 1000 if in_seconds else 1)
    return None if plain(value) == wanted else f"is {value}, and the token {name} is {wanted}"


def read(site: Path, file: str) -> Found:
    found = Found()

    def text_of(name: str) -> str:
        return (site / name).read_text(encoding="utf-8") if (site / name).is_file() else ""

    if file.endswith(".html"):
        read_page(found, text_of(file), file, text_of)
    elif file.endswith(".svg"):
        Markup(found, file).feed(text_of(file))
    elif file.endswith(".css"):
        read_style(found, text_of(file), file)
    elif file.endswith((".js", ".mjs")):
        read_script(found, text_of(file), file, file.split("/")[0])
    return found


def check(site: Path, tokens: dict[str, str]) -> tuple[list[str], int, int, int]:
    """The problems, and how many files, bytes and tokens were looked at."""
    files = published(site)
    pages = sorted(name for name in files if name.endswith(".html"))
    problems = []
    compared = 0
    named: dict[str, list[str]] = {}  # what each file names of the site
    waiting = [*pages]
    while waiting:
        file = waiting.pop(0)
        if file in named:
            continue
        found = read(site, file)
        named[file] = []
        for line, name in found.files:
            if f"{name}/index.html" in files:  # a page is named by its folder
                name += "/index.html"
            if name in files:
                named[file].append(name)
            else:
                found.problems.append((line, f"names {name}, which is not there"))
        waiting += named[file]
        for line, name, value, in_seconds in found.tokens:
            compared += 1
            problem = token_problem(tokens, name, value, in_seconds)
            if problem:
                found.problems.append((line, problem))
        problems += [f"{file}:{line}: {what}" if line else f"{file}: {what}"
                     for line, what in sorted(dict.fromkeys(found.problems))]
    problems += [f"{file}: nothing the page loads names it" for file in sorted(files.keys() - named.keys())]
    for page in pages:
        loaded = [page]
        for file in loaded:  # it grows with what each file names; to another page it only leads
            loaded += dict.fromkeys(name for name in named[file] if name not in loaded and name not in pages)
        weight, limit = sum(files[name] for name in loaded), LIMITS.get(page, LIMIT)
        if weight >= limit:
            problems.append(f"{page}: weighs {weight:,} bytes with what it loads, and must stay under {limit:,}")
    return problems, len(files), sum(files.values()), compared


def main(argv: list[str]) -> int:
    sys.stdout.reconfigure(encoding="utf-8", newline="\n")  # Windows would end lines with \r\n, which the shell keeps
    site = Path(argv[1]) if len(argv) > 1 else ROOT / "site"
    export = Path(argv[2]) if len(argv) > 2 else ROOT / "design" / "tokens.json"
    for needed in (site / "index.html", export):
        if not needed.is_file():
            print(f"FAIL site: no {needed.as_posix()}")
            return 1
    problems, files, weight, compared = check(site, design_tokens(export))
    for problem in problems:
        print(f"FAIL site: {problem}")
    if problems:
        return 1
    print(f"Site: OK ({files} files, {weight / 1e6:.2f} MB, {compared} design tokens)")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
