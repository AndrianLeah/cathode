// Every word can be read over what is really behind it, whatever is on the TV.
import { PHONE, expect, test } from './landing.mjs';
import { contrasts } from './pixels.mjs';

async function expectReadable({ page, landing }, when) {
  await landing.drawn();
  const found = await contrasts(page);
  expect(found.length, `texts ${when}`).toBeGreaterThan(2);
  expect.soft(found.filter(({ contrast, needed }) => contrast < needed), `too faint ${when}`).toEqual([]);
}

for (const [size, device] of [['on a desktop', {}], ['on a phone', PHONE]]) {
  test.describe(size, () => {
    // with less motion each state is there at once, and stays
    test.use({ ...device, contextOptions: { reducedMotion: 'reduce' } });

    test('at the door, with each video on and with the TV off', async ({ page, landing }) => {
      await landing.visit();
      // once round, so that every picture has come
      for (let video = 0; video < 6; video++) await landing.next.click();
      await page.waitForLoadState('networkidle');

      for (let video = 0; video < 6; video++) {
        await landing.next.click();
        await expectReadable({ page, landing }, `with ${await landing.nowOn.textContent()}`);
      }
      await landing.power.click();
      await expectReadable({ page, landing }, 'with the TV off');
    });

    test('in what it does, with each line', async ({ page, landing }) => {
      await landing.visit({ at: 'what' });
      for (const line of await landing.lines.all()) await line.click();
      await page.waitForLoadState('networkidle');

      for (const line of await landing.lines.all()) {
        await line.click();
        await expectReadable({ page, landing }, `with "${await line.textContent()}"`);
      }
    });

    test('in the player, all through the film', async ({ page, landing }) => {
      await landing.visit({ at: 'play' });
      await page.waitForLoadState('networkidle');
      for (const seconds of [4, 8, 13, 17, 21, 26, 29.6, 34.5]) {
        await landing.seek(seconds);
        await expectReadable({ page, landing }, `at ${seconds} seconds`);
      }
      await landing.press('PageUp');
      await expectReadable({ page, landing }, 'with the chapters');
      await landing.press('End');
      await expect(landing.player).not.toHaveClass(/seeking/);
      await expectReadable({ page, landing }, 'at the end');
    });

    test('in the rest, and in the install steps with the TV off and on', async ({ page, landing }) => {
      await landing.visit({ at: 'rest' });
      await page.waitForLoadState('networkidle');
      await expectReadable({ page, landing }, 'in the rest');
      await landing.goTo('install');
      await expectReadable({ page, landing }, 'with the TV off');
      await landing.installTV.click();
      await expectReadable({ page, landing }, 'with the TV on');
    });
  });
}
