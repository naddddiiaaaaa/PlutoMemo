
package com.example.plutomemo.login;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.example.plutomemo.R;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class ProfileActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    private TextView profileUsername;
    private TextView profileEmail;

    private EditText profileBio;

    private Button logoutButton;
    private Button removePhotoButton;
    private Button saveBioButton;

    private String appliedTheme;

    private ImageView profileImage;
    private ImageButton changePhotoButton;

    private ActivityResultLauncher<String> imagePickerLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        ThemeManager.apply(this);
        super.onCreate(savedInstanceState);

        appliedTheme = ThemeManager.getSaved(this);

        setContentView(R.layout.activity_profile);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        // Bind existing profile components
        profileUsername = findViewById(R.id.profileUsername);
        profileEmail = findViewById(R.id.profileEmail);

        logoutButton = findViewById(R.id.logoutButton);

        ImageButton backButton = findViewById(R.id.backButton);

        // Bind profile photo components
        profileImage = findViewById(R.id.profileImage);
        changePhotoButton = findViewById(R.id.changePhotoButton);
        removePhotoButton = findViewById(R.id.removePhotoButton);

        // Bind bio components
        profileBio = findViewById(R.id.profileBio);
        saveBioButton = findViewById(R.id.saveBioButton);

        // Open phone gallery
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

        removePhotoButton.setOnClickListener(v ->
                removeProfilePhoto()
        );

        saveBioButton.setOnClickListener(v ->
                saveUserBio()
        );

        backButton.setOnClickListener(v -> finish());

        logoutButton.setOnClickListener(v ->
                logoutUser()
        );

        loadUserProfile();
    }

    @Override
    protected void onResume() {

        super.onResume();

        if (appliedTheme != null &&
                !appliedTheme.equals(ThemeManager.getSaved(this))) {
            recreate();
        }
    }

    // Load username, email, bio and profile photo
    private void loadUserProfile() {

        FirebaseUser currentUser = mAuth.getCurrentUser();

        if (currentUser == null) {
            goToLogin();
            return;
        }

        // Email from Firebase Authentication
        profileEmail.setText(currentUser.getEmail());

        // Load profile photo
        ProfilePhotoHelper.loadPhoto(
                this,
                db,
                currentUser.getUid(),
                profileImage
        );

        // Check if user has uploaded a photo
        db.collection("profilePhotos")
                .document(currentUser.getUid())
                .get()
                .addOnSuccessListener(document -> {

                    boolean hasPhoto = document.exists()
                            && document.getBlob("imageBytes") != null;

                    removePhotoButton.setVisibility(
                            hasPhoto ? View.VISIBLE : View.GONE
                    );
                });

        // Load username and bio from Firestore
        db.collection("users")
                .document(currentUser.getUid())
                .get()
                .addOnSuccessListener(document -> {

                    String username = document.exists()
                            ? document.getString("username") : null;

                    String bio = document.exists()
                            ? document.getString("bio") : null;

                    profileUsername.setText(
                            username != null ? username : "Not available"
                    );

                    profileBio.setText(
                            bio != null ? bio : ""
                    );
                })
                .addOnFailureListener(e -> {

                    profileUsername.setText("Not available");

                    Toast.makeText(
                            this,
                            "Unable to load profile. Check your internet connection.",
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    // Upload selected profile photo
    private void uploadProfilePhoto(Uri imageUri) {

        FirebaseUser currentUser = mAuth.getCurrentUser();

        if (currentUser == null) {
            goToLogin();
            return;
        }

        changePhotoButton.setEnabled(false);

        new Thread(() -> {

            try {

                byte[] imageBytes = ProfilePhotoHelper.compressImage(
                        getApplicationContext(),
                        imageUri
                );

                runOnUiThread(() -> {

                    ProfilePhotoHelper.savePhoto(
                            db,
                            currentUser.getUid(),
                            imageBytes,

                            () -> {

                                ProfilePhotoHelper.loadPhoto(
                                        this,
                                        db,
                                        currentUser.getUid(),
                                        profileImage
                                );

                                removePhotoButton.setVisibility(View.VISIBLE);

                                changePhotoButton.setEnabled(true);

                                Toast.makeText(
                                        this,
                                        "Profile photo updated!",
                                        Toast.LENGTH_SHORT
                                ).show();
                            },

                            error -> {

                                changePhotoButton.setEnabled(true);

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

                    Toast.makeText(
                            this,
                            "Unable to process selected photo.",
                            Toast.LENGTH_LONG
                    ).show();
                });
            }

        }).start();
    }

    // Remove uploaded profile photo
    private void removeProfilePhoto() {

        FirebaseUser currentUser = mAuth.getCurrentUser();

        if (currentUser == null) {
            goToLogin();
            return;
        }

        removePhotoButton.setEnabled(false);
        removePhotoButton.setText("REMOVING...");

        db.collection("profilePhotos")
                .document(currentUser.getUid())
                .delete()
                .addOnSuccessListener(unused -> {

                    profileImage.setImageResource(
                            R.drawable.ic_profile_placeholder
                    );

                    removePhotoButton.setVisibility(View.GONE);
                    removePhotoButton.setEnabled(true);
                    removePhotoButton.setText("Remove Photo");

                    Toast.makeText(
                            this,
                            "Profile photo removed successfully!",
                            Toast.LENGTH_SHORT
                    ).show();
                })
                .addOnFailureListener(error -> {

                    removePhotoButton.setEnabled(true);
                    removePhotoButton.setText("Remove Photo");

                    Toast.makeText(
                            this,
                            "Unable to remove photo: " + error.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    // Save bio to Firestore
    private void saveUserBio() {
        FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser == null) { goToLogin(); return; }

        String username = profileUsername.getText().toString().trim();
        String bio = profileBio.getText().toString().trim();

        if (username.isEmpty()) {
            profileUsername.setError("Username can't be empty");
            profileUsername.requestFocus();
            return;
        }

        saveBioButton.setEnabled(false);
        saveBioButton.setText("SAVING...");

        java.util.Map<String, Object> updates = new java.util.HashMap<>();
        updates.put("username", username);
        updates.put("bio", bio);

        db.collection("users")
                .document(currentUser.getUid())
                .update(updates)
                .addOnSuccessListener(unused -> {
                    saveBioButton.setEnabled(true);
                    saveBioButton.setText("SAVE CHANGES");
                    Toast.makeText(this, "Profile updated!", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(error -> {
                    saveBioButton.setEnabled(true);
                    saveBioButton.setText("SAVE CHANGES");
                    Toast.makeText(this, "Unable to save: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    // Logout
    private void logoutUser() {

        mAuth.signOut();

        ThemeManager.reset(getApplicationContext());

        Toast.makeText(
                this,
                "Logged out successfully!",
                Toast.LENGTH_SHORT
        ).show();

        goToLogin();
    }

    private void goToLogin() {

        Intent intent = new Intent(
                ProfileActivity.this,
                LoginActivity.class
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK |
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }
}
