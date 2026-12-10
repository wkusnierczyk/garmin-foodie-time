import Toybox.Lang;


// The list of venues the phone sends, as the watch holds it, and the reading of the payload that
// carries it (design/DESIGN.md section 5). Pure: an object in, a list or null out, so that every way a
// payload can be wrong is a test. (:background), because the service reads the payload.
(:background)
module Venues {

    // The payload's format. A payload of another one is refused.
    const FORMAT = 1;
    // The most venues a list holds; the phone sends no more, and more are dropped.
    const MAX = 8;
    // The most characters a name holds; the phone truncates, and a longer one is cut.
    const NAME_MAX = 18;
    // How far ahead of the watch's clock a position fix may be, in seconds. The two clocks may
    // differ a little; a fix further ahead would look fresh for as long as it is.
    const AHEAD = 300;

    // The kinds of venue. A code this version does not know is OTHER, not an error: a newer phone
    // app may know more of them.
    enum {
        OTHER = 0,
        RESTAURANT = 1,
        CAFE = 2,
        BAR = 3,
        BAKERY = 4
    }

    class Venue {
        var category as Number;
        var name as String;
        var rating as Number;       // times 10: 47 is 4.7
        var reviews as Number;
        var distance as Number;     // metres, from the phone's position at the fix
        var bearing as Number;      // degrees from north, 0 to 359

        function initialize(category as Number, name as String, rating as Number, reviews as Number,
                            distance as Number, bearing as Number) {
            self.category = category;
            self.name = name;
            self.rating = rating;
            self.reviews = reviews;
            self.distance = distance;
            self.bearing = bearing;
        }
    }

    class List {
        var time as Number;         // the phone's position fix, epoch seconds
        var revision as Number;     // the settings revision the list was computed with
        var radius as Number;       // the search radius, metres
        var total as Number;        // how many venues matched, those not sent included
        var venues as Array<Venue>; // best first

        function initialize(time as Number, revision as Number, radius as Number, total as Number,
                            venues as Array<Venue>) {
            self.time = time;
            self.revision = revision;
            self.radius = radius;
            self.total = total;
            self.venues = venues;
        }
    }

    // The payload as a list, or null if anything in it is not what section 5 says: a list is taken
    // whole or not at all. An empty list is a list. now is the watch's clock, epoch seconds.
    function parse(payload as Object?, now as Number) as List? {
        if (!(payload instanceof Lang.Dictionary)) {
            return null;
        }
        var fields = payload as Dictionary;
        var format = whole(fields["v"] as Object?);
        var time = whole(fields["t"] as Object?);
        var revision = whole(fields["s"] as Object?);
        var radius = whole(fields["r"] as Object?);
        var rows = fields["l"];
        if (format == null || format != FORMAT || time == null || time <= 0 || time > now + AHEAD
                || revision == null || radius == null || radius <= 0 || !(rows instanceof Lang.Array)) {
            return null;
        }
        rows = rows as Array;
        var total = fields.hasKey("n") ? whole(fields["n"] as Object?) : rows.size();
        if (total == null || total < rows.size()) {
            return null;
        }
        var venues = [] as Array<Venue>;
        for (var i = 0; i < rows.size() && i < MAX; i++) {
            var found = venue(rows[i] as Object?);
            if (found == null) {
                return null;
            }
            venues.add(found);
        }
        return new List(time, revision, radius, total, venues);
    }

    // One venue's row, [category, name, rating, reviews, distance, bearing], or null. Read from the
    // payload and from storage alike (VenueStore), so what is stored is checked the same way.
    function venue(row as Object?) as Venue? {
        if (!(row instanceof Lang.Array) || (row as Array).size() < 6) {
            return null;
        }
        var cells = row as Array;
        var category = whole(cells[0] as Object?);
        var name = cells[1];
        var rating = whole(cells[2] as Object?);
        var reviews = whole(cells[3] as Object?);
        var distance = whole(cells[4] as Object?);
        var bearing = whole(cells[5] as Object?);
        if (category == null || !(name instanceof Lang.String) || (name as String).length() == 0
                || rating == null || rating < 0 || rating > 50 || reviews == null || reviews < 0
                || distance == null || distance < 0 || bearing == null) {
            return null;
        }
        var text = name as String;
        if (text.length() > NAME_MAX) {
            text = text.substring(0, NAME_MAX) as String;
        }
        if (category < RESTAURANT || category > BAKERY) {
            category = OTHER;
        }
        bearing = bearing % 360;
        return new Venue(category, text, rating, reviews, distance, (bearing < 0) ? bearing + 360 : bearing);
    }

    // The contract is whole numbers of 32 bits: anything else, a fraction included, is null.
    function whole(value as Object?) as Number? {
        return (value instanceof Lang.Number) ? value : null;
    }

}
