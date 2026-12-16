package com.example.plutomemo.reminder;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.plutomemo.R;
import com.example.plutomemo.login.LoginActivity;
import com.example.plutomemo.login.ThemeManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.*;

import java.text.SimpleDateFormat;
import java.util.*;

public class ReminderActivity extends AppCompatActivity {

    private static final String[] ALERT_LABELS = {"No reminder", "On time", "5 minutes before", "30 minutes before", "1 hour before", "1 day before"};

    private static final int[] ALERT_MINUTES = {-1, 0, 5, 30, 60, 1440};

    private int alertIndex(DocumentSnapshot e) {
        if (e == null) return com.example.plutomemo.login.NotificationPreferencesActivity.defaultAlertIndex(this);
        Long value = e.getLong("alertMinutes");

        if (value != null) for (int i=0;i<ALERT_MINUTES.length;i++) if (value == ALERT_MINUTES[i]) return i;
        return 0;
    }

    private void syncAlert(DocumentSnapshot e, boolean completed) {
        Long minutes = e.getLong("alertMinutes");
        Object rawDue = e.get("dueAt");
        long due = rawDue instanceof Number ? ((Number) rawDue).longValue() : rawDue instanceof com.google.firebase.Timestamp ? ((com.google.firebase.Timestamp) rawDue).toDate().getTime() : 0;
        String uid = ref.getParent().getId();
        ReminderAlertReceiver.cancel(this, uid, e.getId());

        if (!completed && minutes != null && minutes >= 0 && due > 0) {
            ReminderAlertReceiver.schedule(this, uid, e.getId(), str(e,"title"), due - minutes * 60000L);
        }
    }

    private void requestAlerts() {
        if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 101);
            return;
        }

        offerExactAlarm();
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if
        (code == 101 && results.length > 0 && results[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) offerExactAlarm();
        else if
        (code == 101) Toast.makeText(this, "Notifications disabled. Enable them in phone Settings.", Toast.LENGTH_LONG).show();
    }

    private void offerExactAlarm() {
        if (android.os.Build.VERSION.SDK_INT >= 31 && !getSystemService(android.app.AlarmManager.class).canScheduleExactAlarms()) {
            new MaterialAlertDialogBuilder(this).setTitle("Allow precise reminders?")
                    .setMessage("Enable Alarms & reminders for alerts at the selected time. Otherwise Android may delay them.")
                    .setNegativeButton("Later", null).setPositiveButton("Settings", (d,w) -> {
                        try { startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.parse("package:" + getPackageName()))); }
                        catch (android.content.ActivityNotFoundException ignored) { }
                    }).show();
        }
    }

    private Calendar selected = Calendar.getInstance();

    private Calendar month = Calendar.getInstance();

    private final List<DocumentSnapshot> events = new ArrayList<>();

    private CollectionReference ref;

    private ListenerRegistration listener;

    private LinearLayout days, eventList;

    private TextView monthTitle, dateTitle, status;

    private boolean loaded;

    private String appliedTheme;

    @Override protected void onCreate(Bundle state) {
        ThemeManager.apply(this);
        super.onCreate(state);
        appliedTheme = ThemeManager.getSaved(this);
        setContentView(R.layout.activity_reminder);
        com.example.plutomemo.login.BottomNavigation.bind(this, 2, true);

        if (state != null) {
            selected.setTimeInMillis(state.getLong("selected", selected.getTimeInMillis()));
            month.setTimeInMillis(state.getLong("month", selected.getTimeInMillis()));

        }
        month.set(Calendar.DAY_OF_MONTH, 1);
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            startActivity(new Intent(this, LoginActivity.class)); finish(); return;
        }

        ref = FirebaseFirestore.getInstance().collection("users").document(user.getUid()).collection("reminders");
        days = findViewById(R.id.reminderDays);
        eventList = findViewById(R.id.reminderEvents);
        monthTitle = findViewById(R.id.reminderMonth);
        monthTitle.setOnClickListener(v -> chooseMonth());
        dateTitle = findViewById(R.id.reminderDate);
        status = findViewById(R.id.reminderStatus);

        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        findViewById(R.id.reminderPrev).setOnClickListener(v -> changeMonth(-1));
        findViewById(R.id.reminderNext).setOnClickListener(v -> changeMonth(1));
        findViewById(R.id.reminderToday).setOnClickListener(v -> {
            selected = Calendar.getInstance(); month = (Calendar) selected.clone();
            month.set(Calendar.DAY_OF_MONTH, 1); render();
        });
        findViewById(R.id.reminderAdd).setOnClickListener(v -> edit(null));
        render();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putLong("selected", selected.getTimeInMillis()); out.putLong("month", month.getTimeInMillis());
        super.onSaveInstanceState(out);
    }

    @Override protected void onStart() {
        super.onStart();

        if (ref == null)
            return;

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null || !user.getUid().equals(ref.getParent().getId())) { finish();
            return;
        }

        if (!appliedTheme.equals(ThemeManager.getSaved(this))) { recreate();
            return;
        }

        listener = ref.addSnapshotListener(this, (snapshot, error) -> {
            if (error != null) { status.setText("Could not load reminders. Check connection and Firebase rules.");
                return;
            }

            if (snapshot == null)
                return;

            loaded = true; events.clear(); events.addAll(snapshot.getDocuments());
            status.setText(snapshot.getMetadata().isFromCache() ? "Showing cached events" : "");
            render();
        });
    }

    @Override protected void onStop() {
        if (listener != null) { listener.remove(); listener = null; }
        super.onStop();
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private int color(int attr) { TypedValue v = new TypedValue(); getTheme().resolveAttribute(attr, v, true); return v.data; }

    private String format(Calendar c, String pattern) { return new SimpleDateFormat(pattern, Locale.US).format(c.getTime()); }

    private String key(Calendar c) { return format(c, "yyyy-MM-dd"); }

    private String str(DocumentSnapshot d, String field) { String s = d.getString(field); return s == null ? "" : s; }

    private void changeMonth(int delta) {
        month.add(Calendar.MONTH, delta); selected = (Calendar) month.clone(); render();
    }

    private void chooseMonth() {
        LinearLayout form = new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(24), dp(12), dp(24), dp(12));
        String[] months = new java.text.DateFormatSymbols(Locale.US).getMonths();
        Spinner picker = options(form, "Month", Arrays.copyOf(months, 12), months[month.get(Calendar.MONTH)]);
        EditText year = input(form, "Year", String.valueOf(month.get(Calendar.YEAR)));
        year.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Choose month & year").setView(form).setNegativeButton("Cancel", null).setPositiveButton("Go", null).create();
        dialog.setOnShowListener(v -> dialog.getButton(-1).setOnClickListener(b -> {
            int y; try { y = Integer.parseInt(year.getText().toString()); } catch (Exception ex) { y = 0; }
            if (y < 1900 || y > 2100) { year.setError("Enter a year from 1900 to 2100"); return; }
            month.set(Calendar.DAY_OF_MONTH, 1); month.set(Calendar.YEAR, y); month.set(Calendar.MONTH, picker.getSelectedItemPosition());
            selected = (Calendar) month.clone(); render(); dialog.dismiss();
        })); dialog.show();
    }

    private TextView text(String value, int size, int attr) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color(attr)); return t;
    }

    private GradientDrawable rounded(int attr, int radius) {
        GradientDrawable bg = new GradientDrawable(); bg.setColor(color(attr)); bg.setCornerRadius(dp(radius)); return bg;
    }

    private void render() {
        monthTitle.setText(format(month, "MMMM yyyy") + " ▾");
        dateTitle.setText(format(selected, "EEEE, d MMMM yyyy"));
        Set<String> marked = new HashSet<>();

        for (DocumentSnapshot e : events) marked.add(str(e, "date"));

        days.removeAllViews();
        int offset = (month.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        int count = month.getActualMaximum(Calendar.DAY_OF_MONTH);

        for (int week = 0; week < (offset + count + 6) / 7; week++) {
            LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);

            for (int col = 0; col < 7; col++) {
                int day = week * 7 + col - offset + 1;
                TextView cell = text("", 14, R.attr.plutoText);
                cell.setGravity(Gravity.CENTER); cell.setMinHeight(dp(48));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48), 1); lp.setMargins(dp(2),dp(2),dp(2),dp(2));
                row.addView(cell, lp);

                if (day < 1 || day > count)
                    continue;

                Calendar date = (Calendar) month.clone(); date.set(Calendar.DAY_OF_MONTH, day);
                boolean has = marked.contains(key(date));
                cell.setText(day + (has ? "\n•" : ""));
                cell.setContentDescription(format(date, "d MMMM yyyy") + (has ? ", has events" : ""));

                if
                (key(date).equals(key(selected))) { cell.setBackground(rounded(R.attr.plutoPrimary, 12)); cell.setTextColor(color(R.attr.plutoCard)); cell.setTypeface(null, Typeface.BOLD); }
                else if
                (key(date).equals(key(Calendar.getInstance()))) cell.setBackground(rounded(R.attr.plutoAccent2, 12));

                cell.setOnClickListener(v -> { selected = (Calendar) date.clone(); render(); });
                cell.setOnLongClickListener(v -> { selected = (Calendar) date.clone(); render(); edit(null); return true; });
            }
            days.addView(row);
        }

        eventList.removeAllViews();
        List<DocumentSnapshot> visible = new ArrayList<>();

        for (DocumentSnapshot e : events) if (key(selected).equals(str(e,"date"))) visible.add(e);
        visible.sort(Comparator.comparing(e -> str(e,"time")));

        if (visible.isEmpty()) {
            TextView empty = text(loaded ? "No events on this date. Tap + Add event to plan something." : "Loading events…", 14, R.attr.plutoTextSecondary);
            empty.setPadding(dp(16),dp(18),dp(16),dp(18)); eventList.addView(empty); return;
        }

        for (DocumentSnapshot e : visible) {
            LinearLayout card = new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL); card.setPadding(dp(16),dp(12),dp(16),dp(12)); card.setBackgroundResource(R.drawable.bg_card);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1,-2); lp.bottomMargin=dp(10); eventList.addView(card,lp);

            boolean completed = Boolean.TRUE.equals(e.getBoolean("isCompleted"));
            LinearLayout header = new LinearLayout(this);
            header.setGravity(Gravity.CENTER_VERTICAL);
            TextView heading = text(str(e,"title"), 17, R.attr.plutoText);
            heading.setTypeface(null, Typeface.BOLD);
            if (completed) {
                heading.setPaintFlags(heading.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
                heading.setTextColor(color(R.attr.plutoTextSecondary));
                GradientDrawable muted = new GradientDrawable();
                muted.setCornerRadius(dp(20));
                muted.setColor(androidx.core.graphics.ColorUtils.blendARGB(color(R.attr.plutoCard), color(R.attr.plutoTextSecondary), 0.07f));
                muted.setStroke(dp(1), color(R.attr.plutoBorder));
                card.setBackground(muted);
            }
            header.addView(heading, new LinearLayout.LayoutParams(0, -2, 1f));
            boolean dark = androidx.core.graphics.ColorUtils.calculateLuminance(color(R.attr.plutoCard)) < 0.4;
            TextView state = text(completed ? "✓ Completed" : "◷ Pending", 12, R.attr.plutoText);
            state.setTypeface(null, Typeface.BOLD);
            state.setTextColor(android.graphics.Color.parseColor(completed ? (dark ? "#B6E6C4" : "#356748") : (dark ? "#FFE0A3" : "#805515")));
            GradientDrawable pill = new GradientDrawable();
            pill.setCornerRadius(dp(24));
            pill.setColor(android.graphics.Color.parseColor(completed ? (dark ? "#254735" : "#E3F2E6") : (dark ? "#503C20" : "#FDF0DC")));
            state.setBackground(pill);
            state.setPadding(dp(10), dp(6), dp(10), dp(6));
            LinearLayout.LayoutParams stateParams = new LinearLayout.LayoutParams(-2, -2);
            stateParams.setMarginStart(dp(8));
            header.addView(state, stateParams);
            card.addView(header);
            card.setOnClickListener(v -> ReminderPopup.showDetails(this, e, false, () -> {}));
            card.setFocusable(true);

            TextView detail = text(str(e,"time") + "  •  " + str(e,"category") + "  •  " + ALERT_LABELS[alertIndex(e)], 13, R.attr.plutoTextSecondary); card.addView(detail);

            if (!str(e,"description").isEmpty()) card.addView(text(str(e,"description"),14,R.attr.plutoText));

            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            actions.setGravity(Gravity.END);

            // Edit button
            Button edit = new com.google.android.material.button.MaterialButton(this);

            edit.setText("Edit");
            edit.setOnClickListener(v -> edit(e));

            // Delete button
            Button del = new com.google.android.material.button.MaterialButton(this);

            del.setText("Delete");

            del.setOnClickListener(v -> {
                new MaterialAlertDialogBuilder(this)
                        .setTitle("Delete event?")
                        .setMessage(str(e, "title"))
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Delete", (d, w) -> {
                            ref.document(e.getId())
                                    .delete()
                                    .addOnSuccessListener(unused -> {
                                        ReminderAlertReceiver.cancel(
                                                this,
                                                ref.getParent().getId(),
                                                e.getId()
                                        );
                                    })
                                    .addOnFailureListener(this::fail);
                        })
                        .show();
            });

            // Add buttons to layout
            actions.addView(edit);
            actions.addView(del);
            card.addView(actions);

        }
    }

    private void fail(Exception e) { Toast.makeText(this, "Could not save change: " + e.getMessage(), Toast.LENGTH_LONG).show(); }

    private EditText input(LinearLayout form, String hint, String value) {
        EditText e = new EditText(this); e.setHint(hint); e.setText(value); e.setTextColor(color(R.attr.plutoText)); form.addView(e); return e;
    }

    private Spinner options(LinearLayout form, String label, String[] values, String current) {
        form.addView(text(label,13,R.attr.plutoTextSecondary)); Spinner s = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item); s.setAdapter(adapter);
        int i = Arrays.asList(values).indexOf(current); s.setSelection(Math.max(0,i)); form.addView(s); return s;
    }

    private void edit(DocumentSnapshot existing) {
        Calendar eventDate = (Calendar) selected.clone(); eventDate.set(Calendar.HOUR_OF_DAY,9); eventDate.set(Calendar.MINUTE,0); eventDate.set(Calendar.SECOND,0); eventDate.set(Calendar.MILLISECOND,0);

        if (existing == null && key(eventDate).equals(key(Calendar.getInstance()))) {
            Calendar next = Calendar.getInstance();
            next.add(Calendar.MINUTE, 10);
            next.set(Calendar.SECOND, 0);
            next.set(Calendar.MILLISECOND, 0);
            if (key(next).equals(key(selected))) eventDate.setTimeInMillis(next.getTimeInMillis());
            else { eventDate.set(Calendar.HOUR_OF_DAY, 23); eventDate.set(Calendar.MINUTE, 59); }
        }

        if (existing != null) {
            try {
                Date parsed = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).parse(str(existing,"date")+" "+str(existing,"time"));

                if (parsed != null) eventDate.setTime(parsed);
            } catch (Exception ignored) {
            }
        }

        LinearLayout form = new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL); form.setPadding(dp(24),dp(8),dp(24),dp(8));
        ScrollView scroll = new ScrollView(this); scroll.addView(form);

        EditText title = input(form,"Event title",existing==null?"":str(existing,"title")); title.setSingleLine(true); title.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(60)});
        EditText description = input(form,"Description (optional)",existing==null?"":str(existing,"description")); description.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(200)});

        String[] categories = {"Personal","Study","Assignment","Appointment","Other"};
        String currentCategory = existing == null ? "Personal" : str(existing,"category");
        boolean custom = !Arrays.asList(categories).contains(currentCategory);
        Spinner category = options(form,"Category",categories,custom ? "Other" : currentCategory);
        EditText customCategory = input(form,"Enter your category",custom ? currentCategory : "");
        customCategory.setSingleLine(true);
        customCategory.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(40)});
        customCategory.setVisibility(category.getSelectedItemPosition() == 4 ? View.VISIBLE : View.GONE);
        category.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) { customCategory.setVisibility(position == 4 ? View.VISIBLE : View.GONE); }
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        Spinner alert = options(form,"Reminder Alert",ALERT_LABELS,ALERT_LABELS[alertIndex(existing)]);

        Button date = new Button(this); date.setText(format(eventDate,"d MMM yyyy")); form.addView(date);
        date.setOnClickListener(v -> new DatePickerDialog(this,(p,y,m,d)->{ eventDate.set(y,m,d); date.setText(format(eventDate,"d MMM yyyy")); },eventDate.get(Calendar.YEAR),eventDate.get(Calendar.MONTH),eventDate.get(Calendar.DAY_OF_MONTH)).show());
        Button time = new Button(this); time.setText(format(eventDate,"HH:mm")); form.addView(time);

        time.setOnClickListener(v -> {

            boolean isDark = androidx.core.graphics.ColorUtils
                    .calculateLuminance(color(R.attr.plutoCard)) < 0.4;

            int clockTheme = isDark
                    ? R.style.PlutoClockDark
                    : R.style.PlutoClockLight;

            TimePickerDialog timePicker = new TimePickerDialog(
                    this,
                    clockTheme,
                    (picker, hour, minute) -> {

                        eventDate.set(Calendar.HOUR_OF_DAY, hour);
                        eventDate.set(Calendar.MINUTE, minute);
                        eventDate.set(Calendar.SECOND, 0);
                        eventDate.set(Calendar.MILLISECOND, 0);

                        time.setText(format(eventDate, "HH:mm"));

                    },
                    eventDate.get(Calendar.HOUR_OF_DAY),
                    eventDate.get(Calendar.MINUTE),
                    true
            );

            timePicker.show();

            timePicker.getButton(TimePickerDialog.BUTTON_POSITIVE)
                    .setTextColor(color(R.attr.plutoPrimary));

            timePicker.getButton(TimePickerDialog.BUTTON_NEGATIVE)
                    .setTextColor(color(R.attr.plutoTextSecondary));

        });

        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this).setTitle(existing==null?"Add event":"Edit event").setView(scroll).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();

        dialog.setOnShowListener(v -> dialog.getButton(-1).setOnClickListener(b -> {
            String name = title.getText().toString().trim(); if (name.isEmpty()) { title.setError("Enter an event title"); return; }
            String categoryValue = category.getSelectedItemPosition() == 4 ? customCategory.getText().toString().trim() : category.getSelectedItem().toString();
            if (categoryValue.isEmpty()) { customCategory.setError("Enter a category"); return; }
            int minutes = ALERT_MINUTES[alert.getSelectedItemPosition()];
            eventDate.set(Calendar.SECOND, 0);
            eventDate.set(Calendar.MILLISECOND, 0);
            long alertAt = eventDate.getTimeInMillis() - minutes * 60000L;

            if (minutes >= 0 && alertAt <= System.currentTimeMillis()) {
                new MaterialAlertDialogBuilder(this)
                        .setTitle("Reminder time has passed")
                        .setMessage("Choose a later alert time, or save this event without a notification.")
                        .setNegativeButton("Change alert time", null)
                        .setPositiveButton("Save without notification", (warning, which) -> {
                            alert.setSelection(0);
                            dialog.getButton(-1).performClick();
                        })
                        .show();
                return;
            }

            Map<String,Object> data = new HashMap<>(); data.put("title",name); data.put("description",description.getText().toString().trim()); data.put("date",key(eventDate)); data.put("time",format(eventDate,"HH:mm")); data.put("category",categoryValue); data.put("priority",FieldValue.delete()); data.put("alertMinutes",minutes); data.put("notification",minutes >= 0); data.put("reminderDateTime",minutes >= 0 ? new Date(alertAt) : null); data.put("dueAt",eventDate.getTime()); data.put("updatedAt",FieldValue.serverTimestamp());
            if (existing==null) { data.put("isCompleted",false); data.put("createdAt",FieldValue.serverTimestamp()); }
            DocumentReference doc = existing==null?ref.document():ref.document(existing.getId());
            b.setEnabled(false);

            doc.set(data, SetOptions.merge()).addOnSuccessListener(unused -> {
                String uid = ref.getParent().getId();
                ReminderAlertReceiver.cancel(this, uid, doc.getId());
                if (minutes >= 0 && (existing == null || !Boolean.TRUE.equals(existing.getBoolean("isCompleted")))) {
                    ReminderAlertReceiver.schedule(this, uid, doc.getId(), name, alertAt);
                    requestAlerts();
                }
                selected=(Calendar)eventDate.clone(); month=(Calendar)selected.clone(); month.set(Calendar.DAY_OF_MONTH,1); render(); dialog.dismiss();
                Toast.makeText(this, "Event saved successfully!", Toast.LENGTH_SHORT).show();
            }).addOnFailureListener(e -> {
                b.setEnabled(true);
                Toast.makeText(this, "Save failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
            });
        }));

        dialog.show();

        dialog.getButton(
                androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE
        ).setTextColor(color(R.attr.plutoPrimary));

        dialog.getButton(
                androidx.appcompat.app.AlertDialog.BUTTON_NEGATIVE
        ).setTextColor(color(R.attr.plutoTextSecondary));
    }
}