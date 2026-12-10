using Toybox.Background;
using Toybox.Communications;
using Toybox.System;
using Toybox.Time;

import Toybox.Lang;


// The background service (design/DESIGN.md sections 3.2 and 4): every 5 minutes, the most often the system
// allows, it asks for the list, checks it and stores it, and ends. Whatever goes wrong, the stored
// list stays, and the reason is stored beside it. Not when the system ends the service itself, after
// 30 seconds or to free memory: then nothing is recorded, and only the list's age tells.
(:background)
class ListService extends System.ServiceDelegate {

    // Where the list is. 127.0.0.1 is the phone: the watch's requests are made by Garmin Connect
    // there, and the phone app answers them (transport B). A backend (transport C) would be another
    // address, and a token. Open until the spike: wkusnierczyk/garmin-foodie-time#7.
    static const URL = "http://127.0.0.1:17590/list";
    static const PERIOD = 300;

    function initialize() {
        ServiceDelegate.initialize();
    }

    // Once, from the face: a registration outlives the app.
    (:typecheck(disableBackgroundCheck))
    static function schedule() as Void {
        if (Background.getTemporalEventRegisteredTime() == null) {
            Background.registerForTemporalEvent(new Time.Duration(PERIOD));
        }
    }

    function onTemporalEvent() as Void {
        Communications.makeWebRequest(URL, null, {
            :method => Communications.HTTP_REQUEST_METHOD_GET,
            :responseType => Communications.HTTP_RESPONSE_CONTENT_TYPE_JSON
        }, method(:onList));
    }

    function onList(code as Number, data as Dictionary or String or Null) as Void {
        ListService.receive(new VenueStore(new Shelf()), code, data, Time.now().value());
        Background.exit(null);
    }

    // What an answer does to the store. Everything it needs comes in, so that the tests run it.
    static function receive(store as VenueStore, code as Number, data as Object?, now as Number) as Void {
        if (code != 200) {
            store.setFailure((code == 0) ? VenueStore.UNKNOWN : code);
            return;
        }
        var list = Venues.parse(data, now);
        if (list == null) {
            store.setFailure(VenueStore.MALFORMED);
        } else {
            store.setFailure(store.save(list) ? 0 : VenueStore.NO_MEMORY);
        }
    }

}
