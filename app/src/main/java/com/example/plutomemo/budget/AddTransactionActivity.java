
package com.example.plutomemo.budget;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.plutomemo.R;

import org.json.JSONArray;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Locale;

public class AddTransactionActivity extends AppCompatActivity {

    private RadioGroup rgTransactionType;
    private EditText etAmount, etDescription, etDate;
    private Button btnSaveTransaction;
    private GridLayout categoryGrid;
    private TextView btnClose;

    private String selectedDate = "";
    private String selectedCategory = "";
    private String transactionType = "Expense";

    private final String[] expenseNames = {
            "Food", "Daily", "Transport",
            "Clothing", "Entertainment", "Medical",
            "Tax", "Pet", "Travel", "Beauty"
    };

    private final String[] expenseIcons = {
            "🍔", "🛍️", "🚌",
            "👕", "🎮", "💊",
            "🧾", "🐾", "✈️", "💄"
    };

    private final String[] incomeNames = {
            "Salary", "Bonus", "Investment"
    };

    private final String[] incomeIcons = {
            "💼", "🎁", "📈"
    };

    private final ArrayList<String> customCategories = new ArrayList<>();
    private final ArrayList<String> hiddenCategories = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_transaction);

        rgTransactionType = findViewById(R.id.rgTransactionType);
        etAmount = findViewById(R.id.etAmount);
        etDescription = findViewById(R.id.etDescription);
        etDate = findViewById(R.id.etDate);
        btnSaveTransaction = findViewById(R.id.btnSaveTransaction);
        categoryGrid = findViewById(R.id.categoryGrid);
        btnClose = findViewById(R.id.btnClose);

        // Set today's date
        Calendar today = Calendar.getInstance();

        SimpleDateFormat dateFormat =
                new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());

        selectedDate = dateFormat.format(today.getTime());
        etDate.setText(selectedDate);

        // Close page
        btnClose.setOnClickListener(v -> finish());

        // Open date picker
        etDate.setOnClickListener(v -> openDatePicker());

        // Change categories when transaction type changes
        rgTransactionType.setOnCheckedChangeListener((group, checkedId) -> {

            if (checkedId == R.id.rbIncome) {
                transactionType = "Income";
            } else {
                transactionType = "Expense";
            }

            selectedCategory = "";
            loadCustomCategories();
            loadHiddenCategories();
            displayCategories();
        });

        // Load default categories and custom categories
        loadCustomCategories();
        displayCategories();

        // Save transaction
        btnSaveTransaction.setOnClickListener(v -> saveTransaction());
    }


    private void displayCategories() {

        categoryGrid.removeAllViews();

        String[] names;
        String[] icons;

        if (transactionType.equals("Expense")) {
            names = expenseNames;
            icons = expenseIcons;
        } else {
            names = incomeNames;
            icons = incomeIcons;
        }

        // Display default categories unless deleted
        for (int i = 0; i < names.length; i++) {

            if (!hiddenCategories.contains(names[i])) {
                addCategoryCard(names[i], icons[i], false);
            }
        }

        // Display custom categories
        for (String category : customCategories) {
            addCategoryCard(category, "✨", false);
        }

        // Add category button
        addCategoryCard("Add category", "＋", true);
    }


    private void addCategoryCard(
            String category,
            String icon,
            boolean isAddButton) {

        TextView card = new TextView(this);

        card.setText(icon + "\n" + category);
        card.setTextSize(13);
        card.setTextColor(Color.rgb(73, 53, 111));
        card.setGravity(Gravity.CENTER);
        card.setPadding(5, 10, 5, 10);
        card.setMinHeight(dp(92));

        boolean isSelected = category.equals(selectedCategory)
                && !isAddButton;

        card.setBackground(createCardBackground(isSelected));

        GridLayout.LayoutParams params =
                new GridLayout.LayoutParams();

        params.width = 0;
        params.height = dp(100);
        params.columnSpec = GridLayout.spec(
                GridLayout.UNDEFINED, 1f
        );

        params.setMargins(dp(4), dp(4), dp(4), dp(4));

        card.setLayoutParams(params);

        card.setOnClickListener(v -> {

            if (isAddButton) {
                showAddCategoryDialog();
            } else {
                selectedCategory = category;
                displayCategories();
            }
        });

        // Long-press any category to delete it
        if (!isAddButton) {

            card.setOnLongClickListener(v -> {

                new AlertDialog.Builder(this)
                        .setTitle("Delete Category")
                        .setMessage(
                                "Are you sure you want to remove \""
                                        + category + "\" from your categories?"
                        )
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Delete", (dialog, which) -> {

                            if (isDefaultCategory(category)) {

                                // Hide the original default category
                                if (!hiddenCategories.contains(category)) {
                                    hiddenCategories.add(category);
                                }

                                saveHiddenCategories();

                            } else {

                                // Remove custom category
                                customCategories.remove(category);
                                saveCustomCategories();
                            }

                            if (selectedCategory.equals(category)) {
                                selectedCategory = "";
                            }

                            displayCategories();

                            Toast.makeText(
                                    this,
                                    "Category deleted successfully!",
                                    Toast.LENGTH_SHORT
                            ).show();
                        })
                        .show();

                return true;
            });
        }

        categoryGrid.addView(card);
    }

    private GradientDrawable createCardBackground(boolean selected) {

        GradientDrawable background = new GradientDrawable();

        background.setColor(
                selected ? Color.rgb(233, 223, 255) : Color.WHITE
        );

        background.setCornerRadius(dp(16));

        background.setStroke(
                selected ? dp(2) : dp(1),
                selected
                        ? Color.rgb(146, 116, 200)
                        : Color.rgb(233, 223, 255)
        );

        return background;
    }

    private void showAddCategoryDialog() {

        EditText input = new EditText(this);
        if (transactionType.equals("Income")) {
            input.setHint("e.g. Part-time, Freelance, Allowance");
        } else {
            input.setHint("e.g. Education, Family, Household");
        }
        input.setSingleLine(true);
        input.setPadding(dp(14), dp(10), dp(14), dp(10));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Create New Category")
                .setMessage("Enter a name for your new category.")
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Add", null)
                .create();

        dialog.setOnShowListener(d -> {

            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(v -> {

                        String newCategory = input.getText()
                                .toString().trim();

                        if (newCategory.isEmpty()) {
                            input.setError("Please enter a category name");
                            return;
                        }

                        if (categoryExists(newCategory)) {
                            input.setError("This category already exists");
                            return;
                        }

                        customCategories.add(newCategory);
                        selectedCategory = newCategory;

                        saveCustomCategories();
                        displayCategories();

                        dialog.dismiss();

                        Toast.makeText(
                                this,
                                "Category added successfully!",
                                Toast.LENGTH_SHORT
                        ).show();
                    });
        });

        dialog.show();
    }

    private boolean categoryExists(String category) {

        String[] defaults = transactionType.equals("Expense")
                ? expenseNames : incomeNames;

        for (String name : defaults) {
            if (name.equalsIgnoreCase(category)) {
                return true;
            }
        }

        for (String name : customCategories) {
            if (name.equalsIgnoreCase(category)) {
                return true;
            }
        }

        return false;
    }

    private void loadCustomCategories() {

        customCategories.clear();

        SharedPreferences preferences =
                getSharedPreferences("BudgetCategories", MODE_PRIVATE);

        String key = transactionType.equals("Expense")
                ? "expense_categories"
                : "income_categories";

        String savedCategories = preferences.getString(key, "[]");

        try {
            JSONArray jsonArray = new JSONArray(savedCategories);

            for (int i = 0; i < jsonArray.length(); i++) {
                customCategories.add(jsonArray.getString(i));
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void saveCustomCategories() {

        SharedPreferences preferences =
                getSharedPreferences("BudgetCategories", MODE_PRIVATE);

        String key = transactionType.equals("Expense")
                ? "expense_categories"
                : "income_categories";

        JSONArray jsonArray = new JSONArray();

        for (String category : customCategories) {
            jsonArray.put(category);
        }

        preferences.edit()
                .putString(key, jsonArray.toString())
                .apply();
    }

    private void openDatePicker() {

        Calendar calendar = Calendar.getInstance();

        DatePickerDialog datePickerDialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {

                    Calendar selected = Calendar.getInstance();
                    selected.set(year, month, dayOfMonth);

                    SimpleDateFormat dateFormat =
                            new SimpleDateFormat(
                                    "dd/MM/yyyy",
                                    Locale.getDefault()
                            );

                    selectedDate = dateFormat.format(selected.getTime());
                    etDate.setText(selectedDate);
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );

        datePickerDialog.show();
    }

    private void saveTransaction() {

        String amountText = etAmount.getText().toString().trim();

        String description =
                etDescription.getText().toString().trim();

        if (amountText.isEmpty()) {
            etAmount.setError("Please enter an amount");
            etAmount.requestFocus();
            return;
        }

        double amount;

        try {
            amount = Double.parseDouble(amountText);
        } catch (NumberFormatException e) {
            etAmount.setError("Please enter a valid amount");
            etAmount.requestFocus();
            return;
        }

        if (amount <= 0) {
            etAmount.setError("Amount must be greater than zero");
            etAmount.requestFocus();
            return;
        }

        if (selectedCategory.isEmpty()) {
            Toast.makeText(
                    this,
                    "Please select a category",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        Transaction transaction = new Transaction(
                transactionType,
                amount,
                selectedCategory,
                description,
                selectedDate
        );

        BudgetActivity.transactions.add(transaction);

        Toast.makeText(
                this,
                "Transaction saved successfully!",
                Toast.LENGTH_SHORT
        ).show();

        finish();
    }

    private int dp(int value) {
        return (int) (value * getResources()
                .getDisplayMetrics().density + 0.5f);
    }


    private boolean isDefaultCategory(String category) {

        for (String name : expenseNames) {
            if (name.equals(category)) {
                return true;
            }
        }

        for (String name : incomeNames) {
            if (name.equals(category)) {
                return true;
            }
        }

        return false;
    }

    private void loadHiddenCategories() {

        hiddenCategories.clear();

        SharedPreferences preferences =
                getSharedPreferences("BudgetCategories", MODE_PRIVATE);

        String key = transactionType.equals("Expense")
                ? "hidden_expense_categories"
                : "hidden_income_categories";

        String savedCategories = preferences.getString(key, "[]");

        try {
            JSONArray jsonArray = new JSONArray(savedCategories);

            for (int i = 0; i < jsonArray.length(); i++) {
                hiddenCategories.add(jsonArray.getString(i));
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void saveHiddenCategories() {

        SharedPreferences preferences =
                getSharedPreferences("BudgetCategories", MODE_PRIVATE);

        String key = transactionType.equals("Expense")
                ? "hidden_expense_categories"
                : "hidden_income_categories";

        JSONArray jsonArray = new JSONArray();

        for (String category : hiddenCategories) {
            jsonArray.put(category);
        }

        preferences.edit()
                .putString(key, jsonArray.toString())
                .apply();
    }
}



