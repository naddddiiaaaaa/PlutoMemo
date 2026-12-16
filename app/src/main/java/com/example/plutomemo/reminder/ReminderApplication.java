package com.example.plutomemo.reminder;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.content.SharedPreferences;
import androidx.appcompat.app.AlertDialog;
import com.example.plutomemo.login.NotificationPreferencesActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.DocumentChange;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Displays due reminders only while a signed-in app screen is visible. */
public class ReminderApplication extends Application implements Application.ActivityLifecycleCallbacks {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<DocumentSnapshot> reminders = new ArrayList<>();
    private Activity active;
    private AlertDialog popup;
    private ListenerRegistration listener;
    private String uid;
    private int popupGeneration;
    private static final long RECENT_ALERT_MS = 60_000L;
    private final Runnable tick = new Runnable() {
        @Override public void run() { check(); if (active != null) handler.postDelayed(this,1000); }
    };
    @Override public void onCreate() { super.onCreate(); registerActivityLifecycleCallbacks(this); }
    private boolean eligible(Activity a) {
        String name = a.getClass().getSimpleName();
        return !name.equals("MainActivity") && !name.equals("LoginActivity") && !name.equals("SignUpActivity");
    }
    @Override public void onActivityResumed(Activity a) {
        if (!eligible(a) || FirebaseAuth.getInstance().getCurrentUser() == null) return;
        active = a;
        String current = FirebaseAuth.getInstance().getCurrentUser().getUid();
        if (!current.equals(uid) || listener == null) {
            stopListener(); uid = current;
            listener = FirebaseFirestore.getInstance().collection("users").document(current).collection("reminders")
                    .whereEqualTo("isCompleted",false).addSnapshotListener((snapshot,error) -> {
                        if (!current.equals(uid) || error != null || snapshot == null) return;
                        reminders.clear(); reminders.addAll(snapshot.getDocuments());
                        // The initial snapshot contains all current reminders, so this also
                        // re-arms future alarms when returning from exact-alarm settings.
                        long now = System.currentTimeMillis();
                        for (DocumentChange change : snapshot.getDocumentChanges()) {
                            DocumentSnapshot d = change.getDocument();
                            long at = ReminderPopup.alertAt(d);
                            if (change.getType() == DocumentChange.Type.REMOVED || at <= 0) {
                                ReminderAlertReceiver.cancel(this, current, d.getId());
                            } else if (at > now) {
                                ReminderAlertReceiver.schedule(this, current, d.getId(), ReminderPopup.str(d, "title"), at);
                            }
                        }
                        check();
                    });
        }
        handler.removeCallbacks(tick); handler.post(tick);
    }
    private void stopListener() { if (listener != null) listener.remove(); listener = null; reminders.clear(); uid = null; }
    private void check() {
        if (active == null || active.isFinishing() || active.isDestroyed() || uid == null ||
                FirebaseAuth.getInstance().getCurrentUser() == null || !uid.equals(FirebaseAuth.getInstance().getCurrentUser().getUid()) ||
                !NotificationPreferencesActivity.alertsEnabled(active)) return;
        SharedPreferences prefs = getSharedPreferences("pluto_popup_" + uid, MODE_PRIVATE);
        long now = System.currentTimeMillis();
        // Foreground delivery is independent of AlarmManager batching. Ignore old
        // reminders here so reopening the app will not send a backlog of notifications.
        for (DocumentSnapshot d : reminders) {
            long at = ReminderPopup.alertAt(d);
            if (at > 0 && at <= now && now - at < RECENT_ALERT_MS && !Boolean.TRUE.equals(d.getBoolean("isCompleted"))) {
                ReminderAlertReceiver.deliverOnce(this, uid, d.getId(), ReminderPopup.str(d, "title"), at);
            }
        }
        if (popup != null) return;
        List<DocumentSnapshot> sorted = new ArrayList<>(reminders);
        sorted.sort(Comparator.comparingLong(ReminderPopup::alertAt));
        for (DocumentSnapshot d : sorted) {
            long at = ReminderPopup.alertAt(d);
            if (at <= 0 || at > now || prefs.getLong(d.getId(),0) == at || Boolean.TRUE.equals(d.getBoolean("isCompleted"))) continue;
            final int generation = ++popupGeneration;
            popup = ReminderPopup.showDetails(active,d,true,() -> {
                if (popupGeneration == generation) popup = null;
            });
            prefs.edit().putLong(d.getId(),at).apply();
            break;
        }
    }
    @Override public void onActivityPaused(Activity a) {
        if (active != a) return;
        active = null; handler.removeCallbacks(tick);
        popupGeneration++; if (popup != null) popup.dismiss(); popup = null;
        stopListener();
    }
    @Override public void onActivityCreated(Activity a, Bundle b) {}
    @Override public void onActivityStarted(Activity a) {}
    @Override public void onActivityStopped(Activity a) {}
    @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
    @Override public void onActivityDestroyed(Activity a) {}
}
