
package com.example.plutomemo.notes;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.plutomemo.R;
import com.example.plutomemo.login.ThemeManager;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.google.android.material.snackbar.Snackbar;


import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;

public class FullNoteActivity extends AppCompatActivity {

    private Note note;
    private android.widget.EditText title, content;
    private TextView category, colour;
    private NoteTools tools;
    private String original;

    @Override
    protected void onCreate(android.os.Bundle state) {
        ThemeManager.apply(this);
        super.onCreate(state);
        setContentView(R.layout.activity_full_note);

        note = (Note) getIntent().getSerializableExtra("note");

        if (note == null ||
                FirebaseAuth.getInstance().getCurrentUser() == null) {
            finish();
            return;
        }

        title = findViewById(R.id.tvFullNoteTitle);
        content = findViewById(R.id.tvFullNoteContent);
        category = findViewById(R.id.tvFullNoteCategory);
        colour = findViewById(R.id.tvFullNoteColor);

        title.setText(note.getTitle());
        content.setText(note.getContent());

        ((TextView) findViewById(R.id.tvFullNoteDate))
                .setText(java.text.DateFormat.getDateTimeInstance()
                        .format(note.getUpdatedAt() == null
                                ? new Date()
                                : note.getUpdatedAt()));

        findViewById(R.id.tvFullNotePin)
                .setVisibility(note.isPinned()
                        ? View.VISIBLE
                        : View.GONE);

        tools = new NoteTools(this, title, content, note);

        new NoteExtras(this, note);
        new NiceBar(this);

        showChips();

        category.setOnClickListener(v -> pickCategory());
        colour.setOnClickListener(v -> pickColour());

        original = snapshot();

        findViewById(R.id.btnFullNoteSave)
                .setOnClickListener(v -> save());

        findViewById(R.id.btnFullNoteBack)
                .setOnClickListener(v -> leave());

        getOnBackPressedDispatcher().addCallback(
                this,
                new androidx.activity.OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        leave();
                    }
                }
        );
    }

    private int themeColor(int attr) {
        TypedValue value = new TypedValue();
        getTheme().resolveAttribute(attr, value, true);

        if (value.resourceId != 0) {
            return androidx.core.content.ContextCompat.getColor(
                    this, value.resourceId
            );
        }

        return value.data;
    }

    private String snapshot() {
        return title.getText() + "|" +
                content.getText() + "|" +
                note.getCategory() + "|" +
                note.getColor() + "|" +
                note.isPinned() + "|" +
                tools.formats();
    }

    private void leave() {
        if (snapshot().equals(original)) {
            finish();
            return;
        }

        themedDialog("Discard changes?",
                new String[]{"Keep editing", "Discard"},
                (dialog, which) -> {
                    if (which == 1) finish();
                });
    }

    private void save() {
        String t = title.getText().toString().trim();
        String c = content.getText().toString()
                .replaceAll("\\s+$", "");

        note.setTitle(t.isEmpty() ? "New note" : t);
        note.setContent(c);
        note.setFormats(tools.formats());
        note.setUpdatedAt(new Date());

        android.content.Context app = getApplicationContext();

        user().collection("notes")
                .document(note.getId())
                .set(note)
                .addOnSuccessListener(unused -> finish())
                .addOnFailureListener(e ->
                        Toast.makeText(app,
                                "Save failed: " + e.getMessage(),
                                Toast.LENGTH_LONG).show());
    }

    private DocumentReference user() {
        return FirebaseFirestore.getInstance()
                .collection("users")
                .document(FirebaseAuth.getInstance()
                        .getCurrentUser().getUid());
    }

    private void showChips() {
        category.setText(note.getCategory() + " ▾");
        colour.setText("Colour ▾");

        GradientDrawable pill = new GradientDrawable();
        pill.setColor(Color.parseColor(note.getColor()));
        pill.setCornerRadius(dp(18));

        colour.setBackground(pill);

        // Choose readable text based on selected note colour
        int color = Color.parseColor(note.getColor());

        double brightness =
                (0.299 * Color.red(color)) +
                        (0.587 * Color.green(color)) +
                        (0.114 * Color.blue(color));

        colour.setTextColor(
                brightness > 155
                        ? Color.parseColor("#352A45")
                        : Color.WHITE
        );
    }

    private int dp(int value) {
        return (int) (value * getResources()
                .getDisplayMetrics().density);
    }

    private void themedDialog(
            String heading,
            String[] options,
            android.content.DialogInterface.OnClickListener listener
    ) {
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(heading)
                .setItems(options, listener)
                .setNegativeButton("Cancel", null)
                .create();

        dialog.setOnShowListener(d -> {
            dialog.getWindow().setBackgroundDrawable(
                    new GradientDrawable() {{
                        setColor(themeColor(R.attr.plutoCard));
                        setCornerRadius(dp(18));
                    }}
            );

            int text = themeColor(R.attr.plutoText);

            int titleId = getResources().getIdentifier(
                    "alertTitle", "id", "android"
            );

            TextView titleView = dialog.findViewById(titleId);

            if (titleView != null) titleView.setTextColor(text);

            dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
                    .setTextColor(themeColor(R.attr.plutoPrimary));

            android.widget.ListView list = dialog.getListView();

            if (list != null) {
                list.setBackgroundColor(
                        themeColor(R.attr.plutoCard)
                );

                for (int i = 0; i < list.getChildCount(); i++) {
                    View child = list.getChildAt(i);

                    if (child instanceof TextView) {
                        ((TextView) child).setTextColor(text);
                    }
                }
            }
        });

        dialog.show();
    }

    private com.google.android.material.dialog.MaterialAlertDialogBuilder roundedDialog() {
        android.util.TypedValue card = new android.util.TypedValue();
        getTheme().resolveAttribute(R.attr.plutoCard, card, true);
        GradientDrawable box = new GradientDrawable();
        box.setColor(card.data);
        box.setCornerRadius(24 * getResources().getDisplayMetrics().density);
        return new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setBackground(box);
    }

    private void pickCategory() {
        user().get().addOnCompleteListener(task -> {
            List<String> list = new ArrayList<>(Arrays.asList(Note.CAT_STUDY, Note.CAT_PERSONAL));
            if (task.isSuccessful() && task.getResult().get("noteCategories") instanceof List)
                for (Object o : (List<?>) task.getResult().get("noteCategories"))
                    if (!list.contains(String.valueOf(o))) list.add(String.valueOf(o));

            List<String> options = new ArrayList<>(list);
            options.add("+ Category");

            roundedDialog().setTitle("Category")
                    .setAdapter(ListExtras.themed(this, options.toArray(new String[0])), (d, i) -> {
                        if (i == list.size()) {
                            addCategory();
                        } else {
                            note.setCategory(list.get(i));
                            showChips();
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });
    }

    private void addCategory() {
        float dp = getResources().getDisplayMetrics().density;
        android.util.TypedValue border = new android.util.TypedValue();
        getTheme().resolveAttribute(R.attr.plutoBorder, border, true);

        EditText input = new EditText(this);
        input.setHint("e.g. FYP");
        input.setSingleLine(true);

        GradientDrawable field = new GradientDrawable();
        field.setColor(Color.TRANSPARENT);
        field.setStroke((int) (1.5f * dp), border.data);
        field.setCornerRadius(14 * dp);
        input.setBackground(field);
        input.setPadding((int) (16 * dp), (int) (14 * dp), (int) (16 * dp), (int) (14 * dp));

        FrameLayout frame = new FrameLayout(this);
        frame.setPadding((int) (24 * dp), (int) (8 * dp), (int) (24 * dp), 0);
        frame.addView(input, new FrameLayout.LayoutParams(-1, -2));

        roundedDialog().setTitle("New category")
                .setView(frame)
                .setPositiveButton("Add", (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) return;
                    user().set(Collections.singletonMap("noteCategories", FieldValue.arrayUnion(name)),
                            SetOptions.merge());
                    note.setCategory(name);
                    showChips();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void pickColour() {
        String[] names = {"Pink", "Peach", "Yellow", "Mint", "Blue", "Purple"};
        float dp = getResources().getDisplayMetrics().density;
        android.util.TypedValue text = new android.util.TypedValue();
        getTheme().resolveAttribute(R.attr.plutoText, text, true);

        ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                this, android.R.layout.simple_list_item_1, names) {
            @Override
            public android.view.View getView(int position, android.view.View old, android.view.ViewGroup parent) {
                TextView row = (TextView) super.getView(position, old, parent);

                GradientDrawable dot = new GradientDrawable();
                dot.setShape(GradientDrawable.OVAL);
                dot.setColor(Color.parseColor(Note.PALETTE[position]));
                dot.setStroke((int) (1 * dp), 0x55000000);
                dot.setSize((int) (24 * dp), (int) (24 * dp));

                row.setCompoundDrawablesRelativeWithIntrinsicBounds(dot, null, null, null);
                row.setCompoundDrawablePadding((int) (16 * dp));
                row.setPadding((int) (24 * dp), 0, (int) (24 * dp), 0);
                row.setTextColor(text.data);
                return row;
            }
        };

        roundedDialog().setTitle("Note colour")
                .setAdapter(adapter, (d, i) -> {
                    note.setColor(Note.PALETTE[i]);
                    showChips();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    public void confirmDeleteNote() {

        new AlertDialog.Builder(this)
                .setTitle("Delete Note?")
                .setMessage("Are you sure you want to delete this note?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    deleteNoteWithUndo();
                })
                .show();
    }

    private void deleteNoteWithUndo() {

        DocumentReference ref = user()
                .collection("notes")
                .document(note.getId());

        View root = findViewById(R.id.fullNoteRoot);

        ref.delete()
                .addOnSuccessListener(unused -> {

                    Snackbar snackbar = Snackbar.make(
                            root,
                            "Note deleted",
                            Snackbar.LENGTH_LONG
                    );

                    snackbar.setAction("UNDO", v -> {

                        ref.set(note)
                                .addOnSuccessListener(done -> {
                                    Toast.makeText(
                                            this,
                                            "Note restored",
                                            Toast.LENGTH_SHORT
                                    ).show();

                                    finish();
                                })
                                .addOnFailureListener(e ->
                                        Toast.makeText(
                                                this,
                                                "Restore failed: " + e.getMessage(),
                                                Toast.LENGTH_LONG
                                        ).show()
                                );
                    });

                    snackbar.addCallback(
                            new Snackbar.Callback() {

                                @Override
                                public void onDismissed(
                                        Snackbar bar,
                                        int event
                                ) {
                                    super.onDismissed(bar, event);

                                    if (event != DISMISS_EVENT_ACTION) {
                                        finish();
                                    }
                                }
                            }
                    );

                    snackbar.show();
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
