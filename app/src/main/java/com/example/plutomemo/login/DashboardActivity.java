package com.example.plutomemo.login;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.inputmethod.EditorInfo;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.plutomemo.R;
import com.example.plutomemo.budget.BudgetActivity;
import com.example.plutomemo.budget.Transaction;
import com.example.plutomemo.notes.NotesActivity;
import com.example.plutomemo.reminder.ReminderActivity;
import com.example.plutomemo.calendar.CalendarActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public class DashboardActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    private TextView welcomeUsername;
    private TextView monthlyExpenses;

    private String appliedTheme;

    private TextView todayQuote;


    @Override
    protected void onCreate(Bundle savedInstanceState) {

        ThemeManager.apply(this);

        super.onCreate(savedInstanceState);

        appliedTheme = ThemeManager.getSaved(this);

        setContentView(R.layout.activity_dashboard);

        // ==========================================
        // TODAY'S INSPIRATIONAL QUOTE
        // ==========================================

        todayQuote = findViewById(R.id.todayQuote);
        displayRandomQuote();

        // ==========================================
        // BOTTOM NAVIGATION AND SYSTEM BAR INSETS
        // ==========================================

        BottomNavigation.bind(this, 0, true);

        // ==========================================
        // FIREBASE INITIALIZATION
        // ==========================================

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        // Check whether the user is logged in
        if (mAuth.getCurrentUser() == null) {
            goToLogin();
            return;
        }

        // ==========================================
        // USER INFORMATION
        // ==========================================

        welcomeUsername = findViewById(R.id.welcomeUsername);
        monthlyExpenses = findViewById(R.id.tvMonthlyExpenses);

        // Display current date
        TextView dashboardDate = findViewById(R.id.dashboardDate);

        dashboardDate.setText(
                new SimpleDateFormat(
                        "EEEE, dd MMMM yyyy",
                        Locale.getDefault()
                ).format(new Date())
        );

        // ==========================================
        // DASHBOARD BUTTONS
        // ==========================================

        Button notesButton = findViewById(R.id.notesButton);
        Button financeButton = findViewById(R.id.financeButton);
        Button calendarButton = findViewById(R.id.calendarButton);
        // Dashboard summary cards
        View todayRemindersCard = findViewById(R.id.todayRemindersCard);
        View monthlyExpensesCard = findViewById(R.id.monthlyExpensesCard);

        ImageButton calendarHeaderButton =
                findViewById(R.id.calendarHeaderButton);

        ImageButton profileButton = findViewById(R.id.profileButton);
        ImageButton settingsButton = findViewById(R.id.settingsButton);

        EditText searchBar = findViewById(R.id.dashboardSearch);

        // Open Calendar
        calendarHeaderButton.setOnClickListener(v -> {

            Intent intent = new Intent(
                    DashboardActivity.this,
                    CalendarActivity.class
            );

            startActivity(intent);
        });

        // ==========================================
        // DASHBOARD SEARCH
        // ==========================================

        searchBar.setFocusable(true);
        searchBar.setFocusableInTouchMode(true);
        searchBar.setImeOptions(EditorInfo.IME_ACTION_SEARCH);

        searchBar.setOnEditorActionListener((view, actionId, event) -> {

            if (actionId == EditorInfo.IME_ACTION_SEARCH
                    || (event != null
                    && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER
                    && event.getAction() == android.view.KeyEvent.ACTION_DOWN)) {

                String query = searchBar.getText().toString().trim();

                if (!query.isEmpty()) {

                    Intent intent = new Intent(
                            DashboardActivity.this,
                            NotesActivity.class
                    );

                    intent.putExtra("searchQuery", query);
                    startActivity(intent);
                    searchBar.clearFocus();

                    return true;
                }
            }

            return false;
        });

        // ==========================================
        // OPEN NOTES
        // ==========================================

        notesButton.setOnClickListener(v ->
                startActivity(
                        new Intent(DashboardActivity.this, NotesActivity.class)
                )
        );

        // ==========================================
        // OPEN BUDGET
        // ==========================================

        financeButton.setOnClickListener(v ->
                startActivity(
                        new Intent(DashboardActivity.this, BudgetActivity.class)
                )
        );

        // ==========================================
        // OPEN REMINDER
        // ==========================================

        calendarButton.setOnClickListener(v ->
                startActivity(
                        new Intent(DashboardActivity.this, ReminderActivity.class)
                )
        );

        // ==========================================
// OPEN REMINDERS FROM DASHBOARD CARD
// ==========================================

        todayRemindersCard.setOnClickListener(v ->
                startActivity(
                        new Intent(DashboardActivity.this, ReminderActivity.class)
                )
        );

// ==========================================
// OPEN BUDGET FROM DASHBOARD CARD
// ==========================================

        monthlyExpensesCard.setOnClickListener(v ->
                startActivity(
                        new Intent(DashboardActivity.this, BudgetActivity.class)
                )
        );

        // ==========================================
        // OPEN SETTINGS
        // ==========================================

        settingsButton.setOnClickListener(v ->
                startActivity(
                        new Intent(DashboardActivity.this, SettingsActivity.class)
                )
        );

        // ==========================================
        // OPEN PROFILE
        // ==========================================

        profileButton.setOnClickListener(v ->
                startActivity(
                        new Intent(DashboardActivity.this, ProfileActivity.class)
                )
        );
    }


    @Override
    protected void onResume() {

        super.onResume();

        // Apply updated theme if necessary
        if (appliedTheme != null
                && !appliedTheme.equals(ThemeManager.getSaved(this))) {

            recreate();
            return;
        }

        if (mAuth != null && mAuth.getCurrentUser() != null) {

            loadUserProfile();

            loadTodayReminders();

            loadPinnedNotes();

            loadMonthlyExpenses();
        }
    }


    // ==========================================
    // MONTHLY EXPENSES
    // ==========================================

    private void loadMonthlyExpenses() {

        if (monthlyExpenses == null) {
            monthlyExpenses = findViewById(R.id.tvMonthlyExpenses);
        }

        if (monthlyExpenses == null) {
            return;
        }

        double totalExpenses = 0;

        Calendar currentCalendar = Calendar.getInstance();

        int currentMonth = currentCalendar.get(Calendar.MONTH);
        int currentYear = currentCalendar.get(Calendar.YEAR);

        // Budget Activity uses dd/MM/yyyy
        SimpleDateFormat dateFormat =
                new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());

        dateFormat.setLenient(false);

        ArrayList<Transaction> transactions = BudgetActivity.transactions;

        for (Transaction transaction : transactions) {

            if (transaction == null) {
                continue;
            }

            // Count expenses only, not income
            if (!"Expense".equalsIgnoreCase(transaction.getType())) {
                continue;
            }

            try {

                Date transactionDate =
                        dateFormat.parse(transaction.getDate());

                if (transactionDate == null) {
                    continue;
                }

                Calendar transactionCalendar = Calendar.getInstance();

                transactionCalendar.setTime(transactionDate);

                int transactionMonth =
                        transactionCalendar.get(Calendar.MONTH);

                int transactionYear =
                        transactionCalendar.get(Calendar.YEAR);

                // Include only current month's expenses
                if (transactionMonth == currentMonth
                        && transactionYear == currentYear) {

                    totalExpenses += transaction.getAmount();
                }

            } catch (ParseException | NullPointerException e) {

                e.printStackTrace();
            }
        }

        monthlyExpenses.setText(
                String.format(
                        Locale.getDefault(),
                        "RM %.2f",
                        totalExpenses
                )
        );
    }


    // ==========================================
    // PINNED NOTES
    // ==========================================

    private void loadPinnedNotes() {

        FirebaseUser user = mAuth.getCurrentUser();

        if (user == null) return;

        TextView summary = findViewById(R.id.pinnedNotesSummary);

        summary.setOnClickListener(v ->
                startActivity(
                        new Intent(this, NotesActivity.class)
                                .putExtra("showPinned", true)
                )
        );

        db.collection("users")
                .document(user.getUid())
                .collection("notes")
                .whereEqualTo("pinned", true)
                .get()
                .addOnSuccessListener(snapshot -> {

                    if (mAuth.getCurrentUser() == null
                            || !user.getUid().equals(
                            mAuth.getCurrentUser().getUid())) {
                        return;
                    }

                    List<com.example.plutomemo.notes.Note> notes =
                            snapshot.toObjects(
                                    com.example.plutomemo.notes.Note.class
                            );

                    notes.sort((a, b) ->
                            Long.compare(
                                    b.getUpdatedAt() == null
                                            ? 0
                                            : b.getUpdatedAt().getTime(),

                                    a.getUpdatedAt() == null
                                            ? 0
                                            : a.getUpdatedAt().getTime()
                            )
                    );

                    StringBuilder result = new StringBuilder();

                    for (com.example.plutomemo.notes.Note n : notes) {

                        if (result.length() > 0) {
                            result.append("\n\n");
                        }

                        result.append("📌 ")
                                .append(n.getTitle())
                                .append("  •  ")
                                .append(n.getCategory());

                        String body = n.getContent();

                        if (body != null && !body.trim().isEmpty()) {

                            result.append("\n");

                            result.append(
                                    body.length() > 100
                                            ? body.substring(0, 100) + "…"
                                            : body
                            );
                        }
                    }

                    summary.setText(
                            result.length() == 0
                                    ? "📌 No pinned notes yet"
                                    : result.toString()
                    );
                })
                .addOnFailureListener(e ->
                        summary.setText(
                                "Could not load pinned notes. Tap to open Notes."
                        )
                );
    }


    // ==========================================
    // TODAY'S REMINDERS
    // ==========================================

    private void loadTodayReminders() {

        FirebaseUser user = mAuth.getCurrentUser();

        if (user == null) return;

        TextView summary = findViewById(R.id.todayReminderSummary);

        String today = new SimpleDateFormat(
                "yyyy-MM-dd",
                Locale.US
        ).format(new Date());

        db.collection("users")
                .document(user.getUid())
                .collection("reminders")
                .whereEqualTo("date", today)
                .get()
                .addOnSuccessListener(snapshot -> {

                    if (mAuth.getCurrentUser() == null
                            || !user.getUid().equals(
                            mAuth.getCurrentUser().getUid())) {
                        return;
                    }

                    List<com.google.firebase.firestore.DocumentSnapshot> items =
                            new ArrayList<>(snapshot.getDocuments());

                    items.sort(
                            java.util.Comparator.comparing(d -> {

                                String time = d.getString("time");

                                return time == null ? "" : time;
                            })
                    );

                    StringBuilder result = new StringBuilder();

                    for (com.google.firebase.firestore.DocumentSnapshot item : items) {

                        if (Boolean.TRUE.equals(
                                item.getBoolean("isCompleted"))) {
                            continue;
                        }

                        if (result.length() > 0) {
                            result.append("\n");
                        }

                        result.append(item.getString("time"))
                                .append("  •  ")
                                .append(item.getString("title"));
                    }

                    summary.setText(
                            result.length() == 0
                                    ? "📅 No pending reminders today"
                                    : result.toString()
                    );
                })
                .addOnFailureListener(e ->
                        summary.setText("Could not load today's reminders")
                );
    }


    // ==========================================
    // USER PROFILE
    // ==========================================

    private void loadUserProfile() {

        FirebaseUser currentUser = mAuth.getCurrentUser();

        if (currentUser == null) {
            goToLogin();
            return;
        }

        // Load the user's profile photo
        ProfilePhotoHelper.loadPhoto(
                this,
                db,
                currentUser.getUid(),
                findViewById(R.id.profileButton)
        );

        db.collection("users")
                .document(currentUser.getUid())
                .get()
                .addOnSuccessListener(document -> {

                    String username = document.exists()
                            ? document.getString("username")
                            : null;

                    if (username != null && !username.isEmpty()) {

                        welcomeUsername.setText("Hello, " + username + "!");

                    } else {

                        welcomeUsername.setText("Hello!");
                    }
                })
                .addOnFailureListener(e ->
                        Toast.makeText(
                                this,
                                "Could not load profile. Check your internet connection.",
                                Toast.LENGTH_LONG
                        ).show()
                );
    }


    // ==========================================
    // OTHER METHODS
    // ==========================================

    private void comingSoon(String name) {

        Toast.makeText(
                this,
                name + " module coming soon!",
                Toast.LENGTH_SHORT
        ).show();
    }


    private void displayRandomQuote() {

        String[] quotes = {

                "Small steps are still progress. Keep going.",
                "You are allowed to grow at your own pace.",
                "Beautiful things take time. Be patient with yourself.",
                "Give yourself the same kindness you give to others.",
                "You do not have to bloom in every season.",
                "Your future is built by the little things you do today.",
                "Believe in the person you are becoming.",
                "Even the smallest progress is worth celebrating.",
                "Be proud of how far you have come.",
                "A gentle reminder: you are doing better than you think.",
                "Take your time. There is no race to becoming yourself.",
                "One day, all your little efforts will make sense.",
                "You deserve the same love you give so freely.",
                "Keep choosing yourself, even on difficult days.",
                "Let today be another chance to begin again.",
                "You are growing through what you are going through.",
                "Your pace is valid. Your journey is yours.",
                "Make room for the things that make your heart happy.",
                "Trust the timing of your own journey.",
                "You are capable of more than you realise.",
                "Rest when you need to. You are not falling behind.",
                "A little progress each day adds up to beautiful results.",
                "Do not forget to appreciate the life you are building.",
                "You can start again as many times as you need.",
                "There is beauty in becoming."
        };

        SharedPreferences preferences =
                getSharedPreferences("PlutoMemoQuotes", MODE_PRIVATE);

        int previousIndex = preferences.getInt("lastQuoteIndex", -1);

        Random random = new Random();

        int newIndex;

        do {
            newIndex = random.nextInt(quotes.length);
        } while (quotes.length > 1 && newIndex == previousIndex);

        todayQuote.setText("\"" + quotes[newIndex] + "\"");

        preferences.edit()
                .putInt("lastQuoteIndex", newIndex)
                .apply();
    }


    private void goToLogin() {

        Intent intent = new Intent(this, LoginActivity.class);

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);

        finish();
    }
}
