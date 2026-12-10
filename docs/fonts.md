# Fonts

The time's typeface is **Barlow Condensed SemiBold**, the browser demo's typeface, converted to bitmap
fonts, one size per screen: filled when the watch is awake, hollow in always-on. Its digits have
different widths (a 1 is two thirds of a 4), so the face draws each one centred in a cell of the
widest digit's width, and the time does not shift as it ticks.

Everything else, venue names above all, is drawn in the watch's own typeface (Roboto Condensed, as a
scalable font), because a name can hold any letter and a bitmap font only those it was made with.

## Source and licence

`fonts/BarlowCondensed-SemiBold.ttf` is
[Google Fonts'](https://github.com/google/fonts/tree/main/ofl/barlowcondensed), at the commit the
`Makefile` pins, unchanged. `make font-sources` downloads it again and holds it to its SHA-256. It is
licensed under the SIL Open Font License 1.1, whose text is beside it, `fonts/OFL-BarlowCondensed.txt`.

## Sizes

The demo's 64 on a 280 px screen. The reference resolution is 416 x 416, the epix Pro (Gen 2)
47 mm's, in `fonts/resolutions.json`; the other size is derived from it.

<!-- fonts.md: start -->
| Resolution | Shape |   Element   |               Font               | Size | Stroke |
| ---------: | :---- | :---------- | :------------------------------- | ---: | -----: |
|  280 x 280 | round | Time        | BarlowCondensed semibold         |   64 |        |
|  280 x 280 | round | Time hollow | BarlowCondensed semibold, hollow |   64 |   2.69 |
|  416 x 416 | round | Time        | BarlowCondensed semibold         |   95 |        |
|  416 x 416 | round | Time hollow | BarlowCondensed semibold, hollow |   95 |      4 |
<!-- fonts.md: end -->

## Regenerating

```sh
make fonts         # the bitmaps, fonts.md, the hashes and the table above
make check-fonts   # that they all agree; no SDK and no font tools needed
```

`make fonts` needs two tools on `PATH`: [`ttf2bmp`](https://github.com/wkusnierczyk/ttf2bmp), whose
releases carry a binary, and [`garmin-font-scaler`](https://github.com/wkusnierczyk/garmin-font-scaler),
installed with `pip` from its tag. It then rewrites the bitmaps with Pillow, from
`garmin-graphics-generator`'s virtual environment (`GRAPHICS_VENV`): `ttf2bmp` keeps the glyphs' smooth
edges in the images' alpha channel, where the Connect IQ compiler does not look, and the digits came
out jagged (`tools/smooth-fonts.py`, wkusnierczyk/ttf2bmp#24).
