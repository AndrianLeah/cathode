#!/usr/bin/env node
/**
 * Takes the pictures that the page itself makes, into build/landing/: the room lit by the TV (day.png) and by the moon
 * (night.png), which pictures.py turns into the still room, and the page's door as links show it: links to the page
 * (share.png) and to the repository (social-preview.png).
 *
 * Usage: node design/landing/capture.mjs, then python3 design/landing/pictures.py --captured
 * Needs Chrome, a graphics card, and the packages of site/tests.
 */
import { mkdirSync, writeFileSync } from 'node:fs';
import { createRequire } from 'node:module';
import { fileURLToPath } from 'node:url';

const folder = (path) => fileURLToPath(new URL(path, import.meta.url));
const { chromium } = createRequire(folder('../../site/tests/package.json'))('@playwright/test');

const SITE = 'http://cathode.test/'; // answered from site/, without a server
// A page with nothing but a canvas, and the words that the page's scripts expect to find.
const EMPTY = '<!doctype html><script id="words" type="application/json">{}</script><canvas></canvas>';
const OUT = folder('../../build/landing/');

const browser = await chromium.launch({
  channel: 'chrome',
  args: ['--force-color-profile=srgb', '--ignore-gpu-blocklist', '--enable-gpu'],
});

async function open(address, size) {
  const page = await browser.newPage({ viewport: size, reducedMotion: 'reduce' });
  await page.route(`${SITE}**`, (route) => {
    const path = new URL(route.request().url()).pathname.slice(1);
    if (path === 'empty') return route.fulfill({ contentType: 'text/html', body: EMPTY });
    return route.fulfill({ path: folder(`../../site/${path || 'index.html'}`) });
  });
  await page.goto(SITE + address);
  return page;
}

/** The whole wall, evenly lit: by a grey screen, or by the window at night. */
function drawRoom(light) {
  return async (page) => {
    const address = await page.evaluate(async (at) => {
      const { createRoom } = await import('/assets/js/room/room.js');
      const { WALL } = await import('/assets/js/room/space.js');
      const canvas = document.querySelector('canvas');
      canvas.width = 1800;
      canvas.height = Math.round((canvas.width * WALL.height) / WALL.width);
      const room = await createRoom(canvas);
      await room.ready;
      const gain = 40;
      const scene = { frame: WALL, gain, grain: 1, vignette: 0 };
      if (at === 'night') {
        scene.sky = [0.33, 0.5, 1].map((value) => (value * 2.6) / gain);
        scene.moon = [0.042, 0.062, 0.11].map((value) => value / gain);
      }
      const screen = new Float32Array(16 * 9 * 3).fill(at === 'day' ? 0.32 : 0);
      room.draw({ light: screen, lateLight: screen, open: [0, 0, 0] }, scene);
      return canvas.toDataURL('image/png');
    }, light);
    return Buffer.from(address.split(',')[1], 'base64');
  };
}

mkdirSync(OUT, { recursive: true });
const empty = await open('empty', { width: 800, height: 600 });
for (const light of ['day', 'night']) writeFileSync(`${OUT}${light}.png`, await drawRoom(light)(empty));

// The size every service crops links' pictures to, and the one GitHub asks for.
const LINKS = { share: { width: 1200, height: 630 }, 'social-preview': { width: 1280, height: 640 } };
for (const [name, size] of Object.entries(LINKS)) {
  const page = await open('?room=live', size);
  // the links and the remote mean nothing in a picture
  await page.addStyleTag({ content: 'nav, .remote, .get { visibility: hidden }' });
  await page.locator('html.live').waitFor();
  await page.waitForLoadState('networkidle');
  await page.waitForTimeout(1500); // the last pictures reach the canvas
  await page.screenshot({ path: `${OUT}${name}.png` });
  await page.close();
}

await browser.close();
console.log(`Captured in ${OUT}: day.png, night.png, ${Object.keys(LINKS).map((name) => `${name}.png`).join(', ')}`);
