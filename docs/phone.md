# Phone app

The Android app in `phone/` finds the venues, ranks them by your settings, hands the watch a list and
buzzes near a top place. Android 12 or newer.

## Install

In the phone's developer options, switch on *USB debugging* and connect the phone by cable, or switch
on *Wireless debugging* with the phone on the computer's network. Then:

```sh
make phone-install      # needs a JDK, 17 or newer, and the Android SDK in ANDROID_HOME
```

It installs on the one phone adb has, on USB or on Wi-Fi; an emulator does not count. When there is
none, it restarts adb once, since a phone paired for Wi-Fi debugging often reconnects only after that
(the restart also drops anything else adb was connected to), then waits `PHONE_WAIT` seconds, 60 by
default. A phone never paired for Wi-Fi needs it once: *Wireless debugging > Pair device with pairing
code*, then `adb pair <address>:<port> <code>` with what the phone shows. With several phones, name one:
`make phone-install PHONE=<serial>`, a serial from `adb devices` or the `<address>:<port>` the phone
shows under *Wireless debugging*.

Then, on the phone:

1. Open *Foodie Time* and switch on *Follow me*. Allow the precise location *while using the app*, and
   the notifications.
2. In Garmin Connect, see that notifications from *Foodie Time* go to the watch.

The watch asks for the list every 5 minutes. The app's first card says when it last did, how often, and the
longest gap between two requests since you switched it on. "The watch has not asked for the list yet" after 10 minutes, with
the face on the watch and Garmin Connect running, means the watch does not reach the app.

It follows you until you switch it off, with the screen off and the app closed. After the phone or the
app is restarted, a notification says that the list has stopped, and a tap on it starts it again:
Android lets only an open app begin to read the position. Some phones end apps to save battery; if the
list keeps stopping, take Foodie Time out of the phone's battery optimisation.

## Where the venues come from

**Made-up places**, the default, are the browser demo's fictional ones, laid out around you. They cost
nothing, send nothing anywhere, and are enough to see whether the watch gets its list. *Ramen Kaze*, 100 m
to the south-west of where you started, buzzes when you come within 75 m.

The position is read once a minute, so an alert distance of 25 or 50 m can miss a place you walk straight past.

**Google** gives real ones, with your own key:

1. In the [Google Cloud console](https://console.cloud.google.com/), make a project with billing and enable
   *Places API (New)*.
2. Make an API key. Restrict it to *Places API (New)*, and to this Android app: the package is
   `io.github.wkusnierczyk.foodietime`, and the certificate is that of the computer that built it,
   `keytool -list -v -keystore ~/.android/debug.keystore -storepass android | grep SHA1`.
3. Type or paste the key into the app.

Google bills each question. The app asks one when you have walked 150 m, never in a vehicle, and at most 100
a day and 900 a month; 1,000 a month were free on 2026-12-10. Check
[Google's prices](https://developers.google.com/maps/billing-and-pricing/pricing), and set a quota in the
console as well: the app counts only its own questions, and one that got no answer counts too.

## What it does with your position

- It is kept in memory only, and no history is kept.
- With made-up places it never leaves the phone. With Google, each question carries it to Google.
- The watch gets names, ratings, distances and directions, through Garmin Connect. Any app on the phone
  can read that list at `http://127.0.0.1:17590/list`. Nothing outside the phone can, and no web page.
- The key is in the app's private storage, in no backup and no log, and goes to Google alone.

## Development

```sh
make phone              # the app, phone/app/build/outputs/apk/debug/app-debug.apk
make phone-test         # every test, and Android's lint; pictures of the screen in phone/app/build/screens
cd phone && ./gradlew :core:serve      # the app's server and made-up list on this computer, for the simulator
```

`phone/core` is plain Kotlin and decides everything: distances (`Geo.kt`), the order (`Ranking.kt`), the
payload (`Payload.kt`), when to buzz (`Alerts.kt`), when to ask and how often (`Queries.kt`), Google's answers
(`GooglePlaces.kt`), the server (`ListServer.kt`), and what follows from what (`Tracker.kt`). `phone/app` gives
it a position, a clock, a network and a screen. Every venue in the tests is fictional.
