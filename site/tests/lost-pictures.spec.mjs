// A bad connection: pictures that come late, or never.
import { expect, test } from './landing.mjs';
import { contrasts } from './pixels.mjs';

/** Lets the first `times` requests for a file fail. Returns how many times it has been asked for. */
async function lose(page, file, times = Infinity) {
  let asked = 0;
  await page.route(`**/${file}`, (route) => (++asked > times ? route.continue() : route.fulfill({ status: 503 })));
  return () => asked;
}

test.use({ broken: /503/ });

test('a picture that fails is asked for again, and the one before stays until it comes', async ({ page, landing }) => {
  const asked = await lose(page, 'rain-window-live.webp', 1);
  await page.emulateMedia({ reducedMotion: 'reduce' });
  await landing.visit();
  const atHome = await landing.wallColour();
  await landing.previous.click();
  await expect(landing.nowOn).toHaveText('Rain all night');
  await landing.drawn();
  await expect(landing.stillTV.locator('img')).toHaveAttribute('src', /screens\/home\.webp$/);
  await expect(landing.walls).toHaveCSS('background-color', atHome);

  await expect(landing.stillTV.locator('img')).toHaveAttribute('src', /rain-window-live\.webp$/);
  expect(asked()).toBeGreaterThan(1);
  await expect(landing.walls).not.toHaveCSS('background-color', atHome);
});

test('the picture stays also when two changes come before any other one has', async ({ page, landing }) => {
  let bring;
  const wait = new Promise((then) => { bring = then; });
  for (const file of ['rain-window-live.webp', 'synth-studio-live.webp']) {
    await page.route(`**/${file}`, (route) => wait.then(() => route.continue()));
  }
  await page.emulateMedia({ reducedMotion: 'reduce' });
  await landing.visit();
  const atHome = await landing.wallColour();
  await landing.previous.click();
  await landing.previous.click();
  await expect(landing.nowOn).toHaveText('Studio session: a whole track from one loop');
  await landing.drawn();
  await expect(landing.walls).toHaveCSS('background-color', atHome);
  bring();
  await expect(landing.stillTV.locator('img')).toHaveAttribute('src', /synth-studio-live\.webp$/);
});

test.describe('while the connection is gone', () => {
  test.use({ broken: /ERR_INTERNET_DISCONNECTED/ });

  test('the TV keeps its picture, and shows the next one once it is back', async ({ page, context, landing }) => {
    await landing.visit();
    const picture = landing.stillTV.locator('img');
    const shows = () => picture.evaluate((image) => image.naturalWidth > 0 && image.src.split('/').at(-1));
    await context.setOffline(true);
    const failed = page.waitForEvent('requestfailed');
    await landing.previous.click();
    await failed;
    await landing.drawn();
    await expect(landing.nowOn).toHaveText('Rain all night');
    expect.soft(await shows(), 'while it is gone').toBe('home.webp');
    await context.setOffline(false);
    await expect.poll(shows, 'once it is back').toBe('rain-window-live.webp');
  });
});

test('without the first picture the page starts all the same', async ({ page, landing }) => {
  await lose(page, 'home.webp');
  await landing.visit();
  await landing.next.click();
  await expect(landing.nowOn).toHaveText('Northern lights over a still lake');
  await expect(landing.stillTV.locator('img')).toHaveAttribute('src', /player-seeking\.webp$/);
});

test('without any picture the words, the player and the downloads are there', async ({ page, landing }) => {
  await lose(page, '*.webp');
  await landing.visit();
  await landing.next.click();
  await expect(landing.nowOn).toHaveText('Northern lights over a still lake');
  await landing.goTo('what');
  await landing.lines.nth(2).click();
  await expect(landing.chosenLine).toHaveText('Type it, or say it.');
  await landing.goTo('play');
  await expect(landing.playing).toBeVisible();
  await expect(landing.clock).not.toHaveText('0:00');
  await landing.press('End');
  await expect(landing.upNext).toBeVisible();
  await landing.goTo('install');
  await landing.download.hover();
  await expect(landing.root).toHaveAttribute('data-tv', 'on');
  await expect(landing.download).toHaveAttribute('href', /armeabi-v7a\.apk$/);
});

for (const [file, room] of [['room-lit.webp', "the room's"], ['*.webp', 'any']]) {
  test(`without ${room} picture every word can be read`, async ({ page, landing }) => {
    await page.emulateMedia({ reducedMotion: 'reduce' });
    await lose(page, file);
    await landing.visit();
    for (const part of ['top', 'what', 'rest', 'install']) {
      await landing.goTo(part);
      await landing.drawn();
      const found = await contrasts(page);
      expect.soft(found.filter(({ contrast, needed }) => contrast < needed), `too faint in ${part}`).toEqual([]);
    }
  });
}
