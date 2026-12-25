// Where the camera stands in each part of the page, so that the TV hangs where the words leave it room.
import { clamp, mix } from './kit.js';
import { BORDER, DISTANCE, EYE, SCREEN, TV } from './room/space.js';

/** The parts of the page, in order. Their numbers are how far down the walk they are. */
export const PARTS = ['top', 'what', 'play', 'rest', 'install'];
export const [TOP, WHAT, PLAY, REST, INSTALL] = PARTS.keys();

const FOOT = BORDER.foot / TV.width; // of the TV's width

/** The window is taller than wide: the TV hangs over the words, not beside them. */
const tallWindow = matchMedia('(max-aspect-ratio: 13/10)');
export const isTall = () => tallWindow.matches;

/**
 * Measures the window. A place says how the TV stands in it: `size` its width, `x` and `y` its middle, all as parts of
 * the window; `shift` how far the lens is moved up, which keeps the sofa low; `fade` where the room turns to black,
 * down the window; `dusk` how much darker its top is.
 */
export function measure({ canvas, parts, words }) {
  const width = canvas.clientWidth || innerWidth;
  const height = canvas.clientHeight || innerHeight; // the tallest the window gets, on a phone whose bars hide
  const seen = innerHeight;
  const frame = isTall() ? tallFrame(width, height) : wideFrame(width / height);
  const own = {
    size: TV.width / frame.width,
    x: (TV.left + TV.width / 2 - frame.left) / frame.width,
    y: (frame.top - TV.top + TV.height / 2) / frame.height,
    shift: 0,
    fade: [1.3, 1.6],
    dusk: 0,
  };

  const boxOf = (place) => {
    const w = place.size * width;
    const h = (w * 9) / 16;
    return { left: place.x * width - w / 2, top: (place.y - place.shift) * height - h / 2, width: w, height: h };
  };
  /** Where the TV's black border ends, down the window. */
  const footOf = (place) => {
    const box = boxOf(place);
    return box.top + box.height + FOOT * box.width;
  };

  function tallPlaces() {
    const small = width < 600;
    const tvHeight = (own.size * width * 9) / 16;
    const at = (top, size = own.size) => {
      const h = (size * width * 9) / 16;
      const foot = (top + h + FOOT * size * width) / height;
      const shift = own.y - (top + h / 2) / height;
      const end = (frame.top - shift * frame.height + 0.6) / frame.height; // where the room's picture ends
      const fade = [Math.min(foot + 0.02, end - 0.16), Math.min(foot + 0.17, end - 0.01)];
      return { ...own, size, x: 0.5, shift, fade, end };
    };
    const below = words.offsetTop + words.offsetHeight + 24;
    const door = at(Math.max(below, Math.min(below + 40, seen - 150 - tvHeight)));
    // at the door the sofa is seen, so the room goes on to its end; the words stand on a darker wall
    door.fade = [door.end - 0.16, door.end - 0.01];
    door.dusk = 0.5;
    const upper = at(small ? 84 : 96);
    return [door, upper, at(small ? 76 : 90, small ? 0.945 : 0.86), at(-tvHeight * 0.45), upper];
  }

  function widePlaces() {
    const low = height < 520;
    const fits = (most, room) => Math.min(most, ((height - room) * 16) / 9 / width);
    const at = (size, x, y) => ({ ...own, size, x, shift: own.y - y });
    const closer = fits(0.565, low ? 60 : 190);
    return [
      own,
      at(closer, 0.955 - closer / 2, 0.485),
      at(fits(0.9, low ? 34 : 148), 0.5, low ? 0.485 : 0.492),
      at(Math.max(0.62, own.size * 1.2), 0.945, 0.5),
      own,
    ];
  }

  const places = isTall() ? tallPlaces() : widePlaces();
  const tops = parts.map((part) => part.offsetTop);
  const ends = parts.map((part, i) => tops[i] + part.offsetHeight - seen);

  /** How far down the walk the page is scrolled. A whole number is a part at rest, a half is between two. */
  function walked(scroll) {
    const i = Math.max(0, tops.findLastIndex((top) => scroll >= top - 1));
    return i === parts.length - 1 ? i : i + clamp((scroll - ends[i]) / seen);
  }

  /** The place between two parts. */
  function placeAt(position) {
    const i = Math.min(parts.length - 2, Math.floor(position));
    const [a, b] = [places[i], places[i + 1]];
    const t = position - i;
    const eased = t * t * (3 - 2 * t);
    const between = (key) => mix(a[key], b[key], eased);
    return {
      size: between('size'),
      x: between('x'),
      y: between('y'),
      shift: between('shift'),
      dusk: between('dusk'),
      fade: a.fade.map((from, k) => mix(from, b.fade[k], eased)),
    };
  }

  /** The part of the wall the canvas shows, and where the camera stands so that the TV is in its place. */
  function viewOf(place) {
    const forward = DISTANCE.screen * (1 - TV.width / (place.size * frame.width));
    const left = (DISTANCE.screen - forward) / DISTANCE.wall;
    return {
      frame: { ...frame, top: frame.top - place.shift * frame.height },
      camera: {
        x: SCREEN.x - (frame.left + place.x * frame.width - EYE.x) * left,
        z: SCREEN.z - (frame.top - place.y * frame.height - EYE.z) * left,
        forward,
      },
    };
  }

  return { width, height, seen, places, boxOf, footOf, walked, placeAt, viewOf };
}

/** The part of the wall a wide window shows, from the door. */
function wideFrame(ratio) {
  const width = 4.8;
  const height = width / ratio;
  return { left: -2.3, top: -0.42 + Math.max(0, 2.35 - height) * 0.55 + height, width, height };
}

/** The same for a tall window, which looks at the TV alone. */
function tallFrame(windowWidth, windowHeight) {
  const ratio = windowWidth / Math.max(windowHeight, windowWidth / 1.29);
  const width = mix(2.32, 3, clamp((ratio - 0.56) / 0.3));
  const height = width / ratio;
  const foot = Math.max(-0.63, -0.46 - (height - 3.2) * 0.25);
  return {
    left: TV.left + TV.width / 2 - width / 2,
    top: foot + height,
    width,
    height: (width * windowHeight) / windowWidth,
  };
}
