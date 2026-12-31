package com.qcl.launcher.launcher.q2;

import android.app.Activity;
import android.graphics.Typeface;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.qcl.launcher.R;
import com.qcl.launcher.launcher.launch.RendererCompat;
import com.qcl.launcher.launcher.launch.SfpewLayer;
import com.qcl.launcher.launcher.setting.game.PrivateGameSetting;

import java.io.File;
import java.util.Locale;

/** Launcher UI only. Use the original registry and leave the 1.7.6 input/GL loader untouched. */
public final class RendererPanel {
    private RendererPanel() {}

    public static void show(Activity a, PrivateGameSetting global, String path, Runnable changed) {
        show(a, global, path, true, changed);
    }

    public static void show(Activity a, PrivateGameSetting global, String path, boolean perVersion, Runnable changed) {
        if (!Sheet.alive(a)) return;
        if (perVersion && (path == null || path.isEmpty() || !new File(path).isDirectory())) {
            Toast.makeText(a, R.string.q2_renderer_no_version, Toast.LENGTH_SHORT).show();
            return;
        }
        String version = path == null ? "" : new File(path).getName();
        String scope = perVersion ? path : null;
        PrivateGameSetting local = RendererSelection.version(scope);
        String current = RendererSelection.effective(global, local);
        boolean fixed = RendererSelection.nougat();
        Sheet s = new Sheet(a, R.string.q2_renderer_title);
        s.section(perVersion ? a.getString(R.string.q2_renderer_version, version)
                : a.getString(R.string.q2_renderer_global));
        if (fixed) {
            s.label(R.string.q2_renderer_nougat);
        } else if (perVersion && (local == null || !(local.enable || local.forceEnable))) {
            s.label(R.string.q2_renderer_isolate);
        }
        for (RendererCompat.Info info : RendererCompat.ALL) {
            if (fixed && !RendererSelection.HOLY.equals(info.id)) continue;
            boolean builtin = RendererCompat.isBuiltinLibPresent(a, info.id);
            boolean available = builtin || RendererCompat.resolveRendererLibDir(a, info.id, path, null) != null;
            boolean supported = !perVersion || supports(info, version);
            boolean selected = current.equals(info.id);
            String title = info.name;
            if (selected) title += "  ·  " + a.getString(R.string.q2_renderer_current);
            if (info.recommended && !fixed && supported && available && !selected)
                title += "  ·  " + a.getString(R.string.q2_renderer_recommended);
            String detail = range(a, info);
            if (builtin && RendererSelection.usesGl4es(info.id))
                detail += "  ·  " + a.getString(R.string.q2_renderer_color);
            else if (available)
                detail += "  ·  " + a.getString(builtin ? R.string.q2_renderer_builtin : R.string.q2_renderer_external);
            String reason = !available ? a.getString(R.string.q2_renderer_missing, info.glName)
                    : !supported ? a.getString(R.string.q2_renderer_warning, version) : "";
            LinearLayout item = row(s, title, detail, reason, selected);
            item.setTag(info.id);
            if (!available || fixed) continue;
            item.setFocusable(true);
            item.setOnClickListener(v -> {
                Runnable apply = () -> {
                    if (!RendererSelection.save(global, scope, info.id)) {
                        Toast.makeText(a, R.string.q2_renderer_failure, Toast.LENGTH_LONG).show();
                        return;
                    }
                    s.dialog.dismiss();
                    Toast.makeText(a, a.getString(R.string.q2_renderer_saved, info.name), Toast.LENGTH_SHORT).show();
                    if (changed != null) changed.run();
                };
                if (supported) apply.run();
                else {
                    Sheet warning = new Sheet(a, info.name);
                    warning.label(reason);
                    warning.action(R.string.q2_renderer_proceed, () -> { warning.dialog.dismiss(); apply.run(); });
                    warning.show();
                }
            });
        }
        if (!fixed) {
            s.section(a.getString(R.string.q2_renderer_advanced));
            if (SfpewLayer.isAvailable(a)) {
                toggle(s, R.string.q2_renderer_plugins, SfpewLayer.isPluginLayerEnabled(a), true);
                toggle(s, R.string.q2_renderer_relaxed, SfpewLayer.isRelaxedContextEnabled(a), false);
            } else {
                s.label(a.getString(R.string.q2_renderer_missing, SfpewLayer.LIB_NAME));
            }
        }
        s.show();
    }

    static boolean supports(RendererCompat.Info info, String version) {
        String v = version.toLowerCase(Locale.ROOT);
        if (v.startsWith("pc-") || RendererCompat.isAncient(v)) return info.minMcVer.isEmpty();
        try {
            return RendererCompat.supports(info.id, v);
        } catch (NumberFormatException nonstandardFolder) {
            return true; // version labels are advisory, never silently change the backend
        }
    }

    private static String range(Activity a, RendererCompat.Info info) {
        if (info.minMcVer.isEmpty())
            return a.getString(R.string.q2_renderer_legacy, info.displayMax);
        return info.minMcVer + " – " + info.displayMax;
    }

    private static LinearLayout row(Sheet s, String title, String detail, String reason, boolean selected) {
        LinearLayout box = s.column();
        box.setMinimumHeight(s.dp(58));
        box.setPadding(s.dp(13), s.dp(10), s.dp(13), s.dp(10));
        box.setBackgroundResource(R.drawable.flow_ink_item);
        TextView h = s.text(title, 15, selected ? Sheet.ACCENT : Sheet.INK);
        if (selected) h.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(h, -1, -2);
        box.addView(s.text(detail, 13, Sheet.SUB), -1, -2);
        if (!reason.isEmpty()) box.addView(s.text(reason, 13, 0xffffcf9b), -1, -2);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = s.dp(5);
        s.body.addView(box, lp);
        return box;
    }

    private static void toggle(Sheet s, int label, boolean state, boolean plugins) {
        android.widget.CheckBox box = new android.widget.CheckBox(s.a);
        box.setText(label);
        box.setTextColor(Sheet.INK);
        box.setTextSize(14);
        box.setButtonTintList(android.content.res.ColorStateList.valueOf(Sheet.ACCENT));
        box.setMinHeight(s.dp(48));
        box.setChecked(state);
        box.setOnCheckedChangeListener((button, checked) -> {
            if (plugins) SfpewLayer.setPluginLayerEnabled(s.a, checked);
            else SfpewLayer.setRelaxedContextEnabled(s.a, checked);
        });
        s.body.addView(box, -1, -2);
    }
}
