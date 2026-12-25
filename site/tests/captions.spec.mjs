// The film's captions, which are its only voice.
import { expect, test } from './landing.mjs';

test.beforeEach(async ({ landing }) => {
  await landing.visit();
  await landing.sitDownAndPause();
});

test('say every sentence of the film in its time', async ({ landing }) => {
  const film = [
    [2, 'Left. Right.'],
    [4, 'Left. Right. OK. The remote is all you need.'],
    [8, 'Comments stand beside it. So do captions, quality and speed.'],
    [13, 'So does the live chat. And the video never stops.'],
    [17, 'Here comes the best part.'],
    [21, 'This is not it. Viewers marked this part, so you can skip it.'],
    [26, 'There it is. Cathode can also skip by itself.'],
    [34.5, 'And black is black. Pure black, for OLED screens.'],
  ];
  for (const [seconds, sentence] of film) {
    await landing.seek(seconds);
    await expect.poll(landing.caption).toBe(sentence);
  }
});

test('say it in seven languages', async ({ page, landing }) => {
  const languages = [
    [28, 'en', 'It speaks 15 languages.'],
    [28.7, 'it', 'Parla 15 lingue.'],
    [29.2, 'de', 'Spricht 15 Sprachen.'],
    [29.6, 'es', 'Habla 15 idiomas.'],
    [30.1, 'fr', 'Parle 15 langues.'],
    [30.5, 'pl', 'Zna 15 języków.'],
    [30.9, 'tr', '15 dil konuşuyor.'],
  ];
  for (const [seconds, language, sentence] of languages) {
    await landing.seek(seconds);
    await expect.poll(landing.caption).toBe(sentence);
    await expect(page.locator('.saying.on')).toHaveAttribute('lang', language);
  }
});

test('keep their black shape on the words after the window changes while the comments stand beside', async ({ page, landing }) => {
  await landing.seek(8);
  await expect(landing.player).toHaveClass(/beside/);
  await page.setViewportSize({ width: 1200, height: 800 });
  await landing.drawn();
  await landing.seek(17.5);
  await expect.poll(landing.caption).toBe('Here comes the best part.');
  const { box, words } = await page.locator('.cue.now').evaluate((cue) => {
    const all = [...cue.querySelectorAll('.word')].map((word) => word.getBoundingClientRect());
    const { left, right, top, bottom } = cue.querySelector('.box path').getBoundingClientRect();
    return {
      box: [left, top, right, bottom],
      words: [
        Math.min(...all.map((word) => word.left)), Math.min(...all.map((word) => word.top)),
        Math.max(...all.map((word) => word.right)), Math.max(...all.map((word) => word.bottom)),
      ],
    };
  });
  box.forEach((side, i) => expect(Math.abs(side - words[i]), 'from the words to the edge of the shape').toBeLessThan(12));
});

test('go away and come back with their button', async ({ page, landing }) => {
  const captions = page.locator('.captions');
  await landing.seek(4);
  await expect(landing.captions).toHaveAttribute('aria-pressed', 'true');
  await expect(captions).toHaveCSS('opacity', '1');
  await landing.captions.click();
  await expect(landing.captions).toHaveAttribute('aria-pressed', 'false');
  await expect(captions).toHaveCSS('opacity', '0');
  await landing.captions.click();
  await expect(landing.captions).toHaveAttribute('aria-pressed', 'true');
  await expect(captions).toHaveCSS('opacity', '1');
});
