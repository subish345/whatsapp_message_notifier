package dev.subish.notifier;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** A bounded topic score, never a fingerprint of a person or a message. */
final class Learning {
    enum Topic {
        SCHOOL("School", "\\b(exams?|classes|class|registration|placement|college|assignment|naalaiku exam)\\b|தேர்வு|கல்லூரி"),
        WORK("Work", "\\b(meeting|project|deadline|standup|deployment|incident|office)\\b|கூட்டம்"),
        TRAVEL("Travel", "\\b(flight|train|bus|pickup|cab|taxi|boarding|platform)\\b|பேருந்து|ரயில்"),
        DELIVERY("Deliveries", "\\b(parcel|package|delivery|courier|shipment|delivered)\\b|பார்சல்");

        final String label;
        final Pattern pattern;

        Topic(String label, String regex) {
            this.label = label;
            pattern = Pattern.compile(regex);
        }

        String key() { return "interest." + name(); }
    }

    static final int THRESHOLD = 3;
    static final int LIMIT = 6;
    static int update(int score, boolean opened) {
        return Math.max(-LIMIT, Math.min(LIMIT, score + (opened ? 1 : -1)));
    }

    static Topic topic(String preview, Router.Decision base) {
        if (base != Router.Decision.DIGEST || preview == null) return null;
        String lower = preview.toLowerCase(Locale.ROOT);
        Topic found = null;
        for (Topic candidate : Topic.values()) {
            if (candidate.pattern.matcher(lower).find()) {
                if (found != null) return null; // Do not learn from ambiguous previews.
                found = candidate;
            }
        }
        return found;
    }

    static Router.Decision recommend(Router.Decision base, int score) {
        return base == Router.Decision.DIGEST && score >= THRESHOLD
            ? Router.Decision.PRIORITY : base;
    }

    private static final class Pending {
        final long posted;
        final Topic topic;
        Pending(long posted, Topic topic) {
            this.posted = posted;
            this.topic = topic;
        }
    }

    // One entry per current notification. Updates invalidate the old attribution.
    private final Map<String, Pending> active = new LinkedHashMap<String, Pending>() {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Pending> entry) {
            return size() > 128;
        }
    };

    void track(String key, long posted, Topic topic) {
        active.remove(key);
        if (topic != null) active.put(key, new Pending(posted, topic));
    }

    Topic take(String key, long posted) {
        Pending pending = active.get(key);
        if (pending == null || pending.posted != posted) return null;
        active.remove(key);
        return pending.topic;
    }

    void clear() { active.clear(); }
}
