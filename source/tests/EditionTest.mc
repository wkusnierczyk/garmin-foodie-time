using Toybox.Application;
using Toybox.Test;

import Toybox.Lang;


// The edition each build is, guarded twice: by Edition.isPremium(), which every feature asks,
// and by the application's name, which Premium's resources override. Each test is annotated with
// one edition and asserts that edition's answers: compiled into the other's suite, it fails.
(:test :lite)
function liteIsNotPremium(logger as Test.Logger) as Boolean {
    Test.assertMessage(!Edition.isPremium(), "the Lite build is never Premium");
    Test.assertEqualMessage(Application.loadResource(Rez.Strings.AppName), "Foodie Time", "Lite's name");
    return true;
}


(:test :premium)
function premiumIsPremium(logger as Test.Logger) as Boolean {
    Test.assertMessage(Edition.isPremium(), "the Premium build is always Premium");
    Test.assertEqualMessage(Application.loadResource(Rez.Strings.AppName), "Foodie Time Premium", "Premium's name");
    return true;
}
