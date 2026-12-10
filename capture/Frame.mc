import Toybox.Lang;


// The frame the capture build draws (graphics.jungle): tools/make-frames.py writes one per image.
module Frame {

    // 2026-12-10 18:36 UTC, and the capture's simulator is at UTC.
    const MOMENT = 1796927760;
    const IS_24_HOUR = true;
    const ALWAYS_ON = false;
    const STATE = Sample.FULL;
    const FIRST = 0;
    const BEARING = -1;     // the best match's, or -1 for its own
    const AGE = 180;        // the list's, seconds
    const FAILURE = 0;

}
