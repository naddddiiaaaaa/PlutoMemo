package com.example.plutomemo.login;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.plutomemo.R;
import com.google.firebase.auth.FirebaseAuth;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        ThemeManager.apply(this);
        super.onCreate(savedInstanceState);

        // Check whether the user is already logged in
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {

            startActivity(new Intent(
                    MainActivity.this,
                    DashboardActivity.class
            ));

            finish();
            return;
        }

        // Show welcome screen if user is not logged in
        WindowCompat.enableEdgeToEdge(getWindow());

        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main), (v, insets) -> {

                    Insets systemBars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    v.setPadding(
                            systemBars.left,
                            systemBars.top,
                            systemBars.right,
                            systemBars.bottom
                    );

                    return insets;
                });

        Button loginButton = findViewById(R.id.welcomeLoginButton);
        Button signupButton = findViewById(R.id.welcomeSignupButton);

        loginButton.setOnClickListener(v ->
                startActivity(new Intent(
                        MainActivity.this,
                        LoginActivity.class
                )));

        signupButton.setOnClickListener(v ->
                startActivity(new Intent(
                        MainActivity.this,
                        SignUpActivity.class
                )));
    }
}
