package com.example.plutomemo.login;

import android.util.Log;
import android.os.CancellationSignal;
import android.view.View;
import android.widget.LinearLayout;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.Credential;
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
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.HashMap;
import java.util.Map;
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
    private FirebaseFirestore db;
    private LinearLayout googleButton;
    private CredentialManager credentialManager;
    private static final String TAG = "PlutoGoogleLogin";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.apply(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        emailInput = findViewById(R.id.emailInput);
        passwordInput = findViewById(R.id.passwordInput);
        ImageButton togglePasswordVisibility = findViewById(R.id.togglePasswordVisibility);

        togglePasswordVisibility.setOnClickListener(v -> {
            boolean isHidden = passwordInput.getTransformationMethod() instanceof PasswordTransformationMethod;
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

        db = FirebaseFirestore.getInstance();
        credentialManager = CredentialManager.create(this);
        googleButton = findViewById(R.id.googleButton);
        googleButton.setOnClickListener(v -> signInWithGoogle());

        // Keep the form clear of the status / navigation bars (decorations stay behind them)
        View scroll = findViewById(R.id.loginScroll);
        ViewCompat.setOnApplyWindowInsetsListener(scroll, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        ViewCompat.requestApplyInsets(scroll);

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
        googleButton.setEnabled(!loading);
        googleButton.setAlpha(loading ? 0.6f : 1f);
        loginButton.setText(buttonText);
    }

    // ==========================================
// GOOGLE SIGN-IN
// ==========================================

    private void signInWithGoogle() {

        setLoading(true, "Please wait...");

        GetSignInWithGoogleOption googleOption =
                new GetSignInWithGoogleOption.Builder(getString(R.string.default_web_client_id))
                        .build();

        GetCredentialRequest request = new GetCredentialRequest.Builder()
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
                        setLoading(false, "Log In");

                        Log.e(TAG, "Google Credential Manager error: "
                                + e.getClass().getSimpleName(), e);

                        // User just closed the Google sheet - say nothing
                        if (e instanceof GetCredentialCancellationException) {
                            return;
                        }

                        String message = (e instanceof NoCredentialException)
                                ? "No Google account found on this device. Add one in your phone settings."
                                : "Google sign-in failed. Please try again.";
                        Toast.makeText(LoginActivity.this, message, Toast.LENGTH_LONG).show();
                    }
                });
    }


    private void handleGoogleCredential(Credential credential) {

        Log.d(TAG, "Google credential received.");
        Log.d(TAG, "Credential type: " + credential.getType());

        if (credential instanceof CustomCredential
                && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                .equals(credential.getType())) {

            try {
                GoogleIdTokenCredential googleCredential =
                        GoogleIdTokenCredential.createFrom(credential.getData());

                Log.d(TAG, "Google ID token extracted successfully.");

                firebaseAuthWithGoogle(googleCredential.getIdToken());

            } catch (Exception e) {

                Log.e(TAG, "Failed to extract Google ID token.", e);

                setLoading(false, "Log In");

                Toast.makeText(this,
                        "Unable to process Google account. Please try again.",
                        Toast.LENGTH_LONG).show();
            }

            return;
        }

        Log.e(TAG, "Unsupported Google credential: " + credential.getType());

        setLoading(false, "Log In");

        Toast.makeText(this,
                "Unsupported sign-in type.",
                Toast.LENGTH_LONG).show();
    }


    private void firebaseAuthWithGoogle(String idToken) {

        AuthCredential firebaseCredential = GoogleAuthProvider.getCredential(idToken, null);

        mAuth.signInWithCredential(firebaseCredential)
                .addOnCompleteListener(this, task -> {

                    FirebaseUser user = mAuth.getCurrentUser();

                    if (task.isSuccessful() && user != null) {

                        Log.d(TAG, "Firebase Google authentication successful.");

                        ensureUserDocument(user, () ->
                                ThemeManager.syncFromCloud(
                                        getApplicationContext(),
                                        this::goToDashboard
                                ));

                    } else {

                        Log.e(TAG, "Firebase Google authentication failed.",
                                task.getException());
                        setLoading(false, "Log In");
                        Toast.makeText(this,
                                AuthErrors.friendly(task.getException()),
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    /** Email sign-ups get a Firestore profile in SignUpActivity; Google users need one too. */
    private void ensureUserDocument(FirebaseUser user, Runnable onDone) {

        DocumentReference ref = db.collection("users").document(user.getUid());

        ref.get().addOnCompleteListener(task -> {

            if (!task.isSuccessful() || task.getResult() == null) {
                onDone.run();   // offline etc. - don't overwrite anything
                return;
            }

            boolean exists = task.getResult().exists();
            String savedName = task.getResult().getString("username");

            if (exists && savedName != null && !savedName.isEmpty()) {
                onDone.run();   // returning user, profile already there
                return;
            }

            String name = user.getDisplayName();
            if (name == null || name.trim().isEmpty()) {
                String email = user.getEmail() == null ? "Pluto" : user.getEmail();
                name = email.split("@")[0];
            }
            if (name.length() > 30) {
                name = name.substring(0, 30);   // Edit Profile limits usernames to 30
            }

            Map<String, Object> data = new HashMap<>();
            data.put("username", name);
            data.put("email", user.getEmail());
            if (!exists) {
                data.put("themeName", ThemeManager.PURPLE);
                data.put("createdAt", FieldValue.serverTimestamp());
            }

            ref.set(data, SetOptions.merge()).addOnCompleteListener(t -> onDone.run());
        });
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
