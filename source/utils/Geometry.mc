using Toybox.Graphics;
using Toybox.Math;

import Toybox.Lang;


// Lengths and points on a round screen of any size. The design's lengths are the browser demo's, on
// a 280 px screen (design/demo/index.html).
module Geometry {

    const DEMO = 280.0;

    // A demo length on a screen of this side, in whole pixels.
    function px(length as Numeric, side as Number) as Number {
        return Math.round(length * side / DEMO).toNumber();
    }

    // The point at this bearing (degrees, clockwise from 12 o'clock) and distance from the centre.
    function polar(centre as Numeric, bearing as Numeric, radius as Numeric) as Graphics.Point2D {
        var angle = Math.toRadians(bearing);
        return [centre + radius * Math.sin(angle), centre - radius * Math.cos(angle)] as Graphics.Point2D;
    }

    // A shape given around the origin, with up at -y: turned clockwise by this many degrees, scaled
    // and moved to (x, y).
    function place(shape as Array<Array<Numeric>>, degrees as Numeric, scale as Numeric, x as Numeric,
                   y as Numeric) as Array<Graphics.Point2D> {
        var angle = Math.toRadians(degrees);
        var sin = Math.sin(angle);
        var cos = Math.cos(angle);
        var points = [] as Array<Graphics.Point2D>;
        for (var i = 0; i < shape.size(); i++) {
            var px = shape[i][0] * scale;
            var py = shape[i][1] * scale;
            points.add([x + px * cos - py * sin, y + px * sin + py * cos] as Graphics.Point2D);
        }
        return points;
    }

    // A five-pointed star of this outer radius around the origin, a point up.
    function star(radius as Numeric) as Array<Array<Numeric>> {
        var points = [] as Array<Array<Numeric>>;
        for (var i = 0; i < 10; i++) {
            var r = (i % 2 == 0) ? radius : radius * 0.42;
            var angle = Math.toRadians(36 * i);
            points.add([r * Math.sin(angle), -r * Math.cos(angle)] as Array<Numeric>);
        }
        return points;
    }

}
