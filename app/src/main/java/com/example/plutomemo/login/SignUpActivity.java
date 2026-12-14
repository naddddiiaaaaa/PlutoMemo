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
import android.widget.LinearLayout;
import androidx.credentials.CredentialManager;
import android.os.CancellationSignal;

import androidx.core.content.ContextCompat;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.credentials.exceptions.NoCredentialException;

import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;

import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.SetOptions;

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
    private LinearLayout googleButton;
    private CredentialManager credentialManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.apply(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_signup);

        usernameInput = findViewById(R.id.usernameInput);
        emailInput = findViewById(R.id.emailInput);
        passwordInput = findViewById(R.id.passwordInput);
        confirmPasswordInput = findViewById(R.id.confirmPasswordInput);
        credentialManager = CredentialManager.create(this);

        googleButton = findViewById(R.id.googleButton);
        googleButton.setOnClickListener(v -> signInWithGoogle());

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

                    final String finalUsername = username;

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


    private void signInWithGoogle() {

        setLoading(true);

        GetSignInWithGoogleOption googleOption =
                new GetSignInWithGoogleOption.Builder(
                        getString(R.string.default_web_client_id)
                ).build();

        GetCredentialRequest request =
                new GetCredentialRequest.Builder()
                        .addCredentialOption(googleOption)
                        .build();

        credentialManager.getCredentialAsync(
                this,
                request,
                new CancellationSignal(),
                ContextCompat.getMainExecutor(this),

                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {

                    @Override
                    public void onResult(GetCredentialResponse result) {
                        handleGoogleCredential(result.getCredential());
                    }

                    @Override
                    public void onError(GetCredentialException e) {

                        setLoading(false);

                        if (e instanceof GetCredentialCancellationException) {
                            return;
                        }

                        String message = (e instanceof NoCredentialException)
                                ? "No Google account found on this device."
                                : "Google sign-in failed. Please try again.";

                        Toast.makeText(
                                SignUpActivity.this,
                                message,
                                Toast.LENGTH_LONG
                        ).show();
                    }
                }
        );
    }

    private void handleGoogleCredential(Credential credential) {

        if (credential instanceof CustomCredential
                && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                .equals(credential.getType())) {

            GoogleIdTokenCredential googleCredential =
                    GoogleIdTokenCredential.createFrom(credential.getData());

            firebaseAuthWithGoogle(googleCredential.getIdToken());
            return;
        }

        setLoading(false);

        Toast.makeText(
                this,
                "Unsupported sign-in type.",
                Toast.LENGTH_LONG
        ).show();
    }

    private void firebaseAuthWithGoogle(String idToken) {

        AuthCredential firebaseCredential =
                GoogleAuthProvider.getCredential(idToken, null);

        mAuth.signInWithCredential(firebaseCredential)
                .addOnCompleteListener(this, task -> {

                    FirebaseUser user = mAuth.getCurrentUser();

                    if (task.isSuccessful() && user != null) {

                        ensureGoogleUserDocument(user);

                    } else {

                        setLoading(false);

                        Toast.makeText(
                                this,
                                AuthErrors.friendly(task.getException()),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                });
    }


    private void ensureGoogleUserDocument(FirebaseUser user) {

        String uid = user.getUid();

        String email = user.getEmail();

        String username = user.getDisplayName();

        // Use the email prefix if Google does not provide a display name.
        if (TextUtils.isEmpty(username)) {
            username = email != null && email.contains("@")
                    ? email.substring(0, email.indexOf("@"))
                    : "User";
        }

        final String finalUsername = username;

        Map<String, Object> userData = new HashMap<>();

        db.collection("users")
                .document(uid)
                .get()
                .addOnSuccessListener(snapshot -> {

                    boolean isNewGoogleUser = !snapshot.exists();
                    if (!snapshot.exists()) {

                        // New Google user
                        userData.put("username", finalUsername);
                        userData.put("email", email);
                        userData.put("themeName", ThemeManager.PURPLE);
                        userData.put("createdAt", FieldValue.serverTimestamp());

                        ThemeManager.save(
                                getApplicationContext(),
                                ThemeManager.PURPLE
                        );

                    } else {

                        // Existing Google user: preserve their profile and theme.
                        if (TextUtils.isEmpty(snapshot.getString("username"))) {
                            userData.put("username", finalUsername);
                        }

                        if (email != null) {
                            userData.put("email", email);
                        }

                        if (TextUtils.isEmpty(snapshot.getString("themeName"))) {
                            userData.put("themeName", ThemeManager.PURPLE);
                        }
                    }

                    if (userData.isEmpty()) {
                        goToDashboard();
                        return;
                    }

                    db.collection("users")
                            .document(uid)
                            .set(userData, SetOptions.merge())
                            .addOnCompleteListener(saveTask -> {

                                if (!saveTask.isSuccessful()) {

                                    Toast.makeText(
                                            this,
                                            "Account created, but your profile could not be saved.",
                                            Toast.LENGTH_LONG
                                    ).show();

                                } else if (isNewGoogleUser) {

                                    Toast.makeText(
                                            this,
                                            "Account created successfully!",
                                            Toast.LENGTH_SHORT
                                    ).show();
                                }

                                goToDashboard();
                            });

                })
                .addOnFailureListener(e -> {

                    Toast.makeText(
                            this,
                            "Signed in, but unable to retrieve your profile.",
                            Toast.LENGTH_LONG
                    ).show();

                    goToDashboard();
                });
    }

    private void goToDashboard() {

        ThemeManager.syncFromCloud(
                getApplicationContext(),
                () -> {

                    Intent intent = new Intent(
                            SignUpActivity.this,
                            DashboardActivity.class
                    );

                    intent.setFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK |
                                    Intent.FLAG_ACTIVITY_CLEAR_TASK
                    );

                    startActivity(intent);
                    finish();
                }
        );
    }



    private void setLoading(boolean loading) {
        signupButton.setEnabled(!loading);
        googleButton.setEnabled(!loading);

        googleButton.setAlpha(loading ? 0.5f : 1.0f);

        signupButton.setText(
                loading ? "Please wait..." : "Create Account"
        );
    }
}
