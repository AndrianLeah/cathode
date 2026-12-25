"""Turns the renders into the page's pictures, as PNG, and their numbers, in pack.json. bake.py runs it.

For each layer of the room: one picture under a white screen, and a few small maps that say which part of the screen
lights each point. The page multiplies the maps by the colours of the video, sixteen by nine, on every frame.

Usage: blender -b --factory-startup -P pack.py -- <work folder>
  The work folder holds what render.py wrote, and grids.json: the 64 by 36 colours of pictures a TV shows, which say
  what light is worth keeping.
"""
import json
import os
import sys

import numpy as np
import OpenImageIO as oiio

GRID_X, GRID_Y = 16, 9
# What the renders show of the wall (scene.VIEW): left edge, top edge, width and height.
VIEW_LEFT, VIEW_TOP, VIEW_WIDTH, VIEW_HEIGHT = -2.45, 3.45, 5.1, 4.1
# The part of the wall the front layer's picture keeps: the rest of it is empty.
FRONT_CUT = dict(x0=-1.45, x1=2.65, z0=-0.65, z1=2.45)


def to_linear(c):
    return np.where(c <= 0.04045, c / 12.92, ((c + 0.055) / 1.055) ** 2.4)


def screen_colours(work):
    """The pictures of grids.json as light, each folded to the grid: pictures x rows x columns x RGB."""
    with open(os.path.join(work, 'grids.json')) as file:
        grids = json.load(file)
    pixels = np.array([colours for _, colours in grids], np.float64).reshape(-1, 36, 64, 3) / 255
    return to_linear(pixels).reshape(-1, GRID_Y, 4, GRID_X, 4, 3).mean((2, 4))


def gaussian(radius, sigma):
    kernel = np.exp(-0.5 * (np.arange(-radius, radius + 1) / sigma) ** 2)
    return kernel / kernel.sum()


def blur(a, sigma):
    """A Gaussian blur of the first two axes."""
    radius = max(1, int(3 * sigma))
    kernel = gaussian(radius, sigma)
    for axis in (0, 1):
        padding = [(0, 0)] * a.ndim
        padding[axis] = (radius, radius)
        padded = np.pad(a, padding, 'edge')
        a = sum(kernel[i] * np.take(padded, np.arange(i, i + a.shape[axis]), axis) for i in range(2 * radius + 1))
    return a


def smear(a, sigma):
    """A Gaussian blur along the rows only."""
    radius = int(3 * sigma)
    kernel = gaussian(radius, sigma)
    padded = np.pad(a, [(0, 0), (radius, radius), (0, 0)], 'edge')
    return sum(kernel[i] * padded[:, i:i + a.shape[1]] for i in range(2 * radius + 1))


def fill(values, mask):
    """Spreads the values past the edge of a cut-out, so its soft edge reads a true colour."""
    inside = values * mask[..., None]
    weight = mask.astype(np.float64)
    filled = inside.copy()
    covered = weight.copy()
    # Wider and wider blurs, each only for the points the narrower ones did not reach.
    for sigma in (1.5, 4, 10, 30, 90):
        colour = blur(inside, sigma)
        reach = blur(weight, sigma)
        reached = (covered < 0.5) & (reach > 1e-4)
        filled[reached] = colour[reached] / reach[reached][:, None]
        covered[reached] = 1
    filled[covered < 0.5] = values.mean((0, 1))
    return filled


def write_png(path, a):
    pixels = np.ascontiguousarray(np.clip(a * 255 + 0.5, 0, 255).astype(np.uint8))
    if pixels.ndim == 2:
        pixels = pixels[..., None]
    out = oiio.ImageOutput.create(path)
    out.open(path, oiio.ImageSpec(pixels.shape[1], pixels.shape[0], pixels.shape[2], oiio.UINT8))
    out.write_image(pixels)
    out.close()


def cube_root(a, top):
    """How the pictures of light are stored: it spends their 8 bits where the eye sees them."""
    return np.clip(a / top, 0, 1) ** (1 / 3)


def cut_slices(cut, height):
    """The rows and columns of a render `height` pixels tall that show `cut`."""
    rows = slice(round((VIEW_TOP - cut['z1']) / VIEW_HEIGHT * height),
                 round((VIEW_TOP - cut['z0']) / VIEW_HEIGHT * height))
    columns = slice(round((cut['x0'] - VIEW_LEFT) / VIEW_WIDTH * height * VIEW_WIDTH / VIEW_HEIGHT),
                    round((cut['x1'] - VIEW_LEFT) / VIEW_WIDTH * height * VIEW_WIDTH / VIEW_HEIGHT))
    return rows, columns


def shares(cells, total, layer):
    """The part of each point's light that comes from each cell of the screen: rows x columns x cells."""
    count = len(cells)
    sigma = 0.8
    light = np.stack([blur(cells[i], sigma) for i in range(count)], -1)
    whole = blur(total[..., :3], sigma)
    if layer == 'back':
        # The cabinet's top is almost a mirror: there one part of the screen runs into the next, as a real picture would.
        height = cells.shape[1]
        top = slice(round((VIEW_TOP - 0.39) / VIEW_HEIGHT * height), round((VIEW_TOP - 0.17) / VIEW_HEIGHT * height))
        light[top] = smear(light[top], 5.5)
        whole[top] = smear(whole[top], 5.5)
    # A cell was rendered in one channel: cell i in channel i modulo 3.
    channel = np.arange(count) % 3
    result = light / np.maximum(whole[..., channel], 1e-7)
    result = np.clip(result, 0, None)
    result /= np.maximum(result.sum(-1, keepdims=True), 1e-6)
    if layer == 'front':
        result = fill(result, total[..., 3] > 0.6)
    return result


def compress(share, colours, k):
    """
    Folds the shares of all the cells into k maps, chosen for the light that `colours` (pictures x cells x RGB) would
    give. Returns the maps (points x k, 0 to 1), their lowest and highest values, the matrix that folds the screen's
    colours to match, and the error of each picture's light against the full shares.
    """
    count = colours.shape[1]
    samples = colours.transpose(0, 2, 1).reshape(-1, count)
    covariance = samples.T @ samples / len(samples)
    covariance += np.eye(count) * np.trace(covariance) / count * 0.02
    # Principal components of the shares, measured in the light they make rather than cell by cell.
    values, vectors = np.linalg.eigh(covariance)
    root = vectors * np.sqrt(values) @ vectors.T
    inverse_root = vectors / np.sqrt(values) @ vectors.T
    weighted = share.reshape(-1, count) @ root
    _, directions = np.linalg.eigh(weighted.T @ weighted)
    directions = directions[:, ::-1][:, :k]
    maps = weighted @ directions
    basis = directions.T @ inverse_root

    low = np.percentile(maps, 0.02, 0)
    high = np.percentile(maps, 99.98, 0)
    stored = np.round(np.clip((maps - low) / (high - low), 0, 1) * 255) / 255
    restored = stored * (high - low) + low
    by_cell = colours.transpose(1, 0, 2).reshape(count, -1)
    true = share.reshape(-1, count) @ by_cell
    got = restored @ (basis @ by_cell)
    error = np.abs(got - true).mean(0) / true.mean(0)
    return stored, low, high, basis, error


def pack_layer(work, layer, colours, k, columns, cut=None):
    """Writes pack-<layer>.png and pack-<layer>-maps.png, and returns the layer's numbers."""
    cells = np.load(os.path.join(work, f'cells-{layer}.npy')).astype(np.float64)
    total = np.load(os.path.join(work, f'sum-{layer}.npy')).astype(np.float64)
    white = np.load(os.path.join(work, f'white-{layer}.npy')).astype(np.float64)
    if cut:
        rows_kept, columns_kept = cut_slices(cut, cells.shape[1])
        cells = cells[:, rows_kept, columns_kept]
        rows_kept, columns_kept = cut_slices(cut, total.shape[0])
        total = total[rows_kept, columns_kept]
        rows_kept, columns_kept = cut_slices(cut, white.shape[0])
        white = white[rows_kept, columns_kept]
    height, width = cells.shape[1:]
    stored, low, high, basis, error = compress(shares(cells, total, layer), colours, k)

    # The k maps, side by side in one grey picture.
    rows = k // columns
    atlas = np.zeros((rows * height, columns * width))
    stored = stored.reshape(height, width, k)
    for i in range(k):
        row, column = i // columns, i % columns
        atlas[row * height:(row + 1) * height, column * width:(column + 1) * width] = stored[..., i]
    write_png(os.path.join(work, f'pack-{layer}-maps.png'), atlas)

    top = np.percentile(white[..., :3], 99.9)
    picture = cube_root(white[..., :3], top)
    if layer == 'front':  # its shape stands to the right of its colours
        picture = np.concatenate([picture, np.repeat(white[..., 3:], 3, -1)], 1)
    write_png(os.path.join(work, f'pack-{layer}.png'), picture)

    numbers = dict(grid=[GRID_X, GRID_Y], k=k, cols=columns, size=[width, height], top=round(float(top), 5),
                   lo=[round(float(v), 5) for v in low], hi=[round(float(v), 5) for v in high],
                   b=[[round(float(v), 4) for v in row] for row in basis])
    if cut:
        numbers['cut'] = cut
    print(f'bake: {layer} {picture.shape} K {k} error mean {error.mean():.3f} worst {error.max():.3f}', flush=True)
    return numbers


def pack_night(work, name):
    """Writes pack-<name>.png, the light of the sky or of the sun, and returns its numbers."""
    light = np.load(os.path.join(work, f'{name}.npy')).astype(np.float64)
    top = np.percentile(light, 99.9)
    write_png(os.path.join(work, f'pack-{name}.png'), cube_root(light, top))
    return dict(top=round(float(top), 5))


def main():
    work = sys.argv[sys.argv.index('--') + 1]
    colours = screen_colours(work).reshape(-1, GRID_X * GRID_Y, 3)
    numbers = {
        'back': pack_layer(work, 'back', colours, k=20, columns=5),
        'front': pack_layer(work, 'front', colours, k=12, columns=4, cut=FRONT_CUT),
        'sky': pack_night(work, 'sky'),
        'sun': pack_night(work, 'sun'),
    }
    with open(os.path.join(work, 'pack.json'), 'w') as file:
        json.dump(numbers, file)


main()
