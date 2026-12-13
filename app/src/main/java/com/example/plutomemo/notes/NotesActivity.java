package com.example.plutomemo.notes;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.StaggeredGridLayoutManager;

import com.example.plutomemo.R;
import com.example.plutomemo.login.LoginActivity;
import com.example.plutomemo.login.ThemeManager;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.SetOptions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public class NotesActivity extends AppCompatActivity
        implements NoteEditorSheet.Listener {

    private final List<Note> allNotes = new ArrayList<>();

    private NotesAdapter adapter;

    private CollectionReference notesRef;

    private ListenerRegistration registration;
    private ListenerRegistration categoryRegistration;

    private com.google.firebase.firestore.DocumentReference userRef;

    private final Set<String> savedCategories =
            new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    private final Map<Integer, String> customFilters =
            new HashMap<>();

    private TextView tvSubtitle;
    private View emptyState;
    private TextView tvEmptyTitle;
    private TextView tvEmptyBody;
    private View root;

    private String searchQuery = "";
    private int filterId = R.id.chipAll;


    // =====================================
    // ON CREATE
    // =====================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        ThemeManager.apply(this);

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_notes);

        FirebaseUser user =
                FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {

            startActivity(
                    new Intent(this, LoginActivity.class)
            );

            finish();
            return;
        }

        userRef = FirebaseFirestore.getInstance()
                .collection("users")
                .document(user.getUid());

        notesRef = userRef.collection("notes");


        // FIND VIEWS

        root = findViewById(R.id.notesRoot);

        tvSubtitle = findViewById(R.id.tvNotesSubtitle);

        emptyState = findViewById(R.id.emptyState);

        tvEmptyTitle = findViewById(R.id.tvEmptyTitle);

        tvEmptyBody = findViewById(R.id.tvEmptyBody);


        // BACK BUTTON

        ImageButton backButton =
                findViewById(R.id.backButton);

        backButton.setOnClickListener(v -> finish());


        applyInsets();

        setupList();

        setupSearchAndFilters();

        findViewById(R.id.tvNotesSubtitle).setOnClickListener(v ->
                ListExtras.menu(this, allNotes, notesRef, this::refresh));

        // RECEIVE SEARCH QUERY FROM DASHBOARD

        String dashboardQuery =
                getIntent().getStringExtra("searchQuery");

        if (dashboardQuery != null
                && !dashboardQuery.trim().isEmpty()) {

            EditText searchInput =
                    findViewById(R.id.etSearch);

            searchInput.setText(dashboardQuery);

            searchInput.setSelection(
                    searchInput.getText().length()
            );
        }


        setupNav();


        // SHOW PINNED NOTES IF REQUESTED

        if (getIntent().getBooleanExtra("showPinned", false)) {

            ((ChipGroup) findViewById(R.id.chipGroupFilter))
                    .check(R.id.chipPinned);
        }


        // ADD NOTE BUTTON

        FloatingActionButton fab =
                findViewById(R.id.fabAddNote);

        fab.setOnClickListener(v -> {
            com.google.firebase.firestore.DocumentReference doc = notesRef.document();
            Note n = new Note();
            n.setId(doc.getId());
            n.setTitle("");
            n.setContent("");
            n.setCreatedAt(new Date());
            n.setUpdatedAt(new Date());

            startActivity(new Intent(this, FullNoteActivity.class).putExtra("note", n));
        });

        // HIDE FAB WHEN SCROLLING DOWN

        RecyclerView rv = findViewById(R.id.rvNotes);

        rv.addOnScrollListener(
                new RecyclerView.OnScrollListener() {

                    @Override
                    public void onScrolled(
                            @NonNull RecyclerView recyclerView,
                            int dx,
                            int dy) {

                        if (dy > 8) {
                            fab.hide();
                        } else if (dy < -8) {
                            fab.show();
                        }
                    }
                }
        );
    }


    // =====================================
    // FIREBASE REAL-TIME LISTENER
    // =====================================

    @Override
    protected void onStart() {

        super.onStart();

        if (notesRef == null) return;


        // CATEGORY LISTENER

        categoryRegistration =
                userRef.addSnapshotListener((snap, e) -> {

                    if (e != null || snap == null) return;

                    savedCategories.clear();

                    Object raw = snap.get("noteCategories");

                    if (raw instanceof List<?>) {

                        for (Object value : (List<?>) raw) {

                            if (value instanceof String
                                    && !((String) value).trim().isEmpty()) {

                                savedCategories.add((String) value);
                            }
                        }
                    }

                    rebuildCategoryFilters();

                    refresh();
                });


        // NOTES LISTENER

        registration =
                notesRef.addSnapshotListener((snap, e) -> {

                    if (e != null || snap == null) {

                        Toast.makeText(
                                this,
                                "Could not load notes",
                                Toast.LENGTH_SHORT
                        ).show();

                        return;
                    }

                    allNotes.clear();

                    allNotes.addAll(
                            snap.toObjects(Note.class)
                    );

                    rebuildCategoryFilters();

                    refresh();
                });
    }


    @Override
    protected void onStop() {

        super.onStop();

        if (registration != null) {

            registration.remove();
            registration = null;
        }

        if (categoryRegistration != null) {

            categoryRegistration.remove();
            categoryRegistration = null;
        }
    }


    // =====================================
    // NOTES LIST
    // =====================================

    private void setupList() {

        RecyclerView rv = findViewById(R.id.rvNotes);

        rv.setLayoutManager(
                new StaggeredGridLayoutManager(
                        1,
                        StaggeredGridLayoutManager.VERTICAL
                )
        );


        adapter = new NotesAdapter(
                new NotesAdapter.Listener() {

                    // SINGLE TAP: OPEN FULL NOTE

                    @Override
                    public void onClick(Note note) {

                        Intent intent = new Intent(
                                NotesActivity.this,
                                FullNoteActivity.class
                        );

                        intent.putExtra("note", note);

                        startActivityForResult(intent, 2001);
                    }


                    // LONG PRESS: SHOW OPTIONS

                    @Override
                    public void onLongClick(Note note) {

                        showNoteOptions(note);
                    }
                }
        );

        rv.setAdapter(adapter);

        // Swipe-to-delete has been removed.
    }


    // =====================================
    // LONG PRESS OPTIONS
    // =====================================

    private void showNoteOptions(Note note) {

        String[] options = {
                "Edit Note",
                "Delete Note"
        };

        new androidx.appcompat.app.AlertDialog.Builder(this)

                .setTitle(
                        note.getTitle() == null
                                ? "Note Options"
                                : note.getTitle()
                )

                .setItems(options, (dialog, which) -> {

                    if (which == 0) {

                        showEditNoteDialog(note);

                    } else if (which == 1) {

                        showDeleteNoteConfirmation(note);
                    }
                })

                .setNegativeButton("Cancel", null)

                .show();
    }


    // =====================================
    // EDIT CATEGORY, COLOR, PIN
    // =====================================

    private void showEditNoteDialog(Note note) {

        LinearLayout layout = new LinearLayout(this);

        layout.setOrientation(LinearLayout.VERTICAL);

        int padding = (int) (
                20 * getResources().getDisplayMetrics().density
        );

        layout.setPadding(
                padding,
                padding,
                padding,
                padding
        );


        // CATEGORY LABEL

        TextView categoryLabel = new TextView(this);

        categoryLabel.setText("Category");

        categoryLabel.setTextSize(14);

        layout.addView(categoryLabel);


        // CATEGORY SPINNER

        Spinner categorySpinner = new Spinner(this);

        List<String> categoryList = categories();

        ArrayAdapter<String> categoryAdapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_spinner_item,
                        categoryList
                );

        categoryAdapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        categorySpinner.setAdapter(categoryAdapter);

        int selectedCategory =
                categoryList.indexOf(note.getCategory());

        if (selectedCategory >= 0) {

            categorySpinner.setSelection(selectedCategory);
        }

        layout.addView(categorySpinner);


        // COLOR LABEL

        TextView colorLabel = new TextView(this);

        colorLabel.setText("Color");

        colorLabel.setTextSize(14);

        LinearLayout.LayoutParams colorLabelParams =
                new LinearLayout.LayoutParams(
                        -1,
                        -2
                );

        colorLabelParams.topMargin = padding;

        layout.addView(colorLabel, colorLabelParams);


        // COLOR RADIO GROUP

        RadioGroup colorGroup = new RadioGroup(this);

        colorGroup.setOrientation(
                RadioGroup.HORIZONTAL
        );

        String[] palette = Note.PALETTE;

        int selectedColor = 0;

        for (int i = 0; i < palette.length; i++) {

            RadioButton colorButton = new RadioButton(this);

            colorButton.setId(i + 100);

            colorButton.setText("●");

            colorButton.setTextSize(25);

            colorButton.setTextColor(
                    android.graphics.Color.parseColor(palette[i])
            );

            colorButton.setGravity(Gravity.CENTER);

            colorGroup.addView(colorButton);

            if (palette[i].equalsIgnoreCase(note.getColor())) {

                selectedColor = i;
            }
        }

        colorGroup.check(selectedColor + 100);

        layout.addView(colorGroup);


        // PIN CHECKBOX

        CheckBox pinCheckbox = new CheckBox(this);

        pinCheckbox.setText("Pin this note");

        pinCheckbox.setChecked(note.isPinned());

        LinearLayout.LayoutParams pinParams =
                new LinearLayout.LayoutParams(
                        -1,
                        -2
                );

        pinParams.topMargin = padding;

        layout.addView(pinCheckbox, pinParams);


        // EDIT DIALOG

        androidx.appcompat.app.AlertDialog editDialog =
                new androidx.appcompat.app.AlertDialog.Builder(this)

                        .setTitle("Edit Note")

                        .setView(layout)

                        .setNegativeButton("Cancel", null)

                        .setPositiveButton("Save", null)

                        .create();


        editDialog.setOnShowListener(dialog -> {

            editDialog.getButton(
                    androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE
            ).setOnClickListener(v -> {

                String selectedCategoryName =
                        categorySpinner.getSelectedItem().toString();

                int selectedColorId =
                        colorGroup.getCheckedRadioButtonId();

                if (selectedColorId == -1) {

                    Toast.makeText(
                            this,
                            "Please select a color",
                            Toast.LENGTH_SHORT
                    ).show();

                    return;
                }

                int colorIndex = selectedColorId - 100;

                if (colorIndex < 0
                        || colorIndex >= palette.length) {

                    return;
                }


                // UPDATE NOTE DATA

                note.setCategory(selectedCategoryName);

                note.setColor(palette[colorIndex]);

                note.setPinned(pinCheckbox.isChecked());

                note.setUpdatedAt(new Date());


                // SAVE TO FIRESTORE

                notesRef.document(note.getId())
                        .set(note)

                        .addOnSuccessListener(unused -> {

                            if (!Note.CAT_STUDY.equalsIgnoreCase(
                                    selectedCategoryName)
                                    && !Note.CAT_PERSONAL.equalsIgnoreCase(
                                    selectedCategoryName)) {

                                persistCategory(selectedCategoryName);
                            }

                            Toast.makeText(
                                    this,
                                    "Note updated successfully!",
                                    Toast.LENGTH_SHORT
                            ).show();

                            editDialog.dismiss();
                        })

                        .addOnFailureListener(e -> {

                            Toast.makeText(
                                    this,
                                    "Update failed: " + e.getMessage(),
                                    Toast.LENGTH_LONG
                            ).show();
                        });
            });
        });

        editDialog.show();
    }


    // =====================================
    // DELETE CONFIRMATION
    // =====================================

    private void showDeleteNoteConfirmation(Note note) {

        new androidx.appcompat.app.AlertDialog.Builder(this)

                .setTitle("Delete Note?")

                .setMessage(
                        "Are you sure you want to delete \""
                                + note.getTitle() + "\"?"
                )

                .setNegativeButton("Cancel", null)

                .setPositiveButton("Delete", (dialog, which) -> {

                    deleteWithUndo(note);
                })

                .show();
    }


    // =====================================
    // SEARCH AND FILTER
    // =====================================

    private void setupSearchAndFilters() {

        EditText etSearch = findViewById(R.id.etSearch);

        etSearch.addTextChangedListener(
                new TextWatcher() {

                    @Override
                    public void beforeTextChanged(
                            CharSequence c,
                            int start,
                            int count,
                            int after) {
                    }

                    @Override
                    public void onTextChanged(
                            CharSequence c,
                            int start,
                            int before,
                            int count) {
                    }

                    @Override
                    public void afterTextChanged(Editable e) {

                        searchQuery = e.toString()
                                .trim()
                                .toLowerCase();

                        refresh();
                    }
                }
        );


        findViewById(R.id.btnAddCategory)
                .setOnClickListener(v -> showAddCategory());


        ChipGroup filters =
                findViewById(R.id.chipGroupFilter);

        filters.setOnCheckedStateChangeListener(
                (group, ids) -> {

                    filterId = ids.isEmpty()
                            ? R.id.chipAll
                            : ids.get(0);

                    refresh();
                }
        );
    }


    // =====================================
    // BOTTOM NAVIGATION
    // =====================================

    private void setupNav() {

        com.example.plutomemo.login.BottomNavigation.bind(
                this,
                1,
                false
        );
    }


    // =====================================
    // CATEGORY LIST
    // =====================================

    public List<String> categories() {

        Set<String> values =
                new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

        values.add(Note.CAT_STUDY);

        values.add(Note.CAT_PERSONAL);

        values.addAll(savedCategories);

        for (Note note : allNotes) {

            if (note.getCategory() != null
                    && !note.getCategory().trim().isEmpty()) {

                values.add(note.getCategory());
            }
        }

        return new ArrayList<>(values);
    }


    // =====================================
    // ADD CATEGORY
    // =====================================

    private void showAddCategory() {

        EditText input = new EditText(this);

        input.setSingleLine(true);

        input.setHint("e.g. FYP");

        android.widget.FrameLayout frame =
                new android.widget.FrameLayout(this);

        int padding = (int) (
                24 * getResources().getDisplayMetrics().density
        );

        frame.setPadding(padding, 0, padding, 0);

        frame.addView(
                input,
                new android.widget.FrameLayout.LayoutParams(-1, -2)
        );


        android.util.TypedValue card = new android.util.TypedValue();
        getTheme().resolveAttribute(R.attr.plutoCard, card, true);
        android.util.TypedValue border = new android.util.TypedValue();
        getTheme().resolveAttribute(R.attr.plutoBorder, border, true);
        float dp = getResources().getDisplayMetrics().density;

        // Rounded dialog, same as the Category popup
        android.graphics.drawable.GradientDrawable box =
                new android.graphics.drawable.GradientDrawable();
        box.setColor(card.data);
        box.setCornerRadius(24 * dp);

        // Rounded input box
        android.graphics.drawable.GradientDrawable field =
                new android.graphics.drawable.GradientDrawable();
        field.setColor(card.data);
        field.setStroke((int) (1.5f * dp), border.data);
        field.setCornerRadius(14 * dp);
        input.setBackground(field);
        input.setPadding((int) (16 * dp), (int) (14 * dp), (int) (16 * dp), (int) (14 * dp));

        androidx.appcompat.app.AlertDialog dialog =
                new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                        .setBackground(box)
                        .setTitle("New category")
                        .setView(frame)
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Add", null)
                        .create();


        dialog.setOnShowListener(d -> {

            dialog.getButton(
                    android.content.DialogInterface.BUTTON_POSITIVE
            ).setOnClickListener(v -> {

                String name = input.getText()
                        .toString()
                        .trim();

                if (name.isEmpty()
                        || name.equalsIgnoreCase("All")
                        || name.equalsIgnoreCase("Pinned")) {

                    input.setError("Enter a valid category name");

                    return;
                }

                for (String existing : categories()) {

                    if (existing.equalsIgnoreCase(name)) {

                        input.setError("Category already exists");

                        return;
                    }
                }

                persistCategory(name);

                dialog.dismiss();
            });
        });

        dialog.show();
    }


    private void persistCategory(String name) {

        if (name == null || name.trim().isEmpty()) return;

        Map<String, Object> data = new HashMap<>();

        data.put(
                "noteCategories",
                FieldValue.arrayUnion(name)
        );

        userRef.set(data, SetOptions.merge())

                .addOnFailureListener(e ->

                        Toast.makeText(
                                this,
                                "Category save failed: " + e.getMessage(),
                                Toast.LENGTH_LONG
                        ).show()
                );
    }


    // =====================================
    // CATEGORY FILTER CHIPS
    // =====================================
    private void confirmDeleteCategory(String name) {
        android.util.TypedValue card = new android.util.TypedValue();
        getTheme().resolveAttribute(R.attr.plutoCard, card, true);
        android.util.TypedValue text = new android.util.TypedValue();
        getTheme().resolveAttribute(R.attr.plutoText, text, true);

        android.graphics.drawable.GradientDrawable box =
                new android.graphics.drawable.GradientDrawable();
        box.setColor(card.data);
        box.setCornerRadius(24 * getResources().getDisplayMetrics().density);

        androidx.appcompat.app.AlertDialog dialog =
                new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                        .setBackground(box)
                        .setTitle("Delete \"" + name + "\"?")
                        .setMessage("Notes in this category will move to Study. They will not be deleted.")
                        .setPositiveButton("Delete", (d, w) -> {
                            for (Note n : allNotes) {
                                if (name.equals(n.getCategory())) {
                                    n.setCategory(Note.CAT_STUDY);
                                    notesRef.document(n.getId()).update("category", Note.CAT_STUDY);
                                }
                            }
                            savedCategories.remove(name);
                            userRef.update("noteCategories", FieldValue.arrayRemove(name))
                                    .addOnFailureListener(e -> Toast.makeText(this,
                                            "Delete failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
                            filterId = R.id.chipAll;
                            rebuildCategoryFilters();
                            refresh();
                        })
                        .setNegativeButton("Cancel", null)
                        .show();

        // Force the message to follow the theme text colour
        android.widget.TextView message = dialog.findViewById(android.R.id.message);
        if (message != null) message.setTextColor(text.data);
    }
    private void rebuildCategoryFilters() {

        ChipGroup group =
                findViewById(R.id.chipGroupFilter);

        String selected = customFilters.get(filterId);


        for (Integer id : new ArrayList<>(customFilters.keySet())) {

            View old = group.findViewById(id);

            if (old != null) {

                group.removeView(old);
            }
        }

        customFilters.clear();


        for (String name : categories()) {

            if (Note.CAT_STUDY.equalsIgnoreCase(name)
                    || Note.CAT_PERSONAL.equalsIgnoreCase(name)) {

                continue;
            }

            com.google.android.material.chip.Chip chip =
                    new com.google.android.material.chip.Chip(this);

            chip.setId(View.generateViewId());

            chip.setText(name);

            chip.setCheckable(true);

            chip.setCheckedIconVisible(false);

            float density =
                    getResources().getDisplayMetrics().density;


            chip.setChipCornerRadius(18 * density);
            chip.setChipMinHeight(34 * density);
            chip.setChipStrokeWidth(0f);
            chip.setTextSize(12f);
            chip.setEnsureMinTouchTargetSize(false);


            chip.setChipBackgroundColor(
                    androidx.appcompat.content.res.AppCompatResources
                            .getColorStateList(
                                    this,
                                    R.color.chip_bg
                            )
            );

            chip.setTextColor(
                    androidx.appcompat.content.res.AppCompatResources
                            .getColorStateList(
                                    this,
                                    R.color.chip_text
                            )
            );
            // Long press to delete
            chip.setOnLongClickListener(v -> {
                confirmDeleteCategory(name);
                return true;
            });
            customFilters.put(chip.getId(), name);

            group.addView(chip);

            if (name.equals(selected)) {

                group.check(chip.getId());
            }
        }

        if (group.getCheckedChipId() == View.NO_ID) {

            group.check(R.id.chipAll);
        }
    }


    // =====================================
    // EDGE TO EDGE
    // =====================================

    private void applyInsets() {

        View header = findViewById(R.id.notesHeader);

        View nav = findViewById(R.id.bottomNav);

        int hTop = header.getPaddingTop();

        int nBottom = nav.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (v, insets) -> {

                    Insets bars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    header.setPadding(
                            header.getPaddingLeft(),
                            hTop + bars.top,
                            header.getPaddingRight(),
                            header.getPaddingBottom()
                    );

                    nav.setPadding(
                            nav.getPaddingLeft(),
                            nav.getPaddingTop(),
                            nav.getPaddingRight(),
                            nBottom + bars.bottom
                    );

                    return insets;
                }
        );
    }


    // =====================================
    // FILTER NOTES
    // =====================================

    private void refresh() {

        List<Note> shown = new ArrayList<>();

        int pinnedCount = 0;


        for (Note note : allNotes) {

            if (note.isPinned()) {

                pinnedCount++;
            }


            if (customFilters.containsKey(filterId)
                    && !customFilters.get(filterId)
                    .equalsIgnoreCase(note.getCategory())) {

                continue;
            }


            if (filterId == R.id.chipPinned
                    && !note.isPinned()) {

                continue;
            }


            if (filterId == R.id.chipStudy
                    && !Note.CAT_STUDY.equals(note.getCategory())) {

                continue;
            }


            if (filterId == R.id.chipPersonal
                    && !Note.CAT_PERSONAL.equals(note.getCategory())) {

                continue;
            }


            if (!searchQuery.isEmpty()) {

                String hay =
                        (note.getTitle() == null
                                ? ""
                                : note.getTitle())
                                + " "
                                + (note.getContent() == null
                                ? ""
                                : note.getContent());

                if (!hay.toLowerCase().contains(searchQuery)) {

                    continue;
                }
            }

            shown.add(note);
        }


        // PINNED FIRST, NEWEST EDIT FIRST

        Collections.sort(shown, (a, b) -> {

            if (a.isPinned() != b.isPinned()) {

                return a.isPinned() ? -1 : 1;
            }

            Date da = a.getUpdatedAt() != null
                    ? a.getUpdatedAt()
                    : new Date(0);

            Date db = b.getUpdatedAt() != null
                    ? b.getUpdatedAt()
                    : new Date(0);

            return db.compareTo(da);
        });

        ListExtras.sort(shown);
        adapter.submitList(shown, adapter::notifyDataSetChanged);


        // NOTES COUNT

        tvSubtitle.setText(
                allNotes.size()
                        + (allNotes.size() == 1
                        ? " note"
                        : " notes")
                        + "  •  "
                        + pinnedCount
                        + " pinned  •  Options ▾"
        );


        // EMPTY STATE

        boolean empty = shown.isEmpty();

        emptyState.setVisibility(
                empty ? View.VISIBLE : View.GONE
        );

        if (allNotes.isEmpty()) {

            tvEmptyTitle.setText("No notes yet");

            tvEmptyBody.setText(
                    "Tap “New note” to capture your first idea."
            );

        } else {

            tvEmptyTitle.setText("Nothing matches");

            tvEmptyBody.setText(
                    "Try a different word or filter."
            );
        }
    }


    // =====================================
    // FULL NOTE ACTIVITY RESULT
    // =====================================

    @Override
    protected void onActivityResult(
            int requestCode,
            int resultCode,
            Intent data) {

        super.onActivityResult(
                requestCode,
                resultCode,
                data
        );

        if (requestCode == 2001
                && resultCode == RESULT_OK
                && data != null
                && data.getBooleanExtra("openEditor", false)) {

            Note selectedNote =
                    (Note) data.getSerializableExtra("note");

            if (selectedNote != null) {

                NoteEditorSheet.newInstance(selectedNote)
                        .show(
                                getSupportFragmentManager(),
                                "editor"
                        );
            }
        }
    }


    // =====================================
    // SAVE NOTE
    // =====================================

    @Override
    public void onNoteSaved(Note note) {

        if (note.getCategory() != null
                && !Note.CAT_STUDY.equalsIgnoreCase(note.getCategory())
                && !Note.CAT_PERSONAL.equalsIgnoreCase(note.getCategory())) {

            persistCategory(note.getCategory());
        }


        if (notesRef == null) {

            Toast.makeText(
                    this,
                    "Firebase connection not initialized",
                    Toast.LENGTH_LONG
            ).show();

            return;
        }


        if (note.getId() == null || note.getId().isEmpty()) {

            // ADD NEW NOTE

            notesRef.add(note)

                    .addOnSuccessListener(documentReference -> {

                        Toast.makeText(
                                this,
                                "Note saved successfully!",
                                Toast.LENGTH_SHORT
                        ).show();
                    })

                    .addOnFailureListener(e -> {

                        Toast.makeText(
                                this,
                                "Save failed: " + e.getMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                    });

        } else {

            // UPDATE EXISTING NOTE

            notesRef.document(note.getId())
                    .set(note)

                    .addOnSuccessListener(unused -> {

                        Toast.makeText(
                                this,
                                "Note updated successfully!",
                                Toast.LENGTH_SHORT
                        ).show();
                    })

                    .addOnFailureListener(e -> {

                        Toast.makeText(
                                this,
                                "Update failed: " + e.getMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                    });
        }
    }


    // =====================================
    // DELETE CALLBACK
    // =====================================

    @Override
    public void onNoteDeleted(Note note) {

        deleteWithUndo(note);
    }


    // =====================================
    // DELETE NOTE WITH UNDO
    // =====================================

    private void deleteWithUndo(Note note) {

        if (note.getId() == null || note.getId().isEmpty()) {

            Toast.makeText(
                    this,
                    "Cannot delete note: missing ID",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        notesRef.document(note.getId())
                .delete()

                .addOnSuccessListener(unused -> {

                    Snackbar.make(
                                    root,
                                    "Note deleted",
                                    Snackbar.LENGTH_LONG
                            )

                            .setAction("Undo", v -> {

                                notesRef.document(note.getId())
                                        .set(note)

                                        .addOnSuccessListener(unused2 ->

                                                Toast.makeText(
                                                        this,
                                                        "Note restored!",
                                                        Toast.LENGTH_SHORT
                                                ).show()
                                        )

                                        .addOnFailureListener(e ->

                                                Toast.makeText(
                                                        this,
                                                        "Restore failed: " + e.getMessage(),
                                                        Toast.LENGTH_LONG
                                                ).show()
                                        );

                            })

                            .show();
                })

                .addOnFailureListener(e ->

                        Toast.makeText(
                                this,
                                "Delete failed: " + e.getMessage(),
                                Toast.LENGTH_LONG
                        ).show()
                );
    }

}