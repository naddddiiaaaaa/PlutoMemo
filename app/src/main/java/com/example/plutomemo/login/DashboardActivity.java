package com.example.plutomemo.login;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.plutomemo.R;
import com.example.plutomemo.budget.BudgetActivity;
import com.example.plutomemo.notes.NotesActivity;
import com.example.plutomemo.reminder.ReminderActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class DashboardActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private TextView welcomeUsername;
    private String appliedTheme;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.apply(this);
        super.onCreate(savedInstanceState);
        appliedTheme = ThemeManager.getSaved(this);
        setContentView(R.layout.activity_dashboard);
        com.example.plutomemo.login.BottomNavigation.bind(this, 0, true);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        // Not logged in -> send to Login (not just finish(), which could land on a stale screen)
        if (mAuth.getCurrentUser() == null) {
            goToLogin();
            return;
        }

        welcomeUsername = findViewById(R.id.welcomeUsername);

        TextView dashboardDate = findViewById(R.id.dashboardDate);
        dashboardDate.setText(new SimpleDateFormat(
                "EEEE, dd MMMM yyyy", Locale.getDefault()).format(new Date()));

        Button notesButton = findViewById(R.id.notesButton);
        Button financeButton = findViewById(R.id.financeButton);
        Button calendarButton = findViewById(R.id.calendarButton);
        Button profileButton = findViewById(R.id.profileButton);
        ImageButton settingsButton = findViewById(R.id.settingsButton);
        EditText searchBar = findViewById(R.id.dashboardSearch);

        // Search isn't built yet: don't pop the keyboard up for nothing
        searchBar.setFocusable(false);
        searchBar.setOnClickListener(v -> comingSoon("Search"));

        // Open Notes module
        notesButton.setOnClickListener(v ->
                startActivity(new Intent(DashboardActivity.this, NotesActivity.class)));

        // Open Budget module
        financeButton.setOnClickListener(v ->
                startActivity(new Intent(DashboardActivity.this, BudgetActivity.class)));

        // Open Calendar and Reminder module
        calendarButton.setOnClickListener(v ->
                startActivity(new Intent(DashboardActivity.this, ReminderActivity.class)));

        settingsButton.setOnClickListener(v ->
                startActivity(new Intent(DashboardActivity.this, SettingsActivity.class)));

        profileButton.setOnClickListener(v ->
                startActivity(new Intent(DashboardActivity.this, ProfileActivity.class)));
    }
    @Override
    protected void onResume() {
        super.onResume();

        // Theme was changed in Settings -> rebuild this screen with the new colours
        if (appliedTheme != null && !appliedTheme.equals(ThemeManager.getSaved(this))) {
            recreate();
            return;
        }

        // Refresh the greeting every time the user comes back to the dashboard
        if (mAuth != null && mAuth.getCurrentUser() != null) {
            loadUserProfile();
            loadTodayReminders();
            loadPinnedNotes();
        }
    }

    private void loadPinnedNotes() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) return;
        TextView summary = findViewById(R.id.pinnedNotesSummary);
        summary.setOnClickListener(v -> startActivity(new Intent(this, NotesActivity.class).putExtra("showPinned", true)));
        db.collection("users").document(user.getUid()).collection("notes")
            .whereEqualTo("pinned", true).get().addOnSuccessListener(snapshot -> {
                if (mAuth.getCurrentUser() == null || !user.getUid().equals(mAuth.getCurrentUser().getUid())) return;
                java.util.List<com.example.plutomemo.notes.Note> notes = snapshot.toObjects(com.example.plutomemo.notes.Note.class);
                notes.sort((a,b) -> Long.compare(b.getUpdatedAt()==null?0:b.getUpdatedAt().getTime(), a.getUpdatedAt()==null?0:a.getUpdatedAt().getTime()));
                StringBuilder result = new StringBuilder();
                for (com.example.plutomemo.notes.Note n : notes) {
                    if (result.length() > 0) result.append("\n\n");
                    result.append("📌 ").append(n.getTitle()).append("  •  ").append(n.getCategory());
                    String body = n.getContent();
                    if (body != null && !body.trim().isEmpty()) result.append("\n").append(body.length()>100?body.substring(0,100)+"…":body);
                }
                summary.setText(result.length()==0?"📌 No pinned notes yet":result.toString());
            }).addOnFailureListener(e -> summary.setText("Could not load pinned notes. Tap to open Notes."));
    }

    private void loadTodayReminders() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) return;
        TextView summary = findViewById(R.id.todayReminderSummary);
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        db.collection("users").document(user.getUid()).collection("reminders")
                .whereEqualTo("date", today).get().addOnSuccessListener(snapshot -> {
                    if (mAuth.getCurrentUser() == null || !user.getUid().equals(mAuth.getCurrentUser().getUid())) return;
                    java.util.List<com.google.firebase.firestore.DocumentSnapshot> items = new java.util.ArrayList<>(snapshot.getDocuments());
                    items.sort(java.util.Comparator.comparing(d -> { String time = d.getString("time"); return time == null ? "" : time; }));
                    StringBuilder result = new StringBuilder();
                    for (com.google.firebase.firestore.DocumentSnapshot item : items) {
                        if (Boolean.TRUE.equals(item.getBoolean("isCompleted"))) continue;
                        if (result.length() > 0) result.append("\n");
                        result.append(item.getString("time")).append("  •  ").append(item.getString("title"));
                    }
                    summary.setText(result.length() == 0 ? "📅 No pending reminders today" : result.toString());
                }).addOnFailureListener(e -> summary.setText("Could not load today's reminders"));
    }

    private void comingSoon(String name) {
        Toast.makeText(this, name + " module coming soon!", Toast.LENGTH_SHORT).show();
    }

    private void goToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void loadUserProfile() {

        FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser == null) {
            goToLogin();
            return;
        }

        db.collection("users")
                .document(currentUser.getUid())
                .get()
                .addOnSuccessListener(document -> {

                    String username = document.exists() ? document.getString("username") : null;

                    if (username != null && !username.isEmpty()) {
                        welcomeUsername.setText("Hello, " + username + "!");
                    } else {
                        welcomeUsername.setText("Hello!");
                    }
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this,
                                "Could not load profile. Check your internet connection.",
                                Toast.LENGTH_LONG).show());
    }
}
