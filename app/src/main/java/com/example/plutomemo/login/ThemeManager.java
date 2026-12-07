package com.example.plutomemo.login;

import android.app.Activity;
import android.content.Context;

import com.example.plutomemo.R;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

/**
 * Keeps the chosen theme on the phone (SharedPreferences) so every screen can
 * apply it instantly, and syncs it to the user's Firestore document.
 */
public class ThemeManager {

    public static final String PURPLE = "Pluto Purple";
    public static final String PINK = "Soft Pink";
    public static final String BLUE = "Ocean Blue";
    public static final String MIDNIGHT = "Midnight";

    private static final String PREFS = "pluto_prefs";
    private static final String KEY_THEME = "theme_name";

    public static String getSaved(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_THEME, PURPLE);
    }

    public static void save(Context context, String themeName) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_THEME, themeName).apply();
    }

    /** Call at the very start of onCreate (before super.onCreate). */
    public static void apply(Activity activity) {
        activity.setTheme(styleFor(getSaved(activity)));
    }

    public static int styleFor(String themeName) {
        if (PINK.equals(themeName)) return R.style.Theme_PlutoMemo_Pink;
        if (BLUE.equals(themeName)) return R.style.Theme_PlutoMemo_Blue;
        if (MIDNIGHT.equals(themeName)) return R.style.Theme_PlutoMemo_Midnight;
        return R.style.Theme_PlutoMemo_Purple;
    }

    /** After login: download this account's theme so it follows the user. */
    public static void syncFromCloud(Context context, Runnable onDone) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            onDone.run();
            return;
        }
        FirebaseFirestore.getInstance().collection("users").document(user.getUid())
                .get()
                .addOnCompleteListener(task -> {
                    String name = PURPLE;
                    if (task.isSuccessful() && task.getResult() != null) {
                        String cloud = task.getResult().getString("themeName");
                        if (cloud != null) name = cloud;
                    }
                    save(context, name);
                    onDone.run();
                });
    }

    /** On logout: go back to the default look for the next person. */
    public static void reset(Context context) {
        save(context, PURPLE);
    }
}
