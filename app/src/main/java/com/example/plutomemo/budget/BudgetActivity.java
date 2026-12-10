package com.example.plutomemo.budget;

import android.app.DatePickerDialog;
import android.content.Intent;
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
import com.google.android.material.button.MaterialButton;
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

public class BudgetActivity extends AppCompatActivity {

    public static ArrayList<Transaction> transactions = new ArrayList<>();

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    private String appliedTheme;

    private TextView tvBalance;
    private TextView tvIncome;
    private TextView tvExpenses;
    private TextView tvSelectedMonth;

    private TextView tvExpenseBreakdownTotal;

    private ImageButton btnBack;

    private LinearLayout transactionList;
    private LinearLayout pieChartContainer;
    private LinearLayout expenseCategoryList;

    private MaterialButton fabAddTransaction;

    // Button to open the separate Expense Breakdown page.
    private MaterialButton btnViewExpenseBreakdown;

    private Calendar selectedMonth = Calendar.getInstance();

    private final SimpleDateFormat transactionDateFormat =
            new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());

    private final SimpleDateFormat monthFormat =
            new SimpleDateFormat("MMMM yyyy", Locale.getDefault());

    // Different colours for each expense category.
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
        appliedTheme = ThemeManager.getSaved(this);

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_budget);

        getWindow().setStatusBarColor(
                themeColor(R.attr.plutoPrimary)
        );

        com.example.plutomemo.login.BottomNavigation.bind(
                this, 3, true
        );

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        btnBack = findViewById(R.id.backButton);

        tvBalance = findViewById(R.id.tvBalance);
        tvIncome = findViewById(R.id.tvIncome);
        tvExpenses = findViewById(R.id.tvExpenses);
        tvSelectedMonth = findViewById(R.id.tvSelectedMonth);

        transactionList = findViewById(R.id.transactionList);

        fabAddTransaction = findViewById(R.id.fabAddTransaction);

        // Expense Breakdown navigation button.
        btnViewExpenseBreakdown =
                findViewById(R.id.btnViewExpenseBreakdown);

        btnViewExpenseBreakdown.setOnClickListener(v -> {

            Intent intent = new Intent(
                    BudgetActivity.this,
                    ExpenseBreakdownActivity.class
            );

            startActivity(intent);
        });

        // Existing chart views are retained for compatibility
        // with the existing displayExpenseBreakdown() method.
        tvExpenseBreakdownTotal =
                findViewById(R.id.tvExpenseBreakdownTotal);

        pieChartContainer =
                findViewById(R.id.pieChartContainer);

        expenseCategoryList =
                findViewById(R.id.expenseCategoryList);

        btnBack.setOnClickListener(v -> finish());

        updateMonthLabel();

        tvSelectedMonth.setOnClickListener(
                v -> showMonthPicker()
        );

        fabAddTransaction.setOnClickListener(v -> {

            Intent intent = new Intent(
                    BudgetActivity.this,
                    AddTransactionActivity.class
            );

            startActivity(intent);
        });

        loadTransactionsFromFirebase();
    }


    @Override
    protected void onResume() {

        super.onResume();

        if (!ThemeManager.getSaved(this).equals(appliedTheme)) {
            recreate();
            return;
        }

        loadTransactionsFromFirebase();
    }


    // -----------------------------------------
    // FIRESTORE
    // -----------------------------------------

    private void loadTransactionsFromFirebase() {

        FirebaseUser user = mAuth.getCurrentUser();

        if (user == null) {

            Toast.makeText(
                    this,
                    "Please log in to view your transactions.",
                    Toast.LENGTH_SHORT
            ).show();

            transactions.clear();
            updateBudget();
            return;
        }

        db.collection("users")
                .document(user.getUid())
                .collection("transactions")
                .get()
                .addOnSuccessListener(querySnapshot -> {

                    transactions.clear();

                    for (QueryDocumentSnapshot document : querySnapshot) {

                        Transaction transaction =
                                document.toObject(Transaction.class);

                        transaction.setDocumentId(document.getId());

                        transactions.add(transaction);
                    }

                    updateBudget();
                })
                .addOnFailureListener(e -> {

                    Toast.makeText(
                            this,
                            "Unable to load transactions: " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();

                    updateBudget();
                });
    }


    private void deleteTransactionFromFirebase(
            Transaction transaction,
            int position
    ) {

        FirebaseUser user = mAuth.getCurrentUser();

        if (user == null) {

            Toast.makeText(
                    this,
                    "Please log in again.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        String documentId = transaction.getDocumentId();

        if (documentId == null || documentId.trim().isEmpty()) {

            Toast.makeText(
                    this,
                    "Transaction ID is missing. Please refresh and try again.",
                    Toast.LENGTH_LONG
            ).show();

            return;
        }

        db.collection("users")
                .document(user.getUid())
                .collection("transactions")
                .document(documentId)
                .delete()
                .addOnSuccessListener(unused -> {

                    if (position >= 0 && position < transactions.size()) {
                        transactions.remove(position);
                    }

                    updateBudget();

                    Toast.makeText(
                            this,
                            "Transaction deleted successfully!",
                            Toast.LENGTH_SHORT
                    ).show();
                })
                .addOnFailureListener(e -> {

                    Toast.makeText(
                            this,
                            "Unable to delete transaction: " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }


    // -----------------------------------------
    // MONTH SELECTOR
    // -----------------------------------------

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
                    updateBudget();
                },
                selectedMonth.get(Calendar.YEAR),
                selectedMonth.get(Calendar.MONTH),
                1
        );

        picker.show();
    }


    private boolean isTransactionInSelectedMonth(
            Transaction transaction
    ) {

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


    // -----------------------------------------
    // UPDATE BUDGET TOTALS
    // -----------------------------------------

    private void updateBudget() {

        double totalIncome = 0;
        double totalExpenses = 0;

        for (Transaction transaction : transactions) {

            if (!isTransactionInSelectedMonth(transaction)) {
                continue;
            }

            if ("Income".equals(transaction.getType())) {

                totalIncome += transaction.getAmount();

            } else if ("Expense".equals(transaction.getType())) {

                totalExpenses += transaction.getAmount();
            }
        }

        double balance = totalIncome - totalExpenses;

        tvIncome.setText(String.format(
                Locale.getDefault(),
                "RM %.2f",
                totalIncome
        ));

        tvExpenses.setText(String.format(
                Locale.getDefault(),
                "RM %.2f",
                totalExpenses
        ));

        tvBalance.setText(String.format(
                Locale.getDefault(),
                "RM %.2f",
                balance
        ));

        displayExpenseBreakdown();
        displayTransactions();
    }


    // -----------------------------------------
    // EXPENSE BREAKDOWN
    // -----------------------------------------

    private void displayExpenseBreakdown() {

        LinkedHashMap<String, Double> categoryTotals =
                new LinkedHashMap<>();

        double totalExpenses = 0;

        for (Transaction transaction : transactions) {

            if (!"Expense".equalsIgnoreCase(transaction.getType())) {
                continue;
            }

            if (!isTransactionInSelectedMonth(transaction)) {
                continue;
            }

            String category = transaction.getCategory();

            if (category == null || category.trim().isEmpty()) {
                category = "Others";
            }

            double amount = transaction.getAmount();

            double currentTotal = categoryTotals.containsKey(category)
                    ? categoryTotals.get(category)
                    : 0.0;

            categoryTotals.put(category, currentTotal + amount);

            totalExpenses += amount;
        }

        tvExpenseBreakdownTotal.setText(String.format(
                Locale.getDefault(),
                "Total expenses: RM %.2f",
                totalExpenses
        ));

        pieChartContainer.removeAllViews();
        expenseCategoryList.removeAllViews();

        if (categoryTotals.isEmpty() || totalExpenses <= 0) {

            TextView emptyMessage = new TextView(this);

            emptyMessage.setText(
                    "No expenses recorded for this month yet."
            );

            emptyMessage.setTextColor(
                    themeColor(R.attr.plutoTextSecondary)
            );

            emptyMessage.setTextSize(13);
            emptyMessage.setGravity(Gravity.CENTER);

            emptyMessage.setPadding(
                    dp(12), dp(35), dp(12), dp(35)
            );

            pieChartContainer.addView(emptyMessage);

            return;
        }

        ArrayList<Map.Entry<String, Double>> categories =
                new ArrayList<>(categoryTotals.entrySet());

        categories.sort((a, b) ->
                Double.compare(b.getValue(), a.getValue())
        );

        ExpensePieChartView pieChart =
                new ExpensePieChartView(
                        this,
                        categories,
                        totalExpenses
                );

        pieChartContainer.addView(
                pieChart,
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(220)
                )
        );

        for (int i = 0; i < categories.size(); i++) {

            Map.Entry<String, Double> entry = categories.get(i);

            String category = entry.getKey();
            double amount = entry.getValue();

            double percentage =
                    (amount / totalExpenses) * 100;

            addExpenseCategoryRow(
                    category,
                    amount,
                    percentage,
                    chartColors[i % chartColors.length]
            );
        }
    }


    // -----------------------------------------
    // CATEGORY BREAKDOWN ROW
    // -----------------------------------------

    private void addExpenseCategoryRow(
            String category,
            double amount,
            double percentage,
            int color
    ) {

        LinearLayout row = new LinearLayout(this);

        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        row.setPadding(
                dp(4), dp(10), dp(4), dp(10)
        );

        TextView icon = new TextView(this);

        icon.setText(getCategoryIcon(category));
        icon.setTextSize(19);
        icon.setGravity(Gravity.CENTER);

        GradientDrawable iconBackground =
                new GradientDrawable();

        iconBackground.setColor(
                Color.argb(
                        35,
                        Color.red(color),
                        Color.green(color),
                        Color.blue(color)
                )
        );

        iconBackground.setCornerRadius(dp(13));
        icon.setBackground(iconBackground);

        LinearLayout.LayoutParams iconParams =
                new LinearLayout.LayoutParams(
                        dp(43), dp(43)
                );

        iconParams.setMargins(0, 0, dp(12), 0);

        row.addView(icon, iconParams);

        TextView categoryName = new TextView(this);

        categoryName.setText(category);
        categoryName.setTextColor(
                themeColor(R.attr.plutoText)
        );

        categoryName.setTextSize(14);
        categoryName.setTypeface(null, Typeface.BOLD);

        LinearLayout.LayoutParams nameParams =
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1
                );

        row.addView(categoryName, nameParams);

        LinearLayout amountDetails = new LinearLayout(this);

        amountDetails.setOrientation(LinearLayout.VERTICAL);
        amountDetails.setGravity(Gravity.END);

        TextView amountText = new TextView(this);

        amountText.setText(String.format(
                Locale.getDefault(),
                "RM %.2f",
                amount
        ));

        amountText.setTextColor(
                themeColor(R.attr.plutoText)
        );

        amountText.setTextSize(13);
        amountText.setTypeface(null, Typeface.BOLD);

        TextView percentageText = new TextView(this);

        percentageText.setText(String.format(
                Locale.getDefault(),
                "%.1f%%",
                percentage
        ));

        percentageText.setTextColor(color);
        percentageText.setTextSize(12);
        percentageText.setTypeface(null, Typeface.BOLD);

        amountDetails.addView(amountText);

        LinearLayout.LayoutParams percentageParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        percentageParams.topMargin = dp(3);

        amountDetails.addView(
                percentageText,
                percentageParams
        );

        row.addView(amountDetails);

        expenseCategoryList.addView(row);
    }


    // -----------------------------------------
    // CUSTOM PIE CHART
    // -----------------------------------------

    private class ExpensePieChartView extends View {

        private final Paint piePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint badgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint percentagePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        private final ArrayList<Map.Entry<String, Double>> categories;
        private final double total;

        public ExpensePieChartView(
                android.content.Context context,
                ArrayList<Map.Entry<String, Double>> categories,
                double total
        ) {
            super(context);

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

            RectF chartBounds = new RectF(
                    centerX - radius,
                    centerY - radius,
                    centerX + radius,
                    centerY + radius
            );

            float startAngle = -90f;

            // Draw pie slices.
            for (int i = 0; i < categories.size(); i++) {

                double amount = categories.get(i).getValue();

                float sweepAngle = (float)
                        ((amount / total) * 360f);

                int color = chartColors[i % chartColors.length];

                piePaint.setColor(color);
                piePaint.setStyle(Paint.Style.FILL);

                canvas.drawArc(
                        chartBounds,
                        startAngle,
                        sweepAngle,
                        true,
                        piePaint
                );

                startAngle += sweepAngle;
            }

            // Draw category badges and percentages.
            startAngle = -90f;

            for (int i = 0; i < categories.size(); i++) {

                String category = categories.get(i).getKey();
                double amount = categories.get(i).getValue();

                float sweepAngle = (float)
                        ((amount / total) * 360f);

                float middleAngle = startAngle + sweepAngle / 2f;

                double radians = Math.toRadians(middleAngle);

                int color = chartColors[i % chartColors.length];

                double percentage = (amount / total) * 100;

                float badgeRadius = radius + dp(22);

                float badgeX = centerX
                        + (float) Math.cos(radians) * badgeRadius;

                float badgeY = centerY
                        + (float) Math.sin(radians) * badgeRadius;

                float badgeSize = dp(15);

                float lineStartX = centerX
                        + (float) Math.cos(radians) * (radius + dp(2));

                float lineStartY = centerY
                        + (float) Math.sin(radians) * (radius + dp(2));

                float lineEndX = centerX
                        + (float) Math.cos(radians) * (badgeRadius - badgeSize);

                float lineEndY = centerY
                        + (float) Math.sin(radians) * (badgeRadius - badgeSize);

                borderPaint.setColor(color);
                borderPaint.setStrokeWidth(dp(2));

                canvas.drawLine(
                        lineStartX,
                        lineStartY,
                        lineEndX,
                        lineEndY,
                        borderPaint
                );

                canvas.drawCircle(
                        badgeX,
                        badgeY,
                        badgeSize,
                        badgePaint
                );

                borderPaint.setColor(color);

                canvas.drawCircle(
                        badgeX,
                        badgeY,
                        badgeSize,
                        borderPaint
                );

                iconPaint.setTextSize(dp(17));

                Paint.FontMetrics iconMetrics = iconPaint.getFontMetrics();

                float iconBaseline = badgeY
                        - (iconMetrics.ascent + iconMetrics.descent) / 2f;

                canvas.drawText(
                        getCategoryIcon(category),
                        badgeX,
                        iconBaseline,
                        iconPaint
                );

                String percentageText = String.format(
                        Locale.getDefault(),
                        "%.0f%%",
                        percentage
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


    // -----------------------------------------
    // DISPLAY TRANSACTIONS
    // -----------------------------------------

    private void displayTransactions() {

        transactionList.removeAllViews();

        ArrayList<Integer> filteredIndexes = new ArrayList<>();

        for (int i = 0; i < transactions.size(); i++) {

            if (isTransactionInSelectedMonth(transactions.get(i))) {
                filteredIndexes.add(i);
            }
        }

        if (filteredIndexes.isEmpty()) {

            TextView emptyMessage = new TextView(this);

            emptyMessage.setText(
                    "No transactions for this month"
            );

            emptyMessage.setTextColor(
                    themeColor(R.attr.plutoTextSecondary)
            );

            emptyMessage.setTextSize(14);
            emptyMessage.setGravity(Gravity.CENTER);

            emptyMessage.setPadding(
                    dp(20), dp(40), dp(20), dp(40)
            );

            transactionList.addView(emptyMessage);

            return;
        }

        for (int i = filteredIndexes.size() - 1; i >= 0; i--) {

            final int transactionIndex = filteredIndexes.get(i);

            Transaction transaction = transactions.get(transactionIndex);

            LinearLayout item = new LinearLayout(this);

            item.setOrientation(LinearLayout.HORIZONTAL);
            item.setGravity(Gravity.CENTER_VERTICAL);

            item.setPadding(
                    dp(14), dp(14), dp(14), dp(14)
            );

            item.setBackground(createCardBackground());
            item.setElevation(dp(3));

            LinearLayout.LayoutParams itemParams =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    );

            itemParams.setMargins(0, 0, 0, dp(13));
            item.setLayoutParams(itemParams);

            TextView iconText = new TextView(this);

            iconText.setText(getCategoryIcon(transaction.getCategory()));
            iconText.setTextSize(25);
            iconText.setGravity(Gravity.CENTER);
            iconText.setBackground(createIconBackground());

            LinearLayout.LayoutParams iconParams =
                    new LinearLayout.LayoutParams(dp(58), dp(58));

            iconParams.setMargins(0, 0, dp(13), 0);

            item.addView(iconText, iconParams);

            LinearLayout details = new LinearLayout(this);

            details.setOrientation(LinearLayout.VERTICAL);
            details.setGravity(Gravity.CENTER_VERTICAL);

            LinearLayout.LayoutParams detailsParams =
                    new LinearLayout.LayoutParams(
                            0,
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            1
                    );

            TextView categoryText = new TextView(this);

            categoryText.setText(transaction.getCategory());
            categoryText.setTextColor(
                    themeColor(R.attr.plutoText)
            );

            categoryText.setTextSize(15);
            categoryText.setTypeface(null, Typeface.BOLD);

            TextView detailText = new TextView(this);

            String description = transaction.getDescription();

            if (description == null || description.trim().isEmpty()) {
                description = transaction.getType();
            }

            detailText.setText(description);

            detailText.setTextColor(
                    themeColor(R.attr.plutoTextSecondary)
            );

            detailText.setTextSize(12);
            detailText.setMaxLines(1);

            TextView dateText = new TextView(this);

            dateText.setText(transaction.getDate());

            dateText.setTextColor(
                    themeColor(R.attr.plutoTextSecondary)
            );

            dateText.setTextSize(11);

            LinearLayout.LayoutParams detailMargin =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    );

            detailMargin.topMargin = dp(4);

            details.addView(categoryText);
            details.addView(detailText, detailMargin);

            LinearLayout.LayoutParams dateMargin =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    );

            dateMargin.topMargin = dp(3);

            details.addView(dateText, dateMargin);

            item.addView(details, detailsParams);

            TextView amountText = new TextView(this);

            String sign = "Income".equals(transaction.getType())
                    ? "+ " : "- ";

            amountText.setText(sign + String.format(
                    Locale.getDefault(),
                    "RM %.2f",
                    transaction.getAmount()
            ));

            amountText.setTextSize(14);
            amountText.setTypeface(null, Typeface.BOLD);
            amountText.setGravity(Gravity.END);

            if ("Income".equals(transaction.getType())) {

                amountText.setTextColor(Color.rgb(52, 123, 101));

            } else {

                amountText.setTextColor(Color.rgb(181, 106, 131));
            }

            item.addView(amountText);

            item.setOnClickListener(v ->
                    showTransactionOptions(transactionIndex)
            );

            transactionList.addView(item);
        }
    }


    // -----------------------------------------
    // EDIT / DELETE OPTIONS
    // -----------------------------------------

    private void showTransactionOptions(int position) {

        if (position < 0 || position >= transactions.size()) {
            return;
        }

        Transaction transaction = transactions.get(position);

        String[] options = {
                "Edit Transaction",
                "Delete Transaction"
        };

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(transaction.getCategory())
                .setItems(options, (dialog, which) -> {

                    if (which == 0) {

                        editTransaction(transaction);

                    } else if (which == 1) {

                        confirmDeleteTransaction(transaction, position);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }


    private void editTransaction(Transaction transaction) {

        if (transaction.getDocumentId() == null
                || transaction.getDocumentId().trim().isEmpty()) {

            Toast.makeText(
                    this,
                    "Transaction ID is missing. Please refresh and try again.",
                    Toast.LENGTH_LONG
            ).show();

            return;
        }

        Intent intent = new Intent(
                BudgetActivity.this,
                AddTransactionActivity.class
        );

        intent.putExtra("edit_mode", true);

        intent.putExtra(
                "transaction_document_id",
                transaction.getDocumentId()
        );

        startActivity(intent);
    }


    private void confirmDeleteTransaction(
            Transaction transaction,
            int position
    ) {

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Delete Transaction")
                .setMessage(
                        "Are you sure you want to delete this "
                                + transaction.getCategory()
                                + " transaction?"
                )
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) ->
                        deleteTransactionFromFirebase(transaction, position)
                )
                .show();
    }


    // -----------------------------------------
    // CATEGORY ICONS
    // -----------------------------------------

    private String getCategoryIcon(String category) {

        if (category == null) {
            return "✨";
        }

        switch (category.toLowerCase(Locale.ROOT)) {

            case "food":
                return "🍔";

            case "daily":
                return "🛍️";

            case "transport":
                return "🚌";

            case "clothing":
                return "👕";

            case "entertainment":
                return "🎮";

            case "medical":
                return "💊";

            case "tax":
                return "🧾";

            case "pet":
                return "🐾";

            case "travel":
                return "✈️";

            case "beauty":
                return "💄";

            case "salary":
                return "💼";

            case "bonus":
                return "🎁";

            case "investment":
                return "📈";

            default:
                return "✨";
        }
    }


    // -----------------------------------------
    // CARD DESIGN
    // -----------------------------------------

    private GradientDrawable createCardBackground() {

        GradientDrawable background = new GradientDrawable();

        background.setColor(
                themeColor(R.attr.plutoCard)
        );

        background.setCornerRadius(dp(22));

        background.setStroke(
                dp(1),
                themeColor(R.attr.plutoBorder)
        );

        return background;
    }


    private GradientDrawable createIconBackground() {

        GradientDrawable background = new GradientDrawable();

        background.setColor(
                themeColor(R.attr.plutoAccent2)
        );

        background.setCornerRadius(dp(18));

        return background;
    }


    // -----------------------------------------
    // THEME AND DP HELPERS
    // -----------------------------------------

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
