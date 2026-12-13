package com.example.plutomemo.login;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.plutomemo.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class SettingsActivity extends AppCompatActivity {

    private String appliedTheme;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.apply(this);
        super.onCreate(savedInstanceState);
        appliedTheme = ThemeManager.getSaved(this);
        setContentView(R.layout.activity_settings);

        View root = findViewById(R.id.settingsScrollView);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(root);

        ImageButton backButton = findViewById(R.id.backButton);
        LinearLayout accountCard = findViewById(R.id.accountCard);
        LinearLayout appearanceCard = findViewById(R.id.appearanceCard);
        LinearLayout notificationsCard = findViewById(R.id.notificationsCard);
        LinearLayout aboutCard = findViewById(R.id.aboutCard);
        TextView currentThemeName = findViewById(R.id.currentThemeName);

        backButton.setOnClickListener(v -> finish());
        currentThemeName.setText(appliedTheme);

        accountCard.setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));
        appearanceCard.setOnClickListener(v ->
                startActivity(new Intent(this, ThemeActivity.class)));
        notificationsCard.setOnClickListener(v ->
                startActivity(new Intent(this, NotificationPreferencesActivity.class)));
        aboutCard.setOnClickListener(v -> showAboutDialog());
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Theme changed on the Theme page -> repaint this screen
        if (appliedTheme != null && !appliedTheme.equals(ThemeManager.getSaved(this))) {
            recreate();
        }
    }

    private void showAboutDialog() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("About PlutoMemo")
                .setMessage("PlutoMemo v1.0\n\nA personal organisation and finance management app.\n\nCSC557 Mobile Programming - PLATO Studio")
                .setPositiveButton("OK", null)
                .show();
    }
}