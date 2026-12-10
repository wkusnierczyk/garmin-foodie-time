# Development

macOS and Linux. The Connect IQ SDK comes from Garmin's SDK manager; the `Makefile` reads the one
selected there, or takes `SDK_BIN=/path/to/sdk/bin`. Clone with [Git LFS](https://git-lfs.com)
installed: the images and the typeface are LFS objects, and without it the build stops with *Could
not process image for bitmap 'LauncherIcon'*.

```sh
make help                        # every target and variable
make build                       # FoodieTime.prg, Lite, for the epix Pro (Gen 2) 47 mm
make build EDITION=premium DEVICE=fenix7x
make run                         # build and load into the simulator
make test                        # the unit tests, in the simulator; one EDITION at a time
make sideload                    # build for the watch connected by USB and copy it over
make export EDITION=premium      # the store bundle, export/FoodieTimePremium-<version>.iq
make check                       # every consistency check that needs no SDK
make frames                      # every state of the face as an image, in gen/frames (needs Docker)
make check-burn-in               # a simulated day of always-on (needs Docker)
```

Every build is signed. `DEV_KEY` defaults to `../garmin-keys/developer_key`, beside the checkout; the
SDK's documentation says how to make one. The key never enters the repository.

## A list without a phone

The face asks for its list at `http://127.0.0.1:17590/list`, which is the phone for a watch and this
computer for the simulator. `tools/serve-list.py` answers there with the browser demo's fictional
venues:

```sh
tools/serve-list.py &            # --state empty, one, malformed or error; --age 20 for an old one
make run                         # then Simulation > Background Scheduled Event in the simulator
```

Turn off *Settings > Use Device HTTPS Requirements* in the simulator first. With it on, the request
reaches the server and the face still gets -1001, *a secure connection is required*.

## Editions

One source tree builds two apps, each with its own manifest, application id and name.

| | Lite | Premium |
|:--|:--|:--|
| Jungles | `monkey.jungle;lite.jungle` | `monkey.jungle;premium.jungle` |
| Manifest | `manifest.xml` | `manifest-premium.xml` |
| Adds | | `premium/source`, `premium/resources-base` |

`monkey.jungle` holds what they share and names no manifest, so it does not build alone. Code asks
`Edition.isPremium()`. `make check-manifests` holds the manifests to their pinned ids and to each
other, and `make check-lite` proves that Lite's release build does not depend on any Premium-only
file.

## Layout

| Path | What it is |
|:--|:--|
| `design/` | the design, the browser demo, and the notes the spikes leave |
| `source/` | the face; the arithmetic in `source/utils/`, its tests in `source/tests/` |
| `premium/` | what only Premium has |
| `capture/`, `sample/` | a fixed moment and made-up lists, for `make frames` alone |
| `fonts/` | the typeface and the font tools' configuration |
| `resources/`, `resources-round-*/` | strings, properties, drawables, and the fonts for each screen |
| `tools/` | the checks and generators `make` runs |

## Seeing it

`make frames` builds the face once per state, with the clock and the list fixed by
`capture/Frame.mc` (`graphics.jungle`), runs each in the simulator inside CI's container, and puts them
side by side in `gen/frames/<device>.png`: `make frames DEVICE=fenix7x FRAMES="full stale"` for some of
them on the other screen. It needs Docker, the tester image (private, `docker login ghcr.io`) and
[`garmin-graphics-generator`](https://github.com/wkusnierczyk/garmin-graphics-generator) in
`GRAPHICS_VENV`. `make check-burn-in` draws a day of the always-on face from its own fonts, checks the
drawing against such a frame, and holds it to the burn-in protector's limits: a tenth of the screen, and
3 minutes a pixel.
