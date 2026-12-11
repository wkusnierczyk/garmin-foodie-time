# Changelog

A `v*` tag is a code release of the repository. Each edition's version is its own manifest's, and
every release carries both editions' bundles, so an edition that did not change keeps its version. A
version reaches its wearers when its bundle is uploaded to the Connect IQ store. Release headings
read `## X.Y.Z -- YYYY-MM-DD`, which the release workflow (#2) parses.

## Unreleased

- The project: two editions, Lite and Premium, from one source tree, for the epix Pro (Gen 2) 47 mm
  and the fēnix 7X.
- The list of venues: fetched from the phone every 5 minutes by the background service, checked, and
  kept on the watch, the last good one through any failure.
- The face: the date, the time, the best match with its rating, distance and direction, the age of the
  data, and an always-on face on AMOLED. Premium adds the marks on the rim for the next matches.
- The development build, `make build`'s default: the same face with a menu on the watch that switches
  the edition, shows made-up lists in every state and counts the fetches. Never in the store.
- The launcher icon: a gold map pin with a star.
- The phone app, for Android, in `phone/`: it follows the position, keeps the list by the user's settings,
  serves it to the watch and buzzes near a top place. Its venues are made up, or Google's with the
  user's own key. Its version is its own.
  `make phone-install` finds the phone on USB or on Wi-Fi debugging.
