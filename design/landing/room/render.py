"""Renders the room's light into numpy arrays, inside Blender. bake.py runs it.

Usage: blender -b --factory-startup -P render.py -- <what> <work folder> [name=value ...]
  blend   saves the model as <window or room>.blend; window=<name> gives the left wall its window
  cells   the room lit by each part of the screen, and by all of it: cells-back, sum-back, cells-front, sum-front
  white   the room under a white screen: white-back, white-front
  sky     the light of the evening through the window: sky (needs file=<the window's blend>)
  sun     the light of the moon through the window: sun (needs file=<the window's blend>)
  w=<width in pixels> spp=<samples per pixel> grid=<columns>x<rows> file=<blend to open, default room>
"""
import os
import sys
import time

# Blender does not put a script's folder on the path, and nothing is to be left beside the scripts.
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
sys.dont_write_bytecode = True

import bpy
import numpy as np
import OpenImageIO as oiio

import scene


def shoot(stage, work, name, samples):
    """Renders the scene and returns it as floats, rows from the top, RGBA."""
    stage.cycles.samples = samples
    render = stage.render
    render.image_settings.file_format = 'OPEN_EXR'
    render.image_settings.color_mode = 'RGBA'
    render.image_settings.color_depth = '32'
    render.filepath = os.path.join(work, '_' + name + '.exr')
    started = time.time()
    bpy.ops.render.render(write_still=True)
    buffer = oiio.ImageBuf(render.filepath)
    pixels = buffer.get_pixels(oiio.FLOAT)
    del buffer
    os.remove(render.filepath)
    print('bake:', name, pixels.shape, round(time.time() - started, 1), 's', flush=True)
    return pixels


def show_layer(room, front, which):
    """
    'back': the room without what stands before it, which still blocks and bounces the light.
    'front': only what stands before the room, on nothing.
    """
    for thing in room.objects:
        thing.visible_camera = which != 'front'
    for thing in front.objects:
        thing.visible_camera = which != 'back'
    bpy.context.scene.render.film_transparent = which == 'front'


def render_white(stage, work, room, front, samples):
    scene.screen()
    for layer in ('back', 'front'):
        show_layer(room, front, layer)
        np.save(os.path.join(work, f'white-{layer}'), shoot(stage, work, f'white {layer}', samples))


def render_cells(stage, work, room, front, samples, grid):
    across, down = grid
    cells = [(column, row) for row in range(down) for column in range(across)]
    for layer in ('back', 'front'):
        show_layer(room, front, layer)
        lit = []
        # Three cells at a time, in red, green and blue: light adds up, and a surface answers each the same way.
        for first in range(0, len(cells), 3):
            screens = [scene.screen(cell, grid, [float(channel == colour) for colour in range(3)])
                       for channel, cell in enumerate(cells[first:first + 3])]
            name = f'{layer} {first // 3 + 1} of {(len(cells) + 2) // 3}'
            pixels = shoot(stage, work, name, samples).astype(np.float32)
            lit += [pixels[..., channel] for channel in range(len(screens))]
            for screen in screens:
                bpy.data.objects.remove(screen)
        # The whole screen at once, with less noise: what the cells together must add up to.
        screen = scene.screen()
        np.save(os.path.join(work, f'sum-{layer}'), shoot(stage, work, f'{layer} sum', samples * 4))
        bpy.data.objects.remove(screen)
        np.save(os.path.join(work, f'cells-{layer}'), np.stack(lit).astype(np.float32))


def main():
    arguments = sys.argv[sys.argv.index('--') + 1:]
    what, work = arguments[0], os.path.abspath(arguments[1])
    options = dict(argument.split('=') for argument in arguments[2:])
    os.makedirs(work, exist_ok=True)

    if what == 'blend':
        window = 'window' in options
        scene.build(window)
        bpy.ops.wm.save_as_mainfile(filepath=os.path.join(work, options.get('window', 'room') + '.blend'))
        return

    bpy.ops.wm.open_mainfile(filepath=os.path.join(work, options.get('file', 'room') + '.blend'))
    stage = bpy.context.scene
    scene.use_gpu(stage)
    room, front = bpy.data.collections['room'], bpy.data.collections['front']
    scene.camera(stage, int(options['w']))
    samples = int(options['spp'])
    if what == 'white':
        render_white(stage, work, room, front, samples)
    elif what == 'cells':
        grid = tuple(map(int, options['grid'].split('x')))
        render_cells(stage, work, room, front, samples, grid)
    elif what in ('sky', 'sun'):
        getattr(scene, what)(stage)
        np.save(os.path.join(work, what), shoot(stage, work, what, samples)[..., :3])
    else:
        sys.exit(f'bake: unknown step {what}')


main()
