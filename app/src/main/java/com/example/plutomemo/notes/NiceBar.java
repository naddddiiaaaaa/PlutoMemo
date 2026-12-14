
package com.example.plutomemo.notes;

import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;

import com.example.plutomemo.R;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.util.HashMap;
import java.util.Map;

class NiceBar {

    private final AppCompatActivity a;
    private final Map<String, View> tools = new HashMap<>();

    NiceBar(AppCompatActivity activity) {

        a = activity;

        LinearLayout bar = a.findViewById(R.id.noteTools);

        // Collect existing NoteTools and NoteExtras actions.
        for (int i = 0; i < bar.getChildCount(); i++) {

            View child = bar.getChildAt(i);

            if (child instanceof TextView) {

                TextView t = (TextView) child;

                tools.put(
                        t.getText().toString(),
                        t
                );
            }
        }

        // Rebuild toolbar.
        bar.removeAllViews();

        HorizontalScrollView scroll =
                (HorizontalScrollView) bar.getParent();

        scroll.setFillViewport(true);
        scroll.setHorizontalScrollBarEnabled(false);

        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(8), 0, dp(8), 0);
        bar.setBackground(round(24));

        // Formatting
        button(bar, "Aa", v -> format());

        // Checklist
        button(bar, "☑", v -> run("☑"));

        // Attachments
        button(bar, "📎", v -> menu(v, new String[][]{
                {"Attach file", "📎"},
                {"My attachments", "🗂"},
                {"Take photo", "📷"},
                {"Record audio", "🎙"}
        }));

        // Drawing
        button(bar, "✎", v -> run("✏️"));

        // Undo
        button(bar, "↶", v -> run("↶"));

        // More options
        button(bar, "⋯", v -> menu(v, new String[][]{
                {"Find in note", "🔍"},
                {"Pin / Unpin", "📌"},
                {"Share as PDF", "📤"}
        }));

        View root = a.findViewById(R.id.fullNoteRoot);

        ViewCompat.requestApplyInsets(root);
    }

    // =========================================
    // DP
    // =========================================

    private int dp(int value) {

        return (int) (
                value * a.getResources()
                        .getDisplayMetrics().density
        );
    }

    // =========================================
    // THEME COLOUR
    // =========================================

    private int attrColor(int attr) {

        TypedValue value = new TypedValue();

        a.getTheme().resolveAttribute(
                attr,
                value,
                true
        );

        return value.resourceId != 0
                ? ContextCompat.getColor(a, value.resourceId)
                : value.data;
    }

    // =========================================
    // ROUNDED BACKGROUND
    // =========================================

    private GradientDrawable round(int radius) {

        GradientDrawable bg = new GradientDrawable();

        bg.setColor(
                attrColor(R.attr.plutoCard)
        );

        bg.setCornerRadius(dp(radius));

        bg.setStroke(
                dp(1),
                attrColor(R.attr.plutoBorder)
        );

        return bg;
    }

    // =========================================
    // TOOLBAR BUTTON
    // =========================================

    private void button(
            LinearLayout row,
            String label,
            View.OnClickListener action
    ) {

        TextView t = new TextView(a);

        t.setText(label);

        t.setTextSize(
                label.length() > 3 ? 14 : 20
        );

        t.setMaxLines(1);

        t.setTextColor(
                attrColor(R.attr.plutoText)
        );

        t.setGravity(Gravity.CENTER);

        TypedValue ripple = new TypedValue();

        a.getTheme().resolveAttribute(
                android.R.attr.selectableItemBackground,
                ripple,
                true
        );

        if (ripple.resourceId != 0) {
            t.setBackgroundResource(ripple.resourceId);
        }

        t.setOnClickListener(action);

        row.addView(
                t,
                new LinearLayout.LayoutParams(
                        0,
                        dp(46),
                        1
                )
        );
    }

    // =========================================
    // RUN EXISTING TOOL
    // =========================================

    private void run(String key) {

        View tool = tools.get(key);

        if (tool != null) {

            tool.performClick();

        } else {

            android.widget.Toast.makeText(
                    a,
                    "Tool unavailable: " + key,
                    android.widget.Toast.LENGTH_SHORT
            ).show();
        }
    }

    // =========================================
    // POPUP MENU
    // =========================================

    private void menu(
            View anchor,
            String[][] items
    ) {

        LinearLayout box = new LinearLayout(a);

        box.setOrientation(LinearLayout.VERTICAL);

        box.setPadding(
                0,
                dp(6),
                0,
                dp(6)
        );

        box.setBackground(round(16));

        android.widget.PopupWindow popup =
                new android.widget.PopupWindow(
                        box,
                        dp(210),
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        true
                );

        popup.setBackgroundDrawable(round(16));

        popup.setElevation(dp(8));

        popup.setOutsideTouchable(true);

        for (String[] item : items) {

            TextView t = new TextView(a);

            t.setText(item[0]);

            t.setTextSize(16);

            t.setTextColor(
                    attrColor(R.attr.plutoText)
            );

            t.setGravity(Gravity.CENTER_VERTICAL);

            t.setPadding(
                    dp(18),
                    0,
                    dp(18),
                    0
            );

            t.setBackgroundResource(
                    android.R.drawable.list_selector_background
            );

            t.setOnClickListener(v -> {

                popup.dismiss();

                run(item[1]);
            });

            box.addView(
                    t,
                    new LinearLayout.LayoutParams(
                            -1,
                            dp(48)
                    )
            );
        }

        popup.showAsDropDown(
                anchor,
                0,
                -(anchor.getHeight()
                        + dp(48 * items.length + 20))
        );
    }

    // =========================================
    // FORMAT BOTTOM SHEET
    // =========================================

    private void format() {

        BottomSheetDialog sheet =
                new BottomSheetDialog(a);

        LinearLayout box = new LinearLayout(a);

        box.setOrientation(LinearLayout.VERTICAL);

        box.setPadding(
                dp(20),
                dp(18),
                dp(20),
                dp(25)
        );

        box.setBackground(round(22));

        TextView heading = new TextView(a);

        heading.setText("Format");

        heading.setTextSize(19);

        heading.setTypeface(
                heading.getTypeface(),
                android.graphics.Typeface.BOLD
        );

        heading.setTextColor(
                attrColor(R.attr.plutoText)
        );

        box.addView(heading);

        // Heading styles
        row(box, "Heading", "Subheading", "Body");

        // Text formatting
        row(box, "B", "I", "U", "S", "🖍");

        // Lists and indentation
        row(box, "☑", "•", "–", "1.", "←", "→");

        sheet.setContentView(box);

        sheet.show();
    }

    // =========================================
    // FORMAT ROW
    // =========================================

    private void row(
            LinearLayout box,
            String... keys
    ) {

        LinearLayout row = new LinearLayout(a);

        row.setGravity(Gravity.CENTER_VERTICAL);

        row.setBackground(round(14));

        for (String key : keys) {

            button(
                    row,
                    key,
                    v -> run(key)
            );
        }

        LinearLayout.LayoutParams lp =
                new LinearLayout.LayoutParams(
                        -1,
                        dp(48)
                );

        lp.topMargin = dp(11);

        box.addView(row, lp);
    }
}
