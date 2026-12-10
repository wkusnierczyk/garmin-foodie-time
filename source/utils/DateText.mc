import Toybox.Lang;


// The date as the face shows it (design/DESIGN.md section 6.1): "THU 10 DEC", in English on every watch.
module DateText {

    const WEEKDAYS = ["SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT"] as Array<String>;
    const MONTHS = ["JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC"] as Array<String>;

    // dayOfWeek is 1 for Sunday to 7 for Saturday and month 1 to 12, as Gregorian.info gives them
    // with FORMAT_SHORT.
    function format(dayOfWeek as Number, day as Number, month as Number) as String {
        return WEEKDAYS[dayOfWeek - 1] + " " + day.format("%d") + " " + MONTHS[month - 1];
    }

}
