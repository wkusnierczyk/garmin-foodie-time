import Toybox.Lang;


// The face's colours, each in four: full and dimmed, on AMOLED and on a MIP screen's 64 (every
// channel 00, 55, AA or FF). MIP's are picked, not left to the nearest: the demo's dark greys would
// be black there.
module Colours {

    enum {
        TIME, NAME, VALUE, GREY, FAINT, TICK_HOUR, TICK_MINUTE, LINE,
        GOLD, GREEN, BLUE, PLAIN
    }

    // Always-on's time, under the checkerboard that blacks half its pixels.
    const LOW = 0xAAAAAA;

    const AMOLED = [0xFFFFFF, 0xFFFFFF, 0xD6D8DC, 0x8A8F98, 0x7A7F87, 0x4A4D52, 0x2A2C30, 0x3A3D42,
        0xF5C542, 0x5FD38D, 0x7AA7FF, 0x8A8F98] as Array<Number>;
    const MIP = [0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xAAAAAA, 0xAAAAAA, 0xAAAAAA, 0x555555, 0x555555,
        0xFFAA00, 0x55FF55, 0x55AAFF, 0xAAAAAA] as Array<Number>;

    // The colour of a rating band (section 6.2), the rating times 10.
    function band(rating as Number) as Number {
        if (rating >= 46) {
            return GOLD;
        }
        if (rating >= 43) {
            return GREEN;
        }
        return (rating >= 40) ? BLUE : PLAIN;
    }

    function of(colour as Number, mip as Boolean, dim as Boolean) as Number {
        if (mip) {
            // Dimming on 64 colours loses the band, not the text: light grey keeps it readable.
            return (dim && colour >= GOLD) ? 0xAAAAAA : (dim && colour != FAINT && colour != GREY) ? 0xAAAAAA : MIP[colour];
        }
        return dim ? scaled(AMOLED[colour], 55) : AMOLED[colour];
    }

    // A colour at this share, in percent, of its brightness.
    function scaled(rgb as Number, percent as Number) as Number {
        var r = ((rgb >> 16) & 0xFF) * percent / 100;
        var g = ((rgb >> 8) & 0xFF) * percent / 100;
        var b = (rgb & 0xFF) * percent / 100;
        return (r << 16) | (g << 8) | b;
    }

}
