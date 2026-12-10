using Toybox.Application.Storage;
using Toybox.Test;

import Toybox.Lang;


// Storage in memory. Values are copied in and out, as the watch's are, so a test cannot pass on a
// shared array.
(:test)
class FakeShelf extends Shelf {
    var values as Dictionary<String, Object?> = {} as Dictionary<String, Object?>;
    var writes as Number = 0;
    var freeBytes as Number = 100000;
    // Memory runs short once this many writes are done; -1 for never.
    var shortAfter as Number = -1;

    function initialize() {
        Shelf.initialize();
    }

    function get(key as String) as Object? {
        return copy(values[key]);
    }

    function put(key as String, value as Storage.ValueType) as Void {
        values.put(key, copy(value as Object?));
        writes++;
        if (writes == shortAfter) {
            freeBytes = VenueStore.MARGIN - 1;
        }
    }

    function free() as Number {
        return freeBytes;
    }

    private function copy(value as Object?) as Object? {
        return (value instanceof Lang.Array) ? (value as Array).slice(null, null) : value;
    }
}


(:test)
class VenueStoreTest {

    static function list(time as Number, names as Array<String>) as Venues.List {
        var venues = [] as Array<Venues.Venue>;
        for (var i = 0; i < names.size(); i++) {
            venues.add(new Venues.Venue(Venues.CAFE, names[i], 45 + i, 100 * i, 50 * i, 30 * i));
        }
        return new Venues.List(time, 7, 400, names.size() + 3, venues);
    }

    static function names(store as VenueStore) as String {
        var got = store.load();
        if (got == null) {
            return "none";
        }
        var text = got.time + ":";
        for (var i = 0; i < got.venues.size(); i++) {
            text += " " + got.venues[i].name;
        }
        return text;
    }

    (:test)
    static function aListComesBackAsItWas(logger as Test.Logger) as Boolean {
        var store = new VenueStore(new FakeShelf());
        Test.assertEqual(names(store), "none");
        Test.assert(store.save(list(1000, ["A", "B"])));
        var got = store.load() as Venues.List;
        Test.assertEqual(got.revision, 7);
        Test.assertEqual(got.radius, 400);
        Test.assertEqual(got.total, 5);
        Test.assertEqual(got.venues[1].category, Venues.CAFE);
        Test.assertEqual(got.venues[1].rating, 46);
        Test.assertEqual(got.venues[1].reviews, 100);
        Test.assertEqual(got.venues[1].distance, 50);
        Test.assertEqual(got.venues[1].bearing, 30);
        return true;
    }

    (:test)
    static function eachListReplacesTheOneBefore(logger as Test.Logger) as Boolean {
        var store = new VenueStore(new FakeShelf());
        store.save(list(1000, ["A", "B", "C"]));
        store.save(list(1300, ["D"]));
        Test.assertEqual(names(store), "1300: D");
        store.save(list(1600, [] as Array<String>));
        Test.assertEqual(names(store), "1600:");
        store.save(list(1900, ["E", "F"]));
        Test.assertEqual(names(store), "1900: E F");
        return true;
    }

    (:test)
    static function theSameListIsNotWrittenAgain(logger as Test.Logger) as Boolean {
        var shelf = new FakeShelf();
        var store = new VenueStore(shelf);
        store.save(list(1000, ["A", "B"]));
        var writes = shelf.writes;
        Test.assert(store.save(list(1000, ["A", "B"])));
        Test.assertEqual(shelf.writes, writes);
        return true;
    }

    // At every write the memory could run short after, the list read is the old one whole.
    (:test)
    static function aListHalfWrittenIsNotSeen(logger as Test.Logger) as Boolean {
        for (var after = 0; after <= 3; after++) {
            var shelf = new FakeShelf();
            var store = new VenueStore(shelf);
            store.save(list(1000, ["A", "B"]));
            store.save(list(1300, ["C", "D"]));
            if (after == 0) {
                shelf.freeBytes = VenueStore.MARGIN - 1;
            } else {
                shelf.shortAfter = shelf.writes + after;
            }
            var saved = store.save(list(1600, ["E", "F", "G"]));
            Test.assertMessage(!saved, "short after " + after);
            Test.assertEqualMessage(names(store), "1300: C D", "short after " + after);
        }
        return true;
    }

    (:test)
    static function whatThisVersionCannotReadIsNoList(logger as Test.Logger) as Boolean {
        var shelf = new FakeShelf();
        var store = new VenueStore(shelf);
        store.save(list(1000, ["A"]));
        shelf.values.put("a0", "not a venue");
        Test.assertEqualMessage(names(store), "none", "a venue that is not one");
        store.save(list(1300, ["B"]));
        Test.assertEqualMessage(names(store), "1300: B", "and the next list mends it");
        shelf.values.put(VenueStore.HEADER, [9, 0, 1, 1, 1, 1, 1]);
        Test.assertEqualMessage(names(store), "none", "another layout");
        return true;
    }

    // Too little memory for a list is recorded as that, and so is the end of it.
    (:test)
    static function aListThereWasNoRoomForIsAFailure(logger as Test.Logger) as Boolean {
        var now = VenuesTest.NOW;
        var shelf = new FakeShelf();
        var store = new VenueStore(shelf);
        shelf.freeBytes = VenueStore.MARGIN - 1;
        ListService.receive(store, 200, VenuesTest.payload([VenuesTest.row()] as Array), now);
        Test.assertEqual(names(store), "none");
        Test.assertEqual(store.failure(), VenueStore.NO_MEMORY);
        shelf.freeBytes = 100000;
        shelf.shortAfter = shelf.writes + 2;
        ListService.receive(store, 200, VenuesTest.payload([VenuesTest.row()] as Array), now);
        Test.assertEqual(names(store), (now - 60) + ": Ramen Kaze");
        Test.assertEqualMessage(store.failure(), 0, "memory short after the header: the failure still ends");
        return true;
    }

    (:test)
    static function anErrorWithoutANameIsAFailure(logger as Test.Logger) as Boolean {
        var store = new VenueStore(new FakeShelf());
        ListService.receive(store, 0, null, VenuesTest.NOW);
        Test.assertEqual(store.failure(), VenueStore.UNKNOWN);
        return true;
    }

    (:test)
    static function anAnswerIsStoredOrItsFailureIs(logger as Test.Logger) as Boolean {
        var now = VenuesTest.NOW;
        var shelf = new FakeShelf();
        var store = new VenueStore(shelf);
        ListService.receive(store, 200, VenuesTest.payload([VenuesTest.row()] as Array), now);
        var held = (now - 60) + ": Ramen Kaze";
        Test.assertEqual(names(store), held);
        Test.assertEqual(store.failure(), 0);
        ListService.receive(store, -104, null, now + 300);
        Test.assertEqualMessage(names(store), held, "no phone: the list stays");
        Test.assertEqual(store.failure(), -104);
        var writes = shelf.writes;
        ListService.receive(store, -104, null, now + 600);
        Test.assertEqualMessage(shelf.writes, writes, "the same failure is not written again");
        ListService.receive(store, 200, { "v" => 1 } as Dictionary, now + 900);
        Test.assertEqual(names(store), held);
        Test.assertEqual(store.failure(), VenueStore.MALFORMED);
        var next = VenuesTest.payload([] as Array);
        next.put("t", now + 1190);
        ListService.receive(store, 200, next, now + 1200);
        Test.assertEqual(names(store), (now + 1190) + ":");
        Test.assertEqualMessage(store.failure(), 0, "an empty list is no failure");
        return true;
    }

}
