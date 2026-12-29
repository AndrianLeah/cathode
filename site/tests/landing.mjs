// What every test shares: the page by the names a visitor knows, and a watch on what goes wrong behind it.
import { expect, test as base } from '@playwright/test';

export { expect };

export const REPOSITORY = 'https://github.com/AndrianLeah/cathode';
export const TOUCH = { isMobile: true, hasTouch: true, deviceScaleFactor: 2 };
export const PHONE = { ...TOUCH, viewport: { width: 390, height: 844 } };
// For the live room on a machine without a graphics card, as GitHub's: there every pixel of every frame takes time.
export const SMALL = { viewport: { width: 320, height: 180 } };

// the film's length and how far the seek bar stands in from its box, as site/assets/js/player has them
const LENGTH = 35.5;
const EDGE = 12;

function createLanding(page) {
  const root = page.locator('html');
  const player = page.locator('.player');
  const inDoor = page.locator('#top');
  const inPlayer = (name) => player.getByRole('button', { name, exact: true });
  let stopped = false; // the page's time goes by only with pass()

  const landing = {
    /** <html>: data-part is the part of the page the visitor is in, data-tv whether the TV is on. */
    root,

    // at the door
    nowOn: page.locator('.remote b'),
    doorTV: inDoor.locator('.tv-button'),
    next: inDoor.getByRole('button', { name: 'Next video' }),
    previous: inDoor.getByRole('button', { name: 'Previous video' }),
    power: inDoor.getByRole('button', { name: 'Power' }),
    sitDown: inDoor.getByRole('link', { name: 'Sit down' }),

    // what it does
    lines: page.locator('.tour button'),
    chosenLine: page.locator('.tour .current button'),

    // the player
    player,
    clock: player.locator('.clock'),
    chapter: player.locator('.where'),
    title: player.locator('.over > .title'),
    buttons: player.locator('.row'),
    bar: player.getByRole('slider', { name: 'Seek' }),
    play: player.locator('.play'),
    playing: player.getByRole('button', { name: 'Pause', exact: true }),
    nextChapter: inPlayer('Next chapter'),
    previousChapter: inPlayer('Previous chapter'),
    comments: inPlayer('Comments'),
    captions: inPlayer('Captions'),
    skip: inPlayer('Skip'),
    upNext: page.locator('.up-next'),

    // put it on your TV
    download: page.getByRole('link', { name: 'Download APK' }),
    download64: page.getByRole('link', { name: '64-bit APK' }),
    installTV: page.locator('#install .tv-button'),

    // the room drawn from stills, where the page itself says what is on the TV and what colour the walls have
    stillTV: page.locator('.plain-tv'),
    walls: page.locator('.lit'),
    moonlight: () => page.locator('.moonlit').evaluate((window) => Number(getComputedStyle(window).opacity)),

    /** Opens the page and waits until it is drawn. `room` is still, live, or null for the page's own choice. */
    async visit({ room = 'still', at = '' } = {}) {
      await page.goto(`./${room ? `?room=${room}` : ''}${at && `#${at}`}`);
      await expect(root).toHaveAttribute('data-part', /./);
    },

    /** Waits until the page has drawn what it knows by now. */
    drawn: () => page.evaluate(() => new Promise((then) => {
      requestAnimationFrame(() => requestAnimationFrame(then));
    })),

    /** The colour the TV gives the walls. With less motion it is there at once, and nothing changes it but the TV. */
    wallColour: () => landing.walls.evaluate((walls) => getComputedStyle(walls).backgroundColor),

    /** Is at a part of the page at once, as a jump of the scroll bar. */
    async goTo(part) {
      await page.locator(`#${part}`).evaluate((section) => section.scrollIntoView({ behavior: 'instant' }));
      if (stopped) await landing.pass(1);
      await expect(root).toHaveAttribute('data-part', part);
    },

    /** Goes to the player and pauses its film, so that it stays where a test puts it. */
    async sitDownAndPause() {
      await landing.goTo('play');
      await landing.playing.click();
      await expect(landing.play).toHaveAccessibleName('Play');
    },

    /** Moves the film with keys on the seek bar. */
    async press(...keys) {
      for (const key of keys) await landing.bar.press(key);
    },

    /** Where on the window the bar has a moment of the film. */
    async pointOf(seconds) {
      const { x, y, width, height } = await landing.bar.boundingBox();
      return { x: x + EDGE + (seconds / LENGTH) * (width - 2 * EDGE), y: y + height / 2 };
    },

    /** Puts the film at a moment that the keys' steps don't reach, with a click on the bar, and leaves the bar. */
    async seek(seconds) {
      const { x, y } = await landing.pointOf(seconds);
      await page.mouse.click(x, y);
      await page.mouse.move(x, 5);
      await expect(player).not.toHaveClass(/seeking/);
    },

    /** The caption on the screen now, as far as it has been said. */
    caption: () => page.locator('.cue.now').evaluateAll((cues) => cues
      .flatMap((cue) => [...cue.querySelectorAll('.word, .sub')])
      .filter((word) => word.classList.contains('on') && getComputedStyle(word).visibility === 'visible')
      .map((word) => word.textContent)
      .join(' ')),

    scrolled: () => page.evaluate(() => scrollY),

    /** Stops the page's own time, which then goes by only with pass(). page.clock.install() comes before the visit. */
    async stopTime() {
      // it can stop only at a moment still to come, which for the page is one long frame away
      await page.clock.pauseAt(await page.evaluate(() => Date.now() + 5000));
      stopped = true;
    },

    async resumeTime() {
      await page.clock.resume();
      stopped = false;
    },

    /** Lets seconds go by for the page, in frames of a twentieth of one, the longest step it takes. */
    async pass(seconds) {
      for (let frame = 0; frame < seconds * 20; frame++) await page.clock.fastForward(50);
    },
  };
  return landing;
}

export const test = base.extend({
  /** What a test that breaks something expects to see broken. */
  broken: [null, { option: true }],

  landing: async ({ page }, use) => use(createLanding(page)),

  // no test may leave an error in the console, miss a file or ask another site for one
  watch: [async ({ context, baseURL, broken }, use) => {
    const wrong = [];
    const note = (what) => broken?.test(what) || wrong.push(what);
    context.on('weberror', (event) => note(`error: ${event.error()}`));
    context.on('console', (message) => {
      if (message.type() === 'error') note(`console: ${message.text()} ${message.location().url}`);
    });
    context.on('request', (request) => {
      if (!request.url().startsWith(baseURL) && !/^(data|blob):/.test(request.url())) note(`elsewhere: ${request.url()}`);
    });
    context.on('response', (response) => {
      if (response.status() >= 400) note(`${response.status()}: ${response.url()}`);
    });
    context.on('requestfailed', (request) => {
      // a picture the page has no more use for is dropped, which is no failure
      const reason = request.failure()?.errorText;
      if (reason !== 'net::ERR_ABORTED') note(`${reason}: ${request.url()}`);
    });
    await use();
    expect(wrong, 'errors and failed requests').toEqual([]);
  }, { auto: true }],
});
