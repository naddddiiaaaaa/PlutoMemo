package com.example.plutomemo.login;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.plutomemo.R;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import android.net.Uri;
import android.widget.ImageView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

public class ProfileActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    private TextView profileUsername;
    private TextView profileEmail;
    private Button logoutButton;
    private String appliedTheme;
    private ImageView profileImage;
    private Button changePhotoButton;

    private ActivityResultLauncher<String> imagePickerLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.apply(this);
        super.onCreate(savedInstanceState);
        appliedTheme = ThemeManager.getSaved(this);
        setContentView(R.layout.activity_profile);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        profileUsername = findViewById(R.id.profileUsername);
        profileEmail = findViewById(R.id.profileEmail);
        logoutButton = findViewById(R.id.logoutButton);
        ImageButton backButton = findViewById(R.id.backButton);
        profileImage = findViewById(R.id.profileImage);
        changePhotoButton = findViewById(R.id.changePhotoButton);

        // Open the phone's image picker
        imagePickerLauncher = registerForActivityResult(
                    new ActivityResultContracts.GetContent(),
                    uri -> {
                        if (uri != null) {
                            uploadProfilePhoto(uri);
                        }
                    }
            );

        changePhotoButton.setOnClickListener(v ->
                imagePickerLauncher.launch("image/*")
        );

        backButton.setOnClickListener(v -> finish());
        logoutButton.setOnClickListener(v -> logoutUser());

        loadUserProfile();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (appliedTheme != null && !appliedTheme.equals(ThemeManager.getSaved(this))) {
            recreate();
        }
    }

    private void loadUserProfile() {

        FirebaseUser currentUser = mAuth.getCurrentUser();

        if (currentUser == null) {
            goToLogin();
            return;
        }

        ProfilePhotoHelper.loadPhoto(
                this,
                db,
                currentUser.getUid(),
                profileImage
        );

        // Email comes from Firebase Authentication
        profileEmail.setText(currentUser.getEmail());

        // Username comes from Cloud Firestore
        db.collection("users")
                .document(currentUser.getUid())
                .get()
                .addOnSuccessListener(document -> {
                    String username = document.exists() ? document.getString("username") : null;
                    profileUsername.setText(username != null ? username : "Not available");
                })
                .addOnFailureListener(e -> {
                    profileUsername.setText("Not available");
                    Toast.makeText(this,
                            "Unable to load profile. Check your internet connection.",
                            Toast.LENGTH_LONG).show();
                });
    }

    private void uploadProfilePhoto(Uri imageUri) {

        FirebaseUser currentUser = mAuth.getCurrentUser();

        if (currentUser == null) {
            goToLogin();
            return;
        }

        changePhotoButton.setEnabled(false);
        changePhotoButton.setText("UPLOADING...");

        new Thread(() -> {

            try {

                byte[] imageBytes = ProfilePhotoHelper.compressImage(
                        getApplicationContext(), imageUri
                );

                runOnUiThread(() -> {

                    ProfilePhotoHelper.savePhoto(
                            db,
                            currentUser.getUid(),
                            imageBytes,

                            () -> {
                                profileImage.setImageURI(null);

                                ProfilePhotoHelper.loadPhoto(
                                        this, db,
                                        currentUser.getUid(),
                                        profileImage
                                );

                                changePhotoButton.setEnabled(true);
                                changePhotoButton.setText("CHANGE PHOTO");

                                Toast.makeText(
                                        this,
                                        "Profile photo updated!",
                                        Toast.LENGTH_SHORT
                                ).show();
                            },

                            error -> {
                                changePhotoButton.setEnabled(true);
                                changePhotoButton.setText("CHANGE PHOTO");

                                Toast.makeText(
                                        this,
                                        "Unable to save photo: " + error.getMessage(),
                                        Toast.LENGTH_LONG
                                ).show();
                            }
                    );
                });

            } catch (Exception e) {

                runOnUiThread(() -> {
                    changePhotoButton.setEnabled(true);
                    changePhotoButton.setText("CHANGE PHOTO");

                    Toast.makeText(
                            this,
                            "Unable to process selected photo.",
                            Toast.LENGTH_LONG
                    ).show();
                });
            }

        }).start();
    }

    private void logoutUser() {

        mAuth.signOut();
        ThemeManager.reset(getApplicationContext());   // next person starts with the default theme

        Toast.makeText(this, "Logged out successfully!", Toast.LENGTH_SHORT).show();

        goToLogin();
    }

    private void goToLogin() {

        Intent intent = new Intent(ProfileActivity.this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);

        startActivity(intent);
        finish();
    }
}
