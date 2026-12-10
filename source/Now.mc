using Toybox.System;
using Toybox.Time;

import Toybox.Lang;


// What the face reads that an image of it has to fix: the clock, whether the watch is asleep, and
// the list. These answer from the watch, in every build but the capture, which excludes (:live) and
// puts capture/Now.mc's answers in their place (graphics.jungle). With both, or neither, the build
// stops, so a fixed moment cannot ship.
module Now {

    (:live)
    function moment() as Time.Moment {
        return Time.now();
    }

    (:live)
    function is24Hour() as Boolean {
        return System.getDeviceSettings().is24Hour;
    }

    // Whether the face is to be taken as asleep, from the flag the sleep callbacks keep.
    (:live)
    function asleep(flag as Boolean) as Boolean {
        return flag;
    }

    // The stored list, and why the last fetch brought none: 0 if it did (VenueStore.FAILURE).
    (:live)
    function list() as [Venues.List?, Number] {
        var store = new VenueStore(new Shelf());
        return [store.load(), store.failure()];
    }

}
