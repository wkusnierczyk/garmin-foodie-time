# Foodie Time

A Garmin Connect IQ watch face that shows the ratings of venues near you: restaurants, cafés, bars
and bakeries.

- The best nearby match: what it is, its name, its rating, how far it is and in which direction.
- Marks around the rim point to the next matches (Premium).
- The age of the data, always: the watch shows what the phone found, as of when the phone found it.
- You choose the venue types, the minimum rating and reviews and the search radius in the companion
  phone app, which also alerts you when you pass an exceptionally rated place.

Status: in development; not in the Connect IQ store. The phone app is for Android and is built from
this repository ([Phone app](docs/phone.md)); whether a watch reaches it reliably is being tried
(#7). Without it the face says "No data yet".

## Build

```sh
make build      # FoodieTimeDev.prg, the development build, for the epix Pro (Gen 2) 47 mm
make sideload   # build for the watch connected by USB and copy it over
make phone-install  # build the Android app and install it on the phone, by USB or Wi-Fi debugging
make help       # every target and variable
```

What these need is in [Development](docs/development.md).

## More

- [Phone app](docs/phone.md): install it, its settings, Google's key, and what it does with your position.
- [Devices](docs/devices.md): the supported watches, and why these.
- [Fonts](docs/fonts.md): the typeface, its licence and its size on each screen.
- [Graphics](docs/graphics.md): the launcher icon.
- [Development](docs/development.md): build, sideload, test, the two editions and the layout.
- [Design](design/DESIGN.md): what is decided, what is proposed and what is open.
- [Browser demo](design/demo/index.html) of the face, a simulated city and the phone app's settings:
  open it locally in a browser. Every venue and rating in it is fictional.
- [Changelog](CHANGELOG.md).
