// The page is one room. Scrolling walks the camera from the door to the sofa and back, and the TV shows what each part
// of the page is about.
import './too-old.js';
import { clamp, find, findAll, isStill, mix, onStill, spring, toScreen, words } from './kit.js';
import { INSTALL, PARTS, PLAY, REST, TOP, WHAT, isTall, measure } from './layout.js';
import { createOpening } from './opening.js';
import { onPicture, picture } from './pictures.js';
import { createPlayer } from './player/player.js';
import { SCREENS, VIDEOS } from './programmes.js';
import { createPace } from './room/pace.js';
import { createRoom } from './room/room.js';
import { createStills } from './room/stills.js';
import { createTV } from './tv.js';

const root = document.documentElement;
const canvas = find('.room');
const parts = PARTS.map((id) => document.getElementById(id));
const playerElement = find('.player');

/** ?room=live or ?room=still chooses how the room is drawn, whatever the device can do. */
const asked = new URLSearchParams(location.search).get('room');
const weak = isWeak();

// ---- what is on ----

const FILM = VIDEOS.length + SCREENS.length;
const player = createPlayer(playerElement, { isTall, weak });
const opening = createOpening(find('.plain-tv canvas'), weak ? 960 : 1600); // as wide as the pictures, or it costs less
const tv = createTV({
  opening,
  programmes: [...VIDEOS, ...SCREENS, { now: player.now, light: player.light }],
  round: VIDEOS.length,
  onChange: (index) => {
    if (part === TOP) {
      video = index;
      find('.remote b').textContent = VIDEOS[index].name;
      nameTheTV();
    }
  },
});

let part = -1; // the part of the page the visitor is in
let video = 0; // what the remote has put on
let onAtTheDoor = true;
let chosen = false; // the visitor has taken the remote: nothing changes by itself any more
let line = 0; // the line of What it does
let lineTime = 0;
let tour = true; // the lines follow each other
let awake = false; // the TV shows Home while a download is pointed at

/** Turns the TV on or off, and says so on the page, where the styles and the tests can read it. */
function power(on) {
  tv.power(on);
  root.dataset.tv = on ? 'on' : 'off';
}

/** At the door the videos follow each other until the visitor takes the remote. */
function setAuto() {
  tv.auto = part === TOP && !chosen && !isStill();
}

function enter(next) {
  const before = part;
  part = next;
  root.dataset.part = PARTS[part];
  setAuto();
  if (part === TOP) {
    power(onAtTheDoor);
    tv.go(video);
  } else if (part === WHAT) {
    power(true);
    showLine(line);
  } else if (part === PLAY) {
    power(true);
    tv.go(FILM);
    player.arrive();
  } else {
    power(part === INSTALL && awake);
    if (tv.on) tv.go(0); // the focus can get to a download before the page has
  }
  if (before === PLAY) player.leave();
}

// ---- the remote, at the door ----

const doorTV = find('#top .tv-button');
const powerButton = find('.power');

function nameTheTV() {
  doorTV.setAttribute('aria-label', onAtTheDoor ? words.tvOn.replace('{name}', VIDEOS[video].name) : words.tvOff);
}

function setPower(on) {
  onAtTheDoor = on;
  power(on);
  powerButton.setAttribute('aria-pressed', on);
  nameTheTV();
  redraw();
}

function change(by) {
  chosen = true;
  tv.auto = false;
  find('.remote p').setAttribute('aria-live', 'polite'); // read aloud what the visitor puts on, not what comes by itself
  if (!onAtTheDoor) setPower(true);
  tv.go((video + by + VIDEOS.length) % VIDEOS.length);
  redraw();
}

find('.previous-video').addEventListener('click', () => change(-1));
find('.next-video').addEventListener('click', () => change(1));
powerButton.addEventListener('click', () => setPower(!onAtTheDoor));
doorTV.addEventListener('click', () => {
  if (onAtTheDoor) parts[PLAY].scrollIntoView({ behavior: isStill() ? 'instant' : 'smooth' });
  else setPower(true);
});
doorTV.addEventListener('keydown', (event) => {
  const by = { ArrowRight: 1, ArrowLeft: -1 }[event.key];
  if (!by) return;
  event.preventDefault();
  change(by);
});

// ---- the four lines of What it does ----

const LINE_SECONDS = 6;
const lines = findAll('.tour button');

function showLine(index) {
  line = index;
  lineTime = 0;
  lines.forEach((button, i) => {
    button.setAttribute('aria-pressed', i === index);
    button.closest('li').classList.toggle('current', i === index);
  });
  if (part === WHAT) tv.go(VIDEOS.length + index);
  redraw();
}

function chooseLine(index) {
  tour = false;
  root.classList.add('line-chosen');
  showLine(index);
}

lines.forEach((button, i) => {
  button.addEventListener('click', () => chooseLine(i));
  button.addEventListener('keydown', (event) => {
    const by = { ArrowDown: 1, ArrowUp: -1 }[event.key];
    if (!lines[i + by]) return; // past the ends the key does what it always does
    event.preventDefault();
    lines[i + by].focus();
    chooseLine(i + by);
  });
});

function moveTour(dt) {
  if (!tour) return;
  lineTime += dt;
  root.style.setProperty('--line-time', clamp(lineTime / LINE_SECONDS));
  if (lineTime > LINE_SECONDS) showLine((line + 1) % lines.length);
}

// ---- Install: the TV wakes while a download is pointed at ----

const installTV = find('#install .tv-button');

function wake(on) {
  awake = on;
  if (part === INSTALL) {
    power(on);
    if (on) tv.go(0);
  }
  installTV.setAttribute('aria-label', on ? words.turnOff : words.turnOn);
  redraw();
}

for (const link of findAll('#install [href$=".apk"]')) {
  for (const event of ['pointerenter', 'focus']) link.addEventListener(event, () => wake(true));
  for (const event of ['pointerleave', 'blur']) link.addEventListener(event, () => wake(false));
}
installTV.addEventListener('click', () => wake(!awake));

// ---- the room ----

const MOON = [0.042, 0.062, 0.11];
const TEXT = '#fff5da'; // token cathode.light.core
const TEXT_COLOUR = [1, 3, 5].map((at) => parseInt(TEXT.slice(at, at + 2), 16));

let layout = null;
let live = null; // the live room, or null
let drawStills = null;
let walk = 0; // where the camera is, on its way to where the page is scrolled
let night = 0; // how far the moon has taken over from the TV
let frames = 0;
let drawn = false;
let ready = false;
const pace = createPace([2, 1.5, 1, 0.75]);
const lean = { x: spring(0, { stiffness: 40, damping: 1 }), y: spring(0, { stiffness: 40, damping: 1 }) };

/** True where the processor would have to draw the room, and for a visitor who asks to save data. */
function isWeak() {
  if (asked) return asked === 'still';
  if (navigator.connection?.saveData) return true;
  const gl = document.createElement('canvas').getContext('webgl2');
  if (!gl) return true;
  const about = gl.getExtension('WEBGL_debug_renderer_info');
  const card = about ? gl.getParameter(about.UNMASKED_RENDERER_WEBGL) : '';
  gl.getExtension('WEBGL_lose_context')?.loseContext();
  return /swiftshader|llvmpipe|basic render/i.test(card);
}

function useStills() {
  live = null;
  drawStills ??= createStills({
    room: find('.stills'),
    lit: find('.lit'),
    moonlit: find('.moonlit'),
    screen: find('.plain-tv'),
  });
  root.classList.add('plain');
  redraw();
}

function sizeCanvas() {
  const density = Math.min(pace.density, devicePixelRatio || 1);
  const width = Math.round(layout.width * density);
  const height = Math.round(layout.height * density);
  if (canvas.width === width && canvas.height === height) return; // setting either empties the canvas
  Object.assign(canvas, { width, height });
}

const inPixels = (box) => Object.fromEntries(Object.entries(box).map(([side, value]) => [side, `${value}px`]));

/** Measures the window, and lays over the TV what the page puts there. */
function lay() {
  layout = measure({ canvas, parts, words: find('.words') });
  const { places, boxOf, footOf, width, seen } = layout;
  places.forEach((place, i) => parts[i].style.setProperty('--tv-foot', `${footOf(place)}px`));
  Object.assign(doorTV.style, inPixels(boxOf(places[TOP])));
  Object.assign(installTV.style, inPixels(boxOf(places[INSTALL])));

  const screen = boxOf(places[PLAY]);
  const foot = footOf(places[PLAY]);
  const { left, top } = screen;
  player.lay(
    inPixels({ left: left - 1, top: top - 1, width: screen.width + 2, height: screen.height + 2 }),
    inPixels(isTall() ? { left: 0, top: foot, width, height: seen - foot } : screen),
  );
  sizeCanvas();
  redraw();
}

/** The words on the wall take a third of the TV's colour, and keep their contrast with it. */
function lightTheWords(colour) {
  const luminance = 0.2126 * colour[0] + 0.7152 * colour[1] + 0.0722 * colour[2] + 1e-4;
  const strength = clamp(tv.brightness / 0.02);
  const own = part < REST ? 0.78 : 0.9;
  const tone = TEXT_COLOUR.map((full, i) => {
    const share = clamp((colour[i] / luminance) * 0.5);
    const tinted = clamp(1.33 * toScreen(share), 0.35, 1.12);
    return Math.trunc(Math.min(255, mix(full * own, full * mix(1, tinted, 0.34), strength)));
  });
  const value = `rgb(${tone})`;
  if (value !== lightTheWords.last) root.style.setProperty('--lit', (lightTheWords.last = value));
}

/** One step of the page, `dt` seconds after the one before; 0 shows things as they are at rest. */
function frame(dt) {
  const goal = layout.walked(scrollY);
  if (isStill()) walk = Math.round(goal);
  else if (Math.abs(goal - walk) < 0.0005) walk = goal;
  else walk += (goal - walk) * (1 - Math.exp(-dt * 9));
  if (Math.round(walk) !== part) enter(Math.round(walk));

  if (part === WHAT) moveTour(dt);
  if (part === PLAY && (tv.opened === 1 || isStill())) player.tick(dt); // the film starts once the TV has opened
  tv.step(dt);
  playerElement.classList.toggle('here', Math.abs(walk - PLAY) < 0.03 && tv.opened === 1);
  lean.x.step(dt || 0.016);
  lean.y.step(dt || 0.016);

  // with the TV off the eye slowly finds the moon; the TV hides it at once
  const film = part === PLAY ? player.now() : null;
  const lit = tv.on && !film?.dark;
  const seconds = lit ? 0.15 : 1.6;
  night += ((lit ? 0 : 1) - night) * (isStill() || !dt ? 1 : 1 - Math.exp(-dt / seconds));

  const colour = [0, 0, 0];
  tv.light.forEach((value, i) => { colour[i % 3] += value; });
  lightTheWords(colour);

  const place = layout.placeAt(walk);
  const opens = tv.opened < 1 && tv.screen > 0;
  if (!live) {
    drawStills?.({ box: layout.boxOf(place), tv, opens, colour, night });
    return;
  }
  const gain = tv.gain();
  const dark = (lit ? 0 : 0.012) + night * 2.6;
  const sky = dark > 0.001 ? dark / gain : 0;
  const done = live.draw(tv, {
    ...layout.viewOf(place),
    lean: [lean.x.value * 0.05, -lean.y.value * 0.018],
    gain,
    sky: [0.33 * sky, 0.5 * sky, sky],
    moon: MOON.map((value) => (sky ? (value * night * night) / gain : 0)),
    opening: opens ? opening : null,
    standby: tv.on ? 0 : 1 - tv.screen,
    // the shelf under the TV mirrors the film less while it stands aside
    mirror: film ? (film.dark ? 0 : 0.3 * (1 - film.aside)) : 1,
    dusk: place.dusk,
    fade: place.fade,
    grain: isStill() ? 1 : frames,
  });
  if (done && !drawn) {
    drawn = true;
    root.classList.add('live');
  }
}

/** With reduced motion nothing runs: a change draws the page once. */
function redraw() {
  if (isStill() && ready) requestAnimationFrame(() => frame(0));
}

/** A device that falls behind gets a coarser room, and then the still one. */
function keepUp(milliseconds) {
  if (!live || !drawn || asked || !pace.count(milliseconds)) return;
  if (pace.tooSlow) useStills();
  else sizeCanvas();
}

let before = 0;
function run(now) {
  requestAnimationFrame(run);
  if (document.hidden || isStill()) {
    before = 0;
    return;
  }
  const passed = before ? now - before : 0;
  before = now;
  frames++;
  frame(Math.min(0.05, passed / 1000));
  if (passed) keepUp(passed);
}

async function start() {
  nameTheTV();
  showLine(0);
  lay();
  const opens = isStill() ? picture(VIDEOS[0].shots[0].picture).ready : opening.load();
  await document.fonts.ready;
  lay();

  try {
    if (!weak) live = await createRoom(canvas);
    await live?.ready;
  } catch (problem) {
    console.warn('The room is drawn from stills.', problem);
    live = null;
  }
  if (!live) useStills();
  canvas.addEventListener('webglcontextlost', useStills);

  walk = layout.walked(scrollY);
  // the TV comes on with the opening, which then waits for the picture; a slow connection gets the room first
  await Promise.race([opens, new Promise((resolve) => setTimeout(resolve, 2500))]);
  ready = true;
  frame(0);
  requestAnimationFrame(run);

  const measureAgain = () => lay();
  new ResizeObserver(measureAgain).observe(document.body);
  addEventListener('resize', measureAgain);
  addEventListener('scroll', redraw, { passive: true });
  onPicture(redraw);
  onStill(() => {
    if (isStill()) player.leave();
    setAuto();
    redraw();
  });
}

addEventListener('pointermove', (event) => {
  if (event.pointerType === 'touch') return;
  lean.x.to = (event.clientX / innerWidth) * 2 - 1;
  lean.y.to = (event.clientY / innerHeight) * 2 - 1;
});

// The focus can get to the player before the page has: bring the page along. A window that comes back to the front gives
// the focus again to what had it, which is nobody going anywhere.
let kept = null;
playerElement.addEventListener('focusout', ({ target }) => {
  kept = document.activeElement === target ? target : null;
});
playerElement.addEventListener('focusin', ({ target }) => {
  if (part !== PLAY && target !== kept) parts[PLAY].scrollIntoView({ behavior: 'instant' });
  kept = null;
});

start();
