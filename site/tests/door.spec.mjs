// At the door: what the page says first, its header, the TV and its remote.
import { REPOSITORY, expect, test } from './landing.mjs';

test('says what Cathode is, with its Home on the TV', async ({ page, landing }) => {
  await landing.visit();
  await expect(page).toHaveTitle('Cathode: videos on your Android TV');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('The rest of the room can wait.');
  await expect(page.locator('#top .lead')).toContainText('app for watching videos on your Android TV');
  await expect(landing.root).toHaveAttribute('data-tv', 'on');
  await expect(landing.nowOn).toHaveText('Home');
  await expect(landing.stillTV.locator('img')).toHaveAttribute('src', /screens\/home\.webp$/);
});

for (const [link, part] of [['What it does', 'what'], ['Play it', 'play'], ['Install', 'install'], ['Get Cathode', 'install']]) {
  test(`"${link}" leads to its part`, async ({ page, landing }) => {
    await landing.visit();
    await page.locator('#top').getByRole('link', { name: link, exact: true }).click();
    await expect(landing.root).toHaveAttribute('data-part', part);
    await expect(page.locator(`#${part}`)).toBeInViewport({ ratio: 0.5 });
    expect(new URL(page.url()).hash).toBe(`#${part}`);
  });
}

test('"Source" is the repository', async ({ page, landing }) => {
  await landing.visit();
  const header = page.getByRole('navigation', { name: 'Page' });
  await expect(header.getByRole('link', { name: 'Source' })).toHaveAttribute('href', REPOSITORY);
});

for (const seat of ['sitDown', 'doorTV']) {
  test(`${seat === 'sitDown' ? '"Sit down"' : 'pressing the TV'} leads to the player, which starts`, async ({ landing }) => {
    await landing.visit();
    await landing[seat].click();
    await expect(landing.root).toHaveAttribute('data-part', 'play');
    await expect(landing.playing).toBeVisible();
    await expect(landing.clock).not.toHaveText('0:00');
  });
}

test('the arrow keys scroll the page', async ({ page, landing }) => {
  await landing.visit();
  await page.keyboard.press('ArrowDown');
  await expect.poll(landing.scrolled).toBeGreaterThan(0);
});

test.describe('the remote', () => {
  test('changes what is on, and with it the colour of the room', async ({ page, landing }) => {
    await page.emulateMedia({ reducedMotion: 'reduce' });
    await landing.visit();
    const picture = landing.stillTV.locator('img');
    const atHome = await landing.wallColour();

    await landing.previous.click();
    await expect(landing.nowOn).toHaveText('Rain all night');
    await expect(landing.doorTV).toHaveAccessibleName(/^The TV, showing Rain all night/);
    await expect(picture).toHaveAttribute('src', /rain-window-live\.webp$/);
    await expect(landing.walls).not.toHaveCSS('background-color', atHome);

    await landing.next.click();
    await expect(landing.nowOn).toHaveText('Home');
    await expect(picture).toHaveAttribute('src', /screens\/home\.webp$/);
    await landing.next.click();
    await expect(landing.nowOn).toHaveText('Northern lights over a still lake');
  });

  test('turns the TV off, which leaves the moonlight, and on again', async ({ landing }) => {
    await landing.visit();
    await expect(landing.power).toHaveAttribute('aria-pressed', 'true');

    await landing.power.click();
    await expect(landing.power).toHaveAttribute('aria-pressed', 'false');
    await expect(landing.root).toHaveAttribute('data-tv', 'off');
    await expect(landing.stillTV.locator('img')).toHaveCSS('opacity', '0');
    await expect.poll(landing.moonlight).toBeGreaterThan(0.5);
    await expect(landing.doorTV).toHaveAccessibleName('The TV, off. Press to turn it on.');

    await landing.power.click();
    await expect(landing.power).toHaveAttribute('aria-pressed', 'true');
    await expect(landing.root).toHaveAttribute('data-tv', 'on');
    await expect.poll(landing.moonlight).toBe(0);
  });

  test('turns the TV on by changing what is on', async ({ landing }) => {
    await landing.visit();
    await landing.power.click();
    await landing.next.click();
    await expect(landing.root).toHaveAttribute('data-tv', 'on');
    await expect(landing.power).toHaveAttribute('aria-pressed', 'true');
  });

  test('is remembered while the page goes elsewhere', async ({ landing }) => {
    await landing.visit();
    await landing.power.click();
    await landing.goTo('what');
    await expect(landing.root).toHaveAttribute('data-tv', 'on');
    await landing.goTo('top');
    await expect(landing.root).toHaveAttribute('data-tv', 'off');
  });
});

test.describe('the TV itself', () => {
  test('changes with the left and right keys, and the page stays where it is', async ({ page, landing }) => {
    await landing.visit();
    await landing.doorTV.focus();
    await page.keyboard.press('ArrowRight');
    await expect(landing.nowOn).toHaveText('Northern lights over a still lake');
    await page.keyboard.press('ArrowLeft');
    await expect(landing.nowOn).toHaveText('Home');
    expect(await landing.scrolled()).toBe(0);
  });

  test('turns on when it is pressed while off', async ({ landing }) => {
    await landing.visit();
    await landing.power.click();
    await landing.doorTV.click();
    await expect(landing.root).toHaveAttribute('data-tv', 'on');
    await expect(landing.root).toHaveAttribute('data-part', 'top');
  });

  test('goes from video to video, until the remote is used', async ({ page, landing }) => {
    await page.clock.install();
    await landing.visit();
    await landing.stopTime();
    await expect(landing.nowOn).toHaveText('Home');
    for (const name of ['Northern lights over a still lake', 'Meteor shower, all night']) {
      await expect(async () => {
        await landing.pass(2);
        await expect(landing.nowOn).toHaveText(name, { timeout: 100 });
      }).toPass({ intervals: [10] });
    }

    await landing.next.click();
    await expect(landing.nowOn).toHaveText('Ten hours on an empty beach');
    await landing.pass(25); // twice as long as this video
    await expect(landing.nowOn).toHaveText('Ten hours on an empty beach');
  });
});
