// Cathode's opening, drawn as the app draws it (Opening.kt): the icon's beams across the whole screen, the play where
// they cross and the name beside it, and then the play opening onto the picture as the beams turn away.
import { asset, clamp, loadBitmap, smooth } from './kit.js';
import { BEAMS, CROSS, HEIGHT, MARK, PAD, WIDTH } from './opening-light.js';
import { SMALL, addLight, lightOn } from './pictures.js';

const WHOLE = { x: 0.5, y: 0.5, width: 1 };
const DARK_WHOLE = 0.62; // until this much has gone by all that is outside the play is dark; then the dark lifts
const FAR = WIDTH * 3;

/**
 * The opening when `done` of it has gone by, 0 to 1: how far the beams have turned, of what they turn in all, how much
 * light they still give, how much is left of the play and the name, and how dark it is outside the play.
 */
const frameAt = (done) => ({
  swing: done * done * (2 - done),
  light: 1 - done * done,
  mark: clamp(1 - done * 3),
  dark: 1 - smooth((done - DARK_WHOLE) / (1 - DARK_WHOLE)),
});

/** The play and the name as a picture, made once: as a drawing they would be drawn anew for every step. */
async function loadMark() {
  const drawing = new Image(MARK.width, MARK.height);
  drawing.src = asset(MARK.picture);
  await drawing.decode();
  const canvas = Object.assign(document.createElement('canvas'), { width: MARK.width, height: MARK.height });
  canvas.getContext('2d').drawImage(drawing, 0, 0, MARK.width, MARK.height);
  return canvas;
}

/** The opening on a canvas `width` pixels wide. The room shows the canvas in the place of the TV's picture. */
export function createOpening(canvas, width) {
  Object.assign(canvas, { width, height: (width * HEIGHT) / WIDTH });
  const large = canvas.getContext('2d', { alpha: false });
  // the same in a few pixels, for the light it gives
  const small = Object.assign(document.createElement('canvas'), SMALL)
    .getContext('2d', { alpha: false, willReadFrequently: true });
  let lights = null;
  let cross = null;
  let mark = null;
  let last = null;

  const opening = {
    canvas,
    /** True once what it is drawn with has come. */
    loaded: false,
    /** How often the canvas has changed. */
    changes: 0,
    load,
    draw,
    light: (sum, share) => addLight(sum, { picture: opening, part: WHOLE }, share),
    colours: null,
  };

  async function load() {
    try {
      [cross, mark, ...lights] = await Promise.all([
        loadBitmap(CROSS), loadMark(), ...BEAMS.map((beam) => loadBitmap(beam.picture)),
      ]);
      opening.loaded = true;
    } catch (problem) {
      console.warn('The TV switches on without the opening.', problem);
    }
  }

  function drawOn(context, shown, done) {
    const { swing, light, mark: left, dark } = frameAt(done);
    const scale = context.canvas.width / WIDTH;
    context.setTransform(scale, 0, 0, scale, 0, 0);
    context.globalCompositeOperation = 'source-over';
    context.globalAlpha = 1;
    context.fillStyle = '#000';
    context.fillRect(0, 0, WIDTH, HEIGHT);

    const bitmap = shown?.picture.bitmap;
    if (bitmap && done && !shown.dark) { // a film that has ended is black
      const { x, y, width: part } = shown.part;
      const [w, h] = [bitmap.width, bitmap.height];
      context.drawImage(bitmap, (x - part / 2) * w, (y - part / 2) * h, part * w, part * h, 0, 0, WIDTH, HEIGHT);
    }
    /** Draws something turned around where a beam's rays come from, which is then at 0, 0. */
    const turned = ({ x, y }, degrees, draws) => {
      context.save();
      context.translate(x, y);
      context.rotate((degrees * Math.PI) / 180);
      draws();
      context.restore();
    };
    const shine = (picture, x, y) => context.drawImage(picture, x - PAD, y - PAD, WIDTH + 2 * PAD, HEIGHT + 2 * PAD);

    // the dark beside each beam's sharp side: more than half the screen, turning with the beam
    context.globalAlpha = dark;
    for (const beam of BEAMS) {
      turned(beam, beam.side + beam.turn * swing, () => context.fillRect(-FAR, 0, FAR * 2, FAR));
    }
    // the lights add up with what is below them, as light does
    context.globalCompositeOperation = 'lighter';
    context.globalAlpha = light;
    BEAMS.forEach((beam, i) => turned(beam, beam.turn * swing, () => shine(lights[i], -beam.x, -beam.y)));
    if (!left) return;
    context.globalAlpha = left;
    shine(cross, 0, 0);
    context.globalCompositeOperation = 'source-over';
    context.drawImage(mark, MARK.x, MARK.y, MARK.width, MARK.height);
  }

  /** Draws the opening when `done` of it has gone by, 0 to 1, over what the TV shows, which may not have come yet. */
  function draw(shown, done) {
    if (done === last) return;
    last = done;
    for (const context of [large, small]) drawOn(context, shown, done);
    opening.colours = lightOn(small);
    opening.changes++;
  }

  return opening;
}
