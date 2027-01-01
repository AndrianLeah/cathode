// The live room: pictures of its light, computed ahead (design/landing/room), put together with the colours on the TV.
import { asset, compile, loadBitmap } from '../kit.js';
import { COLUMNS, ROWS } from '../pictures.js';
import { ROOM, TINT, VERTEX } from './shaders.js';
import { EYE } from './space.js';

// Where the TV is in each layer's picture, and how fast its light grows late with the distance from it.
const SOURCE = { back: [0.633, 0.604, 1.15], front: [0.45, 0.4, 0.7] };
const NO_LIGHT = [0, 0, 0];

/** The room on a canvas, or null where WebGL can't draw it. `ready` settles when everything it needs has come. */
export async function createRoom(canvas) {
  const gl = canvas.getContext('webgl2', {
    alpha: false,
    antialias: false,
    depth: false,
    powerPreference: 'high-performance',
  });
  if (!gl) return null;
  if (!gl.getExtension('EXT_color_buffer_float') && !gl.getExtension('EXT_color_buffer_half_float')) return null;
  const sharper = gl.getExtension('EXT_texture_filter_anisotropic');

  const tint = compile(gl, VERTEX, TINT);
  const room = compile(gl, VERTEX, ROOM);
  gl.bindVertexArray(gl.createVertexArray());
  gl.pixelStorei(gl.UNPACK_ALIGNMENT, 1);

  function texture(filter = gl.LINEAR, smaller = filter) {
    const made = gl.createTexture();
    gl.bindTexture(gl.TEXTURE_2D, made);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, filter);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, smaller);
    return made;
  }

  /** A picture that is seen smaller than it is, so with its smaller copies. */
  function pictureTexture(bitmap) {
    const made = texture(gl.LINEAR, gl.LINEAR_MIPMAP_LINEAR);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGB8, gl.RGB, gl.UNSIGNED_BYTE, bitmap);
    gl.generateMipmap(gl.TEXTURE_2D);
    if (sharper) gl.texParameterf(gl.TEXTURE_2D, sharper.TEXTURE_MAX_ANISOTROPY_EXT, 4);
    return made;
  }

  /** Numbers in a picture: read one by one, never blended. */
  function mapsTexture(bitmap) {
    const made = texture(gl.NEAREST);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.R8, gl.RED, gl.UNSIGNED_BYTE, bitmap);
    return made;
  }

  const black = texture(gl.NEAREST);
  gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, 1, 1, 0, gl.RGBA, gl.UNSIGNED_BYTE, new Uint8Array([0, 0, 0, 255]));

  // The values must arrive as they were written, untouched by the screen's colours.
  const load = (name) =>
    loadBitmap(`light/${name}.webp`, { premultiplyAlpha: 'none', colorSpaceConversion: 'none' });

  async function loadLayer(name, about) {
    const [image, maps] = await Promise.all([load(name), load(`${name}-maps`)]);
    const target = texture();
    gl.texStorage2D(gl.TEXTURE_2D, 1, gl.RGBA16F, ...about.size);
    const buffer = gl.createFramebuffer();
    gl.bindFramebuffer(gl.FRAMEBUFFER, buffer);
    gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.COLOR_ATTACHMENT0, gl.TEXTURE_2D, target, 0);
    gl.bindFramebuffer(gl.FRAMEBUFFER, null);
    return {
      ...about,
      source: SOURCE[name],
      image: pictureTexture(image),
      maps: mapsTexture(maps),
      tint: target,
      buffer,
      cells: new Float32Array(about.grid[0] * about.grid[1] * 3),
    };
  }

  const loadNight = async (name, about) => ({ top: about.top, image: pictureTexture(await load(name)) });

  let layers = null;
  const ready = (async () => {
    const about = await (await fetch(asset('light/room.json'))).json();
    const [back, front, sky, moon] = await Promise.all([
      loadLayer('back', about.back),
      loadLayer('front', about.front),
      loadNight('sky', about.sky),
      loadNight('sun', about.sun),
    ]);
    layers = { back, front, sky, moon };
  })();

  /** The screen's sixteen by nine colours, folded into one colour for each of a layer's maps. */
  function fold(layer, screen) {
    const [across, down] = layer.grid;
    const { cells } = layer;
    const wide = COLUMNS / across;
    const tall = ROWS / down;
    cells.fill(0);
    for (let row = 0; row < ROWS; row++) {
      for (let column = 0; column < COLUMNS; column++) {
        const to = (Math.floor(row / tall) * across + Math.floor(column / wide)) * 3;
        const from = (row * COLUMNS + column) * 3;
        for (let c = 0; c < 3; c++) cells[to + c] += screen[from + c] / (wide * tall);
      }
    }
    const base = [0, 0, 0];
    const colours = new Float32Array(72);
    for (let k = 0; k < layer.k; k++) {
      for (let c = 0; c < 3; c++) {
        let sum = 0;
        for (let i = 0; i < across * down; i++) sum += layer.b[k][i] * cells[i * 3 + c];
        base[c] += sum * layer.lo[k];
        colours[k * 3 + c] = sum * (layer.hi[k] - layer.lo[k]);
      }
    }
    return { base, colours };
  }

  function bind(unit, image, uniform) {
    gl.activeTexture(gl.TEXTURE0 + unit);
    gl.bindTexture(gl.TEXTURE_2D, image);
    gl.uniform1i(uniform, unit);
  }

  function drawTint(layer, tv) {
    const { uniforms: u } = tint;
    const now = fold(layer, tv.light);
    const late = fold(layer, tv.lateLight);
    gl.useProgram(tint.program);
    gl.bindFramebuffer(gl.FRAMEBUFFER, layer.buffer);
    gl.viewport(0, 0, ...layer.size);
    bind(0, layer.maps, u.maps);
    gl.uniform3i(u.tiles, ...layer.size, layer.cols);
    gl.uniform1i(u.count, layer.k);
    gl.uniform3fv(u.base, now.base);
    gl.uniform3fv(u.colours, now.colours);
    gl.uniform3fv(u.lateBase, late.base);
    gl.uniform3fv(u.lateColours, late.colours);
    gl.uniform3f(u.source, ...layer.source);
    gl.drawArrays(gl.TRIANGLES, 0, 3);
    gl.bindFramebuffer(gl.FRAMEBUFFER, null);
  }

  /** Gives the room one of the two pictures on the TV, which is uploaded the first time. */
  function bindPicture(unit, shown, uniform, partUniform) {
    const picture = shown?.picture;
    if (picture?.bitmap) picture.texture ??= pictureTexture(picture.bitmap);
    const { x, y, width } = shown?.part ?? { x: 0.5, y: 0.5, width: 1 };
    bind(unit, picture?.texture ?? black, uniform);
    gl.uniform4f(partUniform, x - width / 2, y - width / 2, width, width);
  }

  let openingTexture = null;
  let openingChanges = 0;

  /** Gives the room the opening's canvas, which is uploaded each time it has changed. */
  function bindOpening(unit, opening, uniform) {
    if (opening && !openingTexture) {
      openingTexture = texture(gl.LINEAR, gl.LINEAR_MIPMAP_LINEAR);
      const { width, height } = opening.canvas;
      gl.texStorage2D(gl.TEXTURE_2D, Math.floor(Math.log2(Math.max(width, height))) + 1, gl.RGBA8, width, height);
    }
    bind(unit, openingTexture ?? black, uniform);
    if (!opening || opening.changes === openingChanges) return;
    openingChanges = opening.changes;
    gl.texSubImage2D(gl.TEXTURE_2D, 0, 0, 0, gl.RGBA, gl.UNSIGNED_BYTE, opening.canvas);
    gl.generateMipmap(gl.TEXTURE_2D);
  }

  /**
   * Draws one frame. `opening` is there while the TV shows it, `frame` is the part of the wall the canvas shows, `camera` where the camera stands ({x, z,
   * forward}), `sky` and `moon` the colours of the light from the window; the rest are numbers with a use of their own
   * in shaders.js. Returns false until the room has come.
   */
  function draw(tv, scene) {
    if (!layers || !canvas.width) return false;
    const { back, front, sky, moon } = layers;
    drawTint(back, tv);
    drawTint(front, tv);

    const { uniforms: u } = room;
    const { frame, camera = { ...EYE, forward: 0 }, lean = [0, 0], fade = [0, 0], opening = null } = scene;
    const { cut } = front;
    gl.useProgram(room.program);
    gl.viewport(0, 0, canvas.width, canvas.height);
    bind(0, back.image, u.back);
    bind(1, back.tint, u.backTint);
    bind(2, front.image, u.front);
    bind(3, front.tint, u.frontTint);
    bind(4, sky.image, u.sky);
    bind(5, moon.image, u.moon);
    bindPicture(6, tv.from, u.pictureA, u.partA);
    bindPicture(7, tv.to, u.pictureB, u.partB);
    bindOpening(8, opening, u.opening);
    gl.uniform1i(u.opens, Number(Boolean(opening)));
    gl.uniform1f(u.mixAB, tv.from ? tv.mix : 1);
    gl.uniform1f(u.screen, tv.screen);
    gl.uniform2f(u.pixels, canvas.width, canvas.height);
    gl.uniform4f(u.frame, frame.left, frame.top, frame.width, frame.height);
    gl.uniform4f(u.frontWall, cut.x0, cut.z1, cut.x1 - cut.x0, cut.z1 - cut.z0);
    gl.uniform3f(u.camera, camera.x, camera.z, camera.forward);
    gl.uniform2f(u.lean, ...lean);
    gl.uniform2f(u.fade, ...fade);
    gl.uniform2f(u.layerTops, back.top, front.top);
    gl.uniform2f(u.nightTops, sky.top, moon.top);
    gl.uniform3f(u.skyLight, ...(scene.sky ?? NO_LIGHT));
    gl.uniform3f(u.moonLight, ...(scene.moon ?? NO_LIGHT));
    gl.uniform1f(u.gain, scene.gain);
    gl.uniform1f(u.mirror, scene.mirror ?? 1);
    gl.uniform1f(u.standby, scene.standby ?? 0);
    gl.uniform1f(u.vignette, scene.vignette ?? 0.55);
    gl.uniform1f(u.dusk, scene.dusk ?? 0);
    gl.uniform1f(u.grain, (scene.grain ?? 0) % 97);
    gl.drawArrays(gl.TRIANGLES, 0, 3);
    return true;
  }

  return { draw, ready };
}
