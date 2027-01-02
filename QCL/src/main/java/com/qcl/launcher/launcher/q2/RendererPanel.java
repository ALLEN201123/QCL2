package com.qcl.launcher.launcher.q2;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.qcl.launcher.R;
import com.qcl.launcher.launcher.launch.RendererCompat;
import com.qcl.launcher.launcher.launch.SfpewLayer;
import com.qcl.launcher.launcher.setting.game.PrivateGameSetting;
import com.qcl.launcher.launcher.uis.main.GameSelection;

import java.io.File;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;

import static com.qcl.launcher.launcher.q2.Sheet.*;

/** Shared by Play (long press), version settings and global settings. No writes before Apply. */
public final class RendererPanel {
    private static final WeakHashMap<Activity, WeakReference<RendererPanel>> OPEN = new WeakHashMap<>();
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r,"QCL2-Renderer");
        t.setDaemon(true);
        return t;
    });

    public static void show(Activity a, PrivateGameSetting global, String path, Runnable changed) {
        show(a,global,path,true,changed);
    }

    public static void show(Activity a, PrivateGameSetting global, String path, boolean perVersion, Runnable changed) {
        open(a,global,perVersion ? path : null,null,perVersion,null,changed);
    }

    public static void showGlobal(Activity a, PrivateGameSetting global, String root, Runnable changed) {
        open(a,global,null,root,false,null,changed);
    }

    public static void fromPlay(Activity a, PrivateGameSetting global, String path, String root,
                                BooleanSupplier current, Runnable changed) {
        open(a,global,path,root,true,current,changed);
    }

    private static void open(Activity a, PrivateGameSetting global, String path, String root,
                             boolean perVersion, BooleanSupplier current, Runnable changed) {
        if (a == null || !alive(a)) return;
        WeakReference<RendererPanel> reference = OPEN.get(a);
        RendererPanel prior = reference == null ? null : reference.get();
        if (prior != null && (prior.saving || prior.w.dialog.isShowing())) return;
        if (perVersion && RendererSelection.blank(path)) {
            Toast.makeText(a,R.string.q2_renderer_no_version,Toast.LENGTH_SHORT).show();
            return;
        }
        RendererPanel panel = new RendererPanel(a,global,path,root,current,changed);
        OPEN.put(a,new WeakReference<>(panel));
        panel.begin();
    }

    static boolean supports(RendererCompat.Info info, String version) {
        return RendererVersion.parse(version).supports(info);
    }

    private final Activity a;
    private final Context app;
    private final RendererWindow w;
    private final PrivateGameSetting global;
    private final String path, root;
    private final Runnable changed;
    private final BooleanSupplier current;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private RendererCatalog catalog;
    private String choice;
    private boolean plugins, relaxed, advanced, detail, review, saving;
    private int railPosition;

    private RendererPanel(Activity a, PrivateGameSetting global, String path, String root,
                          BooleanSupplier current, Runnable changed) {
        this.a = a;
        app = a.getApplicationContext();
        this.global = global;
        this.path = path;
        this.root = root;
        this.current = current;
        this.changed = changed;
        w = new RendererWindow(a);
    }

    private void begin() {
        View decor = a.getWindow().getDecorView();
        View.OnAttachStateChangeListener lifecycle = new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {}
            @Override public void onViewDetachedFromWindow(View v) { w.dialog.dismiss(); }
        };
        decor.addOnAttachStateChangeListener(lifecycle);
        w.dialog.setOnDismissListener(d -> {
            decor.removeOnAttachStateChangeListener(lifecycle);
            WeakReference<RendererPanel> ref = OPEN.get(a);
            if (ref != null && ref.get() == this) OPEN.remove(a);
        });
        w.dialog.setOnKeyListener((d,key,event) -> {
            if (key != KeyEvent.KEYCODE_BACK || !(advanced || detail || review)) return false;
            if (!saving && event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) back();
            return true;
        });
        w.open();
        load();
    }

    private boolean visible() {
        return alive(a) && w.dialog.isShowing();
    }

    private void load() {
        advanced = detail = review = false;
        railPosition = 0;
        status(R.string.q2_renderer_loading,false);
        IO.execute(() -> {
            try {
                if (current != null && GameSelection.forRoot(root,path).isEmpty()) {
                    ui.post(() -> { if (visible()) status(R.string.q2_renderer_no_version,true); });
                    return;
                }
                RendererCatalog data = new RendererCatalog(app,global,path,root);
                ui.post(() -> {
                    if (!visible()) return;
                    catalog = data;
                    choice = data.saved;
                    plugins = data.plugins;
                    relaxed = data.relaxed;
                    render();
                });
            } catch (IOException | RuntimeException | StackOverflowError invalid) {
                ui.post(() -> { if (visible()) status(R.string.q2_renderer_failed,true); });
            }
        });
    }

    private void status(int message, boolean error) {
        w.main.removeAllViews();
        w.foot.removeAllViews();
        w.head.removeAllViews();
        w.head.addView(w.line(w.str(R.string.q2_renderer_title),18,INK,true),w.flex());
        if (!saving) closeButton();
        LinearLayout center = w.column();
        center.setGravity(Gravity.CENTER);
        if (!error) {
            center.addView(new ProgressBar(a),w.dp(36),w.dp(36));
            w.gap(center,12);
        }
        TextView t = w.text(w.str(message),15,error ? RendererWindow.AMBER : SUB,false);
        t.setGravity(Gravity.CENTER);
        t.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        center.addView(t,-1,-2);
        w.main.addView(w.pane(center,"renderer_status"),-1,-2);
        if (error) {
            w.foot.addView(w.action(R.string.q2_renderer_cancel,false,"renderer_cancel",w.dialog::cancel),w.flex());
            w.gap(w.foot,9);
            w.foot.addView(w.action(R.string.q2_renderer_retry,true,"renderer_retry",this::load),w.flex());
        }
    }

    private void closeButton() {
        w.head.addView(w.icon(R.drawable.qcl_line_cross,R.string.q2_close,
                "renderer_close",w.dialog::cancel),w.dp(48),w.dp(48));
    }

    private void back() {
        if (review) review = false;
        else if (advanced) advanced = false;
        else if (detail) detail = false;
        else { w.dialog.cancel(); return; }
        render();
    }

    private boolean changedChoice() { return !choice.equals(catalog.saved); }
    private boolean changedOptions() { return plugins != catalog.plugins || relaxed != catalog.relaxed; }
    private boolean needsReview() {
        RendererCatalog.Entry e = catalog.entry(choice);
        if (changedOptions() && path != null) return true;
        return changedChoice() && e != null && (catalog.enablesProfile(choice)
                || !e.inRange || e.needsVulkan || (e.needsLayer && !plugins)
                || "opengles3_virgl_osmesa8".equals(e.info.id));
    }

    private String name(String id) {
        RendererCompat.Info info = RendererCompat.find(id);
        return info == null ? id : info.name;
    }

    private void header() {
        w.head.removeAllViews();
        if (detail || advanced || review) {
            w.head.addView(w.icon(R.drawable.qcl_line_back,R.string.q2_renderer_back,
                    "renderer_back",this::back),w.dp(48),w.dp(48));
        } else if (!w.narrow) {
            w.head.addView(new RendererArt(a,RendererArt.Design.KRYPTON,false),w.dp(34),w.dp(34));
            w.gap(w.head,10);
        }
        LinearLayout labels = w.column();
        int title = review ? R.string.q2_renderer_review_title : advanced
                ? R.string.q2_renderer_settings : R.string.q2_renderer_title;
        labels.addView(w.line(w.str(title),w.shortScreen ? 16 : 18,INK,true),-1,-2);
        String scope = advanced ? w.str(R.string.q2_renderer_advanced) : path == null
                ? w.str(R.string.q2_renderer_global_short)
                : a.getString(R.string.q2_renderer_version,new File(path).getName());
        w.gap(labels,2);
        labels.addView(w.line(scope,12,SUB,false),-1,-2);
        w.head.addView(labels,w.flex());
        if (!w.narrow && !advanced && catalog.version != null && catalog.version.known()) {
            TextView chip = w.line("MC  " + catalog.version.name,12,ACCENT,true);
            chip.setMaxWidth(w.width/4);
            chip.setBackground(w.rounded(0x66206460,0x5573dabb,12));
            chip.setPadding(w.dp(10),w.dp(5),w.dp(10),w.dp(5));
            w.head.addView(chip,-2,-2);
            w.gap(w.head,5);
        }
        if (!catalog.fixed && !advanced && !review) {
            w.head.addView(w.icon(R.drawable.qcl_line_settings,R.string.q2_renderer_settings,
                    "renderer_advanced",() -> { advanced = true; render(); }),w.dp(48),w.dp(48));
        }
        closeButton();
        w.head.setMinimumHeight(w.dp(w.shortScreen ? 48 : 56));
    }

    private void render() {
        if (!visible() || saving) return;
        ScrollView old = w.main.findViewWithTag("renderer_list");
        if (old != null) railPosition = old.getScrollY();
        header();
        w.main.removeAllViews();
        if (review || advanced) {
            LinearLayout body = w.column();
            if (review) confirm(body); else options(body);
            w.main.addView(w.pane(body,"renderer_options"),-1,-1);
        } else {
            if (!w.narrow || (!detail && !catalog.fixed)) rail();
            if (!w.narrow || detail || catalog.fixed) {
                if (!w.narrow) w.gap(w.main,w.shortScreen ? 11 : 17);
                LinearLayout body = w.column();
                describe(body);
                w.main.addView(w.pane(body,"renderer_detail"),new LinearLayout.LayoutParams(0,-1,1));
            }
        }
        footer();
    }

    private void rail() {
        LinearLayout list = w.column();
        ScrollView scroll = w.pane(list,"renderer_list");
        for (RendererCatalog.Entry e : catalog.entries) {
            String id = e.info.id;
            boolean selected = id.equals(choice.isEmpty() ? catalog.globalId : choice);
            boolean known = catalog.version == null || catalog.version.known();
            LinearLayout item = w.tile(e,id.equals(catalog.current),catalog.fixed,known,() -> {
                choice = id;
                detail = w.narrow;
                render();
            });
            item.setSelected(selected);
            list.addView(item,-1,-2);
            w.gap(list,w.shortScreen ? 4 : 6);
        }
        int rail = w.narrow ? -1 : Math.min(w.dp(286),Math.round(w.width*0.38f));
        w.main.addView(scroll,rail,-1);
        int offset = railPosition;
        scroll.post(() -> scroll.scrollTo(0,offset));
    }

    private void describe(LinearLayout body) {
        RendererCatalog.Entry e = catalog.entry(choice);
        if (catalog.fixed) w.note(body,w.str(R.string.q2_renderer_nougat),false);
        if (e == null) {
            w.note(body,a.getString(R.string.q2_renderer_unlisted,
                    choice.isEmpty() ? catalog.globalId : catalog.current),true);
        } else {
            w.preview(body,e,!catalog.fixed && e.info.recommended && e.available() && e.inRange
                    && (catalog.version == null || catalog.version.known()));
            w.gap(body,10);
            if (!e.available()) w.note(body,a.getString(R.string.q2_renderer_missing,e.info.glName),true);
            if (!catalog.fixed) {
                risk(body,e);
                if (catalog.version != null && !catalog.version.known())
                    w.note(body,w.str(R.string.q2_renderer_unknown),false);
            }
        }
        if (catalog.fixed) return;
        if (path == null) {
            w.note(body,w.str(R.string.q2_renderer_global),false);
        } else if (!choice.isEmpty()) {
            if (catalog.enablesProfile(choice)) w.note(body,w.str(R.string.q2_renderer_isolate),false);
            Button reset = w.action(R.string.q2_renderer_following,false,"renderer_inherit",() -> {
                choice = "";
                render();
            });
            reset.setText(a.getString(R.string.q2_renderer_inherit,name(catalog.globalId)));
            body.addView(reset,-1,-2);
        } else if (!catalog.saved.isEmpty()) {
            w.note(body,w.str(R.string.q2_renderer_inherit_hint),false);
        }
    }

    private void risk(LinearLayout body, RendererCatalog.Entry e) {
        if (!e.inRange) w.note(body,a.getString(R.string.q2_renderer_warning,catalog.version.name),true);
        if (e.needsVulkan) w.note(body,w.str(R.string.q2_renderer_vulkan),true);
        if (e.needsLayer && !plugins) w.note(body,w.str(R.string.q2_renderer_pipeline),true);
    }

    private void confirm(LinearLayout body) {
        RendererCatalog.Entry e = catalog.entry(choice);
        if (changedChoice() && e != null) {
            body.addView(w.text(a.getString(R.string.q2_renderer_next,e.info.name),18,ACCENT,true),-1,-2);
            w.gap(body,12);
            if (catalog.enablesProfile(choice)) w.note(body,w.str(R.string.q2_renderer_isolate),true);
            if ("opengles3_virgl_osmesa8".equals(e.info.id))
                w.note(body,w.str(R.string.q2_renderer_freedreno),true);
            risk(body,e);
        }
        if (changedOptions()) w.note(body,w.str(R.string.q2_renderer_global_change),true);
        if (w.narrow) {
            body.addView(w.action(R.string.q2_renderer_back,false,"renderer_cancel",this::back),-1,-2);
        }
    }

    private void options(LinearLayout body) {
        w.note(body,w.str(R.string.q2_renderer_options_hint),false);
        if (!catalog.layer) {
            w.note(body,a.getString(R.string.q2_renderer_missing,SfpewLayer.LIB_NAME),true);
            return;
        }
        toggle(body,true,R.string.q2_renderer_plugins);
        toggle(body,false,R.string.q2_renderer_relaxed);
    }

    private void toggle(LinearLayout body, boolean first, int title) {
        CheckBox box = new CheckBox(a);
        box.setTag(first ? "renderer_plugins" : "renderer_relaxed");
        box.setText(title);
        box.setTextColor(INK);
        box.setTextSize(15);
        box.setButtonTintList(ColorStateList.valueOf(ACCENT));
        box.setMinHeight(w.dp(58));
        box.setPadding(w.dp(8),w.dp(10),w.dp(12),w.dp(10));
        box.setBackgroundResource(R.drawable.q2_minor);
        box.setChecked(first ? plugins : relaxed);
        box.setOnCheckedChangeListener((button,value) -> {
            if (first) plugins = value; else relaxed = value;
            footer();
        });
        body.addView(box,-1,-2);
        w.gap(body,8);
    }

    private boolean canSave() {
        RendererCatalog.Entry entry = catalog.entry(choice);
        return !catalog.fixed && (changedChoice() ? entry != null && entry.available() : changedOptions());
    }

    private void footer() {
        w.foot.removeAllViews();
        boolean dirty = changedChoice() || changedOptions();
        LinearLayout status = w.column();
        int caption = dirty ? R.string.q2_renderer_draft : path == null
                ? R.string.q2_renderer_global_short : catalog.saved.isEmpty()
                ? R.string.q2_renderer_following : R.string.q2_renderer_version_short;
        status.addView(w.line(w.str(caption),12,dirty ? RendererWindow.AMBER : SUB,false),-1,-2);
        w.gap(status,2);
        String label;
        if (changedChoice()) {
            // The footer travels to the advanced screen, where the preview is no longer visible.
            label = choice.isEmpty() ? (w.narrow ? w.str(R.string.q2_renderer_following)
                    : a.getString(R.string.q2_renderer_inherit,name(catalog.globalId))) : name(choice);
        } else {
            label = w.narrow ? name(catalog.current)
                    : a.getString(R.string.q2_renderer_current_name,name(catalog.current));
        }
        status.addView(w.line(label,13,INK,true),-1,-2);
        w.foot.addView(status,w.flex());
        w.gap(w.foot,6);
        if (catalog.fixed) {
            w.foot.addView(w.action(R.string.q2_renderer_close,true,"renderer_close_fixed",
                    w.dialog::cancel),-2,-2);
            return;
        }
        if (!w.narrow) {
            w.foot.addView(w.action(review ? R.string.q2_renderer_back : R.string.q2_renderer_cancel,
                    false,"renderer_cancel",review ? this::back : w.dialog::cancel),-2,-2);
            w.gap(w.foot,8);
        }
        Button apply = w.action(review ? R.string.q2_renderer_review : R.string.q2_renderer_apply,
                true,"renderer_apply",this::apply);
        apply.setEnabled(canSave());
        apply.setAlpha(apply.isEnabled() ? 1f : .48f);
        apply.setMinimumWidth(w.dp(w.narrow ? 86 : 116));
        w.foot.addView(apply,-2,-2);
    }

    private void apply() {
        if (saving || !visible() || !canSave()) return;
        if (!review && needsReview()) {
            review = true;
            render();
            return;
        }
        if (current != null && !current.getAsBoolean()) {
            review = advanced = detail = false;
            status(R.string.q2_renderer_no_version,true);
            return;
        }
        saving = true;
        w.dialog.setCancelable(false);
        status(R.string.q2_renderer_saving,false);
        IO.execute(() -> {
            boolean result;
            try {
                result = (current == null || !GameSelection.forRoot(root,path).isEmpty())
                        && catalog.apply(app,global,choice,plugins,relaxed);
            } catch (RuntimeException | StackOverflowError failed) {
                result = false;
            }
            boolean ok = result;
            ui.post(() -> finish(ok));
        });
    }

    private void finish(boolean success) {
        saving = false;
        if (success && path == null && changedChoice()) RendererSelection.updateGlobal(global,choice);
        if (!visible()) return;
        if (!success) {
            review = advanced = detail = false;
            w.dialog.setCancelable(true);
            status(R.string.q2_renderer_conflict,true);
            return;
        }
        w.dialog.dismiss();
        String message = changedChoice()
                ? a.getString(R.string.q2_renderer_saved,catalog.entry(choice).info.name)
                : w.str(R.string.q2_renderer_saved_options);
        Toast.makeText(a,message,Toast.LENGTH_SHORT).show();
        if (changedChoice() && changed != null) changed.run();
    }
}
