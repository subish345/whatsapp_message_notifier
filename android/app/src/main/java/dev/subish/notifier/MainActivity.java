package dev.subish.notifier;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public final class MainActivity extends Activity {
    private SharedPreferences prefs;
    private LinearLayout layout;
    private TextView stats;
    private static final int INK = 0xff13362f, GREEN = 0xff00695c;
    private final SharedPreferences.OnSharedPreferenceChangeListener listener = (p, key) -> updateStats();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = Observer.prefs(this);
    }

    @Override public void onResume() {
        super.onResume();
        render();
        prefs.registerOnSharedPreferenceChangeListener(listener);
    }

    @Override public void onPause() {
        prefs.unregisterOnSharedPreferenceChangeListener(listener);
        super.onPause();
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private TextView label(String text, int size, int color) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setPadding(0, dp(8), 0, dp(8));
        t.setLineSpacing(0, 1.15f);
        layout.addView(t);
        return t;
    }

    private void button(String text, View.OnClickListener action) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(text);
        b.setTextColor(0xffffffff);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(GREEN));
        b.setOnClickListener(action);
        layout.addView(b);
    }

    private void updateStats() {
        stats.setText(getString(R.string.counts, prefs.getInt("URGENT", 0),
            prefs.getInt("DIGEST", 0), prefs.getInt("RISK", 0), prefs.getInt("REVIEW", 0)));
    }

    private void summaries(boolean enabled) {
        boolean scheduled = SummaryJob.schedule(this, enabled);
        prefs.edit().putBoolean("summaries", scheduled).apply();
        if (enabled && !scheduled)
            Toast.makeText(this, "Could not schedule summaries", Toast.LENGTH_LONG).show();
    }

    private void render() {
        boolean access = Observer.hasAccess(this);
        boolean enabled = prefs.getBoolean("enabled", false);
        boolean school = prefs.getBoolean("school", false);
        boolean digest = prefs.getBoolean("summaries", false);
        if (enabled && access && digest) summaries(true);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xfff3f8f5);
        layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(24), dp(42), dp(24), dp(48));
        scroll.addView(layout);
        if (Build.VERSION.SDK_INT >= 35) {
            scroll.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets bars = insets.getInsets(android.view.WindowInsets.Type.systemBars()
                    | android.view.WindowInsets.Type.displayCutout());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return insets;
            });
        }
        label("NOTICE    /    ON DEVICE", 13, GREEN).setLetterSpacing(0.12f);
        label("Your previews", 32, INK).setTypeface(Typeface.DEFAULT_BOLD);
        label(!enabled ? "Paused" : access ? "Observation enabled" : "Waiting for notification access", 17, GREEN);
        stats = label("", 21, INK);
        updateStats();
        label("Counts reflect preview events. Updates can repeat. WhatsApp alerts stay unchanged.", 15, INK);
        label("Android grants access to all notifications. Notice checks the app first, reads only WhatsApp and WhatsApp Business message previews, and saves only counts and settings on this device.", 16, INK);
        button(enabled ? "Pause observation" : "Enable observation", v -> {
            prefs.edit().putBoolean("enabled", !enabled).apply();
            if (enabled) summaries(false);
            render();
        });
        button("Manage notification access", v -> {
            try { startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); }
            catch (android.content.ActivityNotFoundException unavailable) {
                Toast.makeText(this, "Open notification access in Android Settings", Toast.LENGTH_LONG).show();
            }
        });
        button(school ? "Turn off school priority" : "Prioritize exam and class changes", v -> {
            prefs.edit().putBoolean("school", !school).apply();
            render();
        });
        if (enabled && access) {
            label("Optional hourly count summaries pause from 10 pm to 7 am. Android may delay delivery.", 15, INK);
            button(digest ? "Stop summaries" : "Enable summaries", v -> {
                if (!digest && Build.VERSION.SDK_INT >= 33 &&
                        checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 1);
                    return;
                }
                summaries(!digest);
                render();
            });
        }
        button("Clear counts and reset preferences", v -> {
            summaries(false);
            prefs.edit().clear().apply();
            render();
        });
        setContentView(scroll);
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code == 1 && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED)
            summaries(true);
        render();
    }
}
