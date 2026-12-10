using Toybox.Application;
using Toybox.Application.Properties;
using Toybox.Time;
using Toybox.Time.Gregorian;
using Toybox.WatchUi;

import Toybox.Lang;


// The development build's menu on the watch: select steps a row to its next value.
class DevMenu extends WatchUi.Menu2 {

    function initialize() {
        Menu2.initialize({ :title => "Foodie Dev" });
        addItem(new WatchUi.MenuItem("Edition", "", :edition, null));
        addItem(new WatchUi.MenuItem("List", "", :list, null));
        addItem(new WatchUi.MenuItem("First venue", "", :first, null));
        addItem(new WatchUi.MenuItem("Fetches", "", :fetches, null));
        addItem(new WatchUi.MenuItem("Last fetch", "", :last, null));
        addItem(new WatchUi.MenuItem("Build", "", :build, null));
        refresh();
    }

    function refresh() as Void {
        label(:edition, Edition.isPremium() ? "Premium" : "Lite");
        label(:list, Dev.NAMES[Dev.listKind()]);
        label(:first, Sample.ROWS[Dev.first()][1] as String);
        var counts = Fetches.read();
        label(:fetches, counts[1] + " ok, " + counts[2] + " not, since " + clock(counts[0]));
        label(:last, (counts[4] == 0) ? "none" : clock(counts[4]) + ", code " + counts[3]);
        label(:build, (Application.loadResource(Rez.Strings.AppVersion) as String) + " "
            + (Application.loadResource(Rez.Strings.AppCommit) as String));
    }

    private function label(id as Symbol, text as String) as Void {
        var item = getItem(findItemById(id));
        if (item != null) {
            item.setSubLabel(text);
        }
    }

    private function clock(time as Number) as String {
        var info = Gregorian.info(new Time.Moment(time), Time.FORMAT_SHORT);
        return info.day + "." + info.month + " " + info.hour.format("%02d") + ":" + info.min.format("%02d");
    }

}


class DevMenuDelegate extends WatchUi.Menu2InputDelegate {

    private var _menu as DevMenu;

    function initialize(menu as DevMenu) {
        Menu2InputDelegate.initialize();
        _menu = menu;
    }

    // Fetches: select clears the counts. Last fetch and Build only say.
    function onSelect(item as WatchUi.MenuItem) as Void {
        switch (item.getId() as Symbol) {
            case :edition:
                Properties.setValue(Dev.PREMIUM, !Edition.isPremium());
                break;
            case :list:
                Dev.stepList();
                break;
            case :first:
                Dev.stepFirst();
                break;
            case :fetches:
                Fetches.clear();
                break;
        }
        Face.listChanged();
        _menu.refresh();
    }

}
