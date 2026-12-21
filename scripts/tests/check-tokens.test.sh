#!/usr/bin/env bash
# Tests of scripts/check-tokens.py: the design-system document against FigCraft's export of its variables.
here=$(cd "$(dirname "$0")" && pwd)
source "$here/assert.sh"

dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT

# FigCraft's export (variable.export, format dtcg), cut down to one token of each kind.
cat > "$dir/tokens.json" <<'EOF'
{
  "md_sys_color": {
    "$extensions": { "ai.storyteller.figcraft": { "modes": ["Dark"] } },
    "on-surface": {
      "$type": "color",
      "$value": { "colorSpace": "srgb", "components": [0.945, 0.945, 0.945], "hex": "#f1f1f1" }
    },
    "surface-container-high": {
      "$type": "color",
      "$value": { "colorSpace": "srgb", "components": [0.153, 0.153, 0.153], "hex": "#272727" }
    },
    "on-background": { "$type": "color", "$value": "{md_sys_color.on-surface}" },
    "scrim": {
      "$type": "color",
      "$value": { "alpha": 0.800000011920929, "colorSpace": "srgb", "components": [0, 0, 0], "hex": "#000000" }
    }
  },
  "cathode_size": {
    "card": { "width": { "$type": "dimension", "$value": { "unit": "px", "value": 496.0 } } }
  },
  "cathode_opacity": {
    "disabled": { "$type": "number", "$value": 0.3799999952316284 }
  },
  "cathode_color_card-tone": {
    "$extensions": { "ai.storyteller.figcraft": { "modes": ["Fallback", "Orange"] } },
    "container": {
      "$extensions": {
        "ai.storyteller.figcraft": {
          "modes": {
            "Fallback": "{md_sys_color.surface-container-high}",
            "Orange": { "colorSpace": "srgb", "components": [0.216, 0.157, 0.102], "hex": "#37281a" }
          }
        }
      },
      "$type": "color",
      "$value": "{md_sys_color.surface-container-high}"
    }
  },
  "md_sys_typescale": {
    "title-medium": {
      "font": { "$extensions": { "ai.storyteller.figcraft": { "type": "string" } }, "$value": "Google Sans Flex" },
      "size": { "$type": "dimension", "$value": { "unit": "px", "value": 30.0 } }
    }
  }
}
EOF

# The document that matches it, with a table that is not a token table.
doc() {
  cat <<'EOF'
# Design system

| Token | Value | Used for |
|---|---|---|
| `md.sys.color.on-surface` | #F1F1F1 | text |
| `md.sys.color.surface-container-high` | #272727 | dialogs |
| `md.sys.color.on-background` | = `md.sys.color.on-surface` | |
| `md.sys.color.scrim` | #000000CC | under dialogs |
| `cathode.size.card/width` | 496 | a video card |
| `cathode.opacity.disabled` | 0.38 | disabled content |

| Token | Value | Picture |
|---|---|---|
| `cathode.color.card-tone.container` (Fallback) | = `md.sys.color.surface-container-high` | none yet |
| `cathode.color.card-tone.container` (Orange) | #37281A | #E08A3C |

| Token | /font | /size | Used for |
|---|---|---|---|
| `md.sys.typescale.title-medium` | Google Sans Flex | 30 | a card's title |

| Component | Made of |
|---|---|
| Badge | `md.sys.color.primary` |
EOF
}

# Runs the check on the export and on the document as changed by `sed -E <expression>`; prints its output and status.
check_with() {
  doc | sed -E "$1" > "$dir/doc.md"
  python3 "$here/../check-tokens.py" "$dir/doc.md" "$dir/tokens.json" 2>&1
  echo "exit $?"
}

assert_eq $'Tokens: OK (10 values)\nexit 0' "$(check_with '')" "a document equal to the export passes"
assert_eq $'FAIL tokens: md.sys.color.scrim is #000000CB in the document and #000000CC in FigCraft\nexit 1' \
  "$(check_with 's/#000000CC/#000000CB/')" "a different colour fails"
assert_eq $'FAIL tokens: cathode.size.card/width is in FigCraft but not in the document\nexit 1' \
  "$(check_with '/card\/width/d')" "a token missing from the document fails"
assert_eq $'FAIL tokens: md.sys.color.primary is in the document but not in FigCraft\nexit 1' \
  "$(check_with '/scrim/a | `md.sys.color.primary` | #E11937 | |')" "a token missing from FigCraft fails"
assert_eq $'FAIL tokens: cathode.color.card-tone.container (Orange) is #37281B in the document and #37281A in FigCraft\nexit 1' \
  "$(check_with 's/#37281A/#37281B/')" "a mode's value is compared"
assert_eq $'FAIL tokens: md.sys.color.on-background is = md.sys.color.scrim in the document and = md.sys.color.on-surface in FigCraft\nexit 1' \
  "$(check_with 's/= `md.sys.color.on-surface`/= `md.sys.color.scrim`/')" "an alias is compared by name"
assert_eq $'FAIL tokens: md.sys.color.on-surface is twice in the document\nexit 1' \
  "$(check_with '/^\| `md.sys.color.on-surface`/p')" "a token named twice fails"

# A relative path, which Git Bash passes to a Windows Python unchanged.
assert_eq $'FAIL tokens: no none.json; export it from FigCraft (variable.export, format dtcg)\nexit 1' \
  "$(cd "$dir" && python3 "$here/../check-tokens.py" doc.md none.json 2>&1; echo "exit $?")" "a missing export fails"
