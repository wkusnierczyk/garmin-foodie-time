using Toybox.System;
using Toybox.Test;

import Toybox.Lang;


// What the face shows of a list, and the texts it shows it in.
(:test)
class CardTest {

    static const NOW = 1796940000;

    static function aged(seconds as Number, count as Number) as Venues.List {
        var venues = [] as Array<Venues.Venue>;
        for (var i = 0; i < count; i++) {
            venues.add(new Venues.Venue(Venues.BAR, "Bar Nebel", 46, 410, 86, 44));
        }
        return new Venues.List(NOW - seconds, 1, 400, count, venues);
    }

    (:test)
    static function theCardFollowsTheListsAge(logger as Test.Logger) as Boolean {
        Test.assertEqual(Card.choose(null, NOW), Card.NONE);
        Test.assertEqual(Card.choose(aged(0, 3), NOW), Card.MATCH);
        Test.assertEqual(Card.choose(aged(0, 0), NOW), Card.EMPTY);
        Test.assertEqual(Card.choose(aged(3599, 3), NOW), Card.MATCH);
        Test.assertEqualMessage(Card.choose(aged(3600, 3), NOW), Card.OLD, "from 60 minutes on");
        Test.assertEqualMessage(Card.choose(aged(3600, 0), NOW), Card.OLD, "an empty list ages too");
        Test.assertEqualMessage(Card.choose(aged(-120, 3), NOW), Card.MATCH, "a fix ahead of the clock is new");
        return true;
    }

    (:test)
    static function aListIsDimmedFromFifteenMinutesOrAFailure(logger as Test.Logger) as Boolean {
        Test.assert(!Card.dimmed(aged(899, 1), NOW, 0));
        Test.assert(Card.dimmed(aged(900, 1), NOW, 0));
        Test.assert(Card.dimmed(aged(0, 1), NOW, -104));
        return true;
    }

    (:test)
    static function theAgeInWords(logger as Test.Logger) as Boolean {
        Test.assertEqual(VenueText.age(0), "synced just now");
        Test.assertEqual(VenueText.age(59), "synced just now");
        Test.assertEqual(VenueText.age(60), "synced 1 min ago");
        Test.assertEqual(VenueText.age(3599), "synced 59 min ago");
        Test.assertEqual(VenueText.age(3600), "synced 1 h ago");
        Test.assertEqual(VenueText.age(47 * 3600), "synced 47 h ago");
        Test.assertEqual(VenueText.age(48 * 3600), "synced 2 days ago");
        return true;
    }

    (:test)
    static function distancesInWords(logger as Test.Logger) as Boolean {
        Test.assertEqual(VenueText.distance(0), "10 m");
        Test.assertEqual(VenueText.distance(14), "10 m");
        Test.assertEqual(VenueText.distance(15), "20 m");
        Test.assertEqual(VenueText.distance(994), "990 m");
        Test.assertEqualMessage(VenueText.distance(995), "1.0 km", "never 1000 m");
        Test.assertEqual(VenueText.distance(1240), "1.2 km");
        return true;
    }

    (:test)
    static function ratingsAndReviewsInWords(logger as Test.Logger) as Boolean {
        Test.assertEqual(VenueText.rating(47), "4.7");
        Test.assertEqual(VenueText.rating(50), "5.0");
        Test.assertEqual(VenueText.rating(0), "0.0");
        Test.assertEqual(VenueText.reviews(1, 0), "1 review");
        Test.assertEqual(VenueText.reviews(0, 0), "0 reviews");
        Test.assertEqual(VenueText.reviews(902, 14), "902 reviews · +14 more");
        Test.assertEqual(VenueText.reviews(1240, 0), "1,240 reviews");
        Test.assertEqual(VenueText.thousands(1002003), "1,002,003");
        return true;
    }

    (:test)
    static function theBandsAreTheDesigns(logger as Test.Logger) as Boolean {
        var bands = [39, Colours.PLAIN, 40, Colours.BLUE, 42, Colours.BLUE, 43, Colours.GREEN, 45, Colours.GREEN, 46,
            Colours.GOLD, 50, Colours.GOLD] as Array<Number>;
        for (var i = 0; i < bands.size(); i += 2) {
            Test.assertEqualMessage(Colours.band(bands[i]), bands[i + 1], "the band of " + bands[i]);
        }
        return true;
    }

    // Every colour a MIP screen is given is one of its 64, and none of them is black.
    (:test)
    static function mipColoursAreOnesItHas(logger as Test.Logger) as Boolean {
        for (var c = Colours.TIME; c <= Colours.PLAIN; c++) {
            for (var d = 0; d < 2; d++) {
                var rgb = Colours.of(c, true, d == 1);
                Test.assert(rgb != 0);
                for (var shift = 0; shift <= 16; shift += 8) {
                    Test.assertMessage(((rgb >> shift) & 0xFF) % 0x55 == 0, "colour " + c);
                }
            }
        }
        Test.assertEqual(Colours.scaled(0xFF8040, 50), 0x7F4020);
        return true;
    }

    (:test)
    static function theTimeAndTheDateInWords(logger as Test.Logger) as Boolean {
        Test.assertEqual(TimeText.hoursAndMinutes(9, 5, true), "09:05");
        Test.assertEqual(TimeText.hoursAndMinutes(0, 0, false), "12:00");
        Test.assertEqual(TimeText.hoursAndMinutes(12, 30, false), "12:30");
        Test.assertEqual(TimeText.hoursAndMinutes(13, 7, false), "1:07");
        Test.assertEqual(DateText.format(5, 10, 12), "THU 10 DEC");
        Test.assertEqual(DateText.format(1, 1, 1), "SUN 1 JAN");
        return true;
    }

    (:test)
    static function theSceneFollowsTheDisplayAndTheSleepFlag(logger as Test.Logger) as Boolean {
        Test.assertEqualMessage(Scene.choose(null, true), Scene.WOKEN, "MIP draws the whole face asleep too");
        if (!(System has :getDisplayMode)) {
            return true;
        }
        Test.assertEqual(Scene.choose(System.DISPLAY_MODE_HIGH_POWER, false), Scene.WOKEN);
        Test.assertEqual(Scene.choose(System.DISPLAY_MODE_HIGH_POWER, true), Scene.LOW_POWER);
        Test.assertEqual(Scene.choose(System.DISPLAY_MODE_LOW_POWER, false), Scene.LOW_POWER);
        Test.assertEqual(Scene.choose(System.DISPLAY_MODE_OFF, false), Scene.OFF);
        Test.assertEqual(Scene.choose(System.DISPLAY_MODE_OFF, true), Scene.OFF);
        return true;
    }

    // The bitmap blacks the pixels where x + y from its corner is even: so none is left lit two
    // minutes running, and each is lit every other minute.
    (:test)
    static function theCheckerboardSwapsEveryMinute(logger as Test.Logger) as Boolean {
        for (var minute = 29949002; minute < 29949004; minute++) {
            for (var top = 90; top < 92; top++) {
                var left = Scene.checkerOrigin(0, top, minute);
                Test.assert(left == 0 || left == -1);
                for (var x = 0; x < 4; x++) {
                    for (var y = top; y < top + 4; y++) {
                        var lit = (x - left + y - top) % 2 == 1;
                        Test.assertEqual(lit, (x + y + minute) % 2 == 0);
                    }
                }
            }
        }
        return true;
    }

}
