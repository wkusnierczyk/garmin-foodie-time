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

    function getServiceDelegate() as [System.ServiceDelegate] {
        return [new ListService()];
    }

    // The service wrote, once for each value: the face reads the list again at its next update.
    (:typecheck(disableBackgroundCheck))
    function onStorageChanged() as Void {
        Face.listChanged();
    }

}
