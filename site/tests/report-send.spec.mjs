// How a report leaves the page: in GitHub's form, in another app of the phone, or copied. Nothing goes by itself.
import { REPOSITORY } from './landing.mjs';
import { CRASH, NO_CRASH, expect, named, pack, test } from './report.mjs';

const DOING = 'I was going down through the rows of Home.';
const sent = ({ facts, lines }, written = '') => [
  ...(written ? [written, ''] : []), '```', ...facts, ...(lines.length ? ['', ...lines] : []), '```',
].join('\n');

// GitHub writes the address once more into that of its sign-in page. Tried in a browser on 2026-12-27: 5,800 characters
// came through, 6,000 gave only an error. They count together with what else a browser sends, such as cookies.
const LONGEST = 5_000;
const LONG = { facts: CRASH.facts, lines: ['java.lang.Error', ...Array.from({ length: 180 }, (_, i) => `at com.example.Card${i}.draw:${i}`)] };
const longLink = pack([...LONG.facts, '', ...LONG.lines].join('\n'));

test.describe('a GitHub issue', () => {
  test('opens with a title and the report', async ({ report }) => {
    await report.open(CRASH.digits);
    const form = await report.form();
    expect(form.at).toBe(`${REPOSITORY}/issues/new`);
    expect(form.title).toBe('Crash: java.lang.IllegalStateException in Cathode 0.3.0');
    expect(form.body).toBe(sent(CRASH));
  });

  test('has what was written first', async ({ report }) => {
    await report.open(CRASH.digits);
    await report.field.fill(`  ${DOING}\n`);
    expect((await report.form()).body).toBe(sent(CRASH, DOING));
    await report.field.fill('');
    expect((await report.form()).body).toBe(sent(CRASH));
  });

  test('says in its title where in native code it was, and nothing of the message', async ({ report }) => {
    await report.open(named('an error in native code').digits);
    expect((await report.form()).title).toBe('Crash: SIGABRT in Cathode 0.3.0');
  });

  test('without a crash has as its title the first line of what was written', async ({ report }) => {
    await report.open(NO_CRASH.digits);
    await report.field.fill('The captions are too low\nIn every video.');
    let form = await report.form();
    expect(form.title).toBe('The captions are too low');
    expect(form.body).toBe(sent(NO_CRASH, 'The captions are too low\nIn every video.'));
    await report.field.fill('word '.repeat(40));
    form = await report.form();
    expect(form.title.length).toBeLessThanOrEqual(80);
    expect(form.title).toMatch(/word…$/);
  });

  test('keeps every sign of what was written', async ({ report }) => {
    const signs = 'a+b & c=d # 100% "quoted" <b> $1, ça va? 日本語 🎬 /:/';
    await report.open(CRASH.digits);
    await report.field.fill(signs);
    expect((await report.form()).body).toBe(sent(CRASH, signs));
    expect(await report.given()).toEqual({ copied: [], shared: [] });
  });
});

test.describe('a report longer than an address may be', () => {
  test.use({ broken: /^elsewhere: https:\/\/github\.com\/AndrianLeah\/cathode\/issues\/new\?/ });

  test('is copied, and the form says to paste it', async ({ page, report }) => {
    await page.route('https://github.com/**', (route) => route.fulfill({ contentType: 'text/html', body: '<title>The form</title>' }));
    await report.open(longLink);
    await report.field.fill(DOING);
    const form = await report.form();
    expect(form.title).toBe('Crash: java.lang.Error in Cathode 0.3.0');
    expect(form.body).toBe('Paste the report here.');

    // what was copied is told to the test, since the page is left at once
    const copied = new Promise((then) => { page.exposeFunction('tell', then); });
    await page.evaluate(() => { navigator.clipboard.writeText = async (text) => window.tell(text); });
    await report.issue.click();
    expect(await copied).toBe(sent(LONG, DOING));
    await expect(page).toHaveTitle('The form');
  });

  test('is one whose address GitHub would refuse, and no other', async ({ report }) => {
    let last = 0;
    for (let lines = 40; lines <= 180; lines += 20) {
      const part = { facts: LONG.facts, lines: LONG.lines.slice(0, lines) };
      await report.open(pack([...part.facts, '', ...part.lines].join('\n')));
      const form = await report.form();
      expect(form.length).toBeLessThanOrEqual(LONGEST);
      if (form.body.startsWith('Paste')) break;
      expect(form.body).toBe(sent(part));
      last = form.length;
    }
    expect(last, 'the longest that went in the address').toBeGreaterThan(3_800);
  });

  test('is there to be copied by hand when it cannot be, and then the form opens', async ({ page, report }) => {
    await page.route('https://github.com/**', (route) => route.fulfill({ contentType: 'text/html', body: '<title>The form</title>' }));
    await report.open(longLink);
    await report.field.fill(DOING);
    await report.keepsClipboard();
    await report.issue.click();
    await expect(report.refused).toBeVisible();
    expect(await report.chosen()).toBe(sent(LONG, DOING));
    await expect(page).toHaveURL(/\/report\/#/);

    await report.issue.click();
    await expect(page).toHaveTitle('The form');
  });
});

test.describe('Copy', () => {
  test('copies the report, says so, and is itself again after a while', async ({ page, report }) => {
    await page.clock.install();
    await report.open(CRASH.digits);
    await report.field.fill(DOING);
    await report.copy.click();
    await expect(report.copied).toBeVisible();
    await expect(page.getByRole('status')).toHaveText('Copied');
    expect((await report.given()).copied).toEqual([sent(CRASH, DOING)]);
    await page.clock.runFor(2_000);
    await expect(report.copied).toBeVisible();
    await page.clock.runFor(2_000);
    await expect(report.copy).toBeVisible();
    await expect(page.getByRole('status')).toHaveText('');
  });

  test('keeps its place while it says so', async ({ report }) => {
    await report.open(CRASH.digits);
    const before = await report.copy.boundingBox();
    await report.copy.click();
    expect(await report.copied.boundingBox()).toEqual(before);
  });

  test('works where a page may not use the clipboard, as in the browser inside another app', async ({ page, report }) => {
    await report.open(CRASH.digits);
    await page.evaluate(() => {
      navigator.clipboard.writeText = () => Promise.reject(new DOMException('no', 'NotAllowedError'));
      document.execCommand = (what) => {
        const { value, selectionStart, selectionEnd } = document.activeElement;
        window.given.copied.push(`${what}: ${value.slice(selectionStart, selectionEnd)}`);
        return true;
      };
    });
    await report.copy.click();
    await expect(report.copied).toBeVisible();
    expect((await report.given()).copied).toEqual([`copy: ${sent(CRASH)}`]);
    await expect(page.locator('textarea.for-readers')).toHaveCount(0);
  });

  test('says when it could not, and has all that is sent chosen', async ({ page, report }) => {
    await report.open(CRASH.digits);
    await report.field.fill(DOING);
    await expect(report.refused).toHaveCount(0);
    await report.keepsClipboard();
    await report.copy.click();
    await expect(report.copied).toHaveCount(0);
    await expect(report.refused).toBeVisible();
    expect(await report.chosen()).toBe(sent(CRASH, DOING));
    await expect(page).toHaveURL(/\/report\/#/);
  });

  test('takes that away once it is no longer what is sent, or could be copied after all', async ({ page, report }) => {
    await report.open(CRASH.digits);
    await expect(report.byHand).toBeHidden();
    await report.keepsClipboard();
    await report.copy.click();
    await expect(report.byHand).toBeVisible();
    await report.field.fill(DOING);
    await expect(report.byHand).toBeHidden();
    await expect(report.refused).toHaveCount(0);

    await report.copy.click();
    await expect(report.byHand).toBeVisible();
    await page.evaluate(() => { navigator.clipboard.writeText = async () => {}; });
    await report.copy.click();
    await expect(report.copied).toBeVisible();
    await expect(report.byHand).toBeHidden();
  });
});

test.describe('Share', () => {
  test('gives the same text to the phone', async ({ report }) => {
    await report.open(CRASH.digits);
    await report.field.fill(DOING);
    await report.share.click();
    expect((await report.given()).shared).toEqual([{ text: sent(CRASH, DOING) }]);
  });

  test('may be left without sharing', async ({ page, report }) => {
    await report.open(CRASH.digits);
    await page.evaluate(() => {
      navigator.share = () => Promise.reject(new DOMException('left', 'AbortError'));
    });
    await report.share.click();
    await expect(report.share).toBeVisible();
  });

  test.describe('in a browser that cannot', () => {
    test.use({ shares: false });
    test('is not there', async ({ report }) => {
      await report.open(CRASH.digits);
      await expect(report.share).toBeHidden();
      await expect(report.copy).toBeVisible();
    });
  });
});

test('without a crash nothing goes until something is written: the buttons lead to the field', async ({ page, report }) => {
  await report.open(NO_CRASH.digits);
  for (const button of [report.issue, report.share, report.copy]) {
    await button.click();
    await expect(report.field).toBeFocused();
    await report.field.blur();
  }
  await report.field.fill('   ');
  await report.copy.click();
  await expect(report.field).toBeFocused();
  await expect(page).toHaveURL(/\/report\/#/);
  expect(await report.given()).toEqual({ copied: [], shared: [] });

  await report.field.fill('No sound');
  await report.copy.click();
  expect((await report.given()).copied).toEqual([sent(NO_CRASH, 'No sound')]);
});

test('nothing is asked of the network after the page is there, and nothing is kept', async ({ page, context, report }) => {
  await report.open(CRASH.digits);
  await page.waitForLoadState('networkidle');
  const asked = [];
  context.on('request', (request) => asked.push(request.url()));
  await report.field.fill(DOING);
  await report.copy.click();
  await expect(report.copied).toBeVisible();
  await report.share.click();
  expect(asked).toEqual([]);
  const state = await context.storageState({ indexedDB: true });
  expect(state).toEqual({ cookies: [], origins: [] });
});
