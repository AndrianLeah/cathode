// Reads the report that a link has after its #. The app wrote it there (ReportLinks.kt in :core:report): a version, then
// the text, packed with a list of words that both have, all of it as one number. Anybody can write a link, so only what
// looks like a report comes out of it.

/** The words of each version. A list never changes after its release: links that were made with it are still read. */
const WORDS = { 1: '../../report/words-1.txt' };

// More digits than any code on a TV can hold.
const MOST_DIGITS = 3000;

const MOST_LINES = 201; // two hundred, and the one that says how many are left out
const LONGEST_LINE = 200;
const LONGEST_FACT = 80;
const FACTS = ['TV', 'Memory', 'Page', 'When', 'Last time'];

// What a line of an error can be: what broke, what that was wrapped in, a place in code, one in native code, what is left out.
const LINES = [
  /^(?:wrapped in )?[\w$-]+(?:\.[\w$-]+)+(?:: .+)?$/,
  /^(?:SIG[A-Z]+|Signal \d+|Not answering|Closed for lack of memory)$/,
  /^at [\w$-]+(?:\.[\w$<>-]+)+(?::(?:\d+|native))?$/,
  /^at (?:\[vdso\]|an unknown place|(?:app_process|linker)\d*|dalvik-(?:zygote-)?jit-code-cache|[\w+-]+\.[\w.+-]+) \S/,
  /^… \d+ more lines?$/,
];

/** Whether this browser can unpack one: Chrome since 103, Safari since 16.4 and Firefox since 113 can. */
export function canUnpack() {
  try {
    return Boolean(new DecompressionStream('deflate-raw'));
  } catch (error) {
    return false;
  }
}

/**
 * The facts, each as its name and what it says, and the lines of the error; null when the link has no whole report. Fails
 * when the words don't come, which is not the link's fault.
 */
export async function unpack(hash) {
  const digits = (/^#(?:%23)?(\d+)/.exec(hash) || [])[1]; // an app that finds a link in a text may add the text's full stop
  if (!digits || digits.length > MOST_DIGITS) return null;
  const packed = bytesOf(digits);
  const words = WORDS[packed[0]];
  if (!words) return null;
  const answer = await fetch(new URL(words, import.meta.url));
  if (!answer.ok) throw new Error(`${words}: ${answer.status}`);
  const list = new Uint8Array(await answer.arrayBuffer());
  try {
    return read(await textOf(packed.subarray(1), list));
  } catch (error) {
    return null; // it was cut, or isn't one
  }
}

function bytesOf(digits) {
  const hex = BigInt(digits).toString(16);
  const pairs = hex.padStart(hex.length + (hex.length % 2), '0').match(/../g);
  return Uint8Array.from(pairs, (pair) => parseInt(pair, 16));
}

/**
 * A browser can't be given the words the packing refers back to. So they come first in what it unpacks, as a block that
 * isn't packed, and are cut off from what comes out.
 */
async function textOf(packed, words) {
  const block = new Uint8Array(5);
  const size = new DataView(block.buffer);
  size.setUint16(1, words.length, true);
  size.setUint16(3, ~words.length, true);
  const whole = new Blob([block, words, packed]).stream().pipeThrough(new DecompressionStream('deflate-raw'));
  const text = await new Response(whole).arrayBuffer();
  return new TextDecoder('utf-8', { fatal: true }).decode(text.slice(words.length));
}

function read(text) {
  const all = text.split('\n').map((line) => line.replace(/\p{C}/gu, '').trim());
  const version = (/^Cathode (\S.*)$/.exec(all[0]) || [])[1];
  if (!version) return null;
  const end = all.includes('') ? all.indexOf('') : all.length;
  const facts = [['Cathode', short(version, LONGEST_FACT)]];
  for (const name of FACTS) {
    const said = all.slice(1, end).find((line) => line.startsWith(`${name}: `));
    if (said) facts.push([name, short(said.slice(name.length + 2), LONGEST_FACT)]);
  }
  const lines = all.slice(end + 1)
    .map((line) => short(line, LONGEST_LINE))
    .filter((line) => LINES.some((shape) => shape.test(line)))
    .slice(0, MOST_LINES);
  return { facts, lines };
}

/** The first letters of a text, none of them cut in two. */
const short = (text, letters) => [...text].slice(0, letters).join('');
