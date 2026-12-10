using Toybox.Application.Storage;
using Toybox.System;
using Toybox.Time;
using Toybox.Time.Gregorian;

import Toybox.Lang;


// How the fetches went, for the transport spike (wkusnierczyk/garmin-foodie-time#7): counted since
// the counts were last cleared, shown in the menu, and logged one short line each.
(:background)
module Fetches {

    const KEY = "devFetches";

    // [cleared at, fetches that brought an answer, those that did not, the last one's code, its time],
    // times in epoch seconds.
    function read() as Array<Number> {
        var value = Storage.getValue(KEY);
        if (value instanceof Lang.Array && value.size() == 5) {
            return value as Array<Number>;
        }
        return [Time.now().value(), 0, 0, 0, 0] as Array<Number>;
    }

    // The counts after a fetch that ended in this code.
    function count(counts as Array<Number>, code as Number, now as Number) as Array<Number> {
        var ok = code == 200;
        return [counts[0], counts[1] + (ok ? 1 : 0), counts[2] + (ok ? 0 : 1), code, now] as Array<Number>;
    }

    function clear() as Void {
        Storage.setValue(KEY, [Time.now().value(), 0, 0, 0, 0]);
    }

}


(:background)
class DevService extends ListService {

    function initialize() {
        ListService.initialize();
    }

    // Counted before the list is taken, which ends the service.
    function onList(code as Number, data as Dictionary or String or Null) as Void {
        var now = Time.now();
        Storage.setValue(Fetches.KEY, Fetches.count(Fetches.read(), code, now.value()) as Array<Storage.ValueType>);
        var info = Gregorian.info(now, Time.FORMAT_SHORT);
        System.println(info.hour.format("%02d") + info.min.format("%02d") + " " + code);
        ListService.onList(code, data);
    }

}
