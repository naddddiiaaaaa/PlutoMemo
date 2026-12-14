package com.example.plutomemo.notes;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.net.Uri;
import android.text.Editable;
import android.text.Layout;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.TextWatcher;
import android.text.style.ReplacementSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;

import com.example.plutomemo.R;
import com.google.android.material.snackbar.Snackbar;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

class NoteExtras {

    private static final String PLACEHOLDER = "\uFFFC";

    private final AppCompatActivity a;
    private final Note note;
    private final EditText body;

    private final SharedPreferences prefs;
    private final String key;

    private final LinearLayout top;

    private final Set<String> migratedLegacy = new HashSet<>();

    private ActivityResultLauncher<String[]> picker;
    private ActivityResultLauncher<Uri> camera;
    private ActivityResultLauncher<String> mic;

    private Uri cameraUri;

    NoteExtras(AppCompatActivity activity, Note note) {

        a = activity;
        this.note = note;

        body = a.findViewById(R.id.tvFullNoteContent);

        key = String.valueOf(note.getId());

        prefs = a.getSharedPreferences(
                "attachments",
                Context.MODE_PRIVATE
        );

        if (note.getAttachments() == null) {
            note.setAttachments(new ArrayList<>());
        }

        LinearLayout parent =
                (LinearLayout) body.getParent();

        top = new LinearLayout(a);
        top.setOrientation(LinearLayout.VERTICAL);

        // Audio recordings stay above the note body.
        parent.addView(top, 0);

        // Lets a tap on an attachment reach this object.
        body.setTag(this);

        registerLaunchers();

        restoreAttachments();

        migrateLegacyAttachments();

        showAudio();

        add("📎", v -> picker.launch(
                new String[]{"image/*", "application/pdf"}
        ));

        add("✏️", v -> draw(null));

        add("🗂", v -> list());

        add("📷", v -> takePhoto());

        add("🎙", v -> mic.launch(
                android.Manifest.permission.RECORD_AUDIO
        ));
    }

    // =================================================
    // ACTIVITY RESULT LAUNCHERS
    // =================================================

    private void registerLaunchers() {

        picker = a.getActivityResultRegistry().register(
                "note_attach_" + key,
                new ActivityResultContracts.OpenDocument(),
                uri -> {

                    if (uri == null) return;

                    try {
                        a.getContentResolver()
                                .takePersistableUriPermission(
                                        uri,
                                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                                );
                    } catch (Exception ignored) {
                    }

                    String mime = a.getContentResolver()
                            .getType(uri);

                    String type = "application/pdf".equals(mime)
                            ? "pdf"
                            : "image";

                    insertAttachment(
                            name(uri),
                            uri,
                            type
                    );
                }
        );

        camera = a.getActivityResultRegistry().register(
                "note_camera_" + key,
                new ActivityResultContracts.TakePicture(),
                success -> {

                    if (success && cameraUri != null) {

                        insertAttachment(
                                "Photo",
                                cameraUri,
                                "image"
                        );
                    }
                }
        );

        mic = a.getActivityResultRegistry().register(
                "note_mic_" + key,
                new ActivityResultContracts.RequestPermission(),
                granted -> {

                    if (granted) {
                        record();
                    } else {
                        toast("Microphone permission needed");
                    }
                }
        );
    }

    // =================================================
    // TOOLBAR
    // =================================================

    private void add(
            String label,
            View.OnClickListener action
    ) {

        TextView button = new TextView(a);

        button.setText(label);
        button.setTextSize(19);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(12), 0, dp(12), 0);

        button.setTextColor(
                resolveColor(R.attr.plutoText)
        );

        button.setOnClickListener(action);

        ((LinearLayout) a.findViewById(R.id.noteTools))
                .addView(button);
    }

    private int resolveColor(int attr) {

        android.util.TypedValue value =
                new android.util.TypedValue();

        a.getTheme().resolveAttribute(attr, value, true);

        if (value.resourceId != 0) {
            return androidx.core.content.ContextCompat.getColor(
                    a,
                    value.resourceId
            );
        }

        return value.data;
    }

    private int dp(int value) {

        return (int) (
                value * a.getResources()
                        .getDisplayMetrics().density
        );
    }

    private void toast(String message) {

        Toast.makeText(
                a,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }

    // =================================================
    // FILE NAME
    // =================================================

    private String name(Uri uri) {

        try (android.database.Cursor cursor =
                     a.getContentResolver().query(
                             uri,
                             null,
                             null,
                             null,
                             null
                     )) {

            if (cursor != null && cursor.moveToFirst()) {

                int index = cursor.getColumnIndex(
                        android.provider.OpenableColumns.DISPLAY_NAME
                );

                if (index >= 0) {
                    return cursor.getString(index);
                }
            }

        } catch (Exception ignored) {
        }

        return "Attachment";
    }

    // =================================================
    // INSERT ATTACHMENT AT CURSOR
    // =================================================

    private void insertAttachment(
            String name,
            Uri uri,
            String type
    ) {

        Editable editable = body.getText();

        int start = body.getSelectionStart();
        int end = body.getSelectionEnd();

        if (start < 0) start = editable.length();
        if (end < 0) end = start;

        start = Math.max(
                0,
                Math.min(start, editable.length())
        );

        end = Math.max(
                start,
                Math.min(end, editable.length())
        );

        // Replace selected text if user selected any.
        if (end > start) {
            editable.delete(start, end);
        }

        NoteAttachment attachment =
                new NoteAttachment(
                        name,
                        uri.toString(),
                        type,
                        start
                );

        editable.insert(start, PLACEHOLDER);

        AttachmentSpan span =
                new AttachmentSpan(a, attachment);

        editable.setSpan(
                span,
                start,
                start + 1,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        );

        body.requestFocus();
        body.setSelection(start + 1);

        syncToNote();

        body.invalidate();
    }

    // =================================================
    // RESTORE ATTACHMENTS FROM FIRESTORE
    // =================================================

    private void restoreAttachments() {

        Editable editable = body.getText();

        List<NoteAttachment> attachments =
                new ArrayList<>(note.getAttachments());

        // Process from right to left so positions do not shift.
        attachments.sort(
                (first, second) ->
                        Integer.compare(
                                second.getPosition(),
                                first.getPosition()
                        )
        );

        for (NoteAttachment attachment : attachments) {

            if (attachment.getUri() == null) continue;

            int position = Math.max(
                    0,
                    Math.min(
                            attachment.getPosition(),
                            editable.length()
                    )
            );

            // Older notes may not have a placeholder yet.
            if (position >= editable.length()
                    || editable.charAt(position) != '\uFFFC') {

                editable.insert(position, PLACEHOLDER);
            }

            AttachmentSpan span =
                    new AttachmentSpan(a, attachment);

            editable.setSpan(
                    span,
                    position,
                    position + 1,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            );
        }

        body.invalidate();
    }

    // =================================================
    // SYNCHRONISE POSITIONS WITH NOTE
    // =================================================

    void syncToNote() {

        Editable editable = body.getText();

        List<NoteAttachment> updated =
                new ArrayList<>();

        AttachmentSpan[] spans =
                editable.getSpans(
                        0,
                        editable.length(),
                        AttachmentSpan.class
                );

        for (AttachmentSpan span : spans) {

            int start = editable.getSpanStart(span);
            int end = editable.getSpanEnd(span);

            if (start < 0
                    || end <= start
                    || end > editable.length()) {
                continue;
            }

            if (editable.charAt(start) != '\uFFFC') {
                continue;
            }

            NoteAttachment attachment = span.attachment;

            attachment.setPosition(start);

            updated.add(attachment);
        }

        updated.sort(
                Comparator.comparingInt(
                        NoteAttachment::getPosition
                )
        );

        note.setAttachments(updated);
    }

    // =================================================
    // ATTACHMENT SNAPSHOT
    // =================================================

    String snapshot() {

        syncToNote();

        StringBuilder result = new StringBuilder();

        for (NoteAttachment attachment : note.getAttachments()) {

            result.append(attachment.getName())
                    .append('|')
                    .append(attachment.getUri())
                    .append('|')
                    .append(attachment.getType())
                    .append('|')
                    .append(attachment.getPosition())
                    .append(';');
        }

        return result.toString();
    }

    // =================================================
    // LEGACY ATTACHMENT MIGRATION
    // =================================================

    private Set<String> oldItems() {

        return new HashSet<>(
                prefs.getStringSet(
                        key,
                        new HashSet<>()
                )
        );
    }

    private void migrateLegacyAttachments() {

        Set<String> old = oldItems();

        for (String item : old) {

            String[] parts = item.split("\n", 2);

            if (parts.length < 2) continue;

            String oldUri = parts[1];

            // Audio remains in the old storage.
            if (oldUri.endsWith(".m4a")) continue;

            migratedLegacy.add(item);

            boolean exists = false;

            for (NoteAttachment saved : note.getAttachments()) {

                if (oldUri.equals(saved.getUri())) {
                    exists = true;
                    break;
                }
            }

            if (exists) continue;

            Uri uri = Uri.parse(oldUri);

            String mime = a.getContentResolver().getType(uri);

            String type = "application/pdf".equals(mime)
                    ? "pdf"
                    : "image";

            // Legacy attachments are placed at the end.
            body.setSelection(body.length());

            insertAttachment(
                    parts[0],
                    uri,
                    type
            );
        }
    }

    void commitLegacyMigration() {

        Set<String> remaining = oldItems();

        remaining.removeAll(migratedLegacy);

        prefs.edit()
                .putStringSet(key, remaining)
                .apply();
    }

    // =================================================
    // INLINE ATTACHMENT SPAN
    // =================================================

    static class AttachmentSpan extends ReplacementSpan {

        final NoteAttachment attachment;

        private final Bitmap bitmap;

        private final int maxWidth;
        private final int maxHeight;

        AttachmentSpan(
                Context context,
                NoteAttachment attachment
        ) {

            this.attachment = attachment;

            float density = context.getResources()
                    .getDisplayMetrics().density;

            maxWidth = (int) (
                    context.getResources()
                            .getDisplayMetrics().widthPixels
                            - 100 * density
            );

            maxHeight = (int) (220 * density);

            bitmap = "image".equals(attachment.getType())
                    ? decode(context, attachment.getUri())
                    : null;
        }

        private static Bitmap decode(
                Context context,
                String value
        ) {

            try {

                Uri uri = Uri.parse(value);

                if (android.os.Build.VERSION.SDK_INT >= 28) {

                    return ImageDecoder.decodeBitmap(
                            ImageDecoder.createSource(
                                    context.getContentResolver(),
                                    uri
                            ),
                            (decoder, info, source) -> {

                                int width = info.getSize().getWidth();
                                int height = info.getSize().getHeight();

                                float scale = Math.min(
                                        1f,
                                        1200f / Math.max(width, height)
                                );

                                // PDF canvas cannot draw hardware bitmaps.
                                decoder.setAllocator(
                                        ImageDecoder.ALLOCATOR_SOFTWARE
                                );

                                decoder.setTargetSize(
                                        Math.max(1, (int) (width * scale)),
                                        Math.max(1, (int) (height * scale))
                                );
                            }
                    );
                }

                BitmapFactory.Options options =
                        new BitmapFactory.Options();

                options.inSampleSize = 2;

                try (InputStream input =
                             context.getContentResolver()
                                     .openInputStream(uri)) {

                    return BitmapFactory.decodeStream(
                            input,
                            null,
                            options
                    );
                }

            } catch (Exception e) {

                return null;
            }
        }

        private int imageWidth() {

            if (bitmap == null) return 0;

            float scale = Math.min(
                    1f,
                    Math.min(
                            (float) maxWidth / bitmap.getWidth(),
                            (float) maxHeight / bitmap.getHeight()
                    )
            );

            return Math.max(
                    1,
                    (int) (bitmap.getWidth() * scale)
            );
        }

        private int imageHeight() {

            if (bitmap == null) return 0;

            float scale = Math.min(
                    1f,
                    Math.min(
                            (float) maxWidth / bitmap.getWidth(),
                            (float) maxHeight / bitmap.getHeight()
                    )
            );

            return Math.max(
                    1,
                    (int) (bitmap.getHeight() * scale)
            );
        }

        @Override
        public int getSize(
                Paint paint,
                CharSequence text,
                int start,
                int end,
                Paint.FontMetricsInt fm
        ) {

            int width;
            int height;

            if (bitmap != null) {

                width = imageWidth();
                height = imageHeight();

            } else {

                float size = paint.getTextSize();

                String label =
                        "📄  " + attachment.getName();

                width = (int) Math.min(
                        Math.min(maxWidth, size * 22),
                        paint.measureText(label) + size * 1.6f
                );

                height = (int) (size * 2.4f);
            }

            if (fm != null) {

                fm.ascent = -height;
                fm.descent = 0;
                fm.top = fm.ascent;
                fm.bottom = 0;
            }

            return width;
        }

        @Override
        public void draw(
                Canvas canvas,
                CharSequence text,
                int start,
                int end,
                float x,
                int top,
                int y,
                int bottom,
                Paint paint
        ) {

            if (bitmap != null) {

                int width = imageWidth();
                int height = imageHeight();

                RectF destination = new RectF(
                        x,
                        y - height,
                        x + width,
                        y
                );

                canvas.drawBitmap(
                        bitmap,
                        null,
                        destination,
                        new Paint(Paint.ANTI_ALIAS_FLAG)
                );

            } else {

                float size = paint.getTextSize();

                int width = getSize(
                        paint,
                        text,
                        start,
                        end,
                        null
                );

                RectF card = new RectF(
                        x,
                        y - size * 2.2f,
                        x + width,
                        y
                );

                Paint background =
                        new Paint(Paint.ANTI_ALIAS_FLAG);

                background.setColor(0xFFE5E1E8);

                canvas.drawRoundRect(
                        card,
                        size * 0.6f,
                        size * 0.6f,
                        background
                );

                TextPaint textPaint =
                        new TextPaint(paint);

                textPaint.setColor(0xFF352A45);

                // Long names end with "…" so they stay inside the card.
                String label = android.text.TextUtils.ellipsize(
                        "📄  " + attachment.getName(),
                        textPaint,
                        width - size * 1.4f,
                        android.text.TextUtils.TruncateAt.MIDDLE
                ).toString();

                Paint.FontMetrics metrics =
                        textPaint.getFontMetrics();

                canvas.drawText(
                        label,
                        x + size * 0.7f,
                        card.centerY()
                                - (metrics.ascent + metrics.descent) / 2f,
                        textPaint
                );
            }
        }

        Bitmap getBitmap() {
            return bitmap;
        }
    }

    // =================================================
    // ATTACHMENT LIST
    // =================================================

    private void list() {

        syncToNote();

        List<NoteAttachment> attachments =
                new ArrayList<>(note.getAttachments());

        List<String> audio = new ArrayList<>();

        for (String item : oldItems()) {

            if (item.contains(".m4a")) {
                audio.add(item);
            }
        }

        if (attachments.isEmpty() && audio.isEmpty()) {

            toast("No attachments");
            return;
        }

        List<String> names = new ArrayList<>();

        for (NoteAttachment attachment : attachments) {
            names.add(attachment.getName());
        }

        for (String item : audio) {
            names.add(item.split("\n")[0]);
        }

        new AlertDialog.Builder(a)
                .setTitle("My Attachments")
                .setItems(
                        names.toArray(new String[0]),
                        (dialog, index) -> {

                            if (index < attachments.size()) {

                                NoteAttachment attachment =
                                        attachments.get(index);

                                new AlertDialog.Builder(a)
                                        .setTitle(attachment.getName())
                                        .setItems(
                                                new String[]{
                                                        "Open",
                                                        "Delete"
                                                },
                                                (d, choice) -> {

                                                    if (choice == 0) {
                                                        open(Uri.parse(
                                                                attachment.getUri()
                                                        ));
                                                    } else {
                                                        remove(attachment);
                                                    }
                                                }
                                        )
                                        .show();

                            } else {

                                String item = audio.get(
                                        index - attachments.size()
                                );

                                play(Uri.parse(item.split("\n")[1]));
                            }
                        }
                )
                .show();
    }

    // =================================================
    // TAPPED ATTACHMENT: OPEN OR DELETE
    // =================================================

    private void options(NoteAttachment attachment) {

        new AlertDialog.Builder(a)
                .setTitle(attachment.getName())
                .setItems(
                        new String[]{"Open", "Delete"},
                        (dialog, choice) -> {

                            if (choice == 0) {
                                open(Uri.parse(attachment.getUri()));
                            } else {
                                remove(attachment);
                            }
                        }
                )
                .show();
    }

    // =================================================
    // DELETE ATTACHMENT + UNDO
    // =================================================

    private void remove(NoteAttachment attachment) {

        Editable editable = body.getText();

        AttachmentSpan found = null;

        for (AttachmentSpan span :
                editable.getSpans(
                        0,
                        editable.length(),
                        AttachmentSpan.class
                )) {

            if (span.attachment == attachment
                    || span.attachment.getUri()
                    .equals(attachment.getUri())) {

                found = span;
                break;
            }
        }

        if (found == null) return;

        final int start = editable.getSpanStart(found);
        final int end = editable.getSpanEnd(found);

        editable.removeSpan(found);
        editable.delete(start, end);

        syncToNote();

        Snackbar.make(
                a.findViewById(R.id.fullNoteRoot),
                "Deleted",
                Snackbar.LENGTH_LONG
        ).setAction("UNDO", v -> {

            Editable current = body.getText();

            int position = Math.min(
                    start,
                    current.length()
            );

            current.insert(position, PLACEHOLDER);

            current.setSpan(
                    new AttachmentSpan(a, attachment),
                    position,
                    position + 1,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            );

            syncToNote();

            body.invalidate();

        }).show();
    }

    // =================================================
    // CAMERA
    // =================================================

    private void takePhoto() {

        File file = new File(
                a.getFilesDir(),
                "photo_" + System.currentTimeMillis() + ".jpg"
        );

        cameraUri = FileProvider.getUriForFile(
                a,
                a.getPackageName() + ".files",
                file
        );

        camera.launch(cameraUri);
    }

    // =================================================
    // DRAWING
    // =================================================

    private void draw(NoteAttachment existing) {

        Bitmap old = null;

        if (existing != null) {

            try {

                Uri uri = Uri.parse(existing.getUri());

                old = BitmapFactory.decodeFile(uri.getPath());

            } catch (Exception ignored) {
            }
        }

        DrawScreen.show(a, old, bitmap -> {

            File file = new File(
                    a.getFilesDir(),
                    "draw_" + System.currentTimeMillis() + ".png"
            );

            try (FileOutputStream output =
                         new FileOutputStream(file)) {

                bitmap.compress(
                        Bitmap.CompressFormat.PNG,
                        100,
                        output
                );

            } catch (IOException e) {

                toast("Drawing save failed");
                return;
            }

            Uri uri = Uri.fromFile(file);

            if (existing == null) {

                insertAttachment(
                        "Drawing",
                        uri,
                        "image"
                );

            } else {

                Editable editable = body.getText();

                for (AttachmentSpan span :
                        editable.getSpans(
                                0,
                                editable.length(),
                                AttachmentSpan.class
                        )) {

                    if (span.attachment == existing) {

                        int position =
                                editable.getSpanStart(span);

                        editable.removeSpan(span);

                        NoteAttachment replacement =
                                new NoteAttachment(
                                        "Drawing",
                                        uri.toString(),
                                        "image",
                                        position
                                );

                        editable.setSpan(
                                new AttachmentSpan(a, replacement),
                                position,
                                position + 1,
                                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                        );

                        break;
                    }
                }

                syncToNote();
                body.invalidate();
            }
        });
    }

    // =================================================
    // AUDIO RECORDING
    // =================================================

    private void record() {

        File file = new File(
                a.getFilesDir(),
                "audio_" + System.currentTimeMillis() + ".m4a"
        );

        android.media.MediaRecorder recorder;

        if (android.os.Build.VERSION.SDK_INT >= 31) {
            recorder = new android.media.MediaRecorder(a);
        } else {
            recorder = new android.media.MediaRecorder();
        }

        try {

            recorder.setAudioSource(
                    android.media.MediaRecorder.AudioSource.MIC
            );

            recorder.setOutputFormat(
                    android.media.MediaRecorder.OutputFormat.MPEG_4
            );

            recorder.setAudioEncoder(
                    android.media.MediaRecorder.AudioEncoder.AAC
            );

            recorder.setOutputFile(file.getAbsolutePath());

            recorder.prepare();
            recorder.start();

        } catch (Exception e) {

            recorder.release();

            toast("Cannot record");

            return;
        }

        new AlertDialog.Builder(a)
                .setTitle("Recording...")
                .setCancelable(false)
                .setPositiveButton("Stop", (dialog, which) -> {

                    try {

                        recorder.stop();

                        saveAudio(
                                "Recording",
                                Uri.fromFile(file).toString()
                        );

                    } catch (RuntimeException e) {

                        toast("Recording too short");

                    } finally {

                        recorder.release();
                    }
                })
                .show();
    }

    private void saveAudio(String name, String uri) {

        Set<String> set = oldItems();

        set.add(name + "\n" + uri);

        prefs.edit()
                .putStringSet(key, set)
                .apply();

        showAudio();
    }

    private void showAudio() {

        top.removeAllViews();

        List<String> recordings = new ArrayList<>();

        for (String item : oldItems()) {

            if (item.contains(".m4a")) {
                recordings.add(item);
            }
        }

        Collections.sort(recordings);

        for (String item : recordings) {

            String[] parts = item.split("\n", 2);

            if (parts.length < 2) continue;

            Uri uri = Uri.parse(parts[1]);

            View card = recordingCard(parts[0], uri);

            LinearLayout.LayoutParams params =
                    new LinearLayout.LayoutParams(-1, -2);

            params.bottomMargin = dp(10);

            top.addView(card, params);
        }
    }

    private View recordingCard(String name, Uri uri) {

        File file = new File(uri.getPath());

        long seconds = 0;

        android.media.MediaMetadataRetriever metadata =
                new android.media.MediaMetadataRetriever();

        try {

            metadata.setDataSource(file.getAbsolutePath());

            String duration = metadata.extractMetadata(
                    android.media.MediaMetadataRetriever.METADATA_KEY_DURATION
            );

            if (duration != null) {
                seconds = Long.parseLong(duration) / 1000;
            }

        } catch (Exception ignored) {
        }

        try {
            metadata.release();
        } catch (Exception ignored) {
        }

        LinearLayout card = new LinearLayout(a);

        card.setGravity(Gravity.CENTER_VERTICAL);

        card.setPadding(
                dp(16),
                dp(12),
                dp(14),
                dp(12)
        );

        card.setBackground(rounded(0xFF1C1C1E, 18));

        LinearLayout info = new LinearLayout(a);

        info.setOrientation(LinearLayout.VERTICAL);

        TextView heading = text(
                name,
                15,
                Color.WHITE
        );

        heading.setTypeface(
                heading.getTypeface(),
                Typeface.BOLD
        );

        info.addView(heading);

        info.addView(text(
                new java.text.SimpleDateFormat(
                        "d MMM yyyy 'at' h:mm a",
                        Locale.ENGLISH
                ).format(new java.util.Date(file.lastModified())),
                12,
                0xFF98989F
        ));

        info.addView(text(
                "Audio · " + seconds + "s",
                12,
                0xFF98989F
        ));

        card.addView(
                info,
                new LinearLayout.LayoutParams(0, -2, 1)
        );

        TextView play = text(
                "▶  Play",
                14,
                Color.WHITE
        );

        play.setGravity(Gravity.CENTER);

        play.setPadding(
                dp(18),
                dp(9),
                dp(18),
                dp(9)
        );

        play.setBackground(rounded(Color.BLACK, 20));

        play.setOnClickListener(v -> play(uri));

        card.addView(play);

        card.setOnLongClickListener(v -> {

            new AlertDialog.Builder(a)
                    .setTitle("Delete recording?")
                    .setPositiveButton("Delete", (d, w) -> {

                        Set<String> set = oldItems();

                        String old = name + "\n" + uri;

                        set.remove(old);

                        prefs.edit()
                                .putStringSet(key, set)
                                .apply();

                        showAudio();

                        Snackbar.make(
                                a.findViewById(R.id.fullNoteRoot),
                                "Recording deleted",
                                Snackbar.LENGTH_LONG
                        ).setAction("UNDO", undo -> {

                            Set<String> restored = oldItems();

                            restored.add(old);

                            prefs.edit()
                                    .putStringSet(key, restored)
                                    .apply();

                            showAudio();

                        }).show();
                    })
                    .setNegativeButton("Cancel", null)
                    .show();

            return true;
        });

        return card;
    }

    private TextView text(
            String value,
            int size,
            int color
    ) {

        TextView t = new TextView(a);

        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);

        return t;
    }

    private android.graphics.drawable.GradientDrawable rounded(
            int color,
            int radius
    ) {

        android.graphics.drawable.GradientDrawable bg =
                new android.graphics.drawable.GradientDrawable();

        bg.setColor(color);
        bg.setCornerRadius(dp(radius));

        return bg;
    }

    private void play(Uri uri) {

        android.media.MediaPlayer player =
                android.media.MediaPlayer.create(a, uri);

        if (player == null) {

            toast("Cannot play recording");

            return;
        }

        player.setOnCompletionListener(
                android.media.MediaPlayer::release
        );

        player.start();
    }

    // =================================================
    // OPEN FILE
    // =================================================

    private void open(Uri uri) {

        try {

            String mime;

            if ("file".equals(uri.getScheme())) {

                String path = uri.getPath();

                mime = path.endsWith(".png") ? "image/png" : "*/*";

                uri = FileProvider.getUriForFile(
                        a,
                        a.getPackageName() + ".files",
                        new File(path)
                );

            } else {

                mime = a.getContentResolver().getType(uri);
            }

            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, mime);

            intent.addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
            );

            a.startActivity(intent);

        } catch (ActivityNotFoundException e) {

            toast("No app can open this file");

        } catch (Exception e) {

            toast("Cannot open attachment");
        }
    }

    // =================================================
    // TAP PDF TO OPEN
    // =================================================

    static boolean openTappedPdf(
            AppCompatActivity activity,
            EditText editor,
            android.view.MotionEvent event
    ) {

        Layout layout = editor.getLayout();

        if (layout == null) return false;

        Editable text = editor.getText();

        float x = event.getX()
                - editor.getTotalPaddingLeft()
                + editor.getScrollX();

        float y = event.getY()
                - editor.getTotalPaddingTop()
                + editor.getScrollY();

        for (AttachmentSpan span :
                text.getSpans(0, text.length(), AttachmentSpan.class)) {

            int start = text.getSpanStart(span);
            int end = text.getSpanEnd(span);

            if (start < 0 || end <= start) continue;

            int line = layout.getLineForOffset(start);
            float left = layout.getPrimaryHorizontal(start);

            int width = span.getSize(
                    editor.getPaint(), text, start, end, null
            );

            if (y < layout.getLineTop(line)
                    || y > layout.getLineBottom(line)
                    || x < left
                    || x > left + width) {
                continue;
            }

            if (editor.getTag() instanceof NoteExtras) {
                ((NoteExtras) editor.getTag())
                        .options(span.attachment);
            }

            return true;
        }

        return false;
    }
}