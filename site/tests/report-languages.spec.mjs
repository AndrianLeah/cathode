// The page speaks the browser's language when Cathode has it, English otherwise. What it sends is in English.
import { readFileSync } from 'node:fs';
import { TEXTS } from '../assets/js/report/texts.js';
import { PHONE } from './landing.mjs';
import { CRASH, NO_CRASH, expect, named, test } from './report.mjs';

const RESOURCES = '../../feature/report/src/main/res';
const LANGUAGES = {
  'en-US': 'en', 'it-IT': 'it', 'de-AT': 'de', 'fr-CA': 'fr', 'es-MX': 'es', 'pt-PT': 'pt', 'nl-BE': 'nl', 'pl-PL': 'pl',
  'ru-RU': 'ru', 'uk-UA': 'uk', 'tr-TR': 'tr', 'ja-JP': 'ja', 'ko-KR': 'ko', 'zh-CN': 'zh-Hans', 'zh-TW': 'zh-Hant',
};

/** "Report a problem" as the TV has just said it. */
function onTheTV(language) {
  const folder = language === 'en' ? 'values' : `values-${language.startsWith('zh') ? `b+${language.replace('-', '+')}` : language}`;
  const strings = readFileSync(new URL(`${RESOURCES}/${folder}/strings.xml`, import.meta.url), 'utf8');
  return strings.match(/name="report_name">([^<]*)</)[1];
}

/** What is wider than its place: words cut or over the edge, a column under the other, or a page that moves sideways. */
const outOfTheirBox = (page) => page.evaluate(() => {
  const wide = [...document.querySelectorAll('h1, h2, p, label, a, button, dt, dd')]
    .filter((element) => element.checkVisibility() && !element.closest('.for-readers'))
    .filter((element) => {
      const { left, right } = element.getBoundingClientRect();
      return element.scrollWidth > element.clientWidth + 1 && getComputedStyle(element).display !== 'inline'
        || left < 0 || right > document.documentElement.clientWidth + 0.5;
    })
    .map((element) => element.textContent.trim());
  const buttons = [...document.querySelectorAll('.get')].filter((element) => element.checkVisibility())
    .filter((element) => element.scrollHeight > element.clientHeight + 1).map((element) => `too high: ${element.textContent}`);
  const says = document.querySelector('.says').getBoundingClientRect();
  const under = [...document.querySelectorAll('.send *')].filter((element) => element.checkVisibility())
    .map((element) => element.getBoundingClientRect()).some(({ right, top }) => says.width && top >= says.top && top < says.bottom && right > says.left);
  return [...wide, ...buttons, ...(under ? ['the first column, under the second'] : []), ...(document.documentElement.scrollWidth > innerWidth ? ['the page'] : [])];
});

for (const [locale, language] of Object.entries(LANGUAGES)) {
  test.describe(locale, () => {
    test.use({ locale });

    test('speaks it, and sends English', async ({ page, report }) => {
      await report.open(NO_CRASH.digits);
      await expect(page.locator('html')).toHaveAttribute('lang', language);
      await expect(report.title).toHaveText(onTheTV(language));
      await report.field.fill('x');
      const { body } = await report.form();
      expect(body).toBe(['x', '', '```', ...NO_CRASH.facts, '```'].join('\n'));
      await expect(page.locator('main')).not.toHaveText(/undefined|\{/);
      if (language !== 'en') {
        for (const english of ['Write it', 'What is wrong', 'Memory', 'Copy', 'Share', 'What the report says', 'GitHub is public']) {
          await expect(page.locator('main'), english).not.toContainText(english);
        }
      }
    });

    test.describe('when it did not load completely', () => {
      test.use({ broken: /words-1\.txt|console: Failed to load resource/ });

      test('says so in it, within its box', async ({ page, report }) => {
        await page.route('**/words-1.txt', (route) => route.abort());
        await page.setViewportSize({ width: 320, height: 640 });
        await report.open(CRASH.digits);
        await expect(report.lead).toHaveText(TEXTS[language].notLoaded.replace('\n', ' '));
        if (language !== 'en') await expect(report.lead).not.toContainText('did not load');
        expect(await outOfTheirBox(page)).toEqual([]);
      });
    });

    for (const [size, viewport] of [['320 wide', { width: 320, height: 640 }], ['a phone', PHONE.viewport], ['a desktop', { width: 1440, height: 900 }]]) {
      test(`nothing leaves its box: ${size}`, async ({ page, report }) => {
        await page.setViewportSize(viewport);
        for (const digits of [CRASH.digits, named('an uncertain ending').digits, '']) {
          await report.open(digits);
          expect.soft(await outOfTheirBox(page), digits.slice(0, 6)).toEqual([]);
          await page.goto('about:blank');
        }
      });
    }
  });
}

for (const [locale, language] of Object.entries({ 'sv-SE': 'en', 'zh-HK': 'zh-Hant', 'zh-Hant-SG': 'zh-Hant', 'zh-SG': 'zh-Hans', 'en-GB': 'en' })) {
  test.describe(locale, () => {
    test.use({ locale });
    test(`gets ${language}`, async ({ page, report }) => {
      await report.open(CRASH.digits);
      await expect(page.locator('html')).toHaveAttribute('lang', language);
    });
  });
}

test('the second language of a browser counts when Cathode lacks the first', async ({ page, report }) => {
  await page.addInitScript(() => {
    Object.defineProperty(Navigator.prototype, 'languages', { get: () => ['sv-SE', 'it', 'en'] });
  });
  await report.open(CRASH.digits);
  await expect(page.locator('html')).toHaveAttribute('lang', 'it');
});

test('every language has every text, with the same places in it', async () => {
  const { TEXTS } = await import('../assets/js/report/texts.js');
  expect(Object.keys(TEXTS).sort()).toEqual(Object.values(LANGUAGES).sort());
  const places = (texts) => Object.fromEntries(Object.entries(texts).map(([name, text]) => [name, text.match(/\{\w+\}/g) ?? []]));
  for (const [language, texts] of Object.entries(TEXTS)) expect(places(texts), language).toEqual(places(TEXTS.en));
});
