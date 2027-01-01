// The TV switches on as the app opens: the beams, the play and the name stand still until there is a picture, and then
// the play opens onto it.
import { expect, test } from './landing.mjs';
import { coloursOf } from './pixels.mjs';

const OPENING = /(^| )opening( |$)/;
const STANDS = 0.7; // seconds that assets/js/tv.js has the still picture stand, at least
const OPENS = 0.9; // and the opening take

/** The mean colour of a place on the TV, given on the app's screen of 1920 by 1080. */
async function onTV(page, landing, ...places) {
  const { x, y, width } = await landing.stillTV.boundingBox();
  const scale = width / 1920;
  return coloursOf(page, ...places.map(([left, top, size]) => (
    { x: x + left * scale, y: y + top * scale, width: size * scale, height: size * scale })));
}
const PLAY = [420, 500, 60];
const DARK = [1500, 330, 120]; // right of the play's tip, where no beam passes
const sum = (colour) => colour.reduce((total, value) => total + value);

/** Opens the page with its time stopped and the TV off. */
async function withTheTVOff(page, landing) {
  await page.clock.install();
  await landing.visit();
  await landing.stopTime();
  await landing.pass(4);
  await landing.power.click();
  await landing.pass(1);
}

test('stands still as the app does, and then the play opens onto the picture', async ({ page, landing }) => {
  await withTheTVOff(page, landing);
  await expect(landing.stillTV).not.toHaveClass(OPENING);
  await landing.power.click();

  await landing.pass(0.1);
  await expect(landing.stillTV).toHaveClass(OPENING);
  const still = await onTV(page, landing, PLAY, DARK);
  expect(sum(still[0]), 'the play is lit').toBeGreaterThan(2.5);
  expect(sum(still[1]), 'beside it is dark').toBeLessThan(0.05);
  const [red, green, blue] = (await landing.wallColour()).match(/\d+/g).map(Number);
  expect(red, 'the beams light the room').toBeGreaterThan(1.3 * Math.max(green, blue));

  await landing.pass(STANDS - 0.2);
  expect(await onTV(page, landing, PLAY, DARK), 'nothing has moved').toEqual(still);

  await landing.pass(OPENS / 2 + 0.1);
  await expect(landing.stillTV).toHaveClass(OPENING);
  const half = await onTV(page, landing, PLAY, DARK);
  expect(half[0], 'the picture shows through the play').not.toEqual(still[0]);
  expect(sum(half[1]), 'the rest is still dark').toBeLessThan(0.3);

  await landing.pass(OPENS / 2 + 0.2);
  await expect(landing.stillTV).not.toHaveClass(OPENING);
  await expect(landing.stillTV.locator('img')).toBeVisible();
});

test('waits for a picture that is late', async ({ page, landing }) => {
  let bring;
  const wait = new Promise((then) => { bring = then; });
  await page.route('**/screens/home.webp', (route) => wait.then(() => route.continue()));
  await landing.visit();
  await expect(landing.stillTV).toHaveClass(OPENING);
  await page.waitForTimeout((STANDS + OPENS) * 1000 + 500);
  await expect(landing.stillTV).toHaveClass(OPENING);
  bring();
  await expect(landing.stillTV).not.toHaveClass(OPENING);
  await expect(landing.stillTV.locator('img')).toHaveAttribute('src', /screens\/home\.webp$/);
});

test('goes dark when it is switched off as it opens, and then opens from the start', async ({ page, landing }) => {
  await withTheTVOff(page, landing);
  await landing.power.click();
  await landing.pass(STANDS + OPENS / 2);
  await landing.power.click();
  await landing.pass(1);
  await expect(landing.stillTV).not.toHaveClass(OPENING);
  await landing.power.click();
  await landing.pass(0.1);
  expect(sum((await onTV(page, landing, PLAY))[0]), 'the play is lit again').toBeGreaterThan(2.5);
});

test('at the player the film starts once the TV has opened', async ({ page, landing }) => {
  await page.clock.install();
  await landing.visit();
  await landing.stopTime();
  await landing.goTo('rest');
  await landing.pass(1);
  await expect(landing.root).toHaveAttribute('data-tv', 'off');
  await page.locator('#play').evaluate((section) => section.scrollIntoView({ behavior: 'instant' }));
  await landing.pass(0.5);
  await expect(landing.stillTV).toHaveClass(OPENING);
  await expect(landing.player).not.toHaveClass(/(^| )here( |$)/);
  await expect(landing.clock).toHaveText('0:00');
  await landing.pass(4);
  await expect(landing.player).toHaveClass(/(^| )here( |$)/);
  await expect(landing.clock).not.toHaveText('0:00');
});

test('the live room shows the same opening', async ({ page, landing }) => {
  await page.setViewportSize({ width: 500, height: 281 });
  await page.clock.install();
  await landing.visit({ room: 'live' });
  await expect(landing.root).toHaveClass(/(^| )live( |$)/);
  await landing.stopTime();
  await landing.pass(4);
  await landing.power.click();
  await landing.pass(1);
  await landing.power.click();
  await landing.pass(0.4);
  const { x, y, width } = await landing.doorTV.boundingBox();
  const at = ([left, top, size]) => ({
    x: x + (left * width) / 1920, y: y + (top * width) / 1920, width: (size * width) / 1920, height: (size * width) / 1920,
  });
  const [play, dark] = await coloursOf(page, at(PLAY), at(DARK));
  expect(sum(play), 'the play is lit').toBeGreaterThan(2.3);
  expect(sum(dark), 'beside it is dark').toBeLessThan(0.15);

  // the foot of the picture, right of the beam that reaches it: read otherwise than the rest, its last row shows the
  // picture's mean colour (in a window of this size, where that row is the first of the two that are drawn together)
  const foot = at([1700, 1080, 180]);
  const rows = [-2, -1, 0].map((row) => ({ ...foot, y: Math.round(foot.y) + row, height: 1 }));
  for (const row of await coloursOf(page, ...rows)) expect(sum(row), 'so is its edge').toBeLessThan(0.15);
});

test('with less motion the picture is there at once', async ({ page, landing }) => {
  await page.emulateMedia({ reducedMotion: 'reduce' });
  await landing.visit();
  await landing.power.click();
  await landing.power.click();
  await landing.drawn();
  await expect(landing.stillTV).not.toHaveClass(OPENING);
  await expect(landing.stillTV.locator('img')).toHaveCSS('opacity', '1');
});

test.describe('without the pictures of its light', () => {
  test.use({ broken: /503/ });

  test('the TV shows its picture at once', async ({ page, landing }) => {
    await page.route('**/opening/*', (route) => route.fulfill({ status: 503 }));
    await landing.visit();
    await expect(landing.stillTV).not.toHaveClass(OPENING);
    await expect(landing.stillTV.locator('img')).toHaveAttribute('src', /screens\/home\.webp$/);
  });
});
