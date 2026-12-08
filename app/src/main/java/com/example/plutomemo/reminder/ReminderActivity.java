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
        View root = findViewById(R.id.reminderRoot);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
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
        dateTitle = findViewById(R.id.reminderDate);
        status = findViewById(R.id.reminderStatus);
        findViewById(R.id.reminderBack).setOnClickListener(v -> finish());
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
        if (ref == null) return;
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || !user.getUid().equals(ref.getParent().getId())) { finish(); return; }
        if (!appliedTheme.equals(ThemeManager.getSaved(this))) { recreate(); return; }
        listener = ref.addSnapshotListener(this, (snapshot, error) -> {
            if (error != null) { status.setText("Could not load reminders. Check connection and Firebase rules."); return; }
            if (snapshot == null) return;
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
    private TextView text(String value, int size, int attr) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color(attr)); return t;
    }
    private GradientDrawable rounded(int attr, int radius) {
        GradientDrawable bg = new GradientDrawable(); bg.setColor(color(attr)); bg.setCornerRadius(dp(radius)); return bg;
    }
    private void render() {
        monthTitle.setText(format(month, "MMMM yyyy"));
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
                if (day < 1 || day > count) continue;
                Calendar date = (Calendar) month.clone(); date.set(Calendar.DAY_OF_MONTH, day);
                boolean has = marked.contains(key(date));
                cell.setText(day + (has ? "\n•" : ""));
                cell.setContentDescription(format(date, "d MMMM yyyy") + (has ? ", has events" : ""));
                if (key(date).equals(key(selected))) { cell.setBackground(rounded(R.attr.plutoPrimary, 12)); cell.setTextColor(color(R.attr.plutoCard)); cell.setTypeface(null, Typeface.BOLD); }
                else if (key(date).equals(key(Calendar.getInstance()))) cell.setBackground(rounded(R.attr.plutoAccent2, 12));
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
            CheckBox done = new CheckBox(this); done.setText(str(e,"title")); done.setTextColor(color(R.attr.plutoText)); done.setTextSize(16); done.setChecked(Boolean.TRUE.equals(e.getBoolean("isCompleted")));
            done.setOnCheckedChangeListener((b,checked) -> { b.setEnabled(false); ref.document(e.getId()).update("isCompleted",checked).addOnFailureListener(err -> { b.setOnCheckedChangeListener(null); b.setChecked(!checked); b.setEnabled(true); fail(err); render(); }); });
            card.addView(done);
            TextView detail = text(str(e,"time") + "  •  " + str(e,"category") + "  •  " + str(e,"priority"), 13, R.attr.plutoTextSecondary); card.addView(detail);
            if (!str(e,"description").isEmpty()) card.addView(text(str(e,"description"),14,R.attr.plutoText));
            LinearLayout actions = new LinearLayout(this); actions.setGravity(Gravity.END);
            Button edit = new com.google.android.material.button.MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle); edit.setText("Edit"); edit.setOnClickListener(v -> edit(e));
            Button del = new com.google.android.material.button.MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle); del.setText("Delete"); del.setOnClickListener(v -> new MaterialAlertDialogBuilder(this).setTitle("Delete event?").setMessage(str(e,"title")).setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->ref.document(e.getId()).delete().addOnFailureListener(this::fail)).show());
            actions.addView(edit); actions.addView(del); card.addView(actions);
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
        if (existing != null) { try { Date parsed = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).parse(str(existing,"date")+" "+str(existing,"time")); if (parsed != null) eventDate.setTime(parsed); } catch (Exception ignored) {} }
        LinearLayout form = new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL); form.setPadding(dp(24),dp(8),dp(24),dp(8));
        ScrollView scroll = new ScrollView(this); scroll.addView(form);
        EditText title = input(form,"Event title",existing==null?"":str(existing,"title")); title.setSingleLine(true); title.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(60)});
        EditText description = input(form,"Description (optional)",existing==null?"":str(existing,"description")); description.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(200)});
        Spinner category = options(form,"Category",new String[]{"Personal","Study","Assignment","Appointment","Other"},existing==null?"Personal":str(existing,"category"));
        Spinner priority = options(form,"Priority",new String[]{"Low","Medium","High"},existing==null?"Medium":str(existing,"priority"));
        Button date = new Button(this); date.setText(format(eventDate,"d MMM yyyy")); form.addView(date);
        date.setOnClickListener(v -> new DatePickerDialog(this,(p,y,m,d)->{ eventDate.set(y,m,d); date.setText(format(eventDate,"d MMM yyyy")); },eventDate.get(Calendar.YEAR),eventDate.get(Calendar.MONTH),eventDate.get(Calendar.DAY_OF_MONTH)).show());
        Button time = new Button(this); time.setText(format(eventDate,"HH:mm")); form.addView(time);
        time.setOnClickListener(v -> new TimePickerDialog(this,(p,h,m)->{eventDate.set(Calendar.HOUR_OF_DAY,h);eventDate.set(Calendar.MINUTE,m);time.setText(format(eventDate,"HH:mm"));},eventDate.get(Calendar.HOUR_OF_DAY),eventDate.get(Calendar.MINUTE),true).show());
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this).setTitle(existing==null?"Add event":"Edit event").setView(scroll).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();
        dialog.setOnShowListener(v -> dialog.getButton(-1).setOnClickListener(b -> {
            String name = title.getText().toString().trim(); if (name.isEmpty()) { title.setError("Enter an event title"); return; }
            Map<String,Object> data = new HashMap<>(); data.put("title",name); data.put("description",description.getText().toString().trim()); data.put("date",key(eventDate)); data.put("time",format(eventDate,"HH:mm")); data.put("category",category.getSelectedItem().toString()); data.put("priority",priority.getSelectedItem().toString()); data.put("reminderDateTime",eventDate.getTime()); data.put("dueAt",eventDate.getTime()); data.put("updatedAt",FieldValue.serverTimestamp());
            if (existing==null) { data.put("isCompleted",false); data.put("createdAt",FieldValue.serverTimestamp()); }
            DocumentReference doc = existing==null?ref.document():ref.document(existing.getId());

            b.setEnabled(false);

            doc.set(data, SetOptions.merge())
                    .addOnSuccessListener(unused -> {

                        selected = (Calendar) eventDate.clone();
                        month = (Calendar) selected.clone();
                        month.set(Calendar.DAY_OF_MONTH, 1);

                        render();
                        dialog.dismiss();

                        Toast.makeText(
                                ReminderActivity.this,
                                "Event saved successfully!",
                                Toast.LENGTH_SHORT
                        ).show();

                    })
                    .addOnFailureListener(e -> {

                        b.setEnabled(true);

                        Toast.makeText(
                                ReminderActivity.this,
                                "Save failed: " + e.getMessage(),
                                Toast.LENGTH_LONG
                        ).show();

                    });

        })); dialog.show();
    }
}
