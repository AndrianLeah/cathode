// The room behind the page: drawn live by a graphics card, or from stills for a device that can't or shouldn't.
import { expect, test } from './landing.mjs';
import { coloursOf } from './pixels.mjs';

// small, for a machine that has to draw the live room by itself, and with a piece of wall that no word covers
test.use({ viewport: { width: 480, height: 270 } });

const WALL = { x: 250, y: 38, width: 130, height: 26 }; // over the TV, clear of any word
const LIVE = /(^| )live( |$)/;
const STILL = /(^| )plain( |$)/;

const sum = (colour) => colour.reduce((total, value) => total + value);

// what a device is, told to the page before its scripts run

function withoutWebGL() {
  const { getContext } = HTMLCanvasElement.prototype;
  HTMLCanvasElement.prototype.getContext = function without(kind, ...options) {
    return kind.startsWith('webgl') ? null : getContext.call(this, kind, ...options);
  };
}

function withCard(name) {
  const { getParameter } = WebGL2RenderingContext.prototype;
  WebGL2RenderingContext.prototype.getParameter = function ask(what) {
    const { UNMASKED_RENDERER_WEBGL } = this.getExtension('WEBGL_debug_renderer_info');
    return what === UNMASKED_RENDERER_WEBGL ? name : getParameter.call(this, what);
  };
}

function savingData() {
  Object.defineProperty(navigator, 'connection', { value: { saveData: true } });
}

/** The film shows a picture, and plays. Its words and controls are bright too, so they are left out. */
async function expectTheFilm(page, landing) {
  await landing.goTo('play');
  await expect(landing.playing).toBeVisible();
  await expect(landing.clock).not.toHaveText('0:00');
  await landing.play.click();
  await landing.seek(3);
  await page.locator('.player .over').evaluate((over) => { over.style.opacity = '0'; });
  const [picture] = await coloursOf(page, await page.locator('.glass').boundingBox());
  expect(sum(picture), 'the light of the film').toBeGreaterThan(0.1);
}

test.describe('drawn live', () => {
  test('is lit by what is on the TV, and by the moon once it is off', async ({ page, landing }) => {
    await landing.visit({ room: 'live' });
    await expect(landing.root).toHaveClass(LIVE);
    await expect(landing.root).not.toHaveClass(STILL);
    const screen = await landing.doorTV.boundingBox();
    const see = async () => {
      const [tv, wall] = await coloursOf(page, screen, WALL);
      return { tv: sum(tv), wall: sum(wall), warm: wall[0] > wall[2] };
    };
    await expect.poll(async () => (await see()).tv, 'the TV shows Home').toBeGreaterThan(0.3);
    const lit = await see();
    expect(lit.wall, 'the TV lights the wall').toBeGreaterThan(0.1);
    expect(lit.warm, "Home's light is warm").toBe(true);

    await landing.power.click();
    await expect.poll(async () => (await see()).tv, 'the TV is off').toBeLessThan(0.15);
    await expect.poll(async () => (await see()).wall, 'the wall is dark').toBeLessThan(lit.wall / 2);
    await expect.poll(async () => (await see()).warm, "the moon's light is cold").toBe(false);
  });

  test('gives way to stills when the graphics card is lost, and the film plays on', async ({ page, landing }) => {
    await landing.visit({ room: 'live' });
    await landing.goTo('play');
    await expect(landing.playing).toBeVisible();
    for (const canvas of ['.room', '.film']) {
      await page.locator(canvas).evaluate((element) => {
        element.getContext('webgl2').getExtension('WEBGL_lose_context').loseContext();
      });
    }
    await expect(landing.root).toHaveClass(STILL);
    await expect(page.locator('.room')).toBeHidden();
    await expect(landing.stillTV).toBeVisible();
    await expectTheFilm(page, landing);
  });

  test('gives way to stills when one of its files never comes', async ({ page, landing }) => {
    await page.route('**/light/back.webp', (route) => route.fulfill({ status: 200, body: 'not a picture' }));
    await landing.visit({ room: 'live' });
    await expect(landing.root).toHaveClass(STILL);
    await expect(landing.stillTV).toBeVisible();
  });

  test('gives way to stills at once for a visitor who asks for less motion too', async ({ page, landing }) => {
    await page.emulateMedia({ reducedMotion: 'reduce' });
    await landing.visit({ room: 'live' });
    await expect(landing.root).toHaveClass(LIVE);
    await page.locator('.room').evaluate((canvas) => {
      canvas.getContext('webgl2').getExtension('WEBGL_lose_context').loseContext();
    });
    await expect(landing.stillTV).toBeVisible();
    await expect.poll(async () => sum((await coloursOf(page, WALL))[0]), 'the TV lights the wall').toBeGreaterThan(0.1);
  });

  test.describe('by a slow device', () => {
    test.use({ viewport: { width: 160, height: 90 }, deviceScaleFactor: 2 });

    test('is drawn coarser in three steps, and then from stills', async ({ page, landing }) => {
      await page.addInitScript(withCard, 'A graphics card');
      await page.addInitScript(() => {
        // each frame seems to have taken a tenth of a second
        const request = window.requestAnimationFrame.bind(window);
        let now = 0;
        window.requestAnimationFrame = (draw) => request(() => draw(now += 100));

        // the pixels the room is drawn with, for each of the window's
        window.sizes = new Set();
        new MutationObserver((changes) => {
          for (const { target } of changes) {
            if (target.matches('.room')) window.sizes.add(target.width / target.clientWidth);
          }
        }).observe(document, { subtree: true, attributeFilter: ['width'] });
      });
      await landing.visit({ room: null });
      await expect(landing.root).toHaveClass(LIVE);
      await expect(landing.root).toHaveClass(STILL, { timeout: 40_000 });
      const steps = await page.evaluate(() => [...window.sizes].slice(-3));
      expect(steps).toEqual([1.5, 1, 0.75].map((step) => expect.closeTo(step, 1)));
    });
  });
});

test.describe('drawn from stills', () => {
  const devices = [
    ['without WebGL', withoutWebGL],
    ['without a graphics card', withCard, 'Google SwiftShader'],
    ['that saves data', savingData],
  ];
  for (const [which, ...device] of devices) {
    test(`for a device ${which}, and the film plays there too`, async ({ page, landing }) => {
      const asked = [];
      page.on('request', (request) => asked.push(request.url()));
      await page.addInitScript(...device);
      await landing.visit({ room: null });
      await expect(landing.root).toHaveClass(STILL);
      await expect(landing.root).not.toHaveClass(LIVE);
      await expect(landing.stillTV).toBeVisible();
      await expectTheFilm(page, landing);
      expect(asked.filter((url) => /light\/(back|front|sky|sun)/.test(url)), 'files of the live room').toEqual([]);
    });
  }

  test('still has a room without WebGL when the live one is asked for', async ({ page, landing }) => {
    await page.addInitScript(withoutWebGL);
    await landing.visit({ room: 'live' });
    await expect(landing.root).toHaveClass(STILL);
    await expectTheFilm(page, landing);
  });

  test('is lit by what is on the TV, and by the moon once it is off', async ({ page, landing }) => {
    await landing.visit();
    const see = async () => {
      const [wall] = await coloursOf(page, WALL);
      return { light: sum(wall), warm: wall[0] > wall[2] };
    };
    await expect.poll(async () => (await see()).light, 'the TV lights the wall').toBeGreaterThan(0.1);
    const lit = await see();
    expect(lit.warm, "Home's light is warm").toBe(true);
    await landing.power.click();
    await expect.poll(async () => (await see()).light, 'the wall is dark').toBeLessThan(lit.light / 2);
    await expect.poll(async () => (await see()).warm, "the moon's light is cold").toBe(false);
  });
});
