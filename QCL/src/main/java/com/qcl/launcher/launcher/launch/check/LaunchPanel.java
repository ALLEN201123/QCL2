package com.qcl.launcher.launcher.launch.check;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import com.qcl.launcher.R;
import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;

/** Presentation only. Never infer a successful check (or grant launch) from UI state. */
public final class LaunchPanel {
    private enum State {
        ACTIVE(R.drawable.q2_run_active, R.string.q2_run_active, R.color.colorLinkBlue),
        WAITING(R.drawable.q2_run_waiting, R.string.q2_run_waiting, R.color.qcl_detail),
        DONE(R.drawable.q2_run_done, R.string.q2_run_done, R.color.colorLinkBlue),
        NOTICE(R.drawable.q2_run_caution, R.string.q2_run_caution, R.color.q2_caution),
        SKIPPED(R.drawable.q2_run_caution, R.string.q2_run_skipped, R.color.q2_caution),
        ERROR(R.drawable.q2_run_failed, R.string.q2_run_failed, R.color.q2_failure),
        STOPPED(R.drawable.q2_run_stopped, R.string.q2_run_stopped, R.color.qcl_detail);
        final int glyph, label, tint;
        State(int glyph, int label, int tint) {
            this.glyph = glyph; this.label = label; this.tint = tint;
        }
        boolean settled() { return this == DONE || this == NOTICE || this == SKIPPED; }
    }

    private final Map<Integer, Step> steps = new LinkedHashMap<>();
    private final Context context;
    private final TextView phase, count, message, speed;
    private final Button cancel;
    private final ProgressBar progress;
    private final ScrollView list;
    private boolean terminal;

    private final class Step {
        final ImageView icon;
        final TextView label;
        final View row;
        State state;
        Step(Dialog dialog, int id, int text, State initial) {
            icon = dialog.findViewById(id);
            label = dialog.findViewById(text);
            row = (View) icon.getParent();
            steps.put(id, this);
            set(initial);
        }
        void set(State value) {
            state = value;
            icon.setImageResource(value.glyph);
            int color = context.getColor(value.tint);
            icon.setImageTintList(ColorStateList.valueOf(color));
            label.setTextColor(color);
            label.setText(value.label);
        }
    }

    public LaunchPanel(Dialog dialog, String path) {
        context = dialog.getContext();
        list = dialog.findViewById(R.id.check_scroll);
        phase = dialog.findViewById(R.id.q2_run_phase);
        count = dialog.findViewById(R.id.q2_run_count);
        progress = dialog.findViewById(R.id.q2_run_progress);
        message = dialog.findViewById(R.id.q2_run_message);
        speed = dialog.findViewById(R.id.download_speed_text);
        cancel = dialog.findViewById(R.id.cancel_launch_game);
        TextView version = dialog.findViewById(R.id.q2_run_version);
        String name = path == null ? "" : new File(path).getName();
        version.setText(name.isEmpty() ? context.getString(R.string.q2_run_title) : name);
        size(dialog);
        new Step(dialog, R.id.check_java_state, R.id.check_java_status, State.ACTIVE);
        new Step(dialog, R.id.check_vulkan_state, R.id.check_vulkan_status, State.ACTIVE);
        new Step(dialog, R.id.check_game_version_state, R.id.check_game_version_status, State.ACTIVE);
        new Step(dialog, R.id.check_mod_state, R.id.check_mod_status, State.ACTIVE);
        new Step(dialog, R.id.check_account_state, R.id.check_account_status, State.ACTIVE);
        new Step(dialog, R.id.check_lib_state, R.id.check_lib_status, State.ACTIVE);
        new Step(dialog, R.id.check_launch_state, R.id.check_launch_status, State.WAITING);
        refresh();
    }

    private void size(Dialog dialog) {
        Window w = dialog.getWindow();
        if (w == null) return;
        DisplayMetrics dm = context.getResources().getDisplayMetrics();
        int width = Math.min(dm.widthPixels, Math.round(context.getResources().getConfiguration().screenWidthDp * dm.density));
        int height = Math.min(dm.heightPixels, Math.round(context.getResources().getConfiguration().screenHeightDp * dm.density));
        if (width < 1) width = dm.widthPixels;
        if (height < 1) height = dm.heightPixels;
        boolean stacked = width / dm.density < 500 && height > width;
        w.setGravity(Gravity.CENTER);
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setDimAmount(.48f);
        w.setLayout(Math.min(Math.round(680 * dm.density), Math.round(width * .95f)),
                Math.min(Math.round((stacked ? 630 : 390) * dm.density), Math.round(height * .94f)));
        if (stacked) {
            LinearLayout root = dialog.findViewById(R.id.q2_run_panel);
            root.setOrientation(LinearLayout.VERTICAL);
            View main = dialog.findViewById(R.id.q2_run_main);
            main.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 2));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, 0, 3);
            params.topMargin = Math.round(dm.density * 6);
            list.setLayoutParams(params);
        }
    }

    private void refresh() {
        int total = 0, complete = 0;
        for (Step item : steps.values()) {
            if (item.row.getVisibility() != View.VISIBLE) continue;
            total++;
            if (item.state.settled()) complete++;
        }
        progress.setMax(total);
        progress.setProgress(complete);
        count.setText(context.getString(R.string.q2_run_count, complete, total));
    }

    public void mark(int id, boolean ok) {
        if (terminal) return;
        steps.get(id).set(ok ? State.DONE : State.NOTICE);
        if (id == R.id.check_lib_state) speed.setVisibility(View.GONE);
        refresh();
        if (id == R.id.check_launch_state && ok) {
            phase.setText(R.string.q2_run_ready);
            terminal = true;
        }
    }

    public void skip(int id) {
        if (terminal) return;
        steps.get(id).set(State.SKIPPED);
        refresh();
    }

    public void downloading(String rate) {
        if (terminal || steps.get(R.id.check_lib_state).state != State.ACTIVE) return;
        speed.setText(rate);
        speed.setVisibility(View.VISIBLE);
        steps.get(R.id.check_lib_state).label.setText(R.string.q2_run_downloading);
    }

    public void starting() {
        if (terminal) return;
        Step launch = steps.get(R.id.check_launch_state);
        launch.set(State.ACTIVE);
        launch.label.setText(R.string.q2_run_starting);
        phase.setText(R.string.q2_run_starting);
        list.post(() -> { if (!terminal) list.fullScroll(View.FOCUS_DOWN); });
    }

    public void failed(int id, String explanation) {
        if (terminal) return;
        terminal = true;
        for (Step item : steps.values()) {
            if (item.icon.getId() == id) item.set(State.ERROR);
            else if (!item.state.settled()) item.set(State.STOPPED);
        }
        phase.setText(R.string.q2_run_error);
        phase.setTextColor(context.getColor(R.color.q2_failure));
        progress.setProgressTintList(ColorStateList.valueOf(context.getColor(R.color.q2_failure)));
        speed.setVisibility(View.GONE);
        cancel.setText(R.string.q2_run_close);
        message.setText(explanation == null || explanation.trim().isEmpty()
                ? context.getString(R.string.q2_run_retry) : explanation);
        message.setVisibility(View.VISIBLE);
        refresh();
        list.scrollTo(0, 0);
        list.post(() -> list.scrollTo(0, 0));
    }
}
