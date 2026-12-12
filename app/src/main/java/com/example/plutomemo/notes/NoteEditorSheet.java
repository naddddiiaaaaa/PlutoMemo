
package com.example.plutomemo.notes;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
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

import java.util.Date;
import java.util.List;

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
    private Note note;

    private String selectedColor = Note.PALETTE[0];

    private LinearLayout colorRow;
    private AutoCompleteTextView category;

    // ==========================================
    // THEME COLOURS
    // ==========================================

    private int themeColor(int attr) {

        TypedValue value = new TypedValue();

        requireContext().getTheme()
                .resolveAttribute(attr, value, true);

        if (value.resourceId != 0) {

            return androidx.core.content.ContextCompat.getColor(
                    requireContext(),
                    value.resourceId
            );
        }

        return value.data;
    }

    private int dp(float value) {

        return (int) (
                value * getResources()
                        .getDisplayMetrics().density
        );
    }

    // ==========================================
    // ATTACH
    // ==========================================

    @Override
    public void onAttach(@NonNull Context context) {

        super.onAttach(context);

        if (context instanceof Listener) {
            listener = (Listener) context;
        }
    }

    // ==========================================
    // DIALOG
    // ==========================================

    @NonNull
    @Override
    public Dialog onCreateDialog(
            @Nullable Bundle savedInstanceState
    ) {

        BottomSheetDialog d =
                (BottomSheetDialog) super.onCreateDialog(
                        savedInstanceState
                );

        if (d.getWindow() != null) {

            d.getWindow().setSoftInputMode(
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            );
        }

        return d;
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle s
    ) {

        return inflater.inflate(
                R.layout.bottom_sheet_note_editor,
                container,
                false
        );
    }

    // ==========================================
    // MAIN VIEW
    // ==========================================

    @Override
    public void onViewCreated(
            @NonNull View v,
            @Nullable Bundle s
    ) {

        super.onViewCreated(v, s);

        note = (Note) requireArguments()
                .getSerializable(ARG_NOTE);

        TextView heading =
                v.findViewById(R.id.tvSheetHeading);

        EditText etTitle =
                v.findViewById(R.id.etTitle);

        EditText etContent =
                v.findViewById(R.id.etContent);

        TextView counter =
                v.findViewById(R.id.tvCounter);

        category =
                v.findViewById(R.id.noteCategoryInput);

        SwitchCompat swPin =
                v.findViewById(R.id.switchPin);

        MaterialButton btnSave =
                v.findViewById(R.id.btnSave);

        MaterialButton btnDelete =
                v.findViewById(R.id.btnDelete);

        colorRow =
                v.findViewById(R.id.colorRow);

        // ======================================
        // APPLY CURRENT THEME
        // ======================================

        int textColor = themeColor(R.attr.plutoText);

        int secondaryColor =
                themeColor(R.attr.plutoTextSecondary);

        int surfaceColor =
                themeColor(R.attr.plutoCard);

        heading.setTextColor(
                themeColor(R.attr.plutoPrimary)
        );

        etTitle.setTextColor(textColor);
        etContent.setTextColor(textColor);

        etTitle.setHintTextColor(secondaryColor);
        etContent.setHintTextColor(secondaryColor);

        counter.setTextColor(secondaryColor);
        category.setTextColor(textColor);
        category.setHintTextColor(secondaryColor);

        // ======================================
        // CATEGORY DROPDOWN
        // ======================================

        setupCategoryDropdown(surfaceColor, textColor);

        // ======================================
        // EDIT EXISTING NOTE
        // ======================================

        if (note != null) {

            heading.setText("Edit note");

            etTitle.setText(note.getTitle());

            etContent.setText(note.getContent());

            category.setText(
                    note.getCategory(),
                    false
            );

            swPin.setChecked(note.isPinned());

            selectedColor = note.getColor();

            btnDelete.setVisibility(View.VISIBLE);

        } else {

            heading.setText("New note");

            category.setText(
                    Note.CAT_STUDY,
                    false
            );

            btnDelete.setVisibility(View.GONE);
        }

        // ======================================
        // CHARACTER COUNTER
        // ======================================

        int len = etContent.getText().length();

        counter.setText(len + "/400");

        etContent.addTextChangedListener(
                new TextWatcher() {

                    @Override
                    public void beforeTextChanged(
                            CharSequence c,
                            int start,
                            int count,
                            int after
                    ) {
                    }

                    @Override
                    public void onTextChanged(
                            CharSequence c,
                            int start,
                            int before,
                            int count
                    ) {
                    }

                    @Override
                    public void afterTextChanged(Editable e) {

                        counter.setText(
                                e.length() + "/400"
                        );
                    }
                }
        );

        // ======================================
        // COLOUR OPTIONS
        // ======================================

        buildColorDots();

        // ======================================
        // SAVE NOTE
        // ======================================

        btnSave.setOnClickListener(x -> {

            String title =
                    etTitle.getText()
                            .toString()
                            .trim();

            String content =
                    etContent.getText()
                            .toString()
                            .trim();

            if (title.isEmpty() && content.isEmpty()) {

                etTitle.setError(
                        "Add a title or some content"
                );

                return;
            }

            Note out = note != null
                    ? note
                    : new Note();

            out.setTitle(
                    title.isEmpty()
                            ? "Untitled"
                            : title
            );

            out.setContent(content);

            String categoryName =
                    category.getText()
                            .toString()
                            .trim();

            if (categoryName.isEmpty()
                    || categoryName.equalsIgnoreCase("All")
                    || categoryName.equalsIgnoreCase("Pinned")) {

                category.setError(
                        "Enter a valid category"
                );

                return;
            }

            // Match existing category spelling

            for (String choice :
                    ((NotesActivity) requireActivity()).categories()) {

                if (choice.equalsIgnoreCase(categoryName)) {

                    categoryName = choice;

                    break;
                }
            }

            out.setCategory(categoryName);

            out.setColor(selectedColor);

            out.setPinned(swPin.isChecked());

            Date now = new Date();

            if (out.getCreatedAt() == null) {
                out.setCreatedAt(now);
            }

            out.setUpdatedAt(now);

            if (listener != null) {

                listener.onNoteSaved(out);
            }

            dismiss();
        });

        // ======================================
        // DELETE NOTE
        // ======================================

        btnDelete.setOnClickListener(x -> {

            if (listener != null && note != null) {

                listener.onNoteDeleted(note);
            }

            dismiss();
        });
    }

    // ==========================================
    // THEME-AWARE CATEGORY DROPDOWN
    // ==========================================

    private void setupCategoryDropdown(
            int surfaceColor,
            int textColor
    ) {

        List<String> choices =
                ((NotesActivity) requireActivity()).categories();

        ArrayAdapter<String> adapter =
                new ArrayAdapter<String>(
                        requireContext(),
                        android.R.layout.simple_dropdown_item_1line,
                        choices
                ) {

                    private TextView createRow(String value) {

                        TextView row = new TextView(
                                requireContext()
                        );

                        row.setText(value);

                        row.setTextSize(14);

                        row.setTextColor(textColor);

                        row.setGravity(
                                Gravity.CENTER_VERTICAL
                        );

                        row.setPadding(
                                dp(16),
                                dp(12),
                                dp(16),
                                dp(12)
                        );

                        row.setMinHeight(dp(48));

                        row.setBackgroundColor(surfaceColor);

                        return row;
                    }

                    @NonNull
                    @Override
                    public View getView(
                            int position,
                            @Nullable View convertView,
                            @NonNull ViewGroup parent
                    ) {

                        return createRow(
                                getItem(position)
                        );
                    }

                    @NonNull
                    @Override
                    public View getDropDownView(
                            int position,
                            @Nullable View convertView,
                            @NonNull ViewGroup parent
                    ) {

                        return createRow(
                                getItem(position)
                        );
                    }
                };

        category.setAdapter(adapter);

        category.setThreshold(1);

        // Dropdown background follows selected theme

        category.setDropDownBackgroundDrawable(
                new ColorDrawable(surfaceColor)
        );

        category.setDropDownVerticalOffset(dp(4));

        category.setOnClickListener(x -> {

            List<String> updatedChoices =
                    ((NotesActivity) requireActivity()).categories();

            ArrayAdapter<String> updatedAdapter =
                    new ArrayAdapter<String>(
                            requireContext(),
                            android.R.layout.simple_dropdown_item_1line,
                            updatedChoices
                    ) {

                        private TextView createRow(String value) {

                            TextView row = new TextView(
                                    requireContext()
                            );

                            row.setText(value);
                            row.setTextSize(14);
                            row.setTextColor(textColor);

                            row.setGravity(
                                    Gravity.CENTER_VERTICAL
                            );

                            row.setPadding(
                                    dp(16),
                                    dp(12),
                                    dp(16),
                                    dp(12)
                            );

                            row.setMinHeight(dp(48));

                            row.setBackgroundColor(surfaceColor);

                            return row;
                        }

                        @NonNull
                        @Override
                        public View getView(
                                int position,
                                View convertView,
                                @NonNull ViewGroup parent
                        ) {

                            return createRow(
                                    getItem(position)
                            );
                        }

                        @NonNull
                        @Override
                        public View getDropDownView(
                                int position,
                                View convertView,
                                @NonNull ViewGroup parent
                        ) {

                            return createRow(
                                    getItem(position)
                            );
                        }
                    };

            category.setAdapter(updatedAdapter);

            category.showDropDown();
        });
    }

    // ==========================================
    // BOTTOM SHEET
    // ==========================================

    @Override
    public void onStart() {

        super.onStart();

        View parent = (View) requireView().getParent();

        parent.setBackgroundColor(Color.TRANSPARENT);

        BottomSheetBehavior<View> behavior =
                BottomSheetBehavior.from(parent);

        behavior.setState(
                BottomSheetBehavior.STATE_EXPANDED
        );

        behavior.setSkipCollapsed(true);
    }

    // ==========================================
    // NOTE COLOUR SELECTION
    // ==========================================

    private void buildColorDots() {

        colorRow.removeAllViews();

        float density =
                getResources().getDisplayMetrics().density;

        int size = dp(40);

        int margin = dp(10);

        int primaryColor =
                themeColor(R.attr.plutoPrimary);

        int borderColor =
                themeColor(R.attr.plutoBorder);

        for (String hex : Note.PALETTE) {

            View dot = new View(requireContext());

            LinearLayout.LayoutParams lp =
                    new LinearLayout.LayoutParams(
                            size,
                            size
                    );

            lp.setMarginEnd(margin);

            dot.setLayoutParams(lp);

            GradientDrawable background =
                    new GradientDrawable();

            background.setShape(
                    GradientDrawable.OVAL
            );

            background.setColor(
                    Color.parseColor(hex)
            );

            boolean selected =
                    hex.equalsIgnoreCase(selectedColor);

            background.setStroke(
                    dp(selected ? 3 : 1),
                    selected
                            ? primaryColor
                            : borderColor
            );

            dot.setBackground(background);

            dot.setScaleX(
                    selected ? 1.12f : 1f
            );

            dot.setScaleY(
                    selected ? 1.12f : 1f
            );

            dot.setContentDescription(
                    "Note colour " + hex
            );

            dot.setOnClickListener(x -> {

                selectedColor = hex;

                buildColorDots();
            });

            colorRow.addView(dot);
        }
    }
}
