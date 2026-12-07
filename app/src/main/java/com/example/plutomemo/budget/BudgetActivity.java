package com.example.plutomemo.budget;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.plutomemo.R;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;
import java.util.Locale;

public class BudgetActivity extends AppCompatActivity {

    // Temporary storage for transactions
    public static ArrayList<Transaction> transactions = new ArrayList<>();

    private TextView tvBalance, tvIncome, tvExpenses;
    private LinearLayout transactionList;
    private FloatingActionButton fabAddTransaction;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_budget);

        // Connect XML components
        tvBalance = findViewById(R.id.tvBalance);
        tvIncome = findViewById(R.id.tvIncome);
        tvExpenses = findViewById(R.id.tvExpenses);
        transactionList = findViewById(R.id.transactionList);
        fabAddTransaction = findViewById(R.id.fabAddTransaction);

        // Open Add Transaction page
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

        // Refresh the screen when returning from Add Transaction
        updateBudget();
    }

    private void updateBudget() {

        double totalIncome = 0;
        double totalExpenses = 0;

        // Calculate income and expenses
        for (Transaction transaction : transactions) {

            if (transaction.getType().equals("Income")) {
                totalIncome += transaction.getAmount();
            } else {
                totalExpenses += transaction.getAmount();
            }
        }

        double balance = totalIncome - totalExpenses;

        // Update summary amounts
        tvIncome.setText(String.format(
                Locale.getDefault(), "RM %.2f", totalIncome));

        tvExpenses.setText(String.format(
                Locale.getDefault(), "RM %.2f", totalExpenses));

        tvBalance.setText(String.format(
                Locale.getDefault(), "RM %.2f", balance));

        // Display transaction history
        displayTransactions();
    }

    private void displayTransactions() {

        transactionList.removeAllViews();

        if (transactions.isEmpty()) {

            TextView emptyMessage = new TextView(this);
            emptyMessage.setText("No transactions yet");
            emptyMessage.setTextColor(Color.rgb(163, 152, 184));
            emptyMessage.setTextSize(14);
            emptyMessage.setGravity(Gravity.CENTER);
            emptyMessage.setPadding(20, 40, 20, 40);

            transactionList.addView(emptyMessage);
            return;
        }

        // Display newest transactions first
        for (int i = transactions.size() - 1; i >= 0; i--) {

            Transaction transaction = transactions.get(i);

            // Main transaction card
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

            // Category and description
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
            categoryText.setTextColor(Color.rgb(73, 53, 111));
            categoryText.setTextSize(15);
            categoryText.setTypeface(null, Typeface.BOLD);

            TextView detailText = new TextView(this);

            String description = transaction.getDescription();

            if (description == null || description.trim().isEmpty()) {
                description = transaction.getType();
            }

            detailText.setText(description);
            detailText.setTextColor(Color.rgb(137, 123, 165));
            detailText.setTextSize(12);
            detailText.setMaxLines(1);

            TextView dateText = new TextView(this);
            dateText.setText(transaction.getDate());
            dateText.setTextColor(Color.rgb(163, 152, 184));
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

            String sign = transaction.getType().equals("Income")
                    ? "+ " : "- ";

            amountText.setText(sign + String.format(
                    Locale.getDefault(),
                    "RM %.2f",
                    transaction.getAmount()
            ));

            amountText.setTextSize(14);
            amountText.setTypeface(null, Typeface.BOLD);
            amountText.setGravity(Gravity.END);

            if (transaction.getType().equals("Income")) {
                amountText.setTextColor(Color.rgb(52, 123, 101));
            } else {
                amountText.setTextColor(Color.rgb(181, 106, 131));
            }

            item.addView(amountText);

            transactionList.addView(item);
        }
    }

    // Return an icon based on the transaction category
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

    // Rounded white transaction card
    private GradientDrawable createCardBackground() {

        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.WHITE);
        background.setCornerRadius(dp(22));
        background.setStroke(dp(1), Color.rgb(238, 231, 250));

        return background;
    }

    // Soft lilac background for category icon
    private GradientDrawable createIconBackground() {

        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.rgb(245, 239, 255));
        background.setCornerRadius(dp(18));

        return background;
    }

    // Convert dp to pixels
    private int dp(int value) {
        return (int) (value * getResources()
                .getDisplayMetrics().density + 0.5f);
    }
}
