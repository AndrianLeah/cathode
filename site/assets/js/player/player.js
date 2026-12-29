// Cathode's player, on the page's own TV: a silent film about itself, with the app's controls, all of them working.
import { asset, clamp, find, findAll, isStill, mix, settle, smooth, spring, words } from '../kit.js';
import { COLUMNS, ROWS, addLight, picture } from '../pictures.js';
import { createCaptions } from './captions.js';
import {
  BESIDE, CHAPTERS, CLOSING, COVERS, LENGTH, MARKED, POSTER, PRESSES, SHOTS, chapterAt, clock, shotAt,
} from './cut.js';
import { createMovingPicture } from './moving-picture.js';
import { drawBar } from './seek-bar.js';
import { createShape } from './shapes.js';

const STEP = 2; // seconds an arrow key moves
const PEEK = 1.6; // seconds the chapters stay up after a key
const REPLAY = 14; // seconds after the end before the film starts over
const EDGE = 12; // the bar is this much shorter than its canvas on both sides, as seek-bar.js draws it
const CAMERA_TIME = 27.5; // where the northern lights are in their drift when the film starts

// What the shade behind the title and the controls leaves of the picture's light, row by row.
const SHADE = [0.18, 0.53, 0.97, 1, 1, 0.91, 0.48, 0.15, 0.08];

/** `weak` draws the film without the graphics card. */
export function createPlayer(root, { isTall, weak }) {
  const part = (selector) => find(selector, root);
  const glass = part('.glass');
  const tube = part('.tube');
  const stage = part('.stage');
  const pane = part('.pane');
  const comments = part('.pane .comments');
  const chat = part('.pane .chat');
  const shade = { up: part('.shade.up'), low: part('.shade.low') };
  const rail = part('.rail');
  const bar = part('.rail canvas');
  const pill = part('.pill');
  const strip = part('.chapters');
  const skipButton = part('.skip');
  const playButton = part('.play');
  const playShape = part('.play .shape');
  const upNext = part('.up-next');
  const cards = findAll('.card', upNext);

  const film = createMovingPicture(part('.film'), { flat: weak });
  const captions = createCaptions(root);
  const shape = createShape(find('path', playShape), 'cookie12');
  const context = bar.getContext('2d');

  // the film
  let time = isStill() ? POSTER : 0;
  let playing = false;
  let ended = false;
  let endedFor = 0;
  let pausedByHand = false;
  let alone = 0; // with reduced motion the page stands still, and the film runs by itself

  // the hand
  let dragging = false;
  let hovering = false;
  let peek = 0;
  let pull = 0; // how fast the handle is dragged, which stirs the wave
  let commentsByHand = null; // open or closed by the visitor, against what the film does
  let pressing = false; // Skip is being pressed

  // what moves
  const beside = spring(0, { stiffness: 170, damping: 0.82 });
  const wave = spring(0, { stiffness: 260, damping: 0.7 });
  const handle = spring(0);
  const played = spring(0, { stiffness: 260, damping: 0.9 });
  let phase = 0;
  let turned = 0;

  let size = { width: 1, height: 1 };
  let barSize = { width: 1, height: 1, density: 1 };
  let spot = null; // where the video stands beside the comments
  let told = '';

  // ---- the chapters over the bar ----

  const chapters = CHAPTERS.map((start, i) => {
    const button = document.createElement('button');
    button.type = 'button';
    const image = new Image();
    image.alt = '';
    image.dataset.src = asset(COVERS[i]);
    const name = document.createElement('span');
    name.textContent = words.chapters[i];
    button.append(image, name);
    button.addEventListener('click', () => {
      seek(start + 0.01);
      play(true);
    });
    strip.append(button);
    return button;
  });

  // ---- where things stand ----

  function measure() {
    size = { width: glass.clientWidth, height: glass.clientHeight };
    const { width, height } = size;
    if (!width) return;
    film.fit(width, height);

    const box = bar.getBoundingClientRect();
    barSize = { width: box.width, height: box.height, density: Math.min(2, devicePixelRatio || 1) };
    bar.width = box.width * barSize.density;
    bar.height = box.height * barSize.density;

    // the app's measures, as parts of the screen's width
    const tall = isTall();
    const small = width * 0.505;
    const high = (small * 9) / 16;
    const gap = width * 0.014;
    // on a small screen the video stands higher, so that the words under it end before the times
    const times = part('.clock').getBoundingClientRect().top - glass.getBoundingClientRect().top;
    const room = times - part('.cue.under').offsetHeight - gap - high;
    const top = tall ? width * 0.046 : Math.min(width * 0.046, room);
    spot = { left: width * (tall ? 0.0333 : 0.05), top, width: small, height: high, radius: width * 0.029 };
    root.style.setProperty('--under-video', tall ? '0px' : `${top + high + gap}px`);
    const foot = tall ? height : height - parseFloat(getComputedStyle(strip).bottom) - 6;
    Object.assign(pane.style, {
      left: `${width * 0.592}px`,
      top: `${top}px`,
      width: `${width * 0.3745}px`,
      height: `${foot - top}px`,
    });
    // while the video stands aside the words are small, and they are measured as large as they get
    const aside = root.classList.contains('beside');
    root.classList.remove('beside');
    captions.measure(tall);
    root.classList.toggle('beside', aside);
  }

  /** Puts the player on the TV: the picture on `screen`, the words and the controls on `over`. */
  function lay(screen, over) {
    Object.assign(glass.style, screen);
    Object.assign(part('.over').style, over);
    measure();
    rest();
  }

  const filmStandsAside = () => time >= BESIDE.from && time < BESIDE.to;
  const standsAside = () => !ended && time < BESIDE.last && (commentsByHand ?? filmStandsAside());

  /** The part of its photo that a shot shows now: its middle, and how much of its width. */
  function view(shot) {
    const done = (time - shot.from) / (shot.to - shot.from);
    const along = smooth(done) * 0.7 + done * 0.3;
    let [x, y, zoom] = [0.5, 0.5, 1];
    if (shot.jumps) {
      const since = time - shot.from;
      const jump = shot.jumps.find(({ until }) => since < until);
      [x, y, zoom] = jump.at;
      zoom += since * jump.closer;
    } else {
      [x, y, zoom] = shot.camera.from.map((from, i) => mix(from, shot.camera.to[i], along));
    }
    if (shot.pressed) {
      const { left, right, ok } = PRESSES;
      x += 0.15 * settle(time - right) - 0.075 * settle(time - left) - 0.075 * settle(time - ok);
      zoom *= 1 + 0.1 * settle(time - ok, 120, 0.5);
    }
    // beside the comments the whole picture shows
    const width = 1 / zoom;
    const inside = (middle) => clamp(middle, width / 2, 1 - width / 2);
    return {
      x: mix(inside(x), 0.5, beside.value),
      y: mix(inside(y), 0.5, beside.value),
      width: mix(width, 1 / (1.02 + 0.08 * along), beside.value),
    };
  }

  // ---- one frame ----

  function drawPicture() {
    // the picture closes as an old TV does: to a line, and then to nothing
    const open = 1 - smooth((time - CLOSING) / 0.2);
    tube.style.clipPath = open >= 1 ? 'none' : `inset(${(50 * (1 - open)).toFixed(2)}% 0)`;
    tube.style.visibility = open <= 0.001 ? 'hidden' : 'visible';

    const aside = beside.value;
    const scale = mix(1, spot.width / size.width, aside);
    const moved = aside > 0.001;
    stage.style.transform = moved ? `translate(${spot.left * aside}px, ${spot.top * aside}px) scale(${scale})` : '';
    stage.style.clipPath = moved ? `inset(0 round ${Math.max(0, (spot.radius * aside) / scale)}px)` : '';
    pane.style.opacity = clamp((aside - 0.35) / 0.5);
    pane.style.transform = `translateX(${(1 - aside) * size.width * 0.12}px)`;
    const chatting = time >= BESIDE.chat && time < BESIDE.to + 1.8 && commentsByHand === null;
    comments.style.opacity = chatting ? 0 : 1;
    chat.style.opacity = chatting ? 1 : 0;

    if (open <= 0) return;
    const shot = shotAt(time);
    const { x, y, width } = view(shot);
    film.draw(shot, { x, y, width, height: width }, time + CAMERA_TIME);
  }

  function drawControls(dt) {
    const seeking = dragging || ((hovering || peek > 0) && !ended); // at the end "Up next" has the chapters' place
    const moving = playing || dragging;
    root.classList.toggle('seeking', seeking);
    root.classList.toggle('beside', standsAside());
    shade.up.style.opacity = seeking ? 0 : 1 - beside.value;
    shade.low.style.opacity = ended ? 0 : Math.max(1 - beside.value, seeking ? 1 : 0);

    if (moving) phase += dt * (3.4 + Math.min(20, pull * 2));
    pull *= Math.exp(-dt * 7);
    if (dragging) played.rest(time);
    const now = drawBar(context, barSize, {
      time: clamp(reach(played, time, dt), 0, LENGTH),
      wave: reach(wave, moving ? 1 + Math.min(1.3, pull * 0.09) : 0, dt),
      phase,
      handle: reach(handle, dragging ? 1.12 : seeking || hovering || rail.matches(':focus-visible') ? 1 : 0.62, dt),
      scale: clamp(size.width / 1920, 0.5, 1.4),
    });
    pill.textContent = clock(time);
    if (seeking) {
      const left = clamp(now - pill.offsetWidth / 2, 4, barSize.width - pill.offsetWidth - 4);
      pill.style.transform = `translateX(${left}px)`;
    }
    skipButton.classList.toggle('on', time >= MARKED.offered && time < MARKED.to && !pressing);
  }

  /** Writes what has changed: the time, the chapter, and what each button does now. */
  function tell() {
    const chapter = chapterAt(time);
    const now = [clock(time), chapter, playing, ended, standsAside()].join();
    if (now === told) return;
    told = now;
    part('.clock').textContent = clock(time);
    part('.where').textContent = words.chapters[chapter];
    chapters.forEach((button, i) => button.classList.toggle('on', i === chapter));
    rail.setAttribute('aria-valuenow', Math.floor(time));
    rail.setAttribute('aria-valuetext', `${clock(time)}, ${words.chapters[chapter]}`);
    root.classList.toggle('paused', !playing);
    playButton.setAttribute('aria-label', playing ? words.pause : ended ? words.playAgain : words.play);
    part('.comments-button').setAttribute('aria-pressed', standsAside());
    upNext.classList.toggle('on', ended);
    shape.become(playing ? 'cookie12' : 'cookie4');
  }

  /** The play button turns while the film plays, and gives when the film's own OK presses it. */
  function turnPlay(dt) {
    shape.step(dt);
    if (playing) turned += dt * 14;
    const since = time - PRESSES.ok;
    let scale = 1;
    if (since > -0.15 && since < 0) scale = 0.84;
    else if (since >= 0 && since < 1.1) {
      scale = 1 + 0.16 * (settle(since, 200, 0.4) - 1) + 0.1 * Math.exp(-since * 5) * Math.sin(since * 16);
    }
    playShape.style.transform = `rotate(${turned}deg) scale(${scale.toFixed(3)})`;
  }

  /** Moves a spring towards a value, or puts it there when nothing should move. */
  function reach(moving, to, dt) {
    if (isStill()) moving.rest(to);
    moving.to = to;
    return moving.step(dt);
  }

  function paint(dt) {
    if (!spot) return;
    reach(beside, standsAside() ? 1 : 0, dt);
    drawPicture();
    captions.show(time);
    drawControls(dt);
    tell();
    turnPlay(dt);
  }

  /** Draws what has changed while nothing runs. */
  function rest() {
    if (isStill() || !playing) paint(0);
  }

  function advance(dt) {
    peek = Math.max(0, peek - dt);
    if (playing && !dragging) {
      const was = time;
      time = Math.min(LENGTH, time + dt);
      if (was < MARKED.pressed && time >= MARKED.pressed) skip();
      if (commentsByHand === filmStandsAside()) commentsByHand = null;
      if (time >= LENGTH) end();
    } else if (ended && !isStill()) {
      endedFor += dt;
      const used = upNext.matches(':hover') || upNext.contains(document.activeElement);
      if (endedFor > REPLAY && !used) play(true);
    }
    paint(dt);
  }

  // ---- what the visitor and the page ask of it ----

  function end() {
    ended = true;
    playing = false;
    endedFor = 0;
  }

  function seek(to) {
    time = clamp(to, 0, LENGTH);
    ended = false;
    if (time >= LENGTH && !dragging) end(); // a hand on the bar can still come back
    if (isStill()) paint(0);
  }

  function play(on) {
    if (on && ended) seek(0);
    if (on) pausedByHand = false;
    playing = on;
    if (!isStill()) return;
    paint(0);
    if (!on || alone) return;
    let last = performance.now();
    const run = (now) => {
      alone = 0;
      if (!playing || !isStill()) return;
      advance(Math.min(0.05, (now - last) / 1000));
      last = now;
      alone = requestAnimationFrame(run);
    };
    alone = requestAnimationFrame(run);
  }

  function toggle() {
    play(!playing);
    pausedByHand = !playing;
  }

  function skip() {
    if (pressing) return;
    pressing = true;
    skipButton.classList.add('press');
    setTimeout(() => {
      pressing = false;
      skipButton.classList.remove('press');
      if (time >= MARKED.from && time < MARKED.to) seek(MARKED.to);
    }, 130);
  }

  function toChapter(by) {
    const now = chapterAt(time);
    // going back, a chapter that has only just started counts as the one before
    if (by < 0) seek(time - CHAPTERS[now] > 1.5 ? CHAPTERS[now] : CHAPTERS[Math.max(0, now - 1)]);
    else seek(CHAPTERS[now + 1] ?? LENGTH);
  }

  // ---- the seek bar, under a hand ----

  let grabbed = 0; // where the film was when the hand came
  let lastX = 0;
  let lastAt = 0;
  const timeUnder = (event) => {
    const box = rail.getBoundingClientRect();
    return clamp((event.clientX - box.left - EDGE) / (box.width - 2 * EDGE)) * LENGTH;
  };

  rail.addEventListener('pointerdown', (event) => {
    if (event.button) return;
    dragging = true;
    grabbed = time;
    pull = 6;
    [lastX, lastAt] = [event.clientX, event.timeStamp];
    rail.setPointerCapture(event.pointerId);
    seek(timeUnder(event));
  });
  rail.addEventListener('pointermove', (event) => {
    if (!dragging) return;
    const speed = Math.abs(event.clientX - lastX) / Math.max(4, event.timeStamp - lastAt);
    pull = Math.max(pull, speed * 12);
    [lastX, lastAt] = [event.clientX, event.timeStamp];
    seek(timeUnder(event));
  });
  function drop(to) {
    if (!dragging) return;
    dragging = false;
    seek(to);
  }
  rail.addEventListener('pointerup', () => drop(time));
  rail.addEventListener('pointercancel', () => drop(grabbed)); // the finger was scrolling the page

  // the chapters come up under a mouse that stays, not under one that passes
  let hoverTimer = 0;
  function hover(on) {
    clearTimeout(hoverTimer);
    hoverTimer = setTimeout(() => {
      hovering = on;
      if (isStill()) paint(0);
    }, on ? 110 : 260);
  }
  for (const element of [rail, strip]) {
    element.addEventListener('pointerenter', (event) => event.pointerType === 'mouse' && hover(true));
    element.addEventListener('pointerleave', () => hover(false));
  }
  for (const event of ['focusin', 'keydown']) strip.addEventListener(event, () => { peek = 4; });

  for (const event of ['focus', 'blur']) rail.addEventListener(event, rest);

  let peekTimer = 0;
  rail.addEventListener('keydown', (event) => {
    if (event.key === 'Enter' || event.key === ' ') {
      event.preventDefault();
      toggle();
      return;
    }
    const chapter = chapterAt(time);
    const to = {
      ArrowRight: time + STEP,
      ArrowLeft: time - STEP,
      Home: 0,
      End: LENGTH,
      PageDown: CHAPTERS[chapter + 1] ?? LENGTH,
      PageUp: CHAPTERS[Math.max(0, chapter - 1)],
    }[event.key];
    if (to === undefined) return;
    event.preventDefault();
    peek = PEEK;
    pull = 9;
    seek(to);
    if (!isStill()) return;
    clearTimeout(peekTimer);
    peekTimer = setTimeout(() => {
      peek = 0;
      paint(0);
    }, PEEK * 1000);
  });

  // ---- the buttons ----

  playButton.addEventListener('click', toggle);
  part('.touch').addEventListener('click', toggle);
  part('.previous-chapter').addEventListener('click', () => toChapter(-1));
  part('.next-chapter').addEventListener('click', () => toChapter(1));
  skipButton.addEventListener('click', skip);
  part('.comments-button').addEventListener('click', () => {
    if (time >= BESIDE.last) seek(CHAPTERS[2] + 0.4); // too late to stand aside: back to where there is room
    commentsByHand = !standsAside();
    if (isStill()) paint(0);
  });
  part('.captions-button').addEventListener('click', (event) => {
    const off = root.classList.toggle('no-captions');
    event.currentTarget.setAttribute('aria-pressed', !off);
  });
  part('.again').addEventListener('click', () => {
    play(true);
    playButton.focus({ preventScroll: true });
  });

  // Up next: the card that is pointed at grows, and the arrows go from one to the other
  const point = (card) => cards.forEach((each) => each.classList.toggle('on', each === card));
  cards.forEach((card, i) => {
    card.style.setProperty('--i', i);
    card.addEventListener('pointerenter', () => point(card));
    card.addEventListener('focus', () => point(card));
  });
  upNext.addEventListener('keydown', (event) => {
    const by = { ArrowRight: 1, ArrowLeft: -1 }[event.key];
    if (!by) return;
    event.preventDefault();
    cards[clamp(cards.indexOf(document.activeElement) + by, 0, cards.length - 1)].focus();
  });

  // ---- for the page ----

  let asked = false;
  async function load() {
    if (asked) return;
    asked = true;
    for (const image of findAll('[data-src]', root)) image.src = image.dataset.src;
    for (const path of new Set(SHOTS.map((shot) => shot.picture))) {
      await film.load(path);
      rest();
    }
  }

  /** What the room needs to know: the picture on the glass, and how far the video has stood aside. */
  function now() {
    const shot = shotAt(time);
    return {
      picture: picture(shot.picture),
      part: view(shot),
      aside: beside.value,
      dark: ended || time > CLOSING + 0.35,
    };
  }

  /** Adds the light the screen gives: the video's where it stands, and next to none beside it. */
  function light(sum, share) {
    const shown = now();
    if (shown.dark) return;
    const own = new Float32Array(sum.length);
    if (!addLight(own, shown)) return;
    const at = (full, aside) => mix(full, aside, shown.aside);
    const box = spot && {
      left: at(0, spot.left / size.width),
      top: at(0, spot.top / size.height),
      width: at(1, spot.width / size.width),
      height: at(1, spot.height / size.height),
    };
    for (let row = 0; row < ROWS; row++) {
      const left = isTall() ? 1 : at(SHADE[row], 1); // there is no shade beside the comments, nor on a tall screen
      for (let column = 0; column < COLUMNS; column++) {
        const x = ((column + 0.5) / COLUMNS - box.left) / box.width;
        const y = ((row + 0.5) / ROWS - box.top) / box.height;
        const inside = x >= 0 && x < 1 && y >= 0 && y < 1;
        const from = (Math.floor(y * ROWS) * COLUMNS + Math.floor(x * COLUMNS)) * 3;
        const to = (row * COLUMNS + column) * 3;
        for (let c = 0; c < 3; c++) sum[to + c] += (inside ? own[from + c] : 0.006) * left * share;
      }
    }
  }

  document.fonts.ready.then(() => {
    measure();
    rest();
  });

  return {
    lay,
    now,
    light,
    /** One frame, while the page is at the player. */
    tick: (dt) => {
      if (!isStill()) advance(dt);
      else if (!alone) paint(0);
    },
    /** The visitor sits down: the film starts, unless they had paused it. */
    arrive() {
      load();
      measure();
      if (!isStill() && !pausedByHand && !ended) play(true);
    },
    leave: () => play(false),
  };
}
