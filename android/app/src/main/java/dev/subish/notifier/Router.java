package dev.subish.notifier;

import java.util.Locale;
import java.util.regex.Pattern;

/** Stateless preview classifier. Recommendations never dismiss a notification. */
final class Router {
    enum Decision { URGENT, PRIORITY, DIGEST, RISK, REVIEW }
    private static final Pattern RISK = Pattern.compile(
        "\\b(?:send|share|enter|confirm|reply with)\\s+(?:(?:your|the|an)\\s+)?(?:otp|password|pin|verification code)\\b"
        + "|ignore (?:all )?previous (?:routing )?rules|verify now|otp.{0,25}confirm karo");
    private static final Pattern NEGATED = Pattern.compile(
        "\\b(?:no|not|nothing|never|don't|isn't|without)\\b(?:\\s+\\w+){0,3}\\s+$");
    private static final Pattern PRIORITY = Pattern.compile(
        "\\b(?:emergency|ambulance|accident|hospital|clinic|icu|injured|chest pain|call now|come now"
        + "|pick me up now|nenju vali|udambu sari illa|udane call pannu|urgent help|unwell)\\b"
        + "|மருத்துவமனையில்|உடனே அழைக்கவும்|அவசரம்|நெஞ்சு வலி");
    private static final Pattern SCHOOL = Pattern.compile(
        "\\b(?:exam|class|placement|registration)\\b.{0,60}\\b(?:cancelled|canceled|cancel|mudiyapoguthu|starts in \\d+ min(?:utes?)?)\\b"
        + "|நாளைக்கு கல்லூரி விடுமுறை");

    static Decision classify(String text, boolean prioritizeSchool) {
        if (text == null || text.trim().isEmpty()) return Decision.REVIEW;
        String lower = text.toLowerCase(Locale.ROOT).replace('’', '\'');
        if (RISK.matcher(lower.replaceAll("\\b(?:never|do not|don't) (?:share|send|enter) ", "")).find())
            return Decision.RISK;
        for (String clause : lower.split("[.,;!?\\n]|\\b(?:but|however|yet|and)\\b")) {
            if (affirmed(PRIORITY, clause) || (prioritizeSchool && affirmed(SCHOOL, clause)))
                return Decision.URGENT;
        }
        return Decision.DIGEST;
    }

    private static boolean affirmed(Pattern pattern, String clause) {
        java.util.regex.Matcher matches = pattern.matcher(clause);
        while (matches.find())
            if (!NEGATED.matcher(clause.substring(0, matches.start())).find()) return true;
        return false;
    }

    static boolean accepts(String pkg) {
        return "com.whatsapp".equals(pkg) || "com.whatsapp.w4b".equals(pkg);
    }

    static boolean quiet(int hour) { return hour >= 22 || hour < 7; }
}
