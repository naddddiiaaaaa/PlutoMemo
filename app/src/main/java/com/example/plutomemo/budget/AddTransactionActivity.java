package com.example.plutomemo.budget;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.SharedPreferences;
import android.util.TypedValue;
import com.example.plutomemo.login.ThemeManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.plutomemo.R;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class AddTransactionActivity extends AppCompatActivity {

    private RadioGroup rgTransactionType;
    private EditText etAmount, etDescription, etDate;
    private Button btnSaveTransaction;
    private GridLayout categoryGrid;
    private TextView btnClose;
    private TextView tvPageTitle;
    private TextView tvPageSubtitle;

    private String selectedDate = "";
    private String selectedCategory = "";
    private String transactionType = "Expense";

    private int editIndex = -1;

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

    // Stores renamed default category names.
    private final HashMap<String, String> defaultCategoryNames =
            new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.apply(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_transaction);

        rgTransactionType = findViewById(R.id.rgTransactionType);
        etAmount = findViewById(R.id.etAmount);
        etDescription = findViewById(R.id.etDescription);
        etDate = findViewById(R.id.etDate);
        btnSaveTransaction = findViewById(R.id.btnSaveTransaction);
        categoryGrid = findViewById(R.id.categoryGrid);
        btnClose = findViewById(R.id.btnClose);
        tvPageTitle = findViewById(R.id.tvPageTitle);
        tvPageSubtitle = findViewById(R.id.tvPageSubtitle);

        btnClose.setOnClickListener(v -> finish());
        etDate.setOnClickListener(v -> openDatePicker());

        editIndex = getIntent().getIntExtra("transaction_index", -1);
        boolean isEditMode =
                getIntent().getBooleanExtra("edit_mode", false);

        if (isEditMode
                && editIndex >= 0
                && editIndex < BudgetActivity.transactions.size()) {

            loadTransactionForEditing();

        } else {
            editIndex = -1;

            Calendar today = Calendar.getInstance();

            SimpleDateFormat dateFormat =
                    new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());

            selectedDate = dateFormat.format(today.getTime());
            etDate.setText(selectedDate);
        }

        if (transactionType.equals("Income")) {
            rgTransactionType.check(R.id.rbIncome);
        } else {
            rgTransactionType.check(R.id.rbExpense);
        }

        loadAllCategories();
        displayCategories();

        rgTransactionType.setOnCheckedChangeListener((group, checkedId) -> {

            if (checkedId == R.id.rbIncome) {
                transactionType = "Income";
            } else {
                transactionType = "Expense";
            }

            selectedCategory = "";

            loadAllCategories();
            displayCategories();
        });

        btnSaveTransaction.setOnClickListener(v -> saveTransaction());
    }

    // -----------------------------------------
    // LOAD TRANSACTION FOR EDITING
    // -----------------------------------------

    private void loadTransactionForEditing() {

        Transaction transaction =
                BudgetActivity.transactions.get(editIndex);

        transactionType = transaction.getType();
        selectedCategory = transaction.getCategory();
        selectedDate = transaction.getDate();

        etAmount.setText(String.valueOf(transaction.getAmount()));
        etDescription.setText(transaction.getDescription());
        etDate.setText(selectedDate);

        tvPageTitle.setText("Edit Transaction");
        tvPageSubtitle.setText("Update the details of your transaction");
        btnSaveTransaction.setText("Update Transaction");
    }

    // -----------------------------------------
    // LOAD CATEGORY DATA
    // -----------------------------------------

    private void loadAllCategories() {
        loadCustomCategories();
        loadHiddenCategories();
        loadDefaultCategoryNames();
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
            JSONArray array = new JSONArray(savedCategories);

            for (int i = 0; i < array.length(); i++) {
                customCategories.add(array.getString(i));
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

        JSONArray array = new JSONArray();

        for (String category : customCategories) {
            array.put(category);
        }

        preferences.edit()
                .putString(key, array.toString())
                .apply();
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
            JSONArray array = new JSONArray(savedCategories);

            for (int i = 0; i < array.length(); i++) {
                hiddenCategories.add(array.getString(i));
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

        JSONArray array = new JSONArray();

        for (String category : hiddenCategories) {
            array.put(category);
        }

        preferences.edit()
                .putString(key, array.toString())
                .apply();
    }

    // Save renamed default categories using their original names as keys.
    private void loadDefaultCategoryNames() {

        defaultCategoryNames.clear();

        SharedPreferences preferences =
                getSharedPreferences("BudgetCategories", MODE_PRIVATE);

        String key = transactionType.equals("Expense")
                ? "renamed_expense_categories"
                : "renamed_income_categories";

        String savedNames = preferences.getString(key, "{}");

        try {
            JSONObject object = new JSONObject(savedNames);

            java.util.Iterator<String> keys = object.keys();

            while (keys.hasNext()) {
                String originalName = keys.next();
                defaultCategoryNames.put(
                        originalName,
                        object.getString(originalName)
                );
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void saveDefaultCategoryNames() {

        SharedPreferences preferences =
                getSharedPreferences("BudgetCategories", MODE_PRIVATE);

        String key = transactionType.equals("Expense")
                ? "renamed_expense_categories"
                : "renamed_income_categories";

        JSONObject object = new JSONObject();

        try {
            for (Map.Entry<String, String> entry
                    : defaultCategoryNames.entrySet()) {

                object.put(entry.getKey(), entry.getValue());
            }

        } catch (Exception e) {
            e.printStackTrace();
        }

        preferences.edit()
                .putString(key, object.toString())
                .apply();
    }

    private String getDefaultCategoryName(String originalName) {
        return defaultCategoryNames.getOrDefault(
                originalName,
                originalName
        );
    }

    // -----------------------------------------
    // DISPLAY CATEGORIES
    // -----------------------------------------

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

        // Display default categories using their current names.
        for (int i = 0; i < names.length; i++) {

            String originalName = names[i];
            String displayName = getDefaultCategoryName(originalName);

            if (!hiddenCategories.contains(originalName)) {
                addCategoryCard(
                        displayName,
                        icons[i],
                        false,
                        originalName
                );
            }
        }

        // Display custom categories.
        for (String category : customCategories) {
            addCategoryCard(category, "✨", false, null);
        }

        // Keep a previously selected category visible when editing.
        if (!selectedCategory.isEmpty()
                && !categoryIsCurrentlyDisplayed(selectedCategory)) {

            String originalName = findDefaultOriginalName(selectedCategory);

            addCategoryCard(
                    selectedCategory,
                    "✨",
                    false,
                    originalName
            );
        }

        // Add category button.
        addCategoryCard("Add category", "＋", true, null);
    }

    private boolean categoryIsCurrentlyDisplayed(String category) {

        String[] names = transactionType.equals("Expense")
                ? expenseNames : incomeNames;

        for (String originalName : names) {

            String displayName = getDefaultCategoryName(originalName);

            if (displayName.equalsIgnoreCase(category)
                    && !hiddenCategories.contains(originalName)) {
                return true;
            }
        }

        for (String custom : customCategories) {
            if (custom.equalsIgnoreCase(category)) {
                return true;
            }
        }

        return false;
    }

    // Finds the original name of a renamed default category.
    private String findDefaultOriginalName(String displayName) {

        String[] names = transactionType.equals("Expense")
                ? expenseNames : incomeNames;

        for (String originalName : names) {

            if (getDefaultCategoryName(originalName)
                    .equalsIgnoreCase(displayName)) {
                return originalName;
            }
        }

        return null;
    }

    // -----------------------------------------
    // CATEGORY CARDS
    // -----------------------------------------

    private void addCategoryCard(
            String category,
            String icon,
            boolean isAddButton,
            String originalDefaultName) {

        TextView card = new TextView(this);

        card.setText(icon + "\n" + category);
        card.setTextSize(13);
        card.setTextColor(themeColor(R.attr.plutoText));
        card.setGravity(Gravity.CENTER);
        card.setPadding(dp(5), dp(10), dp(5), dp(10));
        card.setMinHeight(dp(92));

        boolean isSelected = category.equals(selectedCategory)
                && !isAddButton;

        card.setTypeface(
                null,
                isSelected ? Typeface.BOLD : Typeface.NORMAL
        );

        card.setBackground(
                createCardBackground(isSelected, isAddButton)
        );

        GridLayout.LayoutParams params = new GridLayout.LayoutParams();

        params.width = 0;
        params.height = dp(100);
        params.columnSpec = GridLayout.spec(
                GridLayout.UNDEFINED, 1f
        );

        params.setMargins(dp(4), dp(4), dp(4), dp(4));
        card.setLayoutParams(params);

        // Single tap selects a category.
        card.setOnClickListener(v -> {

            if (isAddButton) {
                showAddCategoryDialog();

            } else {
                selectedCategory = category;
                displayCategories();
            }
        });

        // Long press opens edit/delete options for ALL categories.
        if (!isAddButton) {

            card.setOnLongClickListener(v -> {
                showCategoryOptions(category, originalDefaultName);
                return true;
            });
        }

        categoryGrid.addView(card);
    }

    // -----------------------------------------
    // EDIT AND DELETE CATEGORY
    // -----------------------------------------

    private void showCategoryOptions(
            String category,
            String originalDefaultName) {

        String[] options = {
                "Edit Category",
                "Delete Category",
                "Cancel"
        };

        new AlertDialog.Builder(this)
                .setTitle(category)
                .setItems(options, (dialog, which) -> {

                    if (which == 0) {
                        showEditCategoryDialog(
                                category,
                                originalDefaultName
                        );

                    } else if (which == 1) {
                        showDeleteCategoryConfirmation(
                                category,
                                originalDefaultName
                        );
                    }
                })
                .show();
    }

    private void showEditCategoryDialog(
            String oldCategory,
            String originalDefaultName) {

        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setText(oldCategory);
        input.setSelection(input.getText().length());
        input.setPadding(dp(14), dp(10), dp(14), dp(10));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Edit Category")
                .setMessage("Enter the new category name.")
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", null)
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

                        if (newCategory.equalsIgnoreCase(oldCategory)) {
                            dialog.dismiss();
                            return;
                        }

                        if (categoryExistsExcept(newCategory, oldCategory)) {
                            input.setError("This category already exists");
                            return;
                        }

                        // Rename a default category.
                        if (originalDefaultName != null) {

                            defaultCategoryNames.put(
                                    originalDefaultName,
                                    newCategory
                            );

                            saveDefaultCategoryNames();

                        } else {

                            // Rename a custom category.
                            int index = customCategories.indexOf(oldCategory);

                            if (index == -1) {
                                return;
                            }

                            customCategories.set(index, newCategory);
                            saveCustomCategories();
                        }

                        // Update the selected category.
                        if (selectedCategory.equals(oldCategory)) {
                            selectedCategory = newCategory;
                        }

                        // Update existing transactions using the old name.
                        updateTransactionCategory(
                                oldCategory,
                                newCategory
                        );

                        displayCategories();
                        dialog.dismiss();

                        Toast.makeText(
                                this,
                                "Category updated successfully!",
                                Toast.LENGTH_SHORT
                        ).show();
                    });
        });

        dialog.show();
    }

    private void showDeleteCategoryConfirmation(
            String category,
            String originalDefaultName) {

        new AlertDialog.Builder(this)
                .setTitle("Delete Category")
                .setMessage(
                        "Are you sure you want to remove \""
                                + category
                                + "\" from your categories?"
                )
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {

                    if (originalDefaultName != null) {

                        if (!hiddenCategories.contains(originalDefaultName)) {
                            hiddenCategories.add(originalDefaultName);
                        }

                        saveHiddenCategories();

                    } else {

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
    }

    private boolean categoryExistsExcept(
            String newCategory,
            String oldCategory) {

        String[] names = transactionType.equals("Expense")
                ? expenseNames : incomeNames;

        for (String originalName : names) {

            String displayName = getDefaultCategoryName(originalName);

            if (displayName.equalsIgnoreCase(newCategory)
                    && !displayName.equalsIgnoreCase(oldCategory)) {
                return true;
            }
        }

        for (String custom : customCategories) {

            if (custom.equalsIgnoreCase(newCategory)
                    && !custom.equalsIgnoreCase(oldCategory)) {
                return true;
            }
        }

        return false;
    }

    private void updateTransactionCategory(
            String oldCategory,
            String newCategory) {

        for (int i = 0; i < BudgetActivity.transactions.size(); i++) {

            Transaction transaction =
                    BudgetActivity.transactions.get(i);

            if (transaction.getType().equals(transactionType)
                    && transaction.getCategory().equals(oldCategory)) {

                Transaction updatedTransaction = new Transaction(
                        transaction.getType(),
                        transaction.getAmount(),
                        newCategory,
                        transaction.getDescription(),
                        transaction.getDate()
                );

                BudgetActivity.transactions.set(i, updatedTransaction);
            }
        }
    }

    // -----------------------------------------
    // CATEGORY CARD DESIGN
    // -----------------------------------------

    private GradientDrawable createCardBackground(
            boolean selected,
            boolean isAddButton) {

        GradientDrawable background = new GradientDrawable();

        if (isAddButton) {
            background.setColor(themeColor(R.attr.plutoBackground));
            background.setCornerRadius(dp(16));
            background.setStroke(
                    dp(1),
                    themeColor(R.attr.plutoPrimary)
            );

            return background;
        }

        background.setColor(
                selected
                        ? themeColor(R.attr.plutoAccent2)
                        : themeColor(R.attr.plutoCard)
        );

        background.setCornerRadius(dp(16));

        background.setStroke(
                selected ? dp(2) : dp(1),
                selected
                        ? themeColor(R.attr.plutoPrimary)
                        : themeColor(R.attr.plutoAccent2)
        );

        return background;
    }

    // -----------------------------------------
    // ADD NEW CATEGORY
    // -----------------------------------------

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

                        if (categoryExistsExcept(newCategory, "")) {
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

    // -----------------------------------------
    // DATE PICKER
    // -----------------------------------------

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

    // -----------------------------------------
    // SAVE TRANSACTION
    // -----------------------------------------

    private void saveTransaction() {

        String amountText = etAmount.getText().toString().trim();
        String description = etDescription.getText().toString().trim();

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

        Transaction updatedTransaction = new Transaction(
                transactionType,
                amount,
                selectedCategory,
                description,
                selectedDate
        );

        if (editIndex >= 0
                && editIndex < BudgetActivity.transactions.size()) {

            BudgetActivity.transactions.set(editIndex, updatedTransaction);

            Toast.makeText(
                    this,
                    "Transaction updated successfully!",
                    Toast.LENGTH_SHORT
            ).show();

        } else {

            BudgetActivity.transactions.add(updatedTransaction);

            Toast.makeText(
                    this,
                    "Transaction saved successfully!",
                    Toast.LENGTH_SHORT
            ).show();
        }

        finish();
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