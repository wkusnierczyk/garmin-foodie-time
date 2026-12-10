using Toybox.Graphics;
using Toybox.WatchUi;

import Toybox.Lang;


// The watch face. Named after its role rather than View: a class that extended an app's own
// View overflows the stack in its initialiser (wkusnierczyk/garmin-heartrate-time#33).
class Face extends WatchUi.WatchFace {

    function initialize() {
        WatchFace.initialize();
    }

    function onUpdate(dc as Graphics.Dc) as Void {
        dc.setColor(Graphics.COLOR_BLACK, Graphics.COLOR_BLACK);
        dc.clear();
    }

}
