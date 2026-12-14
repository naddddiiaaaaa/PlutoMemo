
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

        for (int i = 0; i < bar.getChildCount(); i++) {

            if (bar.getChildAt(i) instanceof TextView) {

                TextView t = (TextView) bar.getChildAt(i);

                tools.put(t.getText().toString(), t);
            }
        }

        bar.removeAllViews();

        HorizontalScrollView scroll =
                (HorizontalScrollView) bar.getParent();

        scroll.setFillViewport(true);

        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(8), 0, dp(8), 0);
        bar.setBackground(round(24));

        button(bar, "Aa", v -> format());

        button(bar, "☑", v -> run("☑"));

        button(bar, "📎", v -> menu(v, new String[][]{
                {"Attach file", "📎"},
                {"My attachments", "🗂"},
                {"Take photo", "📷"},
                {"Record audio", "🎙"}
        }));

        button(bar, "✎", v -> run("✏️"));

        button(bar, "↶", v -> run("↶"));

        button(bar, "⋯", v -> menu(v, new String[][]{
                {"Find in note", "🔍"},
                {"Pin / Unpin", "📌"},
                {"Share as PDF", "📤"},
                {"Delete Note", "DELETE"}
        }));

        ViewCompat.requestApplyInsets(
                a.findViewById(R.id.fullNoteRoot)
        );
    }

    private int dp(int value) {

        return (int) (
                value * a.getResources()
                        .getDisplayMetrics().density
        );
    }

    private int attrColor(int attr) {

        TypedValue value = new TypedValue();

        a.getTheme().resolveAttribute(attr, value, true);

        return value.resourceId != 0
                ? ContextCompat.getColor(a, value.resourceId)
                : value.data;
    }

    private GradientDrawable round(int radius) {

        GradientDrawable bg = new GradientDrawable();

        bg.setColor(attrColor(R.attr.plutoCard));
        bg.setCornerRadius(dp(radius));
        bg.setStroke(dp(1), attrColor(R.attr.plutoBorder));

        return bg;
    }

    private void button(
            LinearLayout row,
            String label,
            View.OnClickListener action
    ) {

        TextView t = new TextView(a);

        t.setText(label);
        t.setTextSize(label.length() > 3 ? 14 : 20);
        t.setMaxLines(1);
        t.setTextColor(attrColor(R.attr.plutoText));
        t.setGravity(Gravity.CENTER);

        TypedValue ripple = new TypedValue();

        a.getTheme().resolveAttribute(
                android.R.attr.selectableItemBackground,
                ripple,
                true
        );

        t.setBackgroundResource(ripple.resourceId);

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

    private void run(String key) {

        View tool = tools.get(key);

        if (tool != null) {
            tool.performClick();
        }
    }

    private void menu(View anchor, String[][] items) {

        LinearLayout box = new LinearLayout(a);

        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(6), 0, dp(6));

        GradientDrawable bg = round(16);

        bg.setColor(
                androidx.core.graphics.ColorUtils.compositeColors(
                        attrColor(R.attr.plutoCard),
                        attrColor(R.attr.plutoBackground)
                )
        );

        box.setBackground(bg);

        android.widget.PopupWindow popup =
                new android.widget.PopupWindow(
                        box,
                        dp(210),
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        true
                );

        popup.setElevation(dp(8));

        for (String[] item : items) {

            TextView t = new TextView(a);

            t.setText(item[0]);
            t.setTextSize(16);

            t.setTextColor(
                    item[1].equals("DELETE")
                            ? 0xFFFF5252
                            : attrColor(R.attr.plutoText)
            );

            t.setGravity(Gravity.CENTER_VERTICAL);

            t.setPadding(dp(18), 0, dp(18), 0);

            t.setOnClickListener(v -> {

                popup.dismiss();

                if (item[1].equals("DELETE")) {

                    if (a instanceof FullNoteActivity) {

                        ((FullNoteActivity) a)
                                .confirmDeleteNote();
                    }

                } else {

                    run(item[1]);
                }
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

    private void format() {

        BottomSheetDialog sheet = new BottomSheetDialog(a);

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
        heading.setTextColor(attrColor(R.attr.plutoText));

        box.addView(heading);

        row(box, "Heading", "Subheading", "Body");

        row(box, "B", "I", "U", "S", "🖍");

        row(box, "☑", "•", "–", "1.", "←", "→");

        sheet.setContentView(box);

        sheet.show();
    }

    private void row(LinearLayout box, String... keys) {

        LinearLayout row = new LinearLayout(a);

        row.setBackground(round(14));

        for (String key : keys) {

            button(row, key, v -> run(key));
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
