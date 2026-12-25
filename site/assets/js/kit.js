// Small things every part of the page uses.

export const find = (selector, root = document) => root.querySelector(selector);
export const findAll = (selector, root = document) => [...root.querySelectorAll(selector)];

export const clamp = (value, low = 0, high = 1) => Math.min(high, Math.max(low, value));
export const mix = (from, to, t) => from + (to - from) * t;
/** 0 to 1, slow at both ends. */
export const smooth = (t) => {
  const x = clamp(t);
  return x * x * (3 - 2 * x);
};

/** Light to the value a screen shows it with, both 0 to 1. */
export const toScreen = (light) => (light <= 0.0031308 ? light * 12.92 : 1.055 * light ** (1 / 2.4) - 0.055);

const LESS_MOTION = '(prefers-reduced-motion: reduce)';
const calm = matchMedia(LESS_MOTION);
/** True while the visitor asks for no motion: things stand where they end up, and nothing starts by itself. */
export const isStill = () => calm.matches;
/**
 * Calls `then` when the visitor changes that while the page is open. It listens on a query of its own: Chrome says nothing
 * of a change on one that has been read since, and isStill() is read all the time.
 */
export const onStill = (then) => matchMedia(LESS_MOTION).addEventListener('change', then);

/** The names the scripts put on the page. They are in index.html, with all the other words. */
export const words = JSON.parse(find('#words').textContent);

/** The address of a file in assets/, wherever the page is served from. */
export const asset = (path) => new URL(`../${path}`, import.meta.url).href;

/** A file of assets/ as a bitmap, for a canvas or a texture. */
export async function loadBitmap(path, options) {
  const answer = await fetch(asset(path));
  if (!answer.ok) throw new Error(`${path}: ${answer.status}`);
  return createImageBitmap(await answer.blob(), options);
}

/** Compiles a WebGL program. Returns it with its uniforms' places, by name. */
export function compile(gl, vertex, fragment) {
  const program = gl.createProgram();
  for (const [type, source] of [[gl.VERTEX_SHADER, vertex], [gl.FRAGMENT_SHADER, fragment]]) {
    const shader = gl.createShader(type);
    gl.shaderSource(shader, source);
    gl.compileShader(shader);
    if (!gl.getShaderParameter(shader, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(shader));
    gl.attachShader(program, shader);
  }
  gl.linkProgram(program);
  if (!gl.getProgramParameter(program, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(program));
  const uniforms = {};
  for (let i = gl.getProgramParameter(program, gl.ACTIVE_UNIFORMS); i--; ) {
    const { name } = gl.getActiveUniform(program, i);
    uniforms[name.replace('[0]', '')] = gl.getUniformLocation(program, name);
  }
  return { program, uniforms };
}

// The app's own spring.
const STIFFNESS = 380; // token md.sys.motion.spring.default-spatial/stiffness
const DAMPING = 0.8; // token md.sys.motion.spring.default-spatial/damping

/** A number on a spring: set `to`, then call step(seconds) for where it is now. */
export function spring(value = 0, { stiffness = STIFFNESS, damping = DAMPING } = {}) {
  const friction = 2 * damping * Math.sqrt(stiffness);
  const self = {
    value,
    to: value,
    speed: 0,
    /** Puts it at a value, at rest. */
    rest(at) {
      self.value = self.to = at;
      self.speed = 0;
    },
    step(seconds) {
      const steps = Math.max(1, Math.ceil(seconds / 0.004));
      const slice = seconds / steps;
      for (let i = 0; i < steps; i++) {
        self.speed += (-stiffness * (self.value - self.to) - friction * self.speed) * slice;
        self.value += self.speed * slice;
      }
      return self.value;
    },
  };
  return self;
}

/** Where a spring let go `seconds` ago is on its way from 0 to 1. */
export function settle(seconds, stiffness = 90, damping = 0.55) {
  if (seconds <= 0) return 0;
  const pace = Math.sqrt(stiffness);
  const swing = pace * Math.sqrt(1 - damping * damping);
  const wave = Math.cos(swing * seconds) + ((damping * pace) / swing) * Math.sin(swing * seconds);
  return 1 - Math.exp(-damping * pace * seconds) * wave;
}
