package com.example.plutomemo.notes;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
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
import com.example.plutomemo.login.DashboardActivity;
import com.example.plutomemo.login.ThemeManager;
import com.example.plutomemo.budget.BudgetActivity;
import com.example.plutomemo.reminder.ReminderActivity;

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
    private ListenerRegistration registration;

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
        notesRef = FirebaseFirestore.getInstance()
                .collection("users").document(user.getUid()).collection("notes");

        root = findViewById(R.id.notesRoot);
        tvSubtitle = findViewById(R.id.tvNotesSubtitle);
        emptyState = findViewById(R.id.emptyState);
        tvEmptyTitle = findViewById(R.id.tvEmptyTitle);
        tvEmptyBody = findViewById(R.id.tvEmptyBody);

        applyInsets();
        setupList();
        setupSearchAndFilters();
        setupNav();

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
        // Real-time updates straight from Firestore
        registration = notesRef.addSnapshotListener((snap, e) -> {
            if (e != null || snap == null) {
                Toast.makeText(this, "Could not load notes", Toast.LENGTH_SHORT).show();
                return;
            }
            allNotes.clear();
            allNotes.addAll(snap.toObjects(Note.class));
            refresh();
        });
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (registration != null) { registration.remove(); registration = null; }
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

        ChipGroup filters = findViewById(R.id.chipGroupFilter);
        filters.setOnCheckedStateChangeListener((group, ids) -> {
            filterId = ids.isEmpty() ? R.id.chipAll : ids.get(0);
            refresh();
        });
    }

    private void setupNav() {
        LinearLayout navHome = findViewById(R.id.navHome);
        navHome.setOnClickListener(v -> {
            startActivity(new Intent(this, DashboardActivity.class));
            finish();
        });
        findViewById(R.id.navExpense).setOnClickListener(v -> {
            startActivity(new Intent(this, BudgetActivity.class));
            finish();
        });
        findViewById(R.id.navReminder).setOnClickListener(v -> {
            startActivity(new Intent(this, ReminderActivity.class));
            finish();
        });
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
