#!/usr/bin/env bash
# Tests of scripts/check-site.py and scripts/build-site.py, on a small page that names its files in every way the
# landing page does.
here=$(cd "$(dirname "$0")" && pwd)
source "$here/assert.sh"

dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT

page=$dir/page/site
mkdir -p "$dir/page/scripts" "$page/assets/"{css,fonts,js/room,light,photos} "$page/tests/node_modules"
cp "$here/../"{build-site,check-site,check-tokens}.py "$dir/page/scripts/"
cat > "$page/index.html" <<'HTML'
<!DOCTYPE html>
<html lang="en">
<head>
<title>A page</title>
<link rel="canonical" href="https://andrianleah.github.io/cathode/">
<meta property="og:url" content="https://andrianleah.github.io/cathode/">
<meta property="og:image" content="https://andrianleah.github.io/cathode/share.webp">
<link rel="icon" href="assets/mark.svg">
<link rel="stylesheet" href="assets/css/page.css">
<script type="module" src="assets/js/main.js"></script>
</head>
<body>
<script id="words" type="application/json">
{ "cover": "assets/photos/words.webp", "play": "Play" }
</script>
<svg hidden xmlns="http://www.w3.org/2000/svg"><symbol id="sign"><path d="M0 0"/></symbol></svg>
<h1 id="title">A page</h1>
<a href="#title">Up</a> <a href="https://elsewhere.example/">Away</a>
<img src="assets/photos/one.webp" srcset="assets/photos/one.webp 1x, assets/photos/two.webp 2x" alt="One" width="4" height="4">
<div class="box"><img data-src="assets/photos/late.webp" alt=""></div>
<button aria-controls="title" aria-label="Up"><svg aria-hidden="true"><use href="#sign"/></svg></button>
</body>
</html>
HTML
cat > "$page/assets/css/page.css" <<'CSS'
@font-face { font-family: "A"; src: url(../fonts/a.woff2) format("woff2"); }
:root {
  --black: #000; /* token app.color.black */
  --gap-2: 24px; /* token app.space/gap */
  --line: 24px solid #FFF5DAFF; /* token app.space.gap, token app.light */
  --wave: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg'/%3E");
}
.box img { width: 100%; height: 100%; }
CSS
cat > "$page/assets/js/main.js" <<'JS'
// Nothing is loaded from a comment: https://elsewhere.example/why, 'photos/gone.webp'
import { asset } from './kit.js';
import {
  createRoom,
} from './room/room.js';

const LINE = 0.185; // token app.motion.line, in seconds
const TEXT = '#fff5da'; // token app.light
export const quoted = (text) => /['"`]/.test(text);
export const SCREENS = ['home', 'search'].map((name) => asset(`photos/${name}.webp`));
export const COVER = asset('photos/cover.webp');
export const first = (wide) => asset(`${wide ? 'photos/wide.webp' : 'photos/cover.webp'}`);
JS
cat > "$page/assets/js/kit.js" <<'JS'
export const asset = (path) => new URL(`../${path}`, import.meta.url).href;
JS
cat > "$page/assets/js/room/room.js" <<'JS'
import { asset } from '../kit.js';

const load = (name) => fetch(asset(`light/${name}.webp`));
async function loadLayer(name, about) {
  return [await load(name), await load(`${name}-maps`), about];
}
export const createRoom = () => [loadLayer('back', 1), loadLayer('front', 2), load('sky')];
JS
echo '<svg xmlns="http://www.w3.org/2000/svg"><g id="a"/><use href="#a"/></svg>' > "$page/assets/mark.svg"
# A second page, in a folder. No page leads to it: people come from elsewhere.
mkdir -p "$page/report" "$page/assets/js/report"
cat > "$page/report/index.html" <<'HTML'
<!DOCTYPE html>
<html lang="en">
<head>
<title>A report</title>
<link rel="canonical" href="https://andrianleah.github.io/cathode/report/">
<link rel="icon" href="../assets/mark.svg">
<link rel="stylesheet" href="../assets/css/page.css">
<script type="module" src="../assets/js/report/report.js"></script>
</head>
<body><h1>A report</h1> <a href="../">About</a></body>
</html>
HTML
cat > "$page/assets/js/report/report.js" <<'JS'
import { asset } from '../kit.js';
fetch(asset('report/words.txt'));
JS
mkdir -p "$page/assets/report"
echo words > "$page/assets/report/words.txt"
for file in share.webp assets/fonts/a.woff2 assets/photos/{words,one,two,late,home,search,cover,wide}.webp \
  assets/light/{back,back-maps,front,front-maps,sky}.webp; do
  echo "$file" > "$page/$file"
done
# The page's own tests are beside it, and aren't put online.
echo "import 'https://elsewhere.example/tests.js';" > "$page/tests/node_modules/a.js"
# FigCraft's export (variable.export, format dtcg), cut down to what the page follows.
cat > "$dir/tokens.json" <<'JSON'
{
  "app": {
    "light": { "$type": "color", "$value": { "hex": "#fff5da" } },
    "color": { "black": { "$type": "color", "$value": "{app.ink}" } },
    "ink": { "$type": "color", "$value": { "hex": "#000000" } },
    "space": { "gap": { "$type": "dimension", "$value": { "unit": "px", "value": 24.0 } } },
    "motion": { "line": { "$type": "number", "$value": 185 } }
  }
}
JSON

# A fresh copy of the page to break, in $dir/case.
fresh() { rm -rf "$dir/case" && cp -r "$dir/page" "$dir/case" && cd "$dir/case" || exit 1; }

# Runs the check on a folder (the copy's page) and prints its output (stderr too), then "exit <status>".
check() {
  local output status
  output=$(python3 scripts/check-site.py "${1:-site}" ../tokens.json 2>&1)
  status=$?
  printf '%s\nexit %s' "$output" "$status"
}

# ---- the check ----

fresh
assert_eq $'Site: OK (24 files, 0.00 MB, 6 design tokens)\nexit 0' "$(check)" "a whole site passes"

fresh
sed -i -e 's|href="assets/mark.svg"|href="https://cdn.example/mark.svg"|' \
  -e 's|<title>|<link rel="preconnect" href="//cdn.example"><title>|' site/index.html
echo '.a { background: url(//cdn.example/a.png); }' >> site/assets/css/page.css
echo 'fetch("https://count.example/visit");' >> site/assets/js/kit.js
echo '<svg><image href="http://cdn.example/b.png"/></svg>' > site/assets/photos/b.svg
echo 'new Image().src = asset("photos/b.svg");' >> site/assets/js/main.js
out=$(check)
assert_contains "$out" "FAIL site: index.html:8: loads https://cdn.example/mark.svg" "a file of another site fails"
assert_contains "$out" "FAIL site: index.html:4: loads //cdn.example" "so does one without its protocol"
assert_contains "$out" "FAIL site: assets/css/page.css:9: loads //cdn.example/a.png" "and one in a style"
assert_contains "$out" "FAIL site: assets/js/kit.js:2: loads https://count.example/visit" "and one in a script"
assert_contains "$out" "FAIL site: assets/photos/b.svg:1: loads http://cdn.example/b.png" "and one in a drawing"
assert_eq "" "$(grep -E 'elsewhere|w3\.org' <<<"$out")" "a link, a comment and an XML namespace load nothing"
assert_eq "exit 1" "$(tail -1 <<<"$out")" "a page with a problem doesn't pass"

fresh
sed -i -e 's|og:url" content="https://andrianleah.github.io/cathode/"|og:url" content="http://andrianleah.github.io/cathode/"|' \
  -e 's|cathode/share.webp|cathode/shared.webp|' site/index.html
out=$(check)
assert_contains "$out" "FAIL site: index.html:6: og:url is http://andrianleah.github.io/cathode/, which doesn't start with https://andrianleah.github.io/cathode/" \
  "the page's own address is written in one way"
assert_contains "$out" "FAIL site: index.html:7: names shared.webp, which is not there" "and names a file that exists"

fresh
rm site/assets/photos/{words,two,late,search,cover}.webp site/assets/light/{front-maps,sky}.webp site/assets/fonts/a.woff2
sed -i "s|'./kit.js'|'./kit'|" site/assets/js/main.js
mv site/assets/photos/one.webp site/assets/photos/One.webp
out=$(check)
missing() { assert_contains "$out" "FAIL site: $1: names $2, which is not there" "$3"; }
missing index.html:14 assets/photos/words.webp "a file that is missing fails when the words name it"
missing index.html:19 assets/photos/two.webp "in a srcset"
missing index.html:20 assets/photos/late.webp "in a data-src"
missing assets/css/page.css:1 assets/fonts/a.woff2 "in a style"
missing assets/js/main.js:2 assets/js/kit "in an import"
missing assets/js/main.js:10 assets/photos/search.webp "in a list of names"
missing assets/js/main.js:11 assets/photos/cover.webp "in a script"
missing assets/js/room/room.js:3 assets/light/sky.webp "in the call of a function"
missing assets/js/room/room.js:3 assets/light/front-maps.webp "and through a second one"
missing index.html:19 assets/photos/one.webp "in other letters, small or capital, it isn't the same file"

fresh
echo 'export const later = (list) => list.map((one) => asset(`photos/${one.name}.webp`));' >> site/assets/js/main.js
echo "export const night = ['back'].map(load);" >> site/assets/js/room/room.js
out=$(check)
unclear() { assert_contains "$out" "FAIL site: $1: can't tell which files $2 names" "$3"; }
unclear assets/js/main.js:13 '`photos/${one.name}.webp`' "a name that can't be followed back fails"
unclear assets/js/room/room.js:3 '`light/${name}.webp`' "so does one of a function that is handed on"

fresh
echo old > site/assets/photos/old.webp
echo "import './older.js';" > site/assets/js/old.js
echo > site/assets/js/older.js
head -c 2000000 /dev/zero > site/assets/photos/cover.webp
out=$(check)
assert_contains "$out" "FAIL site: assets/photos/old.webp: nothing the page loads names it" \
  "a file that nothing names fails"
assert_contains "$out" "FAIL site: assets/js/older.js: nothing the page loads names it" \
  "so does one that only such a file names"
assert_contains "$out" "FAIL site: index.html: weighs 2,00" "a page of 2 MB is too heavy"
assert_eq "" "$(grep 'report/index.html: weighs' <<<"$out")" "a page doesn't weigh what only another one loads"

fresh
head -c 1500000 /dev/zero > site/assets/photos/cover.webp
head -c 150000 /dev/zero > site/assets/report/words.txt
assert_eq "exit 0" "$(check | tail -1)" "each page is weighed by itself"
head -c 1990000 /dev/zero > site/assets/photos/cover.webp
assert_eq "exit 0" "$(check | tail -1)" "what the other page loads isn't added"
head -c 170000 /dev/zero > site/assets/report/words.txt
assert_contains "$(check)" "FAIL site: report/index.html: weighs 17" "the report's page is to be light on a phone"

fresh
sed -i -e 's|"../assets/mark.svg"|"assets/mark.svg"|' -e 's|"../"|"../gone/"|' site/report/index.html
sed -i "s|report/words.txt|report/word.txt|" site/assets/js/report/report.js
out=$(check)
assert_contains "$out" "FAIL site: report/index.html:6: names report/assets/mark.svg, which is not there" \
  "a page nothing leads to is read too, its files named from its folder"
assert_contains "$out" "FAIL site: report/index.html:10: names gone, which is not there" "and where it leads"
assert_contains "$out" "FAIL site: assets/js/report/report.js:2: names assets/report/word.txt, which is not there" \
  "and what its scripts load"
assert_contains "$out" "FAIL site: assets/report/words.txt: nothing the page loads names it" "a text is a file as any other"

fresh
sed -i 's|</body>|<a href="report/">Report</a></body>|' site/index.html
head -c 1990000 /dev/zero > site/assets/photos/cover.webp
head -c 90000 /dev/zero > site/assets/report/words.txt
assert_eq "exit 0" "$(check | tail -1)" "a page that is led to isn't loaded with the one that leads there"

fresh
sed -i -e 's|#000;|#010101;|' -e 's|#FFF5DAFF|#FFF5DA80|' -e 's|app.space/gap|app.space/gone|' site/assets/css/page.css
sed -i -e 's|0.185|0.2|' -e "s|'#fff5da'; //|'#fff5da';\n//|" site/assets/js/main.js
out=$(check)
assert_contains "$out" "FAIL site: assets/css/page.css:3: is #010101, and the token app.color.black is #000000" \
  "a colour that isn't its token's any more fails"
assert_contains "$out" "FAIL site: assets/css/page.css:5: is #FFF5DA80, and the token app.light is #FFF5DA" \
  "so does the second value of a line, by its second token"
assert_contains "$out" "FAIL site: assets/js/main.js:7: is 0.2, and the token app.motion.line is 0.185" \
  "and a time, in seconds"
assert_contains "$out" "FAIL site: assets/css/page.css:4: there is no token app.space/gone" \
  "and a token that doesn't exist"
assert_contains "$out" "FAIL site: assets/js/main.js:9: nothing beside the comment to compare with the token app.light" \
  "and a comment that stands alone"

fresh
sed -i -e '/token/d' site/assets/js/main.js site/assets/css/page.css
assert_contains "$(check)" "0 design tokens)" "a page that follows no token says so"

fresh
sed -i -e 's|href="#title"|href="#titel"|' -e 's|aria-controls="title"|aria-controls="title menu" id="sign"|' \
  -e 's| alt="One" width="4"||' -e 's|class="box"|class="bag"|' -e 's|</body>|<h1>Again</h1>\n</body>|' site/index.html
out=$(check)
assert_contains "$out" 'FAIL site: index.html:18: href names the id titel, which is not there' \
  "a link to an id that isn't there fails"
assert_contains "$out" 'FAIL site: index.html:21: aria-controls names the id menu, which is not there' \
  "so does a control's"
assert_contains "$out" 'FAIL site: index.html:21: the id sign is used twice (line 16 too)' "an id used twice fails"
assert_contains "$out" 'FAIL site: index.html:19: an <img> has no alt, width' \
  "a picture without its words and its size fails"
assert_contains "$out" 'FAIL site: index.html:20: an <img> has no width, height' \
  "a size may come from the styles, but it must come"
assert_contains "$out" 'FAIL site: index.html: has 2 <h1>, not one' "there is one title"

fresh
rm site/index.html
assert_eq $'FAIL site: no site/index.html\nexit 1' "$(check)" "without a page it fails"

# ---- the build ----

build() { python3 scripts/build-site.py "$@" 2>&1; }

fresh
said=$(build)
hashed=$(cd build/site && echo assets-*)
assert_eq "assets-" "$(sed -E 's/[0-9a-f]{10}$//' <<<"$hashed")" "the assets' folder carries ten digits of their hash"
assert_eq "Site: build/site ($(cd site && find index.html report share.webp assets -type f | wc -l | tr -d ' ') files, 0.00 MB)" "$said" \
  "the build says where it is and what it weighs"
assert_eq "assets-,index.html,report,share.webp," "$(ls build/site | sed 's/-.*/-/' | tr '\n' ',')" \
  "only the pages are built, without their tests"
assert_eq "Site: OK (24 files, 0.00 MB, 6 design tokens)" "$(check build/site | head -1)" \
  "the built page is as whole as its source"
built=$(<build/site/index.html)
assert_eq "" "$(grep -E '["( ]assets/' <<<"$built")" "every address leads to the hashed folder"
assert_contains "$built" 'content="https://andrianleah.github.io/cathode/share.webp"' \
  "an address written in full stays as it is"
assert_eq "<link rel=\"modulepreload\" href=\"$hashed/js/kit.js\">
<link rel=\"modulepreload\" href=\"$hashed/js/room/room.js\">
</head>" "$(grep -B 2 '</head>' <<<"$built")" "every module that main.js reaches is asked for ahead"
built=$(<build/site/report/index.html)
assert_eq "" "$(grep -E '["( ](\.\./)*assets/' <<<"$built")" "so do those of a page in a folder"
assert_contains "$built" "href=\"../$hashed/css/page.css\"" "each from where it stands"
assert_eq "<link rel=\"modulepreload\" href=\"../$hashed/js/kit.js\">
</head>" "$(grep -B 1 '</head>' <<<"$built")" "and it asks ahead for its own modules only"

build again > /dev/null
assert_eq "" "$(diff -r build/site again)" "the same page is built the same"
echo old > again/old.webp
build again > /dev/null
assert_eq "" "$(diff -r build/site again)" "what a build before left is gone"
printf x >> site/assets/photos/cover.webp
build again > /dev/null
assert_eq "assets-" "$(cd again && echo assets-* | grep -vxF "$hashed" | sed 's/-.*/-/')" \
  "one byte more changes the folder's name"
mv site/assets/photos/cover.webp site/assets/photos/caver.webp
before=$(cd again && echo assets-*)
build again > /dev/null
assert_eq "assets-" "$(cd again && echo assets-* | grep -vxF "$before" | sed 's/-.*/-/')" "so does another name"

mkdir -p notes && echo mine > notes/mine.txt
assert_contains "$(build notes)" "FAIL site: notes is not empty and holds no index.html" \
  "a folder that isn't a page is refused"
assert_eq "mine" "$(<notes/mine.txt)" "and left as it is"
assert_contains "$(build site; build site/assets; build .)" "FAIL site: site is the page's source" \
  "so is the page's own folder"
assert_eq "yes" "$([ -f site/index.html ] && [ -f site/assets/mark.svg ] && echo yes)" "which is left as it is too"
rm site/share.webp
assert_contains "$(build again)" "FAIL site: no share.webp in site" \
  "without the picture for shared links nothing is built"
assert_eq "yes" "$([ -f again/index.html ] && echo yes)" "and the build before stays"
