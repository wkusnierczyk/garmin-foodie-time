#!/usr/bin/env python3
"""Let monkeyc see the fonts' smooth edges: write each bitmap's coverage into its colours too.

ttf2bmp puts a glyph's coverage in the PNG's alpha and leaves the colours black or white. monkeyc
reads the colours, so every pixel a glyph touches at all came out fully lit: jagged digits, a little
too bold (measured on SDK 9.3.0: 2 levels in the drawn time, 4 with this). make fonts runs this after
the scaler, until ttf2bmp does it itself (wkusnierczyk/ttf2bmp#24).

    tools/smooth-fonts.py resources-round-*/fonts/*.png

Needs Pillow.
"""
import sys

from PIL import Image

for path in sys.argv[1:]:
    coverage = Image.open(path).convert('RGBA').getchannel('A')
    Image.merge('RGBA', [coverage] * 4).save(path, optimize=True)
