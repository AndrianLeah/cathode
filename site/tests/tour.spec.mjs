// What it does: four lines that follow each other until one is chosen, each with its screen on the TV.
import { SMALL, expect, test } from './landing.mjs';

const LINES = [
  { line: 'Pick up where you left off.', says: /^Home brings videos picked for you/, screen: 'home' },
  { line: 'A red dot means something new.', says: /^Your channels stand in one column/, screen: 'subscriptions' },
  { line: 'Type it, or say it.', says: /^Cathode has its own keyboard/, screen: 'search' },
  { line: 'One sofa, many accounts.', says: /^Each one keeps its own settings/, screen: 'accounts' },
];

/** Waits until the lines have found their places: a click on one that still moves would scroll the page to reach it. */
const settled = (page) => page.locator('.tour').evaluate((tour) => (
  Promise.allSettled(tour.getAnimations({ subtree: true }).map((animation) => animation.finished))));

/** One line is chosen: it alone shows its sentence, and the TV its screen. */
async function expectLine(page, landing, { line, says, screen }) {
  await expect(landing.chosenLine).toHaveText(line);
  await expect(landing.chosenLine).toHaveAttribute('aria-pressed', 'true');
  await expect(page.locator('.tour [aria-pressed="true"]')).toHaveCount(1);
  await expect(page.locator('.tour p:visible')).toHaveText(says);
  await expect(landing.stillTV.locator('img')).toHaveAttribute('src', new RegExp(`screens/${screen}\\.webp$`));
  await settled(page);
}

test.describe('nobody has chosen yet', () => {
  test.use(SMALL);

  for (const room of ['still', 'live']) {
    test(`the lines follow each other, six seconds each, in the ${room} room`, async ({ page, landing }) => {
      await page.clock.install();
      await landing.visit({ room });
      await landing.stopTime();
      await landing.goTo('what');
      await landing.pass(4);
      await expect(landing.chosenLine).toHaveText(LINES[0].line);
      await landing.pass(2);
      await expect(landing.chosenLine).toHaveText(LINES[1].line);
      if (room === 'live') return; // it draws every frame of these seconds: one change is enough to see that they count
      await landing.pass(4);
      await expect(landing.chosenLine).toHaveText(LINES[1].line);
      await landing.pass(2);
      await expect(landing.chosenLine).toHaveText(LINES[2].line);
    });
  }
});

test('each line shows its sentence and its screen when it is chosen', async ({ page, landing }) => {
  await landing.visit();
  await landing.goTo('what');
  await settled(page);
  for (const chosen of [...LINES].reverse()) {
    await landing.lines.filter({ hasText: chosen.line }).click();
    await expectLine(page, landing, chosen);
  }
});

test('a line that is chosen stays', async ({ page, landing }) => {
  await page.clock.install();
  await landing.visit();
  await landing.goTo('what');
  await landing.stopTime();
  await settled(page);
  await landing.lines.nth(3).click();
  await landing.pass(20);
  await expectLine(page, landing, LINES[3]);

  // also after going elsewhere and back
  await landing.goTo('rest');
  await landing.goTo('what');
  await landing.pass(7);
  await expectLine(page, landing, LINES[3]);
});

test('the up and down keys go from line to line, and the page stays where it is', async ({ page, landing }) => {
  await landing.visit();
  await landing.goTo('what');
  const at = await landing.scrolled();
  await landing.lines.first().focus();
  for (const [key, index] of [['ArrowDown', 1], ['ArrowDown', 2], ['ArrowUp', 1], ['ArrowUp', 0]]) {
    await page.keyboard.press(key);
    await expect(landing.lines.nth(index)).toBeFocused();
    await expectLine(page, landing, LINES[index]);
  }
  expect(await landing.scrolled()).toBe(at);
});

for (const [key, end] of [['ArrowUp', 'first'], ['ArrowDown', 'last']]) {
  test(`${key} on the ${end} line scrolls the page, as anywhere else`, async ({ page, landing }) => {
    await landing.visit();
    await landing.goTo('what');
    await settled(page);
    const at = await landing.scrolled();
    await landing.lines[end]().click();
    await page.keyboard.press(key);
    await expect.poll(async () => Math.sign(await landing.scrolled() - at)).toBe(key === 'ArrowUp' ? -1 : 1);
  });
}
