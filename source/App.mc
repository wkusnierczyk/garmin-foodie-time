using Toybox.Application;
using Toybox.System;
using Toybox.WatchUi;

import Toybox.Lang;


// (:background), because the service starts from this class: with the Background permission and
// nothing annotated, monkeyc loads the whole application as the background process. A background run
// has no view, so the members that reach one are exempt from the scope check.
(:background)
class App extends Application.AppBase {

    // Set by getInitialView, which a background run never calls.
    private var _foreground as Boolean = false;

    function initialize() {
        AppBase.initialize();
    }

    (:typecheck(disableBackgroundCheck))
    function getInitialView() as [WatchUi.Views] or [WatchUi.Views, WatchUi.InputDelegates] {
        _foreground = true;
        ListService.schedule();
        return [new Face()];
    }

    (:store)
    function getServiceDelegate() as [System.ServiceDelegate] {
        return [new ListService()];
    }

    (:dev)
    function getServiceDelegate() as [System.ServiceDelegate] {
        return [new DevService()];
    }

    // The development build's menu; Lite and Premium have no settings on the watch, nor on the phone.
    (:dev :typecheck(disableBackgroundCheck))
    function getSettingsView() as [WatchUi.Views] or [WatchUi.Views, WatchUi.InputDelegates] or Null {
        var menu = new DevMenu();
        return [menu, new DevMenuDelegate(menu)];
    }

    // The service wrote, once for each value: the face reads the list again at its next update. A write
    // of the face's can reach a running service the same way, which has no face.
    (:typecheck(disableBackgroundCheck))
    function onStorageChanged() as Void {
        if (_foreground) {
            Face.listChanged();
        }
    }

}
