package com.example.plutomemo.notes;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.StaggeredGridLayoutManager;

import com.example.plutomemo.R;
import com.example.plutomemo.login.LoginActivity;
import com.example.plutomemo.login.ThemeManager;

import com.google.android.material.chip.ChipGroup;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;

public class NotesActivity extends AppCompatActivity implements NoteEditorSheet.Listener {

    private final List<Note> allNotes = new ArrayList<>();
    private NotesAdapter adapter;
    private CollectionReference notesRef;
    private ListenerRegistration registration, categoryRegistration;
    private com.google.firebase.firestore.DocumentReference userRef;
    private final java.util.Set<String> savedCategories = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    private TextView tvSubtitle;
    private View emptyState;
    private TextView tvEmptyTitle, tvEmptyBody;
    private View root;

    private String searchQuery = "";
    private int filterId = R.id.chipAll;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.apply(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notes);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        userRef = FirebaseFirestore.getInstance().collection("users").document(user.getUid());
        notesRef = userRef.collection("notes");

        root = findViewById(R.id.notesRoot);
        tvSubtitle = findViewById(R.id.tvNotesSubtitle);
        emptyState = findViewById(R.id.emptyState);
        tvEmptyTitle = findViewById(R.id.tvEmptyTitle);
        tvEmptyBody = findViewById(R.id.tvEmptyBody);

        applyInsets();
        setupList();
        setupSearchAndFilters();
        String dashboardQuery = getIntent().getStringExtra("searchQuery");
        if (dashboardQuery != null && !dashboardQuery.trim().isEmpty()) {
            EditText searchInput = findViewById(R.id.etSearch);
            searchInput.setText(dashboardQuery);
            searchInput.setSelection(searchInput.getText().length());
        }
        setupNav();
        if (getIntent().getBooleanExtra("showPinned", false)) ((ChipGroup)findViewById(R.id.chipGroupFilter)).check(R.id.chipPinned);

        ExtendedFloatingActionButton fab = findViewById(R.id.fabAddNote);
        fab.setOnClickListener(v -> NoteEditorSheet.newInstance(null)
                .show(getSupportFragmentManager(), "editor"));

        RecyclerView rv = findViewById(R.id.rvNotes);
        rv.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView r, int dx, int dy) {
                if (dy > 8) fab.hide();
                else if (dy < -8) fab.show();
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (notesRef == null) return;
        categoryRegistration = userRef.addSnapshotListener((snap, e) -> {
            if (e != null || snap == null) return;
            savedCategories.clear();
            Object raw = snap.get("noteCategories");
            if (raw instanceof List<?>) for (Object value : (List<?>) raw)
                if (value instanceof String && !((String)value).trim().isEmpty()) savedCategories.add((String)value);
            rebuildCategoryFilters();
            refresh();
        });
        // Real-time updates straight from Firestore
        registration = notesRef.addSnapshotListener((snap, e) -> {
            if (e != null || snap == null) {
                Toast.makeText(this, "Could not load notes", Toast.LENGTH_SHORT).show();
                return;
            }
            allNotes.clear();
            allNotes.addAll(snap.toObjects(Note.class));
            rebuildCategoryFilters();
            refresh();
        });
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (registration != null) { registration.remove(); registration = null; }
        if (categoryRegistration != null) { categoryRegistration.remove(); categoryRegistration = null; }
    }

    // ---------- UI setup ----------

    private void setupList() {
        RecyclerView rv = findViewById(R.id.rvNotes);
        rv.setLayoutManager(new StaggeredGridLayoutManager(2, StaggeredGridLayoutManager.VERTICAL));
        adapter = new NotesAdapter(new NotesAdapter.Listener() {
            @Override public void onClick(Note n) {
                NoteEditorSheet.newInstance(n).show(getSupportFragmentManager(), "editor");
            }
            @Override public void onLongClick(Note n) {
                n.setPinned(!n.isPinned());
                n.setUpdatedAt(new Date());
                notesRef.document(n.getId()).set(n);
                Toast.makeText(NotesActivity.this,
                        n.isPinned() ? "Pinned 📌" : "Unpinned", Toast.LENGTH_SHORT).show();
            }
        });
        rv.setAdapter(adapter);

        // Swipe a card away to delete, with undo
        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(0,
                ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override public boolean onMove(@NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder a,
                                            @NonNull RecyclerView.ViewHolder b) { return false; }
            @Override public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int dir) {
                int pos = vh.getBindingAdapterPosition();
                if (pos == RecyclerView.NO_POSITION) return;
                deleteWithUndo(adapter.getCurrentList().get(pos));
            }
        }).attachToRecyclerView(rv);
    }

    private void setupSearchAndFilters() {
        EditText etSearch = findViewById(R.id.etSearch);
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence c, int a, int b, int d) { }
            @Override public void onTextChanged(CharSequence c, int a, int b, int d) { }
            @Override public void afterTextChanged(Editable e) {
                searchQuery = e.toString().trim().toLowerCase();
                refresh();
            }
        });

        findViewById(R.id.btnAddCategory).setOnClickListener(v -> showAddCategory());
        ChipGroup filters = findViewById(R.id.chipGroupFilter);
        filters.setOnCheckedStateChangeListener((group, ids) -> {
            filterId = ids.isEmpty() ? R.id.chipAll : ids.get(0);
            refresh();
        });
    }

    private void setupNav() {
        com.example.plutomemo.login.BottomNavigation.bind(this, 1, false);
    }

    public List<String> categories() {
        java.util.Set<String> values = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        values.add(Note.CAT_STUDY); values.add(Note.CAT_PERSONAL);
        values.addAll(savedCategories);
        for (Note n : allNotes) if (n.getCategory() != null && !n.getCategory().trim().isEmpty()) values.add(n.getCategory());
        return new ArrayList<>(values);
    }
    private void showAddCategory() {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("e.g. FYP");
        android.widget.FrameLayout frame = new android.widget.FrameLayout(this);
        int pad = (int)(24 * getResources().getDisplayMetrics().density);
        frame.setPadding(pad, 0, pad, 0);
        frame.addView(input, new android.widget.FrameLayout.LayoutParams(-1, -2));
        androidx.appcompat.app.AlertDialog dialog = new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Add category").setView(frame).setNegativeButton("Cancel", null)
                .setPositiveButton("Add", null).create();
        dialog.setOnShowListener(d -> dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty() || name.equalsIgnoreCase("All") || name.equalsIgnoreCase("Pinned")) {
                input.setError("Enter a valid category name"); return;
            }
            for (String existing : categories()) if (existing.equalsIgnoreCase(name)) {
                input.setError("Category already exists"); return;
            }
            persistCategory(name);
            dialog.dismiss();
        }));
        dialog.show();
    }

    private void persistCategory(String name) {
        if (name == null || name.trim().isEmpty()) return;
        java.util.Map<String,Object> data = new java.util.HashMap<>();
        data.put("noteCategories", com.google.firebase.firestore.FieldValue.arrayUnion(name));
        userRef.set(data, com.google.firebase.firestore.SetOptions.merge())
                .addOnFailureListener(e -> Toast.makeText(this, "Category save failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
    }

    private final java.util.Map<Integer,String> customFilters = new java.util.HashMap<>();
    private void rebuildCategoryFilters() {
        ChipGroup group = findViewById(R.id.chipGroupFilter);
        String selected = customFilters.get(filterId);
        for (Integer id : new ArrayList<>(customFilters.keySet())) {
            View old = group.findViewById(id); if (old != null) group.removeView(old);
        }
        customFilters.clear();
        for (String name : categories()) {
            if (Note.CAT_STUDY.equalsIgnoreCase(name) || Note.CAT_PERSONAL.equalsIgnoreCase(name)) continue;
            com.google.android.material.chip.Chip chip = new com.google.android.material.chip.Chip(this);
            chip.setId(View.generateViewId()); chip.setText(name); chip.setCheckable(true); chip.setCheckedIconVisible(false);
            float density = getResources().getDisplayMetrics().density;
            chip.setChipCornerRadius(18 * density);
            chip.setChipMinHeight(36 * density);
            chip.setChipStrokeWidth(0f);
            chip.setTextSize(13f);
            chip.setChipBackgroundColor(androidx.appcompat.content.res.AppCompatResources.getColorStateList(this,R.color.chip_bg));
            chip.setTextColor(androidx.appcompat.content.res.AppCompatResources.getColorStateList(this,R.color.chip_text));
            customFilters.put(chip.getId(),name); group.addView(chip);
            if (name.equals(selected)) group.check(chip.getId());
        }
        if (group.getCheckedChipId() == View.NO_ID) group.check(R.id.chipAll);
    }

    /** Edge-to-edge: keep header and nav clear of status / gesture bars. */
    private void applyInsets() {
        View header = findViewById(R.id.notesHeader);
        View nav = findViewById(R.id.bottomNav);
        int hTop = header.getPaddingTop();
        int nBottom = nav.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            header.setPadding(header.getPaddingLeft(), hTop + bars.top,
                    header.getPaddingRight(), header.getPaddingBottom());
            nav.setPadding(nav.getPaddingLeft(), nav.getPaddingTop(),
                    nav.getPaddingRight(), nBottom + bars.bottom);
            return insets;
        });
    }

    // ---------- Filtering ----------

    private void refresh() {
        List<Note> shown = new ArrayList<>();
        int pinnedCount = 0;
        for (Note n : allNotes) {
            if (n.isPinned()) pinnedCount++;
            if (customFilters.containsKey(filterId) && !customFilters.get(filterId).equalsIgnoreCase(n.getCategory())) continue;
            if (filterId == R.id.chipPinned && !n.isPinned()) continue;
            if (filterId == R.id.chipStudy && !Note.CAT_STUDY.equals(n.getCategory())) continue;
            if (filterId == R.id.chipPersonal && !Note.CAT_PERSONAL.equals(n.getCategory())) continue;
            if (!searchQuery.isEmpty()) {
                String hay = ((n.getTitle() == null ? "" : n.getTitle()) + " "
                        + (n.getContent() == null ? "" : n.getContent())).toLowerCase();
                if (!hay.contains(searchQuery)) continue;
            }
            shown.add(n);
        }
        // pinned first, then newest edit first
        Collections.sort(shown, (a, b) -> {
            if (a.isPinned() != b.isPinned()) return a.isPinned() ? -1 : 1;
            Date da = a.getUpdatedAt() != null ? a.getUpdatedAt() : new Date(0);
            Date db = b.getUpdatedAt() != null ? b.getUpdatedAt() : new Date(0);
            return db.compareTo(da);
        });
        adapter.submitList(shown);

        tvSubtitle.setText(allNotes.size() + (allNotes.size() == 1 ? " note" : " notes")
                + "  •  " + pinnedCount + " pinned");

        boolean empty = shown.isEmpty();
        emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (allNotes.isEmpty()) {
            tvEmptyTitle.setText("No notes yet");
            tvEmptyBody.setText("Tap “New note” to capture your first idea.");
        } else {
            tvEmptyTitle.setText("Nothing matches");
            tvEmptyBody.setText("Try a different word or filter.");
        }
    }

    // ---------- CRUD ----------

    @Override
    public void onNoteSaved(Note note) {
        if (note.getCategory() != null && !Note.CAT_STUDY.equalsIgnoreCase(note.getCategory())
                && !Note.CAT_PERSONAL.equalsIgnoreCase(note.getCategory())) persistCategory(note.getCategory());
        if (note.getId() == null) {
            notesRef.add(note).addOnFailureListener(e ->
                    Toast.makeText(this, "Save failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
        } else {
            notesRef.document(note.getId()).set(note).addOnFailureListener(e ->
                    Toast.makeText(this, "Update failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
        }
    }

    @Override
    public void onNoteDeleted(Note note) {
        deleteWithUndo(note);
    }

    private void deleteWithUndo(Note note) {
        notesRef.document(note.getId()).delete();
        Snackbar.make(root, "Note deleted", Snackbar.LENGTH_LONG)
                .setAction("Undo", v -> notesRef.document(note.getId()).set(note))
                .show();
    }
}