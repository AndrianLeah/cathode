// A visitor who asks for less motion: things stand where they end up, and nothing starts by itself.
import { expect, test } from './landing.mjs';

test.use({ contextOptions: { reducedMotion: 'reduce' } });

test('nothing moves on by itself', async ({ page, landing }) => {
  await page.clock.install();
  await landing.visit();
  await landing.stopTime();
  await landing.pass(12);
  await expect(landing.nowOn).toHaveText('Home');

  await landing.goTo('what');
  await landing.pass(8);
  await expect(landing.chosenLine).toHaveText('Pick up where you left off.');

  await landing.goTo('play');
  await landing.pass(3);
  await expect(landing.play).toHaveAccessibleName('Play');
  await expect(landing.clock).toHaveText('0:03');
});

test('the film waits with a finished caption, and plays when it is asked to', async ({ landing }) => {
  await landing.visit({ at: 'play' });
  await expect.poll(landing.caption).toBe('Left. Right. OK. The remote is all you need.');
  await landing.play.click();
  await expect(landing.playing).toBeVisible();
  await expect(landing.clock).toHaveText('0:05');
  await landing.play.click();
  await expect(landing.play).toHaveAccessibleName('Play');
});

test('the comments, the end and the seek bar are there at once', async ({ page, landing }) => {
  await landing.visit({ at: 'play' });
  await landing.comments.click();
  await expect(page.locator('.pane')).toHaveCSS('opacity', '1');
  await landing.press('End');
  await expect(landing.upNext).toBeVisible();
  await expect(landing.upNext.locator('.card').last()).toHaveCSS('opacity', '1');
  await landing.press('PageUp');
  await expect(landing.upNext).toBeHidden();
  await expect(landing.chapter).toHaveText('The skip button');
  await expect(landing.player).not.toHaveClass(/seeking/); // the chapters leave by themselves
});

test('the links jump, and the TV shows what each part is about', async ({ page, landing }) => {
  await landing.visit();
  await page.getByRole('link', { name: 'What it does' }).click();
  expect(await landing.scrolled()).toBe(await page.locator('#what').evaluate((section) => section.offsetTop));
  await expect(landing.root).toHaveAttribute('data-part', 'what');
  await landing.lines.nth(2).click();
  await expect(landing.stillTV.locator('img')).toHaveAttribute('src', /screens\/search\.webp$/);
  await landing.goTo('install');
  await expect(landing.root).toHaveAttribute('data-tv', 'off');
  await landing.download.focus();
  await expect(landing.root).toHaveAttribute('data-tv', 'on');
});

test('asking for it while the page is open stops what moves', async ({ page, landing }) => {
  await page.emulateMedia({ reducedMotion: 'no-preference' });
  await landing.visit();
  await landing.goTo('play');
  await expect(landing.playing).toBeVisible();
  await page.emulateMedia({ reducedMotion: 'reduce' });
  await expect(landing.play).toHaveAccessibleName('Play');
  await landing.play.click();
  await expect(landing.playing).toBeVisible();
});

test('the live room is there too, and still', async ({ page, landing }) => {
  await landing.visit({ room: 'live' });
  await expect(landing.root).toHaveClass(/(^| )live( |$)/);
  const wall = { clip: { x: 900, y: 60, width: 300, height: 100 } };
  const before = await page.screenshot(wall);
  await landing.next.hover();
  expect(before.equals(await page.screenshot(wall))).toBe(true);
});
