// The page by keyboard, and by its names, as a screen reader hears it.
import { expect, test } from './landing.mjs';
import { pixelsOfFocus } from './pixels.mjs';

const DOOR = [
  'Cathode', 'What it does', 'Play it', 'Install', 'Source', 'Get Cathode',
  'The TV, showing Home. Press to sit down at the player; the arrow keys change what is on.', 'Sit down', 'Previous video', 'Next video', 'Power',
];
const TOUR = ['Pick up where you left off.', 'A red dot means something new.', 'Type it, or say it.', 'One sofa, many accounts.'];
const PLAYER = ['Seek', 'Previous chapter', 'Play', 'Next chapter', 'Comments', 'Captions'];
const REST = ['read or change'];
const INSTALL = ['Download APK', '64-bit APK', 'Install it with adb', 'Turn the TV on', 'GPL-3.0', 'Source'];

/** Presses Tab until the focus leaves the page, and calls `at` with each thing that gets it. */
async function goThrough(page, at) {
  for (;;) {
    await page.keyboard.press('Tab');
    const focused = page.locator(':focus');
    if (!(await focused.count())) return;
    await at(focused);
  }
}

const partOf = (focused) => focused.evaluate((element) => element.closest('section').id);
const nameOf = (focused) => focused.evaluate((element) => element.getAttribute('aria-label') ?? element.textContent.trim());

// with less motion, so that nothing changes but the focus
test.describe('the focus', () => {
  test.use({ contextOptions: { reducedMotion: 'reduce' } });

  test('goes through all of the page in reading order, and brings along the part it is in', async ({ page, landing }) => {
    await landing.visit();
    const order = [];
    await goThrough(page, async (focused) => {
      const name = await nameOf(focused);
      const part = await partOf(focused);
      await expect(landing.root, name).toHaveAttribute('data-part', part);
      await expect(focused, name).toBeInViewport({ ratio: 0.9 });
      order.push([part, name]);
    });
    const named = (part, names) => names.map((name) => [part, name]);
    expect(order).toEqual([
      ...named('top', DOOR), ...named('what', TOUR), ...named('play', PLAYER), ...named('rest', REST),
      ...named('install', INSTALL),
    ]);
  });

  test('shows on whatever has it', async ({ page, landing }) => {
    await landing.visit();
    await goThrough(page, async (focused) => {
      await expect(landing.root).toHaveAttribute('data-part', await partOf(focused));
      expect.soft(await pixelsOfFocus(page), await nameOf(focused)).toBeGreaterThan(60);
    });
  });
});

test('a screen reader finds a heading for each part, and the film told in words', async ({ page, landing }) => {
  await landing.visit();
  await expect(page.getByRole('heading')).toHaveText([
    'The rest of the room can wait.', 'What it does', 'Play it', 'And the rest.', 'Put it on your TV.',
  ]);
  await expect(page.locator('#play').getByRole('paragraph').first()).toHaveText(/^A short silent film in Cathode's own player\./);
  await expect(page.getByRole('group', { name: 'Player' })).toHaveCount(1);
  // what the TV puts on by itself is not read aloud, only what the visitor puts on
  await expect(page.locator('.remote p')).toHaveAttribute('aria-live', 'off');
  await landing.next.click();
  await expect(page.locator('.remote p')).toHaveAttribute('aria-live', 'polite');
  // every picture is only decoration: what it shows is in the words
  await expect(page.getByRole('img')).toHaveCount(0);
});
