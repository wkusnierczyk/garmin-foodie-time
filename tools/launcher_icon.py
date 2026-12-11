#!/usr/bin/env python3
"""Foodie Time's launcher icon: a gold map pin with a star cut out of it, on black.

The renderer garmin-graphics-generator's icons command draws with (make icons): it calls render with
the edge each product asks for. The gold is the face's best rating band, the star its rating's. Drawn
at SUPERSAMPLE times the size and averaged down by whole blocks, so the same Pillow always gives the
same pixels, which make check-icons compares.
"""
import math

from PIL import Image, ImageDraw

GOLD = (0xF5, 0xC5, 0x42)
BLACK = (0, 0, 0)
SUPERSAMPLE = 16
# In a box of 100: the pin's head, its tip, and the star in the head.
CENTRE, HEAD_Y, HEAD_R, TIP_Y = 50, 39, 32, 96
STAR_R, STAR_INNER = 22, 0.42


def render(size):
    """The icon, size x size pixels."""
    unit = size * SUPERSAMPLE / 100
    image = Image.new('RGB', (size * SUPERSAMPLE,) * 2, BLACK)
    draw = ImageDraw.Draw(image)

    def scaled(points):
        return [(x * unit, y * unit) for x, y in points]

    draw.ellipse(scaled([(CENTRE - HEAD_R, HEAD_Y - HEAD_R), (CENTRE + HEAD_R, HEAD_Y + HEAD_R)]), fill=GOLD)
    # The two lines from the tip that touch the head.
    reach = TIP_Y - HEAD_Y
    lean = math.acos(HEAD_R / reach)
    touch = (HEAD_R * math.sin(lean), HEAD_R * math.cos(lean))
    draw.polygon(scaled([(CENTRE, TIP_Y), (CENTRE - touch[0], HEAD_Y + touch[1]), (CENTRE + touch[0], HEAD_Y + touch[1])]), fill=GOLD)
    star = []
    for i in range(10):
        r = STAR_R * (1 if i % 2 == 0 else STAR_INNER)
        star.append((CENTRE + r * math.sin(math.pi * i / 5), HEAD_Y + 1 - r * math.cos(math.pi * i / 5)))
    draw.polygon(scaled(star), fill=BLACK)
    return image.reduce(SUPERSAMPLE)


def check(root='.'):
    """Every committed icon is what render draws now."""
    import glob
    import os
    import re
    paths = glob.glob(os.path.join(root, 'resources-icon-*/drawables/*.png')) + [os.path.join(root, 'resources/drawables/launcher_icon.png')]
    bad = []
    for path in paths:
        have = Image.open(path).convert('RGB')
        named = re.search(r'resources-icon-(\d+)', path)
        if (named and have.width != int(named.group(1))) or have.tobytes() != render(have.width).tobytes():
            bad.append(path)
    return paths, bad


if __name__ == '__main__':
    import sys
    found, differ = check()
    print(f'{len(found)} icons compared with the renderer' + (f'; not its drawing: {", ".join(differ)}' if differ else '.'))
    sys.exit(1 if differ or len(found) < 2 else 0)
