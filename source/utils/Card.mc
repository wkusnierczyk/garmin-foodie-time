import Toybox.Lang;


// What the face shows of the list, by its age (design/DESIGN.md section 6.4).
module Card {

    enum {
        NONE,       // no list yet
        OLD,        // one too old to show: "No recent data"
        EMPTY,      // "No matches"
        MATCH       // the best match
    }

    const STALE_AFTER = 15 * 60;
    const OLD_AFTER = 60 * 60;

    function choose(list as Venues.List?, now as Number) as Number {
        if (list == null) {
            return NONE;
        }
        if (age(list, now) >= OLD_AFTER) {
            return OLD;
        }
        return (list.venues.size() == 0) ? EMPTY : MATCH;
    }

    // Seconds since the fix; a fix a little ahead of the watch's clock is new.
    function age(list as Venues.List, now as Number) as Number {
        var seconds = now - list.time;
        return (seconds < 0) ? 0 : seconds;
    }

    // Whether what is shown is dimmed: a list of 15 minutes or more, or one the last fetch could
    // not renew.
    function dimmed(list as Venues.List, now as Number, failure as Number) as Boolean {
        return failure != 0 || age(list, now) >= STALE_AFTER;
    }

}
