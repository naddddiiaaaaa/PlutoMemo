package com.example.plutomemo.login;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.widget.*;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.plutomemo.R;
import com.example.plutomemo.notes.NotesActivity;
import com.example.plutomemo.reminder.ReminderActivity;
import com.example.plutomemo.budget.BudgetActivity;
public final class BottomNavigation {
 public static void bind(Activity a, int selected, boolean rootInsets) {
  int[] ids={R.id.navHome,R.id.navNotes,R.id.navReminder,R.id.navExpense};
  Class<?>[] screens={DashboardActivity.class,NotesActivity.class,ReminderActivity.class,BudgetActivity.class};
  TypedValue val=new TypedValue(); a.getTheme().resolveAttribute(R.attr.plutoPrimary,val,true); int primary=val.data;
  for(int i=0;i<ids.length;i++) { final int index=i; LinearLayout item=a.findViewById(ids[i]);
   if(i==selected){ TextView label=(TextView)item.getChildAt(1); label.setTextColor(primary); label.setTypeface(null,Typeface.BOLD); item.setSelected(true); }
   item.setOnClickListener(v->{ if(index==selected)return; Intent intent=new Intent(a,screens[index]); intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP); a.startActivity(intent); if(selected!=0)a.finish(); });
  }
  android.view.View nav=a.findViewById(R.id.bottomNav); android.view.Window window=a.getWindow(); androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window,false); window.setNavigationBarColor(android.graphics.Color.TRANSPARENT); if(android.os.Build.VERSION.SDK_INT>=29) window.setNavigationBarContrastEnforced(false); TypedValue card=new TypedValue(); a.getTheme().resolveAttribute(R.attr.plutoCard,card,true); androidx.core.view.WindowCompat.getInsetsController(window,nav).setAppearanceLightNavigationBars(androidx.core.graphics.ColorUtils.calculateLuminance(card.data)>0.5);
  if(rootInsets){ int bottom=nav.getPaddingBottom(); android.view.View root=((android.view.ViewGroup)a.findViewById(android.R.id.content)).getChildAt(0); ViewCompat.setOnApplyWindowInsetsListener(root,(v,insets)->{ androidx.core.graphics.Insets b=insets.getInsets(WindowInsetsCompat.Type.systemBars()); v.setPadding(b.left,b.top,b.right,0); nav.setPadding(nav.getPaddingLeft(),nav.getPaddingTop(),nav.getPaddingRight(),bottom+b.bottom); return insets; }); ViewCompat.requestApplyInsets(root); }
  else { ViewCompat.requestApplyInsets(nav); }
 }
}