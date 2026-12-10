using Toybox.Graphics;

import Toybox.Lang;


// The marks on the rim (design/DESIGN.md section 6.3): a triangle per venue at its bearing from north,
// pointing outward, the best match's larger. Radii and widths are the demo's.
module Marks {

    // The triangle of the venue at this place in the list, 0 the best match, on a screen of this side:
    // its tip, then its base.
    function triangle(place as Number, bearing as Number, side as Number) as Array<Graphics.Point2D> {
        var best = place == 0;
        var centre = side / 2.0;
        var unit = side / Geometry.DEMO;
        var tip = (best ? 132 : 129) * unit;
        var base = (best ? 116 : 119) * unit;
        var half = (best ? 7 : 4.5) * unit;
        return Geometry.place([[0, -tip], [-half, -base], [half, -base]] as Array<Array<Numeric>>,
            bearing, 1, centre, centre);
    }

}
