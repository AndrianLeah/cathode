"""Computes the light of the landing page's room, from the model to the pictures the page loads.

It builds the room with and without its window, renders it with Cycles, packs the renders and writes
{back,back-maps,front,front-maps,sky,sun}.webp and room.json. Needs Pillow here and Blender 5.3.

Usage: python3 design/landing/room/bake.py <work folder> [--blender <path>] [--output <folder>]
  <work folder>  scratch space for the .blend files, the renders and bake.log
  --blender      Blender's program, when it is neither on the PATH nor where its installer puts it
  --output       where the pictures go instead of site/assets/light
"""
import argparse
import json
import shutil
import subprocess
import sys
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]

# The settings the committed pictures were made with, in order: render.py's step and its options.
RENDERS = [
    ['blend'],
    ['blend', 'window=dusk'],
    ['cells', 'w=440', 'spp=400', 'grid=16x9'],
    ['white', 'w=2200', 'spp=600'],
    ['sky', 'file=dusk', 'w=1500', 'spp=600'],
    ['sun', 'file=dusk', 'w=1500', 'spp=500'],
]
QUALITY = {'back': 95, 'front': 93, 'sky': 88, 'sun': 90}
MAPS_QUALITY = 94


def find_blender():
    found = shutil.which('blender')
    if found:
        return found
    installed = sorted(Path('C:/Program Files/Blender Foundation').glob('*/blender.exe'))
    if installed:
        return installed[-1]
    sys.exit('bake: Blender not found, give --blender <path>')


def run_in_blender(blender, script, arguments, log):
    """Runs a script inside Blender, keeping all it says in the log and showing the lines meant to be read."""
    command = [str(blender), '-b', '--factory-startup', '--python-exit-code', '1', '-P', str(HERE / script), '--',
               *arguments]
    process = subprocess.Popen(command, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, encoding='utf-8',
                               errors='replace')
    last = []
    for line in process.stdout:
        log.write(line)
        log.flush()
        last = [*last[-19:], line]
        if line.startswith('bake:'):
            print(line, end='', flush=True)
    if process.wait() != 0:
        sys.exit(''.join(last) + f'bake: {script} failed, see {log.name}')


def screen_pictures():
    """Pictures a TV shows: the videos' cards, the videos themselves while playing, and the app's screens."""
    pictures = ROOT / 'design/video-pictures'
    return [
        *sorted(pictures.glob('*-card.webp')),
        *sorted((pictures / 'playing').glob('*.webp')),
        *sorted((ROOT / 'site/assets/screens').glob('*.webp')),
    ]


def write_grids(path):
    """The 64 by 36 colours of each of those pictures, for pack.py."""
    grids = []
    for picture in screen_pictures():
        with Image.open(picture) as image:
            small = image.convert('RGB').resize((64, 36), Image.BOX)
        grids.append([picture.name, list(small.tobytes())])
    path.write_text(json.dumps(grids), encoding='utf-8')


def write_output(work, output):
    """The packed PNGs as WebP, and their numbers as room.json."""
    numbers = json.loads((work / 'pack.json').read_text(encoding='utf-8'))
    output.mkdir(parents=True, exist_ok=True)
    for name, quality in QUALITY.items():
        pictures = [(name, quality)]
        if 'k' in numbers[name]:
            pictures.append((f'{name}-maps', MAPS_QUALITY))
        for picture, picture_quality in pictures:
            target = output / f'{picture}.webp'
            with Image.open(work / f'pack-{picture}.png') as image:
                image.save(target, 'WEBP', quality=picture_quality, method=6)
                print(f'bake: {target.name} {image.width}x{image.height} {target.stat().st_size / 1024:.0f} KB')
    (output / 'room.json').write_text(json.dumps(numbers, separators=(',', ':')), encoding='utf-8', newline='\n')


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument('work', type=Path)
    parser.add_argument('--blender')
    parser.add_argument('--output', type=Path, default=ROOT / 'site/assets/light')
    arguments = parser.parse_args()
    blender = arguments.blender or find_blender()
    work = arguments.work.resolve()
    work.mkdir(parents=True, exist_ok=True)

    write_grids(work / 'grids.json')
    with open(work / 'bake.log', 'w', encoding='utf-8') as log:
        for step, *options in RENDERS:
            run_in_blender(blender, 'render.py', [step, str(work), *options], log)
        run_in_blender(blender, 'pack.py', [str(work)], log)
    write_output(work, arguments.output)


if __name__ == '__main__':
    main()
