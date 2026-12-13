package com.example.plutomemo.calendar;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.plutomemo.R;
import com.example.plutomemo.login.BottomNavigation;
import com.example.plutomemo.login.LoginActivity;
import com.example.plutomemo.login.ThemeManager;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class CalendarActivity extends AppCompatActivity {

    private Calendar selectedDate = Calendar.getInstance();
    private Calendar displayedMonth = Calendar.getInstance();

    private LinearLayout calendarDays;
    private LinearLayout calendarEvents;

    private TextView monthTitle;
    private TextView selectedDateTitle;
    private TextView calendarStatus;

    private FirebaseFirestore db;
    private FirebaseUser user;

    private ListenerRegistration reminderListener;
    private ListenerRegistration transactionListener;

    private final List<CalendarEvent> events = new ArrayList<>();

    private int primaryColor;
    private int cardColor;
    private int textColor;
    private int secondaryColor;

    private static final int REMINDER_COLOR = Color.rgb(112, 70, 168);
    private static final int INCOME_COLOR = Color.rgb(36, 107, 80);
    private static final int EXPENSE_COLOR = Color.rgb(168, 63, 98);

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        ThemeManager.apply(this);
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_calendar);

        BottomNavigation.bind(this, -1, true);

        getThemeColors();

        calendarDays = findViewById(R.id.calendarDays);
        calendarEvents = findViewById(R.id.calendarEvents);

        monthTitle = findViewById(R.id.calendarMonthTitle);
        selectedDateTitle = findViewById(R.id.calendarSelectedDate);
        calendarStatus = findViewById(R.id.calendarStatus);

        ImageButton backButton = findViewById(R.id.calendarBackButton);
        Button previousButton = findViewById(R.id.calendarPrev);
        Button nextButton = findViewById(R.id.calendarNext);
        Button todayButton = findViewById(R.id.calendarToday);

        backButton.setOnClickListener(v -> finish());

        todayButton.setOnClickListener(v -> {

            // Get today's actual date
            selectedDate = Calendar.getInstance();

            // Move the calendar to the current month
            displayedMonth = Calendar.getInstance();

            // Refresh the calendar and selected date's events
            renderCalendar();
            renderEvents();

        });

        previousButton.setOnClickListener(v -> {
            displayedMonth.add(Calendar.MONTH, -1);
            selectedDate = (Calendar) displayedMonth.clone();

            renderCalendar();
            renderEvents();
        });

        nextButton.setOnClickListener(v -> {
            displayedMonth.add(Calendar.MONTH, 1);
            selectedDate = (Calendar) displayedMonth.clone();

            renderCalendar();
            renderEvents();
        });

        if (savedInstanceState != null) {
            selectedDate.setTimeInMillis(
                    savedInstanceState.getLong("selectedDate")
            );

            displayedMonth.setTimeInMillis(
                    savedInstanceState.getLong("displayedMonth")
            );
        }

        db = FirebaseFirestore.getInstance();
        user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            startActivity(
                    new android.content.Intent(
                            this,
                            LoginActivity.class
                    )
            );
            finish();
            return;
        }

        renderCalendar();
        renderEvents();
    }

    private void getThemeColors() {

        primaryColor = resolveColor(R.attr.plutoPrimary);
        cardColor = resolveColor(R.attr.plutoCard);
        textColor = resolveColor(R.attr.plutoText);
        secondaryColor = resolveColor(R.attr.plutoTextSecondary);
    }

    private int resolveColor(int attribute) {

        TypedValue value = new TypedValue();

        getTheme().resolveAttribute(attribute, value, true);

        return value.data;
    }

    @Override
    protected void onStart() {
        super.onStart();

        if (user == null) return;

        loadReminders();
        loadTransactions();
    }

    @Override
    protected void onStop() {
        super.onStop();

        if (reminderListener != null) {
            reminderListener.remove();
            reminderListener = null;
        }

        if (transactionListener != null) {
            transactionListener.remove();
            transactionListener = null;
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);

        outState.putLong(
                "selectedDate",
                selectedDate.getTimeInMillis()
        );

        outState.putLong(
                "displayedMonth",
                displayedMonth.getTimeInMillis()
        );
    }

    private void loadReminders() {

        CollectionReference reminderRef = db.collection("users")
                .document(user.getUid())
                .collection("reminders");

        reminderListener = reminderRef.addSnapshotListener(
                (snapshot, error) -> {

                    if (error != null) {
                        calendarStatus.setText(
                                "Unable to load reminders."
                        );
                        return;
                    }

                    if (snapshot == null) return;

                    events.removeIf(
                            event -> event.type.equals("Reminder")
                    );

                    for (DocumentSnapshot document : snapshot.getDocuments()) {

                        String date = document.getString("date");

                        if (date == null || date.trim().isEmpty()) {
                            continue;
                        }

                        String title = document.getString("title");
                        String description =
                                document.getString("description");

                        String time = document.getString("time");

                        Boolean completed =
                                document.getBoolean("isCompleted");

                        CalendarEvent event = new CalendarEvent();

                        event.date = date;
                        event.type = "Reminder";
                        event.title = title == null
                                ? "Untitled reminder" : title;

                        event.detail = description == null
                                ? "" : description;

                        event.time = time == null ? "" : time;

                        event.completed =
                                completed != null && completed;

                        events.add(event);
                    }

                    renderCalendar();
                    renderEvents();
                }
        );
    }

    private void loadTransactions() {

        CollectionReference transactionRef = db.collection("users")
                .document(user.getUid())
                .collection("transactions");

        transactionListener = transactionRef.addSnapshotListener(
                (snapshot, error) -> {

                    if (error != null) {
                        calendarStatus.setText(
                                "Unable to load transactions."
                        );
                        return;
                    }

                    if (snapshot == null) return;

                    events.removeIf(
                            event -> event.type.equals("Income")
                                    || event.type.equals("Expense")
                    );

                    for (DocumentSnapshot document :
                            snapshot.getDocuments()) {

                        String originalDate =
                                document.getString("date");

                        String date = convertTransactionDate(originalDate);

                        if (date == null) continue;

                        String type = document.getString("type");

                        if (type == null) continue;

                        if (!type.equalsIgnoreCase("Income")
                                && !type.equalsIgnoreCase("Expense")) {
                            continue;
                        }

                        String category =
                                document.getString("category");

                        String description =
                                document.getString("description");

                        Number amount =
                                (Number) document.get("amount");

                        CalendarEvent event = new CalendarEvent();

                        event.date = date;

                        event.type = type.equalsIgnoreCase("Income")
                                ? "Income" : "Expense";

                        event.title = category == null
                                ? event.type : category;

                        event.detail = description == null
                                ? "" : description;

                        event.amount = amount == null
                                ? 0.0 : amount.doubleValue();

                        events.add(event);
                    }

                    renderCalendar();
                    renderEvents();
                }
        );
    }

    private String convertTransactionDate(String date) {

        if (date == null || date.trim().isEmpty()) {
            return null;
        }

        try {
            SimpleDateFormat input =
                    new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());

            input.setLenient(false);

            Date parsed = input.parse(date);

            if (parsed == null) return null;

            SimpleDateFormat output =
                    new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());

            return output.format(parsed);

        } catch (Exception e) {
            return null;
        }
    }

    private void renderCalendar() {

        calendarDays.removeAllViews();

        SimpleDateFormat monthFormat =
                new SimpleDateFormat("MMMM yyyy", Locale.getDefault());

        monthTitle.setText(monthFormat.format(
                displayedMonth.getTime()
        ));

        Calendar firstDay = (Calendar) displayedMonth.clone();

        firstDay.set(Calendar.DAY_OF_MONTH, 1);

        int firstWeekday = firstDay.get(Calendar.DAY_OF_WEEK);

        // Monday = 0, Tuesday = 1, ..., Sunday = 6
        int startingPosition = (firstWeekday + 5) % 7;

        int daysInMonth =
                displayedMonth.getActualMaximum(Calendar.DAY_OF_MONTH);

        int totalCells =
                ((startingPosition + daysInMonth + 6) / 7) * 7;

        int dayNumber = 1;

        for (int row = 0; row < totalCells / 7; row++) {

            LinearLayout week = new LinearLayout(this);

            week.setOrientation(LinearLayout.HORIZONTAL);
            week.setGravity(Gravity.CENTER);

            for (int column = 0; column < 7; column++) {

                int cellPosition = row * 7 + column;

                if (cellPosition >= startingPosition
                        && dayNumber <= daysInMonth) {

                    int currentDay = dayNumber;

                    LinearLayout dayCell =
                            createDayCell(currentDay);

                    week.addView(
                            dayCell,
                            new LinearLayout.LayoutParams(
                                    0,
                                    dp(58),
                                    1
                            )
                    );

                    dayNumber++;

                } else {

                    View empty = new View(this);

                    week.addView(
                            empty,
                            new LinearLayout.LayoutParams(
                                    0,
                                    dp(58),
                                    1
                            )
                    );
                }
            }

            calendarDays.addView(week);
        }
    }

    private LinearLayout createDayCell(int day) {

        LinearLayout cell = new LinearLayout(this);

        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER);
        cell.setPadding(2, 3, 2, 3);

        Calendar cellDate = (Calendar) displayedMonth.clone();

        cellDate.set(Calendar.DAY_OF_MONTH, day);

        String dateKey = formatDateKey(cellDate);

        boolean isSelected =
                formatDateKey(selectedDate).equals(dateKey);

        boolean isToday =
                formatDateKey(Calendar.getInstance()).equals(dateKey);

        TextView number = new TextView(this);

        number.setText(String.valueOf(day));
        number.setTextSize(13);
        number.setGravity(Gravity.CENTER);
        number.setTextColor(textColor);

        if (isSelected) {

            GradientDrawable selectedBackground =
                    new GradientDrawable();

            selectedBackground.setColor(primaryColor);
            selectedBackground.setCornerRadius(dp(20));

            number.setBackground(selectedBackground);
            number.setTextColor(resolveColor(R.attr.plutoCard));

        } else if (isToday) {

            number.setTypeface(null, Typeface.BOLD);
            number.setTextColor(primaryColor);
        }

        LinearLayout.LayoutParams numberParams =
                new LinearLayout.LayoutParams(dp(30), dp(30));

        cell.addView(number, numberParams);

        LinearLayout dots = new LinearLayout(this);

        dots.setGravity(Gravity.CENTER);
        dots.setOrientation(LinearLayout.HORIZONTAL);

        boolean hasReminder = false;
        boolean hasIncome = false;
        boolean hasExpense = false;

        for (CalendarEvent event : events) {

            if (!event.date.equals(dateKey)) continue;

            if (event.type.equals("Reminder")) {
                hasReminder = true;
            } else if (event.type.equals("Income")) {
                hasIncome = true;
            } else if (event.type.equals("Expense")) {
                hasExpense = true;
            }
        }

        if (hasReminder) addDot(dots, REMINDER_COLOR);
        if (hasIncome) addDot(dots, INCOME_COLOR);
        if (hasExpense) addDot(dots, EXPENSE_COLOR);

        LinearLayout.LayoutParams dotsParams =
                new LinearLayout.LayoutParams(
                        -1,
                        dp(10)
                );

        cell.addView(dots, dotsParams);

        cell.setOnClickListener(v -> {

            selectedDate = (Calendar) cellDate.clone();

            renderCalendar();
            renderEvents();
        });

        return cell;
    }

    private void addDot(LinearLayout container, int color) {

        View dot = new View(this);

        GradientDrawable background = new GradientDrawable();

        background.setShape(GradientDrawable.OVAL);
        background.setColor(color);

        dot.setBackground(background);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(dp(5), dp(5));

        params.setMargins(dp(2), 0, dp(2), 0);

        container.addView(dot, params);
    }

    private void renderEvents() {

        calendarEvents.removeAllViews();

        SimpleDateFormat displayFormat =
                new SimpleDateFormat(
                        "EEEE, dd MMMM yyyy",
                        Locale.getDefault()
                );

        selectedDateTitle.setText(
                displayFormat.format(selectedDate.getTime())
        );

        String selectedKey = formatDateKey(selectedDate);

        List<CalendarEvent> selectedEvents = new ArrayList<>();

        for (CalendarEvent event : events) {

            if (event.date.equals(selectedKey)) {
                selectedEvents.add(event);
            }
        }

        Collections.sort(
                selectedEvents,
                Comparator.comparing(
                        event -> event.time == null
                                ? "" : event.time
                )
        );


        if (selectedEvents.isEmpty()) {

            calendarStatus.setText("Nothing recorded for this date yet.");
            calendarStatus.setTextColor(secondaryColor);
            calendarStatus.setTextSize(14);

        } else {

            calendarStatus.setText(
                    selectedEvents.size() + " items recorded on this date"
            );

            calendarStatus.setTextColor(textColor);
            calendarStatus.setTextSize(13);

            for (CalendarEvent event : selectedEvents) {
                calendarEvents.addView(createEventCard(event));
            }
        }
    }

    private View createEventCard(CalendarEvent event) {

        LinearLayout card = new LinearLayout(this);

        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));

        GradientDrawable background = new GradientDrawable();

        background.setColor(cardColor);
        background.setCornerRadius(dp(14));

        card.setBackground(background);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        -1,
                        -2
                );

        cardParams.setMargins(0, 0, 0, dp(10));

        card.setLayoutParams(cardParams);

        View indicator = new View(this);

        int eventColor = getEventColor(event.type);

        GradientDrawable indicatorBackground =
                new GradientDrawable();

        indicatorBackground.setColor(eventColor);
        indicatorBackground.setCornerRadius(dp(5));

        indicator.setBackground(indicatorBackground);

        card.addView(
                indicator,
                new LinearLayout.LayoutParams(dp(5), dp(48))
        );

        LinearLayout details = new LinearLayout(this);

        details.setOrientation(LinearLayout.VERTICAL);

        LinearLayout.LayoutParams detailParams =
                new LinearLayout.LayoutParams(
                        0,
                        -2,
                        1
                );

        detailParams.setMargins(dp(12), 0, dp(8), 0);

        card.addView(details, detailParams);

        TextView title = new TextView(this);

        title.setText(event.title);
        title.setTextColor(textColor);
        title.setTextSize(16);
        title.setTypeface(null, Typeface.BOLD);

        details.addView(title);

        TextView subtitle = new TextView(this);

        String info = event.type;

        if (event.type.equals("Reminder")) {

            if (!event.time.isEmpty()) {
                info += " • " + event.time;
            }

            if (event.completed) {
                info += " • Completed";
            }

        } else {

            info += String.format(
                    Locale.getDefault(),
                    " • RM %.2f",
                    event.amount
            );
        }

        subtitle.setText(info);
        subtitle.setTextColor(eventColor);
        subtitle.setTextSize(13);
        subtitle.setTypeface(null, Typeface.BOLD);

        details.addView(subtitle);

        if (!event.detail.trim().isEmpty()) {

            TextView description = new TextView(this);

            description.setText(event.detail);
            description.setTextColor(secondaryColor);
            description.setTextSize(13);

            LinearLayout.LayoutParams descriptionParams =
                    new LinearLayout.LayoutParams(-1, -2);

            descriptionParams.setMargins(0, dp(4), 0, 0);

            details.addView(description, descriptionParams);
        }

        return card;
    }

    private int getEventColor(String type) {

        if (type.equals("Reminder")) {
            return REMINDER_COLOR;
        }

        if (type.equals("Income")) {
            return INCOME_COLOR;
        }

        return EXPENSE_COLOR;
    }

    private String formatDateKey(Calendar calendar) {

        SimpleDateFormat format =
                new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());

        return format.format(calendar.getTime());
    }

    private int dp(int value) {

        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                getResources().getDisplayMetrics()
        );
    }

    private static class CalendarEvent {

        String date = "";
        String type = "";
        String title = "";
        String detail = "";
        String time = "";

        double amount = 0.0;

        boolean completed = false;
    }
}
