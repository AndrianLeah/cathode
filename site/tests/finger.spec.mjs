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

/** Moves a finger over the page, a step for each frame. */
async function swipe(page, from, by) {
  const finger = await page.context().newCDPSession(page);
  const put = (type, ...touchPoints) => finger.send('Input.dispatchTouchEvent', { type, touchPoints });
  await put('touchStart', from);
  for (let step = 1; step <= 10; step++) {
    await put('touchMove', { x: from.x + (by.x ?? 0) * step / 10, y: from.y + (by.y ?? 0) * step / 10 });
    await page.evaluate(() => new Promise(requestAnimationFrame));
  }
  await put('touchEnd');
}

test('scrolling the page with a finger that lands on the bar leaves the film where it was', async ({ page, landing }) => {
  await landing.visit();
  await landing.sitDownAndPause();
  await landing.press('PageDown');
  await expect(landing.clock).toHaveText('0:05');
  const at = await landing.scrolled();
  await swipe(page, await landing.pointOf(30), { y: -300 });
  await expect.poll(landing.scrolled).toBeGreaterThan(at + 100);
  await expect(landing.clock).toHaveText('0:05');
});

test('a swipe over "Up next" brings its last card in', async ({ page, landing }) => {
  await landing.visit();
  await landing.goTo('play');
  await landing.press('End');
  await expect(landing.upNext).toBeVisible();
  await expect(landing.upNext.locator('.card').last()).toHaveCSS('opacity', '1');
  const last = landing.upNext.getByRole('button', { name: 'Watch this again' });
  await expect(last).not.toBeInViewport({ ratio: 0.5 });
  const { x, y, width, height } = await landing.upNext.locator('.card').nth(1).boundingBox();
  await swipe(page, { x: x + width / 2, y: y + height / 2 }, { x: -260 });
  await expect(last).toBeInViewport({ ratio: 0.99 });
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
