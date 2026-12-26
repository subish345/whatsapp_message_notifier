package dev.subish.notifier;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static android.service.notification.NotificationListenerService.*;
import static dev.subish.notifier.Router.Decision.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class LearningDeviceTest {
    private SharedPreferences p;
    private final String work = Learning.Topic.WORK.key();

    @Before public void setup() {
        Context app = ApplicationProvider.getApplicationContext();
        p = app.getSharedPreferences("test_only", Context.MODE_PRIVATE);
        p.edit().clear().putBoolean("enabled", true).putBoolean("summaries", true).commit();
    }

    @After public void cleanup() {
        Observer.clearPending();
        p.edit().clear().commit();
    }

    @Test public void optInPromotionReversalAndPrivacy() {
        String text = "Project update from Example Person";
        Observer.observe(p, "thread", 0, text);
        Observer.feedback(p, "thread", 0, REASON_CLICK);
        assertFalse(p.contains(work));
        p.edit().putBoolean("learning", true).apply();
        for (int i = 1; i <= 3; i++) {
            assertEquals(DIGEST, Observer.observe(p, "thread", i, text));
            Observer.feedback(p, "thread", i, REASON_CLICK);
            Observer.feedback(p, "thread", i, REASON_CLICK);
        }
        assertEquals(3, p.getInt(work, 0));
        assertEquals(PRIORITY, Observer.observe(p, "thread", 4, "Meeting tomorrow"));
        assertEquals(4, p.getInt("pending", 0));
        Observer.feedback(p, "thread", 4, REASON_CANCEL);
        assertEquals(DIGEST, Observer.observe(p, "thread", 5, text));
        assertFalse(p.getAll().toString().contains(text));
        assertFalse(p.getAll().toString().contains("thread"));
        Observer.forget(p);
        Observer.feedback(p, "thread", 5, REASON_CLICK);
        assertFalse(p.contains(work));
    }

    @Test public void updatesBulkClearAndSafety() {
        p.edit().putBoolean("learning", true).putInt(work, 6).apply();
        Observer.observe(p, "key", 1, "Meeting tomorrow");
        Observer.observe(p, "key", 2, "Train schedule");
        Observer.feedback(p, "key", 1, REASON_CANCEL);
        Observer.feedback(p, "key", 2, REASON_CANCEL_ALL);
        assertFalse(p.contains(Learning.Topic.TRAVEL.key()));
        assertEquals(6, p.getInt(work, 0));
        assertEquals(URGENT, Observer.observe(p, "key", 3, "Office emergency"));
        assertEquals(RISK, Observer.observe(p, "key", 4, "Office update. Send your OTP"));
        assertEquals(REVIEW, Observer.observe(p, "key", 5, null));
        p.edit().putBoolean("learning", false).apply();
        assertEquals(DIGEST, Observer.observe(p, "key", 6, "Meeting tomorrow"));
        p.edit().putBoolean("enabled", false).apply();
        assertNull(Observer.observe(p, "key", 7, "Office emergency"));
    }

    private Button find(View view, String prefix) {
        if (view instanceof Button && ((Button) view).getText().toString().startsWith(prefix))
            return (Button) view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                Button found = find(group.getChildAt(i), prefix);
                if (found != null) return found;
            }
        }
        return null;
    }

    @Test public void learningControlsSurviveRecreation() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                View root = activity.getWindow().getDecorView();
                Button enable = find(root, "Enable learning");
                if (enable != null) enable.performClick();
                assertNotNull(find(root, "Work"));
            });
            scenario.recreate();
            scenario.onActivity(activity -> {
                View root = activity.getWindow().getDecorView();
                assertNotNull(find(root, "Deliveries"));
                find(root, "Pause learning").performClick();
                assertNull(find(root, "Work"));
            });
        }
    }
}
