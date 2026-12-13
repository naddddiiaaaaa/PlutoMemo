package com.example.plutomemo.login;

import android.os.Bundle;
import android.view.View;
import android.widget.RadioGroup;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.plutomemo.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.HashMap;
import java.util.Map;

public class ThemeActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private RadioGroup themeRadioGroup;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.apply(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_theme);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        // Keep content clear of the status / navigation bars
        View root = findViewById(R.id.themeRoot);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(root);

        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        themeRadioGroup = findViewById(R.id.themeRadioGroup);

        themeRadioGroup.check(radioIdFor(ThemeManager.getSaved(this)));

        themeRadioGroup.setOnCheckedChangeListener((group, checkedId) -> {
            String selectedTheme = themeNameFor(checkedId);
            if (selectedTheme == null || selectedTheme.equals(ThemeManager.getSaved(this))) {
                return;
            }
            ThemeManager.save(this, selectedTheme);
            saveThemeToCloud(selectedTheme);
            recreate();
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
        if (ThemeManager.MINT.equals(themeName)) return R.id.themeMint;
        if (ThemeManager.TEAL.equals(themeName)) return R.id.themeTeal;
        if (ThemeManager.BERRY.equals(themeName)) return R.id.themeBerry;
        if (ThemeManager.SUNSET.equals(themeName)) return R.id.themeSunset;
        if (ThemeManager.GOLD.equals(themeName)) return R.id.themeGold;
        if (ThemeManager.LATTE.equals(themeName)) return R.id.themeLatte;
        if (ThemeManager.FOREST.equals(themeName)) return R.id.themeForest;
        if (ThemeManager.OCEAN.equals(themeName)) return R.id.themeOcean;
        if (ThemeManager.GRAPHITE.equals(themeName)) return R.id.themeGraphite;
        return R.id.themePurple;
    }

    private String themeNameFor(int radioId) {
        if (radioId == R.id.themePurple) return ThemeManager.PURPLE;
        if (radioId == R.id.themePink) return ThemeManager.PINK;
        if (radioId == R.id.themeBlue) return ThemeManager.BLUE;
        if (radioId == R.id.themeMidnight) return ThemeManager.MIDNIGHT;
        if (radioId == R.id.themeMint) return ThemeManager.MINT;
        if (radioId == R.id.themeTeal) return ThemeManager.TEAL;
        if (radioId == R.id.themeBerry) return ThemeManager.BERRY;
        if (radioId == R.id.themeSunset) return ThemeManager.SUNSET;
        if (radioId == R.id.themeGold) return ThemeManager.GOLD;
        if (radioId == R.id.themeLatte) return ThemeManager.LATTE;
        if (radioId == R.id.themeForest) return ThemeManager.FOREST;
        if (radioId == R.id.themeOcean) return ThemeManager.OCEAN;
        if (radioId == R.id.themeGraphite) return ThemeManager.GRAPHITE;
        return null;
    }
}
