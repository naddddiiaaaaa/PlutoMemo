package com.example.plutomemo.login;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.plutomemo.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.HashMap;
import java.util.Map;

public class SettingsActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private RadioGroup themeRadioGroup;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Apply the saved theme BEFORE the layout is created
        ThemeManager.apply(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        ImageButton backButton = findViewById(R.id.backButton);
        themeRadioGroup = findViewById(R.id.themeRadioGroup);
        LinearLayout accountCard = findViewById(R.id.accountCard);
        LinearLayout notificationsCard = findViewById(R.id.notificationsCard);
        LinearLayout aboutCard = findViewById(R.id.aboutCard);

        backButton.setOnClickListener(v -> finish());

        // Make the cards do something
        accountCard.setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));
        notificationsCard.setOnClickListener(v ->
                Toast.makeText(this, "Notification settings coming soon!",
                        Toast.LENGTH_SHORT).show());
        aboutCard.setOnClickListener(v -> showAboutDialog());

        // 1) Tick the saved theme FIRST (no listener yet, so no accidental save / toast)
        themeRadioGroup.check(radioIdFor(ThemeManager.getSaved(this)));

        // 2) Only now start listening for the user's own choices
        themeRadioGroup.setOnCheckedChangeListener((group, checkedId) -> {

            String selectedTheme = themeNameFor(checkedId);

            if (selectedTheme == null || selectedTheme.equals(ThemeManager.getSaved(this))) {
                return;
            }

            ThemeManager.save(this, selectedTheme);   // instant, works offline
            saveThemeToCloud(selectedTheme);          // so it follows the account
            recreate();                               // repaint this screen in the new theme
        });
    }

    private void saveThemeToCloud(String themeName) {

        if (mAuth.getCurrentUser() == null) {
            return;
        }

        Map<String, Object> themeData = new HashMap<>();
        themeData.put("themeName", themeName);

        db.collection("users")
                .document(mAuth.getCurrentUser().getUid())
                .set(themeData, SetOptions.merge())
                .addOnFailureListener(e ->
                        Toast.makeText(getApplicationContext(),
                                "Theme saved on this phone, but could not sync online.",
                                Toast.LENGTH_SHORT).show());
    }

    private void showAboutDialog() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("About PlutoMemo")
                .setMessage("PlutoMemo v1.0\n\nA personal organisation and finance management app.\n\nCSC557 Mobile Programming - PLATO Studio")
                .setPositiveButton("OK", null)
                .show();
    }

    private int radioIdFor(String themeName) {
        if (ThemeManager.PINK.equals(themeName)) return R.id.themePink;
        if (ThemeManager.BLUE.equals(themeName)) return R.id.themeBlue;
        if (ThemeManager.MIDNIGHT.equals(themeName)) return R.id.themeMidnight;
        return R.id.themePurple;
    }

    private String themeNameFor(int radioId) {
        if (radioId == R.id.themePurple) return ThemeManager.PURPLE;
        if (radioId == R.id.themePink) return ThemeManager.PINK;
        if (radioId == R.id.themeBlue) return ThemeManager.BLUE;
        if (radioId == R.id.themeMidnight) return ThemeManager.MIDNIGHT;
        return null;
    }
}
