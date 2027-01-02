package com.qcl.launcher.utils.ui;

import android.app.Activity;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.qcl.launcher.R;

/** Reversible preference for ordinary, single-color body labels only. */
public final class FontColorUtils {
    private FontColorUtils() {}

    public static void apply(Activity activity, int color) {
        if (activity == null || activity.getWindow() == null) return;
        View root = activity.getWindow().peekDecorView();
        if (root == null) return;
        PanelColors colors = PanelColors.of(activity);
        recolor(root, colors.readable(color), colors.body);
    }

    private static void recolor(View v, int want, int body) {
        if (v instanceof android.webkit.WebView || v instanceof android.view.SurfaceView) return;
        if (v instanceof TextView && !(v instanceof android.widget.Button)) {
            TextView tv = (TextView) v;
            int current = tv.getCurrentTextColor();
            Object previous = tv.getTag(R.id.q2_preference_ink);
            boolean ours = previous instanceof Integer && current == (Integer) previous;
            // Recycled rows can acquire a badge, link, warning or state list after first bind.
            if (!tv.getTextColors().isStateful() && (current == body || ours)) {
                if (current != want) tv.setTextColor(want);
                tv.setTag(R.id.q2_preference_ink, want == body ? null : Integer.valueOf(want));
            } else if (previous != null) {
                tv.setTag(R.id.q2_preference_ink, null);
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) recolor(g.getChildAt(i), want, body);
        }
    }

    /** 把 {@code #RRGGBB} / {@code #AARRGGBB} 字符串安全解析成颜色；失败返回 0。 */
    public static int parse(String s) {
        if (s == null) {
            return 0;
        }
        String t = s.trim();
        if (t.isEmpty() || "DEFAULT".equalsIgnoreCase(t)) {
            return 0;
        }
        try {
            return Color.parseColor(t);
        } catch (Throwable ignored) {
            return 0;
        }
    }
}
