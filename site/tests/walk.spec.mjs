// The walk through the page, from the door to the sofa and back.
import { PHONE, SMALL, expect, test } from './landing.mjs';

const PARTS = [['top', 'on'], ['what', 'on'], ['play', 'on'], ['rest', 'off'], ['install', 'off']];

for (const [how, device] of [['a mouse wheel', {}], ['a finger', PHONE]]) {
  test.describe(`with ${how}`, () => {
    test.use(device);

    test('scrolling goes through every part in turn, and the TV with it', async ({ page, landing }) => {
      await landing.visit();
      const seen = [];
      await page.exposeFunction('noteThePart', (part, tv) => seen.push([part, tv]));
      await page.evaluate(() => {
        const { dataset } = document.documentElement;
        const note = () => window.noteThePart(dataset.part, dataset.tv);
        note();
        new MutationObserver(note).observe(document.documentElement, { attributeFilter: ['data-part'] });
      });

      const end = await page.evaluate(() => document.documentElement.scrollHeight - innerHeight);
      const browser = await page.context().newCDPSession(page);
      while (await landing.scrolled() < end - 1) {
        const before = await landing.scrolled();
        if (how === 'a finger') {
          await browser.send('Input.synthesizeScrollGesture', { x: 195, y: 600, yDistance: -700, speed: 3000 });
        } else {
          await page.mouse.wheel(0, 500);
        }
        await expect.poll(landing.scrolled).toBeGreaterThan(before);
      }
      await expect(landing.root).toHaveAttribute('data-part', 'install');
      expect(seen).toEqual(PARTS);
    });
  });
}

for (const [part, tv] of PARTS) {
  test(`an address that ends in #${part} opens there`, async ({ landing }) => {
    await landing.visit({ at: part });
    await expect(landing.root).toHaveAttribute('data-part', part);
    await expect(landing.root).toHaveAttribute('data-tv', tv);
  });
}

test.describe('in a small window', () => {
  test.use(SMALL); // every window gets the same files

  test('a visit weighs less than 2 MB, with everything seen and played', async ({ page, landing }) => {
    await landing.visit({ room: 'live' }); // the heavier of the two rooms
    for (let video = 0; video < 6; video++) await landing.next.click();
    await landing.goTo('what');
    for (const line of await landing.lines.all()) await line.press('Enter');
    await landing.goTo('play');
    await expect(landing.playing).toBeVisible();
    await landing.press('End');
    await landing.goTo('rest');
    await landing.goTo('install');
    await landing.download.focus();
    await page.waitForLoadState('networkidle');

    // what came over the network: nothing for a file the browser still had
    const sizes = await page.evaluate(() => performance.getEntries()
      .filter(({ entryType }) => entryType === 'navigation' || entryType === 'resource')
      .map(({ transferSize }) => transferSize));
    expect(sizes.length, 'files').toBeGreaterThan(40);
    const weight = sizes.reduce((sum, size) => sum + size, 0);
    expect(weight).toBeGreaterThan(1_000_000);
    expect(weight).toBeLessThan(2_000_000);
  });
});

test.describe('on a phone', () => {
  test.use(PHONE);

  test('turning it lays the page out again', async ({ page, landing }) => {
    await landing.visit({ at: 'play' });
    const glass = page.locator('.glass');
    await expect.poll(async () => (await glass.boundingBox()).width).toBeLessThan(390);
    await page.setViewportSize({ width: 844, height: 390 });
    await landing.goTo('play');
    await expect.poll(async () => (await glass.boundingBox()).width).toBeGreaterThan(500);
    await expect(landing.play).toBeInViewport({ ratio: 0.99 });
  });
});
