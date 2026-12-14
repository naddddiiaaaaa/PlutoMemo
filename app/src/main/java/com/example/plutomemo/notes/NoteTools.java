package com.example.plutomemo.notes;

import android.graphics.Color;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.BackgroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StrikethroughSpan;
import android.text.style.StyleSpan;
import android.text.style.UnderlineSpan;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.plutomemo.R;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

class NoteTools {

    private static final String INDENT = "\u2003";

    private static final String PREFIX =
            "^(○ |✓ |• |– |\\d+\\. )";

    private final AppCompatActivity activity;

    private final EditText title;
    private final EditText content;

    private final Note note;

    private final Deque<SpannableStringBuilder> history =
            new ArrayDeque<>();

    private boolean busy;

    private long lastSnapshot;

    NoteTools(
            AppCompatActivity activity,
            EditText title,
            EditText content,
            Note note
    ) {

        this.activity = activity;
        this.title = title;
        this.content = content;
        this.note = note;

        restore();

        add("☑", v -> setPrefix("○ "));
        add("•", v -> setPrefix("• "));
        add("–", v -> setPrefix("– "));
        add("1.", v -> setPrefix("1. "));

        add("B", v -> toggle("b"));
        add("I", v -> toggle("i"));
        add("U", v -> toggle("u"));
        add("S", v -> toggle("s"));

        add("🖍", v -> highlight());

        add("→", v -> indent(true));
        add("←", v -> indent(false));

        add("↶", v -> undo());

        add("🔍", v -> find());

        add("📤", v -> share());

        add("📌", v -> pin());

        add("Heading", v -> style("h"));
        add("Subheading", v -> style("sh"));
        add("Body", v -> style("body"));

        watch();

        tapToTick();

        View root = activity.findViewById(
                R.id.fullNoteRoot
        );

        int left = root.getPaddingLeft();
        int top = root.getPaddingTop();
        int right = root.getPaddingRight();
        int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (v, insets) -> {

                    Insets i = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                                    | WindowInsetsCompat.Type.ime()
                    );

                    v.setPadding(
                            left + i.left,
                            top + i.top,
                            right + i.right,
                            bottom + i.bottom
                    );

                    return insets;
                }
        );
    }

    // =================================================
    // TOOLBAR BUTTON
    // =================================================

    private void add(
            String label,
            View.OnClickListener action
    ) {

        TextView button = new TextView(activity);

        button.setText(label);
        button.setOnClickListener(action);

        ((LinearLayout) activity.findViewById(
                R.id.noteTools
        )).addView(button);
    }

    private void toast(String message) {

        Toast.makeText(
                activity,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }

    // =================================================
    // UNDO HISTORY
    // =================================================

    private void snapshot() {

        history.push(
                new SpannableStringBuilder(
                        content.getText()
                )
        );

        if (history.size() > 50) {
            history.removeLast();
        }
    }

    private void undo() {

        if (history.isEmpty()) return;

        busy = true;

        content.setText(history.pop());

        content.setSelection(
                content.length()
        );

        busy = false;
    }

    // =================================================
    // LINE HELPERS
    // =================================================

    private int lineStart(int position) {

        return content.getText()
                .toString()
                .lastIndexOf('\n', position - 1) + 1;
    }

    private int textStart(int position) {

        int i = lineStart(position);

        while (i < content.length()
                && content.getText().charAt(i)
                == INDENT.charAt(0)) {

            i++;
        }

        return i;
    }

    // =================================================
    // CHECKLIST / BULLETS
    // =================================================

    private void setPrefix(String prefix) {

        snapshot();

        busy = true;

        Editable text = content.getText();

        int start = textStart(
                Math.max(0, content.getSelectionStart())
        );

        String rest = text.toString().substring(start);

        String old = rest.matches(
                "(?s)" + PREFIX + ".*"
        )
                ? rest.substring(0, rest.indexOf(' ') + 1)
                : "";

        text.replace(
                start,
                start + old.length(),
                old.equals(prefix) ? "" : prefix
        );

        busy = false;
    }

    // =================================================
    // INDENT
    // =================================================

    private void indent(boolean in) {

        snapshot();

        busy = true;

        int start = lineStart(
                Math.max(0, content.getSelectionStart())
        );

        if (in) {

            content.getText().insert(
                    start,
                    INDENT
            );

        } else if (textStart(start) > start) {

            content.getText().delete(
                    start,
                    start + 1
            );
        }

        busy = false;
    }

    // =================================================
    // HEADING
    // =================================================

    private void style(String kind) {

        snapshot();

        Editable editable = content.getText();

        int from = lineStart(
                Math.max(0, content.getSelectionStart())
        );

        int to = editable.toString().indexOf(
                '\n',
                from
        );

        if (to < 0) {
            to = editable.length();
        }

        for (RelativeSizeSpan span :
                editable.getSpans(
                        from,
                        to,
                        RelativeSizeSpan.class
                )) {

            editable.removeSpan(span);
        }

        if (!kind.equals("body")) {

            editable.setSpan(
                    createSpan(kind),
                    from,
                    to,
                    Spanned.SPAN_EXCLUSIVE_INCLUSIVE
            );
        }
    }

    // =================================================
    // TEXT WATCHER
    // =================================================

    private void watch() {

        content.addTextChangedListener(
                new TextWatcher() {

                    private int enterAt = -1;

                    @Override
                    public void beforeTextChanged(
                            CharSequence s,
                            int start,
                            int count,
                            int after
                    ) {

                        if (!busy
                                && System.currentTimeMillis()
                                - lastSnapshot > 800) {

                            snapshot();

                            lastSnapshot =
                                    System.currentTimeMillis();
                        }
                    }

                    @Override
                    public void onTextChanged(
                            CharSequence s,
                            int start,
                            int before,
                            int count
                    ) {

                        enterAt =
                                count == before + 1
                                        && start + count > 0
                                        && s.charAt(start + count - 1)
                                        == '\n'
                                        ? start + count - 1
                                        : -1;
                    }

                    @Override
                    public void afterTextChanged(
                            Editable editable
                    ) {

                        // Keep heading styles within their line.
                        for (RelativeSizeSpan span :
                                editable.getSpans(
                                        0,
                                        editable.length(),
                                        RelativeSizeSpan.class
                                )) {

                            int from =
                                    editable.getSpanStart(span);

                            int newline = editable.toString()
                                    .indexOf('\n', from);

                            if (newline >= 0
                                    && newline < editable.getSpanEnd(span)) {

                                editable.setSpan(
                                        span,
                                        from,
                                        newline,
                                        Spanned.SPAN_EXCLUSIVE_INCLUSIVE
                                );
                            }
                        }

                        if (busy || enterAt < 0) return;

                        int at = enterAt;

                        enterAt = -1;

                        String line = editable.toString()
                                .substring(textStart(at), at);

                        Matcher matcher =
                                Pattern.compile(PREFIX)
                                        .matcher(line);

                        if (!matcher.find()) return;

                        String next = matcher.group();

                        if (next.startsWith("✓")) {
                            next = "○ ";
                        }

                        if (Character.isDigit(next.charAt(0))) {

                            int number = Integer.parseInt(
                                    next.substring(
                                            0,
                                            next.indexOf('.')
                                    )
                            );

                            next = (number + 1) + ". ";
                        }

                        String indent = editable.toString()
                                .substring(
                                        lineStart(at),
                                        textStart(at)
                                );

                        busy = true;

                        editable.insert(
                                at + 1,
                                indent + next
                        );

                        busy = false;
                    }
                }
        );
    }

    // =================================================
    // TAP TO TICK
    // =================================================

    private void tapToTick() {

        content.setOnTouchListener((view, event) -> {

            if (event.getAction() != MotionEvent.ACTION_UP) {
                return false;
            }

            // Tap a PDF attachment to open it.
            if (NoteExtras.openTappedPdf(activity, content, event)) {
                return true;
            }

            int offset = content.getOffsetForPosition(
                    event.getX(),
                    event.getY()
            );

            int start = textStart(offset);

            if (offset > start + 1
                    || start >= content.length()) {

                return false;
            }

            char character =
                    content.getText().charAt(start);

            if (character != '○'
                    && character != '✓') {

                return false;
            }

            snapshot();

            busy = true;

            content.getText().replace(
                    start,
                    start + 1,
                    character == '○' ? "✓" : "○"
            );

            busy = false;

            return true;
        });
    }

    // =================================================
    // FORMAT SPANS
    // =================================================

    private static Object createSpan(String type) {

        switch (type) {

            case "b":
                return new StyleSpan(Typeface.BOLD);

            case "i":
                return new StyleSpan(Typeface.ITALIC);

            case "u":
                return new UnderlineSpan();

            case "s":
                return new StrikethroughSpan();

            case "h":
                return new RelativeSizeSpan(1.5f);

            case "sh":
                return new RelativeSizeSpan(1.25f);

            default:
                return new BackgroundColorSpan(
                        Color.parseColor(type)
                );
        }
    }

    private static String type(
            Editable text,
            Object span
    ) {

        if ((text.getSpanFlags(span)
                & Spanned.SPAN_COMPOSING) != 0) {

            return null;
        }

        if (span instanceof StyleSpan) {

            return ((StyleSpan) span).getStyle()
                    == Typeface.BOLD
                    ? "b"
                    : "i";
        }

        if (span.getClass() == UnderlineSpan.class) {
            return "u";
        }

        if (span instanceof StrikethroughSpan) {
            return "s";
        }

        if (span instanceof BackgroundColorSpan) {

            return String.format(
                    "#%08X",
                    ((BackgroundColorSpan) span)
                            .getBackgroundColor()
            );
        }

        if (span instanceof RelativeSizeSpan) {

            return ((RelativeSizeSpan) span)
                    .getSizeChange() > 1.3f
                    ? "h"
                    : "sh";
        }

        return null;
    }

    private void toggle(String wanted) {

        int a = content.getSelectionStart();
        int b = content.getSelectionEnd();

        if (a == b) {

            toast("Select text first");

            return;
        }

        int from = Math.min(a, b);
        int to = Math.max(a, b);

        snapshot();

        Editable text = content.getText();

        boolean removed = false;

        for (Object span :
                text.getSpans(
                        from,
                        to,
                        Object.class
                )) {

            String current = type(text, span);

            boolean sameKind =
                    current != null
                            && (
                            wanted.startsWith("#")
                                    ? current.startsWith("#")
                                    : current.equals(wanted)
                    );

            if (sameKind
                    && text.getSpanStart(span) < to
                    && text.getSpanEnd(span) > from) {

                text.removeSpan(span);

                removed = true;
            }
        }

        if (!removed || wanted.startsWith("#")) {

            text.setSpan(
                    createSpan(wanted),
                    from,
                    to,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            );
        }
    }

    // =================================================
    // HIGHLIGHT
    // =================================================

    private void highlight() {

        String[] names = {
                "None",
                "Purple",
                "Pink",
                "Orange",
                "Mint",
                "Blue"
        };

        String[] colors = {
                "#00000000",
                "#66C44BE0",
                "#66EF5060",
                "#66F5A04A",
                "#665ED6C6",
                "#66408CF0"
        };

        new AlertDialog.Builder(activity)
                .setTitle("Highlight")
                .setItems(names, (dialog, index) ->
                        toggle(colors[index])
                )
                .show();
    }

    // =================================================
    // SAVE FORMATTING
    // =================================================

    List<String> formats() {

        Editable text = content.getText();

        List<String> result = new ArrayList<>();

        for (Object span :
                text.getSpans(
                        0,
                        text.length(),
                        Object.class
                )) {

            String type = type(text, span);

            if (type != null) {

                result.add(
                        type + ","
                                + text.getSpanStart(span)
                                + ","
                                + text.getSpanEnd(span)
                );
            }
        }

        return result;
    }

    private void restore() {

        if (note.getFormats() == null) return;

        for (String format : note.getFormats()) {

            try {

                String[] parts = format.split(",");

                if (parts.length != 3) continue;

                int from = Integer.parseInt(parts[1]);

                int to = Math.min(
                        Integer.parseInt(parts[2]),
                        content.length()
                );

                if (from >= 0 && from < to) {

                    content.getText().setSpan(
                            createSpan(parts[0]),
                            from,
                            to,
                            parts[0].endsWith("h")
                                    ? Spanned.SPAN_EXCLUSIVE_INCLUSIVE
                                    : Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    );
                }

            } catch (Exception ignored) {
            }
        }
    }

    // =================================================
    // FIND
    // =================================================

    private void find() {

        EditText input = new EditText(activity);

        input.setSingleLine(true);

        AlertDialog dialog =
                new AlertDialog.Builder(activity)
                        .setTitle("Find in note")
                        .setView(input)
                        .setNegativeButton("Close", null)
                        .setPositiveButton("Next", null)
                        .show();

        dialog.getButton(
                AlertDialog.BUTTON_POSITIVE
        ).setOnClickListener(view -> {

            String all = content.getText()
                    .toString()
                    .toLowerCase();

            String query = input.getText()
                    .toString()
                    .toLowerCase();

            if (query.isEmpty()) return;

            int index = all.indexOf(
                    query,
                    content.getSelectionEnd()
            );

            if (index < 0) {
                index = all.indexOf(query);
            }

            if (index < 0) {

                toast("Not found");

                return;
            }

            content.requestFocus();

            content.setSelection(
                    index,
                    index + query.length()
            );
        });
    }

    // =================================================
    // SHARE AS PDF
    // =================================================

    private void share() {

        NotePdfExporter.share(
                activity,
                title.getText().toString(),
                content.getText(),
                note
        );
    }

    // =================================================
    // PIN
    // =================================================

    private void pin() {

        note.setPinned(!note.isPinned());

        activity.findViewById(
                R.id.tvFullNotePin
        ).setVisibility(
                note.isPinned()
                        ? View.VISIBLE
                        : View.GONE
        );
    }
}