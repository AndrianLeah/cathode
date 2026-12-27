// The page of a report, as it was drawn: on a phone and on a desktop, after a crash and without one.
import { PHONE } from './landing.mjs';
import { contrasts, pixelsOfFocus } from './pixels.mjs';
import { CRASH, NO_CRASH, REPORTS, expect, factOf, named, test } from './report.mjs';

/** Where something stands on the page. */
const boxOf = async (locator) => {
  const { x, y, width, height } = await locator.boundingBox();
  return { x, y, width, height };
};

/** As drawn, to four pixels: the drawing gives each line of a text a whole number of them, a browser doesn't. */
async function expectAt(locator, drawn, what) {
  const box = await boxOf(locator);
  for (const [side, value] of Object.entries(drawn)) {
    expect.soft(Math.abs(box[side] - value), `${what}: ${side} is ${box[side]}, drawn at ${value}`).toBeLessThanOrEqual(4);
  }
}

for (const [size, device] of [['on a phone', PHONE], ['on a desktop', {}]]) {
  test.describe(size, () => {
    test.use(device);

    for (const { name, facts, lines, digits } of REPORTS) {
      test(`shows what the app wrote: ${name}`, async ({ report }) => {
        await report.open(digits);
        await expect(report.title).toHaveText(lines.length ? 'Crash report' : 'Report a problem');
        expect(await report.facts()).toEqual(facts.map(factOf));
        if (lines.length) expect(await report.said()).toEqual(lines);
        else await expect(report.lines).toBeHidden();
      });
    }

    test('every word can be read over what is behind it', async ({ page, report }) => {
      for (const [what, digits] of [['a crash', CRASH.digits], ['no crash', NO_CRASH.digits], ['no report', '1']]) {
        await report.open(digits);
        await page.evaluate(() => document.fonts.ready);
        const found = await contrasts(page);
        expect(found.length, what).toBeGreaterThan(2);
        expect.soft(found.filter(({ contrast, needed }) => contrast < needed), `too faint with ${what}`).toEqual([]);
        await page.goto('about:blank');
      }
    });

    test('the keyboard reaches all of it, in the order it is read, and shows where it is', async ({ page, report }) => {
      await report.open(CRASH.digits);
      const order = [];
      for (;;) {
        await page.keyboard.press('Tab');
        const focused = page.locator(':focus');
        if (!(await focused.count())) break;
        const name = await focused.evaluate((element) => (
          element.getAttribute('aria-label') ?? (element.labels?.[0] ?? element).innerText.trim()));
        order.push(name);
        await expect(focused, name).toBeInViewport();
        expect.soft(await pixelsOfFocus(page), name).toBeGreaterThan(60);
      }
      expect(order).toEqual([
        'Cathode', 'What were you doing?', 'Open a GitHub issue', 'Share', 'Copy', 'Lines of the error',
        ...(device === PHONE ? ['Show all 21 lines'] : []),
      ]);
    });

    test('the lines move sideways, and the page does not', async ({ page, report }) => {
      await report.open(CRASH.digits);
      const room = await report.lines.evaluate((lines) => [lines.scrollWidth > lines.clientWidth, lines.clientWidth]);
      if (device === PHONE) expect(room[0]).toBe(true);
      expect(await page.evaluate(() => document.documentElement.scrollWidth - innerWidth)).toBeLessThanOrEqual(0);
    });
  });
}

test.describe('on a phone', () => {
  test.use(PHONE);

  test('stands as drawn after a crash', async ({ page, report }) => {
    await report.open(CRASH.digits);
    await expectAt(report.brand, { x: 20, y: 14, height: 44 }, 'the name');
    await expectAt(report.title, { x: 20, y: 82, height: 46 }, 'the title');
    await expectAt(report.lead, { x: 20, y: 142, height: 48 }, 'under it');
    await expectAt(report.field, { x: 20, y: 246, width: 350, height: 88 }, 'the field');
    await expectAt(report.issue, { x: 20, y: 358, width: 350, height: 56 }, 'the main button');
    await expectAt(report.note, { x: 20, y: 426 }, 'the note');
    await expectAt(report.share, { x: 20, y: 461, width: 169, height: 56 }, 'Share');
    await expectAt(report.copy, { x: 201, y: 461, width: 169, height: 56 }, 'Copy');
    await expectAt(report.heading, { x: 20, y: 541 }, "the report's heading");
    await expectAt(report.card, { x: 20, y: 577, width: 350, height: 282 }, 'the report');
    await expectAt(report.lines, { x: 36, y: 758, width: 318, height: 54 }, 'its lines');
    await expect(page).toHaveTitle('Crash report · Cathode');
  });

  test('shows three lines of the error, and all of them when asked', async ({ report }) => {
    await report.open(CRASH.digits);
    await expect(report.more).toHaveText('Show all 21 lines');
    await expect(report.more).toHaveAttribute('aria-expanded', 'false');
    await report.more.click();
    await expect(report.more).toHaveText('Show less');
    await expect(report.more).toHaveAttribute('aria-expanded', 'true');
    expect((await report.lines.boundingBox()).height).toBeGreaterThanOrEqual(21 * 18);
    await report.more.click();
    await expect(report.more).toHaveText('Show all 21 lines');
    await expectAt(report.lines, { height: 54 }, 'the lines');
  });

  test('has nothing more to show when all of them show', async ({ report }) => {
    await report.open(named('no answer').digits);
    await expect(report.lines).toBeVisible();
    await expect(report.more).toBeHidden();
  });

  test.describe('in a browser that cannot share', () => {
    test.use({ shares: false });
    test('Copy has the row for itself', async ({ report }) => {
      await report.open(CRASH.digits);
      await expect(report.share).toBeHidden();
      await expectAt(report.copy, { x: 20, y: 461, width: 350, height: 56 }, 'Copy');
    });
  });
});

test.describe('on a desktop', () => {
  test('stands as drawn after a crash', async ({ report }) => {
    await report.open(CRASH.digits);
    await expectAt(report.brand, { x: 56, y: 59, height: 44 }, 'the name');
    await expectAt(report.title, { x: 56, y: 159, height: 77 }, 'the title');
    await expectAt(report.lead, { x: 56, y: 256, height: 58 }, 'under it');
    await expectAt(report.field, { x: 56, y: 387, width: 500, height: 132 }, 'the field');
    await expectAt(report.issue, { x: 56, y: 551, height: 62 }, 'the main button');
    await expectAt(report.copy, { y: 551, width: 118, height: 62 }, 'Copy');
    await expectAt(report.note, { x: 56, y: 625 }, 'the note');
    await expectAt(report.heading, { x: 620, y: 159 }, "the report's heading");
    // drawn with Windows' letters, where every line fits: Linux has wider ones, and a bar under them
    const height = 633 + await report.bar();
    await expectAt(report.card, { x: 620, y: 200, width: 764, height }, 'the report');
    await expect(report.more).toBeHidden();
  });

  for (const width of [1100, 1280, 1920]) {
    test(`has the ways to send it in one row, ${width} wide`, async ({ page, report }) => {
      await page.setViewportSize({ width, height: 800 });
      await report.open(CRASH.digits);
      const rows = await Promise.all([report.issue, report.share, report.copy].map(async (way) => (await way.boundingBox()).y));
      expect(new Set(rows).size, `${rows}`).toBe(1);
      expect((await report.note.boundingBox()).y).toBeGreaterThan(rows[0] + 50);
    });
  }

  test('stands as drawn without a crash', async ({ report }) => {
    await report.open(NO_CRASH.digits);
    await expect(report.title).toHaveText('Report a problem');
    await expect(report.lead).toHaveText('Write it down, then send it with a few facts from the TV.');
    await expect(report.field).toHaveAccessibleName('What is wrong?');
    await expect(report.field).toHaveAttribute('placeholder', 'Write it here');
    await expectAt(report.title, { x: 56, y: 159, height: 153 }, 'the title, on two lines');
    await expectAt(report.card, { x: 620, y: 200, width: 764, height: 164 }, 'the report');
  });

  test('stands as drawn with no report in the link', async ({ page, report }) => {
    await report.open('');
    await expectAt(report.title, { x: 56, y: 159, height: 77 }, 'the title');
    await expectAt(report.about, { x: 56, y: 374, width: 184, height: 62 }, 'the button');
    await expect(page).toHaveTitle('No report here · Cathode');
  });
});
