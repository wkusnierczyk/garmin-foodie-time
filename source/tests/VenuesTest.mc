using Toybox.Test;

import Toybox.Lang;


// The payload's reading: what is a list, and everything that is not.
(:test)
class VenuesTest {

    static const NOW = 1796940000;

    static function row() as Array {
        return [1, "Ramen Kaze", 47, 902, 220, 131] as Array;
    }

    static function payload(rows as Array) as Dictionary {
        return { "v" => 1, "t" => NOW - 60, "s" => 3, "r" => 400, "n" => rows.size(), "l" => rows } as Dictionary;
    }

    static function refused(change as Dictionary, why as String) as Void {
        var data = payload([row()] as Array);
        var keys = change.keys();
        for (var i = 0; i < keys.size(); i++) {
            data.put(keys[i], change[keys[i]]);
        }
        Test.assertMessage(Venues.parse(data, NOW) == null, "refused: " + why);
    }

    static function refusedRow(index as Number, value as Object?, why as String) as Void {
        var cells = row();
        cells[index] = value;
        Test.assertMessage(Venues.venue(cells) == null, "refused: " + why);
    }

    (:test)
    static function aListIsRead(logger as Test.Logger) as Boolean {
        var data = payload([row(), [3, "Bar Nebel", 46, 410, 88, 9]] as Array);
        data.put("n", 12);
        var list = Venues.parse(data, NOW) as Venues.List;
        Test.assertEqual(list.time, NOW - 60);
        Test.assertEqual(list.revision, 3);
        Test.assertEqual(list.radius, 400);
        Test.assertEqual(list.total, 12);
        Test.assertEqual(list.venues.size(), 2);
        var first = list.venues[0];
        Test.assertEqual(first.category, Venues.RESTAURANT);
        Test.assertEqual(first.name, "Ramen Kaze");
        Test.assertEqual(first.rating, 47);
        Test.assertEqual(first.reviews, 902);
        Test.assertEqual(first.distance, 220);
        Test.assertEqual(first.bearing, 131);
        Test.assertEqual(list.venues[1].name, "Bar Nebel");
        return true;
    }

    (:test)
    static function anEmptyListIsAList(logger as Test.Logger) as Boolean {
        var list = Venues.parse(payload([] as Array), NOW) as Venues.List;
        Test.assertEqual(list.venues.size(), 0);
        Test.assertEqual(list.total, 0);
        return true;
    }

    (:test)
    static function theTotalIsTheRowsWithoutOne(logger as Test.Logger) as Boolean {
        var data = payload([row()] as Array);
        data.remove("n");
        Test.assertEqual((Venues.parse(data, NOW) as Venues.List).total, 1);
        return true;
    }

    (:test)
    static function aPayloadThatIsNotOneIsRefused(logger as Test.Logger) as Boolean {
        Test.assertMessage(Venues.parse(null, NOW) == null, "null");
        Test.assertMessage(Venues.parse("<html>", NOW) == null, "a string");
        Test.assertMessage(Venues.parse({} as Dictionary, NOW) == null, "an empty object");
        refused({ "v" => 2 }, "another format");
        refused({ "t" => 0 }, "no fix time");
        refused({ "t" => "now" }, "a fix time that is a string");
        refused({ "t" => NOW + Venues.AHEAD + 1 }, "a fix in the future");
        refused({ "s" => null }, "no revision");
        refused({ "r" => 0 }, "no radius");
        refused({ "n" => 0 }, "a total below the rows sent");
        refused({ "l" => "none" }, "rows that are a string");
        refused({ "l" => [row(), [1, "Cut short"]] }, "one bad row among good ones");
        return true;
    }

    (:test)
    static function aFixALittleAheadIsTaken(logger as Test.Logger) as Boolean {
        var data = payload([row()] as Array);
        data.put("t", NOW + Venues.AHEAD);
        Test.assertMessage(Venues.parse(data, NOW) != null, "the clocks may differ a little");
        return true;
    }

    (:test)
    static function aBadRowIsRefused(logger as Test.Logger) as Boolean {
        Test.assertMessage(Venues.venue(null) == null, "null");
        Test.assertMessage(Venues.venue(row().slice(0, 5)) == null, "five cells");
        refusedRow(0, "r", "a category that is a string");
        refusedRow(1, "", "an empty name");
        refusedRow(1, 7, "a name that is a number");
        refusedRow(2, 51, "a rating above 5.0");
        refusedRow(2, 4.7, "a rating with a fraction");
        refusedRow(3, -1, "reviews below 0");
        refusedRow(4, -1, "a distance below 0");
        refusedRow(5, null, "no bearing");
        return true;
    }

    (:test)
    static function whatCanBeMendedIs(logger as Test.Logger) as Boolean {
        var v = Venues.venue([9, "Zum Goldenen Kessel am See", 46, 1, 1, -90] as Array) as Venues.Venue;
        Test.assertEqualMessage(v.category, Venues.OTHER, "a kind this version does not know");
        Test.assertEqualMessage(v.name, "Zum Goldenen Kesse", "a name cut to 18");
        Test.assertEqualMessage(v.bearing, 270, "a bearing brought into 0 to 359");
        v = Venues.venue([1, "Café Brücke", 46, 1, 1, 725] as Array) as Venues.Venue;
        Test.assertEqual(v.bearing, 5);
        Test.assertEqual(v.name, "Café Brücke");
        return true;
    }

    (:test)
    static function noMoreThanEightAreKept(logger as Test.Logger) as Boolean {
        var rows = [] as Array;
        for (var i = 0; i < 11; i++) {
            rows.add(row());
        }
        var list = Venues.parse(payload(rows), NOW) as Venues.List;
        Test.assertEqual(list.venues.size(), Venues.MAX);
        Test.assertEqual(list.total, 11);
        return true;
    }

}
