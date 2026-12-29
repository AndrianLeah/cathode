// The page in every window it is made for, from a TV's browser to a small phone.
import { TOUCH, expect, test } from './landing.mjs';

const WINDOWS = [
  { width: 1440, height: 900 },
  { width: 1920, height: 950 },
  { width: 960, height: 540 },
  { width: 844, height: 390, ...TOUCH },
  { width: 768, height: 1024, ...TOUCH },
  { width: 390, height: 844, ...TOUCH },
  { width: 375, height: 553, ...TOUCH }, // the smallest iPhone, with its browser's bars
  { width: 320, height: 640, ...TOUCH },
];
const PARTS = ['top', 'what', 'play', 'rest', 'install'];

for (const { width, height, ...device } of WINDOWS) {
  test.describe(`${width} by ${height}`, () => {
    test.use({ ...device, viewport: { width, height }, contextOptions: { reducedMotion: 'reduce' } });
    test.beforeEach(({ landing }) => landing.visit());

    test('nothing stands out of the window sideways', async ({ page, landing }) => {
      for (const part of PARTS) {
        await landing.goTo(part);
        const outside = await page.evaluate((id) => {
          const right = document.documentElement.clientWidth;
          const found = document.documentElement.scrollWidth > right ? ['the page'] : [];
          for (const element of document.querySelectorAll(`#${id} :is(a, button, h1, h2, p, li, .seek, .row)`)) {
            const box = element.getBoundingClientRect();
            const shows = box.width > 1 && element.checkVisibility({ visibilityProperty: true });
            if (shows && (box.left < -1 || box.right > right + 1)) found.push(element.textContent.trim() || element.className);
          }
          return found;
        }, part);
        expect.soft(outside, part).toEqual([]);
      }
    });

    test('no part cuts off its words', async ({ page, landing }) => {
      const cut = () => page.evaluate(() => [...document.querySelectorAll('.view')].flatMap((view) => {
        const { top, bottom } = view.getBoundingClientRect();
        return [...view.querySelectorAll(':is(a, button, h1, h2, p, li):not(.tv-button)')]
          .filter((element) => element.checkVisibility() && !element.closest('.for-readers'))
          .map((element) => [element.textContent.trim() || element.className, element.getBoundingClientRect()])
          .filter(([, box]) => box.top < top - 1 || box.bottom > bottom + 1)
          .map(([name]) => name);
      }));
      expect(await cut()).toEqual([]);
      for (const line of await landing.lines.all()) {
        await line.click();
        expect.soft(await cut(), await line.textContent()).toEqual([]);
      }
    });

    test('no word is smaller than 15 pixels', async ({ page }) => {
      const small = await page.evaluate(() => {
        const found = new Set();
        const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT);
        while (walker.nextNode()) {
          const { data, parentElement: element } = walker.currentNode;
          if (!data.trim() || !element.getClientRects().length || element.closest('.for-readers')) continue;
          const size = parseFloat(getComputedStyle(element).fontSize);
          if (size < 15) found.add(`${data.trim()}: ${size}`);
        }
        return [...found];
      });
      expect(small).toEqual([]);
    });

    test('the remote and the player are whole in the window', async ({ page, landing }) => {
      const whole = { ratio: 0.99 };
      for (const one of [page.getByRole('heading', { level: 1 }), landing.sitDown, landing.next, landing.power]) {
        await expect(one).toBeInViewport(whole);
      }
      await landing.goTo('play');
      for (const one of [landing.bar, landing.play, landing.nextChapter, landing.comments, landing.captions]) {
        await expect(one).toBeInViewport(whole);
      }
    });

    test('nothing stands before what can be pressed', async ({ page, landing }) => {
      for (const part of PARTS) {
        await landing.goTo(part);
        const covered = await page.evaluate((id) => [...document.querySelectorAll(`#${id} :is(a, button, .rail)`)]
          .filter((element) => element.checkVisibility({ visibilityProperty: true, opacityProperty: true }))
          .filter((element) => !element.closest('.touch, .cards'))
          .flatMap((element) => {
            const box = element.getClientRects()[0];
            const before = [0.2, 0.5, 0.8].flatMap((x) => [0.25, 0.5, 0.75].map((y) => (
              document.elementFromPoint(box.x + box.width * x, box.y + box.height * y))))
              .find((hit) => hit && !element.contains(hit));
            const name = (e) => e.getAttribute('aria-label') ?? (e.textContent.trim() || e.className);
            return before ? [`${name(element)}, under ${name(before.closest('a, button, .rail') ?? before)}`] : [];
          }), part);
        expect.soft(covered, part).toEqual([]);
      }
    });
  });
}

for (const [width, height] of [[1920, 950], [1440, 900], [1024, 768], [960, 540], [844, 390]]) {
  test(`the list ends before the TV begins, ${width} by ${height}`, async ({ page, landing }) => {
    await page.setViewportSize({ width, height });
    await page.emulateMedia({ reducedMotion: 'reduce' });
    await landing.visit();
    await landing.goTo('rest');
    const tv = await landing.stillTV.boundingBox();
    const ends = await page.locator('.also li').evaluateAll((lines) => lines.map((line) => {
      const words = document.createRange();
      words.selectNodeContents(line);
      return [line.textContent, Math.max(...[...words.getClientRects()].map(({ right }) => right))];
    }));
    for (const [line, end] of ends) expect.soft(tv.x - end, line).toBeGreaterThan(20);
  });
}

for (const [width, height] of [[1920, 950], [1440, 900], [1024, 768], [960, 540], [844, 390]]) {
  test(`the film's title stands clear of what is under it, ${width} by ${height}`, async ({ page, landing }) => {
    await page.setViewportSize({ width, height });
    await page.emulateMedia({ reducedMotion: 'reduce' });
    await landing.visit({ at: 'play' });
    const room = async (under) => {
      if (await landing.title.evaluate((title) => getComputedStyle(title).opacity) === '0') return Infinity;
      const title = await landing.title.boundingBox();
      return (await page.locator(under).first().boundingBox()).y - title.y - title.height;
    };
    await landing.seek(3.5);
    await expect(landing.title).toHaveCSS('opacity', '1');
    expect.soft(await room('.cue.now .line'), 'the captions').toBeGreaterThan(4);
    await landing.press('End');
    await expect(landing.upNext).toBeVisible();
    await expect(landing.player).not.toHaveClass(/seeking/);
    expect.soft(await room('.up-next .title'), 'Up next').toBeGreaterThan(4);
  });
}

for (const [width, height] of [[960, 540], [932, 430], [844, 390], [667, 375], [640, 360]]) {
  test(`the film's words never run into one another, ${width} by ${height}`, async ({ page, landing }) => {
    await page.setViewportSize({ width, height });
    await page.emulateMedia({ reducedMotion: 'reduce' });
    await landing.visit({ at: 'play' });

    for (const beside of [8.5, 12.5]) {
      await landing.seek(beside);
      await expect(page.locator('.cue.now.under .sub')).toHaveClass(/\bon\b/);
      const under = await page.locator('.cue.now .sub').evaluate((sub) => {
        const words = document.createRange();
        words.selectNodeContents(sub);
        return words.getBoundingClientRect().bottom;
      });
      expect.soft((await landing.clock.boundingBox()).y - under, `the time and the words at ${beside} seconds`).toBeGreaterThan(5);
    }

    await landing.seek(20.5);
    await expect(landing.skip).toBeVisible();
    await expect(page.locator('.cue.now .sub')).toHaveClass(/\bon\b/);
    const skip = await landing.skip.boundingBox();
    for (const words of await page.locator('.cue.now :is(.line, .sub)').all()) {
      const { x, y, width: wide, height: high } = await words.boundingBox();
      expect.soft(Math.max(skip.x - x - wide, skip.y - y - high), `Skip and "${await words.textContent()}"`).toBeGreaterThan(4);
    }

    await landing.press('End');
    await expect(landing.upNext).toBeVisible();
    const names = await page.locator('.card b').evaluateAll((all) => all.map((name) => {
      const words = document.createRange();
      words.selectNodeContents(name);
      const { left, right } = words.getBoundingClientRect();
      return { text: name.textContent, left, right };
    }));
    const glass = await page.locator('.glass').boundingBox();
    names.push({ text: 'the edge of the TV', left: glass.x + glass.width });
    for (let i = 1; i < names.length; i++) {
      expect.soft(names[i].left - names[i - 1].right, `"${names[i - 1].text}" and ${names[i].text}`).toBeGreaterThan(10);
    }
  });
}

test('a phone held sideways keeps the words clear of its camera', async ({ page, landing }) => {
  await page.setViewportSize({ width: 852, height: 393 });
  const device = await page.context().newCDPSession(page);
  await device.send('Emulation.setSafeAreaInsetsOverride', { insets: { left: 59, right: 59, bottom: 21 } });
  await landing.visit();
  for (const words of ['header', '.words', '.tour', '#rest h2', '.steps', 'footer']) {
    expect.soft((await page.locator(words).boundingBox()).x, words).toBeGreaterThanOrEqual(59);
  }
});

test.describe("a TV's browser", () => {
  test.use({ viewport: { width: 960, height: 540 } });

  test('has each part whole in its window', async ({ page, landing }) => {
    await landing.visit();
    const ends = {
      top: ['header', '.words .get', '.remote'],
      what: ['.tour'],
      play: ['.glass', '.controls .row'],
      rest: ['h2', '.also'],
      install: ['h2', '.steps', 'footer'],
    };
    for (const [part, pieces] of Object.entries(ends)) {
      await landing.goTo(part);
      for (const piece of pieces) {
        await expect(page.locator(`#${part} ${piece}`).first(), `${part} ${piece}`).toBeInViewport({ ratio: 0.99 });
      }
    }
  });
});
