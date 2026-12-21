#!/usr/bin/env python3
"""Fails when the design-system document and FigCraft's variables disagree.

docs/design-system.md is the one source of every token's value; design/cathode.figcraft follows it, and its variables
are exported beside it as design/tokens.json (FigCraft's variable.export, format dtcg). This compares the two, so a
token can never say one thing in FigCraft and another in the document.

The document's token tables are those whose first header cell is "Token". Each row's first cell is one backticked
token name (`<collection>.<variable path>`), followed by " (<Mode>)" for a collection with more than one mode. A
"Value" column holds that token; a "/<suffix>" column holds the token `<name>/<suffix>`; other columns are free text.
A value is #RRGGBB or #RRGGBBAA, a number, = `<name>` (an alias) or plain text (a string).

Usage: python3 scripts/check-tokens.py [document] [export]   (defaults docs/design-system.md, design/tokens.json)
Prints "Tokens: OK (<n> values)", or one "FAIL tokens: ..." line per problem and exits 1.
"""
import json
import re
import sys
from pathlib import Path

FIGCRAFT = "ai.storyteller.figcraft"
NAME_CELL = re.compile(r"^`([^`]+)`(?: \(([^)]+)\))?$")
ALIAS_CELL = re.compile(r"^=\s*`([^`]+)`$")
COLOUR = re.compile(r"^#[0-9A-Fa-f]{6}([0-9A-Fa-f]{2})?$")
NUMBER = re.compile(r"^-?\d+(\.\d+)?$")
SEPARATOR = re.compile(r"^\|[\s:|-]+\|$")


def number(value: float) -> str:
    return f"{round(value, 3):g}"


def cells(line: str) -> list[str]:
    return [cell.strip() for cell in line.strip().strip("|").split("|")]


def document_value(cell: str) -> str:
    """A document cell in the one form both sides are compared in."""
    alias = ALIAS_CELL.match(cell)
    if alias:
        return "= " + alias.group(1)
    if COLOUR.match(cell):
        return cell.upper()
    if NUMBER.match(cell):
        return number(float(cell))
    return cell


def document_values(text: str) -> tuple[dict[str, str], list[str]]:
    """Every value of the document's token tables by name (`name` or `name (Mode)`), and the names given twice."""
    values: dict[str, str] = {}
    twice: list[str] = []
    lines = text.splitlines()
    i = 0
    while i < len(lines):
        is_header = lines[i].startswith("|") and i + 1 < len(lines) and SEPARATOR.match(lines[i + 1].strip())
        if not is_header:
            i += 1
            continue
        header = cells(lines[i])
        i += 2
        while i < len(lines) and lines[i].startswith("|"):
            row = cells(lines[i])
            i += 1
            named = NAME_CELL.match(row[0]) if header[0] == "Token" else None
            if not named:
                continue
            name, mode = named.groups()
            for column, cell in zip(header[1:], row[1:]):
                if column == "Value":
                    token = name
                elif column.startswith("/"):
                    token = name + column
                else:
                    continue
                key = f"{token} ({mode})" if mode else token
                if key in values:
                    twice.append(key)
                values[key] = document_value(cell)
    return values, twice


def collection_name(key: str) -> str:
    """DTCG allows no dots in a name, so FigCraft writes md.sys.color as md_sys_color."""
    return key.replace("_", ".")


def export_value(value) -> str:
    """An exported value in the one form both sides are compared in."""
    if isinstance(value, str):
        if value.startswith("{") and value.endswith("}"):
            collection, _, path = value[1:-1].partition(".")
            return f"= {collection_name(collection)}.{path.replace('.', '/')}"
        return value
    if isinstance(value, bool):
        return str(value).lower()
    if isinstance(value, (int, float)):
        return number(value)
    if "hex" in value:
        hex_value = value["hex"].upper()
        alpha = value.get("alpha", 1.0)
        return hex_value if alpha >= 1.0 else f"{hex_value}{round(alpha * 255):02X}"
    if "value" in value:
        return number(value["value"])
    raise ValueError(f"a value of an unknown kind: {value}")


def export_values(data: dict) -> dict[str, str]:
    """Every exported value by name, per mode (`name (Mode)`) in a collection with more than one mode."""
    values: dict[str, str] = {}

    def walk(node: dict, name: str, modes: list[str]) -> None:
        if "$value" in node:
            if len(modes) > 1:
                for mode, value in node["$extensions"][FIGCRAFT]["modes"].items():
                    values[f"{name} ({mode})"] = export_value(value)
            else:
                values[name] = export_value(node["$value"])
            return
        for key, child in node.items():
            if not key.startswith("$"):
                walk(child, f"{name}/{key}", modes)

    for key, collection in data.items():
        modes = collection.get("$extensions", {}).get(FIGCRAFT, {}).get("modes", [])
        for variable, node in collection.items():
            if not variable.startswith("$"):
                walk(node, f"{collection_name(key)}.{variable}", modes)
    return values


def problems(document: dict[str, str], twice: list[str], exported: dict[str, str]) -> list[str]:
    found = [f"{name} is twice in the document" for name in sorted(set(twice))]
    for name in sorted(document.keys() & exported.keys()):
        if document[name] != exported[name]:
            found.append(f"{name} is {document[name]} in the document and {exported[name]} in FigCraft")
    found += [f"{name} is in FigCraft but not in the document" for name in sorted(exported.keys() - document.keys())]
    found += [f"{name} is in the document but not in FigCraft" for name in sorted(document.keys() - exported.keys())]
    return found


def main(argv: list[str]) -> int:
    sys.stdout.reconfigure(newline="\n")  # Windows would end lines with \r\n, which the shell keeps
    document_path = argv[1] if len(argv) > 1 else "docs/design-system.md"
    export_path = argv[2] if len(argv) > 2 else "design/tokens.json"
    if not Path(export_path).is_file():
        print(f"FAIL tokens: no {export_path}; export it from FigCraft (variable.export, format dtcg)")
        return 1
    document, twice = document_values(Path(document_path).read_text(encoding="utf-8"))
    exported = export_values(json.loads(Path(export_path).read_text(encoding="utf-8")))
    found = problems(document, twice, exported)
    for problem in found:
        print(f"FAIL tokens: {problem}")
    if found:
        return 1
    print(f"Tokens: OK ({len(exported)} values)")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
