package com.example.plutomemo.login;

import android.content.Intent;
import android.os.Bundle;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.text.TextUtils;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.plutomemo.R;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class SignUpActivity extends AppCompatActivity {

    private EditText usernameInput, emailInput;
    private EditText passwordInput, confirmPasswordInput;
    private Button signupButton;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.apply(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_signup);

        usernameInput = findViewById(R.id.usernameInput);
        emailInput = findViewById(R.id.emailInput);
        passwordInput = findViewById(R.id.passwordInput);
        confirmPasswordInput = findViewById(R.id.confirmPasswordInput);

        ImageButton togglePasswordVisibility = findViewById(R.id.togglePasswordVisibility);
        ImageButton toggleConfirmPasswordVisibility = findViewById(R.id.toggleConfirmPasswordVisibility);
        setPasswordToggle(passwordInput, togglePasswordVisibility, "password");
        setPasswordToggle(confirmPasswordInput, toggleConfirmPasswordVisibility, "confirm password");

        signupButton = findViewById(R.id.signupButton);
        TextView goToLogin = findViewById(R.id.goToLogin);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        signupButton.setOnClickListener(v -> registerUser());

        confirmPasswordInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                registerUser();
                return true;
            }
            return false;
        });

        goToLogin.setOnClickListener(v -> {
            startActivity(new Intent(SignUpActivity.this, LoginActivity.class));
            finish();
        });
    }

    private void setPasswordToggle(EditText passwordField, ImageButton toggle, String fieldName) {
        toggle.setOnClickListener(v -> {
            boolean isHidden = passwordField.getTransformationMethod()
                    instanceof PasswordTransformationMethod;
            int cursor = passwordField.getSelectionStart();
            if (isHidden) {
                passwordField.setTransformationMethod(HideReturnsTransformationMethod.getInstance());
                toggle.setImageResource(R.drawable.ic_eye_open);
                toggle.setContentDescription("Hide " + fieldName);
            } else {
                passwordField.setTransformationMethod(PasswordTransformationMethod.getInstance());
                toggle.setImageResource(R.drawable.ic_eye_closed);
                toggle.setContentDescription("Show " + fieldName);
            }
            passwordField.setSelection(Math.max(cursor, 0));
        });
    }

    private void registerUser() {

        String username = usernameInput.getText().toString().trim();
        String email = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString();
        String confirmPassword = confirmPasswordInput.getText().toString();

        if (TextUtils.isEmpty(username) ||
                TextUtils.isEmpty(email) ||
                TextUtils.isEmpty(password) ||
                TextUtils.isEmpty(confirmPassword)) {

            Toast.makeText(this, "Please fill in all fields.", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError("Enter a valid email address");
            return;
        }

        // Password validation
        if (password.length() < 6) {
            passwordInput.setError("Password must be at least 6 characters");
            return;
        }

        if (!password.matches(".*[A-Z].*")) {
            passwordInput.setError("Password must contain at least one uppercase letter");
            return;
        }

        if (!password.matches(".*[0-9].*")) {
            passwordInput.setError("Password must contain at least one number");
            return;
        }

        if (!password.matches(".*[^a-zA-Z0-9].*")) {
            passwordInput.setError("Password must contain at least one special character");
            return;
        }

        if (!password.equals(confirmPassword)) {
            confirmPasswordInput.setError("Passwords do not match");
            return;
        }

        setLoading(true);

        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {

                    if (!task.isSuccessful()) {
                        setLoading(false);
                        Toast.makeText(this,
                                AuthErrors.friendly(task.getException()),
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    String uid = mAuth.getCurrentUser().getUid();

                    Map<String, Object> user = new HashMap<>();
                    user.put("username", username);
                    user.put("email", email);
                    user.put("themeName", ThemeManager.PURPLE);
                    user.put("createdAt", FieldValue.serverTimestamp());

                    ThemeManager.save(getApplicationContext(), ThemeManager.PURPLE);

                    db.collection("users")
                            .document(uid)
                            .set(user)
                            .addOnCompleteListener(saveTask -> {

                                if (saveTask.isSuccessful()) {
                                    Toast.makeText(this, "Account created successfully!",
                                            Toast.LENGTH_SHORT).show();
                                } else {
                                    Toast.makeText(this,
                                            "Account created, but your profile could not be saved.",
                                            Toast.LENGTH_LONG).show();
                                }

                                // Go straight to the dashboard instead of staying on the form
                                Intent intent = new Intent(SignUpActivity.this, DashboardActivity.class);
                                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                        | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                                startActivity(intent);
                                finish();
                            });
                });
    }

    private void setLoading(boolean loading) {
        signupButton.setEnabled(!loading);
        signupButton.setText(loading ? "Creating account..." : "Create Account");
    }
}
