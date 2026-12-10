using Toybox.Application;
using Toybox.System;
using Toybox.WatchUi;

import Toybox.Lang;


// (:background), because the service starts from this class: with the Background permission and
// nothing annotated, monkeyc loads the whole application as the background process. A background run
// has no view, so the members that reach one are exempt from the scope check.
(:background)
class App extends Application.AppBase {

    function initialize() {
        AppBase.initialize();
    }

    (:typecheck(disableBackgroundCheck))
    function getInitialView() as [WatchUi.Views] or [WatchUi.Views, WatchUi.InputDelegates] {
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

    // The service wrote, once for each value: the face reads the list again at its next update.
    (:typecheck(disableBackgroundCheck))
    function onStorageChanged() as Void {
        Face.listChanged();
    }

}
