import Toybox.Lang;


// Made-up lists, for the builds that may have no phone to ask: the development build (dev.jungle)
// and the capture build (graphics.jungle). The
// venues are the browser demo's, every one of them fictional, as the demo ranks them from its
// first position. Never in Lite or Premium.
module Sample {

    enum {
        FULL,       // eight venues of fifteen
        ONE,        // one match, with the longest name and a kind the face does not know
        EMPTY,      // no matches
        NEVER       // no list yet
    }

    const ROWS = [
        [1, "Ramen Kaze", 47, 902, 99, 210],
        [4, "Sauerteig & Co", 48, 520, 157, 153],
        [1, "Zum Goldenen Kess…", 46, 1240, 124, 310],
        [3, "Bar Nebel", 46, 410, 86, 44],
        [2, "Röstwerk", 47, 640, 201, 199],
        [1, "Trattoria Ponte", 44, 680, 99, 131],
        [2, "Kaffeekind", 45, 370, 210, 19],
        [3, "The Quiet Owl", 48, 260, 387, 57]
    ] as Array<Array>;

    // The list in this state, its position fix at this time; first is the venue put first.
    function list(state as Number, time as Number, first as Number) as Venues.List? {
        if (state == NEVER) {
            return null;
        }
        var venues = [] as Array<Venues.Venue>;
        if (state == ONE) {
            venues.add(new Venues.Venue(Venues.OTHER, "Weinstube Wellenwe", 41, 1, 1240, 275));
            return new Venues.List(time, 1, 400, 1, venues);
        }
        if (state == FULL) {
            for (var i = 0; i < ROWS.size(); i++) {
                venues.add(Venues.venue(ROWS[(first + i) % ROWS.size()]) as Venues.Venue);
            }
        }
        return new Venues.List(time, 1, 400, (state == FULL) ? 15 : 0, venues);
    }

}
