package com.qcl.launcher.launcher.dialogs.server;

import android.app.AlertDialog;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

import com.qcl.launcher.R;
import com.qcl.launcher.launcher.MainActivity;
import com.qcl.launcher.launcher.server.DownloadSource;
import com.qcl.launcher.launcher.server.ServerConfig;
import com.qcl.launcher.launcher.server.ServerCore;
import com.qcl.launcher.launcher.server.ServerCoreVersions;
import com.qcl.launcher.launcher.server.ServerProvisioner;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/** Keep the form open through validation, download, verification, storage and recoverable failures. */
public final class ServerCreateDialog extends Dialog {
    public interface Callback { void created(ServerConfig config); }
    private final MainActivity activity;
    private final File folder;
    private final Callback callback;
    private final List<ServerCore> cores = ServerCore.gameServers();
    private final List<String> versions = new ArrayList<>();
    private ArrayAdapter<String> choices;
    private EditText name;
    private Spinner core, version;
    private TextView memText, status, warning;
    private SeekBar memory;
    private Button submit, retry;
    private ProgressBar meter;
    private CheckBox all, online;
    private AtomicBoolean request;
    private ServerCore loaded;
    private boolean loadedAll;
    private ServerProvisioner job;
    private Thread worker;

    public ServerCreateDialog(MainActivity host, File folder, Callback callback) {
        super(host, android.R.style.Theme_Material_Dialog_NoActionBar);
        this.activity = host;
        this.folder = folder;
        this.callback = callback;
        setCanceledOnTouchOutside(false);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.dialog_server_create);
        Window w = getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setDimAmount(.66f);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE |
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        name = findViewById(R.id.server_create_name);
        core = findViewById(R.id.server_create_core);
        version = findViewById(R.id.server_create_version);
        status = findViewById(R.id.server_create_status);
        online = findViewById(R.id.server_create_online_mode);
        all = findViewById(R.id.server_create_show_all);
        warning = findViewById(R.id.q2h_security);
        submit = findViewById(R.id.q2h_create);
        retry = findViewById(R.id.q2h_retry);
        meter = findViewById(R.id.q2h_meter);
        memText = findViewById(R.id.server_create_mem_label);
        memory = findViewById(R.id.server_create_mem);
        memory.setMax(android.os.Process.is64Bit() ? 60 : 8);
        memory.setProgress(4);
        memory.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int n, boolean touch) { updateMemory(); }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        updateMemory();
        List<String> labels = new ArrayList<>();
        for (ServerCore item : cores)
            labels.add(item == ServerCore.VANILLA ? activity.getString(R.string.q2h_vanilla) : item.getDisplayName());
        core.setAdapter(options(labels));
        choices = options(versions);
        version.setAdapter(choices);
        online.setOnCheckedChangeListener((b, checked) -> warning.setVisibility(checked ? View.GONE : View.VISIBLE));
        all.setOnCheckedChangeListener((b, checked) -> reload());
        core.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View row, int position, long id) {
                if (loaded != current()) reload();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        retry.setOnClickListener(v -> reload());
        submit.setOnClickListener(v -> submitServer());
        findViewById(R.id.q2h_cancel).setOnClickListener(v -> cancel());
        controls();
    }

    private ArrayAdapter<String> options(List<String> list) {
        ArrayAdapter<String> a = new ArrayAdapter<>(getContext(), R.layout.q2_host_option, list);
        a.setDropDownViewResource(R.layout.q2_host_dropdown);
        return a;
    }

    @Override protected void onStart() {
        super.onStart();
        View root = activity.getWindow().getDecorView();
        float d = activity.getResources().getDisplayMetrics().density;
        int width = root.getWidth() > 0 ? root.getWidth() : activity.getResources().getDisplayMetrics().widthPixels;
        int height = root.getHeight() > 0 ? root.getHeight() : activity.getResources().getDisplayMetrics().heightPixels;
        getWindow().setLayout(Math.min((int)(752*d), (int)(width*.95f)),
                Math.min((int)(410*d), (int)(height*.94f)));
        if (loaded == null && request == null) core.post(() -> {
            if (live() && request == null && loaded == null) reload();
        });
    }

    private boolean live() { return isShowing() && !activity.isFinishing() && !activity.isDestroyed(); }
    private int memoryMb() { return 512 + memory.getProgress() * 128; }
    private void updateMemory() { memText.setText(activity.getString(R.string.q2h_mem, memoryMb())); }
    private ServerCore current() {
        int pos = core.getSelectedItemPosition();
        return pos >= 0 && pos < cores.size() ? cores.get(pos) : null;
    }

    private void controls() {
        boolean edit = job == null;
        boolean ready = edit && request == null && loaded != null && loaded == current()
                && loadedAll == all.isChecked() && !versions.isEmpty();
        for (View v : new View[]{core, all, name, online, memory}) v.setEnabled(edit);
        version.setEnabled(ready);
        submit.setEnabled(ready);
        submit.setAlpha(ready ? 1f : .43f);
        if (edit) meter.setVisibility(request == null ? View.GONE : View.VISIBLE);
    }

    private void say(String line, boolean error) {
        status.setTextColor(error ? 0xffffc5a1 : 0xffa6eed9);
        status.setText(line);
        status.setOnClickListener(error ? v -> new AlertDialog.Builder(getContext())
                .setMessage(line).setPositiveButton(android.R.string.ok, null).show() : null);
    }

    private void reload() {
        if (job != null) return;
        final ServerCore channel = current();
        if (channel == null) return;
        if (request != null) request.set(true);
        AtomicBoolean ticket = new AtomicBoolean();
        request = ticket;
        loaded = channel;
        final boolean include = all.isChecked();
        loadedAll = include;
        versions.clear();
        choices.notifyDataSetChanged();
        meter.setIndeterminate(true);
        retry.setVisibility(View.GONE);
        say(activity.getString(R.string.q2h_versions), false);
        controls();
        new Thread(() -> {
            List<String> result = new ArrayList<>();
            String problem = "";
            try {
                LinkedHashSet<String> unique = new LinkedHashSet<>();
                for (String item : ServerCoreVersions.fetchMcVersions(channel, include, ticket)) {
                    if (item != null && !item.trim().isEmpty() && item.length() <= 96) unique.add(item);
                }
                result.addAll(unique);
            } catch (Exception e) {
                problem = reason(e);
            }
            final String details = problem;
            activity.runOnUiThread(() -> {
                if (!live() || request != ticket || ticket.get() || current() != channel || all.isChecked() != include)
                    return;
                request = null;
                versions.addAll(result);
                choices.notifyDataSetChanged();
                if (versions.isEmpty()) {
                    say(activity.getString(R.string.q2h_failed) + " " + details, true);
                    retry.setVisibility(View.VISIBLE);
                } else {
                    version.setSelection(0);
                    say(activity.getString(R.string.q2h_ready, versions.size()), false);
                }
                controls();
            });
        }, "QCL2-core-list").start();
    }

    private static String reason(Exception e) {
        String s = e.getMessage();
        if (s == null) return e.getClass().getSimpleName();
        s = s.replaceAll("https?://\\S+", "").replaceAll("[\\p{Cntrl}]+", " ").trim();
        return s.substring(0, Math.min(380, s.length()));
    }

    private static String sourceLabel(DownloadSource src) {
        return src.getLabel().replace(" 官方", "").replace(" 镜像", "");
    }

    private void submitServer() {
        if (job != null || request != null || !live()) return;
        final String title = name.getText().toString().trim();
        if (title.isEmpty()) {
            name.setError(activity.getString(R.string.q2h_required));
            name.requestFocus();
            return;
        }
        int pos = version.getSelectedItemPosition();
        final ServerCore channel = current();
        if (channel != loaded || loadedAll != all.isChecked() || pos < 0 || pos >= versions.size()) {
            reload();
            return;
        }
        final String mc = versions.get(pos);
        final boolean verify = online.isChecked();
        final int mb = memoryMb();
        final ServerProvisioner op = new ServerProvisioner();
        job = op;
        controls();
        meter.setVisibility(View.VISIBLE);
        meter.setIndeterminate(true);
        say(activity.getString(R.string.q2h_resolve), false);
        worker = new Thread(() -> {
            try {
                ServerConfig result = op.create(folder, title, channel, mc, verify, mb,
                        new ServerProvisioner.Progress() {
                    @Override public void preparing() {
                        showProgress(op, activity.getString(R.string.q2h_prepare), 0, 0);
                    }
                    @Override public void onSourceSwitch(DownloadSource failed, DownloadSource next, String why) {
                        showProgress(op, sourceLabel(next), 0, 0);
                    }
                    long nextUpdate;
                    @Override public void onProgress(DownloadSource src, long n, long total) {
                        long now = android.os.SystemClock.elapsedRealtime();
                        if (n > 0 && n != total && now < nextUpdate) return;
                        nextUpdate = now + 300;
                        String size = total > 0 ? n * 100 / total + "%" : String.format(Locale.ROOT,"%.1f MiB",n/1048576.0);
                        showProgress(op, activity.getString(R.string.q2h_progress, sourceLabel(src), size), n, total);
                    }
                });
                activity.runOnUiThread(() -> {
                    if (job != op || !live()) return;
                    worker = null;
                    job = null;
                    dismiss();
                    callback.created(result);
                });
            } catch (Exception error) {
                activity.runOnUiThread(() -> {
                    if (job != op || !live()) return;
                    worker = null;
                    job = null;
                    controls();
                    say(activity.getString(R.string.q2h_error, reason(error)), true);
                });
            }
        }, "QCL2-server-create");
        worker.start();
    }

    private void showProgress(ServerProvisioner op, String line, long n, long total) {
        activity.runOnUiThread(() -> {
            if (!live() || op != job) return;
            meter.setIndeterminate(total <= 0);
            if (total > 0) meter.setProgress((int)(n * 1000 / total));
            say(line, false);
        });
    }

    @Override public void cancel() {
        if (job != null && !job.cancel()) return; // commit won the race; let its result update the list
        super.cancel();
    }

    @Override protected void onStop() {
        if (request != null) request.set(true);
        if (job != null) job.cancel();
        if (worker != null) worker.interrupt();
        request = null;
        worker = null;
        job = null;
        super.onStop();
    }
}
