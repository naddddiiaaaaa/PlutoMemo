package com.example.plutomemo.login;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.plutomemo.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;

public class LoginActivity extends AppCompatActivity {

    private EditText emailInput, passwordInput;
    private Button loginButton;
    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.apply(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        emailInput = findViewById(R.id.emailInput);
        passwordInput = findViewById(R.id.passwordInput);
        ImageButton togglePasswordVisibility = findViewById(R.id.togglePasswordVisibility);
        togglePasswordVisibility.setOnClickListener(v -> {
            boolean isHidden = passwordInput.getTransformationMethod()
                    instanceof PasswordTransformationMethod;
            int cursor = passwordInput.getSelectionStart();
            if (isHidden) {
                passwordInput.setTransformationMethod(HideReturnsTransformationMethod.getInstance());
                togglePasswordVisibility.setImageResource(R.drawable.ic_eye_open);
                togglePasswordVisibility.setContentDescription("Hide password");
            } else {
                passwordInput.setTransformationMethod(PasswordTransformationMethod.getInstance());
                togglePasswordVisibility.setImageResource(R.drawable.ic_eye_closed);
                togglePasswordVisibility.setContentDescription("Show password");
            }
            passwordInput.setSelection(Math.max(cursor, 0));
        });
        loginButton = findViewById(R.id.loginButton);

        TextView goToSignup = findViewById(R.id.goToSignup);
        TextView forgotPassword = findViewById(R.id.forgotPassword);

        mAuth = FirebaseAuth.getInstance();

        loginButton.setOnClickListener(v -> loginUser());
        forgotPassword.setOnClickListener(v -> resetPassword());

        // Pressing "Done" on the keyboard logs in
        passwordInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                loginUser();
                return true;
            }
            return false;
        });

        goToSignup.setOnClickListener(v -> {
            startActivity(new Intent(LoginActivity.this, SignUpActivity.class));
            finish();   // replace this screen so Back doesn't bounce between Login and Sign Up
        });
    }

    private void loginUser() {

        String email = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString();

        if (TextUtils.isEmpty(email)) {
            emailInput.setError("Please enter your email");
            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError("Enter a valid email address");
            return;
        }

        if (TextUtils.isEmpty(password)) {
            passwordInput.setError("Please enter your password");
            return;
        }

        setLoading(true, "Logging in...");

        mAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {

                    if (task.isSuccessful()) {
                        // Download this account's saved theme, then open the dashboard
                        ThemeManager.syncFromCloud(getApplicationContext(), this::goToDashboard);
                    } else {
                        setLoading(false, "Log In");
                        Toast.makeText(this,
                                AuthErrors.friendly(task.getException()),
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void goToDashboard() {
        Intent intent = new Intent(LoginActivity.this, DashboardActivity.class);
        // Clear the back stack so Back from the dashboard doesn't return to the welcome/login screens
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void setLoading(boolean loading, String buttonText) {
        loginButton.setEnabled(!loading);
        loginButton.setText(buttonText);
    }

    private void resetPassword() {

        EditText resetEmail = new EditText(this);
        resetEmail.setHint("Enter your registered email");
        resetEmail.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        resetEmail.setText(emailInput.getText().toString().trim());

        // Padding so the box doesn't touch the dialog edges
        FrameLayout container = new FrameLayout(this);
        int pad = (int) (22 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, 0);
        container.addView(resetEmail);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Reset Password")
                .setMessage("Enter your email address to receive a password reset link.")
                .setView(container)
                .setPositiveButton("Send", (dialog, which) -> {

                    String email = resetEmail.getText().toString().trim();

                    if (TextUtils.isEmpty(email)) {
                        Toast.makeText(this, "Please enter your email address.",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                        Toast.makeText(this, "Please enter a valid email address.",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    mAuth.sendPasswordResetEmail(email)
                            .addOnCompleteListener(task -> {
                                // Same wording either way, so we never reveal which emails have accounts
                                if (task.isSuccessful()
                                        || task.getException() instanceof
                                        com.google.firebase.auth.FirebaseAuthInvalidUserException) {
                                    Toast.makeText(this,
                                            "If an account exists for that email, a reset link has been sent. Check your inbox and spam folder.",
                                            Toast.LENGTH_LONG).show();
                                } else {
                                    Toast.makeText(this,
                                            AuthErrors.friendly(task.getException()),
                                            Toast.LENGTH_LONG).show();
                                }
                            });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
