package com.example.plutomemo.reminder;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import com.example.plutomemo.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.DocumentSnapshot;

public final class ReminderPopup {
    private ReminderPopup() {}
    static int color(Context c, int attr) { TypedValue v = new TypedValue(); c.getTheme().resolveAttribute(attr, v, true); return v.data; }
    static int dp(Context c, int n) { return Math.round(n * c.getResources().getDisplayMetrics().density); }
    static String str(DocumentSnapshot d, String key) { String s = d.getString(key); return s == null ? "" : s; }
    static long millis(Object raw) {
        if (raw instanceof com.google.firebase.Timestamp) return ((com.google.firebase.Timestamp)raw).toDate().getTime();
        if (raw instanceof java.util.Date) return ((java.util.Date)raw).getTime();
        return raw instanceof Number ? ((Number)raw).longValue() : 0;
    }
    static long alertAt(DocumentSnapshot d) {
        Long m = d.getLong("alertMinutes");
        if (m == null || m < 0) return 0;
        long due = millis(d.get("dueAt"));
        return due > 0 ? due - m * 60000L : millis(d.get("reminderDateTime"));
    }
    private static TextView label(Activity a, LinearLayout box, String value, int size, int attr, boolean bold) {
        TextView t = new TextView(a); t.setText(value); t.setTextSize(size); t.setTextColor(color(a,attr));
        t.setGravity(Gravity.CENTER); t.setPadding(0,dp(a,5),0,dp(a,5));
        if (bold) t.setTypeface(null, Typeface.BOLD); box.addView(t); return t;
    }
    public static AlertDialog showDetails(Activity a, DocumentSnapshot d, boolean due, Runnable dismissed) {
        boolean done = Boolean.TRUE.equals(d.getBoolean("isCompleted"));
        LinearLayout box = new LinearLayout(a); box.setOrientation(LinearLayout.VERTICAL); box.setGravity(Gravity.CENTER);
        box.setPadding(dp(a,24),dp(a,20),dp(a,24),dp(a,12));
        TextView icon = label(a,box,done ? "✓" : "♡",32,R.attr.plutoPrimary,true);
        GradientDrawable circle = new GradientDrawable(); circle.setColor(color(a,R.attr.plutoAccent2)); circle.setCornerRadius(dp(a,32));
        icon.setBackground(circle); icon.setLayoutParams(new LinearLayout.LayoutParams(dp(a,64),dp(a,64)));
        label(a,box,done ? "All done!" : due ? "A little reminder for you" : "Reminder details",20,R.attr.plutoText,true);
        label(a,box,str(d,"title"),18,R.attr.plutoPrimary,true);
        label(a,box,str(d,"date") + "  •  " + str(d,"time"),14,R.attr.plutoTextSecondary,false);
        label(a,box,str(d,"category"),13,R.attr.plutoTextSecondary,false);
        if (!str(d,"description").isEmpty()) label(a,box,str(d,"description"),15,R.attr.plutoText,false);
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(a).setView(box).setNegativeButton("Close",null);
        if (!done) builder.setPositiveButton("Mark as done",null);
        AlertDialog dialog = builder.create();
        dialog.setOnDismissListener(v -> dismissed.run());
        dialog.show();
        if (!done) dialog.getButton(-1).setOnClickListener(v -> {
            v.setEnabled(false);
            d.getReference().update("isCompleted",true).addOnSuccessListener(unused -> {
                String uid = d.getReference().getParent().getParent().getId();
                ReminderAlertReceiver.cancel(a,uid,d.getId());
                a.getSystemService(NotificationManager.class).cancel(d.getId(),1);
                dialog.dismiss();
                Toast.makeText(a,"Marked as done! ♡",Toast.LENGTH_SHORT).show();
            }).addOnFailureListener(err -> { v.setEnabled(true); Toast.makeText(a,"Could not update reminder: " + err.getMessage(),Toast.LENGTH_LONG).show(); });
        });
        return dialog;
    }
}
