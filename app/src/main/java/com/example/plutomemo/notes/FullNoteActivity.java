
package com.example.plutomemo.notes;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.plutomemo.R;
import com.example.plutomemo.login.ThemeManager;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Arrays;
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

    private void pickCategory() {
        user().get().addOnCompleteListener(task -> {

            List<String> list = new ArrayList<>(
                    Arrays.asList(
                            Note.CAT_STUDY,
                            Note.CAT_PERSONAL
                    )
            );

            if (task.isSuccessful() &&
                    task.getResult() != null &&
                    task.getResult().get("noteCategories") instanceof List) {

                for (Object o : (List<?>)
                        task.getResult().get("noteCategories")) {

                    String value = String.valueOf(o);

                    if (!list.contains(value)) {
                        list.add(value);
                    }
                }
            }

            themedDialog("Category",
                    list.toArray(new String[0]),
                    (d, i) -> {
                        note.setCategory(list.get(i));
                        showChips();
                    });
        });
    }

    private void pickColour() {
        String[] names = {
                "Pink", "Peach", "Yellow",
                "Mint", "Blue", "Purple"
        };

        themedDialog("Note colour", names, (d, i) -> {
            note.setColor(Note.PALETTE[i]);
            showChips();
        });
    }
}
