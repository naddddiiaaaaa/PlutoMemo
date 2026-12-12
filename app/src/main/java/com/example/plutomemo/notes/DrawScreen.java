package com.example.plutomemo.notes;

import android.app.Dialog;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.ColorUtils;
import com.example.plutomemo.R;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import java.util.*;

class DrawScreen {
    interface Done { void save(Bitmap bitmap); }

    static void show(AppCompatActivity a, Bitmap old, Done done) {
        float dp = a.getResources().getDisplayMetrics().density;
        int bg = attr(a, R.attr.plutoBackground);
        int fg = attr(a, R.attr.plutoText);
        // Solid colour, so nothing shows through menus and panels
        int card = ColorUtils.compositeColors(attr(a, R.attr.plutoCard), bg);

        Dialog d = new Dialog(a, android.R.style.Theme_Material_NoActionBar);
        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);
        root.setFitsSystemWindows(true);

        Board board = new Board(a, bg);
        board.base = old;
        board.color = Color.luminance(bg) < 0.5f ? Color.WHITE : Color.BLACK;

        // Top bar
        LinearLayout top = new LinearLayout(a);
        top.setPadding((int) (16 * dp), (int) (10 * dp), (int) (16 * dp), 0);
        TextView back = circle(a, "‹", card, fg);
        TextView more = circle(a, "⋯", card, fg);
        TextView ok = circle(a, "✓", 0xFFE5AF0C, Color.WHITE);
        top.addView(back);
        top.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1));
        top.addView(more);
        top.addView(new View(a), (int) (10 * dp), 1);
        top.addView(ok);
        root.addView(top);
        root.addView(board, new LinearLayout.LayoutParams(-1, 0, 1));

        back.setOnClickListener(v -> d.dismiss());
        ok.setOnClickListener(v -> {
            if (!board.strokes.isEmpty() || board.changed) {
                Bitmap bitmap = Bitmap.createBitmap(board.getWidth(), board.getHeight(), Bitmap.Config.ARGB_8888);
                board.draw(new Canvas(bitmap));
                done.save(bitmap);
            }
            d.dismiss();
        });
        more.setOnClickListener(v -> showMenu(a, v, board, card, fg));

        // Tool tray
        LinearLayout tray = new LinearLayout(a);
        tray.setGravity(Gravity.BOTTOM);
        tray.setPadding((int) (18 * dp), 0, (int) (14 * dp), 0);
        GradientDrawable trayBg = new GradientDrawable();
        trayBg.setColor(card);
        trayBg.setCornerRadius(28 * dp);
        tray.setBackground(trayBg);
        tray.setClipToOutline(true);

        Pen[] pens = new Pen[4];
        for (int i = 0; i < 4; i++) {
            final int n = i;
            pens[i] = new Pen(a, i);
            pens[i].setTranslationY(i == 0 ? 0 : 18 * dp);
            pens[i].setOnClickListener(v -> {
                board.tool = n;
                for (int k = 0; k < 4; k++) pens[k].animate().translationY(k == n ? 0 : 18 * dp);
            });
            tray.addView(pens[i], new LinearLayout.LayoutParams(0, (int) (96 * dp), 1));
        }

        View wheel = new View(a) {
            @Override protected void onDraw(Canvas c) {
                float r = getWidth() / 2f;
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setShader(new SweepGradient(r, r, new int[]{Color.RED, Color.YELLOW, Color.GREEN,
                        Color.CYAN, Color.BLUE, Color.MAGENTA, Color.RED}, null));
                c.drawCircle(r, r, r, p);
                p.setShader(null);
                p.setColor(card);
                c.drawCircle(r, r, r * 0.78f, p);
                p.setColor(board.color);
                c.drawCircle(r, r, r * 0.62f, p);
            }
        };
        wheel.setOnClickListener(v -> pickColour(a, board, wheel, card, fg));
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams((int) (44 * dp), (int) (44 * dp));
        wp.gravity = Gravity.CENTER_VERTICAL;
        wp.leftMargin = (int) (8 * dp);
        tray.addView(wheel, wp);

        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, (int) (100 * dp));
        tp.setMargins((int) (12 * dp), 0, (int) (12 * dp), (int) (12 * dp));
        root.addView(tray, tp);

        d.setContentView(root);
        d.show();
    }

    private static void showMenu(Context c, View anchor, Board board, int card, int fg) {
        float dp = c.getResources().getDisplayMetrics().density;
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable boxBg = new GradientDrawable();
        boxBg.setColor(card);
        boxBg.setCornerRadius(16 * dp);
        box.setBackground(boxBg);

        PopupWindow popup = new PopupWindow(box, (int) (200 * dp),
                LinearLayout.LayoutParams.WRAP_CONTENT, true);
        popup.setElevation(8 * dp);

        for (String s : new String[]{"Undo", "Blank paper", "Lined paper", "Grid paper", "Clear all"}) {
            TextView item = new TextView(c);
            item.setText(s);
            item.setTextSize(16);
            item.setTextColor(fg);
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setPadding((int) (18 * dp), 0, (int) (18 * dp), 0);
            item.setOnClickListener(v -> {
                if (s.equals("Undo")) board.undo();
                if (s.startsWith("Blank")) board.paper = 0;
                if (s.startsWith("Lined")) board.paper = 1;
                if (s.startsWith("Grid")) board.paper = 2;
                if (s.startsWith("Clear")) board.clear();
                board.invalidate();
                popup.dismiss();
            });
            box.addView(item, new LinearLayout.LayoutParams(-1, (int) (48 * dp)));
        }
        popup.showAsDropDown(anchor, anchor.getWidth() - (int) (200 * dp), (int) (6 * dp));
    }

    private static void pickColour(Context c, Board board, View wheel, int card, int fg) {
        float dp = c.getResources().getDisplayMetrics().density;
        BottomSheetDialog sheet = new BottomSheetDialog(c);
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(card);
        int pad = (int) (20 * dp);
        box.setPadding(pad, pad, pad, pad);

        TextView heading = new TextView(c);
        heading.setText("Colours");
        heading.setTextColor(fg);
        heading.setTextSize(19);
        heading.setGravity(Gravity.CENTER);
        heading.setPadding(0, 0, 0, pad);
        box.addView(heading);

        View spectrum = new View(c) {
            @Override protected void onDraw(Canvas canvas) {
                Paint p = new Paint();
                p.setShader(new LinearGradient(0, 0, 0, getHeight(), new int[]{Color.RED, Color.YELLOW,
                        Color.GREEN, Color.CYAN, Color.BLUE, Color.MAGENTA, Color.RED},
                        null, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, getWidth(), getHeight(), p);
                p.setShader(new LinearGradient(0, 0, getWidth(), 0,
                        new int[]{Color.WHITE, 0x00FFFFFF, 0x00000000, Color.BLACK},
                        new float[]{0, 0.5f, 0.5f, 1}, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, getWidth(), getHeight(), p);
            }
        };
        spectrum.setOnTouchListener((v, e) -> {
            v.getParent().requestDisallowInterceptTouchEvent(true);
            float x = Math.max(0, Math.min(1, e.getX() / v.getWidth()));
            float y = Math.max(0, Math.min(1, e.getY() / v.getHeight()));
            board.color = Color.HSVToColor(new float[]{y * 360, Math.min(1, x * 2), Math.min(1, (1 - x) * 2)});
            wheel.invalidate();
            return true;
        });
        box.addView(spectrum, new LinearLayout.LayoutParams(-1, (int) (220 * dp)));

        TextView label = new TextView(c);
        label.setText("Opacity");
        label.setTextColor(fg);
        label.setPadding(0, pad, 0, 0);
        box.addView(label);

        SeekBar opacity = new SeekBar(c);
        opacity.setMax(255);
        opacity.setProgress(board.alpha);
        opacity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int value, boolean user) {
                board.alpha = Math.max(20, value);
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });
        box.addView(opacity);

        sheet.setContentView(box);
        sheet.show();
    }

    private static int attr(Context c, int attr) {
        TypedValue v = new TypedValue();
        c.getTheme().resolveAttribute(attr, v, true);
        return v.resourceId != 0 ? c.getColor(v.resourceId) : v.data;
    }

    private static TextView circle(Context c, String text, int fill, int textColor) {
        int size = (int) (48 * c.getResources().getDisplayMetrics().density);
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(24);
        t.setTextColor(textColor);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(fill);
        t.setBackground(g);
        t.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        return t;
    }

    /** 0 pen, 1 fineliner, 2 highlighter, 3 eraser */
    static class Pen extends View {
        private final int kind;

        Pen(Context c, int kind) {
            super(c);
            this.kind = kind;
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), u = w / 10f, m = w / 2;
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(0xFF55555C);
            c.drawRoundRect(m - 2.2f * u, h * 0.4f, m + 2.2f * u, h + u, u, u, p);
            if (kind == 3) {
                p.setColor(0xFFF29B9B);
                c.drawRoundRect(m - 2.2f * u, h * 0.15f, m + 2.2f * u, h * 0.45f, u, u, p);
                return;
            }
            Path tip = new Path();
            if (kind == 2) {
                p.setColor(0xFFF2C500);
                tip.moveTo(m - 1.4f * u, h * 0.4f);
                tip.lineTo(m - 1.4f * u, h * 0.2f);
                tip.lineTo(m + 1.4f * u, h * 0.1f);
                tip.lineTo(m + 1.4f * u, h * 0.4f);
            } else {
                p.setColor(0xFFD8D8DE);
                float point = (kind == 0 ? 0.3f : 0.15f) * u;
                tip.moveTo(m - 2.2f * u, h * 0.4f);
                tip.lineTo(m - point, h * 0.08f);
                tip.lineTo(m + point, h * 0.08f);
                tip.lineTo(m + 2.2f * u, h * 0.4f);
            }
            c.drawPath(tip, p);
            p.setColor(kind == 2 ? 0xFFF2C500 : Color.WHITE);
            c.drawRect(m - 2.2f * u, h * 0.6f, m + 2.2f * u, h * (kind == 2 ? 0.72f : 0.64f), p);
        }
    }

    static class Board extends View {
        final List<Path> strokes = new ArrayList<>();
        final List<Paint> paints = new ArrayList<>();
        final int background;
        Bitmap base;      // the drawing being edited
        boolean changed;
        int tool, color, paper, alpha = 255;

        Board(Context c, int background) {
            super(c);
            this.background = background;
        }

        void undo() {
            if (strokes.isEmpty()) return;
            strokes.remove(strokes.size() - 1);
            paints.remove(paints.size() - 1);
        }

        void clear() {
            strokes.clear();
            paints.clear();
            base = null;
            changed = true;
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeJoin(Paint.Join.ROUND);
                p.setColor(color);
                p.setAlpha(tool == 2 ? alpha / 3 : alpha);
                p.setStrokeWidth(new int[]{8, 4, 34, 50}[tool]);
                if (tool == 3) p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
                Path path = new Path();
                path.moveTo(e.getX(), e.getY());
                strokes.add(path);
                paints.add(p);
            }
            if (!strokes.isEmpty()) strokes.get(strokes.size() - 1).lineTo(e.getX(), e.getY());
            invalidate();
            return true;
        }

        @Override protected void onDraw(Canvas c) {
            c.drawColor(background);
            Paint line = new Paint();
            line.setColor(0x55888888);
            for (int y = 80; paper > 0 && y < getHeight(); y += 80) c.drawLine(0, y, getWidth(), y, line);
            for (int x = 80; paper == 2 && x < getWidth(); x += 80) c.drawLine(x, 0, x, getHeight(), line);
            int layer = c.saveLayer(0, 0, getWidth(), getHeight(), null);
            if (base != null) c.drawBitmap(base, null, new Rect(0, 0, getWidth(), getHeight()), null);
            for (int i = 0; i < strokes.size(); i++) c.drawPath(strokes.get(i), paints.get(i));
            c.restoreToCount(layer);
        }
    }
}