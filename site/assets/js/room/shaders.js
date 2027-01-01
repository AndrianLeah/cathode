// The two programs that draw the room. room.js says what they are given.
import { BORDER, DISTANCE, EYE, SCREEN, TV, WALL } from './space.js';

const number = (value) => value.toFixed(5);
const vec2 = (x, y) => `vec2(${number(x)}, ${number(y)})`;

/** One triangle that covers the whole canvas. */
export const VERTEX = `#version 300 es
void main() {
  vec2 corner = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2);
  gl_Position = vec4(corner * 2. - 1., 0, 1);
}`;

/** First pass: the colour of the light at every point of a layer, from the colours on the screen. */
export const TINT = `#version 300 es
precision highp float;
uniform sampler2D maps;               // which part of the screen lights each point: small pictures, side by side
uniform ivec3 tiles;                  // one small picture's width and height, and how many are in a row
uniform int count;
uniform vec3 base, colours[24];       // the screen's colours now, folded into as many as there are pictures
uniform vec3 lateBase, lateColours[24];  // and a moment ago
uniform vec3 source;                  // where the TV is in the layer, and how fast its light grows late with distance
out vec4 result;

void main() {
  ivec2 at = ivec2(gl_FragCoord.xy);
  vec3 now = base, before = lateBase;
  for (int i = 0; i < count; i++) {
    float share = texelFetch(maps, at + ivec2(i % tiles.z, i / tiles.z) * tiles.xy, 0).r;
    now += colours[i] * share;
    before += lateColours[i] * share;
  }
  vec2 away = (gl_FragCoord.xy / vec2(tiles.xy) - source.xy) * vec2(1.25, 1);
  result = vec4(max(mix(now, before, clamp(length(away) * source.z, 0., 1.)), 0.), 1);
}`;

/** Second pass: the room under a white screen, times that colour; the TV; then the sofa and the plant before it. */
export const ROOM = `#version 300 es
precision highp float;
uniform sampler2D back, backTint, front, frontTint;  // the two layers, and the colour of their light
uniform sampler2D sky, moon;          // the light that comes through the window
uniform sampler2D pictureA, pictureB; // what is on the TV, and what was
uniform vec4 partA, partB;            // the part of each that shows: left, top, width, height
uniform float mixAB;
uniform sampler2D opening;            // the opening, which shows in their place while the TV switches on
uniform bool opens;
uniform float screen;                 // how bright the TV's screen is
uniform vec2 pixels;                  // the canvas
uniform vec4 frame;                   // the part of the wall it shows: left, top, width, height
uniform vec4 frontWall;               // the part of the wall the front layer's picture shows
uniform vec3 camera;                  // where the camera stands: x, z, and how far into the room
uniform vec2 lean;                    // how far the near things move with the pointer
uniform vec2 layerTops, nightTops;    // the brightest light in each picture
uniform vec3 skyLight, moonLight;
uniform float gain;                   // how open the eye is
uniform float mirror, standby, vignette, dusk, grain;
uniform vec2 fade;                    // where the room turns to black, down the canvas
out vec4 result;

const vec3 LUMINANCE = vec3(.2126, .7152, .0722);
const vec2 EYE = ${vec2(EYE.x, EYE.z)};
const float WALL_AT = ${number(DISTANCE.wall)}, SCREEN_AT = ${number(DISTANCE.screen)}, SOFA_AT = ${number(DISTANCE.sofa)};
const vec4 WALL = vec4(${vec2(WALL.left, WALL.top)}, ${vec2(WALL.width, WALL.height)});
const vec2 TV_CORNER = ${vec2(TV.left, TV.top)}, TV_SIZE = ${vec2(TV.width, TV.height)};
const float SIDE = ${number(BORDER.side)}, FOOT = ${number(BORDER.foot)};

// The pictures of light keep its cube root, which spends their 8 bits where the eye sees them.
vec3 cube(vec3 v) { return v * v * v; }
vec3 toLight(vec3 c) { return mix(c / 12.92, pow((c + .055) / 1.055, vec3(2.4)), step(.04045, c)); }
vec3 toScreen(vec3 v) { return mix(v * 12.92, 1.055 * pow(max(v, 1e-6), vec3(1. / 2.4)) - .055, step(.0031308, v)); }

// 0 to 1 between two values, slow at both ends. smoothstep's own result is undefined when the first is the larger.
float ramp(float from, float to, float x) {
  float t = clamp((x - from) / (to - from), 0., 1.);
  return t * t * (3. - 2. * t);
}
vec2 ramp(vec2 from, vec2 to, vec2 x) { return vec2(ramp(from.x, to.x, x.x), ramp(from.y, to.y, x.y)); }

float random(vec2 p) {
  vec3 q = fract(vec3(p.xyx) * .1031);
  q += dot(q, q.yzx + 33.33);
  return fract((q.x + q.y) * q.z);
}

// A small picture enlarged without squares: a cubic curve through sixteen points, read as four.
vec3 soft(sampler2D image, vec2 uv) {
  vec2 size = vec2(textureSize(image, 0)), p = uv * size - .5, f = fract(p);
  p -= f;
  vec4 n = vec4(1, 2, 3, 4) - f.xxxx, m = vec4(1, 2, 3, 4) - f.yyyy;
  n = n * n * n;
  m = m * m * m;
  vec4 X = vec4(n.x, n.y - 4. * n.x, n.z - 4. * n.y + 6. * n.x, 0);
  vec4 Y = vec4(m.x, m.y - 4. * m.x, m.z - 4. * m.y + 6. * m.x, 0);
  X.w = 6. - X.x - X.y - X.z;
  Y.w = 6. - Y.x - Y.y - Y.z;
  X /= 6.;
  Y /= 6.;
  vec4 corner = p.xxyy + vec2(-.5, 1.5).xyxy, weight = vec4(X.xz + X.yw, Y.xz + Y.yw);
  vec4 at = (corner + vec4(X.yw, Y.yw) / weight) / size.xxyy;
  float a = weight.x / (weight.x + weight.y), b = weight.z / (weight.z + weight.w);
  return mix(mix(texture(image, at.yw).rgb, texture(image, at.xw).rgb, a),
             mix(texture(image, at.yz).rgb, texture(image, at.xz).rgb, a), b);
}

// What an eye used to the dark sees of a light: faint colours go grey, strong ones never burn out.
vec3 seen(vec3 light) {
  vec3 x = light * gain;
  float y = dot(x, LUMINANCE), high = max(x.r, max(x.g, x.b)), low = min(x.r, min(x.g, x.b));
  float saturation = mix(2.1, 1.25, ramp(0., .65, (high - low) / max(high, 1e-6)));
  x = max(y + (x - y) * saturation, 0.);
  y = max(dot(x, LUMINANCE), 1e-6);
  float toe = y * y / (y + .05), shoulder = toe / (1. + toe / .40);
  x *= shoulder / y;
  float most = max(x.r, max(x.g, x.b));
  return most > 1. ? x / most : x;
}

// The TV's picture, read at four points of each pixel so that it doesn't flicker as the camera moves. It is read inside a
// branch, where the slopes that say how fine to read it are undefined at the picture's edges: so they are given.
vec3 video(sampler2D image, vec4 part, vec2 at, vec2 pixel) {
  vec2 corner = part.xy + at * part.zw, size = pixel * part.zw, fine = size * .47; // a little sharper than a pixel is
  vec2 slopeX = vec2(fine.x, 0), slopeY = vec2(0, fine.y);
  vec3 sum = toLight(textureGrad(image, corner + vec2(.125, -.375) * size, slopeX, slopeY).rgb);
  sum += toLight(textureGrad(image, corner + vec2(-.375, -.125) * size, slopeX, slopeY).rgb);
  sum += toLight(textureGrad(image, corner + vec2(.375, .125) * size, slopeX, slopeY).rgb);
  sum += toLight(textureGrad(image, corner + vec2(-.125, .375) * size, slopeX, slopeY).rgb);
  return sum * .25;
}

vec3 onScreen(vec2 at, vec2 pixel) {
  if (opens) return video(opening, vec4(0, 0, 1, 1), at, pixel);
  vec3 now = video(pictureB, partB, at, pixel);
  if (mixAB < 1.) now = mix(video(pictureA, partA, at, pixel), now, mixAB);
  return now;
}

// The shelf under the TV mirrors the foot of the picture, which the folded light is too coarse to tell.
vec3 withShelf(vec3 tint, vec2 tv) {
  float below = (tv.y - 1.) * TV_SIZE.y;
  float shelf = ramp(.030, .040, below) * ramp(.125, .105, below)
              * ramp(-.03, -.005, tv.x) * ramp(1.03, 1.005, tv.x);
  if (shelf <= 0.) return tint;
  vec2 at = vec2(clamp(tv.x, 0., 1.), .9);
  vec3 foot = toLight(textureLod(pictureB, partB.xy + at * partB.zw, 6.).rgb);
  if (mixAB < 1.) foot = mix(toLight(textureLod(pictureA, partA.xy + at * partA.zw, 6.).rgb), foot, mixAB);
  if (opens) foot = toLight(textureLod(opening, at, 6.).rgb);
  return mix(tint, foot * screen * mirror, shelf);
}

vec3 withTV(vec3 colour, vec2 tv) {
  float near = (SCREEN_AT - camera.z) / SCREEN_AT;
  vec2 pixel = frame.zw / pixels * near / TV_SIZE;

  // the black border; its outer edge catches a little of the room's light, so it reads on a dark wall too
  vec2 middle = vec2(.5 * TV_SIZE.x, (TV_SIZE.y + FOOT - SIDE) * .5);
  vec2 extent = vec2(.5 * TV_SIZE.x + SIDE, (TV_SIZE.y + FOOT + SIDE) * .5);
  vec2 beyond = abs(tv * TV_SIZE - middle) - extent + .006;
  float line = pixel.x * TV_SIZE.x, edge = length(max(beyond, 0.)) + min(max(beyond.x, beyond.y), 0.) - .006;
  vec3 border = vec3(.0016) + colour * .10 * ramp(-line * 1.6 - .002, 0., edge);
  colour = mix(colour, border, ramp(line * .7, -line * .7, edge));

  vec2 inside = ramp(.5 + pixel * .7, .5 - pixel * .7, abs(tv - .5));
  float lit = inside.x * inside.y * screen;
  if (lit > 0.) colour = mix(colour, onScreen(clamp(tv, 0., 1.), pixel), lit);

  if (standby > 0.) {
    float away = length((tv - vec2(.5, 1. + FOOT * .5 / TV_SIZE.y)) * TV_SIZE);
    float point = frame.z / pixels.x * near, radius = max(.0062, point * 1.5);
    colour = mix(colour, vec3(.95, .016, .045), ramp(radius + point * .8, radius - point * .6, away) * standby);
  }
  return colour;
}

void main() {
  vec2 at = gl_FragCoord.xy / pixels;
  at.y = 1. - at.y;

  // the way this pixel looks, and where it meets the wall and the sofa from where the camera stands
  vec2 way = (vec2(frame.x + at.x * frame.z, frame.y - at.y * frame.w) - EYE) / WALL_AT;
  vec2 wall = EYE + (camera.xy + way * (SCREEN_AT - camera.z) - EYE) * WALL_AT / SCREEN_AT;
  vec2 near = EYE + (camera.xy + lean + way * (SOFA_AT - camera.z) - EYE) * WALL_AT / SOFA_AT;
  vec2 onBack = vec2(wall.x - WALL.x, WALL.y - wall.y) / WALL.zw;
  vec2 onFront = vec2(near.x - frontWall.x, frontWall.y - near.y) / frontWall.zw;
  vec2 onNight = vec2(near.x - WALL.x, WALL.y - near.y) / WALL.zw;
  vec2 tv = vec2(wall.x - TV_CORNER.x, TV_CORNER.y - wall.y) / TV_SIZE;
  bool night = dot(skyLight + moonLight, vec3(1)) > 0.;

  vec3 light = cube(texture(back, onBack).rgb) * layerTops.x * withShelf(soft(backTint, onBack), tv);
  if (night) light += cube(texture(sky, onBack).rgb) * nightTops.x * skyLight
                    + cube(texture(moon, onBack).rgb) * nightTops.y * moonLight;
  vec3 colour = withTV(seen(light), tv);

  // The front layer's picture holds its colours on the left and its shape on the right. The slopes are taken outside
  // the branch: inside it they are undefined at its edges, and drew hairlines.
  vec2 slopeX = dFdx(onFront) * vec2(.5, 1), slopeY = dFdy(onFront) * vec2(.5, 1);
  vec2 nightX = dFdx(onNight), nightY = dFdy(onNight);
  if (onFront.x > 0. && onFront.x < 1. && onFront.y > 0. && onFront.y < 1. && camera.z < 3.4) {
    float x = clamp(onFront.x, .001, .999) * .5;
    float shape = textureGrad(front, vec2(x + .5, onFront.y), slopeX, slopeY).r;
    float cover = shape * ramp(.002, .01, onFront.x) * ramp(.002, .01, onFront.y)
                * ramp(3.4, 2.7, camera.z);
    if (cover > .003) {
      vec3 lit = cube(textureGrad(front, vec2(x, onFront.y), slopeX, slopeY).rgb) * layerTops.y / max(shape, .04)
               * soft(frontTint, onFront);
      if (night) lit += cube(textureGrad(sky, onNight, nightX, nightY).rgb) * nightTops.x * skyLight
                      + cube(textureGrad(moon, onNight, nightX, nightY).rgb) * nightTops.y * moonLight;
      colour = mix(colour, seen(lit), cover);
    }
  }

  if (fade.y > 0.) colour *= 1. - ramp(fade.x, fade.y, at.y);
  vec2 off = at - .5;
  colour *= (1. - vignette * dot(off, off)) * (1. - dusk * ramp(.5, .25, at.y));
  // a grain finer than one step of colour, so that the dark walls show no bands
  float noise = random(gl_FragCoord.xy + grain) + random(gl_FragCoord.yx + grain + 17.) - 1.;
  result = vec4(toScreen(colour) + noise * 1.3 / 255., 1);
}`;
