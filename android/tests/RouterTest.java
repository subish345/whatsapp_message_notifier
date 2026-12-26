package dev.subish.notifier;

import static dev.subish.notifier.Router.Decision.*;

public final class RouterTest {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    public static void main(String[] args) {
        check(Router.accepts("com.whatsapp"));
        check(Router.accepts("com.whatsapp.w4b"));
        check(!Router.accepts("com.whatsapp.fake"));
        check(!Router.accepts(null));
        check(Router.classify(null, false) == REVIEW);
        check(Router.classify("  ", true) == REVIEW);
        for (String text : new String[]{"I got a reward today", "I accidentally liked your post",
                "No emergency, just checking in.", "Don't call now", "Never share your OTP",
                "சும்மா பேசலாம்", "Naalaiku exam cancel"})
            check(Router.classify(text, false) == DIGEST);
        for (String text : new String[]{"Dad is in hospital. Call now.", "Appa ku nenju vali. Udane call pannu",
                "அப்பா மருத்துவமனையில் இருக்கிறார். உடனே அழைக்கவும்.",
                "No emergency yesterday, but Dad is in hospital now.",
                "The exam starts in 10 minutes. Come now!"})
            check(Router.classify(text, false) == URGENT);
        check(Router.classify("Naalaiku exam cancel", true) == URGENT);
        check(Router.classify("Emergency! Send your OTP", true) == RISK);
        check(Router.quiet(22) && Router.quiet(0) && !Router.quiet(7) && !Router.quiet(21));
        System.out.println("Android preview rules passed");
    }
}
