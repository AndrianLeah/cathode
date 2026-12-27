// What the tests of the report's page share: reports, packed into their links as the app packs them, and the page.
import { readFileSync } from 'node:fs';
import { deflateRawSync } from 'node:zlib';
import { expect, test as base } from './landing.mjs';

export { expect };

const read = (path) => readFileSync(new URL(path, import.meta.url));

/** The same examples that the app's own tests pack, each with its link. */
export const REPORTS = JSON.parse(read('./reports.json')).map(({ name, report, link }) => ({
  name,
  facts: report.slice(0, report.includes('') ? report.indexOf('') : undefined),
  lines: report.includes('') ? report.slice(report.indexOf('') + 1) : [],
  digits: link.split('#')[1],
}));
export const named = (name) => REPORTS.find((report) => report.name === name);
export const CRASH = named('a crash while a list is laid out');
export const NO_CRASH = named('no crash');

const WORDS = read('../assets/report/words-1.txt');

/** Packs a report's text as the app does: what comes after the # of its link. */
export function pack(text, version = 1) {
  const packed = Buffer.concat([Buffer.from([version]), deflateRawSync(text, { level: 9, dictionary: WORDS })]);
  return BigInt(`0x${packed.toString('hex')}`).toString();
}

/** A fact as the page shows it: its name and what it says. */
export const factOf = (line) => (line.startsWith('Cathode ') ? ['Cathode', line.slice(8)] : line.split(/: (.*)/s).slice(0, 2));

function createReport(page) {
  const button = (name) => page.getByRole('button', { name, exact: true });
  return {
    title: page.getByRole('heading', { level: 1 }),
    lead: page.locator('.lead'),
    brand: page.getByRole('link', { name: 'Cathode', exact: true }),
    about: page.getByRole('link', { name: 'About Cathode' }),
    field: page.locator('#written'),
    issue: page.getByRole('link', { name: 'Open a GitHub issue' }),
    note: page.getByText('GitHub is public, and you need an account there.'),
    share: button('Share'),
    copy: button('Copy'),
    copied: button('Copied'),
    heading: page.getByRole('heading', { level: 2 }),
    card: page.locator('.card'),
    lines: page.locator('.lines'),
    more: page.locator('.more'),
    refused: page.getByText('This browser doesn’t let the page copy. The report is selected: copy it by hand.'),

    /** The facts as they show, each as its name and what it says. */
    facts: () => page.locator('.card dt').evaluateAll((names) => names.map((name) => [
      name.textContent, name.nextElementSibling.textContent,
    ])),
    /** The lines, also those that a phone shows only when it is asked to. */
    said: async () => (await page.locator('.lines').textContent()).split('\n'),
    /** The room that the bar to move them sideways takes: none where they fit, or where bars lie over the page. */
    bar: () => page.locator('.lines').evaluate((lines) => lines.offsetHeight - lines.clientHeight),

    /** Opens the page anew with what comes after the #, and waits until it has read it. */
    async open(digits) {
      // From one report to another the page would stay, and still show the one before for a moment.
      await page.goto('about:blank');
      await page.goto(`./report/#${digits}`);
      await expect(page.locator('main')).toHaveAttribute('data-shows', /./);
    },

    /** What the form on GitHub would open with. */
    async form() {
      const address = new URL(await page.locator('.issue').getAttribute('href'));
      return {
        at: address.origin + address.pathname,
        title: address.searchParams.get('title'),
        body: address.searchParams.get('body'),
        length: encodeURIComponent(address.href).length,
      };
    },

    /** From now on the browser lets the page copy nothing, in any way. */
    keepsClipboard: () => page.evaluate(() => {
      navigator.clipboard.writeText = () => Promise.reject(new DOMException('no', 'NotAllowedError'));
      document.execCommand = () => false;
    }),
    /** What is chosen on the page, to be copied by hand. */
    chosen: () => page.evaluate(() => {
      const { value, selectionStart, selectionEnd } = document.activeElement;
      return value.slice(selectionStart, selectionEnd);
    }),
    byHand: page.locator('.by-hand'),

    /** What the page has copied and shared so far. See `test`: nothing gets to the computer's own clipboard. */
    given: () => page.evaluate(() => window.given),
  };
}

export const test = base.extend({
  report: async ({ page }, use) => use(createReport(page)),

  /** Whether the browser can share. */
  shares: [true, { option: true }],

  // the clipboard and the phone's list of apps, which only write down what they get
  hands: [async ({ page, shares }, use) => {
    await page.addInitScript((can) => {
      window.given = { copied: [], shared: [] };
      const set = (name, value) => Object.defineProperty(Navigator.prototype, name, { value, configurable: true });
      set('clipboard', { writeText: async (text) => { window.given.copied.push(text); } });
      if (can) set('share', async (what) => { window.given.shared.push(what); });
      else delete Navigator.prototype.share;
    }, shares);
    await use();
  }, { auto: true }],
});
