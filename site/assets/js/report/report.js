// The page of a report: shows what the link has, and helps to send it. Nothing goes anywhere but by the visitor's hand.
import { TEXTS, languageFor } from './texts.js';
import { canUnpack, unpack } from './unpack.js';

const find = (selector) => document.querySelector(selector);

const main = find('main');
const title = find('h1');
const lead = find('.lead');
const label = find('label');
const field = find('textarea');
const issue = find('.issue');
const share = find('.share');
const copy = find('.copy');
const lines = find('.lines');
const more = find('.more');
const status = find('[role="status"]');
const byHand = find('.by-hand'); // shows only where this browser keeps the clipboard from the page

const FORM = issue.href;
// GitHub writes the address of its form once more into that of its sign-in page. Tried in a browser on 2026-12-27, 5,800
// characters came through and 6,000 gave only an error: they count together with what else a browser sends, such as cookies.
const LONGEST_ADDRESS = 5000;
const LONGEST_TITLE = 80;
const FIRST_LINES = 3;
const SAYS_COPIED = 3000; // milliseconds

const language = languageFor(navigator.languages || [navigator.language]);
const words = TEXTS[language];
const NAMES = {
  Cathode: 'Cathode', TV: words.tv, Memory: words.memory, Page: words.page, When: words.when, 'Last time': words.lastTime,
};

let report = null;
let copied = 0; // the timer that takes "Copied" back

// ---- what is sent, always in English but for what was written ----

const written = () => field.value.trim();
const isCrash = () => report.lines.length > 0;

/** What was written, then the report, between marks that keep its lines apart on GitHub and in many chats. */
function whole() {
  const facts = report.facts.map(([name, said]) => (name === 'Cathode' ? `${name} ${said}` : `${name}: ${said}`));
  return [
    ...(written() ? [written(), ''] : []), '```', ...facts, ...(isCrash() ? ['', ...report.lines] : []), '```',
  ].join('\n');
}

function titleOfIssue() {
  if (isCrash()) return `Crash: ${report.lines[0].split(':')[0]} in Cathode ${report.facts[0][1]}`;
  const letters = [...written().split('\n')[0]];
  if (letters.length <= LONGEST_TITLE) return letters.join('');
  return `${letters.slice(0, LONGEST_TITLE - 1).join('').replace(/\s+\S*$/, '')}…`;
}

const addressOf = (body) => `${FORM}?title=${encodeURIComponent(titleOfIssue())}&body=${encodeURIComponent(body)}`;

/** Gives the link to GitHub its address, and says whether all of the report is in it. */
function addressIssue() {
  const address = addressOf(whole());
  const fits = encodeURIComponent(address).length <= LONGEST_ADDRESS;
  issue.href = fits ? address : addressOf(words.paste);
  return fits;
}

// ---- the ways to send it ----

/** Without a crash there is nothing to send until something is written. */
function asksFirst() {
  if (isCrash() || written()) return false;
  field.focus();
  return true;
}

async function toClipboard(text) {
  try {
    await navigator.clipboard.writeText(text);
    return true;
  } catch (error) {
    return asChosen(text);
  }
}

/** The browser inside another app often keeps the clipboard from a page, but not from who copies what is chosen. */
function asChosen(text) {
  const { activeElement } = document;
  const holder = document.createElement('textarea');
  holder.className = 'for-readers';
  holder.readOnly = true; // or a phone would bring up its keyboard
  holder.value = text;
  document.body.append(holder);
  holder.select();
  const done = document.execCommand('copy');
  holder.remove();
  if (activeElement) activeElement.focus();
  return done;
}

function sayCopied(is) {
  clearTimeout(copied);
  copy.classList.toggle('done', is);
  status.classList.add('for-readers');
  status.textContent = is ? words.copied : '';
  if (is) copied = setTimeout(sayCopied, SAYS_COPIED, false);
}

/** Copies what is sent; where the browser doesn't let it, all of it is there and chosen, to be copied by hand. */
async function copyAll() {
  const text = whole();
  putAway();
  if (await toClipboard(text)) return true;
  status.classList.remove('for-readers');
  status.textContent = words.refused;
  byHand.value = text;
  byHand.hidden = false;
  byHand.select();
  return false;
}

/** What was to be copied by hand is no longer what is sent, or needn't be. */
function putAway() {
  byHand.hidden = true;
  sayCopied(false);
}

issue.addEventListener('click', async (event) => {
  if (asksFirst()) {
    event.preventDefault();
  } else if (!addressIssue() && byHand.hidden) { // once it shows, it has been copied by hand, and the form opens
    event.preventDefault();
    if (await copyAll()) location.assign(issue.href);
  }
});

copy.addEventListener('click', async () => {
  if (!asksFirst() && await copyAll()) sayCopied(true);
});

share.hidden = !navigator.share;
share.addEventListener('click', () => {
  if (!asksFirst()) navigator.share({ text: whole() }).catch(() => {}); // it can be left without choosing an app
});

field.addEventListener('input', () => {
  putAway();
  addressIssue();
});

more.addEventListener('click', () => showLines(!lines.classList.contains('all')));

// ---- what shows ----

function showLines(all) {
  lines.classList.toggle('all', all);
  more.setAttribute('aria-expanded', all);
  more.textContent = all ? words.less : words.all.replace('{count}', report.lines.length);
}

/**
 * Each sentence that has a line of its own is one, so that its lines come out about as long as each other. A browser that is
 * too old for a report gets here too.
 */
function showLead(text) {
  lead.textContent = '';
  for (const sentence of text.split('\n')) {
    const line = document.createElement('span');
    line.textContent = sentence;
    lead.append(line, ' ');
  }
}

function showReport() {
  const crash = isCrash();
  title.textContent = crash ? words.crash : words.problem;
  showLead(crash ? words.crashLead : words.problemLead);
  label.textContent = crash ? words.doing : words.wrong;
  field.placeholder = crash ? words.doingHint : words.wrongHint;
  find('.says dl').replaceChildren(...report.facts.flatMap(([name, said]) => {
    const [term, fact] = [document.createElement('dt'), document.createElement('dd')];
    term.textContent = NAMES[name];
    fact.textContent = said;
    return [term, fact];
  }));
  find('hr').hidden = lines.hidden = !crash;
  more.hidden = report.lines.length <= FIRST_LINES;
  find('.first').textContent = report.lines.slice(0, FIRST_LINES).join('\n');
  find('.rest').textContent = report.lines.slice(FIRST_LINES).map((line) => `\n${line}`).join('');
  showLines(false);
  putAway();
  addressIssue();
  main.dataset.shows = crash ? 'crash' : 'problem';
}

function showNothing(why) {
  title.textContent = words.none;
  showLead(why);
  main.dataset.shows = 'nothing';
}

async function show() {
  const { hash } = location;
  let found = null;
  let why = words.tooOld;
  if (canUnpack()) {
    main.dataset.shows = main.dataset.shows || ''; // from here on the page says what it is by itself, however long that takes
    try {
      found = await unpack(hash);
      why = words.noneLead;
    } catch (error) {
      why = words.notLoaded;
    }
  }
  if (hash !== location.hash) return; // another link came meanwhile
  report = found;
  if (report) showReport();
  else showNothing(why);
  document.title = `${title.textContent} · Cathode`;
}

document.documentElement.lang = language;
find('.about').textContent = words.about;
issue.textContent = words.issue;
share.textContent = words.share;
find('.copy .before').textContent = words.copy;
find('.copy .after').textContent = words.copied;
find('.note').textContent = words.note;
find('h2').textContent = words.says;
lines.setAttribute('aria-label', words.lines);
byHand.setAttribute('aria-label', words.says);

addEventListener('hashchange', show);
show();
