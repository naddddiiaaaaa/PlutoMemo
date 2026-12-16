package com.example.plutomemo.reminder;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class ReminderAlertReceiver extends BroadcastReceiver {

    public static final String CHANNEL = "pluto_reminder_alerts";

    public static void ensureChannel(Context c) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            if (nm.getNotificationChannel(CHANNEL) == null) {
                NotificationChannel channel = new NotificationChannel(CHANNEL, "Reminder alerts", NotificationManager.IMPORTANCE_HIGH);
                channel.enableVibration(true);
                nm.createNotificationChannel(channel);
            }
        }
    }

    public static boolean showNotification(Context c, String id, String title) {
        if (!com.example.plutomemo.login.NotificationPreferencesActivity.alertsEnabled(c))
            return false;

        if (Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            return false;

        NotificationManager nm = c.getSystemService(NotificationManager.class);

        if (!nm.areNotificationsEnabled())
            return false;

        ensureChannel(c);

        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL).getImportance() == NotificationManager.IMPORTANCE_NONE)
            return false;

        Intent open = new Intent(c, ReminderActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent tap = PendingIntent.getActivity(c,0,open,PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder notification = new NotificationCompat.Builder(c,CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("PlutoMemo Reminder")
                .setContentText(title)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setAutoCancel(true).setContentIntent(tap);

        if (Build.VERSION.SDK_INT < 26) notification.setDefaults(android.app.Notification.DEFAULT_SOUND | android.app.Notification.DEFAULT_VIBRATE);
        nm.notify(id,1,notification.build());
        return true;
    }

    // Both the system alarm and the foreground timer use the same delivery record.
    // The scheduled timestamp also allows a reminder edited to a new time to alert again.
    static void deliverOnce(Context c, String uid, String id, String title, long at) {
        if (at <= 0 || uid == null || id == null) return;
        android.content.SharedPreferences sent = c.getSharedPreferences("pluto_alert_sent_" + uid, Context.MODE_PRIVATE);
        if (sent.getLong(id, 0) == at) return;
        if (showNotification(c, id, title)) {
            sent.edit().putLong(id, at).apply();
        }
    }

    private static Intent alarmIntent(Context c, String uid, String id) {
        return new Intent(c, ReminderAlertReceiver.class)
                .setData(Uri.parse("plutomemo://reminders/" + Uri.encode(uid) + "/" + Uri.encode(id)))
                .putExtra("uid", uid).putExtra("id", id);
    }

    public static void cancel(Context c, String uid, String id) {
        PendingIntent p = PendingIntent.getBroadcast(c, 0, alarmIntent(c,uid,id), PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (p != null) { c.getSystemService(AlarmManager.class).cancel(p); p.cancel(); }
    }

    public static void schedule(Context c, String uid, String id, String title, long at) {
        cancel(c,uid,id);

        if (at <= System.currentTimeMillis())
            return;

        PendingIntent p = PendingIntent.getBroadcast(c, 0, alarmIntent(c,uid,id).putExtra("title",title).putExtra("alertAt", at), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager manager = c.getSystemService(AlarmManager.class);

        try {
            if (Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms()) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
                return;
            }
        } catch (SecurityException ignored) { }
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
    }

    @Override public void onReceive(Context c, Intent intent) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null || !user.getUid().equals(intent.getStringExtra("uid")))
            return;

        long at = intent.getLongExtra("alertAt", 0);
        if (at > 0) {
            deliverOnce(c, user.getUid(), intent.getStringExtra("id"), intent.getStringExtra("title"), at);
        } else {
            // Compatibility with pending alarms created by an older app version.
            showNotification(c, intent.getStringExtra("id"), intent.getStringExtra("title"));
        }
    }
}