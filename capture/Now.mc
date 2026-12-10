using Toybox.System;
using Toybox.Time;

import Toybox.Lang;


// source/Now.mc's functions, answered from Frame.mc rather than from the watch. Compiled only
// through graphics.jungle, and never shipped. Only the inputs are fixed: the face's own code draws.
module Now {

    function moment() as Time.Moment {
        return new Time.Moment(Frame.MOMENT);
    }

    function is24Hour() as Boolean {
        return Frame.IS_24_HOUR;
    }

    // Always-on is the simulator's Display Mode, which needs its window: forced here instead,
    // through the flag the sleep callbacks keep.
    function asleep(flag as Boolean) as Boolean {
        return flag || Frame.ALWAYS_ON;
    }

    function list() as [Venues.List?, Number] {
        var list = Sample.list(Frame.STATE, Frame.MOMENT - Frame.AGE, Frame.FIRST);
        if (list != null && Frame.BEARING >= 0) {
            list.venues[0].bearing = Frame.BEARING;
        }
        return [list, Frame.FAILURE];
    }

}
