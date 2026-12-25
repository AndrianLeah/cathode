// Without scripts the page is black, and every word, picture and download is there.
import { PHONE, REPOSITORY, expect, test } from './landing.mjs';

// the page asks for its scripts ahead of time, and a browser that runs none refuses them
test.use({ javaScriptEnabled: false, broken: /^csp: .*\.js$/ });

for (const [size, device] of [['on a desktop', {}], ['on a phone', PHONE]]) {
  test.describe(size, () => {
    test.use(device);
    test.beforeEach(({ page }) => page.goto('./'));

    test('every word can be read', async ({ page }) => {
      const sentences = [
        'The rest of the room can wait.',
        'Cathode is a free, open-source app for watching videos on your Android TV, with nothing but the remote.',
        'Pick up where you left off.',
        'Home brings videos picked for you, and a red line on those you started says how far you got.',
        'A red dot means something new.',
        'Your channels stand in one column. The ones with new videos have a dot.',
        'Type it, or say it.',
        'Cathode has its own keyboard, laid out for a remote, and it takes your voice too.',
        'One sofa, many accounts.',
        'Each one keeps its own settings.',
        'And the rest.',
        'It works without signing in.',
        'Once linked, your phone can cast to it and wake the TV.',
        'Captions, quality and speed change while it plays.',
        'Updates install when you say so.',
        'All of it is open source, for anyone to read or change.',
        'Put it on your TV.',
        'Free, for Android TV 8 or later.',
        "In a browser from the TV's app store, open andrianleah.github.io/cathode and download it.",
        'Open the file. Android asks once to let the browser install apps: allow it.',
        "Unofficial. Built on SmartTube's engine.",
      ];
      for (const sentence of sentences) {
        await expect(page.locator('main').getByText(sentence, { exact: true }).locator('visible=true'), sentence).toHaveCount(1);
      }
    });

    test('the TV and the player are pictures, and the downloads work', async ({ page }) => {
      const pictures = page.getByRole('img', { name: /^Cathode's (Home|player)/ });
      await expect(pictures).toHaveCount(2);
      for (const picture of await pictures.all()) {
        await picture.scrollIntoViewIfNeeded();
        await expect(picture).toBeInViewport({ ratio: 0.5 });
        await expect(picture).toHaveJSProperty('complete', true);
        expect(await picture.evaluate((image) => image.naturalWidth)).toBe(1600);
        await expect(picture).toHaveCSS('border-top-color', 'rgb(5, 5, 5)');
      }
      for (const [name, file] of [['Download APK', 'armeabi-v7a'], ['64-bit APK', 'arm64-v8a']]) {
        const link = page.getByRole('link', { name });
        await expect(link).toBeVisible();
        await expect(link).toHaveAttribute('href', `${REPOSITORY}/releases/latest/download/cathode-${file}.apk`);
      }
    });

    test('the words keep clear of the edge of the window', async ({ page }) => {
      for (const words of ['.words', '.tour', '#rest h2', '.steps', 'footer']) {
        expect.soft((await page.locator(words).boundingBox()).x, words).toBeGreaterThanOrEqual(20);
      }
    });

    test('nothing is left that only a script would answer', async ({ page }) => {
      await expect(page.locator('.remote button, .player :is(button, a, [role]), .tv-button').locator('visible=true')).toHaveCount(0);
      await expect(page.getByRole('link', { name: 'Sit down' })).toBeVisible();
    });
  });
}
