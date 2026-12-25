// How finely the live room is drawn, for screens and devices of every speed. Nothing here needs a browser.
import { expect, test } from '@playwright/test';
import { createPace } from '../assets/js/room/pace.js';

const DENSITIES = [2, 1.5, 1, 0.75];

/** Draws for some seconds, each frame as long as `long` says for the density. Returns every density used, in order. */
function draw(pace, seconds, long) {
  const used = [pace.density];
  for (let time = 0; time < seconds * 1000 && !pace.tooSlow;) {
    const frame = long(pace.density);
    time += frame;
    if (pace.count(frame)) used.push(pace.density);
  }
  return used;
}

test('a device that keeps up draws as finely as it can', () => {
  const pace = createPace(DENSITIES);
  expect(draw(pace, 60, () => 16.7)).toEqual([2]);
});

test('one that falls behind draws coarser until it keeps up', () => {
  const pace = createPace(DENSITIES);
  expect(draw(pace, 60, (density) => (density > 1 ? 50 : 16.7))).toEqual([2, 1.5, 1]);
  expect(pace.tooSlow).toBe(false);
});

test('one that no drawing helps gets stills', () => {
  const pace = createPace(DENSITIES);
  draw(pace, 60, () => 80);
  expect(pace.tooSlow).toBe(true);
});

for (const [screen, hertz] of [['a phone that saves power', 30], ['a TV', 24]]) {
  test(`${screen}, at ${hertz} frames a second, is not a slow device`, () => {
    const pace = createPace(DENSITIES);
    draw(pace, 60, () => 1000 / hertz);
    expect(pace.density).toBe(2);
    expect(pace.tooSlow).toBe(false);
  });
}

test('coming back to a hidden tab, or from sleep, changes nothing', () => {
  const pace = createPace(DENSITIES);
  for (let visit = 0; visit < 10; visit++) {
    expect(pace.count(600_000)).toBe(false);
    expect(draw(pace, 3, () => 16.7)).toEqual([2]);
  }
});
