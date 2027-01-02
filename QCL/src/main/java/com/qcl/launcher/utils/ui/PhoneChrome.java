package com.qcl.launcher.utils.ui;

import android.app.Activity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import com.qcl.launcher.R;
import java.util.function.BooleanSupplier;

/** One controller per activity. Attach the three matching layouts together or use classic. */
public final class PhoneChrome {
    private final Activity activity;
    private final BooleanSupplier modelAllowed;

    public PhoneChrome(Activity activity, BooleanSupplier modelAllowed) {
        this.activity = activity;
        this.modelAllowed = modelAllowed;
    }

    public void mount(boolean useNew) {
        ViewGroup center = activity.findViewById(R.id.main_ui_host);
        if (center.getChildCount() != 0) return;
        LayoutInflater inflater = LayoutInflater.from(activity);
        if (useNew) {
            ViewGroup left = activity.findViewById(R.id.new_left_nav_host);
            ViewGroup right = activity.findViewById(R.id.new_right_panel_host);
            try {
                View home = inflater.inflate(R.layout.ui_main_new, center, false);
                View nav = inflater.inflate(R.layout.ui_main_new_left, left, false);
                View panel = inflater.inflate(R.layout.ui_main_new_right, right, false);
                center.addView(home);
                left.addView(nav);
                right.addView(panel);
                left.setVisibility(View.VISIBLE);
                right.setVisibility(View.GONE);
                observe();
                return;
            } catch (RuntimeException error) {
                center.removeAllViews();
                left.removeAllViews();
                right.removeAllViews();
                left.setVisibility(View.GONE);
                right.setVisibility(View.GONE);
                android.util.Log.w("QCL", "Cannot show phone layout; falling back to classic", error);
            }
        }
        inflater.inflate(R.layout.ui_main, center, true);
    }

    public static void bindAction(Activity a, boolean ready) {
        TextView label = a.findViewById(R.id.launch_label);
        android.widget.ImageView arrow = a.findViewById(R.id.launch_arrow);
        int title = ready ? R.string.q2_play : R.string.q2_get;
        if (label != null) label.setText(arrow != null ? title
                : (ready ? R.string.launcher_button_launch : R.string.qcl_get_game));
        if (arrow != null) {
            arrow.setImageResource(ready ? R.drawable.qcl_line_play : R.drawable.qcl_line_download);
            a.findViewById(R.id.launcher_play_button).setContentDescription(a.getString(title));
        }
    }

    private int px(int dp) {
        return Math.round(dp * activity.getResources().getDisplayMetrics().density);
    }
    private void observe() {
        View root = activity.findViewById(R.id.launcher_layout);
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> refreshHomeSpace());
        setChromePage(R.id.start_ui_home_page, true);
        root.post(this::refreshHomeSpace);
    }
    private static void visible(View v, boolean show) {
        if (v != null) v.setVisibility(show ? View.VISIBLE : View.GONE);
    }
    private static void size(View v, int w, int h) {
        ViewGroup.LayoutParams p = v.getLayoutParams();
        if (p.width == w && p.height == h) return;
        p.width = w; p.height = h; v.setLayoutParams(p);
    }
    private static void captions(View v, boolean show) {
        if ("q2_caption".equals(v.getTag())) visible(v, show);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup)v;
            for (int i=0; i<g.getChildCount(); i++) captions(g.getChildAt(i), show);
        }
    }
    private boolean atHome = true;
    public void setChromePage(int id, boolean home) {
        View bar = activity.findViewById(R.id.new_left_nav);
        if (bar == null) return;
        atHome = home;
        for (int button : new int[]{R.id.start_ui_home_page, R.id.start_ui_version_list,
                R.id.start_ui_download, R.id.start_ui_multi_player, R.id.start_ui_setting,
                R.id.q2_open_tools, R.id.start_ui_account, R.id.start_ui_home}) {
            View entry = bar.findViewById(button);
            entry.setSelected(!home && id == button);
            androidx.appcompat.widget.TooltipCompat.setTooltipText(entry, entry.getContentDescription());
        }
        visible(bar.findViewById(R.id.start_ui_home), !home);
        refreshHomeSpace();
    }

    public void refreshHomeSpace() {
        View tasks = activity.findViewById(R.id.download_panel_host);
        if (tasks == null) return;
        View root = activity.findViewById(R.id.launcher_layout);
        float dp = activity.getResources().getDisplayMetrics().density;
        int width = Math.round(root.getWidth()/dp), height = Math.round(root.getHeight()/dp);
        boolean show = tasks.getVisibility() == View.VISIBLE;
        View right = activity.findViewById(R.id.new_right_panel_host);
        visible(right, show);
        if (width <= 0 || height <= 0) return;
        float scale = activity.getResources().getConfiguration().fontScale;
        int barHeight = height < 320 ? 56 : 62;
        int taskWidth = Math.min(252, Math.max(172, width/3));
        size(activity.findViewById(R.id.new_right_root), px(taskWidth), -1);
        View header = activity.findViewById(R.id.new_left_nav_host);
        size(header, -1, px(barHeight));
        View content = activity.findViewById(R.id.main_ui_container);
        ViewGroup.MarginLayoutParams m = (ViewGroup.MarginLayoutParams)content.getLayoutParams();
        int end = show ? px(taskWidth) : 0;
        if (m.topMargin != px(barHeight) || m.getMarginEnd() != end) {
            m.topMargin = px(barHeight); m.setMarginEnd(end); content.setLayoutParams(m);
        }
        int room = width - (atHome ? 0 : 46);
        int excess = Math.max(0, Math.round((scale-1)*370));
        boolean identity = room >= 550 && scale < 1.36f;
        boolean word = room >= 496 && scale < 1.42f;
        visible(header.findViewById(R.id.q2_identity), identity);
        // Reserve navigation space on phones but do not truncate a 16-character name on tablets.
        android.widget.TextView player = header.findViewById(R.id.account_name_text);
        int limit = px(room >= 890 + excess ? 205 : (room >= 655 + excess ? 151 : 98));
        if (player != null && player.getMaxWidth() != limit) player.setMaxWidth(limit);
        visible(header.findViewById(R.id.q2_wordmark), word);
        View routes = header.findViewById(R.id.q2_routes);
        captions(routes, room >= 727 + excess);
        size(routes, room < 405 ? px(Math.max(80,room-192)) : -2, -1);

        int usable = width - (show ? taskWidth : 0);
        View foot = activity.findViewById(R.id.q2_foot);
        captions(foot, usable >= 558 + excess);
        visible(activity.findViewById(R.id.q2_channel), usable > 368 && scale < 1.65f);
        size(foot, -1, px(height < 326 ? 44 : 50));
        int inset = usable >= 700 ? 22 : usable >= 465 ? 15 : 9;
        int focus = Math.min(412, Math.max(176,usable-2*inset));
        View column = activity.findViewById(R.id.q2_focus);
        ViewGroup.MarginLayoutParams cp = (ViewGroup.MarginLayoutParams)column.getLayoutParams();
        if (cp.getMarginStart()!=px(inset) || cp.width!=px(focus)) {
            cp.setMarginStart(px(inset)); cp.width=px(focus); column.setLayoutParams(cp);
        }
        TextView title = activity.findViewById(R.id.q2_title);
        int pad = px(focus < 302 ? 8 : 16);
        if (column.getPaddingStart() != pad) column.setPaddingRelative(pad,0,pad,0);
        int titleDp = Math.min((focus-24)/5, height < 295 ? 30 : height < 350 ? 38 : 45);
        title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, titleDp);
        visible(activity.findViewById(R.id.q2_eyebrow), height >= 315);
        View actions = activity.findViewById(R.id.q2_actions);
        ViewGroup.MarginLayoutParams ap = (ViewGroup.MarginLayoutParams)actions.getLayoutParams();
        int gap = px(height < 330 ? 5 : 12);
        if (ap.topMargin != gap) {ap.topMargin=gap;actions.setLayoutParams(ap);}
        size(actions, -1, px(height < 330 ? 46 : 50));
        TextView transfer = activity.findViewById(R.id.q2_migrate_label);
        String hint = activity.getString(focus < 370 || scale > 1.18f ? R.string.q2_migrate_short : R.string.q2_migrate);
        if (!hint.contentEquals(transfer.getText())) transfer.setText(hint);
        View model = activity.findViewById(R.id.account_model_container);
        int modelWidth = Math.min(350, usable-focus-inset-24);
        View illustration = activity.findViewById(R.id.flow_illustration);
        size(illustration, px(Math.max(1,modelWidth)), -1);
        visible(illustration, modelWidth >= 164);
        visible(model, modelAllowed.getAsBoolean() && modelWidth >= 164);
    }
}
