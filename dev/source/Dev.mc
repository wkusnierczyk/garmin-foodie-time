using Toybox.Application.Properties;
using Toybox.Time;

import Toybox.Lang;


// The development build's switches, kept in properties so that they outlive a restart.
module Dev {

    const PREMIUM = "devPremium";
    const LIST = "devList";
    const FIRST = "devFirst";

    // What the face is given for its list: the phone's, as in the store editions, or one made up in
    // each state the face can show.
    enum {
        PHONE, FULL, ONE, EMPTY, STALE, FAILED, OLD, NEVER
    }
    const NAMES = ["the phone's", "made up: 8 venues", "made up: one venue", "made up: no matches", "made up: 20 min old",
        "made up: fetch failed", "made up: 90 min old", "made up: none yet"] as Array<String>;

    function listKind() as Number {
        return PropertyUtils.getChoice(LIST, PHONE, NAMES.size());
    }

    function first() as Number {
        return PropertyUtils.getChoice(FIRST, 0, Sample.ROWS.size());
    }

    function stepList() as Void {
        Properties.setValue(LIST, (listKind() + 1) % NAMES.size());
    }

    function stepFirst() as Void {
        Properties.setValue(FIRST, (first() + 1) % Sample.ROWS.size());
    }

    // The list of this kind, as Now.list gives it.
    function list(kind as Number, first as Number, now as Number) as [Venues.List?, Number] {
        var state = Sample.FULL;
        var age = 3 * 60;
        switch (kind) {
            case ONE:
                state = Sample.ONE;
                break;
            case EMPTY:
                state = Sample.EMPTY;
                break;
            case STALE:
                age = 20 * 60;
                break;
            case OLD:
                age = 90 * 60;
                break;
            case NEVER:
                state = Sample.NEVER;
                break;
        }
        return [Sample.list(state, now - age, first), (kind == FAILED) ? -104 : 0];
    }

}


// The twins of source/'s (:store) and edition declarations.
module Edition {

    function isPremium() as Boolean {
        return PropertyUtils.getBoolean(Dev.PREMIUM, true);
    }

}

module Now {

    function list() as [Venues.List?, Number] {
        var kind = Dev.listKind();
        if (kind == Dev.PHONE) {
            return storedList();
        }
        return Dev.list(kind, Dev.first(), Time.now().value());
    }

}
