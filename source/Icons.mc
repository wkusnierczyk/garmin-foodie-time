using Toybox.Graphics;
using Toybox.Math;

import Toybox.Lang;


// The kinds of venue as small solid shapes, in the current colour, centred on (x, y) in a square of
// this size. Drawn, not bitmaps, so that one description serves every screen; what is cut out of a
// shape is drawn in black, the face's background.
module Icons {

    function draw(dc as Graphics.Dc, category as Number, x as Number, y as Number, size as Number, colour as Number) as Void {
        dc.setColor(colour, Graphics.COLOR_TRANSPARENT);
        switch (category) {
            case Venues.RESTAURANT:
                restaurant(dc, x, y, size);
                break;
            case Venues.CAFE:
                cafe(dc, x, y, size);
                break;
            case Venues.BAR:
                bar(dc, x, y, size);
                break;
            case Venues.BAKERY:
                bakery(dc, x, y, size);
                break;
            default:
                pin(dc, x, y, size);
        }
    }

    // Fills a shape given in units of an eighth of half the size.
    function shape(dc as Graphics.Dc, points as Array<Array<Numeric>>, x as Number, y as Number, size as Number) as Void {
        dc.fillPolygon(Geometry.place(points, 0, size / 16.0, x, y));
    }

    // A fork and a knife.
    function restaurant(dc as Graphics.Dc, x as Number, y as Number, size as Number) as Void {
        for (var i = 0; i < 3; i++) {
            var left = -7 + 2.5 * i;
            shape(dc, [[left, -8], [left + 1.4, -8], [left + 1.4, -2], [left, -2]] as Array<Array<Numeric>>, x, y, size);
        }
        shape(dc, [[-7, -3], [-0.6, -3], [-0.6, -1.5], [-2.8, 0.5], [-2.8, 8], [-4.8, 8], [-4.8, 0.5], [-7, -1.5]] as Array<Array<Numeric>>, x, y, size);
        shape(dc, [[5.8, -8], [5.8, 8], [3.8, 8], [3.8, 1.5], [2, 1.5], [2.4, -4], [4, -7.4]] as Array<Array<Numeric>>, x, y, size);
    }

    // A cup with its handle, on a saucer.
    function cafe(dc as Graphics.Dc, x as Number, y as Number, size as Number) as Void {
        var unit = size / 16.0;
        dc.setPenWidth((1.8 * unit < 1) ? 1 : Math.round(1.8 * unit).toNumber());
        dc.drawCircle(x + 4.4 * unit, y - 2 * unit, 2.6 * unit);
        shape(dc, [[-7, -6], [4.4, -6], [4.4, 0], [3, 3], [1, 4.4], [-3.6, 4.4], [-5.6, 3], [-7, 0]] as Array<Array<Numeric>>, x, y, size);
        shape(dc, [[-8, 6], [6, 6], [6, 7.6], [-8, 7.6]] as Array<Array<Numeric>>, x, y, size);
    }

    // A cocktail glass.
    function bar(dc as Graphics.Dc, x as Number, y as Number, size as Number) as Void {
        shape(dc, [[-7.5, -7.5], [7.5, -7.5], [0.9, 1], [0.9, 6.2], [4.2, 6.2], [4.2, 7.8], [-4.2, 7.8], [-4.2, 6.2], [-0.9, 6.2], [-0.9, 1]] as Array<Array<Numeric>>, x, y, size);
    }

    // A round loaf with three cuts.
    function bakery(dc as Graphics.Dc, x as Number, y as Number, size as Number) as Void {
        shape(dc, [[-8, 3], [-7.4, -0.6], [-5.6, -3.6], [-3, -5.4], [0, -6], [3, -5.4], [5.6, -3.6], [7.4, -0.6], [8, 3],
            [7, 5.4], [5, 6.4], [-5, 6.4], [-7, 5.4]] as Array<Array<Numeric>>, x, y, size);
        dc.setColor(Graphics.COLOR_BLACK, Graphics.COLOR_TRANSPARENT);
        for (var i = -1; i <= 1; i++) {
            var left = 4.2 * i;
            shape(dc, [[left + 0.4, -2.8], [left + 1.8, -2.8], [left - 0.2, 2], [left - 1.6, 2]] as Array<Array<Numeric>>, x, y, size);
        }
    }

    // A map pin: a kind this version does not know.
    function pin(dc as Graphics.Dc, x as Number, y as Number, size as Number) as Void {
        var unit = size / 16.0;
        dc.fillCircle(x, y - 2.6 * unit, 5.2 * unit);
        shape(dc, [[-4.6, 0], [4.6, 0], [0, 8]] as Array<Array<Numeric>>, x, y, size);
        dc.setColor(Graphics.COLOR_BLACK, Graphics.COLOR_TRANSPARENT);
        dc.fillCircle(x, y - 2.6 * unit, 2 * unit);
    }

}
