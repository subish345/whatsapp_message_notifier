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
        check(Learning.topic("Train tomorrow", DIGEST) == Learning.Topic.TRAVEL);
        check(Learning.topic("Meeting and delivery", DIGEST) == null);
        check(Learning.topic("தேர்வு", DIGEST) == Learning.Topic.SCHOOL);
        check(Learning.topic("Emergency in office", URGENT) == null);
        check(Learning.recommend(DIGEST, 2) == DIGEST);
        check(Learning.recommend(DIGEST, 3) == PRIORITY);
        check(Learning.recommend(URGENT, -6) == URGENT);
        check(Learning.recommend(RISK, 6) == RISK);
        check(Learning.update(6, true) == 6 && Learning.update(-6, false) == -6);
        Learning pending = new Learning();
        pending.track("id", 1, Learning.Topic.SCHOOL);
        pending.track("id", 2, Learning.Topic.WORK);
        check(pending.take("id", 1) == null);
        check(pending.take("id", 2) == Learning.Topic.WORK);
        check(pending.take("id", 2) == null);
        for (int i = 0; i < 129; i++) pending.track("key" + i, i, Learning.Topic.WORK);
        check(pending.take("key0", 0) == null);
        pending.clear();
        check(pending.take("key128", 128) == null);
        System.out.println("Android preview rules passed");
    }
}
