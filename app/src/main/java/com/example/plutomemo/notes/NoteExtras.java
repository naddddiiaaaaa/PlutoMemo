package com.example.plutomemo.notes;

import android.app.Dialog;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import com.example.plutomemo.R;
import java.io.*;
import java.util.*;

class NoteExtras {
    private final AppCompatActivity a;
    private final SharedPreferences prefs;
    private final String key;
    private final LinearLayout inline;
    private final LinearLayout top; // recordings sit at the top of the note

    NoteExtras(AppCompatActivity activity, Note note) {
        a = activity;
        key = String.valueOf(note.getId());
        prefs = a.getSharedPreferences("attachments", Context.MODE_PRIVATE);
        inline = new LinearLayout(a);
        inline.setOrientation(LinearLayout.VERTICAL);
        ((LinearLayout) a.findViewById(R.id.tvFullNoteContent).getParent()).addView(inline);
        top = new LinearLayout(a);
        top.setOrientation(LinearLayout.VERTICAL);
        ((LinearLayout) a.findViewById(R.id.tvFullNoteContent).getParent()).addView(top, 0);
        showInline();

        ActivityResultLauncher<String[]> picker = a.getActivityResultRegistry().register(
                "attach", new ActivityResultContracts.OpenDocument(), uri -> {
                    if (uri == null) return;
                    a.getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    save(name(uri), uri.toString());
                });
        ActivityResultLauncher<Uri> camera = a.getActivityResultRegistry().register(
                "photo", new ActivityResultContracts.TakePicture(), ok -> {
                    if (ok) save("Photo " + System.currentTimeMillis(), prefs.getString("photo", ""));
                });
        ActivityResultLauncher<String> mic = a.getActivityResultRegistry().register(
                "mic", new ActivityResultContracts.RequestPermission(), ok -> {
                    if (ok) record();
                    else toast("Microphone permission needed");
                });

        add("📎", v -> picker.launch(new String[]{"image/*", "application/pdf"}));
        add("✏️", v -> draw(null));
        add("🗂", v -> list());
        add("📷", v -> {
            File f = new File(a.getFilesDir(), "photo_" + System.currentTimeMillis() + ".jpg");
            prefs.edit().putString("photo", Uri.fromFile(f).toString()).apply();
            camera.launch(FileProvider.getUriForFile(a, a.getPackageName() + ".files", f));
        });
        add("🎙", v -> mic.launch(android.Manifest.permission.RECORD_AUDIO));
    }

    private void add(String label, View.OnClickListener action) {
        TextView t = new TextView(a);
        t.setText(label);
        t.setOnClickListener(action);
        ((LinearLayout) a.findViewById(R.id.noteTools)).addView(t);
    }

    private void toast(String message) {
        Toast.makeText(a, message, Toast.LENGTH_SHORT).show();
    }

    private String name(Uri uri) {
        try (android.database.Cursor c = a.getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst())
                return c.getString(c.getColumnIndexOrThrow(android.provider.OpenableColumns.DISPLAY_NAME));
        }
        return "File";
    }

    private Set<String> items() {
        return new HashSet<>(prefs.getStringSet(key, new HashSet<>()));
    }

    private void save(String name, String uri) {
        Set<String> set = items();
        set.add(name + "\n" + uri);
        prefs.edit().putStringSet(key, set).apply();
        showInline();
    }


    private void remove(String item) {

        Set<String> set = items();

        if (!set.contains(item)) return;

        // Remove attachment temporarily
        set.remove(item);

        prefs.edit()
                .putStringSet(key, set)
                .apply();

        showInline();

        // Show Undo notification
        com.google.android.material.snackbar.Snackbar snackbar =
                com.google.android.material.snackbar.Snackbar.make(
                        a.findViewById(R.id.fullNoteRoot),
                        "Attachment deleted",
                        com.google.android.material.snackbar.Snackbar.LENGTH_LONG
                );

        snackbar.setAction("UNDO", v -> {

            Set<String> restored = items();

            restored.add(item);

            prefs.edit()
                    .putStringSet(key, restored)
                    .apply();

            showInline();

        });

        snackbar.setActionTextColor(
                androidx.core.content.ContextCompat.getColor(
                        a,
                        R.color.primary
                )
        );

        snackbar.show();
    }


    private void showInline() {
        inline.removeAllViews();
        top.removeAllViews();
        List<String> all = new ArrayList<>(items());
        Collections.sort(all);
        for (String item : all) {
            Uri uri = Uri.parse(item.split("\n")[1]);
            View view;
            if (uri.toString().endsWith(".m4a")) {
                view = recordingCard(uri);
            } else {
                String type = a.getContentResolver().getType(uri);
                if ("application/pdf".equals(type)) {
                    // PDF: show the file name, tap to open it
                    Button b = new Button(a);
                    b.setText("📄 " + item.split("\n")[0]);
                    b.setAllCaps(false);
                    b.setOnClickListener(v -> open(uri));
                    view = b;
                } else if ("file".equals(uri.getScheme()) || (type != null && type.startsWith("image/"))) {
                    ImageView image = new ImageView(a);
                    image.setImageBitmap(load(uri));
                    image.setAdjustViewBounds(true);
                    image.setPadding(0, 16, 0, 16);
                    view = image;
                } else {
                    continue;
                }
            }
            // Tap a drawing to edit it
            if (item.startsWith("Drawing") && "file".equals(uri.getScheme())) view.setOnClickListener(v -> draw(item));
            view.setOnLongClickListener(v -> {
                new AlertDialog.Builder(a).setTitle("Remove this item?")
                        .setPositiveButton("Remove", (d, w) -> remove(item))
                        .setNegativeButton("Cancel", null).show();
                return true;
            });
            if (uri.toString().endsWith(".m4a")) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.bottomMargin = dp(10);
                top.addView(view, lp);
            } else {
                inline.addView(view, new LinearLayout.LayoutParams(-1, -2));
            }
        }
        EditText body = a.findViewById(R.id.tvFullNoteContent);
        int min = dp(inline.getChildCount() > 0 ? 80 : 400);
        body.setMinHeight(min);
        body.setMinimumHeight(min); // XML minHeight also sets this one
    }

    /** Black card with the date, length and a Play button. */
    private View recordingCard(Uri uri) {
        File f = new File(uri.getPath());
        long seconds = 0;
        android.media.MediaMetadataRetriever meta = new android.media.MediaMetadataRetriever();
        try {
            meta.setDataSource(f.getAbsolutePath());
            seconds = Long.parseLong(meta.extractMetadata(
                    android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)) / 1000;
        } catch (Exception ignored) {
            // Length unknown: show 0s
        }
        try {
            meta.release();
        } catch (Exception ignored) {
        }

        LinearLayout card = new LinearLayout(a);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(16), dp(12), dp(14), dp(12));
        card.setBackground(rounded(0xFF1C1C1E, 18));

        LinearLayout info = new LinearLayout(a);
        info.setOrientation(LinearLayout.VERTICAL);
        TextView title = text("New Recording", 15, Color.WHITE);
        title.setTypeface(title.getTypeface(), Typeface.BOLD);
        info.addView(title);
        info.addView(text(new java.text.SimpleDateFormat("d MMM yyyy 'at' h:mm a", Locale.ENGLISH)
                .format(new Date(f.lastModified())), 12, 0xFF98989F));
        info.addView(text("Audio · " + seconds + "s", 12, 0xFF98989F));
        card.addView(info, new LinearLayout.LayoutParams(0, -2, 1));

        TextView playButton = text("▶  Play", 14, Color.WHITE);
        playButton.setGravity(Gravity.CENTER);
        playButton.setPadding(dp(18), dp(9), dp(18), dp(9));
        playButton.setBackground(rounded(Color.BLACK, 20));
        playButton.setOnClickListener(v -> play(uri));
        card.addView(playButton);
        return card;
    }

    private TextView text(String value, int size, int color) {
        TextView t = new TextView(a);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        return t;
    }

    private android.graphics.drawable.GradientDrawable rounded(int color, int radius) {
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radius));
        return bg;
    }

    private int dp(int value) {
        return (int) (value * a.getResources().getDisplayMetrics().density);
    }

    /** Loads a scaled-down picture so large photos do not crash the app. */
    private Bitmap load(Uri uri) {
        try {
            if (android.os.Build.VERSION.SDK_INT >= 28) {
                return ImageDecoder.decodeBitmap(ImageDecoder.createSource(a.getContentResolver(), uri),
                        (decoder, info, source) -> {
                            int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                            float scale = Math.min(1f, 1200f / Math.max(w, h));
                            decoder.setTargetSize(Math.max(1, (int) (w * scale)), Math.max(1, (int) (h * scale)));
                        });
            }
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = 4;
            try (InputStream in = a.getContentResolver().openInputStream(uri)) {
                return BitmapFactory.decodeStream(in, null, options);
            }
        } catch (IOException | SecurityException e) {
            return null;
        }
    }

    private void record() {
        File f = new File(a.getFilesDir(), "audio_" + System.currentTimeMillis() + ".m4a");
        android.media.MediaRecorder r = new android.media.MediaRecorder();
        try {
            r.setAudioSource(android.media.MediaRecorder.AudioSource.MIC);
            r.setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4);
            r.setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC);
            r.setOutputFile(f.getAbsolutePath());
            r.prepare();
            r.start();
        } catch (Exception e) {
            r.release();
            toast("Cannot record");
            return;
        }
        new AlertDialog.Builder(a).setTitle("Recording…").setCancelable(false)
                .setPositiveButton("Stop", (d, w) -> {
                    try {
                        r.stop();
                        save("Recording " + System.currentTimeMillis(), Uri.fromFile(f).toString());
                    } catch (RuntimeException e) {
                        toast("Recording too short");
                    }
                    r.release();
                }).show();
    }

    private void play(Uri uri) {
        android.media.MediaPlayer p = android.media.MediaPlayer.create(a, uri);
        if (p == null) return;
        p.setOnCompletionListener(android.media.MediaPlayer::release);
        p.start();
    }

    private void list() {
        List<String> all = new ArrayList<>(items());
        if (all.isEmpty()) { toast("No attachments"); return; }
        String[] names = new String[all.size()];
        for (int i = 0; i < names.length; i++) names[i] = all.get(i).split("\n")[0];
        new AlertDialog.Builder(a).setTitle("Attachments").setItems(names, (d, i) ->
                new AlertDialog.Builder(a).setTitle(names[i])
                        .setPositiveButton("Open", (x, w) -> open(Uri.parse(all.get(i).split("\n")[1])))
                        .setNegativeButton("Remove", (x, w) -> remove(all.get(i)))
                        .show()
        ).show();
    }

    private void open(Uri uri) {
        if (uri.toString().endsWith(".m4a")) { play(uri); return; }
        if ("file".equals(uri.getScheme())) {
            ImageView image = new ImageView(a);
            image.setImageBitmap(load(uri));
            image.setAdjustViewBounds(true);
            new AlertDialog.Builder(a).setView(image).setPositiveButton("Close", null).show();
            return;
        }
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        } catch (ActivityNotFoundException e) {
            toast("No app can open this file");
        }
    }
    private void draw(String item) {
        Bitmap old = item == null ? null
                : BitmapFactory.decodeFile(Uri.parse(item.split("\n")[1]).getPath());
        DrawScreen.show(a, old, bitmap -> {
            File file = new File(a.getFilesDir(), "draw_" + System.currentTimeMillis() + ".png");
            try (FileOutputStream out = new FileOutputStream(file)) {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
            } catch (IOException e) {
                toast("Save failed");
                return;
            }
            String name = item == null ? "Drawing " + System.currentTimeMillis() : item.split("\n")[0];
            if (item != null) remove(item);
            save(name, Uri.fromFile(file).toString());
        });
    }
}