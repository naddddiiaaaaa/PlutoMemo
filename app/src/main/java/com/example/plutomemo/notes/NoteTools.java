
package com.example.plutomemo.notes;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.text.*;
import android.text.style.*;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.plutomemo.R;

import java.io.*;
import java.util.*;

class NoteTools {

    private static final String INDENT = "\u2003";
    private static final String PREFIX = "^(○ |✓ |• |– |\\d+\\. )";

    private final AppCompatActivity activity;
    private final EditText title, content;
    private final Note note;

    private final Deque<SpannableStringBuilder> history = new ArrayDeque<>();

    private boolean busy;
    private long lastSnapshot;

    NoteTools(AppCompatActivity activity, EditText title,
              EditText content, Note note) {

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

        View root = activity.findViewById(R.id.fullNoteRoot);

        int l = root.getPaddingLeft();
        int t = root.getPaddingTop();
        int r = root.getPaddingRight();
        int b = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {

            Insets i = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.ime()
            );

            v.setPadding(
                    l + i.left,
                    t + i.top,
                    r + i.right,
                    b + i.bottom
            );

            return insets;
        });
    }

    private void add(String label, View.OnClickListener action) {

        TextView button = new TextView(activity);

        button.setText(label);
        button.setOnClickListener(action);

        ((LinearLayout) activity.findViewById(R.id.noteTools))
                .addView(button);
    }

    private void toast(String message) {

        Toast.makeText(activity, message, Toast.LENGTH_SHORT).show();
    }

    private void snapshot() {

        history.push(new SpannableStringBuilder(content.getText()));

        if (history.size() > 50) {
            history.removeLast();
        }
    }

    private void undo() {

        if (history.isEmpty()) return;

        busy = true;

        content.setText(history.pop());
        content.setSelection(content.length());

        busy = false;
    }

    private int lineStart(int position) {

        return content.getText().toString()
                .lastIndexOf('\n', position - 1) + 1;
    }

    private int textStart(int position) {

        int i = lineStart(position);

        while (i < content.length()
                && content.getText().charAt(i) == INDENT.charAt(0)) {

            i++;
        }

        return i;
    }

    private void setPrefix(String prefix) {

        snapshot();

        busy = true;

        Editable text = content.getText();

        int start = textStart(
                Math.max(0, content.getSelectionStart())
        );

        String rest = text.toString().substring(start);

        String old = rest.matches("(?s)" + PREFIX + ".*")
                ? rest.substring(0, rest.indexOf(' ') + 1)
                : "";

        text.replace(
                start,
                start + old.length(),
                old.equals(prefix) ? "" : prefix
        );

        busy = false;
    }

    private void indent(boolean in) {

        snapshot();

        busy = true;

        int start = lineStart(
                Math.max(0, content.getSelectionStart())
        );

        if (in) {

            content.getText().insert(start, INDENT);

        } else if (textStart(start) > start) {

            content.getText().delete(start, start + 1);
        }

        busy = false;
    }

    private void style(String kind) {

        snapshot();

        Editable e = content.getText();

        int from = lineStart(
                Math.max(0, content.getSelectionStart())
        );

        int to = e.toString().indexOf('\n', from);

        if (to < 0) to = e.length();

        for (RelativeSizeSpan s :
                e.getSpans(from, to, RelativeSizeSpan.class)) {

            e.removeSpan(s);
        }

        if (!kind.equals("body")) {

            e.setSpan(
                    span(kind),
                    from,
                    to,
                    Spanned.SPAN_EXCLUSIVE_INCLUSIVE
            );
        }
    }

    private void watch() {

        content.addTextChangedListener(new TextWatcher() {

            private int enterAt = -1;

            @Override
            public void beforeTextChanged(
                    CharSequence s, int start, int count, int after) {

                if (!busy
                        && System.currentTimeMillis() - lastSnapshot > 800) {

                    snapshot();
                    lastSnapshot = System.currentTimeMillis();
                }
            }

            @Override
            public void onTextChanged(
                    CharSequence s, int start, int before, int count) {

                enterAt = count == before + 1
                        && s.charAt(start + count - 1) == '\n'
                        ? start + count - 1
                        : -1;
            }

            @Override
            public void afterTextChanged(Editable e) {

                for (RelativeSizeSpan s :
                        e.getSpans(0, e.length(), RelativeSizeSpan.class)) {

                    int from = e.getSpanStart(s);

                    int nl = e.toString().indexOf('\n', from);

                    if (nl >= 0 && nl < e.getSpanEnd(s)) {

                        e.setSpan(
                                s,
                                from,
                                nl,
                                Spanned.SPAN_EXCLUSIVE_INCLUSIVE
                        );
                    }
                }

                if (busy || enterAt < 0) return;

                int at = enterAt;
                enterAt = -1;

                String line = e.toString()
                        .substring(textStart(at), at);

                java.util.regex.Matcher m =
                        java.util.regex.Pattern.compile(PREFIX)
                                .matcher(line);

                if (!m.find()) return;

                String next = m.group();

                if (next.startsWith("✓")) {
                    next = "○ ";
                }

                if (Character.isDigit(next.charAt(0))) {

                    next = (
                            Integer.parseInt(
                                    next.substring(0, next.indexOf('.'))
                            ) + 1
                    ) + ". ";
                }

                String indent = e.toString()
                        .substring(lineStart(at), textStart(at));

                busy = true;

                e.insert(at + 1, indent + next);

                busy = false;
            }
        });
    }

    private void tapToTick() {

        content.setOnTouchListener((v, event) -> {

            if (event.getAction() != MotionEvent.ACTION_UP) {
                return false;
            }

            int offset = content.getOffsetForPosition(
                    event.getX(), event.getY()
            );

            int start = textStart(offset);

            if (offset > start + 1 || start >= content.length()) {
                return false;
            }

            char c = content.getText().charAt(start);

            if (c != '○' && c != '✓') {
                return false;
            }

            snapshot();

            busy = true;

            content.getText().replace(
                    start,
                    start + 1,
                    c == '○' ? "✓" : "○"
            );

            busy = false;

            return true;
        });
    }

    private static Object span(String type) {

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

    private static String type(Editable text, Object s) {

        if ((text.getSpanFlags(s) & Spanned.SPAN_COMPOSING) != 0) {
            return null;
        }

        if (s instanceof StyleSpan) {

            return ((StyleSpan) s).getStyle() == Typeface.BOLD
                    ? "b" : "i";
        }

        if (s.getClass() == UnderlineSpan.class) {
            return "u";
        }

        if (s instanceof StrikethroughSpan) {
            return "s";
        }

        if (s instanceof BackgroundColorSpan) {

            return String.format(
                    "#%08X",
                    ((BackgroundColorSpan) s).getBackgroundColor()
            );
        }

        if (s instanceof RelativeSizeSpan) {

            return ((RelativeSizeSpan) s).getSizeChange() > 1.3f
                    ? "h" : "sh";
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

        for (Object s : text.getSpans(from, to, Object.class)) {

            String t = type(text, s);

            boolean sameKind = t != null
                    && (wanted.startsWith("#")
                    ? t.startsWith("#")
                    : t.equals(wanted));

            if (sameKind
                    && text.getSpanStart(s) < to
                    && text.getSpanEnd(s) > from) {

                text.removeSpan(s);
                removed = true;
            }
        }

        if (!removed || wanted.startsWith("#")) {

            text.setSpan(
                    span(wanted),
                    from,
                    to,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            );
        }
    }

    private void highlight() {

        String[] names = {
                "None", "Purple", "Pink", "Orange", "Mint", "Blue"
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
                .setItems(names, (d, i) -> toggle(colors[i]))
                .show();
    }

    List<String> formats() {

        Editable text = content.getText();

        List<String> out = new ArrayList<>();

        for (Object s : text.getSpans(0, text.length(), Object.class)) {

            String t = type(text, s);

            if (t != null) {

                out.add(
                        t + ","
                                + text.getSpanStart(s) + ","
                                + text.getSpanEnd(s)
                );
            }
        }

        return out;
    }

    private void restore() {

        if (note.getFormats() == null) return;

        for (String f : note.getFormats()) {

            String[] p = f.split(",");

            int from = Integer.parseInt(p[1]);

            int to = Math.min(
                    Integer.parseInt(p[2]),
                    content.length()
            );

            if (from < to) {

                content.getText().setSpan(
                        span(p[0]),
                        from,
                        to,
                        p[0].endsWith("h")
                                ? Spanned.SPAN_EXCLUSIVE_INCLUSIVE
                                : Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                );
            }
        }
    }

    private void find() {

        EditText input = new EditText(activity);
        input.setSingleLine(true);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Find in note")
                .setView(input)
                .setNegativeButton("Close", null)
                .setPositiveButton("Next", null)
                .show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {

                    String all = content.getText()
                            .toString().toLowerCase();

                    String q = input.getText()
                            .toString().toLowerCase();

                    if (q.isEmpty()) return;

                    int i = all.indexOf(
                            q,
                            content.getSelectionEnd()
                    );

                    if (i < 0) i = all.indexOf(q);

                    if (i < 0) {
                        toast("Not found");
                        return;
                    }

                    content.requestFocus();
                    content.setSelection(i, i + q.length());
                });
    }

    // ==========================================
    // SHARE NOTE AS PDF
    // ==========================================

    private void share() {

        try {

            File pdfFile = createPdf();

            Uri uri = FileProvider.getUriForFile(
                    activity,
                    activity.getPackageName() + ".files",
                    pdfFile
            );

            Intent send = new Intent(Intent.ACTION_SEND);

            send.setType("application/pdf");

            send.putExtra(Intent.EXTRA_STREAM, uri);

            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

            activity.startActivity(
                    Intent.createChooser(send, "Share note as PDF")
            );

        } catch (Exception e) {

            e.printStackTrace();

            toast("Unable to create PDF: " + e.getMessage());
        }
    }

    private File createPdf() throws Exception {

        PdfDocument document = new PdfDocument();

        final int pageWidth = 595;
        final int pageHeight = 842;
        final int margin = 42;

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        paint.setColor(Color.BLACK);
        paint.setTextSize(12);

        int pageNumber = 1;

        PdfDocument.PageInfo info =
                new PdfDocument.PageInfo.Builder(
                        pageWidth,
                        pageHeight,
                        pageNumber
                ).create();

        PdfDocument.Page page = document.startPage(info);

        Canvas canvas = page.getCanvas();

        int y = margin;

        Paint heading = new Paint(Paint.ANTI_ALIAS_FLAG);
        heading.setColor(Color.BLACK);
        heading.setTextSize(24);
        heading.setTypeface(Typeface.create(
                Typeface.DEFAULT,
                Typeface.BOLD
        ));

        y = drawWrapped(
                canvas,
                title.getText().toString(),
                heading,
                margin,
                y,
                pageWidth - margin * 2,
                34
        );

        y += 18;

        Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bodyPaint.setColor(Color.BLACK);
        bodyPaint.setTextSize(12);

        y = drawWrapped(
                canvas,
                content.getText().toString(),
                bodyPaint,
                margin,
                y,
                pageWidth - margin * 2,
                19
        );

        page = finishPage(document, page, pageNumber);

        pageNumber++;

        // Get attachments saved by NoteExtras.
        android.content.SharedPreferences prefs =
                activity.getSharedPreferences(
                        "attachments",
                        android.content.Context.MODE_PRIVATE
                );

        Set<String> attachments = prefs.getStringSet(
                String.valueOf(note.getId()),
                new HashSet<>()
        );

        List<String> sorted = new ArrayList<>(attachments);
        Collections.sort(sorted);

        for (String item : sorted) {

            String[] parts = item.split("\n", 2);

            if (parts.length < 2) continue;

            String fileName = parts[0];
            Uri uri = Uri.parse(parts[1]);

            String mime = activity.getContentResolver()
                    .getType(uri);

            boolean imageFile =
                    (mime != null && mime.startsWith("image/"))
                            || "file".equals(uri.getScheme());

            if (imageFile) {

                Bitmap bitmap = loadAttachment(uri);

                if (bitmap != null) {

                    if (page == null) {

                        info = new PdfDocument.PageInfo.Builder(
                                pageWidth,
                                pageHeight,
                                pageNumber
                        ).create();

                        page = document.startPage(info);
                        canvas = page.getCanvas();
                        y = margin;
                    }

                    Paint labelPaint = new Paint(
                            Paint.ANTI_ALIAS_FLAG
                    );

                    labelPaint.setColor(Color.BLACK);
                    labelPaint.setTextSize(12);
                    labelPaint.setTypeface(Typeface.DEFAULT_BOLD);

                    y = drawWrapped(
                            canvas,
                            fileName,
                            labelPaint,
                            margin,
                            y,
                            pageWidth - margin * 2,
                            20
                    );

                    y += 8;

                    int maxWidth = pageWidth - margin * 2;
                    int maxHeight = 350;

                    float scale = Math.min(
                            (float) maxWidth / bitmap.getWidth(),
                            (float) maxHeight / bitmap.getHeight()
                    );

                    int width = Math.max(
                            1,
                            (int) (bitmap.getWidth() * scale)
                    );

                    int height = Math.max(
                            1,
                            (int) (bitmap.getHeight() * scale)
                    );

                    if (y + height > pageHeight - margin) {

                        page = finishPage(
                                document,
                                page,
                                pageNumber
                        );

                        pageNumber++;

                        info = new PdfDocument.PageInfo.Builder(
                                pageWidth,
                                pageHeight,
                                pageNumber
                        ).create();

                        page = document.startPage(info);
                        canvas = page.getCanvas();
                        y = margin;
                    }

                    android.graphics.Rect destination =
                            new android.graphics.Rect(
                                    margin,
                                    y,
                                    margin + width,
                                    y + height
                            );

                    canvas.drawBitmap(
                            bitmap,
                            null,
                            destination,
                            new Paint(Paint.ANTI_ALIAS_FLAG)
                    );

                    y += height + 25;

                    bitmap.recycle();
                }

            } else {

                Paint filePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

                filePaint.setColor(Color.DKGRAY);
                filePaint.setTextSize(12);

                y = drawWrapped(
                        canvas,
                        "Attachment: " + fileName,
                        filePaint,
                        margin,
                        y,
                        pageWidth - margin * 2,
                        20
                );
            }
        }

        if (page != null) {

            document.finishPage(page);
        }

        File output = new File(
                activity.getCacheDir(),
                "PlutoMemo_Note_" + System.currentTimeMillis() + ".pdf"
        );

        try (FileOutputStream out = new FileOutputStream(output)) {

            document.writeTo(out);
        }

        document.close();

        return output;
    }

    private PdfDocument.Page finishPage(
            PdfDocument document,
            PdfDocument.Page page,
            int pageNumber
    ) {

        if (page != null) {
            document.finishPage(page);
        }

        return null;
    }

    private int drawWrapped(
            Canvas canvas,
            String text,
            Paint paint,
            int x,
            int y,
            int maxWidth,
            int lineHeight
    ) {

        if (text == null || text.trim().isEmpty()) {
            return y + lineHeight;
        }

        String[] paragraphs = text.split("\n", -1);

        for (String paragraph : paragraphs) {

            if (paragraph.isEmpty()) {
                y += lineHeight;
                continue;
            }

            String[] words = paragraph.split(" ");
            StringBuilder line = new StringBuilder();

            for (String word : words) {

                String test = line.length() == 0
                        ? word
                        : line + " " + word;

                if (paint.measureText(test) > maxWidth
                        && line.length() > 0) {

                    if (y > 790) {
                        y = 790;
                    }

                    canvas.drawText(
                            line.toString(),
                            x,
                            y,
                            paint
                    );

                    y += lineHeight;

                    line = new StringBuilder(word);

                } else {

                    line = new StringBuilder(test);
                }
            }

            if (line.length() > 0) {

                canvas.drawText(
                        line.toString(),
                        x,
                        y,
                        paint
                );

                y += lineHeight;
            }
        }

        return y;
    }

    private Bitmap loadAttachment(Uri uri) {

        try {

            if ("file".equals(uri.getScheme())) {

                return BitmapFactory.decodeFile(uri.getPath());
            }

            try (InputStream in =
                         activity.getContentResolver()
                                 .openInputStream(uri)) {

                return BitmapFactory.decodeStream(in);
            }

        } catch (Exception e) {

            e.printStackTrace();
            return null;
        }
    }

    private void pin() {

        note.setPinned(!note.isPinned());

        activity.findViewById(R.id.tvFullNotePin)
                .setVisibility(
                        note.isPinned()
                                ? View.VISIBLE
                                : View.GONE
                );
    }
}
