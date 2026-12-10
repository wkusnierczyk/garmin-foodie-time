using Toybox.Test;

import Toybox.Lang;


(:test)
class GeometryTest {

    static function near(point as Array<Numeric>, x as Numeric, y as Numeric, what as String) as Void {
        var off = (point[0] - x).abs() + (point[1] - y).abs();
        if (off > 0.01) {
            Test.assertMessage(false, what + ": " + point[0] + "," + point[1] + ", not " + x + "," + y);
        }
    }

    (:test)
    static function aBearingGoesClockwiseFromTheTop(logger as Test.Logger) as Boolean {
        near(Geometry.polar(140, 0, 100) as Array<Numeric>, 140, 40, "north is up");
        near(Geometry.polar(140, 90, 100) as Array<Numeric>, 240, 140, "east is right");
        near(Geometry.polar(140, 180, 100) as Array<Numeric>, 140, 240, "south is down");
        near(Geometry.polar(140, 270, 100) as Array<Numeric>, 40, 140, "west is left");
        return true;
    }

    (:test)
    static function aShapeTurnsTheSameWay(logger as Test.Logger) as Boolean {
        var up = [[0, -10]] as Array<Array<Numeric>>;
        near(Geometry.place(up, 90, 2, 50, 60)[0] as Array<Numeric>, 70, 60, "a quarter turn, doubled");
        near(Geometry.place(up, 0, 1, 50, 60)[0] as Array<Numeric>, 50, 50, "no turn");
        return true;
    }

    // The tip of a mark is at the venue's bearing and the furthest out, on both screens.
    (:test)
    static function aMarkPointsOutwardAtItsBearing(logger as Test.Logger) as Boolean {
        var sides = [280, 416] as Array<Number>;
        for (var s = 0; s < sides.size(); s++) {
            var side = sides[s];
            var unit = side / Geometry.DEMO;
            for (var bearing = 0; bearing < 360; bearing += 30) {
                var best = Marks.triangle(0, bearing, side);
                var tip = Geometry.polar(side / 2.0, bearing, 132 * unit);
                near(best[0] as Array<Numeric>, tip[0], tip[1], "the best match's tip at " + bearing);
                var next = Marks.triangle(3, bearing, side);
                tip = Geometry.polar(side / 2.0, bearing, 129 * unit);
                near(next[0] as Array<Numeric>, tip[0], tip[1], "another's tip at " + bearing);
                // The base is nearer the centre than the tip, so the mark points out.
                var dx = best[1][0] - side / 2.0;
                var dy = best[1][1] - side / 2.0;
                Test.assert(dx * dx + dy * dy < 120 * unit * 120 * unit);
            }
        }
        return true;
    }

    (:test)
    static function lengthsScaleWithTheScreen(logger as Test.Logger) as Boolean {
        Test.assertEqual(Geometry.px(140, 280), 140);
        Test.assertEqual(Geometry.px(140, 416), 208);
        Test.assertEqual(Geometry.px(-6, 416), -9);
        return true;
    }

}
