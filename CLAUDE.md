# Foodie Time

Only what is specific to this face. The family rules are in `~/dev/garmin/CLAUDE.md`; how a face is
started, built, tested, released and published is in the playbook (`wkusnierczyk/garmin-playbook`):
follow it, starting with `new-face.md`, read in full.

## What this is

A watch face showing the ratings of nearby venues, fed by a companion phone app. Read
[design/DESIGN.md](design/DESIGN.md) in full before any work. State: the repository is scaffolded with
Lite and Premium; the work is tracked in its issues, on the *Foodie Time* board (project 59).

## Order of work

1. **The owner's answers** (2026-12-11): the phone is Android; the app is for the owner's own use for now,
   and the store is to be seen. Glance or buzz is open, and nothing waits on it.
2. **Spikes before the build**, each a `[SPIKE]` issue whose outcome is a note in `design/`:
   - Transport (DESIGN.md §4): A push, B pull from `127.0.0.1` on the phone, C pull from a backend.
     On the owner's watch and phone, not only in the simulator.
   - How old the face's own location is in daily use, and whether the weather observation position is
     usable (§14).
   - The largest background `makeWebRequest` response both target devices handle.
   - The ratings provider's current terms (storage, attribution) and price per query.
3. The face is built ahead of both (owner, 2026-12-10: "note questions, do not stop"), on choices the
   owner has yet to confirm: they are in #11, and so are the questions.
4. The phone app is for Android (owner, 2026-12-11) and is in `phone/` (`docs/phone.md`): the rules in
   `phone/core`, pure Kotlin with tests beside them, Android around them in `phone/app`. Both ends of the
   payload change in one PR.

## Seeing it without a phone

- `make frames` draws every state in CI's container; `make check-burn-in` holds always-on to the limits.
  Both leave the desktop simulator alone.
- `make sideload` installs the development build, whose menu shows made-up lists and counts fetches
  (`docs/development.md`). `tools/serve-list.py` stands in for the phone in the simulator, with *Use Device
  HTTPS Requirements* off.

## Rules for this face

- **The face never assumes it has a location.** Everything location-derived comes in the payload with
  the phone's fix time, and the face shows its age (DESIGN.md §6.4).
- **No ranking or filtering on the watch.** The phone sends a ranked list; the face validates and draws it.
- **Background storage stays small**: one value per venue plus a header, each well under 372 bytes,
  with the free-memory check before every write (`reference/storage.md`).
- **The arithmetic in pure modules** under `source/utils/` with tests beside it: payload parsing and
  validation, distance and age text, bezel mark angles, rating bands.
- **Fictional data only** in the demo, mocks, tests and captures. No real venue names or ratings from
  any provider in the repository.
- **No API keys** in the face, the repository or CI logs. Provider keys live with the phone app or the
  backend, outside git.
- **Monospaced digits** for the time.

## The demo

`design/demo/index.html`, published as a private artifact: https://claude.ai/artifact/XWvJz7V1bUQNVhLtZXNGEW
(republish the same file to keep the link). It predates the playbook's mock layout: bring it to
`reference/mocks.md` (dials left and sticky, controls right, every combination drawn statically) at
the next design change, and keep it in step with the Monkey C changes it describes.
