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

public class ProfileActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    private TextView profileUsername;
    private TextView profileEmail;
    private Button logoutButton;
    private String appliedTheme;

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
