// A browser from before 2022: the TV's own can be that old.
import { expect, test } from './landing.mjs';

test.describe("without what the page's scripts need", () => {
  test.use({ broken: /too old for the room/ });

  const missing = {
    'rounded shapes on a canvas': () => { delete CanvasRenderingContext2D.prototype.roundRect; },
    'a search from the end of a list': () => { delete Array.prototype.findLast; },
    "sizes in parts of the player's": () => {
      const supports = CSS.supports.bind(CSS);
      CSS.supports = (...what) => !what.join().includes('cqw') && supports(...what);
    },
  };
  for (const [what, remove] of Object.entries(missing)) {
    test(`${what}: the words, two pictures and the downloads are there`, async ({ page, landing }) => {
      await page.addInitScript(remove);
      await page.goto('./');
      const pictures = page.getByRole('img', { name: /^Cathode's (Home|player)/ });
      await expect(pictures).toHaveCount(2);
      for (const picture of await pictures.all()) {
        await picture.scrollIntoViewIfNeeded();
        await expect(picture).toBeInViewport({ ratio: 0.5 });
        await expect.poll(() => picture.evaluate((image) => image.naturalWidth)).toBe(1600);
      }
      await expect(page.locator('.tour p').last()).toBeVisible();
      await expect(landing.download).toBeVisible();
      await expect(page.locator('.remote button, .player, .tv-button').locator('visible=true')).toHaveCount(0);
    });
  }
});

test("without the window's newer units each part still fills the window", async ({ page, landing }) => {
  await page.route(/\/(base|page)\.css$/, async (route) => {
    const answer = await route.fetch();
    await route.fulfill({ response: answer, body: (await answer.text()).replace(/(?<=\d)[sl]vh/g, 'unknown') });
  });
  await landing.visit();
  for (const part of ['top', 'what', 'rest', 'install']) {
    expect.soft((await page.locator(`#${part}`).boundingBox()).height, part).toBeGreaterThanOrEqual(900);
  }
  expect((await page.locator('#play').boundingBox()).height).toBeCloseTo(1530, 0);
  const title = await page.getByRole('heading', { level: 1 }).evaluate((h1) => parseFloat(getComputedStyle(h1).fontSize));
  expect(title).toBeGreaterThan(90);
});
