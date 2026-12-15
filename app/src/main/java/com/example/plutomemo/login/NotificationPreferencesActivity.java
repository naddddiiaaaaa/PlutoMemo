package com.example.plutomemo.login;

import android.app.AlarmManager;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.ArrayAdapter;
import android.widget.AdapterView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.example.plutomemo.R;
import com.example.plutomemo.reminder.ReminderAlertReceiver;

public class NotificationPreferencesActivity extends AppCompatActivity {

    private static final String[] LABELS = {"No reminder", "On time", "5 minutes before", "30 minutes before", "1 hour before", "1 day before"};

    private static SharedPreferences prefs(Context c) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        return c.getSharedPreferences("pluto_notifications_" + (user == null ? "guest" : user.getUid()), Context.MODE_PRIVATE);
    }

    public static boolean alertsEnabled(Context c) { return prefs(c).getBoolean("enabled", true); }

    public static int defaultAlertIndex(Context c) {
        int index = prefs(c).getInt("default_alert", 1);
        return index >= 0 && index < LABELS.length ? index : 1;
    }

    @Override protected void onCreate(Bundle state) {
        ThemeManager.apply(this);
        super.onCreate(state);

        setContentView(R.layout.activity_notification_preferences);
        View root = findViewById(R.id.notificationPrefsRoot);

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        ViewCompat.requestApplyInsets(root);
        ReminderAlertReceiver.ensureChannel(this);
        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        SwitchMaterial enabled = findViewById(R.id.reminderAlertsSwitch);

        enabled.setChecked(alertsEnabled(this));
        enabled.setOnCheckedChangeListener((v, checked) -> prefs(this).edit().putBoolean("enabled", checked).apply());

        Spinner spinner = findViewById(R.id.defaultReminderAlert);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, LABELS);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);

        spinner.setAdapter(adapter);
        spinner.setSelection(defaultAlertIndex(this));

        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) { prefs(NotificationPreferencesActivity.this).edit().putInt("default_alert", position).apply(); }
            public void onNothingSelected(AdapterView<?> parent) { }
        });

        findViewById(R.id.notificationSoundCard).setOnClickListener(v -> openNotificationSettings(true));
        findViewById(R.id.notificationPermissionCard).setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 101);
            } else openNotificationSettings(false);
        });

        findViewById(R.id.alarmPermissionCard).setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 31) openSettings(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName())));
            else Toast.makeText(this, "No special alarm permission required on this Android version.", Toast.LENGTH_LONG).show();
        });
        findViewById(R.id.testNotificationButton).setOnClickListener(v -> {
            boolean sent = ReminderAlertReceiver.showNotification(this, "preferences_test", "Your reminder notifications are working!");
            Toast.makeText(this, sent ? "Test notification sent. Check your notification panel." : "Enable reminder alerts and notification permission first.", Toast.LENGTH_LONG).show();
        });
    }

    private void openNotificationSettings(boolean channel) {
        Intent intent;
        if (Build.VERSION.SDK_INT >= 26) {
            intent = new Intent(channel ? Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS : Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            intent.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            if (channel) intent.putExtra(Settings.EXTRA_CHANNEL_ID, ReminderAlertReceiver.CHANNEL);
        } else intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()));
        openSettings(intent);
    }

    private void openSettings(Intent intent) {
        try { startActivity(intent); }
        catch (android.content.ActivityNotFoundException e) { Toast.makeText(this, "Open phone Settings to change this preference.", Toast.LENGTH_LONG).show(); }
    }

    @Override protected void onResume() {
        super.onResume();
        NotificationManager nm = getSystemService(NotificationManager.class);
        boolean allowed = nm.areNotificationsEnabled();

        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(ReminderAlertReceiver.CHANNEL) != null) allowed &= nm.getNotificationChannel(ReminderAlertReceiver.CHANNEL).getImportance() != NotificationManager.IMPORTANCE_NONE;
        ((TextView)findViewById(R.id.notificationPermissionStatus)).setText(allowed ? "Allowed" : "Disabled — tap to manage");

        boolean exact = Build.VERSION.SDK_INT < 31 || getSystemService(AlarmManager.class).canScheduleExactAlarms();
        ((TextView)findViewById(R.id.alarmPermissionStatus)).setText(exact ? "Allowed" : "Not allowed — alerts may be delayed");
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == 101 && results.length > 0 && results[0] != android.content.pm.PackageManager.PERMISSION_GRANTED) openNotificationSettings(false);
    }
}
