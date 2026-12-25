// The page under a finger, on a phone.
import { PHONE, expect, test } from './landing.mjs';

test.use(PHONE);

/** Puts a finger where a thing is, whatever stands before it there. */
async function touch(page, thing) {
  const { x, y, width, height } = await thing.boundingBox();
  await page.touchscreen.tap(x + width / 2, y + height / 2);
}

test('the header has only Install, and the large button is "Sit down"', async ({ page, landing }) => {
  await landing.visit();
  await expect(page.locator('header nav a:visible')).toHaveText(['Install']);
  await expect(page.locator('#top .get')).toBeHidden();
  expect((await landing.sitDown.boundingBox()).width).toBeGreaterThan(100);
});

test("changes the video, and turns the TV off", async ({ page, landing }) => {
  await landing.visit();
  await touch(page, landing.next);
  await expect(landing.nowOn).toHaveText('Northern lights over a still lake');
  await touch(page, landing.power);
  await expect(landing.root).toHaveAttribute('data-tv', 'off');
  expect(await landing.scrolled()).toBe(0);
});

test('sits down, and plays and pauses the film', async ({ page, landing }) => {
  await landing.visit();
  await touch(page, landing.sitDown);
  await expect(landing.playing).toBeVisible();
  await expect(landing.player).toHaveClass(/here/);
  await touch(page, landing.play);
  await expect(landing.play).toHaveAccessibleName('Play');
  await touch(page, page.locator('.glass'));
  await expect(landing.playing).toBeVisible();
});

test('moves the film with a touch of the bar, and by dragging it', async ({ page, landing }) => {
  await landing.visit();
  await landing.sitDownAndPause();
  const there = await landing.pointOf(25.5);
  await page.touchscreen.tap(there.x, there.y);
  await expect(landing.clock).toHaveText('0:25');

  const finger = await page.context().newCDPSession(page);
  const put = (type, ...touchPoints) => finger.send('Input.dispatchTouchEvent', { type, touchPoints });
  await put('touchStart', there);
  for (const seconds of [22, 18, 14, 10.5]) await put('touchMove', await landing.pointOf(seconds));
  await expect(landing.clock).toHaveText('0:10');
  await put('touchEnd');
  await expect(landing.clock).toHaveText('0:10');
});

test('has something large enough to touch everywhere', async ({ page, landing }) => {
  await landing.visit();
  const small = await page.locator('a, button, [role="slider"]').evaluateAll((all) => all
    // a link in a sentence is as tall as its line
    .filter((one) => one.checkVisibility({ visibilityProperty: true }) && !one.closest('p, .also'))
    .map((one) => [one.getAttribute('aria-label') ?? one.textContent.trim(), one.getBoundingClientRect()])
    .filter(([, { width, height }]) => Math.min(width, height) < 24)
    .map(([name, { width, height }]) => `${name}: ${width} by ${height}`));
  expect(small).toEqual([]);
});
