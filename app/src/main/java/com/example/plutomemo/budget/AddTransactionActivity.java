package com.example.plutomemo.budget;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.SharedPreferences;
import android.util.TypedValue;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.plutomemo.R;
import com.example.plutomemo.login.ThemeManager;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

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

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    private String selectedDate = "";
    private String selectedCategory = "";
    private String transactionType = "Expense";

    private String editDocumentId = null;
    private boolean isEditMode = false;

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

    private final HashMap<String, String> defaultCategoryNames =
            new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        ThemeManager.apply(this);
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_add_transaction);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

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

        isEditMode = getIntent().getBooleanExtra("edit_mode", false);

        if (isEditMode) {

            editDocumentId = getIntent().getStringExtra(
                    "transaction_document_id"
            );

            if (editDocumentId == null || editDocumentId.trim().isEmpty()) {

                Toast.makeText(
                        this,
                        "Transaction ID is missing.",
                        Toast.LENGTH_LONG
                ).show();

                finish();
                return;
            }

            if (!loadTransactionForEditing()) {

                Toast.makeText(
                        this,
                        "Unable to find this transaction. Please return and try again.",
                        Toast.LENGTH_LONG
                ).show();

                finish();
                return;
            }

        } else {

            Calendar today = Calendar.getInstance();

            SimpleDateFormat dateFormat =
                    new SimpleDateFormat(
                            "dd/MM/yyyy",
                            Locale.getDefault()
                    );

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

    private boolean loadTransactionForEditing() {

        Transaction transaction = null;

        for (Transaction item : BudgetActivity.transactions) {

            if (editDocumentId.equals(item.getDocumentId())) {
                transaction = item;
                break;
            }
        }

        if (transaction == null) {
            return false;
        }

        transactionType = transaction.getType();
        selectedCategory = transaction.getCategory();
        selectedDate = transaction.getDate();

        etAmount.setText(String.valueOf(transaction.getAmount()));
        etDescription.setText(transaction.getDescription());
        etDate.setText(selectedDate);

        tvPageTitle.setText("Edit Transaction");
        tvPageSubtitle.setText("Update the details of your transaction");
        btnSaveTransaction.setText("Update Transaction");

        return true;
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

        for (String category : customCategories) {
            addCategoryCard(category, "✨", false, null);
        }

        if (!selectedCategory.isEmpty()
                && !categoryIsCurrentlyDisplayed(selectedCategory)) {

            String originalName =
                    findDefaultOriginalName(selectedCategory);

            addCategoryCard(
                    selectedCategory,
                    "✨",
                    false,
                    originalName
            );
        }

        addCategoryCard("Add Category", "＋", true, null);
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

        boolean isSelected = category.equals(selectedCategory)
                && !isAddButton;

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(dp(4), dp(7), dp(4), dp(6));
        card.setMinimumHeight(dp(88));

        card.setBackground(
                createCardBackground(isSelected, isAddButton)
        );

        // Three-dot menu for normal categories.
        if (!isAddButton) {

            TextView menuButton = new TextView(this);

            menuButton.setText("⋮");
            menuButton.setTextSize(20);
            menuButton.setTextColor(
                    themeColor(R.attr.plutoTextSecondary)
            );
            menuButton.setGravity(Gravity.CENTER);
            menuButton.setPadding(dp(8), 0, dp(8), 0);
            menuButton.setContentDescription(
                    "Options for " + category
            );

            LinearLayout.LayoutParams menuParams =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            dp(23)
                    );

            menuParams.gravity = Gravity.END;

            card.addView(menuButton, menuParams);

            menuButton.setOnClickListener(v -> {

                PopupMenu popupMenu = new PopupMenu(
                        AddTransactionActivity.this,
                        menuButton
                );

                popupMenu.getMenu().add("Edit");
                popupMenu.getMenu().add("Delete");
                popupMenu.getMenu().add("Cancel");

                popupMenu.setOnMenuItemClickListener(menuItem -> {

                    String action = menuItem.getTitle().toString();

                    if (action.equals("Edit")) {

                        showEditCategoryDialog(
                                category,
                                originalDefaultName
                        );

                        return true;

                    } else if (action.equals("Delete")) {

                        showDeleteCategoryConfirmation(
                                category,
                                originalDefaultName
                        );

                        return true;
                    }

                    return true;
                });

                popupMenu.show();
            });
        }

        // Category icon.
        TextView iconView = new TextView(this);
        iconView.setText(icon);
        iconView.setTextSize(isAddButton ? 25 : 23);
        iconView.setGravity(Gravity.CENTER);

        LinearLayout.LayoutParams iconParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        iconParams.bottomMargin = dp(4);
        card.addView(iconView, iconParams);

        // Category name.
        TextView nameView = new TextView(this);
        nameView.setText(category);
        nameView.setTextSize(11);
        nameView.setGravity(Gravity.CENTER);
        nameView.setMaxLines(2);
        nameView.setTypeface(
                null,
                isSelected || isAddButton
                        ? Typeface.BOLD
                        : Typeface.NORMAL
        );

        nameView.setTextColor(
                isAddButton || isSelected
                        ? themeColor(R.attr.plutoPrimary)
                        : themeColor(R.attr.plutoText)
        );

        card.addView(nameView);

        // Selected status only. Add Category has no extra label.
        if (!isAddButton) {

            TextView statusView = new TextView(this);
            statusView.setGravity(Gravity.CENTER);
            statusView.setTextSize(8);
            statusView.setTypeface(null, Typeface.BOLD);

            if (isSelected) {
                statusView.setText("✓ SELECTED");
                statusView.setTextColor(
                        themeColor(R.attr.plutoPrimary)
                );
            } else {
                statusView.setText("");
            }

            LinearLayout.LayoutParams statusParams =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            dp(12)
                    );

            statusParams.topMargin = dp(2);
            card.addView(statusView, statusParams);
        }

        // Grid positioning.
        GridLayout.LayoutParams params =
                new GridLayout.LayoutParams();

        params.width = 0;
        params.height = dp(100);

        params.columnSpec = GridLayout.spec(
                GridLayout.UNDEFINED,
                1f
        );

        params.setMargins(
                dp(4),
                dp(4),
                dp(4),
                dp(4)
        );

        card.setLayoutParams(params);

        card.setContentDescription(
                isAddButton
                        ? "Add a new category"
                        : category + (isSelected ? ", selected" : "")
        );

        // Tap to select or add category.
        card.setOnClickListener(v -> {

            if (isAddButton) {

                showAddCategoryDialog();

            } else {

                selectedCategory = category;
                displayCategories();
            }
        });

        categoryGrid.addView(card);
    }

    // -----------------------------------------
    // EDIT / DELETE CATEGORY
    // -----------------------------------------

    private void showCategoryOptions(
            String category,
            String originalDefaultName) {

        // Kept for compatibility; category actions now use the three-dot menu.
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
                            input.setError(
                                    "Please enter a category name"
                            );
                            return;
                        }

                        if (newCategory.equalsIgnoreCase(oldCategory)) {
                            dialog.dismiss();
                            return;
                        }

                        if (categoryExistsExcept(
                                newCategory,
                                oldCategory
                        )) {

                            input.setError(
                                    "This category already exists"
                            );
                            return;
                        }

                        if (originalDefaultName != null) {

                            defaultCategoryNames.put(
                                    originalDefaultName,
                                    newCategory
                            );

                            saveDefaultCategoryNames();

                        } else {

                            int index =
                                    customCategories.indexOf(oldCategory);

                            if (index == -1) {
                                return;
                            }

                            customCategories.set(index, newCategory);
                            saveCustomCategories();
                        }

                        if (selectedCategory.equals(oldCategory)) {
                            selectedCategory = newCategory;
                        }

                        updateTransactionCategoryInFirebase(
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

            String displayName =
                    getDefaultCategoryName(originalName);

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

    // -----------------------------------------
    // UPDATE CATEGORY IN FIREBASE
    // -----------------------------------------

    private void updateTransactionCategoryInFirebase(
            String oldCategory,
            String newCategory) {

        FirebaseUser user = mAuth.getCurrentUser();

        if (user == null) {
            Toast.makeText(
                    this,
                    "Please log in again to update saved transactions.",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        db.collection("users")
                .document(user.getUid())
                .collection("transactions")
                .whereEqualTo("type", transactionType)
                .whereEqualTo("category", oldCategory)
                .get()
                .addOnSuccessListener(snapshot -> {

                    com.google.firebase.firestore.WriteBatch batch =
                            db.batch();

                    for (com.google.firebase.firestore.DocumentSnapshot document
                            : snapshot.getDocuments()) {

                        batch.update(
                                document.getReference(),
                                "category",
                                newCategory
                        );
                    }

                    batch.commit()
                            .addOnSuccessListener(unused -> {

                                for (Transaction transaction
                                        : BudgetActivity.transactions) {

                                    if (transactionType.equals(
                                            transaction.getType()
                                    ) && oldCategory.equals(
                                            transaction.getCategory()
                                    )) {

                                        transaction.setCategory(newCategory);
                                    }
                                }
                            })
                            .addOnFailureListener(e ->
                                    Toast.makeText(
                                            this,
                                            "Could not update saved transaction categories: "
                                                    + e.getMessage(),
                                            Toast.LENGTH_LONG
                                    ).show()
                            );
                })
                .addOnFailureListener(e ->
                        Toast.makeText(
                                this,
                                "Could not find saved transactions: "
                                        + e.getMessage(),
                                Toast.LENGTH_LONG
                        ).show()
                );
    }

    // -----------------------------------------
    // CATEGORY CARD DESIGN
    // -----------------------------------------

    private GradientDrawable createCardBackground(
            boolean selected,
            boolean isAddButton) {

        GradientDrawable background = new GradientDrawable();

        background.setCornerRadius(dp(16));

        if (isAddButton) {

            background.setColor(
                    themeColor(R.attr.plutoAccent2)
            );

            background.setStroke(
                    dp(1),
                    themeColor(R.attr.plutoPrimary)
            );

        } else if (selected) {

            background.setColor(
                    themeColor(R.attr.plutoAccent2)
            );

            background.setStroke(
                    dp(2),
                    themeColor(R.attr.plutoPrimary)
            );

        } else {

            background.setColor(
                    themeColor(R.attr.plutoCard)
            );

            background.setStroke(
                    dp(1),
                    themeColor(R.attr.plutoBorder)
            );
        }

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
                            input.setError(
                                    "Please enter a category name"
                            );
                            return;
                        }

                        if (categoryExistsExcept(newCategory, "")) {
                            input.setError(
                                    "This category already exists"
                            );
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

                    selectedDate =
                            dateFormat.format(selected.getTime());

                    etDate.setText(selectedDate);
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );

        datePickerDialog.show();
    }

    // -----------------------------------------
    // SAVE TRANSACTION TO FIRESTORE
    // -----------------------------------------

    private void saveTransaction() {

        String amountText =
                etAmount.getText().toString().trim();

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

        if (selectedDate == null || selectedDate.trim().isEmpty()) {
            Toast.makeText(
                    this,
                    "Please select a transaction date",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        FirebaseUser user = mAuth.getCurrentUser();

        if (user == null) {
            Toast.makeText(
                    this,
                    "Your session has expired. Please log in again.",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        btnSaveTransaction.setEnabled(false);

        btnSaveTransaction.setText(
                isEditMode ? "Updating..." : "Saving..."
        );

        Map<String, Object> transactionData = new HashMap<>();

        transactionData.put("type", transactionType);
        transactionData.put("amount", amount);
        transactionData.put("category", selectedCategory);
        transactionData.put("description", description);
        transactionData.put("date", selectedDate);

        if (isEditMode) {

            updateTransactionInFirebase(
                    user.getUid(),
                    transactionData,
                    amount,
                    description
            );

        } else {

            addTransactionToFirebase(
                    user.getUid(),
                    transactionData,
                    amount,
                    description
            );
        }
    }

    private void addTransactionToFirebase(
            String userId,
            Map<String, Object> transactionData,
            double amount,
            String description) {

        db.collection("users")
                .document(userId)
                .collection("transactions")
                .add(transactionData)
                .addOnSuccessListener(documentReference -> {

                    Transaction newTransaction = new Transaction(
                            transactionType,
                            amount,
                            selectedCategory,
                            description,
                            selectedDate
                    );

                    newTransaction.setDocumentId(
                            documentReference.getId()
                    );

                    BudgetActivity.transactions.add(newTransaction);

                    Toast.makeText(
                            this,
                            "Transaction saved successfully!",
                            Toast.LENGTH_SHORT
                    ).show();

                    finish();
                })
                .addOnFailureListener(e -> {

                    btnSaveTransaction.setEnabled(true);
                    btnSaveTransaction.setText("Save Transaction");

                    Toast.makeText(
                            this,
                            "Failed to save transaction: " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void updateTransactionInFirebase(
            String userId,
            Map<String, Object> transactionData,
            double amount,
            String description) {

        if (editDocumentId == null || editDocumentId.trim().isEmpty()) {

            btnSaveTransaction.setEnabled(true);
            btnSaveTransaction.setText("Update Transaction");

            Toast.makeText(
                    this,
                    "Transaction ID is missing. Cannot update.",
                    Toast.LENGTH_LONG
            ).show();

            return;
        }

        db.collection("users")
                .document(userId)
                .collection("transactions")
                .document(editDocumentId)
                .update(transactionData)
                .addOnSuccessListener(unused -> {

                    Transaction updatedTransaction = new Transaction(
                            transactionType,
                            amount,
                            selectedCategory,
                            description,
                            selectedDate
                    );

                    updatedTransaction.setDocumentId(editDocumentId);

                    for (int i = 0;
                         i < BudgetActivity.transactions.size();
                         i++) {

                        Transaction existing =
                                BudgetActivity.transactions.get(i);

                        if (editDocumentId.equals(
                                existing.getDocumentId()
                        )) {

                            BudgetActivity.transactions.set(
                                    i,
                                    updatedTransaction
                            );

                            break;
                        }
                    }

                    Toast.makeText(
                            this,
                            "Transaction updated successfully!",
                            Toast.LENGTH_SHORT
                    ).show();

                    finish();
                })
                .addOnFailureListener(e -> {

                    btnSaveTransaction.setEnabled(true);
                    btnSaveTransaction.setText("Update Transaction");

                    Toast.makeText(
                            this,
                            "Failed to update transaction: " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    // -----------------------------------------
    // THEME AND DP HELPERS
    // -----------------------------------------

    private int themeColor(int attribute) {

        TypedValue value = new TypedValue();

        getTheme().resolveAttribute(
                attribute,
                value,
                true
        );

        return value.data;
    }

    private int dp(int value) {

        return (int) (
                value * getResources()
                        .getDisplayMetrics()
                        .density + 0.5f
        );
    }
}
