// Links as they arrive: whole, damaged on their way, of another version, or written by somebody else.
import { CRASH, NO_CRASH, expect, factOf, pack, test } from './report.mjs';

const FACTS = NO_CRASH.facts;
const whole = (...lines) => pack([...FACTS, '', ...lines].join('\n'));

async function expectNoReport(report) {
  await expect(report.title).toHaveText('No report here');
  await expect(report.lead).toHaveText('This link came without its report. Scan the code on the TV again, or ask for the whole link.');
  await expect(report.about).toBeVisible();
  await expect(report.field).toBeHidden();
  await expect(report.card).toBeHidden();
}

test.describe('no report here', () => {
  const { digits } = CRASH;
  const links = {
    'nothing after the #': '',
    'a cut link': digits.slice(0, -40),
    'one that lost its last digit': digits.slice(0, -1),
    'one that lost its first': digits.slice(1),
    'words instead of digits': 'install',
    'a later version': pack(CRASH.facts.join('\n'), 2),
    'a hundred thousand digits': '1'.repeat(100_000),
    'a text that is not a report': pack('Hello, this is not a report'),
    'a report of nothing': pack(''),
  };
  for (const [what, hash] of Object.entries(links)) {
    test(what, async ({ report }) => {
      await report.open(hash);
      await expectNoReport(report);
    });
  }

  test('leads to the page about Cathode', async ({ page, report, landing }) => {
    await report.open('');
    await report.about.click();
    await expect(landing.root).toHaveAttribute('data-part', 'top');
    await expect(page).toHaveURL(/\/cathode\/$/);
  });
});

test.describe('a whole link with something at its end is read', () => {
  for (const after of ['.', ')', '>', ',', '%20', '*_', '”']) {
    test(`"${after}"`, async ({ report }) => {
      await report.open(CRASH.digits + after);
      await expect(report.title).toHaveText('Crash report');
      expect(await report.said()).toEqual(CRASH.lines);
    });
  }

  test('and one whose # was written twice, the second as %23', async ({ report }) => {
    await report.open(`%23${CRASH.digits}`);
    await expect(report.title).toHaveText('Crash report');
  });
});

test.describe('a # written as %23', () => {
  test.use({ broken: /^404|console: Failed to load resource/ }); // GitHub's answer to an address it has no file for

  test('leads to the report all the same', async ({ page, report }) => {
    await page.goto(`./report/%23${CRASH.digits}`);
    await expect(report.title).toHaveText('Crash report');
    expect(await report.said()).toEqual(CRASH.lines);
  });

  test('and any other address without a page leads to the page about Cathode', async ({ page, landing }) => {
    await page.goto('./nothing/here');
    await expect(landing.root).toHaveAttribute('data-part', 'top');
    await expect(page).toHaveURL(/\/cathode\/$/);
  });
});

test('another link in the same tab is read too', async ({ page, report }) => {
  await report.open(CRASH.digits);
  await expect(report.title).toHaveText('Crash report');
  await page.evaluate((digits) => { location.hash = digits; }, NO_CRASH.digits);
  await expect(report.title).toHaveText('Report a problem');
  expect(await report.facts()).toEqual(NO_CRASH.facts.map(factOf));
});

test.describe('a link that somebody else wrote', () => {
  test('is only ever text', async ({ page, report }) => {
    await page.exposeFunction('gotIn', () => { throw new Error('the page ran what a link brought'); });
    const markup = '<img src=x onerror=gotIn()>';
    await report.open(pack([
      'Cathode 0.3.0', `TV: ${markup}`, '', `java.lang.Error: ${markup}`, `at com.example.A.b(${markup})`, 'at com.example.A.b:1',
    ].join('\n')));
    expect(await report.facts()).toEqual([['Cathode', '0.3.0'], ['TV', markup]]);
    expect(await report.said()).toEqual([`java.lang.Error: ${markup}`, 'at com.example.A.b:1']);
    await expect(page.locator('.card img')).toHaveCount(0);
  });

  test('brings only the facts the page knows, each once and short', async ({ report }) => {
    await report.open(pack([
      'Cathode 0.3.0', 'Call: +1 555 0100', 'TV: one', 'TV: two', `Page: ${'a'.repeat(300)}`, 'Free money', 'When: \u202Eback\u0007wards',
    ].join('\n')));
    expect(await report.facts()).toEqual([
      ['Cathode', '0.3.0'], ['TV', 'one'], ['Page', 'a'.repeat(80)], ['When', 'backwards'],
    ]);
  });

  test('brings only lines that look like lines', async ({ report }) => {
    await report.open(whole(
      'java.lang.IllegalStateException', 'Your TV has a virus, call +1 555 0100', 'at com.example.Card.draw:12',
      'at the shop, ask for Bob', 'see https://elsewhere.example/', 'at com.example.Row.<init>',
    ));
    expect(await report.said()).toEqual([
      'java.lang.IllegalStateException', 'at com.example.Card.draw:12', 'at com.example.Row.<init>',
    ]);
  });

  test('and no more than two hundred, none longer than two hundred letters', async ({ report }) => {
    await report.open(whole('java.lang.Error', ...Array(900).fill(`at com.example.${'a'.repeat(400)}.b:1`)));
    const said = await report.said();
    expect(said.length).toBeLessThanOrEqual(201);
    expect(Math.max(...said.map((line) => line.length))).toBeLessThanOrEqual(200);
  });
});

test('every kind of line the app writes looks like one', async ({ report }) => {
  const lines = [
    'java.lang.ClassCastException: a.b.C cannot be cast to a.b.D',
    'at androidx.compose.foundation.layout.PaddingNode.measure-3p2s80s:414',
    'at -$$Lambda$Card$1a2B.run:4',
    'at R8$$SyntheticClass.a:1',
    'at java.lang.reflect.Method.invoke:native',
    'at com.example.Row.<clinit>',
    'at Main.main',
    'wrapped in java.lang.RuntimeException: length=3; index=3',
    'SIGSEGV', 'SIGSYS', 'Signal 35', 'Not answering', 'Closed for lack of memory',
    'at libX.so name+63',
    'at libX.so 0001f3c2',
    'at libart.so art::ArtMethod::Invoke(art::Thread*, unsigned int*, unsigned int, art::JValue*, char const*)+254',
    'at boot-framework.oat android.os.MessageQueue.nativePollOnce [DEDUPED]+162',
    'at base.apk 00a1b2c3',
    'at classes21.dex androidx.compose.ui.platform.AndroidUiDispatcher.access$performFrameDispatch',
    'at app_process32 _start+97',
    'at linker64 __dl__ZN6soinfo17call_constructorsEv+4',
    'at [vdso] __kernel_vsyscall+9',
    'at an unknown place 00000004',
    'at dalvik-jit-code-cache com.example.Card.draw+100',
    'at dalvik-zygote-jit-code-cache 0001a2b4',
    '… 1 more line',
    '… 825 more lines',
  ];
  await report.open(whole(...lines));
  expect(await report.said()).toEqual(lines);
});

test.describe('on a slow connection', () => {
  for (const [what, file] of [['its scripts', '**/report/report.js'], ['the words it unpacks with', '**/words-1.txt']]) {
    test(`it says nothing until ${what} are there`, async ({ page, report }) => {
      let come;
      const slow = new Promise((then) => { come = then; });
      await page.route(file, async (route) => {
        await slow;
        await route.continue();
      });
      await page.goto(`./report/#${CRASH.digits}`, { waitUntil: 'commit' });
      await expect(report.brand).toBeVisible();
      await page.waitForTimeout(1500);
      await expect(page.locator('h1')).toBeHidden();
      come();
      await expect(report.title).toHaveText('Crash report');
      await expect(report.title).toBeVisible();
    });
  }
});

test.describe('when the words it unpacks with do not come', () => {
  test.use({ broken: /words-1\.txt|console: Failed to load resource/ });

  test('it does not blame the link, and reads it once they do', async ({ page, report }) => {
    await page.route('**/words-1.txt', (route) => route.abort());
    await report.open(CRASH.digits);
    await expect(report.title).toHaveText('No report here');
    await expect(report.lead).toHaveText('This page did not load completely. Check the connection, then reload it.');
    await page.unroute('**/words-1.txt');
    await page.reload();
    await expect(report.title).toHaveText('Crash report');
  });
});

test.describe('in a browser that cannot unpack a report', () => {
  test('it says so in the same place', async ({ page, report }) => {
    await page.addInitScript(() => { delete window.DecompressionStream; });
    await report.open(CRASH.digits);
    await expect(report.title).toHaveText('No report here');
    await expect(report.lead).toHaveText('This browser is too old to read the report. Open the link in another one.');
    await expect(report.about).toBeVisible();
    await expect(report.field).toBeHidden();
  });

  test('so does one that knows it by name, but not this way of packing', async ({ page, report }) => {
    await page.addInitScript(() => {
      const Whole = window.DecompressionStream;
      window.DecompressionStream = class {
        constructor(format) {
          if (format !== 'gzip') throw new TypeError(`Unsupported format ${format}`);
          return new Whole(format);
        }
      };
    });
    await report.open(CRASH.digits);
    await expect(report.lead).toHaveText(/^This browser is too old/);
  });

  test('and one from 2020, which lacks more than that, at once and in its language', async ({ page, report }) => {
    await page.addInitScript(() => {
      delete window.DecompressionStream;
      delete Element.prototype.replaceChildren;
      Object.defineProperty(Navigator.prototype, 'languages', { value: ['it-IT'] });
    });
    // It drops a whole rule for a part it does not know.
    await page.route(/\/report\.css$/, async (route) => {
      const answer = await route.fetch();
      const known = (await answer.text()).replace(/[^{}]*(?::is\(|:not\([^)]*,)[^{}]*\{[^{}]*\}/g, '');
      await route.fulfill({ response: answer, body: known });
    });
    await report.open(CRASH.digits);
    await expect(report.title).toHaveText('Qui non c’è un rapporto');
    await expect(report.lead).toHaveText(/^Questo browser è troppo vecchio/);
    await expect(report.field).toBeHidden();
    await expect(page.locator('.ways')).toBeHidden();
  });

  test.describe('and in one that runs no scripts', () => {
    test.use({ javaScriptEnabled: false, broken: /^csp: / }); // the scripts it asks for ahead aren't let in
    test('it is there after a moment', async ({ page }) => {
      await page.goto(`./report/#${CRASH.digits}`);
      await expect(page.getByText('This browser is too old to read the report.')).toBeVisible({ timeout: 10_000 });
      await expect(page.getByRole('heading', { level: 1 })).toHaveText('No report here');
      await expect(page.getByRole('link', { name: 'About Cathode' })).toBeVisible();
      await expect(page.getByRole('textbox')).toBeHidden();
    });
  });
});
