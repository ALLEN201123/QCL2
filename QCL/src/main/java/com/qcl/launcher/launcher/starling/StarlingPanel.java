package com.qcl.launcher.launcher.starling;


import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import com.qcl.launcher.R;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static com.qcl.launcher.launcher.starling.StarlingCatalog.Source;

/** Landscape console. Each column scrolls independently; no action depends on a fixed screen height. */
final class StarlingPanel {
    static final int INK = 0xff0d3035, MINT = 0xff89f6d2, WHITE = 0xfff0faff, SOFT = 0xffb2d3dd, GOLD = 0xffffd295;
    private final Activity a;
    final int[] titles = {R.string.q2s_stable, R.string.q2s_beta, R.string.q2s_original};
    private final int[] hints = {R.string.q2s_stable_hint, R.string.q2s_beta_hint, R.string.q2s_original_hint};
    private final int[] symbols = {R.drawable.q2_zh, R.drawable.q2_pulse, R.drawable.q2_stack};
    final View[] channels = new View[3];
    private final TextView[] ticks = new TextView[3];
    final Button refresh, play, download, stop, pick, diagnostics, files, notes;
    final TextView status, heading, version, device, subtitle, message, warning, meterText;
    final LinearLayout tools;
    final ScrollView detail;
    final ProgressBar meter;

    StarlingPanel(StarlingHub a) {
        this.a = a;
        // fitsSystemWindows replaces, rather than adds to, the padding of the receiving view.
        LinearLayout safeArea = group(null, false);
        safeArea.setFitsSystemWindows(true);
        LinearLayout root = group(null, false);
        safeArea.addView(root, MATCH_PARENT, MATCH_PARENT);
        safeArea.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff10424a, 0xff071c29, 0xff0b2634}));
        boolean large = a.getResources().getConfiguration().screenHeightDp >= 470;
        int side = Math.max(dp(12), (a.getResources().getDisplayMetrics().widthPixels - dp(1100)) / 2);
        root.setPadding(side, dp(large ? 24 : 6), side, dp(12));
        LinearLayout header = group(root, true);
        ImageView back = icon(header, R.drawable.flow_i_back, 46);
        back.setPadding(dp(10), dp(10), dp(10), dp(10));
        back.setContentDescription(a.getString(R.string.q2s_back));
        back.setFocusable(true);
        back.setBackgroundResource(R.drawable.q2_minor);
        back.setOnClickListener(v -> a.finish());
        TextView brand = title(header, "  Starling", 22, WHITE);
        brand.setSingleLine(true);
        TextView rust = title(header, "  /  RUST", 12, MINT);
        rust.setLetterSpacing(.13f);
        spring(header);
        refresh = action(header, R.string.q2s_refresh, false, false);
        LinearLayout columns = group(root, true);
        columns.setLayoutParams(new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        columns.setGravity(Gravity.TOP);
        columns.setPadding(0, dp(large ? 22 : 8), 0, 0);
        LinearLayout left = section(columns, 0.36f);
        label(left, a.getString(R.string.q2s_channel), 13, SOFT);
        for (Source s : Source.values()) {
            int i = s.ordinal();
            LinearLayout tab = group(left, true);
            channels[i] = tab;
            tab.setFocusable(true);
            tab.setMinimumHeight(dp(large ? 74 : 58));
            tab.setPadding(dp(10),dp(8),dp(10),dp(8));
            tab.setBackground(plate(true));
            gap(tab, 0, 7);
            if (a.getResources().getConfiguration().screenWidthDp >= 600) icon(tab, symbols[i], 24);
            LinearLayout text = group(tab, false);
            text.setLayoutParams(new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
            text.setPadding(dp(7),0,dp(4),0);
            title(text, a.getString(titles[i]), 15, WHITE);
            label(text, a.getString(hints[i]), 12, SOFT);
            ticks[i] = title(tab, "✓", 18, MINT);
            tab.setOnClickListener(v -> a.select(s));
        }
        device = label(left, "", 12, SOFT);
        gap(device, 2, 10);
        warning = label(left, "", 12, GOLD);
        gap(warning, 2, 4);
        LinearLayout right = section(columns, 0.64f);
        detail = (ScrollView) right.getParent();
        LinearLayout hero = group(right, false);
        hero.setBackground(plate(false));
        hero.setPadding(dp(large ? 20 : 14), dp(large ? 18 : 10), dp(large ? 20 : 14), dp(large ? 18 : 12));
        LinearLayout top = group(hero, true);
        icon(top, R.drawable.q2_starling, 33);
        LinearLayout head = group(top, false);
        head.setLayoutParams(new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        head.setPadding(dp(10), 0, 0, 0);
        heading = title(head, "", 19, WHITE);
        version = label(head, "", 13, MINT);
        status = label(hero, "", 13, SOFT);
        gap(status, 0, 6);
        message = label(hero, "", 13, GOLD);
        gap(message, 0, 4);
        meter = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
        meter.setProgressTintList(ColorStateList.valueOf(MINT));
        meter.setIndeterminateTintList(ColorStateList.valueOf(MINT));
        meter.setMax(1000);
        hero.addView(meter, MATCH_PARENT, dp(12));
        meterText = label(hero, "", 12, MINT);
        LinearLayout actions = group(hero, true);
        gap(actions, 0, 9);
        play = action(actions, R.string.q2s_open, true, true);
        download = action(actions, R.string.q2s_download, true, true);
        stop = action(actions, R.string.q2s_cancel, false, true);

        tools = group(right, false);
        gap(tools, 0, 8);
        LinearLayout operations = group(tools, true);
        pick = action(operations, R.string.q2s_import, false, true);
        files = action(operations, R.string.q2s_files, false, true);
        diagnostics = action(operations, R.string.q2s_diagnosis, false, true);
        gap(label(tools, a.getString(R.string.q2s_picker), 12, SOFT), 2, 6);

        gap(title(right, a.getString(R.string.q2s_manual), 15, WHITE), 1, 12);
        gap(label(right, a.getString(R.string.q2s_guide), 13, SOFT), 1, 3);
        subtitle = label(right, "", 12, GOLD);
        gap(subtitle, 1, 3);
        LinearLayout links = group(right, true);
        gap(links, 0, 9);
        notes = action(links, R.string.q2s_details, false, true);
        action(links, R.string.q2s_repo, false, true)
                .setOnClickListener(v -> a.web(StarlingCatalog.PROJECT));
        action(links, R.string.q2s_website, false, true)
                .setOnClickListener(v -> a.web(StarlingCatalog.SITE));
        a.setContentView(safeArea);
    }

    void select(Source s, boolean switchingAllowed) {
        boolean changed = !channels[s.ordinal()].isSelected();
        for (int i = 0; i < channels.length; i++) {
            boolean on = i == s.ordinal();
            channels[i].setSelected(on);
            enable(channels[i], switchingAllowed || on);
            ticks[i].setVisibility(on ? View.VISIBLE : View.INVISIBLE);
        }
        if (changed) detail.scrollTo(0, 0);
    }

    static void enable(View v, boolean enabled) {
        v.setEnabled(enabled);
        v.setAlpha(enabled ? 1f : .52f);
    }

    private int dp(int v) { return Math.round(a.getResources().getDisplayMetrics().density * v); }
    private void gap(View v, int left, int top) {
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams)v.getLayoutParams();
        lp.setMarginStart(dp(left));
        lp.topMargin = dp(top);
        v.setLayoutParams(lp);
    }

    private LinearLayout section(LinearLayout target, float weight) {
        ScrollView s = new ScrollView(a);
        s.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        s.setVerticalScrollBarEnabled(true);
        s.setFillViewport(true);
        target.addView(s, new LinearLayout.LayoutParams(0, MATCH_PARENT, weight));
        if (target.getChildCount() == 2) gap(s, 12, 0);
        LinearLayout l = group(null, false);
        s.addView(l, MATCH_PARENT, WRAP_CONTENT);
        l.setPadding(dp(4), dp(2), dp(4), dp(6));
        return l;
    }

    private LinearLayout group(LinearLayout parent, boolean row) {
        LinearLayout g = new LinearLayout(a);
        g.setOrientation(row ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        if (row) g.setGravity(Gravity.CENTER_VERTICAL);
        if (parent != null) parent.addView(g, MATCH_PARENT, WRAP_CONTENT);
        return g;
    }

    private void spring(LinearLayout group) {
        group.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1));
    }

    private GradientDrawable card(int fill, int border) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setStroke(dp(1), border);
        shape.setCornerRadius(dp(16));
        return shape;
    }

    private RippleDrawable plate(boolean tab) {
        StateListDrawable list = new StateListDrawable();
        list.addState(new int[]{android.R.attr.state_selected}, card(0xff12484a, 0xff73ebca));
        list.addState(new int[]{android.R.attr.state_focused}, card(0xff173a48, 0xff7ac6d7));
        list.addState(new int[]{}, card(tab ? 0xcc122f3d : 0xff123342, 0x55559b9b));
        return new RippleDrawable(ColorStateList.valueOf(0x339cf6d2), list, null);
    }

    private ImageView icon(LinearLayout p, int resource, int size) {
        ImageView i = new ImageView(a);
        i.setImageResource(resource);
        if (resource != R.drawable.q2_starling) i.setColorFilter(MINT);
        p.addView(i,dp(size),dp(size));
        return i;
    }

    private TextView label(LinearLayout p, String text, int size, int color) {
        TextView v = new TextView(a);
        v.setText(text);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setLineSpacing(0, 1.08f);
        p.addView(v, WRAP_CONTENT, WRAP_CONTENT);
        return v;
    }

    private TextView title(LinearLayout p, String text, int size, int color) {
        TextView t = label(p, text, size, color);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        return t;
    }

    private Button action(LinearLayout p, int resource, boolean primary, boolean stretch) {
        Button b = new Button(a);
        b.setText(resource);
        b.setAllCaps(false);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(dp(46));
        b.setMinimumHeight(dp(46));
        b.setTextSize(primary ? 15 : 13);
        b.setBackgroundTintList(null);
        b.setTextColor(primary ? INK : WHITE);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setBackgroundResource(primary ? R.drawable.q2_launch : R.drawable.q2_minor);
        b.setStateListAnimator(null);
        b.setPadding(dp(stretch ? 5 : 14),dp(7),dp(stretch ? 5 : 14),dp(7));
        p.addView(b, new LinearLayout.LayoutParams(stretch ? 0 : WRAP_CONTENT, WRAP_CONTENT, stretch ? 1 : 0));
        if (p.getChildCount() > 1) gap(b, 6, 0);
        return b;
    }
}
