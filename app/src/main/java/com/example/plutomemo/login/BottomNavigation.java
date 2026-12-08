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
   if(i==selected){ ((ImageView)item.getChildAt(0)).setImageTintList(ColorStateList.valueOf(primary)); TextView label=(TextView)item.getChildAt(1); label.setTextColor(primary); label.setTypeface(null,Typeface.BOLD); item.setSelected(true); }
   item.setOnClickListener(v->{ if(index==selected)return; Intent intent=new Intent(a,screens[index]); intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP); a.startActivity(intent); if(selected!=0)a.finish(); });
  }
  if(rootInsets){ android.view.View root=((android.view.ViewGroup)a.findViewById(android.R.id.content)).getChildAt(0); ViewCompat.setOnApplyWindowInsetsListener(root,(v,insets)->{ androidx.core.graphics.Insets b=insets.getInsets(WindowInsetsCompat.Type.systemBars()); v.setPadding(b.left,b.top,b.right,b.bottom); return insets; }); ViewCompat.requestApplyInsets(root); }
 }
}