// One TV: what is on, how its picture opens and closes, and the light it gives the room.
import { clamp, isStill, mix, smooth } from './kit.js';
import { COLUMNS, ROWS, addLight, picture } from './pictures.js';

// Cathode's own opening: a point grows into a line, and the line into the picture.
const LINE = 0.185; // token cathode.motion.opening.line, in seconds
const SCREEN = 0.52; // token cathode.motion.opening.screen, in seconds
const PHOSPHOR = [1, 0.915, 0.7];

const NUMBERS = COLUMNS * ROWS * 3;
const PAST = 12; // frames of light that are remembered
const LATE = 0.13; // seconds after which the light reaches the corners of the room
const LAMPS = { stiffness: 190, damping: 0.82 };

const easeOut = (t) => 1 - (1 - t) ** 3;

/**
 * `programmes` is what can be on. Each has `shots`, or `now` and `light` when somebody else moves its picture (the
 * player does): now() says which picture and which part of it, light(sum, share) adds the light it gives.
 * The first `round` programmes follow each other while `auto` is true.
 */
export function createTV({ programmes, round, onChange }) {
  const zeros = () => new Float32Array(NUMBERS);
  const goal = zeros();
  const speed = zeros();
  const past = Array.from({ length: PAST }, zeros);

  const tv = {
    on: false,
    auto: false,
    index: 0,
    /** seconds of the opening that have gone by */
    opening: 0,
    /** how wide and how tall the picture is open, and how far it is from white to itself */
    open: [0, 0, 0],
    /** the picture before, the one now, and how far one has turned into the other */
    from: null,
    to: null,
    mix: 1,
    light: zeros(),
    lateLight: past[0],
    /** how bright the light is, and how bright the eye is used to */
    brightness: 0.05,
    used: 0.12,
    go,
    step,
    power: (on) => { tv.on = on; },
    /** The eye gets used to the light: a dark video opens it. */
    gain: () => 95 * (0.12 / Math.max(tv.used, 0.012)) ** 0.55,
  };

  let shot = 0; // which of the programme's shots is on, and for how long it has been
  let shotTime = 0;
  let fade = 0; // how long the last change takes, and how long ago it was
  let fadeTime = 1;
  let waiting = false;
  let latest = 0;

  const programme = () => programmes[tv.index];
  const shots = () => programme().shots;

  function cut(seconds) {
    const next = shots()[shot];
    if (tv.to?.picture.bitmap) tv.from = tv.to; // one that never came was never seen
    tv.to = { picture: picture(next.picture), part: { ...next.from } };
    fade = isStill() || !tv.opening ? 0 : seconds; // a TV that is off has nothing to fade from
    fadeTime = 0;
  }

  /** Puts a programme on. */
  function go(index) {
    tv.index = index;
    shot = 0;
    shotTime = 0;
    if (shots()) cut(0.18);
    onChange?.(index);
  }

  /** Asks for the pictures that come next. */
  function lookAhead() {
    const next = tv.index < round ? (tv.index + 1) % round : tv.index + 1;
    picture(shots()[(shot + 1) % shots().length].picture);
    if (programmes[next]?.shots) picture(programmes[next].shots[0].picture);
  }

  function playShots(dt) {
    const { from, to, seconds } = shots()[shot];
    const last = shots().length - 1;
    shotTime += dt;
    if (isStill()) return;

    // a programme of one shot moves there and back for as long as it is on
    const t = smooth(last ? (shotTime / seconds) * 0.9 + 0.05 : 0.5 - 0.5 * Math.cos((Math.PI * shotTime) / seconds));
    for (const side of ['x', 'y', 'width']) tv.to.part[side] = mix(from[side], to[side], t);

    if (shotTime <= seconds) return;
    if (shot < last) {
      shot++;
      shotTime = 0;
      cut(shots()[shot].fade ?? 0.06);
      lookAhead();
    } else if (tv.auto) {
      go((tv.index + 1) % round);
      lookAhead();
    } else if (last) {
      shot = last > 1 ? 1 : 0; // the first shot of a video is the app's own screen: it isn't shown again
      shotTime = 0;
      cut(0.06);
    }
  }

  /** The light the screen should give now. */
  function aim() {
    const [wide, tall, own] = tv.open;
    goal.fill(0);
    if (!wide) return;
    if (own > 0) {
      if (programme().light) {
        programme().light(goal, own);
      } else {
        addLight(goal, tv.to, own * tv.mix);
        if (tv.mix < 1 && tv.from) addLight(goal, tv.from, own * (1 - tv.mix));
      }
    }
    if (wide > 1 && tall > 1) return;
    const share = (i, count, size) =>
      clamp((Math.min((i + 1) / count, 0.5 + size / 2) - Math.max(i / count, 0.5 - size / 2)) * count);
    for (let row = 0; row < ROWS; row++) {
      for (let column = 0; column < COLUMNS; column++) {
        const covered = share(column, COLUMNS, wide) * share(row, ROWS, tall);
        const at = (row * COLUMNS + column) * 3;
        for (let c = 0; c < 3; c++) goal[at + c] = (goal[at + c] + PHOSPHOR[c] * (1 - own)) * covered;
      }
    }
  }

  /** The lamps follow the picture on springs, so a cut in the video washes over the room. */
  function follow(dt) {
    const { light } = tv;
    if (isStill() || !dt) {
      light.set(goal);
      past.forEach((frame) => frame.set(goal));
      tv.lateLight = light;
      return;
    }
    const steps = Math.ceil(dt / 0.005);
    const slice = dt / steps;
    const friction = 2 * LAMPS.damping * Math.sqrt(LAMPS.stiffness);
    for (let n = 0; n < steps; n++) {
      for (let i = 0; i < NUMBERS; i++) {
        speed[i] += (-LAMPS.stiffness * (light[i] - goal[i]) - friction * speed[i]) * slice;
        light[i] += speed[i] * slice;
      }
    }
    for (let i = 0; i < NUMBERS; i++) light[i] = Math.max(0, light[i]);
    latest = (latest + 1) % PAST;
    past[latest].set(light);
    tv.lateLight = past[(latest + PAST - clamp(Math.round(LATE / dt), 1, PAST - 1)) % PAST];
  }

  function look(dt) {
    let sum = 0;
    for (let i = 0; i < NUMBERS; i += 3) {
      sum += 0.2126 * tv.light[i] + 0.7152 * tv.light[i + 1] + 0.0722 * tv.light[i + 2];
    }
    tv.brightness = sum / (COLUMNS * ROWS);
    if (isStill() || !dt) tv.used = tv.brightness;
    else tv.used += (tv.brightness - tv.used) * (1 - Math.exp(-dt / (tv.brightness < tv.used ? 1.4 : 0.55)));
  }

  function step(seconds) {
    let dt = seconds;
    if (programme().now) {
      tv.from = null;
      tv.to = programme().now();
    } else if (!tv.to) {
      cut(0);
    }

    // until a picture has come the one before stays; before the first of all, the TV waits to open
    const here = Boolean(tv.to.picture.bitmap);
    const before = Boolean(tv.from?.picture.bitmap);
    if (!here) {
      waiting = true;
      if (before) fadeTime = 0;
      else dt = 0;
    } else if (waiting) {
      waiting = false;
      if (shots()) lookAhead();
    }

    if (isStill()) tv.opening = tv.on ? SCREEN : 0;
    else tv.opening = clamp(tv.opening + (tv.on ? dt : -dt * 1.5), 0, SCREEN);
    if (tv.on && tv.opening >= SCREEN && here) {
      fadeTime += dt;
      if (shots()) playShots(dt);
    }

    if (!here && before) tv.mix = 0;
    else tv.mix = fade ? smooth(fadeTime / fade) : 1;
    const line = clamp(tv.opening / LINE);
    const screen = clamp((tv.opening - LINE) / (SCREEN - LINE));
    tv.open = tv.opening <= 0
      ? [0, 0, 0]
      : [mix(0.006, 1.02, easeOut(line)), mix(0.012, 1.02, easeOut(screen)), smooth((tv.opening - 0.2) / 0.2)];

    aim();
    follow(dt);
    look(dt);
  }

  return tv;
}
