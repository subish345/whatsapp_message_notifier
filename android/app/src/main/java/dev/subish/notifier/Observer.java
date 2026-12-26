package dev.subish.notifier;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.os.Build;
import android.provider.Settings;
import android.content.Context;
import android.content.SharedPreferences;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.LinkedHashMap;
import java.util.Map;

public final class Observer extends NotificationListenerService {
    static boolean hasAccess(Context context) {
        ComponentName component = new ComponentName(context, Observer.class);
        if (Build.VERSION.SDK_INT >= 27)
            return context.getSystemService(NotificationManager.class)
                .isNotificationListenerAccessGranted(component);
        String granted = Settings.Secure.getString(context.getContentResolver(),
            "enabled_notification_listeners");
        if (granted != null)
            for (String entry : granted.split(":"))
                if (component.equals(ComponentName.unflattenFromString(entry))) return true;
        return false;
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("local", MODE_PRIVATE);
    }

    // Only system notification keys and timestamps are held in memory.
    private final Map<String, Long> seen = new LinkedHashMap<String, Long>() {
        protected boolean removeEldestEntry(Map.Entry<String, Long> entry) {
            return size() > 128;
        }
    };

    // Accessed only from the activity and listener on Android's main thread.
    private static final Learning active = new Learning();

    static void forget(SharedPreferences p) {
        active.clear();
        SharedPreferences.Editor edit = p.edit();
        for (Learning.Topic t : Learning.Topic.values()) edit.remove(t.key());
        edit.apply();
    }

    static void clearPending() { active.clear(); }

    static Router.Decision observe(SharedPreferences p, String key, long posted, String preview) {
        active.track(key, posted, null);
        if (!p.getBoolean("enabled", false)) return null;
        Router.Decision base = Router.classify(preview, p.getBoolean("school", false));
        Router.Decision result = base;
        if (p.getBoolean("learning", false)) {
            Learning.Topic topic = Learning.topic(preview, base);
            if (topic != null) {
                active.track(key, posted, topic);
                result = Learning.recommend(base, p.getInt(topic.key(), 0));
            }
        }
        String counter = result.name();
        SharedPreferences.Editor edit = p.edit().putInt(counter, p.getInt(counter, 0) + 1);
        if (p.getBoolean("summaries", false) && result == Router.Decision.DIGEST)
            edit.putInt("pending", p.getInt("pending", 0) + 1);
        edit.apply();
        return result;
    }

    static void feedback(SharedPreferences p, String key, long posted, int reason) {
        Learning.Topic topic = active.take(key, posted);
        if (topic == null || !p.getBoolean("enabled", false) || !p.getBoolean("learning", false))
            return;
        if (reason != REASON_CLICK && reason != REASON_CANCEL) return;
        int next = Learning.update(p.getInt(topic.key(), 0), reason == REASON_CLICK);
        p.edit().putInt(topic.key(), next).apply();
    }

    @Override public void onNotificationRemoved(StatusBarNotification event, RankingMap ranking, int reason) {
        if (event != null && Router.accepts(event.getPackageName())) {
            feedback(prefs(this), event.getKey(), event.getPostTime(), reason);
            Long timestamp = seen.get(event.getKey());
            if (timestamp != null && timestamp == event.getPostTime()) seen.remove(event.getKey());
        }
    }

    @Override public void onNotificationPosted(StatusBarNotification event) {
        if (event == null || !Router.accepts(event.getPackageName())) return;
        SharedPreferences p = prefs(this);
        if (!p.getBoolean("enabled", false)) return;
        Notification n = event.getNotification();
        if (n == null || (n.flags & (Notification.FLAG_GROUP_SUMMARY | Notification.FLAG_ONGOING_EVENT)) != 0)
            return;
        if (!Notification.CATEGORY_MESSAGE.equals(n.category) && n.category != null) return;
        Long previous = seen.put(event.getKey(), event.getPostTime());
        if (previous != null && previous == event.getPostTime()) return;

        String text = null;
        try {
            CharSequence preview = n.extras.getCharSequence(Notification.EXTRA_TEXT);
            if (preview != null && preview.length() <= 2048) text = preview.toString();
        } catch (RuntimeException malformedExtras) {
            // Never log notification contents or exception details.
        }
        observe(p, event.getKey(), event.getPostTime(), text);
    }

    @Override public void onListenerDisconnected() {
        seen.clear();
        active.clear();
    }
}
