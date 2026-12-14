
package com.example.plutomemo.notes;

import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.StaggeredGridLayoutManager;

import com.example.plutomemo.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.List;

class ListExtras {

    static int sortMode = 0;

    // =====================================
    // SORT
    // =====================================

    static void sort(List<Note> list) {
        // Keeps default order (date edited)
    }


    // =====================================
    // THEMED LIST
    // =====================================

    static ArrayAdapter<String> themed(
            android.content.Context c,
            String[] items
    ) {

        TypedValue text = new TypedValue();

        c.getTheme().resolveAttribute(
                R.attr.plutoText,
                text,
                true
        );

        return new ArrayAdapter<String>(
                c,
                android.R.layout.simple_list_item_1,
                items
        ) {

            @Override
            public android.view.View getView(
                    int position,
                    android.view.View old,
                    android.view.ViewGroup parent
            ) {

                TextView row = (TextView) super.getView(
                        position,
                        old,
                        parent
                );

                row.setTextColor(text.data);

                int side = (int) (
                        24 * c.getResources()
                                .getDisplayMetrics().density
                );

                row.setPadding(side, 0, side, 0);

                return row;
            }
        };
    }


    // =====================================
    // ROUNDED DIALOG
    // =====================================

    private static MaterialAlertDialogBuilder roundedDialog(
            AppCompatActivity a
    ) {

        TypedValue card = new TypedValue();

        a.getTheme().resolveAttribute(
                R.attr.plutoCard,
                card,
                true
        );

        GradientDrawable box = new GradientDrawable();

        box.setColor(card.data);

        box.setCornerRadius(
                24 * a.getResources()
                        .getDisplayMetrics().density
        );

        return new MaterialAlertDialogBuilder(a)
                .setBackground(box);
    }


    // =====================================
    // OPTIONS MENU
    // =====================================

    static void menu(
            AppCompatActivity a,
            List<Note> all,
            CollectionReference ref,
            Runnable refresh
    ) {

        String[] options = {
                "Switch list / gallery",
                "Select notes to delete"
        };

        roundedDialog(a)

                .setTitle("Options")

                .setAdapter(
                        themed(a, options),
                        (dialog, position) -> {

                            if (position == 0) {

                                RecyclerView rv =
                                        a.findViewById(R.id.rvNotes);

                                StaggeredGridLayoutManager manager =
                                        (StaggeredGridLayoutManager)
                                                rv.getLayoutManager();

                                if (manager != null) {

                                    manager.setSpanCount(
                                            manager.getSpanCount() == 2
                                                    ? 1
                                                    : 2
                                    );
                                }

                            } else {

                                select(
                                        a,
                                        new ArrayList<>(all),
                                        ref
                                );
                            }
                        }
                )

                .setNegativeButton("Cancel", null)

                .show();
    }


    // =====================================
    // SELECT MULTIPLE NOTES
    // =====================================

    private static void select(
            AppCompatActivity a,
            List<Note> notes,
            CollectionReference ref
    ) {

        if (notes.isEmpty()) {

            Toast.makeText(
                    a,
                    "No notes available",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        String[] titles = new String[notes.size()];

        boolean[] checked = new boolean[notes.size()];

        for (int i = 0; i < notes.size(); i++) {

            String title = notes.get(i).getTitle();

            titles[i] = (
                    title == null || title.trim().isEmpty()
                            ? "Untitled Note"
                            : title
            );
        }

        roundedDialog(a)

                .setTitle("Select notes")

                .setMultiChoiceItems(
                        titles,
                        checked,
                        (dialog, index, isChecked) -> {

                            checked[index] = isChecked;
                        }
                )

                .setNegativeButton("Cancel", null)

                .setPositiveButton("Delete", (dialog, which) -> {

                    List<Note> selected = new ArrayList<>();

                    for (int i = 0; i < checked.length; i++) {

                        if (checked[i]) {

                            selected.add(notes.get(i));
                        }
                    }

                    if (selected.isEmpty()) {

                        Toast.makeText(
                                a,
                                "Please select at least one note",
                                Toast.LENGTH_SHORT
                        ).show();

                        return;
                    }

                    showDeleteConfirmation(
                            a,
                            selected,
                            ref
                    );
                })

                .show();
    }


    // =====================================
    // DELETE CONFIRMATION
    // =====================================

    private static void showDeleteConfirmation(
            AppCompatActivity a,
            List<Note> selected,
            CollectionReference ref
    ) {

        int count = selected.size();

        roundedDialog(a)

                .setTitle("Delete " + count + " note(s)?")

                .setNegativeButton("Cancel", null)

                .setPositiveButton("Delete", (dialog, which) -> {

                    deleteSelectedNotes(
                            a,
                            selected,
                            ref
                    );
                })

                .show();
    }


    // =====================================
    // DELETE MULTIPLE NOTES
    // =====================================

    private static void deleteSelectedNotes(
            AppCompatActivity a,
            List<Note> selected,
            CollectionReference ref
    ) {

        if (selected.isEmpty()) return;

        WriteBatch batch = ref.getFirestore().batch();

        for (Note note : selected) {

            if (note.getId() == null
                    || note.getId().trim().isEmpty()) {

                Toast.makeText(
                        a,
                        "A note has missing ID",
                        Toast.LENGTH_LONG
                ).show();

                return;
            }

            batch.delete(
                    ref.document(note.getId())
            );
        }

        batch.commit()

                .addOnSuccessListener(unused -> {

                    showUndoSnackbar(
                            a,
                            selected,
                            ref
                    );
                })

                .addOnFailureListener(error -> {

                    Toast.makeText(
                            a,
                            "Delete failed: " + error.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }


    // =====================================
    // UNDO SNACKBAR
    // =====================================

    private static void showUndoSnackbar(
            AppCompatActivity a,
            List<Note> deletedNotes,
            CollectionReference ref
    ) {

        View root = a.findViewById(R.id.notesRoot);

        if (root == null) return;

        int count = deletedNotes.size();

        Snackbar snackbar = Snackbar.make(
                root,
                count == 1
                        ? "1 note deleted"
                        : count + " notes deleted",
                Snackbar.LENGTH_LONG
        );

        snackbar.setAction("UNDO", v -> {

            restoreNotes(
                    a,
                    deletedNotes,
                    ref
            );
        });

        snackbar.setActionTextColor(0xFFFF80AB);

        snackbar.show();
    }


    // =====================================
    // RESTORE DELETED NOTES
    // =====================================

    private static void restoreNotes(
            AppCompatActivity a,
            List<Note> deletedNotes,
            CollectionReference ref
    ) {

        WriteBatch batch = FirebaseFirestore
                .getInstance()
                .batch();

        for (Note note : deletedNotes) {

            if (note.getId() == null) continue;

            batch.set(
                    ref.document(note.getId()),
                    note
            );
        }

        batch.commit()

                .addOnSuccessListener(unused -> {

                    Toast.makeText(
                            a,
                            deletedNotes.size()
                                    + " note(s) restored successfully",
                            Toast.LENGTH_SHORT
                    ).show();
                })

                .addOnFailureListener(error -> {

                    Toast.makeText(
                            a,
                            "Restore failed: " + error.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }
}
