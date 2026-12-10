using Toybox.Graphics;
using Toybox.System;
using Toybox.Time;
using Toybox.Time.Gregorian;
using Toybox.WatchUi;

import Toybox.Lang;


// The watch face (design/DESIGN.md section 6). It reads the stored list, the clock and the display mode, and
// draws; what to draw is worked out in source/utils. Lengths are the browser demo's, through px().
//
// Named after its role rather than View: a class that extended an app's own View overflows the stack
// in its initialiser (wkusnierczyk/garmin-heartrate-time#33).
class Face extends WatchUi.WatchFace {

    // The watch's own typeface, for names in any alphabet it knows.
    private const BOLD = ["RobotoCondensedBold"] as Array<String>;
    private const REGULAR = ["RobotoCondensedRegular"] as Array<String>;
    // The ellipsis a name too wide for its line ends in.
    private const CUT = "…";

    // Set by App.onStorageChanged: the list is read again at the next update, not at every one.
    private static var _stale as Boolean = true;

    private var _asleep as Boolean = false;
    // A 64-colour MIP screen, told from AMOLED by the call it lacks (Scene.choose).
    private var _mip as Boolean;
    private var _side as Number;

    private var _time as Graphics.FontType?;
    private var _hollow as Graphics.FontType?;
    private var _checker as Graphics.BitmapType?;
    private var _name as Graphics.FontType;
    private var _value as Graphics.FontType;
    private var _date as Graphics.FontType;
    private var _small as Graphics.FontType;

    private var _list as Venues.List? = null;
    private var _failure as Number = 0;

    function initialize() {
        WatchFace.initialize();
        _mip = !(System has :getDisplayMode);
        _side = System.getDeviceSettings().screenWidth;
        _name = font(BOLD, 18, Graphics.FONT_TINY);
        _value = font(BOLD, 17.5, Graphics.FONT_TINY);
        _date = font(BOLD, 16, Graphics.FONT_XTINY);
        _small = font(REGULAR, 13.5, Graphics.FONT_XTINY);
    }

    // The service wrote to storage.
    static function listChanged() as Void {
        _stale = true;
    }

    function onEnterSleep() as Void {
        _asleep = true;
        WatchUi.requestUpdate();
    }

    function onExitSleep() as Void {
        _asleep = false;
        WatchUi.requestUpdate();
    }

    function onUpdate(dc as Graphics.Dc) as Void {
        dc.setColor(Graphics.COLOR_BLACK, Graphics.COLOR_BLACK);
        dc.clear();
        var scene = Scene.choose(_mip ? null : System.getDisplayMode(), Now.asleep(_asleep));
        if (scene == Scene.OFF) {
            return;
        }
        if (_stale) {
            _stale = false;
            var stored = Now.list();
            _list = stored[0];
            _failure = stored[1];
        }
        dc.setAntiAlias(true);
        var now = Now.moment();
        if (scene == Scene.LOW_POWER) {
            drawAlwaysOn(dc, now);
        } else {
            drawWoken(dc, now);
        }
    }

    private function drawWoken(dc as Graphics.Dc, now as Time.Moment) as Void {
        var epoch = now.value();
        var list = _list;
        var card = Card.choose(list, epoch);
        drawRim(dc);
        if (list != null && card == Card.MATCH && Edition.isPremium()) {
            drawMarks(dc, list, Card.dimmed(list, epoch, _failure));
        }
        var info = Gregorian.info(now, Time.FORMAT_SHORT);
        text(dc, _side / 2, 68, _date, DateText.format(info.day_of_week as Number, info.day, info.month as Number),
            Colours.GREY, false);
        if (_time == null) {
            _time = WatchUi.loadResource(Rez.Fonts.Time) as Graphics.FontType;
        }
        dc.setColor(colour(Colours.TIME, false), Graphics.COLOR_TRANSPARENT);
        drawTime(dc, _time as Graphics.FontType, info.hour, info.min);
        dc.setColor(colour(Colours.LINE, false), Graphics.COLOR_TRANSPARENT);
        dc.setPenWidth(1);
        dc.drawLine(px(78), px(144), px(202), px(144));
        drawCard(dc, card, epoch);
    }

    // The demo's dial: a tick a minute, longer every five, and the N that says what the marks and
    // the arrow are relative to, inside the marks' ring, so that a venue to the north does not hide it.
    private function drawRim(dc as Graphics.Dc) as Void {
        var centre = _side / 2.0;
        for (var i = 0; i < 60; i++) {
            var hour = i % 5 == 0;
            dc.setColor(colour(hour ? Colours.TICK_HOUR : Colours.TICK_MINUTE, false), Graphics.COLOR_TRANSPARENT);
            dc.setPenWidth(hour ? pen(2) : pen(1));
            var from = Geometry.polar(centre, 6 * i, centre - px(hour ? 6 : 4));
            var to = Geometry.polar(centre, 6 * i, centre - px(hour ? 13 : 9));
            dc.drawLine(from[0], from[1], to[0], to[1]);
        }
        text(dc, _side / 2, 35, _small, "N", Colours.GREY, false);
    }

    // The best match's last, over the others.
    private function drawMarks(dc as Graphics.Dc, list as Venues.List, dim as Boolean) as Void {
        for (var i = list.venues.size() - 1; i >= 0; i--) {
            var venue = list.venues[i];
            var rgb = colour(Colours.band(venue.rating), dim);
            dc.setColor((i == 0 || _mip) ? rgb : Colours.scaled(rgb, 75), Graphics.COLOR_TRANSPARENT);
            dc.fillPolygon(Marks.triangle(i, venue.bearing, _side));
        }
    }

    private function drawCard(dc as Graphics.Dc, card as Number, epoch as Number) as Void {
        var middle = _side / 2;
        var list = _list;
        if (list == null || card == Card.NONE) {
            text(dc, middle, 180, _value, "No data yet", Colours.GREY, false);
            text(dc, middle, 202, _small, "waiting for the phone", Colours.FAINT, false);
            return;
        }
        var dim = Card.dimmed(list, epoch, _failure);
        if (card == Card.OLD) {
            text(dc, middle, 187, _value, "No recent data", Colours.GREY, false);
        } else if (card == Card.EMPTY) {
            text(dc, middle, 180, _value, "No matches", Colours.GREY, dim);
            text(dc, middle, 202, _small, "within " + VenueText.distance(list.radius), Colours.FAINT, dim);
        } else {
            var best = list.venues[0];
            drawName(dc, best, dim);
            drawValues(dc, best, true, dim);
            text(dc, middle, 222, _small, VenueText.reviews(best.reviews, list.total - 1), Colours.FAINT, dim);
        }
        text(dc, middle, 242, _small, VenueText.age(Card.age(list, epoch)), Colours.FAINT, false);
    }

    // The kind's icon and the name, centred together; a name too wide for the screen is cut.
    private function drawName(dc as Graphics.Dc, venue as Venues.Venue, dim as Boolean) as Void {
        var size = px(16);
        var gap = px(6);
        var name = fit(dc, venue.name, _name, px(196) - size - gap);
        var x = (_side - size - gap - dc.getTextWidthInPixels(name, _name)) / 2;
        Icons.draw(dc, venue.category, x + size / 2, px(166), size, colour(Colours.NAME, dim));
        at(dc, x + size + gap, px(172), _name, name, colour(Colours.NAME, dim));
    }

    // The star and the rating in their band's colour and the distance, centred together. Awake, the
    // arrow towards the venue as well; in always-on, the star hollow.
    private function drawValues(dc as Graphics.Dc, venue as Venues.Venue, awake as Boolean, dim as Boolean) as Void {
        var font = _value;
        var rating = VenueText.rating(venue.rating);
        var distance = VenueText.distance(venue.distance);
        var star = px(6.5);
        var ratingW = dc.getTextWidthInPixels(rating, font);
        var distanceW = dc.getTextWidthInPixels(distance, font);
        var width = 2 * star + px(4) + ratingW + px(14) + distanceW + (awake ? px(22) : 0);
        var x = (_side - width) / 2;
        var y = px(199);
        dc.setColor(colour(Colours.band(venue.rating), dim), Graphics.COLOR_TRANSPARENT);
        var points = Geometry.place(Geometry.star(star), 0, 1, x + star, y - px(5.5));
        if (awake) {
            dc.fillPolygon(points);
        } else {
            outline(dc, points);
        }
        x += 2 * star + px(4);
        at(dc, x, y, font, rating, colour(Colours.band(venue.rating), dim));
        x += ratingW + px(14);
        at(dc, x, y, font, distance, colour(Colours.VALUE, dim));
        if (awake) {
            dc.setColor(colour(Colours.TIME, dim), Graphics.COLOR_TRANSPARENT);
            dc.fillPolygon(Geometry.place([[0, -9], [6.5, 7], [0, 3], [-6.5, 7]] as Array<Array<Numeric>>,
                venue.bearing, _side / Geometry.DEMO, x + distanceW + px(15), y - px(5.5)));
        }
    }

    // Always-on (section 6.5): the time in hollow digits, and the best match's rating and distance,
    // where they stand awake, under a checkerboard that swaps its pixels every minute. AMOLED only.
    private function drawAlwaysOn(dc as Graphics.Dc, now as Time.Moment) as Void {
        if (_hollow == null) {
            _hollow = WatchUi.loadResource(Rez.Fonts.TimeHollow) as Graphics.FontType;
        }
        var epoch = now.value();
        var info = Gregorian.info(now, Time.FORMAT_SHORT);
        dc.setColor(Colours.LOW, Graphics.COLOR_TRANSPARENT);
        drawTime(dc, _hollow as Graphics.FontType, info.hour, info.min);
        var list = _list;
        if (list != null && Card.choose(list, epoch) == Card.MATCH) {
            drawValues(dc, list.venues[0], false, Card.dimmed(list, epoch, _failure));
        }
        mask(dc, px(60), px(215), epoch / 60);
    }

    // Blacks every other pixel between these two heights.
    private function mask(dc as Graphics.Dc, top as Number, bottom as Number, minute as Number) as Void {
        if (_checker == null) {
            _checker = WatchUi.loadResource(Rez.Drawables.Checker) as Graphics.BitmapType;
        }
        var checker = _checker as Graphics.BitmapType;
        var left = Scene.checkerOrigin(0, top, minute);
        dc.setClip(0, top, _side, bottom - top);
        for (var y = top; y < bottom; y += checker.getHeight()) {
            for (var x = left; x < _side; x += checker.getWidth()) {
                dc.drawBitmap(x, y, checker);
            }
        }
        dc.clearClip();
    }

    // Each digit centred in a cell of the widest one's width, the colon in its own, so that the time
    // does not move as it ticks.
    private function drawTime(dc as Graphics.Dc, font as Graphics.FontType, hour as Number, minute as Number) as Void {
        var characters = TimeText.hoursAndMinutes(hour, minute, Now.is24Hour()).toCharArray();
        var cell = 0;
        for (var d = 0; d < 10; d++) {
            var w = dc.getTextWidthInPixels(d.format("%d"), font);
            cell = (w > cell) ? w : cell;
        }
        var colon = dc.getTextWidthInPixels(":", font);
        var x = (_side - (characters.size() - 1) * cell - colon) / 2;
        var top = px(127) - Graphics.getFontAscent(font);
        for (var i = 0; i < characters.size(); i++) {
            var w = (characters[i] == ':') ? colon : cell;
            dc.drawText(x + w / 2, top, font, characters[i].toString(), Graphics.TEXT_JUSTIFY_CENTER);
            x += w;
        }
    }

    // A text centred on x, its baseline at this demo height.
    private function text(dc as Graphics.Dc, x as Number, base as Number, font as Graphics.FontType, text as String,
                          role as Number, dim as Boolean) as Void {
        dc.setColor(colour(role, dim), Graphics.COLOR_TRANSPARENT);
        dc.drawText(x, px(base) - Graphics.getFontAscent(font), font, text, Graphics.TEXT_JUSTIFY_CENTER);
    }

    // A text from x on, its baseline at y, in pixels.
    private function at(dc as Graphics.Dc, x as Number, y as Number, font as Graphics.FontType, text as String,
                        rgb as Number) as Void {
        dc.setColor(rgb, Graphics.COLOR_TRANSPARENT);
        dc.drawText(x, y - Graphics.getFontAscent(font), font, text, Graphics.TEXT_JUSTIFY_LEFT);
    }

    private function fit(dc as Graphics.Dc, text as String, font as Graphics.FontType, width as Number) as String {
        if (dc.getTextWidthInPixels(text, font) <= width) {
            return text;
        }
        for (var n = text.length() - 1; n > 0; n--) {
            var cut = text.substring(0, n) + CUT;
            if (dc.getTextWidthInPixels(cut, font) <= width) {
                return cut;
            }
        }
        return CUT;
    }

    private function outline(dc as Graphics.Dc, points as Array<Graphics.Point2D>) as Void {
        dc.setPenWidth(pen(1.5));
        for (var i = 0; i < points.size(); i++) {
            var next = points[(i + 1) % points.size()];
            dc.drawLine(points[i][0], points[i][1], next[0], next[1]);
        }
    }

    private function font(faces as Array<String>, size as Numeric, fallback as Graphics.FontDefinition) as Graphics.FontType {
        var found = Graphics.getVectorFont({ :face => faces, :size => px(size) });
        return (found != null) ? found : fallback;
    }

    private function colour(role as Number, dim as Boolean) as Number {
        return Colours.of(role, _mip, dim);
    }

    private function px(length as Numeric) as Number {
        return Geometry.px(length, _side);
    }

    private function pen(length as Numeric) as Number {
        var width = px(length);
        return (width < 1) ? 1 : width;
    }

}
