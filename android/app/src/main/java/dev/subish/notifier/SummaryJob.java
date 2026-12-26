package dev.subish.notifier;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import java.time.LocalTime;

public final class SummaryJob extends JobService {
    private static final int ID = 17;
    private static final String CHANNEL = "digest";

    static boolean schedule(Context context, boolean enable) {
        JobScheduler scheduler = context.getSystemService(JobScheduler.class);
        if (!enable) {
            scheduler.cancel(ID);
            context.getSystemService(NotificationManager.class).cancel(ID);
            Observer.prefs(context).edit().remove("pending").apply();
            return false;
        }
        if (scheduler.getPendingJob(ID) != null) return true;
        return scheduler.schedule(new JobInfo.Builder(ID, new ComponentName(context, SummaryJob.class))
            .setPeriodic(3600000L).build()) == JobScheduler.RESULT_SUCCESS;
    }

    @Override public boolean onStartJob(JobParameters params) {
        SharedPreferences p = Observer.prefs(this);
        int count = p.getInt("pending", 0);
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (count == 0 || !p.getBoolean("enabled", false) || !p.getBoolean("summaries", false)
                || Router.quiet(LocalTime.now().getHour()) || !nm.areNotificationsEnabled()
                || !Observer.hasAccess(this))
            return false;
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Hourly digest",
            NotificationManager.IMPORTANCE_LOW));
        if (nm.getNotificationChannel(CHANNEL).getImportance() == NotificationManager.IMPORTANCE_NONE)
            return false;
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class),
            PendingIntent.FLAG_IMMUTABLE);
        try {
            nm.notify(ID, new Notification.Builder(this, CHANNEL)
                .setSmallIcon(dev.subish.notifier.R.drawable.ic_notice)
                .setVisibility(Notification.VISIBILITY_SECRET)
                .setContentTitle("Notice digest").setContentText("Previews for later review · " + count)
                .setContentIntent(open).setAutoCancel(true).build());
            p.edit().remove("pending").apply();
        } catch (SecurityException revoked) {
            // Permission changed while the job was running. Keep the pending count.
        }
        return false;
    }

    @Override public boolean onStopJob(JobParameters params) { return false; }
}
