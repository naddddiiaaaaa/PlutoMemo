package com.example.plutomemo.budget;

import android.app.DatePickerDialog;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.plutomemo.R;
import com.example.plutomemo.login.ThemeManager;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public class ExpenseBreakdownActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    private TextView tvSelectedMonth;
    private TextView tvTotalExpenses;
    private LinearLayout pieChartContainer;
    private LinearLayout expenseCategoryList;

    private Calendar selectedMonth = Calendar.getInstance();

    private final SimpleDateFormat transactionDateFormat =
            new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());

    private final SimpleDateFormat monthFormat =
            new SimpleDateFormat("MMMM yyyy", Locale.getDefault());

    private final int[] chartColors = {
            Color.rgb(146, 116, 200),
            Color.rgb(240, 166, 197),
            Color.rgb(119, 183, 161),
            Color.rgb(242, 182, 109),
            Color.rgb(128, 169, 214),
            Color.rgb(190, 140, 190),
            Color.rgb(220, 130, 115),
            Color.rgb(165, 170, 120),
            Color.rgb(130, 150, 180),
            Color.rgb(205, 175, 130)
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.apply(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_expense_breakdown);

        getWindow().setStatusBarColor(
                themeColor(R.attr.plutoPrimary)
        );

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        ImageButton btnBack = findViewById(R.id.btnBreakdownBack);
        tvSelectedMonth = findViewById(R.id.tvBreakdownMonth);
        tvTotalExpenses = findViewById(R.id.tvBreakdownTotal);
        pieChartContainer = findViewById(R.id.breakdownPieChart);
        expenseCategoryList = findViewById(R.id.breakdownCategoryList);

        btnBack.setOnClickListener(v -> finish());

        updateMonthLabel();

        tvSelectedMonth.setOnClickListener(v -> showMonthPicker());

        loadTransactionsFromFirebase();
    }

    private void loadTransactionsFromFirebase() {

        FirebaseUser user = mAuth.getCurrentUser();

        if (user == null) {
            Toast.makeText(
                    this,
                    "Please log in to view your expenses.",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        // Read-only access to the SAME existing transaction collection.
        db.collection("users")
                .document(user.getUid())
                .collection("transactions")
                .get()
                .addOnSuccessListener(snapshot -> {

                    ArrayList<Transaction> expenseTransactions =
                            new ArrayList<>();

                    for (QueryDocumentSnapshot document : snapshot) {

                        Transaction transaction =
                                document.toObject(Transaction.class);

                        transaction.setDocumentId(document.getId());

                        if ("Expense".equalsIgnoreCase(
                                transaction.getType())) {
                            expenseTransactions.add(transaction);
                        }
                    }

                    displayExpenseBreakdown(expenseTransactions);
                })
                .addOnFailureListener(e -> {

                    Toast.makeText(
                            this,
                            "Unable to load expenses: " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void updateMonthLabel() {
        tvSelectedMonth.setText(
                monthFormat.format(selectedMonth.getTime()) + " ▼"
        );
    }

    private void showMonthPicker() {

        DatePickerDialog picker = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {

                    selectedMonth.set(Calendar.YEAR, year);
                    selectedMonth.set(Calendar.MONTH, month);
                    selectedMonth.set(Calendar.DAY_OF_MONTH, 1);

                    updateMonthLabel();
                    loadTransactionsFromFirebase();
                },
                selectedMonth.get(Calendar.YEAR),
                selectedMonth.get(Calendar.MONTH),
                1
        );

        picker.show();
    }

    private boolean isTransactionInSelectedMonth(
            Transaction transaction) {

        try {
            Date transactionDate =
                    transactionDateFormat.parse(transaction.getDate());

            if (transactionDate == null) {
                return false;
            }

            Calendar transactionCalendar = Calendar.getInstance();
            transactionCalendar.setTime(transactionDate);

            return transactionCalendar.get(Calendar.MONTH)
                    == selectedMonth.get(Calendar.MONTH)
                    && transactionCalendar.get(Calendar.YEAR)
                    == selectedMonth.get(Calendar.YEAR);

        } catch (Exception e) {
            return false;
        }
    }

    private void displayExpenseBreakdown(
            ArrayList<Transaction> expenseTransactions) {

        LinkedHashMap<String, Double> categoryTotals =
                new LinkedHashMap<>();

        double totalExpenses = 0;

        for (Transaction transaction : expenseTransactions) {

            if (!isTransactionInSelectedMonth(transaction)) {
                continue;
            }

            String category = transaction.getCategory();

            if (category == null || category.trim().isEmpty()) {
                category = "Others";
            }

            double amount = transaction.getAmount();

            categoryTotals.put(
                    category,
                    categoryTotals.getOrDefault(category, 0.0) + amount
            );

            totalExpenses += amount;
        }

        tvTotalExpenses.setText(String.format(
                Locale.getDefault(),
                "RM %.2f",
                totalExpenses
        ));

        pieChartContainer.removeAllViews();
        expenseCategoryList.removeAllViews();

        if (categoryTotals.isEmpty() || totalExpenses <= 0) {

            TextView emptyMessage = new TextView(this);
            emptyMessage.setText(
                    "No expenses recorded for this month yet.\\n"
                            + "Add a transaction to see your spending breakdown."
            );
            emptyMessage.setTextColor(
                    themeColor(R.attr.plutoTextSecondary)
            );
            emptyMessage.setTextSize(14);
            emptyMessage.setGravity(Gravity.CENTER);
            emptyMessage.setPadding(dp(20), dp(45), dp(20), dp(45));

            pieChartContainer.addView(emptyMessage);
            return;
        }

        ArrayList<Map.Entry<String, Double>> categories =
                new ArrayList<>(categoryTotals.entrySet());

        categories.sort((a, b) ->
                Double.compare(b.getValue(), a.getValue())
        );

        ExpensePieChartView chart = new ExpensePieChartView(
                categories,
                totalExpenses
        );

        pieChartContainer.addView(
                chart,
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(270)
                )
        );

        for (int i = 0; i < categories.size(); i++) {

            Map.Entry<String, Double> entry = categories.get(i);

            double percentage =
                    (entry.getValue() / totalExpenses) * 100;

            addExpenseCategoryRow(
                    entry.getKey(),
                    entry.getValue(),
                    percentage,
                    chartColors[i % chartColors.length]
            );
        }
    }


    private void addExpenseCategoryRow(
            String category,
            double amount,
            double percentage,
            int color) {

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(5), dp(12), dp(5), dp(12));

        TextView icon = new TextView(this);
        icon.setText(getCategoryIcon(category));
        icon.setTextSize(20);
        icon.setGravity(Gravity.CENTER);

        GradientDrawable iconBackground = new GradientDrawable();
        iconBackground.setColor(Color.argb(
                35,
                Color.red(color),
                Color.green(color),
                Color.blue(color)
        ));
        iconBackground.setCornerRadius(dp(14));
        icon.setBackground(iconBackground);

        LinearLayout.LayoutParams iconParams =
                new LinearLayout.LayoutParams(dp(46), dp(46));
        iconParams.setMargins(0, 0, dp(13), 0);
        row.addView(icon, iconParams);

        TextView categoryName = new TextView(this);
        categoryName.setText(category);
        categoryName.setTextColor(themeColor(R.attr.plutoText));
        categoryName.setTextSize(14);
        categoryName.setTypeface(null, Typeface.BOLD);

        LinearLayout.LayoutParams nameParams =
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1
                );
        row.addView(categoryName, nameParams);

        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        details.setGravity(Gravity.END);
        details.setMinimumWidth(dp(110));

        LinearLayout.LayoutParams detailsParams =
                new LinearLayout.LayoutParams(
                        dp(110),
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        details.setLayoutParams(detailsParams);

        TextView amountText = new TextView(this);
        amountText.setText(String.format(
                Locale.getDefault(),
                "RM %.2f",
                amount
        ));
        amountText.setTextColor(themeColor(R.attr.plutoText));
        amountText.setTextSize(13);
        amountText.setTypeface(null, Typeface.BOLD);
        amountText.setSingleLine(true);
        amountText.setGravity(Gravity.END);

        TextView percentageText = new TextView(this);
        percentageText.setText(String.format(
                Locale.getDefault(),
                "%.1f%%",
                percentage
        ));
        percentageText.setTextColor(color);
        percentageText.setTextSize(12);
        percentageText.setTypeface(null, Typeface.BOLD);
        percentageText.setGravity(Gravity.END);

        details.addView(amountText);

        LinearLayout.LayoutParams percentageParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );
        percentageParams.topMargin = dp(3);

        details.addView(percentageText, percentageParams);

        row.addView(details);

        expenseCategoryList.addView(
                row,
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                )
        );

        View divider = new View(this);
        divider.setBackgroundColor(themeColor(R.attr.plutoBorder));

        expenseCategoryList.addView(
                divider,
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(1)
                )
        );
    }


    private class ExpensePieChartView extends View {

        private final Paint piePaint =
                new Paint(Paint.ANTI_ALIAS_FLAG);

        private final Paint badgePaint =
                new Paint(Paint.ANTI_ALIAS_FLAG);

        private final Paint borderPaint =
                new Paint(Paint.ANTI_ALIAS_FLAG);

        private final Paint iconPaint =
                new Paint(Paint.ANTI_ALIAS_FLAG);

        private final Paint percentagePaint =
                new Paint(Paint.ANTI_ALIAS_FLAG);

        private final ArrayList<Map.Entry<String, Double>> categories;
        private final double total;

        ExpensePieChartView(
                ArrayList<Map.Entry<String, Double>> categories,
                double total) {

            super(ExpenseBreakdownActivity.this);

            this.categories = categories;
            this.total = total;

            setLayerType(View.LAYER_TYPE_SOFTWARE, null);

            badgePaint.setStyle(Paint.Style.FILL);
            badgePaint.setColor(Color.WHITE);
            badgePaint.setShadowLayer(
                    dp(3), 0, dp(2), Color.argb(45, 0, 0, 0)
            );

            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeWidth(dp(2));

            iconPaint.setTextAlign(Paint.Align.CENTER);
            iconPaint.setTextSize(dp(17));

            percentagePaint.setTextSize(dp(11));
            percentagePaint.setTypeface(Typeface.DEFAULT_BOLD);
            percentagePaint.setColor(themeColor(R.attr.plutoText));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);

            if (total <= 0 || categories.isEmpty()) {
                return;
            }

            float centerX = getWidth() / 2f;
            float centerY = getHeight() / 2f;

            float radius = Math.min(
                    getWidth() * 0.22f,
                    getHeight() * 0.28f
            );

            RectF bounds = new RectF(
                    centerX - radius,
                    centerY - radius,
                    centerX + radius,
                    centerY + radius
            );

            float startAngle = -90f;

            // Draw pie slices.
            for (int i = 0; i < categories.size(); i++) {

                float sweepAngle = (float)
                        ((categories.get(i).getValue() / total) * 360f);

                piePaint.setColor(
                        chartColors[i % chartColors.length]
                );

                canvas.drawArc(
                        bounds,
                        startAngle,
                        sweepAngle,
                        true,
                        piePaint
                );

                startAngle += sweepAngle;
            }

            // Draw category badges and percentage labels.
            startAngle = -90f;

            for (int i = 0; i < categories.size(); i++) {

                String category = categories.get(i).getKey();
                double amount = categories.get(i).getValue();

                float sweepAngle = (float)
                        ((amount / total) * 360f);

                float middleAngle = startAngle + sweepAngle / 2f;
                double radians = Math.toRadians(middleAngle);

                int color = chartColors[i % chartColors.length];

                float badgeRadius = radius + dp(22);

                float badgeX = centerX
                        + (float) Math.cos(radians) * badgeRadius;

                float badgeY = centerY
                        + (float) Math.sin(radians) * badgeRadius;

                float badgeSize = dp(15);

                borderPaint.setColor(color);
                borderPaint.setStrokeWidth(dp(2));

                float lineStartX = centerX
                        + (float) Math.cos(radians) * (radius + dp(2));

                float lineStartY = centerY
                        + (float) Math.sin(radians) * (radius + dp(2));

                float lineEndX = centerX
                        + (float) Math.cos(radians) * (badgeRadius - badgeSize);

                float lineEndY = centerY
                        + (float) Math.sin(radians) * (badgeRadius - badgeSize);

                canvas.drawLine(
                        lineStartX, lineStartY,
                        lineEndX, lineEndY,
                        borderPaint
                );

                canvas.drawCircle(
                        badgeX, badgeY, badgeSize, badgePaint
                );

                canvas.drawCircle(
                        badgeX, badgeY, badgeSize, borderPaint
                );

                iconPaint.setTextSize(dp(17));

                Paint.FontMetrics metrics = iconPaint.getFontMetrics();

                float baseline = badgeY
                        - (metrics.ascent + metrics.descent) / 2f;

                canvas.drawText(
                        getCategoryIcon(category),
                        badgeX,
                        baseline,
                        iconPaint
                );

                String percentageText = String.format(
                        Locale.getDefault(),
                        "%.0f%%",
                        (amount / total) * 100
                );

                float directionX = (float) Math.cos(radians);
                float directionY = (float) Math.sin(radians);

                percentagePaint.setTextAlign(
                        directionX > 0.25f
                                ? Paint.Align.LEFT
                                : directionX < -0.25f
                                  ? Paint.Align.RIGHT
                                  : Paint.Align.CENTER
                );

                float labelX = badgeX + directionX * dp(24);
                float labelY = badgeY + directionY * dp(24);

                Paint.FontMetrics percentMetrics =
                        percentagePaint.getFontMetrics();

                labelY -= (
                        percentMetrics.ascent + percentMetrics.descent
                ) / 2f;

                canvas.drawText(
                        percentageText,
                        labelX,
                        labelY,
                        percentagePaint
                );

                startAngle += sweepAngle;
            }
        }
    }

    private String getCategoryIcon(String category) {

        if (category == null) return "✨";

        switch (category.toLowerCase(Locale.ROOT)) {
            case "food": return "🍔";
            case "daily": return "🛍️";
            case "transport": return "🚌";
            case "clothing": return "👕";
            case "entertainment": return "🎮";
            case "medical": return "💊";
            case "tax": return "🧾";
            case "pet": return "🐾";
            case "travel": return "✈️";
            case "beauty": return "💄";
            case "salary": return "💼";
            case "bonus": return "🎁";
            case "investment": return "📈";
            default: return "✨";
        }
    }

    private int themeColor(int attribute) {

        TypedValue value = new TypedValue();
        getTheme().resolveAttribute(attribute, value, true);
        return value.data;
    }

    private int dp(int value) {
        return (int) (
                value * getResources()
                        .getDisplayMetrics().density + 0.5f
        );
    }
}