package com.example.plutomemo.notes;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SwitchCompat;

import com.example.plutomemo.R;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;

import java.util.Date;

/** Create / edit sheet. The host Activity must implement Listener. */
public class NoteEditorSheet extends BottomSheetDialogFragment {

    public interface Listener {
        void onNoteSaved(Note note);
        void onNoteDeleted(Note note);
    }

    private static final String ARG_NOTE = "note";

    public static NoteEditorSheet newInstance(@Nullable Note note) {
        NoteEditorSheet s = new NoteEditorSheet();
        Bundle b = new Bundle();
        b.putSerializable(ARG_NOTE, note);
        s.setArguments(b);
        return s;
    }

    private Listener listener;
    private Note note;                 // null = creating
    private String selectedColor = Note.PALETTE[0];
    private LinearLayout colorRow;

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        if (context instanceof Listener) listener = (Listener) context;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        BottomSheetDialog d = (BottomSheetDialog) super.onCreateDialog(savedInstanceState);
        if (d.getWindow() != null) {
            d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        return d;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        return inflater.inflate(R.layout.bottom_sheet_note_editor, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle s) {
        super.onViewCreated(v, s);
        note = (Note) requireArguments().getSerializable(ARG_NOTE);

        TextView heading = v.findViewById(R.id.tvSheetHeading);
        EditText etTitle = v.findViewById(R.id.etTitle);
        EditText etContent = v.findViewById(R.id.etContent);
        TextView counter = v.findViewById(R.id.tvCounter);
        android.widget.AutoCompleteTextView category = v.findViewById(R.id.noteCategoryInput);
        java.util.List<String> choices = ((NotesActivity) requireActivity()).categories();
        category.setAdapter(new android.widget.ArrayAdapter<>(requireContext(), android.R.layout.simple_dropdown_item_1line, choices));
        category.setThreshold(1);
        category.setOnClickListener(x -> {
            category.setAdapter(new android.widget.ArrayAdapter<>(requireContext(), android.R.layout.simple_dropdown_item_1line, ((NotesActivity) requireActivity()).categories()));
            category.showDropDown();
        });
        SwitchCompat swPin = v.findViewById(R.id.switchPin);
        MaterialButton btnSave = v.findViewById(R.id.btnSave);
        MaterialButton btnDelete = v.findViewById(R.id.btnDelete);
        colorRow = v.findViewById(R.id.colorRow);

        if (note != null) {
            heading.setText("Edit note");
            etTitle.setText(note.getTitle());
            etContent.setText(note.getContent());
            category.setText(note.getCategory(), false);
            swPin.setChecked(note.isPinned());
            selectedColor = note.getColor();
            btnDelete.setVisibility(View.VISIBLE);
        } else {
            category.setText(Note.CAT_STUDY, false);
        }

        int len = etContent.getText().length();
        counter.setText(len + "/400");
        etContent.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence c, int a, int b, int d) { }
            @Override public void onTextChanged(CharSequence c, int a, int b, int d) { }
            @Override public void afterTextChanged(Editable e) { counter.setText(e.length() + "/400"); }
        });

        buildColorDots();

        btnSave.setOnClickListener(x -> {
            String title = etTitle.getText().toString().trim();
            String content = etContent.getText().toString().trim();
            if (title.isEmpty() && content.isEmpty()) {
                etTitle.setError("Add a title or some content");
                return;
            }
            Note out = note != null ? note : new Note();
            out.setTitle(title.isEmpty() ? "Untitled" : title);
            out.setContent(content);
            String categoryName = category.getText().toString().trim();
            if (categoryName.isEmpty() || categoryName.equalsIgnoreCase("All") || categoryName.equalsIgnoreCase("Pinned")) { category.setError("Enter a valid category"); return; }
            for (String choice : ((NotesActivity) requireActivity()).categories()) if (choice.equalsIgnoreCase(categoryName)) { categoryName = choice; break; }
            out.setCategory(categoryName);
            out.setColor(selectedColor);
            out.setPinned(swPin.isChecked());
            Date now = new Date();
            if (out.getCreatedAt() == null) out.setCreatedAt(now);
            out.setUpdatedAt(now);
            if (listener != null) listener.onNoteSaved(out);
            dismiss();
        });

        btnDelete.setOnClickListener(x -> {
            if (listener != null && note != null) listener.onNoteDeleted(note);
            dismiss();
        });
    }

    @Override
    public void onStart() {
        super.onStart();
        View parent = (View) requireView().getParent();
        parent.setBackgroundColor(Color.TRANSPARENT);
        BottomSheetBehavior.from(parent).setState(BottomSheetBehavior.STATE_EXPANDED);
        BottomSheetBehavior.from(parent).setSkipCollapsed(true);
    }

    private void buildColorDots() {
        colorRow.removeAllViews();
        float d = getResources().getDisplayMetrics().density;
        int size = (int) (40 * d);
        int margin = (int) (10 * d);
        for (String hex : Note.PALETTE) {
            View dot = new View(requireContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMarginEnd(margin);
            dot.setLayoutParams(lp);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(Color.parseColor(hex));
            boolean sel = hex.equalsIgnoreCase(selectedColor);
            g.setStroke((int) ((sel ? 3 : 1) * d),
                    sel ? androidx.core.content.ContextCompat.getColor(requireContext(), R.color.primary) : Color.parseColor("#22000000"));
            dot.setBackground(g);
            dot.setScaleX(sel ? 1.15f : 1f);
            dot.setScaleY(sel ? 1.15f : 1f);
            dot.setContentDescription("Note colour " + hex);
            dot.setOnClickListener(x -> { selectedColor = hex; buildColorDots(); });
            colorRow.addView(dot);
        }
    }
}