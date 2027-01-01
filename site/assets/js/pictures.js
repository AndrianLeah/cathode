// The pictures that go on the TV, and the light each one gives.
import { clamp, loadBitmap } from './kit.js';

/** The TV lights the room as this many lamps, each with the colour of the picture before it. */
export const COLUMNS = 16;
export const ROWS = 9;

/** A picture is this small when its light is read. */
export const SMALL = { width: 64, height: 36 };
const TRIES = 5;

// what a byte of a picture's colour is worth as light
const LIGHT = Float32Array.from({ length: 256 }, (_, byte) => {
  const value = byte / 255;
  return value <= 0.04045 ? value / 12.92 : ((value + 0.055) / 1.055) ** 2.4;
});

const known = new Map();
const listeners = [];

/** Calls `listener` whenever a picture has come. */
export const onPicture = (listener) => listeners.push(listener);

/** What is on a canvas of SMALL's size, as light. */
export function lightOn(context) {
  const { data } = context.getImageData(0, 0, SMALL.width, SMALL.height);
  const colours = new Float32Array(SMALL.width * SMALL.height * 3);
  for (let i = 0; i < SMALL.width * SMALL.height; i++) {
    for (let c = 0; c < 3; c++) colours[i * 3 + c] = LIGHT[data[i * 4 + c]];
  }
  return colours;
}

/** The picture as light, in 64 by 36 colours. */
function shrink(bitmap) {
  const canvas = document.createElement('canvas');
  Object.assign(canvas, SMALL);
  const context = canvas.getContext('2d', { willReadFrequently: true });
  context.imageSmoothingQuality = 'high';
  context.drawImage(bitmap, 0, 0, SMALL.width, SMALL.height);
  return lightOn(context);
}

/** A picture of assets/, asked for once. `bitmap` and `colours` are there when `ready` settles. */
export function picture(path) {
  const held = known.get(path);
  if (held) return held;
  const made = { path, bitmap: null, colours: null };
  const load = async (tries) => {
    try {
      const bitmap = await loadBitmap(path);
      made.colours = shrink(bitmap);
      made.bitmap = bitmap;
      listeners.forEach((listener) => listener(made));
    } catch (problem) {
      if (tries <= 1) return console.warn(problem);
      await new Promise((resolve) => setTimeout(resolve, 3000));
      await load(tries - 1);
    }
  };
  known.set(path, made);
  made.ready = load(TRIES);
  return made;
}

/**
 * Adds to `sum`, sixteen by nine colours, the light of the part of a picture that shows: `x` and `y` its middle and
 * `width` how much of it is kept, 0 to 1. Returns false while the picture has not come.
 */
export function addLight(sum, { picture: { colours } = {}, part }, share = 1) {
  if (!colours) return false;
  const pixel = (at, size) => clamp(Math.trunc(at * size), 0, size - 1);
  for (let row = 0; row < ROWS; row++) {
    for (let column = 0; column < COLUMNS; column++) {
      const to = (row * COLUMNS + column) * 3;
      for (let k = 0; k < 9; k++) {
        const across = (column + ((k % 3) + 0.5) / 3) / COLUMNS - 0.5;
        const down = (row + (Math.floor(k / 3) + 0.5) / 3) / ROWS - 0.5;
        const x = pixel(part.x + across * part.width, SMALL.width);
        const y = pixel(part.y + down * part.width, SMALL.height);
        const from = (y * SMALL.width + x) * 3;
        for (let c = 0; c < 3; c++) sum[to + c] += (colours[from + c] / 9) * share;
      }
    }
  }
  return true;
}
