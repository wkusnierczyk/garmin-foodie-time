import Toybox.Lang;


// Which edition this build is. Every feature that differs between Lite and Premium asks
// Edition.isPremium(), and nothing else decides it. Each build compiles exactly one of the two,
// picked by the annotation its jungle does not exclude; a jungle that dropped its exclusion
// fails the build with a redefinition.
module Edition {

    (:lite)
    function isPremium() as Boolean {
        return false;
    }

    (:premium)
    function isPremium() as Boolean {
        return true;
    }

}
