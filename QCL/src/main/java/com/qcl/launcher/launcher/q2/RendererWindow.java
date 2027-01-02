package com.qcl.launcher.launcher.q2;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.qcl.launcher.R;
import com.qcl.launcher.launcher.launch.RendererCompat;
import com.qcl.launcher.utils.ui.LiquidGlass;

import static com.qcl.launcher.launcher.q2.RendererArt.tint;
import static com.qcl.launcher.launcher.q2.Sheet.*;

/** The frame has fixed navigation and actions. Each content pane owns its own scroll range. */
final class RendererWindow {
    static final int AMBER = 0xffffcf92;
    private static final Typeface MEDIUM = Typeface.create("sans-serif-medium",Typeface.NORMAL);
    final Activity a;
    final Dialog dialog;
    final LinearLayout frame, head, main, foot;
    final int width, height;
    final boolean narrow, shortScreen;

    RendererWindow(Activity activity) {
        a = activity;
        View decor = a.getWindow().getDecorView();
        int w = decor.getWidth(), h = decor.getHeight();
        if (w <= 0) w = a.getResources().getDisplayMetrics().widthPixels;
        if (h <= 0) h = a.getResources().getDisplayMetrics().heightPixels;
        width = Math.min(dp(820), Math.max(1, w - dp(w < dp(550) ? 12 : 32)));
        height = Math.min(dp(534), Math.max(1, h - dp(h < dp(360) ? 10 : 24)));
        float scale = a.getResources().getConfiguration().fontScale;
        narrow = width < dp(502) || (scale > 1.3f && width < dp(620));
        shortScreen = height < dp(375);
        dialog = new Dialog(a);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCanceledOnTouchOutside(true);
        frame = column();
        frame.setTag("renderer_frame");
        frame.setBackgroundResource(R.drawable.flow_ink_sheet);
        int gutter = dp(narrow || shortScreen ? 10 : 17);
        frame.setPadding(gutter,dp(shortScreen ? 2 : 7),gutter,dp(shortScreen ? 5 : 12));
        head = row();
        main = row();
        foot = row();
        foot.setTag("renderer_footer");
        frame.addView(head,-1,-2);
        rule(frame);
        frame.addView(main,new LinearLayout.LayoutParams(-1,0,1));
        rule(frame);
        foot.setPadding(0,dp(shortScreen ? 5 : 10),0,0);
        frame.addView(foot,-1,-2);
        dialog.setContentView(frame);
        LiquidGlass.attach(a,frame);
    }

    void open() {
        dialog.show();
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setDimAmount(0.62f);
            w.setLayout(width,height);
        }
    }

    int dp(int n) { return Math.round(a.getResources().getDisplayMetrics().density*n); }
    String str(int id) { return a.getString(id); }
    LinearLayout column() {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }
    LinearLayout row() {
        LinearLayout l = new LinearLayout(a);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setBaselineAligned(false);
        return l;
    }
    LinearLayout.LayoutParams flex() { return new LinearLayout.LayoutParams(0,-2,1); }
    void gap(LinearLayout parent, int n) { parent.addView(new View(a),dp(n),dp(n)); }
    void rule(LinearLayout parent) {
        View line = new View(a);
        line.setBackgroundColor(0x318cbbc6);
        parent.addView(line,-1,Math.max(1,dp(1)));
    }

    TextView text(CharSequence s, int size, int color, boolean emphasis) {
        TextView v = new TextView(a);
        v.setText(s);
        v.setTextColor(color);
        v.setTextSize(size);
        v.setIncludeFontPadding(false);
        v.setLineSpacing(dp(2),1f);
        if (emphasis) v.setTypeface(MEDIUM);
        return v;
    }
    TextView line(CharSequence s, int size, int color, boolean emphasis) {
        TextView t = text(s,size,color,emphasis);
        t.setSingleLine();
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }
    GradientDrawable rounded(int fill, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(Math.max(1,dp(1)),stroke);
        return d;
    }
    ImageButton icon(int image, int label, String tag, Runnable onClick) {
        ImageButton b = new ImageButton(a);
        b.setImageResource(image);
        b.setColorFilter(INK);
        b.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        b.setPadding(dp(13),dp(13),dp(13),dp(13));
        b.setBackgroundResource(R.drawable.q2_tab);
        b.setContentDescription(str(label));
        b.setTag(tag);
        b.setOnClickListener(v -> onClick.run());
        return b;
    }
    Button action(int label, boolean primary, String tag, Runnable onClick) {
        Button b = new Button(a);
        b.setBackgroundResource(primary ? R.drawable.q2_launch : R.drawable.q2_minor);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(dp(48));
        b.setMinimumHeight(dp(48));
        b.setAllCaps(false);
        b.setText(label);
        b.setTextSize(shortScreen ? 14 : 15);
        b.setTextColor(primary ? 0xff003733 : INK);
        b.setTypeface(MEDIUM);
        b.setPadding(dp(14),dp(5),dp(14),dp(5));
        b.setTag(tag);
        b.setOnClickListener(v -> onClick.run());
        return b;
    }

    ScrollView pane(LinearLayout content, String tag) {
        ScrollView v = new ScrollView(a);
        v.setTag(tag);
        v.setClipToPadding(false);
        v.setVerticalScrollBarEnabled(true);
        v.setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);
        v.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        int g = dp(shortScreen ? 6 : 11);
        content.setPadding(0,g,dp(7),g);
        v.addView(content,-1,-2);
        return v;
    }

    void note(LinearLayout parent, CharSequence s, boolean warning) {
        TextView v = text(s,13,warning ? AMBER : SUB,false);
        v.setPadding(dp(12),dp(10),dp(12),dp(10));
        v.setBackground(rounded(warning ? 0x27ef993d : 0x68213d4f,0,12));
        parent.addView(v,-1,-2);
        gap(parent,7);
    }

    LinearLayout tile(RendererCatalog.Entry e, boolean current, boolean fixed, boolean known, Runnable choose) {
        RendererArt.Design design = RendererArt.Design.of(e.info.id);
        LinearLayout tile = row();
        tile.setTag(e.info.id);
        tile.setMinimumHeight(dp(shortScreen ? 51 : 57));
        tile.setPadding(dp(9),dp(7),dp(9),dp(7));
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused},rounded(0xff244c57,INK,13));
        states.addState(new int[]{android.R.attr.state_selected},rounded(0xff184a4c,0xaa78edc6,13));
        states.addState(new int[]{},rounded(0x541b4053,0x258fc6d6,13));
        tile.setBackground(new RippleDrawable(ColorStateList.valueOf(0x3688ffdb),states,null));
        int mark = dp(width < dp(630) && !narrow ? 28 : 34);
        tile.addView(new RendererArt(a,design,false),mark,mark);
        gap(tile,9);
        LinearLayout labels = column();
        labels.addView(text(e.info.name,width < dp(630) ? 14 : 15,INK,true),-1,-2);
        String sub = !e.available() ? str(R.string.q2_renderer_absent)
                : !e.inRange ? str(R.string.q2_renderer_unsupported)
                : e.info.recommended && !fixed && known ? str(R.string.q2_renderer_recommended) : design.api;
        if (current) {
            String active = str(R.string.q2_renderer_current);
            sub = width < dp(655) && !narrow && e.available() && e.inRange ? active : active + "  ·  " + sub;
        }
        gap(labels,2);
        labels.addView(line(sub,12,!e.available() || !e.inRange ? AMBER
                : current || (e.info.recommended && known) ? ACCENT : SUB,false),-1,-2);
        tile.addView(labels,flex());
        if (current) {
            gap(tile,4);
            View dot = new View(a);
            dot.setBackground(rounded(ACCENT,0,6));
            tile.addView(dot,dp(7),dp(7));
        }
        tile.setContentDescription(e.info.name + ", " + sub);
        tile.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        labels.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        if (!fixed) {
            tile.setFocusable(true);
            tile.setOnClickListener(v -> choose.run());
        }
        return tile;
    }

    void preview(LinearLayout body, RendererCatalog.Entry e, boolean recommend) {
        RendererCompat.Info info = e.info;
        RendererArt.Design design = RendererArt.Design.of(info.id);
        int accent = design.color;
        LinearLayout banner = row();
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xff102c3e,tint(accent,52)});
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1),tint(accent,74));
        banner.setBackground(bg);
        int inset = dp(shortScreen ? 11 : 15);
        banner.setPadding(inset,inset,dp(7),inset);
        LinearLayout label = column();
        if (recommend) {
            label.addView(text(str(R.string.q2_renderer_recommended),12,accent,true));
            gap(label,5);
        }
        label.addView(text(info.name,shortScreen ? 18 : 22,INK,true),-1,-2);
        gap(label,5);
        label.addView(text(design.api,13,accent,true),-1,-2);
        banner.addView(label,flex());
        if (width >= dp(340) && a.getResources().getConfiguration().fontScale <= 1.35f) {
            int size = width >= dp(700) && !shortScreen ? 120 : 76;
            banner.addView(new RendererArt(a,design,true),dp(size),dp(size*4/5));
        }
        body.addView(banner,-1,-2);
        gap(body,11);
        body.addView(text(str(design.description),14,INK,false),-1,-2);
        gap(body,12);
        fact(body,R.string.q2_renderer_match,info.minMcVer.isEmpty()
                ? a.getString(R.string.q2_renderer_legacy,info.displayMax)
                : info.minMcVer + " – " + info.displayMax);
        fact(body,R.string.q2_renderer_source,str(!e.available() ? R.string.q2_renderer_absent :
                !e.builtin ? R.string.q2_renderer_external : RendererSelection.usesGl4es(info.id)
                        ? R.string.q2_renderer_color : R.string.q2_renderer_builtin));
    }
    private void fact(LinearLayout parent, int key, String value) {
        if (narrow && a.getResources().getConfiguration().fontScale > 1.2f) {
            rule(parent);
            gap(parent,6);
            parent.addView(text(str(key),12,SUB,false),-1,-2);
            gap(parent,3);
            parent.addView(text(value,13,INK,true),-1,-2);
            gap(parent,6);
            return;
        }
        LinearLayout r = row();
        r.setPadding(dp(1),dp(8),dp(1),dp(8));
        r.addView(text(str(key),13,SUB,false),new LinearLayout.LayoutParams(0,-2,0.54f));
        gap(r,10);
        TextView v = text(value,13,INK,true);
        v.setGravity(Gravity.END);
        r.addView(v,flex());
        rule(parent);
        parent.addView(r,-1,-2);
    }
}
