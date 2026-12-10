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

If the simulator refuses plain HTTP, turn off *Settings > Use Device HTTPS Requirements*.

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
| `fonts/` | the typeface and the font tools' configuration |
| `resources/`, `resources-round-*/` | strings, properties, drawables, and the fonts for each screen |
| `tools/` | the checks and generators `make` runs |
