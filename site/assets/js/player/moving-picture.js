// The film's picture: a photo whose northern lights, water and stars move with the time of the video. It is drawn on
// the graphics card, or as a plain photo where there is none.
import { compile } from '../kit.js';
import { picture } from '../pictures.js';

const VERTEX = `#version 300 es
out vec2 at;
void main() {
  vec2 corner = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2);
  at = vec2(corner.x, 1. - corner.y);
  gl_Position = vec4(corner * 2. - 1., 0, 1);
}`;

const FRAGMENT = `#version 300 es
precision highp float;
uniform sampler2D photo;
uniform vec4 view;    // the part of the photo that shows: its middle, width and height
uniform float time, sky, drift;
in vec2 at;
out vec4 result;

float random(vec2 p) {
  p = fract(p * vec2(123.34, 456.21));
  p += dot(p, p + 45.32);
  return fract(p.x * p.y);
}
float noise(vec2 p) {
  vec2 cell = floor(p), f = fract(p);
  f = f * f * (3. - 2. * f);
  return mix(mix(random(cell), random(cell + vec2(1, 0)), f.x),
             mix(random(cell + vec2(0, 1)), random(cell + vec2(1)), f.x), f.y);
}
float brightness(vec3 c) { return dot(c, vec3(.25, .65, .1)); }

// how much of the northern lights' green there is round a point
float green(vec2 uv, float blur) {
  vec3 c = textureLod(photo, uv, blur).rgb;
  return smoothstep(.04, .24, c.g - .6 * c.r - .3 * c.b);
}

// the light a little further along, where that is green too
vec3 carried(vec2 uv, vec2 by, vec3 own) {
  vec2 from = clamp(uv + by, vec2(.002), vec2(.998));
  return mix(own, texture(photo, from).rgb, green(from, 2.5) * green(mix(uv, from, .5), 3.));
}

void main() {
  vec2 uv = view.xy + (at - .5) * view.zw;
  vec3 colour = texture(photo, uv).rgb;
  if (drift > 0.) {
    float lights = green(uv, 5.) * green(uv, 2.5);
    float above = 1. - smoothstep(sky - .06, sky + .015, uv.y), below = smoothstep(sky + .03, sky + .07, uv.y);

    // the lights drift: two copies move away and fade in turn, so the movement never ends
    vec2 wind = vec2(noise(uv * vec2(5, 2.4) + vec2(time * .07, 0)) - .5,
                     (noise(uv * vec2(7, 2) + vec2(3.7, time * .05)) - .5) * .8) * .055 * drift;
    float a = fract(time * .16), b = fract(time * .16 + .5);
    vec3 moved = mix(carried(uv, -wind * (a - .5) * 2., colour), carried(uv, -wind * (b - .5) * 2., colour),
                     abs(2. * a - 1.));
    float rays = noise(vec2(uv.x * 26. + uv.y * 7. - time * .55, time * .22)) * .6
               + noise(vec2(uv.x * 9. + time * .35, uv.y * 3. - time * .12)) * .7;
    colour = mix(colour, moved * (.72 + .44 * rays), lights * above);

    // the lake: small waves, and the rays again
    vec2 wave = vec2((noise(vec2(uv.x * 22., uv.y * 170. - time * 1.5)) - .5) * .004,
                     (noise(vec2(uv.x * 14. + time * .4, uv.y * 110. - time * 1.1)) - .5) * .007);
    float shine = noise(vec2(uv.x * 9. + time * .35, 2.4 - uv.y * 3. - time * .12)) * .7 + .32;
    colour = mix(colour, texture(photo, uv + wave).rgb * (.8 + .36 * shine), lights * below);

    // the stars twinkle
    float star = max(0., brightness(texture(photo, uv).rgb) - brightness(textureLod(photo, uv, 3.).rgb) - .05) * above;
    colour += star * (noise(floor(uv * vec2(420, 236)) + vec2(time * 2.2, 0)) - .5) * 1.5;
  }
  result = vec4(colour, 1);
}`;

/** `most` is the most pixels it is drawn with, across. */
export function createMovingPicture(element, { flat, most = flat ? 1000 : 1920 }) {
  let canvas = element;
  let card = flat ? null : useCard(canvas);
  let context = card ? null : canvas.getContext('2d');

  // when the graphics card gives up, the photos go on without moving; a canvas can't change its kind, so a new one does
  canvas.addEventListener('webglcontextlost', () => {
    canvas = canvas.cloneNode();
    element.replaceWith(canvas);
    card = null;
    context = canvas.getContext('2d');
  });

  return {
    /** Fetches a photo, and has it ready to be shown. */
    async load(path) {
      const photo = picture(path);
      await photo.ready;
      card?.upload(photo);
    },
    fit(width, height) {
      const density = Math.min(devicePixelRatio || 1, 2, most / Math.max(width, height * 1.2));
      const [w, h] = [Math.round(width * density), Math.round(height * density)];
      if (canvas.width !== w || canvas.height !== h) Object.assign(canvas, { width: w, height: h });
    },
    /** Shows the part `view` ({x, y, width, height}) of a shot's photo, as it is at `time`. */
    draw(shot, view, time) {
      const photo = picture(shot.picture);
      const { bitmap } = photo;
      if (!bitmap) return;
      if (card) {
        card.draw(photo, view, time, shot);
      } else {
        const { x, y, width, height } = view;
        const [w, h] = [width * bitmap.width, height * bitmap.height];
        context.drawImage(bitmap, x * bitmap.width - w / 2, y * bitmap.height - h / 2, w, h, 0, 0, canvas.width, canvas.height);
      }
      canvas.classList.add('ready');
    },
  };
}

function useCard(canvas) {
  const gl = canvas.getContext('webgl2', { alpha: false, antialias: false, powerPreference: 'low-power' });
  if (!gl) return null;
  const { program, uniforms } = compile(gl, VERTEX, FRAGMENT);
  const textures = new Map();
  gl.useProgram(program);

  function upload(photo) {
    if (textures.has(photo.path) || !photo.bitmap) return;
    const texture = gl.createTexture();
    gl.bindTexture(gl.TEXTURE_2D, texture);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, photo.bitmap);
    gl.generateMipmap(gl.TEXTURE_2D);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR_MIPMAP_LINEAR);
    textures.set(photo.path, texture);
  }

  function draw(photo, view, time, { sky, drift }) {
    upload(photo);
    gl.viewport(0, 0, canvas.width, canvas.height);
    gl.bindTexture(gl.TEXTURE_2D, textures.get(photo.path));
    gl.uniform4f(uniforms.view, view.x, view.y, view.width, view.height);
    gl.uniform1f(uniforms.time, time);
    gl.uniform1f(uniforms.sky, sky);
    gl.uniform1f(uniforms.drift, drift);
    gl.drawArrays(gl.TRIANGLES, 0, 3);
  }

  return { upload, draw };
}
