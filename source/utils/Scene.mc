using Toybox.System;

import Toybox.Lang;


// Which scene onUpdate draws, decided from what the watch reports and nothing else, so that
// it can be tested without a screen. From Heartrate Time.
module Scene {

    enum {
        OFF,        // the display is off: nothing is drawn
        LOW_POWER,  // always-on: the burn-in-safe scene
        WOKEN       // the whole face
    }

    // displayMode is System.getDisplayMode(), or null on a product without that call; asleep
    // is the flag the sleep callbacks keep.
    //
    // - Without getDisplayMode the product is MIP (wkusnierczyk/garmin-climber-time#56): no
    //   burn-in and no always-on scene, so the whole face is drawn, wrist down too.
    // - DISPLAY_MODE_OFF draws nothing. onUpdate is called while the display is off and what
    //   it draws is shown, all night in sleep mode (wkusnierczyk/garmin-matrix-time#212).
    // - Otherwise always-on unless both signals say awake. The flag alone lags: onUpdate arrives
    //   in always-on before onEnterSleep, and a woken scene drawn then makes the burn-in protector
    //   turn the screen off for good (wkusnierczyk/garmin-matrix-time#191).
    function choose(displayMode as System.DisplayMode or Null, asleep as Boolean) as Number {
        if (displayMode == null) {
            return WOKEN;
        }
        if (displayMode == System.DISPLAY_MODE_OFF) {
            return OFF;
        }
        if (asleep || displayMode != System.DISPLAY_MODE_HIGH_POWER) {
            return LOW_POWER;
        }
        return WOKEN;
    }

    // Where the checkerboard's first tile goes, at or one pixel left of x, for a tile whose top is y:
    // the bitmap blacks the pixels where x + y, from its own corner, is even, and this moves the
    // corner so that a screen pixel stays lit only where x + y + minute is even, minute being the
    // absolute minute. The lit pixels swap every minute, and none is lit two minutes running.
    function checkerOrigin(x as Number, y as Number, minute as Number) as Number {
        return x - (x + y + minute + 1) % 2;
    }

}
