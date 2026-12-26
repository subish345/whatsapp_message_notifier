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

        Router.Decision decision = Router.Decision.REVIEW;
        try {
            CharSequence preview = n.extras.getCharSequence(Notification.EXTRA_TEXT);
            if (preview != null && preview.length() <= 2048)
                decision = Router.classify(preview.toString(), p.getBoolean("school", false));
        } catch (RuntimeException malformedExtras) {
            // Never log notification contents or exception details.
        }
        String key = decision.name();
        SharedPreferences.Editor edit = p.edit().putInt(key, p.getInt(key, 0) + 1);
        if (p.getBoolean("summaries", false) && decision == Router.Decision.DIGEST)
            edit.putInt("pending", p.getInt("pending", 0) + 1);
        edit.apply();
    }

    @Override public void onListenerDisconnected() { seen.clear(); }
}
