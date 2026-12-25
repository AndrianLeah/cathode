// The seek bar as Cathode's player draws it: what has played is a wave, a gap stands between the chapters, and the part
// that viewers marked is yellow. Its sizes are the app's, at 1920 across.
import { CHAPTERS, LENGTH, MARKED } from './cut.js';

const THICK = 12;
const GAP = 8;
const WAVE = { length: 56, height: 8 };
const HANDLE = { width: 8, height: 56 };
const EDGE = 12; // left free on both sides, for the handle and the round ends

const PLAYED = '#e11937'; // token md.sys.color.primary
const AHEAD = '#ffffff5c'; // token cathode.color.track
const MARK = '#ffc93c'; // token cathode.color.mark-promotion
const HAND = '#f1f1f1'; // token md.sys.color.inverse-surface

/**
 * Draws the bar at `time` on a canvas `width` by `height`. `wave` is how high the wave stands, `phase` how far it has
 * moved on, `handle` how tall the handle is, 0 to 1, and `scale` how large everything is. Returns where the handle is.
 */
export function drawBar(context, { width, height, density }, { time, wave, phase, handle, scale }) {
  const thick = THICK * scale;
  const gap = GAP * scale;
  const middle = height / 2;
  const handleWidth = HANDLE.width * scale;
  const xOf = (seconds) => EDGE + (seconds / LENGTH) * (width - 2 * EDGE);
  const now = xOf(time);
  // the line stops short of the handle
  const clear = (handleWidth / 2 + gap) * handle + (gap / 2) * (1 - handle);
  const ended = time >= LENGTH;

  context.setTransform(density, 0, 0, density, 0, 0);
  context.clearRect(0, 0, width, height);
  context.lineCap = context.lineJoin = 'round';
  context.lineWidth = thick;

  function chapters(ahead, played) {
    CHAPTERS.forEach((start, i) => {
      const end = CHAPTERS[i + 1] ?? LENGTH;
      const from = xOf(start) + (i ? gap / 2 : 0) + thick / 2;
      const to = xOf(end) - (end < LENGTH ? gap / 2 : 0) - thick / 2;

      const rest = Math.max(from, now + clear + thick / 2);
      if (rest <= to && !ended) {
        context.strokeStyle = ahead;
        context.beginPath();
        context.moveTo(rest, middle);
        context.lineTo(to, middle);
        context.stroke();
      }

      const till = Math.min(to, now - (ended ? 0 : clear) - thick / 2);
      if (till <= from) return;
      context.strokeStyle = played;
      context.beginPath();
      for (let x = from; x < till + 2; x += 2) {
        const at = Math.min(x, till);
        const turn = ((at - EDGE) / (WAVE.length * scale)) * Math.PI * 2 - phase;
        context.lineTo(at, middle + wave * WAVE.height * scale * Math.sin(turn));
      }
      context.stroke();
    });
  }

  chapters(AHEAD, PLAYED);
  context.save();
  context.beginPath();
  context.rect(xOf(MARKED.from), 0, xOf(MARKED.to) - xOf(MARKED.from), height);
  context.clip();
  chapters(MARK, MARK);
  context.restore();

  if (handle > 0.02) {
    const tall = HANDLE.height * scale * handle;
    context.fillStyle = HAND;
    context.beginPath();
    context.roundRect(now - handleWidth / 2, middle - tall / 2, handleWidth, tall, handleWidth / 2);
    context.fill();
  }
  return now;
}
