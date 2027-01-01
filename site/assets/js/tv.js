// One TV: what is on, how it switches on and off, and the light it gives the room.
import { clamp, isStill, mix, smooth } from './kit.js';
import { COLUMNS, ROWS, addLight, picture } from './pictures.js';

// It switches on as the app opens: a still picture, which stands until there is something to show, opens onto that.
const STANDS = 0.7; // seconds it stands at least, for it to be seen
const OPENS = 0.9; // token cathode.motion.opening.beams, in seconds
const GOES = 0.3; // seconds the screen takes to go dark; page.css has the same for the still room

const NUMBERS = COLUMNS * ROWS * 3;
const PAST = 12; // frames of light that are remembered
const LATE = 0.13; // seconds after which the light reaches the corners of the room
const LAMPS = { stiffness: 190, damping: 0.82 };

/**
 * `programmes` is what can be on. Each has `shots`, or `now` and `light` when somebody else moves its picture (the
 * player does): now() says which picture and which part of it, light(sum, share) adds the light it gives.
 * The first `round` programmes follow each other while `auto` is true. `opening` is what the TV switches on with.
 */
export function createTV({ programmes, round, opening, onChange }) {
  const zeros = () => new Float32Array(NUMBERS);
  const goal = zeros();
  const speed = zeros();
  const past = Array.from({ length: PAST }, zeros);

  const tv = {
    on: false,
    auto: false,
    index: 0,
    /** how bright the screen is, 0 to 1 */
    screen: 0,
    /** how much of the opening has gone by: until it is 1 the screen shows the opening */
    opened: 0,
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
    power,
    /** The eye gets used to the light: a dark video opens it. */
    gain: () => 95 * (0.12 / Math.max(tv.used, 0.012)) ** 0.55,
  };

  let shot = 0; // which of the programme's shots is on, and for how long it has been
  let shotTime = 0;
  let fade = 0; // how long the last change takes, and how long ago it was
  let fadeTime = 1;
  let waiting = false;
  let stood = 0; // how long the still picture has stood
  let latest = 0;

  const programme = () => programmes[tv.index];
  const shots = () => programme().shots;

  function cut(seconds) {
    const next = shots()[shot];
    if (tv.to?.picture.bitmap) tv.from = tv.to; // one that never came was never seen
    tv.to = { picture: picture(next.picture), part: { ...next.from } };
    fade = isStill() || tv.opened < 1 ? 0 : seconds; // until the TV has opened there is nothing to fade from
    fadeTime = 0;
  }

  function power(on) {
    if (on && !tv.on) tv.opened = stood = 0;
    tv.on = on;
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
    goal.fill(0);
    if (!tv.screen) return;
    if (tv.opened < 1) {
      opening.light(goal, tv.screen);
    } else if (programme().light) {
      programme().light(goal, tv.screen);
    } else {
      addLight(goal, tv.to, tv.screen * tv.mix);
      if (tv.mix < 1 && tv.from) addLight(goal, tv.from, tv.screen * (1 - tv.mix));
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

  /** Switches on with the opening, which waits for the picture, or goes dark. `here`: the picture has come. */
  function wake(dt, here) {
    if (!tv.on) {
      tv.screen = isStill() ? 0 : Math.max(0, tv.screen - dt / GOES);
      return;
    }
    tv.screen = 1;
    if (isStill() || !opening.loaded) tv.opened = 1;
    if (tv.opened === 1) return;
    stood += dt;
    // once it moves it doesn't stop, not even for a programme whose picture has yet to come
    if (tv.opened || (here && stood > STANDS)) tv.opened = Math.min(1, tv.opened + dt / OPENS);
    if (tv.opened < 1) opening.draw(here ? tv.to : tv.from, tv.opened);
  }

  function step(dt) {
    if (programme().now) {
      tv.from = null;
      tv.to = programme().now();
    } else if (!tv.to) {
      cut(0);
    }

    // until a picture has come the one before stays
    const here = Boolean(tv.to.picture.bitmap);
    const before = Boolean(tv.from?.picture.bitmap);
    if (!here) {
      waiting = true;
      fadeTime = 0;
    } else if (waiting) {
      waiting = false;
      if (shots()) lookAhead();
    }

    wake(dt, here);
    if (tv.on && tv.opened === 1 && here) {
      fadeTime += dt;
      if (shots()) playShots(dt);
    }

    if (!here && before) tv.mix = 0;
    else tv.mix = fade ? smooth(fadeTime / fade) : 1;

    aim();
    follow(dt);
    look(dt);
  }

  return tv;
}
