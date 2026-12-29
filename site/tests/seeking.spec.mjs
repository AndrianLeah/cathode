// The seek bar and the chapters over it.
import { expect, test } from './landing.mjs';

test.beforeEach(async ({ landing }) => {
  await landing.visit();
  await landing.sitDownAndPause();
});

test('its keys move the film, and the page stays where it is', async ({ landing }) => {
  const at = await landing.scrolled();
  const steps = [
    ['Home', '0:00'], ['ArrowLeft', '0:00'], ['ArrowRight', '0:02'], ['ArrowRight', '0:04'], ['ArrowLeft', '0:02'],
    ['PageDown', '0:05'], ['PageDown', '0:15'], ['PageDown', '0:26'], ['PageUp', '0:15'], ['End', '0:35'],
  ];
  for (const [key, time] of steps) {
    await landing.press(key);
    await expect(landing.clock).toHaveText(time);
  }
  expect(await landing.scrolled()).toBe(at);
});

test('says where the film is', async ({ landing }) => {
  await landing.press('Home', 'ArrowRight');
  await expect(landing.bar).toHaveAttribute('aria-valuemin', '0');
  await expect(landing.bar).toHaveAttribute('aria-valuemax', '35');
  await expect(landing.bar).toHaveAttribute('aria-valuenow', '2');
  await expect(landing.bar).toHaveAttribute('aria-valuetext', '0:02, The remote');
  await landing.press('PageDown');
  await expect(landing.bar).toHaveAttribute('aria-valuetext', '0:05, Beside the video');
});

test('a click on it goes there', async ({ landing }) => {
  await landing.seek(30.5);
  await expect(landing.clock).toHaveText('0:30');
  await landing.seek(3.5);
  await expect(landing.clock).toHaveText('0:03');
});

test('it never moves by itself: not with the time, nor when it is used', async ({ page, landing }) => {
  await landing.seek(3.5);
  const bar = await landing.bar.boundingBox();
  for (const seconds of [11.5, 20.5, 28.5]) {
    await landing.seek(seconds);
    expect(await landing.bar.boundingBox(), `at ${seconds} seconds`).toEqual(bar);
  }
  const { x, y } = await landing.pointOf(10);
  await page.mouse.move(x, y);
  await expect(landing.player).toHaveClass(/seeking/);
  expect(await landing.bar.boundingBox(), 'under the mouse').toEqual(bar);
});

test('while it is used the title and the buttons leave, and come back after', async ({ page, landing }) => {
  const { x, y } = await landing.pointOf(3);
  await page.mouse.move(x, y);
  for (const one of [landing.title, landing.buttons, landing.clock]) await expect(one).toHaveCSS('opacity', '0');
  await page.mouse.move(x, 5);
  for (const one of [landing.title, landing.buttons, landing.clock]) await expect(one).toHaveCSS('opacity', '1');
});

test('a button with the focus stays while the bar is used', async ({ page, landing }) => {
  await landing.press('ArrowRight');
  await expect(landing.buttons).toHaveCSS('opacity', '0');
  await page.keyboard.press('Tab');
  await expect(landing.previousChapter).toBeFocused();
  await expect(landing.buttons).toHaveCSS('opacity', '1');
});

test('dragging moves the film with the hand, and letting go lets it play on', async ({ page, landing }) => {
  await landing.play.click();
  const time = page.locator('.pill');
  for (const seconds of [6.5, 20.5, 12.5]) {
    const { x, y } = await landing.pointOf(seconds);
    await page.mouse.move(x, y, { steps: 5 });
    if (seconds === 6.5) await page.mouse.down();
    await expect(time).toHaveText(`0:${String(Math.floor(seconds)).padStart(2, '0')}`);
    await expect(time).toHaveCSS('opacity', '1');
  }
  // the hand may leave the bar
  const { x, y } = await landing.pointOf(28.5);
  await page.mouse.move(x, y - 300, { steps: 5 });
  await expect(landing.clock).toHaveText('0:28');
  await page.mouse.up();
  await expect(landing.playing).toBeVisible();
  await expect(landing.clock).toHaveText('0:30');
});

test('a hand that reaches the end and comes back without letting go lets the film play on', async ({ page, landing }) => {
  await landing.play.click();
  const [middle, end] = [await landing.pointOf(15), await landing.pointOf(35.5)];
  await page.mouse.move(middle.x, middle.y);
  await page.mouse.down();
  await page.mouse.move(end.x + 40, end.y, { steps: 5 });
  await expect(landing.clock).toHaveText('0:35');
  await expect(landing.upNext).toBeHidden();
  await page.mouse.move(middle.x, middle.y, { steps: 5 });
  await page.mouse.up();
  await expect(landing.playing).toBeVisible();
  await expect(landing.clock).toHaveText('0:16');
});

test('letting go at the end ends the film', async ({ page, landing }) => {
  const [middle, end] = [await landing.pointOf(15), await landing.pointOf(35.5)];
  await page.mouse.move(middle.x, middle.y);
  await page.mouse.down();
  await page.mouse.move(end.x + 40, end.y, { steps: 5 });
  await page.mouse.up();
  await expect(landing.upNext).toBeVisible();
});

test.describe('at the end the chapters leave "Up next" alone', () => {
  /** Looks at every frame for a while: were the chapters and "Up next" ever up together? */
  const together = (page) => page.evaluate(() => new Promise((then) => {
    const from = performance.now();
    let both = false;
    (function look() {
      both ||= Boolean(document.querySelector('.player.seeking .up-next.on'));
      if (performance.now() - from < 600) requestAnimationFrame(look);
      else then(both);
    })();
  }));

  test('under a mouse that stays on the bar', async ({ page, landing }) => {
    const { x, y } = await landing.pointOf(35.5);
    await page.mouse.click(x, y);
    expect(await together(page)).toBe(false);
    await expect(landing.upNext).toBeVisible();
    await expect(page.locator('.chapters')).toBeHidden();

    // from the bar up to a card
    await landing.upNext.getByRole('button', { name: 'Watch this again' }).click();
    await expect(landing.playing).toBeVisible();
  });

  test('after its keys', async ({ page, landing }) => {
    const looking = together(page);
    await landing.press('PageUp', 'End');
    expect(await looking).toBe(false);
    await expect(landing.upNext).toBeVisible();
    await landing.press('ArrowLeft');
    await expect(landing.upNext).toBeHidden();
    await expect(page.locator('.chapters')).toBeVisible();
  });
});

test('under the mouse it brings the chapters, each with its picture, and a click goes to one', async ({ page, landing }) => {
  const chapters = page.locator('.chapters button');
  await expect(chapters.first()).toBeHidden();
  const { x, y } = await landing.pointOf(10);
  await page.mouse.move(x, y);
  await expect(chapters).toHaveText(['The remote', 'Beside the video', 'The skip button', 'Lights out']);
  for (const chapter of await chapters.all()) {
    await expect(chapter).toBeVisible();
    await expect.poll(() => chapter.locator('img').evaluate((picture) => picture.naturalWidth)).toBeGreaterThan(0);
  }

  await chapters.filter({ hasText: 'The skip button' }).click();
  await expect(landing.chapter).toHaveText('The skip button');
  await expect(landing.playing).toBeVisible();
});

test('a key on it brings the chapters for a moment', async ({ page, landing }) => {
  const chapters = page.locator('.chapters');
  await landing.press('ArrowRight');
  await expect(chapters).toBeVisible();
  await expect(chapters).toBeHidden();
});
