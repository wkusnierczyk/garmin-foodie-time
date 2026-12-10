using Toybox.Application.Storage;
using Toybox.System;

import Toybox.Lang;


// What VenueStore needs of the watch, so that the tests can stand in for it.
(:background)
class Shelf {
    function initialize() {
    }

    function get(key as String) as Object? {
        return Storage.getValue(key) as Object?;
    }

    function put(key as String, value as Storage.ValueType) as Void {
        Storage.setValue(key, value);
    }

    function free() as Number {
        return System.getSystemStats().freeMemory;
    }
}


// The list in Application.Storage (design/DESIGN.md section 5): one small value per venue, since a large one
// can end the app with an Out Of Memory error no catch sees (playbook, reference/storage.md), and a
// header.
//
// The venues have two sets of keys, and the header says which one it is for. A new list is
// written to the other set and the header last, so a reader finds the old list or the new one whole,
// never a mix, also when the service ends halfway.
(:background)
class VenueStore {

    // [layout, set, time, revision, radius, total, count]
    static const HEADER = "list";
    static const LAYOUT = 1;
    static const SETS = ["a", "b"] as Array<String>;
    // Why the last fetch brought no list: a response code of makeWebRequest, or one of those
    // below. 0, or no value, after one that did.
    static const FAILURE = "failure";
    static const MALFORMED = 1;
    static const NO_MEMORY = 2;
    // makeWebRequest's own code for an error it cannot name is 0, which here means none.
    static const UNKNOWN = 3;
    // No write with less memory free, in bytes: Heartrate Time's margin.
    static const MARGIN = 8192;
    // The failure is one number, and has to be written when the list could not be: a margin of its
    // own.
    static const FAILURE_MARGIN = 2048;

    private var _shelf as Shelf;

    function initialize(shelf as Shelf) {
        _shelf = shelf;
    }

    // Stores a list; false if memory was too short, and then the stored list is still the old one.
    // A list with the stored one's fix and settings is the same list, and nothing is written.
    function save(list as Venues.List) as Boolean {
        var old = header();
        if (old != null && old[2] == list.time && old[3] == list.revision) {
            return true;
        }
        var set = (old != null && old[1] == 0) ? 1 : 0;
        var count = list.venues.size();
        for (var i = 0; i < count; i++) {
            var v = list.venues[i];
            if (!write(SETS[set] + i, [v.category, v.name, v.rating, v.reviews, v.distance, v.bearing], MARGIN)) {
                return false;
            }
        }
        return write(HEADER, [LAYOUT, set, list.time, list.revision, list.radius, list.total, count], MARGIN);
    }

    // The stored list, or null if there is none, or none this version can read.
    function load() as Venues.List? {
        var head = header();
        if (head == null) {
            return null;
        }
        var venues = [] as Array<Venues.Venue>;
        for (var i = 0; i < head[6]; i++) {
            var venue = Venues.venue(_shelf.get(SETS[head[1]] + i));
            if (venue == null) {
                return null;
            }
            venues.add(venue);
        }
        return new Venues.List(head[2], head[3], head[4], head[5], venues);
    }

    // Written only when it changes: most fetches end as the one before.
    function setFailure(code as Number) as Void {
        if (failure() != code) {
            write(FAILURE, code, FAILURE_MARGIN);
        }
    }

    function failure() as Number {
        var code = Venues.whole(_shelf.get(FAILURE));
        return (code == null) ? 0 : code;
    }

    private function write(key as String, value as Storage.ValueType, margin as Number) as Boolean {
        if (_shelf.free() < margin) {
            return false;
        }
        _shelf.put(key, value);
        return true;
    }

    private function header() as Array<Number>? {
        var value = _shelf.get(HEADER);
        if (!(value instanceof Lang.Array) || (value as Array).size() != 7) {
            return null;
        }
        var cells = value as Array;
        for (var i = 0; i < 7; i++) {
            if (!(cells[i] instanceof Lang.Number)) {
                return null;
            }
        }
        var head = cells as Array<Number>;
        if (head[0] != LAYOUT || head[1] < 0 || head[1] > 1 || head[6] < 0 || head[6] > Venues.MAX) {
            return null;
        }
        return head;
    }

}
