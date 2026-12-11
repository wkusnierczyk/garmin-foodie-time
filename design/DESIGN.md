# Foodie Time. Design

Status: in development; the face and the Android phone app are built, and the transport between them is to be tried on the watch  
Version: 0.1  
Date: 2026-12-10  
Owner: Wacek  
Platform: Garmin Connect IQ watch face (Monkey C) with a companion phone app  
Repository: https://github.com/wkusnierczyk/garmin-foodie-time

"Foodie Time" is the working title. This document records what has been decided, what is proposed, and what is open. Proposed values are marked as such; everything else is a decision.

## Contents

1. [Overview](#1-overview)
2. [Target devices](#2-target-devices)
3. [Architecture](#3-architecture)
4. [Phone to watch transport](#4-phone-to-watch-transport)
5. [Payload](#5-payload)
6. [Layout](#6-layout)
7. [Ranking](#7-ranking)
8. [Alerts](#8-alerts)
9. [User settings](#9-user-settings)
10. [Ratings source](#10-ratings-source)
11. [Privacy](#11-privacy)
12. [Editions](#12-editions)
13. [Demo](#13-demo)
14. [Open questions](#14-open-questions)
15. [Decisions and rationale](#15-decisions-and-rationale)

## 1. Overview

A watch face that shows the ratings of venues near you, such as restaurants, cafés and bars.

- The user chooses which kinds of venues count, and how good a place must be to show up.
- The face shows the best nearby match: what it is, its name, its rating, how far it is and in which direction.
- Marks around the bezel show the direction of the next matches.
- When the user passes close to an exceptionally rated place, the watch buzzes with a notification.

The watch gets the data from the phone. The phone knows where the user is, queries a ratings provider, filters and ranks the results, and hands the watch a short list.

## 2. Target devices

First version (proposed, following the owner's display policy: AMOLED first, MIP where it works):

| Device | Product id | Display | Role |
|:--|:--|:--|:--|
| epix Pro (Gen 2) 47 mm | `epix2pro47mm` | AMOLED, round, 416 px | primary, reference resolution |
| fēnix 7X Solar | `fenix7x` | MIP, round, 280 px | secondary, if the layout holds on MIP |

All sizes are fractions of the shorter screen side (`reference/devices.md` in the playbook). The list widens after the first version.

## 3. Architecture

### 3.1 Why the phone does the work

These platform limits decide the architecture. Items marked *(to verify)* are to be confirmed on the target devices with SDK 9.3.0 before the build.

- **A watch face cannot turn on GPS** *(to verify)*. It can read only the last known position (`Activity.getActivityInfo().currentLocation`, `Position.getInfo()`), which changes only when something else uses GPS, such as a recorded activity. During an ordinary walk through town it can be hours old.
- **The face's background service runs at most every 5 minutes** (temporal events). "When you're close" therefore means "within up to 5 minutes", plus transport delay.
- **A background service cannot get the user's attention reliably.** A recent report (SDK 9.3.0, Instinct 3) has `Notifications.showNotification()` showing nothing from a background service, and `requestApplicationWake()` prompting without vibration. A watch face has no foreground to fall back to.
- **Background memory is small**, and `Application.Storage` values above a few hundred bytes can end the app with an uncatchable Out Of Memory error (`reference/storage.md` in the playbook, *(proved)* on epix Pro (Gen 2)).

### 3.2 Components

| Component | Does |
|:--|:--|
| Phone app | Tracks location in the background (low-power region monitoring, proposed). Queries the ratings provider when the user has moved far enough. Filters and ranks by the user's settings. Keeps the current short list for the watch. Posts the alerts (§8). Holds all user settings (§9). |
| Ratings provider | Venues with category, position, rating and review count (§10). |
| Watch face, background service | Fetches the short list every 5 minutes (§4), validates it, stores it in small values. |
| Watch face, view | Draws the time, the best match and the bezel marks from the stored list, with the list's age. |

The watch face does no location work and no ranking. It draws what the phone computed and shows how old it is.

### 3.3 Data flow

```
phone location ──► phone app ──► ratings provider
                      │  filter, rank, top 8
                      ├──► short list ──(every ≥ 5 min)──► face background service ──► storage ──► face view
                      └──► phone notification ──(Garmin Connect forwards)──► watch buzz
```

Distances and bearings are computed on the phone, from the phone's position at query time. The face shows them as of that time, with the age of the data (§6.4).

## 4. Phone to watch transport

Three candidates, to be settled by a spike on the owner's watch and phone before anything else is built:

| Option | How | For | Against |
|:--|:--|:--|:--|
| A. Push | Phone app sends with the Connect IQ Mobile SDK; the face's background service receives it in `onPhoneAppMessage` | No polling, no server | Reported unreliable in the background on real devices: the message arrives as `null` (fēnix 8, Android 16), and doubts whether the event wakes the service at all (FR265, CIQ 5.2) |
| B. Pull from the phone *(the watch's side is built, `source/ListService.mc`)* | The face's background service calls `makeWebRequest` to a small HTTP server inside the phone app on `127.0.0.1` | Uses the path faces already use for weather and similar data; no server | Believed to work on Android, not yet confirmed *(to verify)*; unlikely on iOS, where the phone app cannot keep a server running in the background |
| C. Pull from a backend | The phone app uploads the short list to a backend; the face fetches it with `makeWebRequest` and a device token | Works on both phone platforms | A server to run and pay for; location-derived data leaves the phone (§11) |

Proposed order of preference: B on Android, C where B fails; A only if the spike shows it reliable. The owner's phone is Android (2026-12-11), so B is tried first. Its phone side is built too, in `phone/`: the face in the simulator has fetched and drawn the app's list from Android 16 in an emulator. Garmin Connect, which makes the request on a real phone, was not part of that.

B and C are one implementation on the watch, with another address (and, for C, a token), so building B's side first does not prejudge the spike.

A no-companion-app mode, using a location the watch already has, is in §14 as an open question.

## 5. Payload

Built as follows (`source/utils/Venues.mc`, `source/VenueStore.mc`); the phone app writes to this contract.

- At most 8 venues, ranked, best first.
- Per venue, as a compact array: category code, name (at most 18 characters, truncated on the phone), rating × 10 as an integer, review count, distance in metres, bearing in degrees from north.
- Per list: the time of the phone's position fix (epoch seconds), the settings revision it was computed with, the search radius (the "No matches" line shows it, §6.2) and how many venues matched in all ("+N more").
- Stored on the watch as one value per venue plus one header value, each well under 372 bytes, the size proved safe in `reference/storage.md`. Writes are skipped when free memory is below the playbook's margin. The header is written last, and the venues to the set of keys the stored list does not use, so the face never reads half a list.
- An empty list is valid and means "no matches"; a missing or unparseable list keeps the previous one and marks it stale.

As JSON, an object with these members, every number a whole one:

| Member | Holds | Refused when |
|:--|:--|:--|
| `v` | the format, 1 | not 1 |
| `t` | the position fix, epoch seconds | not above 0, or more than 5 minutes ahead of the watch's clock |
| `s` | the settings revision | missing |
| `r` | the search radius, metres | not above 0 |
| `n` | how many venues matched, those not sent included; may be left out, but not null | below the rows sent |
| `l` | the venues, each `[category, name, rating × 10, reviews, distance, bearing]` | any one venue has an empty name, a rating outside 0 to 50, reviews or a distance below 0, or a member missing |

```json
{"v":1,"t":1796940000,"s":3,"r":400,"n":2,"l":[[1,"Ramen Kaze",47,902,99,210],[4,"Sauerteig & Co",48,520,157,153]]}
```

Category codes: 1 restaurant, 2 café, 3 bar, 4 bakery. A code the face does not know is drawn with a general mark, so that a newer phone app can know more kinds.

Two things the phone app must do:

- **Renew `t` while the user stays put**, whenever it confirms the position. The age on the face (§6.4) is `t`'s, and an hour at one table must not end in "No recent data".
- **Change `t` or `s` whenever the list changes.** The watch takes a list with both unchanged for the one it has, and writes nothing. The phone app starts `s` at the time its run began, so that no two runs share one.

And one it must not: **send an empty list when it does not know.** Away from where the provider was last asked, with no network or the budget spent, the phone app answers 503, and the watch keeps its last list and dims it.

## 6. Layout

Built as below (`source/Face.mc`, with the arithmetic in `source/utils/`), for the owner to confirm. Positions are fractions of the screen height from the top, taken from the demo (§13) drawn at 280 px. `make frames` draws every state.

### 6.1 Time and date

- Date, small, at 24 %: weekday, day, month.
- Time, large, centred, baseline at 45 %. Digits monospaced, so the time does not shift as it ticks (owner's standing preference): the typeface's digits differ in width, so each is centred in a cell of the widest one's. Typeface and size: the demo's, Barlow Condensed SemiBold at 64 on a 280 px screen (proposed, §14).

### 6.2 Venue card

Under a thin divider at 51 %:

- 61 %: category icon and venue name.
- 71 %: rating with a star, distance (to 10 m below a kilometre, then to 0.1 km), and an arrow pointing to the venue relative to north.
- 79 %: review count, and "+N more" when the list has more matches.
- With no matches: "No matches" and the search radius.
- Before the first list: "No data yet", "waiting for the phone".

The category icons are drawn shapes: fork and knife, cup, cocktail glass, loaf, and a map pin for a kind the face does not know.

The rating is coloured by band (proposed): 4.6 and above gold, 4.3 to 4.5 green, 4.0 to 4.2 blue, below 4.0 grey.

### 6.3 Bezel marks

- One mark per venue in the list (up to 8), on the rim at the venue's bearing from north, pointing outward.
- The best match larger and fully opaque; the others smaller, coloured by rating band.
- A small "N" at 12 o'clock, inside the marks' ring, so that a venue to the north does not hide it, because every direction on the face is relative to north, not to where the user is facing: the face does not reliably get compass heading.

### 6.4 Data age

At 86 %, small: "synced N min ago", from the position fix time in the payload. Proposed: from 15 minutes on, the card is dimmed; from 60 minutes on, the face shows "No recent data" instead of the card, and no marks. A failed fetch dims the card at once, whatever its age, until one succeeds (§5). On a MIP screen's 64 colours a dimmed card is light grey, and loses its bands.

### 6.5 Always-on

On AMOLED, always-on must stay under 10 % lit pixels and move against burn-in. Built, for the owner to confirm: the time in hollow digits, and the best match's star, rating and distance, where they stand awake, under a checkerboard whose pixels swap every minute. The periodic shift first proposed does not do: in a search of shifts of up to 12 px, three consecutive minutes always had pixels in common, where one minute's strokes cross another's. The checkerboard is Heartrate Time's, where the owner also chose a time that stands still. A simulated day (`make check-burn-in`, which also holds a frame of the face to it) lights at most 2.5 % of the screen, and no pixel for more than a minute. On MIP the low-power face is the full face, redrawn once a minute.

### 6.6 Input

None in the first version: watch faces take no button input. A fuller list belongs in a glance or widget later (§14).

## 7. Ranking

Done on the phone. Three modes, chosen by the user:

| Mode | Order |
|:--|:--|
| Balanced (default) | score = bayes − 0.6 × distance / radius, highest first |
| Best rated | rating, then distance |
| Nearest | distance |

`bayes = (rating × reviews + 4.0 × 100) / (reviews + 100)`: a Bayesian average that pulls ratings with few reviews toward 4.0, so a ★4.9 from 38 reviews does not outrank a ★4.7 from 900. The prior (4.0) and weight (100) are proposed and to be tuned on real data.

Filters before ranking: chosen categories, rating ≥ minimum, reviews ≥ minimum, distance ≤ radius.

Built in `phone/core`, where `Ranking.kt` is this section. A venue of several kinds counts as the first of them the user chose, its main kind before the others.

## 8. Alerts

The alert is a normal notification posted by the phone app. Garmin Connect forwards it to the watch like any other phone notification, so it arrives as soon as the phone sees the user near the venue, however old the face's data is.

Proposed defaults: on; venues in the chosen categories rated ★4.7 or higher; within 75 m. A venue alerts once, and again only after the user has been more than 2.5 × the alert distance away from it.

Built so (`Alerts.kt`), with two additions to confirm: a venue needs the minimum number of reviews too, or every place with two five-star reviews would buzz; and a position vaguer than 100 m alerts nothing. Several venues at once are one buzz, about the nearest. What was alerted is in memory only, so an app restarted beside a top place buzzes for it once more.

## 9. User settings

All in the phone app, which has room for a real settings screen. The watch gets only the result.

| Setting | Values | Default |
|:--|:--|:--|
| Venue types | restaurants, cafés, bars, bakeries (proposed; more later) | all |
| Minimum rating | ★3.0 to ★4.9 in steps of 0.1 | ★4.3 |
| Minimum reviews | any, 20, 50, 100, 300 | 50 |
| Search radius | 100 m to 1 km in steps of 50 m | 400 m |
| Rank by | balanced, best rated, nearest | balanced |
| Alerts | on, off | on |
| Alert rating | ★4.0 to ★4.9 | ★4.7 |
| Alert distance | 25 m to 200 m in steps of 25 m | 75 m |

Face-side settings in Connect IQ, if any (accent colour, 12/24 h), are open.

## 10. Ratings source

| Source | Coverage around Zürich | Notes |
|:--|:--|:--|
| Google Places | dense | per-request billing; the terms restrict how long results may be stored and require attribution |
| Tripadvisor Content API | thinner | own terms and attribution |
| Yelp Fusion | sparse in Switzerland | |
| OpenStreetMap | good for venues | no ratings at all |

Proposed: Google Places for the owner's prototype; revisit before any store release, when per-user query cost and the terms decide.

Cost control (proposed): the phone app queries only after the user has moved more than about 150 m from the last query point, and the watch's 5-minute polls read the phone's current list, never the provider.

Built (`Queries.kt`, `GooglePlaces.kt`), beyond that: each query asks 200 m further than the radius, or than the alert distance if that is larger, so that nothing is missed on the way to the next; a position has moved only as far as its own error leaves no doubt about; none is sent faster than 7 m/s, in a vehicle, whether the phone says the speed or two positions do; a failure doubles the wait, up to half an hour; an answer is good for 12 hours; and at most 100 are sent in a day and 900 in a calendar month, under the 1,000 that were free on 2026-12-10 (#10). The count is kept through restarts.

One query brings at most 20 venues, the most popular, and there is no second page. In a dense street more may match than the list and "+N more" say. One query for each kind of venue would bring up to 20 of each, at as many times the cost: open (§14).

## 11. Privacy

- The phone app sees the user's location continuously; with option C (§4), location-derived data reaches a backend.
- Queries to the ratings provider carry the user's position.
- Proposed: no account, no history kept beyond the current list, and the store texts state exactly where the position goes.
- Built so in the phone app: the position and the venues are in memory only, the settings and the provider's key in the app's private storage, out of every backup. With made-up venues nothing leaves the phone. Any app on the phone can read the list at `127.0.0.1`, as with every such server; a web page cannot.

## 12. Editions

Per the playbook, the repository is laid out for Lite and Premium from the first commit. What goes into each is open (§14). Proposed starting point: Lite with one venue type and the best match only; Premium with all types, the bezel marks and the alert settings. On the watch, built so: the marks are Premium's, and the two faces are otherwise the same. The venue types and the alerts are the phone app's to split.

## 13. Demo

`design/demo/index.html` is a browser demo: the face, a simulated city with fictional venues and ratings, and the phone app's settings. Click or drag on the map to set the user's position.

- **Instant mode** shows the ideal: the face updates as the pin moves.
- **Realistic mode** shows the real cadence: the face's background poll every 5 minutes, sped up to 10 seconds. An orange marker shows where the face's data came from.
- Walking the pin near a ★4.7+ venue shows the forwarded phone notification on the face.

It predates the playbook's default mock layout (`reference/mocks.md`, 2026-11-21) and has no gallery of every combination yet; both come with the next design round.

## 14. Open questions

| Item | Status | Notes |
|:--|:--|:--|
| Owner's phone: iPhone, Android, or both | Android (owner, 2026-12-11) | Transport B (§4) is tried first |
| Personal use or store release | Personal for now, then to be seen (owner, 2026-12-11) | Decides how much the provider's cost and terms (§10) weigh |
| One provider query for all kinds, or one for each | Built as one | §10. More complete lists against up to four times the queries |
| Closed venues | Open | The list does not know opening hours. Google's are in the same price class |
| Glance or buzz as the main use | Open | If the buzz matters most, the phone app plus forwarded notifications is the core product and the face is the companion view |
| Transport | Spike | §4, on the owner's watch and phone |
| Watch face location, as far as it goes | Spike | How old `currentLocation` is in daily use; whether `Weather.getCurrentConditions().observationLocationPosition` gives a usable coarse position. Either could allow a reduced mode without the phone app |
| Background payload size limit | Spike | The largest `makeWebRequest` response the background service handles on both target devices |
| Lite and Premium split | Open | §12 |
| Typeface for the time | Built as proposed, for the owner to confirm | Barlow Condensed SemiBold, the demo's, its digits in cells of one width |
| AMOLED always-on face | Built, for the owner to confirm | §6.5 |
| AM or PM on a 12-hour watch | Open | The face shows neither |
| Feet and miles | Open | The face shows metres and kilometres whatever the watch's units |
| Glance or widget with the full list | Later | §6.6 |
| More venue types | Later | Ice cream, wine bars, and so on, as the provider's categories allow |

## 15. Decisions and rationale

| Decision | Reason |
|:--|:--|
| The phone provides location, ranking and settings; the face only draws | The face cannot turn on GPS, runs background work at most every 5 minutes, and has little memory. The phone has none of these limits. |
| Alerts are phone notifications forwarded by Garmin Connect | They arrive immediately, independent of the face's poll, and need no background notification support from the face, which is unreliable. |
| Directions relative to north | The face does not reliably get compass heading. |
| The face shows the data's age | Distances and bearings are as of the phone's fix, up to 5 minutes or more ago. Showing the age keeps the face honest. |
| Bayesian average in the balanced ranking | A few enthusiastic reviews should not outrank many good ones. |
| Settings live in the phone app | A real settings screen; the watch gets only the filtered result. |
| The phone app is in this repository | Both ends of the payload (§5) change together, and one test run covers them. |
| No Google Play services in the phone app | The system's own fused position is enough (Android 12 on), and the app stays small and free of their terms. |
| Fictional venues and ratings in the demo, mocks and tests | No provider data is stored in the repository, whatever the provider's terms. |
