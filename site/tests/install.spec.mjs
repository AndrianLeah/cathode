// Put it on your TV: the downloads, and the TV that wakes for them.
import { REPOSITORY, expect, test } from './landing.mjs';

const LATEST = `${REPOSITORY}/releases/latest/download`;

test('gives the file for every TV, and the one for a 64-bit TV', async ({ page, landing }) => {
  await landing.visit();
  await expect(landing.download).toHaveAttribute('href', `${LATEST}/cathode-armeabi-v7a.apk`);
  await expect(landing.download64).toHaveAttribute('href', `${LATEST}/cathode-arm64-v8a.apk`);
  await expect(page.locator('a[href$=".apk"]')).toHaveCount(2);
});

test('leads to the ways to install it and to the source', async ({ page, landing }) => {
  await landing.visit();
  const links = page.locator('#install');
  await expect(links.getByRole('link', { name: 'Install it with adb' })).toHaveAttribute('href', `${REPOSITORY}#installing`);
  await expect(links.getByRole('link', { name: 'GPL-3.0' })).toHaveAttribute('href', `${REPOSITORY}/blob/main/LICENSE`);
  await expect(links.getByRole('link', { name: 'Source' })).toHaveAttribute('href', REPOSITORY);
});

for (const file of ['download', 'download64']) {
  const name = file === 'download' ? '"Download APK"' : '"64-bit APK"';

  test(`pointing at ${name} wakes the TV with Home, and leaving it lets it sleep`, async ({ page, landing }) => {
    await landing.visit({ at: 'install' });
    await expect(landing.root).toHaveAttribute('data-tv', 'off');

    await landing[file].hover();
    await expect(landing.root).toHaveAttribute('data-tv', 'on');
    await expect(landing.stillTV.locator('img')).toHaveAttribute('src', /screens\/home\.webp$/);
    await expect(landing.stillTV.locator('img')).toHaveCSS('opacity', '1');

    await page.mouse.move(5, 5);
    await expect(landing.root).toHaveAttribute('data-tv', 'off');
  });

  test(`the focus on ${name} wakes the TV, and leaving it lets it sleep`, async ({ landing }) => {
    await landing.visit({ at: 'install' });
    await landing[file].focus();
    await expect(landing.root).toHaveAttribute('data-tv', 'on');
    await landing[file].blur();
    await expect(landing.root).toHaveAttribute('data-tv', 'off');
  });
}

test('the TV wakes with Home also when the focus gets to a download from the part before', async ({ page, landing }) => {
  await landing.visit();
  await landing.goTo('play');
  await expect(landing.playing).toBeVisible();
  await landing.goTo('rest');
  await page.getByRole('link', { name: 'read or change' }).focus();
  await page.keyboard.press('Tab');
  await expect(landing.download).toBeFocused();
  await expect(landing.root).toHaveAttribute('data-part', 'install');
  await expect(landing.root).toHaveAttribute('data-tv', 'on');
  await expect(landing.stillTV.locator('img')).toHaveAttribute('src', /screens\/home\.webp$/);
});

test('the TV turns on and off when it is pressed', async ({ landing }) => {
  await landing.visit({ at: 'install' });
  await expect(landing.installTV).toHaveAccessibleName('Turn the TV on');
  await landing.installTV.click();
  await expect(landing.root).toHaveAttribute('data-tv', 'on');
  await expect(landing.installTV).toHaveAccessibleName('Turn the TV off');
  await landing.installTV.click();
  await expect(landing.root).toHaveAttribute('data-tv', 'off');
});

test.describe("in a TV's browser", () => {
  test.use({ viewport: { width: 960, height: 540 } });

  test('the download is two presses away from the top', async ({ page, landing }) => {
    await landing.visit();
    const get = page.getByRole('link', { name: 'Get Cathode' });
    await expect(get).toBeInViewport({ ratio: 1 });
    await get.press('Enter');
    await expect(landing.root).toHaveAttribute('data-part', 'install');
    await expect(landing.download).toBeInViewport({ ratio: 1 });
    await page.keyboard.press('Tab');
    await expect(landing.download).toBeFocused();
    await expect(landing.root).toHaveAttribute('data-tv', 'on');
  });
});
