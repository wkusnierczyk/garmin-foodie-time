# Graphics

Nothing here is drawn by hand.

## Launcher icon

A gold map pin with a star cut out of it: the gold of the face's best rating band, on black. Lite,
Premium and the development build share it. `tools/launcher_icon.py` draws it, and `make icons` writes
one for each size the products ask for, their mapping in `monkey.jungle`, and the table below;
`make check-icons` compares them all with the renderer, pixel by pixel.

Each supported product is mapped to the icon its device asks for:

| Product      |    Icon |
| :----------- | ------: |
| epix2pro47mm | 60 x 60 |
| fenix7x      | 40 x 40 |

Both need [`garmin-graphics-generator`](https://github.com/wkusnierczyk/garmin-graphics-generator)
0.8.1 or newer in `GRAPHICS_VENV`. `make icons` also needs the SDK manager's device definitions, and
`make check-icons` compares the mapping with them where they are present.

## The face

`make frames` draws the face in every state, through its own code
([Development](development.md#seeing-it)). The store's images come later.
