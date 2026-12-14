package com.example.plutomemo.notes;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

class NotePdfExporter {

    private static final int PAGE_WIDTH = 595;
    private static final int PAGE_HEIGHT = 842;
    private static final int MARGIN = 42;

    private NotePdfExporter() {
    }

    // =================================================
    // SHARE PDF
    // =================================================

    static void share(
            Activity activity,
            String title,
            CharSequence content,
            Note note
    ) {

        try {

            File output = create(
                    activity,
                    title,
                    content,
                    note
            );

            Uri uri = FileProvider.getUriForFile(
                    activity,
                    activity.getPackageName() + ".files",
                    output
            );

            Intent intent = new Intent(Intent.ACTION_SEND);

            intent.setType("application/pdf");

            intent.putExtra(
                    Intent.EXTRA_STREAM,
                    uri
            );

            intent.addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
            );

            activity.startActivity(
                    Intent.createChooser(
                            intent,
                            "Share note as PDF"
                    )
            );

        } catch (Exception e) {

            e.printStackTrace();

            android.widget.Toast.makeText(
                    activity,
                    "PDF export failed: " + e.getMessage(),
                    android.widget.Toast.LENGTH_LONG
            ).show();
        }
    }

    // =================================================
    // CREATE PDF
    // =================================================

    private static File create(
            Activity activity,
            String title,
            CharSequence content,
            Note note
    ) throws Exception {

        PdfDocument document = new PdfDocument();

        TextPaint titlePaint = new TextPaint(
                Paint.ANTI_ALIAS_FLAG
        );

        titlePaint.setColor(Color.BLACK);
        titlePaint.setTextSize(25);
        titlePaint.setTypeface(
                Typeface.create(
                        Typeface.DEFAULT,
                        Typeface.BOLD
                )
        );

        TextPaint bodyPaint = new TextPaint(
                Paint.ANTI_ALIAS_FLAG
        );

        bodyPaint.setColor(Color.BLACK);
        bodyPaint.setTextSize(12);

        String safeTitle = title == null
                ? ""
                : title;

        CharSequence safeContent = content == null
                ? ""
                : content;

        StaticLayout titleLayout =
                StaticLayout.Builder.obtain(
                                safeTitle,
                                0,
                                safeTitle.length(),
                                titlePaint,
                                PAGE_WIDTH - MARGIN * 2
                        )
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setIncludePad(true)
                        .build();

        // Resize inline images so they fit the PDF page.
        android.text.SpannableStringBuilder printable =
                new android.text.SpannableStringBuilder(safeContent);

        for (NoteExtras.AttachmentSpan span :
                printable.getSpans(
                        0,
                        printable.length(),
                        NoteExtras.AttachmentSpan.class
                )) {

            Bitmap image = span.getBitmap();

            if (image == null) continue;

            float scale = Math.min(
                    1f,
                    Math.min(
                            (float) (PAGE_WIDTH - MARGIN * 2) / image.getWidth(),
                            360f / image.getHeight()
                    )
            );

            android.graphics.drawable.BitmapDrawable drawable =
                    new android.graphics.drawable.BitmapDrawable(
                            activity.getResources(),
                            image
                    );

            drawable.setBounds(
                    0,
                    0,
                    Math.max(1, (int) (image.getWidth() * scale)),
                    Math.max(1, (int) (image.getHeight() * scale))
            );

            int start = printable.getSpanStart(span);
            int end = printable.getSpanEnd(span);

            printable.removeSpan(span);

            printable.setSpan(
                    new android.text.style.ImageSpan(drawable),
                    start,
                    end,
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            );
        }

        StaticLayout bodyLayout =
                StaticLayout.Builder.obtain(
                                printable,
                                0,
                                printable.length(),
                                bodyPaint,
                                PAGE_WIDTH - MARGIN * 2
                        )
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setIncludePad(true)
                        .setBreakStrategy(
                                Layout.BREAK_STRATEGY_HIGH_QUALITY
                        )
                        .build();

        int firstBodyTop =
                MARGIN + titleLayout.getHeight() + 24;

        int nextPageTop = MARGIN;

        int lineCount = bodyLayout.getLineCount();

        int currentLine = 0;

        int pageNumber = 1;

        // =================================================
        // NOTE CONTENT PAGES
        // =================================================

        while (currentLine < lineCount) {

            int top = pageNumber == 1
                    ? firstBodyTop
                    : nextPageTop;

            int availableHeight =
                    PAGE_HEIGHT - MARGIN - top;

            int startLine = currentLine;

            int startY =
                    bodyLayout.getLineTop(startLine);

            int endLine = startLine;

            while (endLine < lineCount) {

                int nextY =
                        bodyLayout.getLineBottom(endLine);

                if (nextY - startY > availableHeight
                        && endLine > startLine) {
                    break;
                }

                endLine++;
            }

            if (endLine == startLine) {
                endLine++;
            }

            PdfDocument.PageInfo info =
                    new PdfDocument.PageInfo.Builder(
                            PAGE_WIDTH,
                            PAGE_HEIGHT,
                            pageNumber
                    ).create();

            PdfDocument.Page page =
                    document.startPage(info);

            Canvas canvas = page.getCanvas();

            canvas.drawColor(Color.WHITE);

            // Draw title only on first page.
            if (pageNumber == 1) {

                canvas.save();

                canvas.translate(MARGIN, MARGIN);

                titleLayout.draw(canvas);

                canvas.restore();
            }

            int endY =
                    bodyLayout.getLineBottom(endLine - 1);

            canvas.save();

            canvas.clipRect(
                    MARGIN,
                    top,
                    PAGE_WIDTH - MARGIN,
                    top + availableHeight
            );

            canvas.translate(
                    MARGIN,
                    top - startY
            );

            canvas.clipRect(
                    0,
                    startY,
                    PAGE_WIDTH - MARGIN * 2,
                    endY
            );

            bodyLayout.draw(canvas);

            canvas.restore();

            drawFooter(canvas, pageNumber);

            document.finishPage(page);

            currentLine = endLine;
            pageNumber++;
        }

        // Empty note still needs one page.
        if (lineCount == 0) {

            PdfDocument.PageInfo info =
                    new PdfDocument.PageInfo.Builder(
                            PAGE_WIDTH,
                            PAGE_HEIGHT,
                            1
                    ).create();

            PdfDocument.Page page =
                    document.startPage(info);

            Canvas canvas = page.getCanvas();

            canvas.drawColor(Color.WHITE);

            canvas.save();

            canvas.translate(MARGIN, MARGIN);

            titleLayout.draw(canvas);

            canvas.restore();

            document.finishPage(page);

            pageNumber = 2;
        }

        // =================================================
        // APPEND ORIGINAL PDF ATTACHMENTS
        // =================================================

        List<NoteAttachment> attachments =
                note.getAttachments() == null
                        ? new ArrayList<>()
                        : new ArrayList<>(note.getAttachments());

        attachments.sort(
                Comparator.comparingInt(
                        NoteAttachment::getPosition
                )
        );

        for (NoteAttachment attachment : attachments) {

            if (!"pdf".equals(attachment.getType())) {
                continue;
            }

            pageNumber = appendPdf(
                    activity,
                    document,
                    attachment,
                    pageNumber
            );
        }

        // =================================================
        // WRITE OUTPUT FILE
        // =================================================

        File output = new File(
                activity.getCacheDir(),
                "PlutoMemo_" + System.currentTimeMillis() + ".pdf"
        );

        try (FileOutputStream stream =
                     new FileOutputStream(output)) {

            document.writeTo(stream);
        }

        document.close();

        return output;
    }

    // =================================================
    // APPEND PDF ATTACHMENT PAGES
    // =================================================

    private static int appendPdf(
            Activity activity,
            PdfDocument output,
            NoteAttachment attachment,
            int startingPage
    ) throws Exception {

        Uri uri = Uri.parse(attachment.getUri());

        ParcelFileDescriptor descriptor;

        if ("file".equals(uri.getScheme())) {

            descriptor = ParcelFileDescriptor.open(
                    new File(uri.getPath()),
                    ParcelFileDescriptor.MODE_READ_ONLY
            );

        } else {

            descriptor = activity.getContentResolver()
                    .openFileDescriptor(uri, "r");
        }

        if (descriptor == null) {

            throw new IOException(
                    "Cannot open PDF: " + attachment.getName()
            );
        }

        int nextPage = startingPage;

        try (PdfRenderer renderer =
                     new PdfRenderer(descriptor)) {

            for (int i = 0; i < renderer.getPageCount(); i++) {

                PdfRenderer.Page source =
                        renderer.openPage(i);

                int width = Math.max(
                        1,
                        source.getWidth() * 2
                );

                int height = Math.max(
                        1,
                        source.getHeight() * 2
                );

                Bitmap bitmap = Bitmap.createBitmap(
                        width,
                        height,
                        Bitmap.Config.ARGB_8888
                );

                bitmap.eraseColor(Color.WHITE);

                source.render(
                        bitmap,
                        null,
                        null,
                        PdfRenderer.Page.RENDER_MODE_FOR_PRINT
                );

                source.close();

                PdfDocument.PageInfo info =
                        new PdfDocument.PageInfo.Builder(
                                PAGE_WIDTH,
                                PAGE_HEIGHT,
                                nextPage
                        ).create();

                PdfDocument.Page page =
                        output.startPage(info);

                Canvas canvas = page.getCanvas();

                canvas.drawColor(Color.WHITE);

                float scale = Math.min(
                        (float) (PAGE_WIDTH - MARGIN * 2)
                                / bitmap.getWidth(),
                        (float) (PAGE_HEIGHT - MARGIN * 2)
                                / bitmap.getHeight()
                );

                float drawWidth =
                        bitmap.getWidth() * scale;

                float drawHeight =
                        bitmap.getHeight() * scale;

                float x =
                        (PAGE_WIDTH - drawWidth) / 2f;

                float y =
                        (PAGE_HEIGHT - drawHeight) / 2f;

                RectF destination = new RectF(
                        x,
                        y,
                        x + drawWidth,
                        y + drawHeight
                );

                canvas.drawBitmap(
                        bitmap,
                        null,
                        destination,
                        new Paint(Paint.ANTI_ALIAS_FLAG)
                );

                bitmap.recycle();

                drawFooter(canvas, nextPage);

                output.finishPage(page);

                nextPage++;
            }
        }

        return nextPage;
    }

    // =================================================
    // PAGE FOOTER
    // =================================================

    private static void drawFooter(
            Canvas canvas,
            int page
    ) {

        Paint paint = new Paint(
                Paint.ANTI_ALIAS_FLAG
        );

        paint.setColor(0xFF888888);
        paint.setTextSize(9);

        String label = "PlutoMemo  |  " + page;

        canvas.drawText(
                label,
                MARGIN,
                PAGE_HEIGHT - 18,
                paint
        );
    }
}