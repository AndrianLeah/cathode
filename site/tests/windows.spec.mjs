// The page in every window it is made for, from a TV's browser to a small phone.
import { TOUCH, expect, test } from './landing.mjs';

const WINDOWS = [
  { width: 1440, height: 900 },
  { width: 1920, height: 950 },
  { width: 960, height: 540 },
  { width: 844, height: 390, ...TOUCH },
  { width: 768, height: 1024, ...TOUCH },
  { width: 390, height: 844, ...TOUCH },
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
          for (const element of document.querySelectorAll(`#${id} :is(a, button, h1, h2, p, li, .rail, .times, .row)`)) {
            const box = element.getBoundingClientRect();
            const shows = box.width > 1 && element.checkVisibility({ visibilityProperty: true });
            if (shows && (box.left < -1 || box.right > right + 1)) found.push(element.textContent.trim() || element.className);
          }
          return found;
        }, part);
        expect.soft(outside, part).toEqual([]);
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
