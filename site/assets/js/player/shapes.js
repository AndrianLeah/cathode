// Material 3 Expressive's scalloped shapes, and a path that turns from one into another on a spring, as the app's play
// button does.
import { isStill, spring } from '../kit.js';

const RAYS = 240;

/** A shape whose arc repeats `times` round it: the arc is given by its distances from the middle, up to its mirror. */
function scalloped(times, half) {
  const arc = [...half, ...half.slice(1, -1).reverse()];
  return Array.from({ length: arc.length * times }, (_, i) => arc[i % arc.length]);
}

const SHAPES = {
  /** Cookie12Sided: playing. */
  cookie12: scalloped(12, [49.2, 49.1, 48.9, 48.5, 48, 47.4, 46.8, 46.2, 45.8, 45.5, 45.4]),
  /** Cookie4Sided: paused. */
  cookie4: scalloped(4, [
    36.7, 36.8, 36.9, 37, 37.3, 37.7, 38.2, 38.7, 39.3, 40, 40.8, 41.6, 42.4, 43.2, 44, 44.7, 45.4, 46, 46.6, 47.1, 47.6,
    48.1, 48.5, 48.8, 49.1, 49.3, 49.5, 49.6, 49.8, 49.8, 49.8,
  ]),
};

function outline(distances) {
  const points = distances.map((distance, i) => {
    const angle = (i / RAYS) * Math.PI * 2;
    return `${(50 + distance * Math.cos(angle)).toFixed(2)} ${(50 + distance * Math.sin(angle)).toFixed(2)}`;
  });
  return `M${points.join('L')}Z`;
}

/** Makes an SVG path one of the shapes; become(name) turns it into another, as step(seconds) goes by. */
export function createShape(path, name) {
  let from = SHAPES[name];
  let to = from;
  let now = from;
  const turn = spring(1, { stiffness: 260, damping: 0.6 });
  const show = () => path.setAttribute('d', outline(now));
  show();
  return {
    become(next) {
      if (SHAPES[next] === to) return;
      from = now;
      to = SHAPES[next];
      turn.rest(0);
      turn.to = 1;
      if (!isStill()) return;
      turn.rest(1);
      now = to;
      show();
    },
    step(seconds) {
      if (turn.value === 1 && !turn.speed) return;
      turn.step(seconds);
      if (Math.abs(turn.value - 1) < 0.001 && Math.abs(turn.speed) < 0.01) turn.rest(1);
      now = from.map((distance, i) => distance + (to[i] - distance) * turn.value);
      show();
    },
  };
}
