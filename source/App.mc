using Toybox.Application;
using Toybox.WatchUi;

import Toybox.Lang;


class App extends Application.AppBase {

    function initialize() {
        AppBase.initialize();
    }

    function getInitialView() as [WatchUi.Views] or [WatchUi.Views, WatchUi.InputDelegates] {
        return [new Face()];
    }

}
