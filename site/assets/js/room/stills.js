// The room for a device that can't draw it live: two pictures, one lit by the TV and one by the moon.
// The lit one is a black picture with holes where light falls (design/landing/pictures.py makes it), so the colour laid
// under it becomes the colour of the light, and changing that costs nothing.
import { asset, clamp, toScreen } from '../kit.js';
import { TV, WALL } from './space.js';

const WIDTH = 1000; // of the pictures, as page.css lays them
const WARMTH = [1.06, 0.87, 0.7]; // the walls' own colour

/** Sets a style only when it changes, since every change makes the browser draw again. */
function setter(element, property) {
  let last;
  return (value) => {
    if (value !== last) element.style[property] = last = value;
  };
}

export function createStills({ room, lit, moonlit, screen }) {
  const image = screen.querySelector('img');
  const move = setter(room, 'transform');
  const dye = setter(lit, 'backgroundColor');
  const dim = setter(moonlit, 'opacity');
  lit.style.visibility = 'hidden';
  lit.querySelector('img').addEventListener('load', () => { lit.style.visibility = ''; });
  room.querySelectorAll('[data-src]').forEach((picture) => { picture.src = picture.dataset.src; });

  /** `opens` while the opening is on the TV. `box` is where the TV hangs in the window, `colour` the light it gives, `night` how dark the room is, 0 to 1. */
  return function draw({ box, tv, opens, colour, night }) {
    for (const side of ['left', 'top', 'width', 'height']) screen.style[side] = `${box[side]}px`;
    screen.classList.toggle('off', !tv.on);
    screen.classList.toggle('opening', opens);
    const picture = asset(tv.to.picture.path);
    if (tv.to.picture.bitmap && image.src !== picture) image.src = picture;

    const scale = box.width / TV.width;
    const left = box.left - (TV.left - WALL.left) * scale;
    const top = box.top - (WALL.top - TV.top) * scale;
    const size = (WALL.width * scale) / WIDTH;
    move(`translate(${left.toFixed(1)}px, ${top.toFixed(1)}px) scale(${size.toFixed(4)})`);

    const most = Math.max(...colour, 0.001);
    const day = clamp(tv.brightness / Math.max(tv.used, 0.012)) * (1 - night);
    const steps = colour.map((value, i) =>
      Math.round((255 * toScreen((value / most) * 0.97 + 0.03) * WARMTH[i] * day) / 4) * 4);
    dye(`rgb(${steps})`);
    dim((Math.round(night * 20) / 20).toFixed(2));
  };
}
