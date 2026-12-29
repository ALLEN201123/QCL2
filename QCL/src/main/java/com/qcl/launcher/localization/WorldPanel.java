package com.qcl.launcher.localization;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputFilter;
import android.text.TextUtils;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import android.text.format.Formatter;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import com.qcl.launcher.R;
import java.util.List;
import java.util.function.BiConsumer;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static com.qcl.launcher.launcher.q2.Sheet.*;

/** Online lists are replaced with a local, cancellable phone dialog. No game coordinates or touch events. */
final class WorldPanel {
    private static final int DANGER=0xffffba96;
    private static final int PAGE=20;
    private final Activity a;
    private final WorldStore store;
    private final List<WorldStore.Entry> current,history;
    private final SimpleDateFormat date=new SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.ROOT);
    private final boolean saving;
    private final BiConsumer<WorldStore.Entry,String> submit;
    private final Runnable cancel;
    private final Dialog window;
    private final LinearLayout body,footer;
    private final ScrollView scroll;
    private final TextView title,error;
    private EditText input;
    private boolean closed,busy,detail,backups;
    private int page,index,returnPage;
    WorldPanel(Activity activity,WorldStore store,boolean saving,List<WorldStore.Entry> entries,
            BiConsumer<WorldStore.Entry,String> submit,Runnable cancel){
        this.a=activity;this.store=store;this.saving=saving;
        // WorldStore supplies current saves first, then backups, each newest first.
        int cut=entries.size();
        while(cut>0&&entries.get(cut-1).historical)cut--;
        current=entries.subList(0,cut);
        history=entries.subList(cut,entries.size());
        this.submit=submit;this.cancel=cancel;
        window=new Dialog(a){
            @Override public void onBackPressed(){back();}
        };
        window.requestWindowFeature(Window.FEATURE_NO_TITLE);
        window.setCanceledOnTouchOutside(false);
        window.setOnCancelListener(d->{if(!closed&&!busy){closed=true;cancel.run();}});
        LinearLayout panel=column();panel.setBackgroundResource(R.drawable.q2_tile);
        panel.setPadding(dp(16),dp(8),dp(16),dp(9));
        LinearLayout top=row();
        top.addView(icon(saving?R.drawable.q2_zh_save:R.drawable.q2_folder,ACCENT),dp(25),dp(25));
        title=text("",18,INK,true);title.setPadding(dp(10),0,dp(6),0);
        title.setSingleLine();title.setEllipsize(TextUtils.TruncateAt.END);
        top.addView(title,flex());
        TextView badge=text(store.id,12,ACCENT,false);
        badge.setMaxLines(1);badge.setEllipsize(TextUtils.TruncateAt.MIDDLE);badge.setMaxWidth(dp(145));
        badge.setPadding(dp(9),dp(5),dp(9),dp(5));badge.setBackground(round(0x245eeaca));
        top.addView(badge,WRAP_CONTENT,WRAP_CONTENT);top.setMinimumHeight(dp(42));
        panel.addView(top,MATCH_PARENT,WRAP_CONTENT);
        View rule=new View(a);rule.setBackgroundColor(0x2cacdfdf);panel.addView(rule,MATCH_PARENT,1);
        body=column();body.setPadding(0,dp(3),0,0);
        scroll=new ScrollView(a);scroll.addView(body,new ScrollView.LayoutParams(MATCH_PARENT,WRAP_CONTENT));
        scroll.setVerticalScrollBarEnabled(true);
        panel.addView(scroll,new LinearLayout.LayoutParams(MATCH_PARENT,0,1f));
        error=text("",13,DANGER,false);error.setVisibility(View.GONE);
        error.setPadding(dp(4),dp(5),0,dp(3));error.setMaxLines(3);
        panel.addView(error,MATCH_PARENT,WRAP_CONTENT);
        footer=row();footer.setPadding(0,dp(4),0,0);footer.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        panel.addView(footer,MATCH_PARENT,WRAP_CONTENT);
        window.setContentView(panel);
        listing();
    }
    private int dp(int value){return Math.round(value*a.getResources().getDisplayMetrics().density);}
    private String s(int res){return a.getString(res);}
    private LinearLayout.LayoutParams flex(){return new LinearLayout.LayoutParams(0,WRAP_CONTENT,1f);}
    private LinearLayout row(){LinearLayout v=new LinearLayout(a);v.setGravity(Gravity.CENTER_VERTICAL);v.setBaselineAligned(false);return v;}
    private LinearLayout column(){LinearLayout v=new LinearLayout(a);v.setOrientation(LinearLayout.VERTICAL);return v;}
    private ImageView icon(int res,int ink){
        ImageView v=new ImageView(a);v.setImageResource(res);v.setColorFilter(ink);
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);return v;
    }
    private TextView text(CharSequence value,int size,int ink,boolean strong){
        TextView v=new TextView(a);v.setText(value);v.setTextSize(size);v.setTextColor(ink);
        if(strong)v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setLineSpacing(dp(2),1f);return v;
    }
    private GradientDrawable round(int color){
        GradientDrawable r=new GradientDrawable();r.setColor(color);r.setCornerRadius(dp(10));return r;
    }
    private TextView hint(CharSequence value,int ink){
        TextView v=text(value,13,ink,false);v.setPadding(dp(4),dp(4),dp(4),dp(4));body.addView(v,MATCH_PARENT,WRAP_CONTENT);return v;
    }
    private void ready(View v,Runnable action){
        v.setMinimumHeight(dp(48));v.setFocusable(true);v.setClickable(true);
        v.setOnClickListener(x->{if(!busy&&!closed)action.run();});
    }
    private void button(int res,boolean main,Runnable action){
        TextView v=text(s(res),14,main?0xff072a31:INK,main);
        v.setPadding(dp(14),dp(6),dp(14),dp(6));v.setGravity(Gravity.CENTER);v.setMaxLines(2);
        v.setBackgroundResource(main?R.drawable.q2_launch:R.drawable.q2_tab);
        ready(v,action);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(WRAP_CONTENT,WRAP_CONTENT);
        lp.leftMargin=dp(6);footer.addView(v,lp);
    }
    private void reset(int heading,boolean picked){
        detail=picked;title.setText(heading);
        error.setVisibility(View.GONE);body.removeAllViews();footer.removeAllViews();
        scroll.scrollTo(0,0);input=null;
    }
    private String info(WorldStore.Entry e){
        return date.format(new Date(e.modified))+"  ·  "+Formatter.formatShortFileSize(a,e.bytes);
    }
    private void listing(){
        reset(backups?R.string.q2_w_history:saving?R.string.q2_w_save:R.string.q2_w_load,false);
        index=0;
        List<WorldStore.Entry> entries=backups?history:current;
        if(entries.isEmpty()){
            hint(s(saving?R.string.q2_w_first:R.string.q2_w_empty),INK).setTextSize(16);
            hint(a.getString(R.string.q2_w_location,store.ext),SUB);
        }else{
            int start=page*PAGE,end=Math.min(entries.size(),start+PAGE);
            int description=backups?R.string.q2_w_history_count:saving?R.string.q2_w_save_count:R.string.q2_w_count;
            hint(a.getString(description,entries.size()),SUB);
            for(int i=start;i<end;i++)entry(entries.get(i));
            if(page>0)button(R.string.q2_w_prev,false,()->{page--;listing();});
            if(end<entries.size())button(R.string.q2_w_next,false,()->{page++;listing();});
        }
        button(backups?R.string.q2_w_back:R.string.q2_cancel,false,this::back);
        if(saving)button(R.string.q2_w_new,true,()->confirm(null));
        else if(!backups&&!history.isEmpty())button(R.string.q2_w_history,true,()->{
            backups=true;returnPage=page;page=0;listing();
        });
    }
    private void entry(WorldStore.Entry e){
        LinearLayout v=row();v.setBackgroundResource(R.drawable.q2_tab);
        v.setPadding(dp(6),dp(3),dp(8),dp(3));
        FrameLayout badge=new FrameLayout(a);badge.setBackground(round(index++%2==0?0x2453dbb5:0x274eb7ed));
        FrameLayout.LayoutParams size=new FrameLayout.LayoutParams(dp(22),dp(22),Gravity.CENTER);
        badge.addView(icon(e.historical?R.drawable.q2_zh_history:R.drawable.q2_stack,e.historical?DANGER:ACCENT),size);
        v.addView(badge,dp(38),dp(38));
        LinearLayout copy=column();copy.setPadding(dp(12),0,dp(9),0);
        TextView name=text(e.title(),15,INK,true);name.setSingleLine();name.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        TextView meta=text(info(e),12,SUB,false);meta.setMaxLines(2);
        copy.addView(name,MATCH_PARENT,WRAP_CONTENT);copy.addView(meta,MATCH_PARENT,WRAP_CONTENT);
        v.addView(copy,flex());v.addView(icon(R.drawable.q2_chevron,SUB),dp(17),dp(17));
        v.setContentDescription(a.getString(saving?R.string.q2_w_replace_name:R.string.q2_w_load_name,e.title())+", "+info(e));
        ready(v,()->confirm(e));body.addView(v,MATCH_PARENT,WRAP_CONTENT);
    }
    private void confirm(WorldStore.Entry e){
        reset(e==null?R.string.q2_w_new:saving?R.string.q2_w_replace:R.string.q2_w_load,true);
        if(e==null){
            hint(s(R.string.q2_w_name),SUB);
            input=new EditText(a);input.setSingleLine(true);
            input.setBackground(round(0x261d807f));input.setPadding(dp(12),dp(9),dp(12),dp(9));
            input.setTextColor(INK);input.setHintTextColor(SUB);input.setTextSize(17);
            input.setHint(R.string.q2_w_example);input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(96)});
            input.setImeOptions(EditorInfo.IME_ACTION_DONE|EditorInfo.IME_FLAG_NO_EXTRACT_UI);
            input.setOnEditorActionListener((v,id,k)->{if(id==EditorInfo.IME_ACTION_DONE){hideKeys();return true;}return false;});
            body.addView(input,MATCH_PARENT,WRAP_CONTENT);
            hint(a.getString(R.string.q2_w_extension,store.ext),SUB);
        }else{
            TextView name=hint(e.title(),INK);name.setTextSize(20);name.setTypeface(Typeface.DEFAULT_BOLD);
            name.setTextIsSelectable(true);
            hint(info(e),SUB);
            if(e.historical)hint(s(R.string.q2_w_history),ACCENT);
            hint(s(saving?R.string.q2_w_overwrite:R.string.q2_w_replace_live),saving?DANGER:ACCENT);
            if(!saving&&store.indev)hint(s(R.string.q2_w_compatible),SUB);
        }
        button(R.string.q2_w_back,false,this::back);
        button(saving?R.string.q2_w_commit:R.string.q2_w_open,true,()->{
            String name=input==null?null:input.getText().toString();
            if(e==null&&(name==null||name.trim().isEmpty())){error(R.string.q2_w_bad_name);return;}
            hideKeys();busy=true;window.setCancelable(false);error.setVisibility(View.GONE);
            submit.accept(e,name);
        });
    }
    private void hideKeys(){
        if(input!=null){
            InputMethodManager ime=(InputMethodManager)a.getSystemService(Activity.INPUT_METHOD_SERVICE);
            if(ime!=null)ime.hideSoftInputFromWindow(input.getWindowToken(),0);
        }
    }
    void error(int res){
        if(closed)return;
        busy=false;window.setCancelable(true);error.setText(res);error.setVisibility(View.VISIBLE);
    }
    private void back(){
        if(busy||closed)return;
        hideKeys();
        if(detail)listing();
        else if(backups){backups=false;page=returnPage;listing();}
        else{close();cancel.run();}
    }
    void show(){
        if(!alive(a)){cancel.run();return;}
        window.show();
        Window w=window.getWindow();if(w==null)return;
        View screen=a.getWindow().getDecorView();
        int width=screen.getWidth(),height=screen.getHeight();
        if(width<=0)width=a.getResources().getDisplayMetrics().widthPixels;
        if(height<=0)height=a.getResources().getDisplayMetrics().heightPixels;
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setDimAmount(.55f);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        w.setLayout(Math.min(dp(552),Math.max(dp(240),width-dp(24))),Math.min(dp(424),Math.max(dp(174),height-dp(22))));
    }
    void close(){closed=true;hideKeys();window.dismiss();}
}
