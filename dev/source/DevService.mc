using Toybox.Application.Storage;
using Toybox.System;
using Toybox.Time;
using Toybox.Time.Gregorian;

import Toybox.Lang;


// How the fetches went, for the transport spike (wkusnierczyk/garmin-foodie-time#7): counted since
// the counts were last cleared, shown in the menu, and logged in a short line each.
(:background)
module Fetches {

    const KEY = "devFetches";

    // The counts' places: when they were cleared; the fetches begun; those that brought an answer and
    // those that did not; the last one's code and time. Times in epoch seconds. A fetch begun and not
    // ended is one the system cut off, or the one running now.
    enum {
        SINCE, BEGUN, OK, NOT, CODE, TIME, SIZE
    }

    function fresh(now as Number) as Array<Number> {
        return [now, 0, 0, 0, 0, 0] as Array<Number>;
    }

    function read() as Array<Number> {
        var value = Storage.getValue(KEY);
        return (value instanceof Lang.Array && value.size() == SIZE) ? value as Array<Number> : fresh(Time.now().value());
    }

    // Skipped when memory is short: a count is worth less than the list written after it.
    function write(counts as Array<Number>) as Void {
        if (System.getSystemStats().freeMemory >= VenueStore.MARGIN) {
            Storage.setValue(KEY, counts as Array<Storage.ValueType>);
        }
    }

    function begin(counts as Array<Number>) as Array<Number> {
        counts[BEGUN]++;
        return counts;
    }

    function end(counts as Array<Number>, code as Number, now as Number) as Array<Number> {
        // Not counts[... ? ... : ...]++, which crashes monkeyc (SDK 9.3.0).
        var place = (code == 200) ? OK : NOT;
        counts[place] = counts[place] + 1;
        counts[CODE] = code;
        counts[TIME] = now;
        return counts;
    }

    // "4 ok, 2 not, 1 cut off".
    function text(counts as Array<Number>) as String {
        var cut = counts[BEGUN] - counts[OK] - counts[NOT];
        return counts[OK] + " ok, " + counts[NOT] + " not, " + ((cut > 0) ? cut : 0) + " cut off";
    }

}


(:background)
class DevService extends ListService {

    function initialize() {
        ListService.initialize();
    }

    function onTemporalEvent() as Void {
        Fetches.write(Fetches.begin(Fetches.read()));
        log("?");
        ListService.onTemporalEvent();
    }

    // Before the list is taken, which ends the service.
    function onList(code as Number, data as Dictionary or String or Null) as Void {
        Fetches.write(Fetches.end(Fetches.read(), code, Time.now().value()));
        log(code.toString());
        ListService.onList(code, data);
    }

    // "1405 ?" as a fetch begins, "1405 200" as it ends.
    private function log(text as String) as Void {
        var info = Gregorian.info(Time.now(), Time.FORMAT_SHORT);
        System.println(info.hour.format("%02d") + info.min.format("%02d") + " " + text);
    }

}
