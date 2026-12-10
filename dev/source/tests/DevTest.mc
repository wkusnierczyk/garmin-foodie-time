using Toybox.Application;
using Toybox.Application.Properties;
using Toybox.Test;

import Toybox.Lang;


(:test)
class DevTest {

    static const NOW = 1796940000;

    (:test)
    static function theEditionIsASwitch(logger as Test.Logger) as Boolean {
        Test.assertEqual(Application.loadResource(Rez.Strings.AppName), "Foodie Time Dev");
        var was = Edition.isPremium();
        Properties.setValue(Dev.PREMIUM, false);
        Test.assert(!Edition.isPremium());
        Properties.setValue(Dev.PREMIUM, true);
        Test.assert(Edition.isPremium());
        Properties.setValue(Dev.PREMIUM, was);
        return true;
    }

    // Each made-up list puts the face in the state its name says.
    (:test)
    static function everyStateOfTheFaceHasAList(logger as Test.Logger) as Boolean {
        var want = [Card.MATCH, Card.MATCH, Card.EMPTY, Card.MATCH, Card.MATCH, Card.OLD, Card.NONE] as Array<Number>;
        for (var kind = Dev.FULL; kind <= Dev.NEVER; kind++) {
            var given = Dev.list(kind, 0, NOW);
            Test.assertEqualMessage(Card.choose(given[0], NOW), want[kind - Dev.FULL], Dev.NAMES[kind]);
            var list = given[0];
            if (list != null && Card.choose(list, NOW) == Card.MATCH) {
                Test.assertEqualMessage(Card.dimmed(list, NOW, given[1]), kind == Dev.STALE || kind == Dev.FAILED,
                    Dev.NAMES[kind]);
            }
        }
        return true;
    }

    (:test)
    static function theFirstVenueIsTheOneChosen(logger as Test.Logger) as Boolean {
        for (var i = 0; i < Sample.ROWS.size(); i++) {
            var list = Dev.list(Dev.FULL, i, NOW)[0] as Venues.List;
            Test.assertEqual(list.venues.size(), Venues.MAX);
            Test.assertEqual(list.venues[0].name, Sample.ROWS[i][1] as String);
        }
        return true;
    }

    (:test)
    static function fetchesAreCounted(logger as Test.Logger) as Boolean {
        var counts = Fetches.fresh(100);
        counts = Fetches.end(Fetches.begin(counts), 200, 400);
        Test.assertEqual(Fetches.text(counts), "1 ok, 0 not, 0 cut off");
        counts = Fetches.end(Fetches.begin(counts), -104, 700);
        counts = Fetches.begin(counts);
        Test.assertEqual(Fetches.text(counts), "1 ok, 1 not, 1 cut off");
        Test.assertEqual(counts[Fetches.SINCE], 100);
        Test.assertEqual(counts[Fetches.CODE], -104);
        Test.assertEqual(counts[Fetches.TIME], 700);
        Test.assertEqual(counts.size(), Fetches.SIZE);
        return true;
    }

    (:test)
    static function theMenuSaysWhatItSwitches(logger as Test.Logger) as Boolean {
        var menu = new DevMenu();
        var item = menu.getItem(menu.findItemById(:list)) as Toybox.WatchUi.MenuItem;
        Test.assertEqual(item.getSubLabel() as String, Dev.NAMES[Dev.listKind()]);
        return true;
    }

}
