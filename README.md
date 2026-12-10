# Foodie Time

A Garmin Connect IQ watch face that shows the ratings of venues near you: restaurants, cafés, bars, bakeries.

- The face shows the best nearby match: what it is, its name, its rating, how far it is and in which direction.
- Marks around the bezel point to the next matches.
- Pass close to an exceptionally rated place and the watch buzzes.
- You choose the venue types, the minimum rating and reviews, and the search radius in the companion phone app.

The phone does the location work and the ranking. The watch face draws the result and shows how old it is.

## Status

Design phase. No code yet.

- The design is in [DESIGN.md](DESIGN.md).
- A browser demo of the face, a simulated city and the phone app is in [`design/demo/index.html`](design/demo/index.html). Open it locally in a browser. All venues and ratings in it are fictional.

## Target devices

First version (proposed):

- epix Pro (Gen 2) 47 mm
- fēnix 7X Solar, if the layout holds on MIP

More devices after the first version.

## Platform

Garmin Connect IQ, Monkey C, with a companion phone app. Git LFS tracks `*.ttf` and `*.png` (`git lfs install` before cloning).
