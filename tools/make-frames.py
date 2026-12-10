#!/usr/bin/env python3
"""Draw every state of the face, as the simulator draws it, into images and one sheet of them all.

    tools/make-frames.py [--device fenix7x] [--out DIR] [NAME ...]      (make frames)

Each frame is a build of its own (graphics.jungle): the face's code with the clock, the list and the
power mode of one capture/Frame.mc, run in the simulator inside the container CI uses, so it needs
Docker and garmin-graphics-generator, and leaves the desktop's simulator alone. Every venue is
fictional (sample/Sample.mc).
"""
import argparse
import re
import shutil
import subprocess
import sys
import tempfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
JUNGLES = 'monkey.jungle;graphics.jungle;{}.jungle'
# name: the constants of capture/Frame.mc that differ from the committed ones; EDITION is the build's.
FRAMES = {
    'full': {},
    'lite': {'EDITION': 'lite'},
    'bakery': {'FIRST': 1},
    'long-name': {'FIRST': 2},
    'bar': {'FIRST': 3},
    'cafe': {'FIRST': 4},
    'one': {'STATE': 'Sample.ONE'},
    'empty': {'STATE': 'Sample.EMPTY'},
    'stale': {'AGE': 20 * 60},
    'failed': {'FAILURE': -104},
    'old': {'AGE': 90 * 60},
    'never': {'STATE': 'Sample.NEVER'},
    'north': {'BEARING': 0},
    'south-west': {'BEARING': 205},
    'twelve-hour': {'IS_24_HOUR': 'false', 'MOMENT': 1796894100},
    'always-on': {'ALWAYS_ON': 'true'},
    'always-on-stale': {'ALWAYS_ON': 'true', 'AGE': 20 * 60},
    'always-on-never': {'ALWAYS_ON': 'true', 'STATE': 'Sample.NEVER'},
}


def image():
    """The tester image CI pins, so that the frames come from what CI tests with."""
    return re.search(r'^IMAGE := (\S+)', (ROOT / 'Makefile').read_text(), re.M).group(1)


def frame_source(changes):
    text = (ROOT / 'capture/Frame.mc').read_text()
    for name, value in changes.items():
        if name == 'EDITION':
            continue
        text, found = re.subn(rf'(const {name} = )[^;]+;', rf'\g<1>{value};', text)
        if found != 1:
            sys.exit(f'capture/Frame.mc has no constant {name}')
    return text


def capture(name, device, out, tool):
    changes = FRAMES[name]
    with tempfile.TemporaryDirectory(dir=ROOT / 'gen') as work:
        tree = Path(work) / 'tree'
        files = subprocess.run(['git', 'ls-files', '-co', '--exclude-standard'], cwd=ROOT, check=True,
                               capture_output=True, text=True).stdout.splitlines()
        for f in files:
            if (ROOT / f).is_file():
                (tree / f).parent.mkdir(parents=True, exist_ok=True)
                shutil.copy(ROOT / f, tree / f)
        (tree / 'capture/Frame.mc').write_text(frame_source(changes))
        shots = Path(work) / 'shots'
        run = subprocess.run([tool, 'shots', '-p', str(tree), '-d', device, '-o', str(shots), '-n', '1', '--timezone', 'UTC',
                              '--image', image(), '--jungle', JUNGLES.format(changes.get('EDITION', 'premium'))],
                             capture_output=True, text=True)
        if run.returncode != 0:
            print(run.stdout[-2000:], run.stderr[-2000:], file=sys.stderr)
            return None
        path = out / f'{device}-{name}.png'
        shutil.copy(shots / 'screen-1.png', path)
        print(f'  {path}', flush=True)
        return path


def sheet(paths, out):
    images = [Image.open(p).convert('RGB') for p in paths]
    side = max(i.width for i in images)
    columns = min(4, len(images))
    rows = -(-len(images) // columns)
    page = Image.new('RGB', (columns * (side + 20), rows * (side + 40)), '#404040')
    draw = ImageDraw.Draw(page)
    for n, (path, picture) in enumerate(zip(paths, images)):
        x, y = 10 + n % columns * (side + 20), 30 + n // columns * (side + 40)
        page.paste(picture, (x, y))
        draw.text((x, y - 18), path.stem, fill='white')
    page.save(out)
    print(f'  {out}')


def main():
    parser = argparse.ArgumentParser(description=__doc__.split('\n')[0])
    parser.add_argument('--device', default='epix2pro47mm')
    parser.add_argument('--out', type=Path, default=ROOT / 'gen/frames')
    parser.add_argument('--tool', default='garmin-graphics-generator')
    parser.add_argument('--jobs', type=int, default=2, help='containers at once')
    parser.add_argument('names', nargs='*', metavar='NAME', help=f'of {", ".join(FRAMES)}; all without one')
    args = parser.parse_args()
    unknown = set(args.names) - set(FRAMES)
    if unknown:
        parser.error(f'no such frame: {", ".join(sorted(unknown))}')
    args.out.mkdir(parents=True, exist_ok=True)
    (ROOT / 'gen').mkdir(exist_ok=True)
    names = args.names or list(FRAMES)
    with ThreadPoolExecutor(args.jobs) as pool:
        paths = list(pool.map(lambda n: capture(n, args.device, args.out, args.tool), names))
    if None in paths:
        sys.exit('Some frames failed.')
    sheet(paths, args.out / f'{args.device}.png')


if __name__ == '__main__':
    main()
