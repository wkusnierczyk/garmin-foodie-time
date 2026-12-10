#!/usr/bin/env python3
"""Check that the bitmap fonts agree with their configuration, the demo and docs/fonts.md.

    python3 tools/check-font-config.py                  (make check-fonts)
    python3 tools/check-font-config.py --write          (make fonts: record the hashes, copy the table)

The sources of truth are fonts/resolutions.json (the reference resolution and the targets),
fonts/fonts.xml (the size at the reference, in the .fnt filename, and the outline's width) and
fonts/charsets.json (the glyphs). garmin-font-scaler derives everything else. This script derives
what that must be and checks it, never the reverse. It also holds:

  - every size to the demo's, 64 on a 280 px screen (design/demo/index.html; design/DESIGN.md section 6.1);
  - the hollow digits to the filled ones' advances, so that the time keeps its cells;
  - the typeface and every bitmap to the SHA-256 hashes make fonts records in fonts.sha256;
  - the products in manifest.xml to the families with fonts, where the SDK's device definitions
    are present.

Adapted from Zipper Time's. Pure Python, no SDK, no font tools.
"""
import hashlib
import json
import os
import re
import sys

FONT_RE = re.compile(r'<font\s+id="(\w+)"\s+filename="([^"]+)"(?:\s+stroke="([\d.]+)")?')
DIGITS = '0123456789:'
CHARSETS = {'Time': DIGITS, 'TimeHollow': DIGITS}
DEMO_SIZE, DEMO_SCREEN = 64, 280
MIN_STROKE = 0.125      # garmin-font-scaler's
LICENCE = 'fonts/OFL-BarlowCondensed.txt'
# Where the SDK manager keeps the device definitions: macOS, then Linux (CI's container).
DEVICE_DIRS = ['~/Library/Application Support/Garmin/ConnectIQ/Devices', '~/.Garmin/ConnectIQ/Devices']
HASHES = 'fonts.sha256'
PAGE = 'docs/fonts.md'
START, END = '<!-- fonts.md: start -->', '<!-- fonts.md: end -->'
WRITE = '--write' in sys.argv[1:]

fail = []


def ok(cond, msg):
    print(f"  {'OK  ' if cond else 'FAIL'}  {msg}")
    if not cond:
        fail.append(msg)


def read(path):
    with open(path, encoding='utf-8') as f:
        return f.read()


def sha(path):
    with open(path, 'rb') as f:
        return hashlib.sha256(f.read()).hexdigest()


def advances(path):
    return {chr(int(i)): int(a) for i, a in re.findall(r'^char id=(\d+)\s.*?xadvance=(-?\d+)', read(path), re.M)}


res = json.loads(read('fonts/resolutions.json'))
ref_shape, (ref_w, ref_h) = res['reference']['shape'], res['reference']['resolution']
targets = [(t['resolution'][0], t['resolution'][1], t['shape']) for t in res['targets']]
fonts = {}
for fid, fn, stroke in FONT_RE.findall(read('fonts/fonts.xml')):
    m = re.match(r'(.+)-(\d+)\.fnt$', fn)
    if not m:
        sys.exit(f"fonts/fonts.xml {fid}: filename {fn!r} is not <name>-<size>.fnt")
    fonts[fid] = (m.group(1), int(m.group(2)), float(stroke) if stroke else None)


def name_at(fid, w, h):
    """The .fnt garmin-font-scaler writes for a font on a screen."""
    stem, size, stroke = fonts[fid]
    k = min(w / ref_w, h / ref_h)
    name = f'{stem}-{round(size * k)}'
    if stroke is not None:
        name += '-stroke' + f'{max(MIN_STROKE, round(stroke * k, 2)):g}'.replace('.', 'p')
    return name


print("\nCONFIGURATION")
ok(set(fonts) == set(CHARSETS), f"fonts/fonts.xml must declare exactly {sorted(CHARSETS)} (found {sorted(fonts)})")
ok((ref_w, ref_h, ref_shape) in targets, f"the reference {ref_w}x{ref_h} {ref_shape} must be one of the targets")
charsets = {c['fontId']: c['fontCharset'] for c in json.loads(read('fonts/charsets.json'))}
ok(charsets == CHARSETS, f"charsets.json must hold exactly {CHARSETS}")
stems = sorted({stem for stem, _, _ in fonts.values()})
for stem in stems:
    ok(os.path.exists(f'fonts/{stem}.ttf'), f"fonts/{stem}.ttf must be there")
ok(os.path.exists(LICENCE), f"the typeface's licence must be beside it, {LICENCE}")

print("\nBITMAPS")
dirs = sorted(d for d in os.listdir('.') if re.match(r'resources-(round|semiround|rectangle|semioctagon)-\d+x\d+$', d))
want = sorted(f"resources-{s}-{w}x{h}" for w, h, s in targets)
ok(dirs == want, f"the resources-<family> directories must be exactly {want}" + ('' if dirs == want else f": found {dirs}"))
bitmaps = []
for w, h, shape in targets:
    d = f"resources-{shape}-{w}x{h}/fonts"
    expected = {fid: name_at(fid, w, h) + '.fnt' for fid in fonts}
    declared = {fid: fn for fid, fn, _ in FONT_RE.findall(read(f'{d}/fonts.xml'))} if os.path.exists(f'{d}/fonts.xml') else {}
    ok(declared == expected, f"{d}/fonts.xml must declare {expected}" + ('' if declared == expected else f", not {declared}"))
    size = int(min(w, h) * DEMO_SIZE / DEMO_SCREEN + 0.5)
    ok(all(re.search(rf'-{size}(-stroke|\.fnt)', n) for n in expected.values()), f"{w}x{h}: both fonts must be the demo's size, {size}")
    files = sorted(n[:-4] + e for n in expected.values() for e in ('.fnt', '.png'))
    here = sorted(f for f in os.listdir(d) if f.endswith(('.fnt', '.png')))
    ok(here == files, f"{d} must hold exactly its fonts' files" + ('' if here == files else f", not {here}"))
    if here == files:
        got = {fid: advances(f'{d}/{n}') for fid, n in expected.items()}
        ok(all(sorted(got[fid]) == sorted(CHARSETS[fid]) for fid in got), f"{d}: each font must hold exactly its charset")
        ok(got['Time'] == got['TimeHollow'], f"{d}: the hollow digits must have the filled ones' advances")
    bitmaps += [f'{d}/{f}' for f in here]

print("\nPRODUCTS")
dev_dir = os.environ.get('CIQ_DEVICES') or next((p for p in map(os.path.expanduser, DEVICE_DIRS) if os.path.isdir(p)), None)
if dev_dir is None:
    print("  SKIP  every product must have a font family: no device definitions here")
else:
    families = set()
    for p in re.findall(r'<iq:product id="([^"]+)"', read('manifest.xml')):
        f = os.path.join(dev_dir, p, 'compiler.json')
        ok(os.path.exists(f), f"{p} must have a device definition")
        if os.path.exists(f):
            families.add(json.loads(read(f))['deviceFamily'])
    have = {f"{s}-{w}x{h}" for w, h, s in targets}
    ok(families == have, "the products' families must be exactly the targets"
       + ('' if families == have else f" (differ: {sorted(families ^ have)})"))

print("\nHASHES")
now = {p: sha(p) for p in sorted(bitmaps + [f'fonts/{s}.ttf' for s in stems])}
if WRITE:
    with open(HASHES, 'w', encoding='utf-8') as f:
        f.writelines(f"{h}  {p}\n" for p, h in now.items())
recorded = dict(reversed(line.split('  ', 1)) for line in read(HASHES).splitlines()) if os.path.exists(HASHES) else {}
changed = sorted(p for p in set(now) | set(recorded) if now.get(p) != recorded.get(p))
ok(not changed, f"the typeface and the bitmap files must match {HASHES}" + (f" (differ: {changed[:4]})" if changed else ''))

print("\nTABLE")
table = [line for line in read('fonts.md').split('# Font sizes by resolution', 1)[1].splitlines() if line.startswith('|')]
page = read(PAGE)
if WRITE and START in page and END in page:
    page = page.split(START, 1)[0] + START + '\n' + '\n'.join(table) + '\n' + END + page.split(END, 1)[1]
    with open(PAGE, 'w', encoding='utf-8') as f:
        f.write(page)
block = page.split(START, 1)[1].split(END, 1)[0].strip().splitlines() if START in page and END in page else []
ok(block == table, f"{PAGE}'s size table must be fonts.md's (make fonts copies it)")

print(f"\n{'ALL CONSISTENT' if not fail else f'{len(fail)} PROBLEM(S)'}\n")
sys.exit(1 if fail else 0)
