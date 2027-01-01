// On the sofa: the film and the buttons of Cathode's player.
import { REPOSITORY, expect, test } from './landing.mjs';

test('the film starts when the visitor arrives, and waits for them while they are away', async ({ page, landing }) => {
  await page.clock.install();
  await landing.visit();
  await expect(landing.play).toHaveAccessibleName('Play');
  await landing.goTo('play');
  await expect(landing.playing).toBeVisible();
  await landing.press('PageDown');
  await expect(landing.clock).toHaveText('0:06');

  await landing.goTo('rest');
  await landing.stopTime();
  await landing.pass(8);
  await landing.goTo('play');
  await landing.pass(1.5); // the TV opens first
  await expect(landing.playing).toBeVisible();
  await expect(landing.chapter).toHaveText('Beside the video'); // with those 8 seconds it would be the next one
  await expect(landing.clock).not.toHaveText('0:06');
});

test('a film that was paused stays paused after going away and back', async ({ landing }) => {
  await landing.visit();
  await landing.sitDownAndPause();
  await landing.goTo('rest');
  await landing.goTo('play');
  await expect(landing.player).toHaveClass(/here/);
  await expect(landing.play).toHaveAccessibleName('Play');
});

test('a film that was paused and started again from a chapter plays on after going away and back', async ({ page, landing }) => {
  await landing.visit();
  await landing.sitDownAndPause();
  const { x, y } = await landing.pointOf(10);
  await page.mouse.move(x, y);
  await page.locator('.chapters button').nth(1).click();
  await expect(landing.playing).toBeVisible();
  await landing.goTo('rest');
  await landing.goTo('play');
  await expect(landing.playing).toBeVisible();
});

test('the page stays where it is when its window comes back to the front', async ({ landing }) => {
  await landing.visit();
  await landing.sitDownAndPause();
  await landing.goTo('install');
  const at = await landing.scrolled();
  await expect(landing.play).toBeFocused();
  // what a browser does: the focus stays on its element while the window is away, and comes to it again
  await landing.play.evaluate((button) => {
    for (const event of ['focusout', 'focusin']) button.dispatchEvent(new FocusEvent(event, { bubbles: true }));
  });
  await landing.drawn();
  expect(await landing.scrolled()).toBe(at);
  // but the player's next button does bring it along
  await landing.nextChapter.focus();
  await expect(landing.root).toHaveAttribute('data-part', 'play');
});

test('the play button, the picture and the keys all play and pause', async ({ page, landing }) => {
  await landing.visit();
  await landing.goTo('play');
  await expect(landing.playing).toBeVisible();

  const ways = [
    () => landing.play.click(),
    () => page.locator('.glass').click({ position: { x: 300, y: 200 } }),
    () => landing.bar.press('Enter'),
    () => landing.bar.press('Space'),
    () => landing.play.press('Enter'),
    () => landing.play.press('Space'),
  ];
  let playing = true;
  for (const change of ways) {
    await change();
    playing = !playing;
    await expect(landing.play).toHaveAccessibleName(playing ? 'Pause' : 'Play');
    await expect(landing.player).toHaveClass(playing ? /^(?!.*paused)/ : /paused/);
  }
});

test('while it is paused the film stands still', async ({ page, landing }) => {
  await page.clock.install();
  await landing.visit();
  await landing.sitDownAndPause();
  await landing.press('PageDown');
  await expect(landing.clock).toHaveText('0:05');
  await landing.stopTime();
  await landing.pass(3);
  await expect(landing.clock).toHaveText('0:05');
  await landing.play.click();
  await landing.pass(3);
  await expect(landing.clock).toHaveText('0:08');
});

test('the chapter buttons go from chapter to chapter', async ({ landing }) => {
  await landing.visit();
  await landing.sitDownAndPause();
  await landing.press('Home');
  await expect(landing.chapter).toHaveText('The remote');
  for (const [chapter, starts] of [['Beside the video', '0:05'], ['The skip button', '0:15'], ['Lights out', '0:26']]) {
    await landing.nextChapter.click();
    await expect(landing.chapter).toHaveText(chapter);
    await expect(landing.clock).toHaveText(starts);
  }

  await landing.press('ArrowRight');
  await landing.previousChapter.click();
  await expect(landing.clock).toHaveText('0:26'); // well into a chapter: back to its start
  await landing.previousChapter.click();
  await expect(landing.chapter).toHaveText('The skip button');
});

test.describe('beside the video', () => {
  test('the comments, and then the live chat, come and go with the film', async ({ page, landing }) => {
    const [comments, chat] = [page.locator('.pane .comments'), page.locator('.pane .chat')];
    await landing.visit();
    await landing.sitDownAndPause();
    await landing.press('Home');
    await expect(landing.comments).toHaveAttribute('aria-pressed', 'false');
    await expect(page.locator('.pane')).toHaveCSS('opacity', '0');

    await landing.seek(7);
    await expect(landing.comments).toHaveAttribute('aria-pressed', 'true');
    await expect(page.locator('.pane')).toHaveCSS('opacity', '1');
    await expect(comments).toHaveCSS('opacity', '1');
    await expect(chat).toHaveCSS('opacity', '0');

    await landing.seek(12);
    await expect(comments).toHaveCSS('opacity', '0');
    await expect(chat).toHaveCSS('opacity', '1');

    await landing.seek(17);
    await expect(landing.comments).toHaveAttribute('aria-pressed', 'false');
    await expect(page.locator('.pane')).toHaveCSS('opacity', '0');
  });

  for (const [when, seconds] of [['in the first chapter', 1], ['in the marked part', 20], ['near the end', 33]]) {
    test(`"Comments" opens and closes them ${when}`, async ({ page, landing }) => {
      await landing.visit();
      await landing.sitDownAndPause();
      await landing.seek(seconds);
      await landing.comments.click();
      await expect(landing.comments).toHaveAttribute('aria-pressed', 'true');
      await expect(page.locator('.pane')).toHaveCSS('opacity', '1');
      await landing.comments.click();
      await expect(landing.comments).toHaveAttribute('aria-pressed', 'false');
      await expect(page.locator('.pane')).toHaveCSS('opacity', '0');
    });
  }

  test('"Comments" closes those the film has opened', async ({ landing }) => {
    await landing.visit();
    await landing.sitDownAndPause();
    await landing.seek(7);
    await landing.comments.click();
    await expect(landing.comments).toHaveAttribute('aria-pressed', 'false');
  });
});

test.describe('the marked part', () => {
  test('"Skip" is there only in it, and jumps over it', async ({ landing }) => {
    await landing.visit();
    await landing.sitDownAndPause();
    await landing.seek(17);
    await expect(landing.skip).toBeHidden();
    await landing.seek(20);
    await expect(landing.skip).toBeVisible();
    await landing.skip.click();
    await expect(landing.clock).toHaveText('0:23');
    await expect(landing.skip).toBeHidden();
    expect(await landing.caption()).not.toContain('This is not it.');
  });

  test('is skipped by the film itself when nobody does', async ({ page, landing }) => {
    await page.clock.install();
    await landing.visit();
    await landing.sitDownAndPause();
    await landing.seek(21.5);
    await landing.stopTime();
    await landing.play.click();
    await landing.pass(1);
    await expect(landing.clock).toHaveText('0:23'); // without it, 0:22
    await expect(landing.playing).toBeVisible();
  });
});

test.describe('at the end', () => {
  test('the lights go out', async ({ page, landing }) => {
    await landing.visit();
    await landing.sitDownAndPause();
    await landing.seek(28);
    await expect.poll(landing.moonlight).toBe(0);
    await expect(page.locator('.tube')).toHaveCSS('visibility', 'visible');
    await landing.seek(34);
    await expect(page.locator('.tube')).toHaveCSS('visibility', 'hidden');
    await expect.poll(landing.moonlight).toBeGreaterThan(0.5);
  });

  test('"Up next" offers the app, its source and the film again', async ({ page, landing }) => {
    await landing.visit();
    await landing.goTo('play');
    await expect(landing.playing).toBeVisible();
    await landing.press('End', 'ArrowLeft');
    await expect(landing.upNext).toBeHidden();
    await landing.play.click();
    await expect(landing.upNext).toBeVisible();
    await expect(landing.play).toHaveAccessibleName('Play again');
    const cards = page.getByRole('group', { name: 'Up next' });
    await expect(cards.getByRole('link', { name: 'Read the source code' })).toHaveAttribute('href', REPOSITORY);
    await expect(cards.getByRole('button', { name: 'Watch this again' })).toBeVisible();
    await cards.getByRole('link', { name: 'Put it on your TV' }).click();
    await expect(landing.root).toHaveAttribute('data-part', 'install');
  });

  test('the left and right keys go from card to card', async ({ page, landing }) => {
    await landing.visit();
    await landing.goTo('play');
    await landing.press('End');
    await expect(landing.upNext).toBeVisible();
    const cards = landing.upNext.locator('.card');
    await cards.first().focus();
    for (const [key, index] of [['ArrowRight', 1], ['ArrowRight', 2], ['ArrowRight', 2], ['ArrowLeft', 1]]) {
      await page.keyboard.press(key);
      await expect(cards.nth(index)).toBeFocused();
      await expect(cards.nth(index)).toHaveClass(/\bon\b/);
      await expect(landing.upNext.locator('.card.on')).toHaveCount(1);
    }
  });

  for (const way of ['"Watch this again"', 'the play button']) {
    test(`${way} starts the film over`, async ({ landing }) => {
      await landing.visit();
      await landing.goTo('play');
      await landing.press('End');
      await expect(landing.upNext).toBeVisible();
      await (way === 'the play button' ? landing.play : landing.upNext.getByRole('button')).click();
      await expect(landing.upNext).toBeHidden();
      await expect(landing.playing).toBeFocused();
      await expect(landing.chapter).toHaveText('The remote');
      await expect(landing.clock).not.toHaveText('0:00');
    });
  }

  test('the film starts over by itself after a while, but not under a card that is used', async ({ page, landing }) => {
    await page.clock.install();
    await landing.visit();
    await landing.goTo('play');
    await landing.press('End');
    await expect(landing.upNext).toBeVisible();
    await landing.upNext.getByRole('button', { name: 'Watch this again' }).focus();
    await landing.stopTime();
    await landing.pass(16);
    await expect(landing.upNext).toBeVisible();
    await landing.play.focus();
    await landing.pass(1);
    await expect(landing.upNext).toBeHidden();
    await expect(landing.playing).toBeVisible();
  });
});
