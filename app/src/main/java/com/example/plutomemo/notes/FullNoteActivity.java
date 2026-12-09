
package com.example.plutomemo.notes;

import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.plutomemo.R;
import com.example.plutomemo.login.ThemeManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class FullNoteActivity extends AppCompatActivity {

    private Note note;

    private EditText title;
    private EditText content;
    private TextView date;

    private MaterialButton save;
    private MaterialButton back;

    private boolean isSaving = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        ThemeManager.apply(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_full_note);

        note = (Note) getIntent().getSerializableExtra("note");

        if (note == null) {
            finish();
            return;
        }

        MaterialCardView noteCard = findViewById(R.id.fullNoteCard);

        title = findViewById(R.id.tvFullNoteTitle);
        content = findViewById(R.id.tvFullNoteContent);
        TextView category = findViewById(R.id.tvFullNoteCategory);
        date = findViewById(R.id.tvFullNoteDate);
        TextView pin = findViewById(R.id.tvFullNotePin);

        back = findViewById(R.id.btnFullNoteBack);
        save = findViewById(R.id.btnFullNoteSave);

        // NOTE COLOUR
        try {
            noteCard.setCardBackgroundColor(
                    Color.parseColor(note.getColor())
            );
        } catch (Exception e) {
            noteCard.setCardBackgroundColor(
                    Color.parseColor(Note.PALETTE[0])
            );
        }

        // NOTE TITLE
        title.setText(
                note.getTitle() == null ? "" : note.getTitle()
        );

        // NOTE CONTENT
        content.setText(
                note.getContent() == null ? "" : note.getContent()
        );

        // CATEGORY
        String cat = note.getCategory() == null
                ? "" : note.getCategory();

        category.setText(
                Note.CAT_STUDY.equals(cat) ? "📚 Study"
                        : Note.CAT_PERSONAL.equals(cat) ? "🌿 Personal"
                          : cat
        );

        // DATE
        updateDate();

        // PIN
        pin.setVisibility(
                note.isPinned() ? View.VISIBLE : View.GONE
        );

        // BACK BUTTON
        back.setOnClickListener(v -> finish());

        // SAVE BUTTON
        save.setOnClickListener(v -> saveNote());
    }

    private void updateDate() {

        Date updated = note.getUpdatedAt() != null
                ? note.getUpdatedAt()
                : note.getCreatedAt();

        date.setText(
                updated == null ? ""
                        : new SimpleDateFormat(
                        "d MMM yyyy, h:mm a",
                        Locale.getDefault()
                ).format(updated)
        );
    }

    private void saveNote() {

        if (isSaving) return;

        String newTitle = title.getText().toString().trim();
        String newContent = content.getText().toString().trim();

        if (newTitle.isEmpty()) {
            title.setError("Please enter note title");
            title.requestFocus();
            return;
        }

        if (newContent.isEmpty()) {
            content.setError("Please enter note content");
            content.requestFocus();
            return;
        }

        FirebaseUser user =
                FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            Toast.makeText(this,
                    "Please login again",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        if (note.getId() == null || note.getId().trim().isEmpty()) {
            Toast.makeText(this,
                    "Note ID is missing",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        isSaving = true;
        save.setEnabled(false);
        save.setText("Saving...");

        Date updatedAt = new Date();

        Map<String, Object> updates = new HashMap<>();
        updates.put("title", newTitle);
        updates.put("content", newContent);
        updates.put("updatedAt", updatedAt);

        FirebaseFirestore.getInstance()
                .collection("users")
                .document(user.getUid())
                .collection("notes")
                .document(note.getId())
                .update(updates)
                .addOnSuccessListener(unused -> {

                    note.setTitle(newTitle);
                    note.setContent(newContent);
                    note.setUpdatedAt(updatedAt);

                    Toast.makeText(this,
                            "Note saved successfully!",
                            Toast.LENGTH_SHORT).show();

                    setResult(RESULT_OK);
                    finish();
                })
                .addOnFailureListener(e -> {

                    isSaving = false;
                    save.setEnabled(true);
                    save.setText("Save");

                    Toast.makeText(this,
                            "Save failed: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }
}
