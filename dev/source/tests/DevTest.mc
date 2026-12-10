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
        var counts = Fetches.count([100, 4, 2, 200, 300] as Array<Number>, 200, 600);
        Test.assertEqual(counts.toString(), [100, 5, 2, 200, 600].toString());
        counts = Fetches.count(counts, -104, 900);
        Test.assertEqual(counts.toString(), [100, 5, 3, -104, 900].toString());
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
