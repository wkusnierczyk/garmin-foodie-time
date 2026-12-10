using Toybox.Math;

import Toybox.Lang;


// What the face writes about a venue and a list (design/DESIGN.md sections 6.2 and 6.4).
module VenueText {

    // "4.7", from 47.
    function rating(tenths as Number) as String {
        return (tenths / 10).format("%d") + "." + (tenths % 10).format("%d");
    }

    // To the nearest 10 m below a kilometre, and never "0 m"; "1.2 km" from there on.
    function distance(metres as Number) as String {
        var tens = (metres + 5) / 10 * 10;
        if (tens < 1000) {
            return ((tens < 10) ? 10 : tens).format("%d") + " m";
        }
        return (metres / 1000.0).format("%.1f") + " km";
    }

    // "902 reviews", "1,240 reviews", "1 review", and how many more venues matched.
    function reviews(count as Number, more as Number) as String {
        var text = thousands(count) + ((count == 1) ? " review" : " reviews");
        return (more > 0) ? text + " · +" + more.format("%d") + " more" : text;
    }

    function thousands(n as Number) as String {
        if (n < 1000) {
            return n.format("%d");
        }
        return thousands(n / 1000) + "," + (n % 1000).format("%03d");
    }

    // How old the phone's position fix is: "synced 3 min ago".
    function age(seconds as Number) as String {
        var minutes = seconds / 60;
        if (minutes < 1) {
            return "synced just now";
        }
        if (minutes < 60) {
            return "synced " + minutes.format("%d") + " min ago";
        }
        if (minutes < 48 * 60) {
            return "synced " + (minutes / 60).format("%d") + " h ago";
        }
        return "synced " + (minutes / 1440).format("%d") + " days ago";
    }

}
