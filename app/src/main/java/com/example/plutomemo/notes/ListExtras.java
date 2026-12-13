package com.example.plutomemo.notes;

import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.StaggeredGridLayoutManager;
import com.example.plutomemo.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.CollectionReference;
import java.util.*;

class ListExtras {
    static int sortMode = 0;

    static void sort(List<Note> list) {
        // Keeps the default order (date edited)
    }
    static android.widget.ArrayAdapter<String> themed(android.content.Context c, String[] items) {
        TypedValue text = new TypedValue();
        c.getTheme().resolveAttribute(R.attr.plutoText, text, true);
        return new android.widget.ArrayAdapter<String>(c, android.R.layout.simple_list_item_1, items) {
            @Override
            public android.view.View getView(int position, android.view.View old, android.view.ViewGroup parent) {
                android.widget.TextView row = (android.widget.TextView) super.getView(position, old, parent);
                row.setTextColor(text.data);
                int side = (int) (24 * c.getResources().getDisplayMetrics().density);
                row.setPadding(side, 0, side, 0);
                return row;
            }
        };
    }
    private static MaterialAlertDialogBuilder roundedDialog(AppCompatActivity a) {
        TypedValue card = new TypedValue();
        a.getTheme().resolveAttribute(R.attr.plutoCard, card, true);
        GradientDrawable box = new GradientDrawable();
        box.setColor(card.data);
        box.setCornerRadius(24 * a.getResources().getDisplayMetrics().density);
        return new MaterialAlertDialogBuilder(a).setBackground(box);
    }

    static void menu(AppCompatActivity a, List<Note> all, CollectionReference ref, Runnable refresh) {
        String[] options = {"Switch list / gallery", "Select notes to delete"};
        roundedDialog(a)
                .setTitle("Options")
                .setAdapter(themed(a, options), (d, i) -> {
                    if (i == 0) {
                        RecyclerView rv = a.findViewById(R.id.rvNotes);
                        StaggeredGridLayoutManager m = (StaggeredGridLayoutManager) rv.getLayoutManager();
                        m.setSpanCount(m.getSpanCount() == 2 ? 1 : 2);
                    } else {
                        select(a, new ArrayList<>(all), ref);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static void select(AppCompatActivity a, List<Note> notes, CollectionReference ref) {
        String[] titles = new String[notes.size()];
        for (int i = 0; i < titles.length; i++) titles[i] = String.valueOf(notes.get(i).getTitle());
        boolean[] checked = new boolean[titles.length];

        roundedDialog(a)
                .setTitle("Select notes")
                .setMultiChoiceItems(titles, checked, (d, i, on) -> checked[i] = on)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, w) -> {
                    int count = 0;
                    for (boolean c : checked) if (c) count++;
                    if (count == 0) return;
                    roundedDialog(a)
                            .setTitle("Delete " + count + " note(s)?")
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Delete", (x, y) -> {
                                for (int i = 0; i < checked.length; i++)
                                    if (checked[i]) ref.document(notes.get(i).getId()).delete();
                            })
                            .show();
                })
                .show();
    }
}