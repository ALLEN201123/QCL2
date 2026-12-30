package com.qcl.launcher.launcher.q2;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.*;
import com.qcl.launcher.R;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** A single bounded, scrollable surface for landscape tools, including enlarged text. */
public final class Sheet {
    public static final int INK=0xfff3fafa, SUB=0xffb8d0d2, ACCENT=0xff99f4d1;
    public final Activity a;
    public final Dialog dialog;
    final LinearLayout body,head,buttons;
    final ScrollView scroll;
    final ImageButton close;
    public static boolean alive(Activity a) {return !a.isFinishing() && !a.isDestroyed();}
    public int dp(int v) {return Math.round(a.getResources().getDisplayMetrics().density*v);}
    public Sheet(Activity activity,int title) {this(activity,activity.getString(title));}
    public Sheet(Activity activity,String title) {
        a=activity;
        dialog=new Dialog(a);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout frame=column();
        frame.setBackgroundResource(R.drawable.flow_ink_sheet);
        frame.setPadding(dp(14),dp(9),dp(14),dp(12));
        head=row();
        ImageView mark=icon(R.drawable.q2_mark);
        mark.clearColorFilter();
        head.addView(mark,dp(31),dp(31));
        TextView h=text(title,18,INK);
        h.setPadding(dp(9),0,0,0);
        h.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        h.setSingleLine();h.setEllipsize(TextUtils.TruncateAt.END);
        head.addView(h,new LinearLayout.LayoutParams(0,-2,1));
        close=new ImageButton(a);close.setBackgroundResource(R.drawable.q2_tab);
        close.setImageResource(R.drawable.qcl_line_cross);close.setColorFilter(INK);
        close.setContentDescription(a.getString(R.string.q2_close));
        close.setOnClickListener(v->dialog.cancel());
        head.addView(close,dp(46),dp(46));
        frame.addView(head,-1,dp(48));
        View rule=new View(a);rule.setBackgroundColor(0x32c9e4e5);frame.addView(rule,-1,1);
        body=column();body.setPadding(0,dp(7),0,dp(5));
        scroll=new ScrollView(a);scroll.addView(body,new ScrollView.LayoutParams(-1,-2));
        frame.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        buttons=row();buttons.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        frame.addView(buttons,-1,-2);
        dialog.setContentView(frame);
        com.qcl.launcher.utils.ui.LiquidGlass.attach(a,frame);
    }
    LinearLayout column(){
        LinearLayout v=new LinearLayout(a);v.setOrientation(LinearLayout.VERTICAL);return v;
    }
    LinearLayout row(){
        LinearLayout v=new LinearLayout(a);v.setGravity(Gravity.CENTER_VERTICAL);
        v.setBaselineAligned(false);return v;
    }
    ImageView icon(int id){
        ImageView i=new ImageView(a);i.setImageResource(id);i.setColorFilter(ACCENT);
        i.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);return i;
    }
    TextView text(CharSequence s,int size,int color){
        TextView v=new TextView(a);v.setText(s);v.setTextColor(color);v.setTextSize(size);
        v.setLineSpacing(dp(2),1f);return v;
    }
    public TextView label(CharSequence value){
        TextView t=text(value,14,SUB);t.setPadding(dp(5),dp(6),dp(5),dp(6));
        body.addView(t,-1,-2);return t;
    }
    public TextView label(int id){return label(a.getText(id));}
    TextView section(CharSequence value) {
        TextView t=label(value);t.setTextColor(ACCENT);t.setTextSize(13);t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);return t;
    }
    public void action(int label,Runnable onClick) {
        TextView v=text(a.getText(label),14,0xff092b33);v.setGravity(Gravity.CENTER);
        v.setPadding(dp(17),dp(6),dp(17),dp(6));v.setMinHeight(dp(45));v.setMaxLines(2);
        v.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);v.setFocusable(true);
        v.setBackgroundResource(R.drawable.q2_launch);
        v.setOnClickListener(b->onClick.run());
        buttons.addView(v,new LinearLayout.LayoutParams(-2,-2));
    }
    public LinearLayout item(int id,CharSequence caption,Runnable run) {
        LinearLayout v=row();v.setMinimumHeight(dp(54));v.setPadding(dp(8),dp(5),dp(8),dp(5));
        v.setBackgroundResource(R.drawable.flow_ink_item);
        ImageView glyph = icon(id);
        glyph.setBackgroundResource(R.drawable.flow_ink_plate);
        glyph.setPadding(dp(7),dp(7),dp(7),dp(7));
        v.addView(glyph,dp(34),dp(34));
        TextView t=text(caption,14,INK);t.setPadding(dp(11),0,dp(5),0);t.setMaxLines(2);t.setEllipsize(TextUtils.TruncateAt.END);
        v.addView(t,new LinearLayout.LayoutParams(0,-2,1));v.setFocusable(true);
        v.addView(icon(R.drawable.q2_chevron),dp(16),dp(16));
        v.setOnClickListener(b->{dialog.dismiss();run.run();});
        LinearLayout.LayoutParams row = new LinearLayout.LayoutParams(-1,-2);
        row.topMargin=dp(4);
        body.addView(v,row);return v;
    }
    public void show(){
        if(!alive(a))return;
        dialog.show();
        Window w=dialog.getWindow();
        if(w==null)return;
        View root=a.getWindow().getDecorView();
        int width=root.getWidth(),height=root.getHeight();
        if(width<=0)width=a.getResources().getDisplayMetrics().widthPixels;
        if(height<=0)height=a.getResources().getDisplayMetrics().heightPixels;
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setLayout(Math.min(dp(542),Math.max(dp(235),width-dp(34))),
                Math.min(dp(402),Math.max(dp(174),height-dp(28))));
    }
    public static void notice(Activity a,int title,CharSequence text) {
        if(!alive(a))return;
        new android.app.AlertDialog.Builder(a).setTitle(title).setMessage(text)
                .setPositiveButton(android.R.string.ok,null).show();
    }
    public static <T> void load(Activity a,int title,Callable<T> action,Consumer<T> done,int failure) {
        if (!alive(a))return;
        android.app.AlertDialog wait=new android.app.AlertDialog.Builder(a)
                .setTitle(title).setMessage(R.string.q2_wait).setNegativeButton(R.string.q2_cancel,null).create();
        Thread t=new Thread(()->{
            try {
                T result=action.call();
                a.runOnUiThread(()->{
                    if (!alive(a) || !wait.isShowing())return;
                    wait.dismiss();done.accept(result);
                });
            } catch(Exception ex) {
                a.runOnUiThread(()->{
                    if(!alive(a) || !wait.isShowing())return;
                    wait.dismiss();notice(a,title,a.getString(failure));
                });
            }
        },"qcl2-files");
        wait.setOnDismissListener(d->t.interrupt());
        wait.show();t.start();
    }
}
