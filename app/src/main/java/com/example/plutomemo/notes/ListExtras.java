package com.example.plutomemo.notes;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.StaggeredGridLayoutManager;
import com.example.plutomemo.R;
import com.google.firebase.firestore.CollectionReference;
import java.util.*;

class ListExtras {
    static int sortMode = 0; // 0 edited, 1 created, 2 title

    static void sort(List<Note> list) {
        if (sortMode == 0) return;
        Collections.sort(list, (x, y) -> {
            if (x.isPinned() != y.isPinned()) return x.isPinned() ? -1 : 1;
            if (sortMode == 2) return String.valueOf(x.getTitle()).compareToIgnoreCase(String.valueOf(y.getTitle()));
            long cx = x.getCreatedAt() == null ? 0 : x.getCreatedAt().getTime();
            long cy = y.getCreatedAt() == null ? 0 : y.getCreatedAt().getTime();
            return Long.compare(cy, cx);
        });
    }

    static void menu(AppCompatActivity a, List<Note> all, CollectionReference ref, Runnable refresh) {
        String[] options = {"Switch list / gallery", "Select notes to delete"};
        new AlertDialog.Builder(a).setItems(options, (d, i) -> {
            if (i == 0) {
                RecyclerView rv = a.findViewById(R.id.rvNotes);
                StaggeredGridLayoutManager m = (StaggeredGridLayoutManager) rv.getLayoutManager();
                m.setSpanCount(m.getSpanCount() == 2 ? 1 : 2);
            } else select(a, new ArrayList<>(all), ref);
        }).show();
    }

    private static void select(AppCompatActivity a, List<Note> notes, CollectionReference ref) {
        String[] titles = new String[notes.size()];
        for (int i = 0; i < titles.length; i++) titles[i] = String.valueOf(notes.get(i).getTitle());
        boolean[] checked = new boolean[titles.length];
        new AlertDialog.Builder(a).setTitle("Select notes")
                .setMultiChoiceItems(titles, checked, (d, i, on) -> checked[i] = on)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, w) -> {
                    int count = 0;
                    for (boolean c : checked) if (c) count++;
                    if (count == 0) return;
                    new AlertDialog.Builder(a).setTitle("Delete " + count + " note(s)?")
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Delete", (x, y) -> {
                                for (int i = 0; i < checked.length; i++)
                                    if (checked[i]) ref.document(notes.get(i).getId()).delete();
                            }).show();
                }).show();
    }
}