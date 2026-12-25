// The black behind the captions: one outline round all of a caption's lines, with round corners inside and out.

const distance = (a, b) => Math.hypot(a[0] - b[0], a[1] - b[1]);
/** Above 0 where the way from `a` through `b` to `c` turns right, 0 where it goes straight on. */
const turn = (a, b, c) => (b[0] - a[0]) * (c[1] - b[1]) - (b[1] - a[1]) * (c[0] - b[0]);

/** Puts together the lines that stand on each other. */
function stacksOf(lines) {
  const stacks = [];
  for (const line of lines.map((each) => ({ ...each }))) {
    const above = stacks.at(-1)?.at(-1);
    const touches = above && Math.abs(line.top - above.bottom) < 4 && line.left < above.right && line.right > above.left;
    if (touches) {
      line.top = above.bottom;
      stacks.at(-1).push(line);
    } else {
      stacks.push([line]);
    }
  }
  return stacks;
}

/** A step too small for two round corners is no step: both lines take the longer side. */
function alignSides(stack, radius) {
  for (let pass = 0; pass < stack.length; pass++) {
    for (let i = 1; i < stack.length; i++) {
      const [a, b] = [stack[i - 1], stack[i]];
      if (Math.abs(a.right - b.right) < 2 * radius) a.right = b.right = Math.max(a.right, b.right);
      if (Math.abs(a.left - b.left) < 2 * radius) a.left = b.left = Math.min(a.left, b.left);
    }
  }
}

/** The corners of a stack: down its right side, and up its left. */
function cornersOf(stack) {
  const right = stack.flatMap((line) => [[line.right, line.top], [line.right, line.bottom]]);
  const left = stack.flatMap((line) => [[line.left, line.top], [line.left, line.bottom]]).reverse();
  const next = (points, i, by) => points[(i + by + points.length) % points.length];
  return [...right, ...left]
    .filter((point, i, all) => distance(point, next(all, i, 1)) > 0.5)
    .filter((point, i, all) => Math.abs(turn(next(all, i, -1), point, next(all, i, 1))) > 0.5);
}

function roundedPath(corners, radius) {
  if (corners.length < 4) return '';
  const write = (from, to, by) => {
    const share = by / distance(from, to);
    return from.map((value, axis) => (value + (to[axis] - value) * share).toFixed(1)).join(' ');
  };
  const steps = corners.map((corner, i) => {
    const before = corners.at(i - 1);
    const after = corners[(i + 1) % corners.length];
    const r = Math.min(radius, distance(before, corner) / 2, distance(corner, after) / 2);
    const clockwise = turn(before, corner, after) > 0 ? 1 : 0;
    const size = r.toFixed(1);
    return `${write(corner, before, r)}A${size} ${size} 0 0 ${clockwise} ${write(corner, after, r)}`;
  });
  return `M${steps.join('L')}Z`;
}

/** An SVG path round `lines`, boxes with left, right, top and bottom, one under the other. */
export function outlineOf(lines, radius) {
  return stacksOf(lines)
    .map((stack) => {
      alignSides(stack, radius);
      return roundedPath(cornersOf(stack), radius);
    })
    .join('');
}
