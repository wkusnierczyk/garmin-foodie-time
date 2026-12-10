#!/usr/bin/env python3
"""Burn-in simulation of the always-on face (design/DESIGN.md section 6.5), on the epix Pro's 416 px.

    make frames FRAMES=always-on && python3 tools/aod-burnin-sim.py        (make check-burn-in)

The burn-in protector turns the screen off when more than a tenth of it is lit, or when a pixel stays
lit for 3 minutes. This draws the always-on face of every minute of a day, on a 24-hour and on a
12-hour watch, and reports the most pixels lit at once and the longest any pixel stays lit.

The time comes from the face's own hollow bitmaps, placed as Face.drawTime places them, under the
checkerboard that swaps its pixels every minute (Scene.checkerOrigin); the rating and the distance are cut out of a frame the simulator
drew (make frames) and held all day, the worst case: the same pixels, shown through both
halves of the checkerboard. The frame also proves the placing: the time drawn here for its minute must
be the frame's, or nothing is reported. --still leaves the checkerboard out, and must fail. The watch remains the test of
record.

Needs numpy and Pillow. Connect IQ draws a bitmap font in four levels: a pixel is dark up to
COVERED of a glyph's 255, and the ascent it reports is one less than the .fnt's base. Both were fitted
to the frame, and the check against it is what holds them.
"""
import re
import sys
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
SIDE, DEMO = 416, 280.0
LIT = 24            # of 255, in the frame
COVERED = 43        # of 255, in a glyph
MOST_LIT, MOST_MINUTES = 0.10, 2
FONT = ROOT / 'resources-round-416x416/fonts'
FRAME = ROOT / 'gen/frames/epix2pro47mm-always-on.png'


def px(length):
    return int(np.floor(length * SIDE / DEMO + 0.5))


def constant(path, name):
    return int(re.search(rf'const {name} = (\d+)', (ROOT / path).read_text()).group(1))


def glyphs():
    stem = re.search(r'id="TimeHollow" filename="([^"]+)\.fnt"', (FONT / 'fonts.xml').read_text()).group(1)
    text = (FONT / f'{stem}.fnt').read_text()
    page = np.asarray(Image.open(FONT / f'{stem}.png').convert('RGBA')).astype(float)
    alpha = page[..., 3] if page[..., 3].min() < 255 else page[..., 0]
    found = {}
    for line in re.findall(r'^char id=.*$', text, re.M):
        v = {k: int(n) for k, n in re.findall(r'(\w+)=(-?\d+)', line)}
        found[chr(v['id'])] = (alpha[v['y']:v['y'] + v['height'], v['x']:v['x'] + v['width']], v['xadvance'])
    return found, int(re.search(r'base=(\d+)', text).group(1)) - 1


GLYPHS, ASCENT = glyphs()
CELL = max(GLYPHS[d][1] for d in '0123456789')
COLON = GLYPHS[':'][1]
Y, X = np.indices((SIDE, SIDE))


def board(minute):
    """The pixels the checkerboard leaves lit."""
    return (X + Y + minute) % 2 == 0


def draw_time(hour, minute, twelve):
    """Face.drawTime."""
    text = f'{(hour % 12) or 12}:{minute:02}' if twelve else f'{hour:02}:{minute:02}'
    screen = np.zeros((SIDE, SIDE), bool)
    x = (SIDE - (len(text) - 1) * CELL - COLON) // 2
    top = px(127) - ASCENT
    for c in text:
        cell = COLON if c == ':' else CELL
        bitmap, advance = GLYPHS[c]
        left = x + cell // 2 - advance // 2
        h, w = bitmap.shape
        screen[top:top + h, left:left + w] |= bitmap > COVERED
        x += cell
    return screen


def main():
    if not FRAME.exists():
        sys.exit(f'No {FRAME.relative_to(ROOT)}: make frames FRAMES=always-on draws it.')
    frame = np.asarray(Image.open(FRAME).convert('RGB')).max(axis=2).astype(float)
    moment = constant('capture/Frame.mc', 'MOMENT')
    # The time's rows and columns: the simulator's own faint ring at the screen's edge is not the
    # face's.
    split = px(150)
    time = np.s_[px(75):split, px(60):px(220)]
    drawn = draw_time(moment // 3600 % 24, moment // 60 % 60, False)[time] & board(moment // 60)[time]
    got = frame[time] > LIT
    off = int((drawn != got).sum())
    print(f'The time of the frame\'s minute: {int(got.sum())} pixels lit in it, {off} different here.')
    if off > 0.01 * got.sum():
        sys.exit('The placing here is not the face\'s: nothing below would mean anything.')
    # What the simulation takes for granted, held by the frame: the face's own checkerboard covers
    # everything it draws, so that no pixel of the other half is lit, and nothing is lit above or below it.
    glass = np.hypot(X - (SIDE - 1) / 2, Y - (SIDE - 1) / 2) < 0.47 * SIDE
    lit = (frame > LIT) & glass
    uncovered = int((lit & ~board(moment // 60)).sum())
    beyond = int(lit[:px(60)].sum() + lit[px(215):].sum())
    print(f'In the frame, {uncovered} pixels are lit that the checkerboard should black, and {beyond} outside its band.')
    if uncovered or beyond:
        sys.exit('FAIL the face draws something in always-on that its checkerboard does not cover.')

    # The frame shows half of the line's pixels; the other half is taken to be lit wherever a
    # neighbour is, which is more than the face lights.
    line = np.zeros((SIDE, SIDE), bool)
    line[split:px(215), px(50):px(230)] = frame[split:px(215), px(50):px(230)] > LIT
    line |= np.roll(line, 1, axis=1) | np.roll(line, -1, axis=1)

    inside = np.hypot(X - (SIDE - 1) / 2, Y - (SIDE - 1) / 2) <= SIDE / 2
    failed = False
    still = '--still' in sys.argv
    for twelve in (False, True):
        run = np.zeros((SIDE, SIDE), int)
        longest, most = np.zeros((SIDE, SIDE), int), 0.0
        # A day and an hour, so that midnight is inside.
        for minute in range(1500):
            lit = draw_time(minute // 60 % 24, minute % 60, twelve) | line
            if not still:
                lit &= board(minute)
            most = max(most, (lit & inside).sum() / inside.sum())
            run = np.where(lit, run + 1, 0)
            longest = np.maximum(longest, run)
        good = most <= MOST_LIT and longest.max() <= MOST_MINUTES
        failed |= not good
        print(f"{'OK  ' if good else 'FAIL'} {'12' if twelve else '24'}-hour watch: at most {most:.1%} lit; "
              f'the longest any pixel stays lit is {longest.max()} minutes ({int((longest > MOST_MINUTES).sum())} pixels over {MOST_MINUTES})')
    sys.exit(1 if failed else 0)


if __name__ == '__main__':
    main()
