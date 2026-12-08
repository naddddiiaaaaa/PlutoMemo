package com.example.plutomemo.budget;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ImageButton;
import android.util.TypedValue;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.plutomemo.R;
import com.example.plutomemo.login.ThemeManager;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.Locale;

public class BudgetActivity extends AppCompatActivity {

    // Temporary storage for transactions
    public static ArrayList<Transaction> transactions = new ArrayList<>();

    private String appliedTheme;
    private TextView tvBalance, tvIncome, tvExpenses;
    private ImageButton btnBack;
    private LinearLayout transactionList;
    private MaterialButton fabAddTransaction;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.apply(this);
        appliedTheme = ThemeManager.getSaved(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_budget);
        com.example.plutomemo.login.BottomNavigation.bind(this, 3, true);

        btnBack = findViewById(R.id.backButton);
        btnBack.setOnClickListener(v -> finish());

        tvBalance = findViewById(R.id.tvBalance);
        tvIncome = findViewById(R.id.tvIncome);
        tvExpenses = findViewById(R.id.tvExpenses);
        transactionList = findViewById(R.id.transactionList);
        fabAddTransaction = findViewById(R.id.fabAddTransaction);

        fabAddTransaction.setOnClickListener(v -> {
            Intent intent = new Intent(
                    BudgetActivity.this,
                    AddTransactionActivity.class
            );
            startActivity(intent);
        });

        updateBudget();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!ThemeManager.getSaved(this).equals(appliedTheme)) {
            recreate();
            return;
        }
        updateBudget();
    }

    private void updateBudget() {

        double totalIncome = 0;
        double totalExpenses = 0;

        for (Transaction transaction : transactions) {

            if ("Income".equals(transaction.getType())) {
                totalIncome += transaction.getAmount();
            } else {
                totalExpenses += transaction.getAmount();
            }
        }

        double balance = totalIncome - totalExpenses;

        tvIncome.setText(String.format(
                Locale.getDefault(), "RM %.2f", totalIncome));

        tvExpenses.setText(String.format(
                Locale.getDefault(), "RM %.2f", totalExpenses));

        tvBalance.setText(String.format(
                Locale.getDefault(), "RM %.2f", balance));

        displayTransactions();
    }

    private void displayTransactions() {

        transactionList.removeAllViews();

        if (transactions.isEmpty()) {

            TextView emptyMessage = new TextView(this);
            emptyMessage.setText("No transactions yet");
            emptyMessage.setTextColor(themeColor(R.attr.plutoTextSecondary));
            emptyMessage.setTextSize(14);
            emptyMessage.setGravity(Gravity.CENTER);
            emptyMessage.setPadding(20, 40, 20, 40);

            transactionList.addView(emptyMessage);
            return;
        }

        // Display newest transactions first
        for (int i = transactions.size() - 1; i >= 0; i--) {

            final int transactionIndex = i;
            Transaction transaction = transactions.get(i);

            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.HORIZONTAL);
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setPadding(dp(14), dp(14), dp(14), dp(14));
            item.setBackground(createCardBackground());
            item.setElevation(dp(3));

            LinearLayout.LayoutParams itemParams =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    );

            itemParams.setMargins(0, 0, 0, dp(13));
            item.setLayoutParams(itemParams);

            // Category icon
            TextView iconText = new TextView(this);
            iconText.setText(getCategoryIcon(transaction.getCategory()));
            iconText.setTextSize(25);
            iconText.setGravity(Gravity.CENTER);
            iconText.setBackground(createIconBackground());

            LinearLayout.LayoutParams iconParams =
                    new LinearLayout.LayoutParams(dp(58), dp(58));

            iconParams.setMargins(0, 0, dp(13), 0);
            item.addView(iconText, iconParams);

            // Transaction details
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
            categoryText.setTextColor(themeColor(R.attr.plutoText));
            categoryText.setTextSize(15);
            categoryText.setTypeface(null, Typeface.BOLD);

            TextView detailText = new TextView(this);

            String description = transaction.getDescription();

            if (description == null || description.trim().isEmpty()) {
                description = transaction.getType();
            }

            detailText.setText(description);
            detailText.setTextColor(themeColor(R.attr.plutoTextSecondary));
            detailText.setTextSize(12);
            detailText.setMaxLines(1);

            TextView dateText = new TextView(this);
            dateText.setText(transaction.getDate());
            dateText.setTextColor(themeColor(R.attr.plutoTextSecondary));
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

            // Transaction amount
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

            // Tap a transaction to edit or delete it
            item.setOnClickListener(v ->
                    showTransactionOptions(transactionIndex)
            );

            transactionList.addView(item);
        }
    }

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
                        editTransaction(position);
                    } else if (which == 1) {
                        confirmDeleteTransaction(position);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void editTransaction(int position) {

        Intent intent = new Intent(
                BudgetActivity.this,
                AddTransactionActivity.class
        );

        intent.putExtra("edit_mode", true);
        intent.putExtra("transaction_index", position);

        startActivity(intent);
    }

    private void confirmDeleteTransaction(int position) {

        if (position < 0 || position >= transactions.size()) {
            return;
        }

        Transaction transaction = transactions.get(position);

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Delete Transaction")
                .setMessage(
                        "Are you sure you want to delete this "
                                + transaction.getCategory()
                                + " transaction?"
                )
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {

                    transactions.remove(position);

                    updateBudget();

                    android.widget.Toast.makeText(
                            this,
                            "Transaction deleted successfully!",
                            android.widget.Toast.LENGTH_SHORT
                    ).show();
                })
                .show();
    }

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

    private GradientDrawable createCardBackground() {

        GradientDrawable background = new GradientDrawable();
        background.setColor(themeColor(R.attr.plutoCard));
        background.setCornerRadius(dp(22));
        background.setStroke(dp(1), themeColor(R.attr.plutoBorder));

        return background;
    }

    private GradientDrawable createIconBackground() {

        GradientDrawable background = new GradientDrawable();
        background.setColor(themeColor(R.attr.plutoAccent2));
        background.setCornerRadius(dp(18));

        return background;
    }

    private int themeColor(int attribute) {
        TypedValue value = new TypedValue();
        getTheme().resolveAttribute(attribute, value, true);
        return value.data;
    }

    private int dp(int value) {
        return (int) (value * getResources()
                .getDisplayMetrics().density + 0.5f);
    }
}