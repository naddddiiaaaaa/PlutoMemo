
package com.example.plutomemo.login;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.widget.ImageView;

import com.example.plutomemo.R;
import com.google.firebase.firestore.Blob;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

public class ProfilePhotoHelper {

    private static final int MAX_IMAGE_SIZE = 450 * 1024;

    // Compress the selected image before saving it to Firestore
    public static byte[] compressImage(Context context, Uri imageUri)
            throws IOException {

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;

        try (InputStream input = context.getContentResolver()
                .openInputStream(imageUri)) {
            BitmapFactory.decodeStream(input, null, options);
        }

        int sampleSize = 1;

        while (options.outWidth / sampleSize > 1024
                || options.outHeight / sampleSize > 1024) {
            sampleSize *= 2;
        }

        options.inJustDecodeBounds = false;
        options.inSampleSize = sampleSize;

        Bitmap bitmap;

        try (InputStream input = context.getContentResolver()
                .openInputStream(imageUri)) {
            bitmap = BitmapFactory.decodeStream(input, null, options);
        }

        if (bitmap == null) {
            throw new IOException("Unable to read selected image.");
        }

        int maxDimension = Math.max(bitmap.getWidth(), bitmap.getHeight());

        if (maxDimension > 512) {
            float scale = 512f / maxDimension;

            Bitmap resized = Bitmap.createScaledBitmap(
                    bitmap,
                    Math.round(bitmap.getWidth() * scale),
                    Math.round(bitmap.getHeight() * scale),
                    true
            );

            bitmap.recycle();
            bitmap = resized;
        }

        ByteArrayOutputStream output = new ByteArrayOutputStream();

        int quality = 80;
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output);

        while (output.size() > MAX_IMAGE_SIZE && quality > 40) {
            output.reset();
            quality -= 10;
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output);
        }

        while (output.size() > MAX_IMAGE_SIZE
                && bitmap.getWidth() > 128
                && bitmap.getHeight() > 128) {

            int newWidth = Math.max(128, bitmap.getWidth() * 3 / 4);
            int newHeight = Math.max(128, bitmap.getHeight() * 3 / 4);

            Bitmap resized = Bitmap.createScaledBitmap(
                    bitmap, newWidth, newHeight, true
            );

            bitmap.recycle();
            bitmap = resized;

            output.reset();
            bitmap.compress(Bitmap.CompressFormat.JPEG, 50, output);
        }

        bitmap.recycle();

        if (output.size() > MAX_IMAGE_SIZE) {
            throw new IOException("Image is too large. Please choose another photo.");
        }

        return output.toByteArray();
    }

    // Save the image in Firestore
    public static void savePhoto(
            FirebaseFirestore db,
            String userId,
            byte[] imageBytes,
            Runnable onSuccess,
            java.util.function.Consumer<Exception> onFailure) {

        db.collection("profilePhotos")
                .document(userId)
                .set(new java.util.HashMap<String, Object>() {{
                    put("imageBytes", Blob.fromBytes(imageBytes));
                    put("updatedAt", FieldValue.serverTimestamp());
                }})
                .addOnSuccessListener(unused -> onSuccess.run())
                .addOnFailureListener(onFailure::accept);
    }

    // Load the user's photo; use placeholder if none exists
    public static void loadPhoto(
            Context context,
            FirebaseFirestore db,
            String userId,
            ImageView imageView) {

        imageView.setImageResource(R.drawable.ic_profile_placeholder);

        db.collection("profilePhotos")
                .document(userId)
                .get()
                .addOnSuccessListener(document -> {

                    if (!document.exists()) {
                        return;
                    }

                    Blob imageBlob = document.getBlob("imageBytes");

                    if (imageBlob == null) {
                        return;
                    }

                    byte[] imageBytes = imageBlob.toBytes();

                    Bitmap bitmap = BitmapFactory.decodeByteArray(
                            imageBytes, 0, imageBytes.length
                    );

                    if (bitmap != null) {
                        imageView.setImageBitmap(bitmap);
                    }
                })
                .addOnFailureListener(e ->
                        imageView.setImageResource(
                                R.drawable.ic_profile_placeholder
                        )
                );
    }
}
