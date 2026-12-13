package com.example.plutomemo.login;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.plutomemo.R;
import com.example.plutomemo.notes.NotesActivity;
import com.example.plutomemo.reminder.ReminderActivity;
import com.example.plutomemo.budget.BudgetActivity;

public final class BottomNavigation {

 public static void bind(Activity a, int selected, boolean rootInsets) {

  int[] ids = {
          R.id.navHome,
          R.id.navNotes,
          R.id.navReminder,
          R.id.navExpense
  };

  Class<?>[] screens = {
          DashboardActivity.class,
          NotesActivity.class,
          ReminderActivity.class,
          BudgetActivity.class
  };

  TypedValue val = new TypedValue();
  a.getTheme().resolveAttribute(R.attr.plutoPrimary, val, true);
  int primary = val.data;

  // Set up navigation items
  for (int i = 0; i < ids.length; i++) {

   final int index = i;

   LinearLayout item = a.findViewById(ids[i]);

   if (item == null) {
    continue;
   }

   if (i == selected) {

    TextView label = (TextView) item.getChildAt(1);

    if (label != null) {
     label.setTextColor(primary);
     label.setTypeface(null, Typeface.BOLD);
    }

    item.setSelected(true);
   }

   item.setOnClickListener(v -> {

    if (index == selected) {
     return;
    }

    Intent intent = new Intent(a, screens[index]);

    intent.addFlags(
            Intent.FLAG_ACTIVITY_CLEAR_TOP
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP
    );

    a.startActivity(intent);

    if (selected != 0) {
     a.finish();
    }
   });
  }

  // Get the actual bottom navigation layout
  View nav = a.findViewById(R.id.bottomNav);

  if (nav == null) {
   android.util.Log.e(
           "BottomNavigation",
           "bottomNav was not found. Check shared_bottom_nav.xml include."
   );
   return;
  }

  android.view.Window window = a.getWindow();

  WindowCompat.setDecorFitsSystemWindows(window, false);

  window.setNavigationBarColor(android.graphics.Color.TRANSPARENT);

  if (android.os.Build.VERSION.SDK_INT >= 29) {
   window.setNavigationBarContrastEnforced(false);
  }

  // Set navigation bar icon appearance based on card colour
  TypedValue card = new TypedValue();

  a.getTheme().resolveAttribute(R.attr.plutoCard, card, true);

  WindowCompat.getInsetsController(window, nav)
          .setAppearanceLightNavigationBars(
                  ColorUtils.calculateLuminance(card.data) > 0.5
          );

  if (rootInsets) {

   final int bottom = nav.getPaddingBottom();

   ViewGroup content = a.findViewById(android.R.id.content);

   if (content == null || content.getChildCount() == 0) {
    return;
   }

   View root = content.getChildAt(0);

   // Dashboard has a shared header. Other screens may not.
   View header = a.findViewById(R.id.sharedAppHeader);

   final int headerTopPadding =
           header != null ? header.getPaddingTop() : 0;

   ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {

    Insets systemInsets = insets.getInsets(
            WindowInsetsCompat.Type.systemBars()
    );

    // Keep the Dashboard header behind the status bar.
    // Other screens retain their normal top inset.
    if (header != null) {

     v.setPadding(
             systemInsets.left,
             0,
             systemInsets.right,
             0
     );

     header.setPadding(
             header.getPaddingLeft(),
             headerTopPadding + systemInsets.top,
             header.getPaddingRight(),
             header.getPaddingBottom()
     );

    } else {

     v.setPadding(
             systemInsets.left,
             systemInsets.top,
             systemInsets.right,
             0
     );
    }

    // Keep bottom navigation above the system navigation area.
    nav.setPadding(
            nav.getPaddingLeft(),
            nav.getPaddingTop(),
            nav.getPaddingRight(),
            bottom + systemInsets.bottom
    );

    return insets;
   });

   ViewCompat.requestApplyInsets(root);

  } else {

   ViewCompat.requestApplyInsets(nav);
  }
 }
}
