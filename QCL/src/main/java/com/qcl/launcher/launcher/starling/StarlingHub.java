package com.qcl.launcher.launcher.starling;


import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.widget.Toast;

import com.qcl.launcher.R;
import com.qcl.launcher.utils.LocaleUtils;

import java.io.File;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static com.qcl.launcher.launcher.starling.StarlingCatalog.*;
import static com.qcl.launcher.launcher.starling.StarlingPanel.*;
import static com.qcl.launcher.launcher.starling.StarlingTrust.MIN_SDK;

/** A native-app picker, independent of QCL's Java account, game folder and JVM boot sequence. */
public final class StarlingHub extends Activity {
    private static final int PICK = 1743, FOLDER = 1744;
    private static final int IDLE = 0, SCAN = 1, FETCH = 2, INSTALL = 3, COPY = 4;
    private Uri pack;
    private java.util.concurrent.Future<?> transfer;
    private final ExecutorService pool = Executors.newSingleThreadExecutor();
    private final EnumMap<Source, Release> known = new EnumMap<>(Source.class);
    private StarlingNetwork active;
    private StarlingPackage bridge;
    private StarlingPanel ui;
    private Source source, pickedFor;
    private Release release;
    private String abi;
    private String installedName;
    private boolean installed, blocked, same, cached, onlineFailed, first = true;
    private int task;
    private int notice;

    public static void open(Activity from) {
        from.startActivity(new Intent(from, StarlingHub.class));
    }

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleUtils.setLanguage(base));
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        bridge = new StarlingPackage(this);
        ui = new StarlingPanel(this);
        ui.refresh.setOnClickListener(v -> scan(true));
        ui.download.setOnClickListener(v -> {
            if (cached && !bridge.installerAllowed()) {
                notice = R.string.q2s_permit;
                render();
                dispatch(() -> bridge.installation(null));
            } else {
                fetch();
            }
        });
        ui.stop.setOnClickListener(v -> {
            stop();
            notice = R.string.q2s_cancelled;
            render();
        });
        ui.play.setOnClickListener(v -> dispatch(() -> bridge.launch(source)));
        ui.diagnostics.setOnClickListener(v -> dispatch(() -> bridge.diagnostics(source)));
        ui.files.setOnClickListener(v -> {
            try {
                startActivity(bridge.documents(source));
            } catch (ActivityNotFoundException noFiles) {
                choose(true);
            } catch (RuntimeException denied) {
                unavailable();
            }
        });
        ui.pick.setOnClickListener(v -> choose(false));
        ui.notes.setOnClickListener(v -> details());
        Source preferred = ARM64.equals(Source.UPSTREAM.abi(Build.SUPPORTED_ABIS)) ? Source.CHINESE : Source.UPSTREAM;
        if (state != null) {
            preferred = Source.values()[state.getInt("channel", preferred.ordinal())];
            pack = state.getParcelable("pack");
            if (state.containsKey("pick")) pickedFor = Source.values()[state.getInt("pick")];
        }
        select(preferred);
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putInt("channel", source.ordinal());
        if (pack != null) out.putParcelable("pack", pack);
        if (pickedFor != null) out.putInt("pick", pickedFor.ordinal());
        super.onSaveInstanceState(out);
    }

    @Override protected void onResume() {
        super.onResume();
        if (!first && task == IDLE) scan(false);
        first = false;
    }

    @Override protected void onDestroy() {
        stop();
        pool.shutdownNow();
        super.onDestroy();
    }

    private void stop() {
        if (transfer != null) transfer.cancel(true);
        transfer = null;
        if (active != null) active.cancel();
        active = null;
        task = IDLE;
    }

    private StarlingNetwork begin(int job) {
        stop();
        task = job;
        notice = 0;
        active = new StarlingNetwork();
        render();
        return active;
    }

    private void post(StarlingNetwork token, Runnable next) {
        runOnUiThread(() -> {
            if (token == active && !isFinishing() && !isDestroyed()) next.run();
        });
    }

    void select(Source s) {
        if (task == FETCH || task == INSTALL || task == COPY || source == s) return;
        source = s;
        abi = s.abi(Build.SUPPORTED_ABIS);
        release = known.get(s);
        if (release == null && abi != null) release = StarlingTrust.bundled(s, abi);
        installed = blocked = cached = same = onlineFailed = false;
        installedName = "";
        scan(!known.containsKey(s));
    }

    private boolean compatible() {
        return abi != null && Build.VERSION.SDK_INT >= MIN_SDK;
    }

    private void scan(boolean refresh) {
        if (task == FETCH || task == INSTALL || task == COPY) return;
        if (!compatible()) {
            stop();
            notice = 0;
            render();
            return;
        }
        final Release initial = release;
        final Source channel = source;
        final StarlingNetwork token = begin(SCAN);
        pool.execute(() -> {
            try {
                PackageInfo info = bridge.installed(channel);
                String version = info == null ? "" : String.valueOf(info.versionName);
                String hash = null;
                if (info != null) {
                    try {
                        hash = token.digest(new File(info.applicationInfo.sourceDir));
                    } catch (IOException unreadable) {
                        // A split app or an inaccessible base APK is not proof of a version match.
                    }
                }
                final String local = hash;
                post(token, () -> {
                    installed = info != null;
                    installedName = version;
                    same = initial.matches(local);
                    blocked = false;
                    render(); // installed apps remain launchable without waiting for a network response
                });
                Release fresh = refresh ? token.refresh(initial) : initial;
                boolean matches = fresh.matches(local);
                boolean ready = false;
                if (!matches) {
                    try {
                        ready = token.validCache(bridge.directory(), fresh, bridge, info != null) != null;
                    } catch (IOException badCache) {
                        // Never enable install for a failed cache check.
                    }
                }
                final boolean verified = ready;
                post(token, () -> {
                    if (refresh) onlineFailed = fresh == initial;
                    if (!onlineFailed) known.put(channel, fresh);
                    release = fresh;
                    same = matches;
                    cached = verified;
                    task = IDLE;
                    active = null;
                    render();
                });
            } catch (RuntimeException | IOException problem) {
                post(token, () -> {
                    installed = false;
                    blocked = true;
                    task = IDLE;
                    active = null;
                    render();
                });
            }
        });
    }

    private void fetch() {
        if (task != IDLE || !compatible() || blocked || same) return;
        final Release target = release;
        final boolean install = cached;
        final boolean patch = installed;
        final StarlingNetwork token = begin(install ? INSTALL : FETCH);
        ui.meter.setIndeterminate(true);
        ui.meterText.setText("");
        pool.execute(() -> {
            try {
                File f = install ? token.validCache(bridge.directory(), target, bridge, patch)
                        : token.download(bridge.directory(), target, patch, bridge, new StarlingNetwork.Progress() {
                            long next;
                            @Override public void update(long n, long total) {
                                long now = SystemClock.elapsedRealtime();
                                if (now < next && n != total) return;
                                next = now + 180;
                                post(token, () -> progress(n, total));
                            }
                        });
                if (f == null) throw new IOException("Cache");
                post(token, () -> {
                    cached = true;
                    active = null;
                    task = IDLE;
                    notice = install ? R.string.q2s_confirm : R.string.q2s_verified;
                    render();
                    if (install) dispatch(() -> bridge.installation(f));
                });
            } catch (IOException | RuntimeException failure) {
                post(token, () -> {
                    active = null;
                    task = IDLE;
                    cached = false;
                    notice = "Downgrade".equals(failure.getMessage()) ? R.string.q2s_old
                            : "Space".equals(failure.getMessage()) ? R.string.q2s_space : R.string.q2s_failed;
                    render();
                });
            }
        });
    }

    private void progress(long bytes, long total) {
        ui.meter.setIndeterminate(total <= 0);
        String text = String.format(Locale.ROOT, "%.1f MiB", bytes / 1048576.0);
        if (total > 0) {
            ui.meter.setProgress((int)(bytes * 1000 / total));
            text += String.format(Locale.ROOT, " / %.1f MiB    %d%%", total / 1048576.0, bytes * 100 / total);
        }
        ui.meterText.setText(text);
    }

    private static void show(View v, boolean visible) { v.setVisibility(visible ? View.VISIBLE : View.GONE); }

    private void render() {
        boolean busy = task == FETCH || task == INSTALL || task == COPY;
        boolean canInstall = compatible() && !blocked;
        ui.select(source, !busy);
        enable(ui.refresh, task == IDLE && compatible());
        ui.heading.setText(ui.titles[source.ordinal()]);
        String device = "Android " + Build.VERSION.RELEASE + "   /   " +
                (abi == null ? Build.SUPPORTED_ABIS[0] : abi);
        ui.device.setText(device);
        boolean gpu = getPackageManager().hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION, 0x400003);
        ui.warning.setText(gpu ? "Vulkan  ✓" : getString(R.string.q2s_gpu));
        ui.warning.setTextColor(gpu ? MINT : GOLD);
        String version = "";
        if (release != null) {
            version = release.version + "   ·   " + release.full.label;
            int label = release.origin == Origin.BUNDLED ? R.string.q2s_built :
                    release.origin == Origin.SITE ? R.string.q2s_web : R.string.q2s_github;
            version += "   ·   " + getString(label);
        }
        ui.version.setText(version);
        show(ui.version, release != null);
        String state = installed ? (same ? getString(R.string.q2s_same)
                : getString(R.string.q2s_installed, installedName)) : getString(R.string.q2s_fresh);
        ui.status.setText(canInstall ? state : StarlingTrust.packageName(source));
        int text = Build.VERSION.SDK_INT < MIN_SDK ? R.string.q2s_low : abi == null ? R.string.q2s_wrong_abi :
                blocked ? R.string.q2s_blocked : task == SCAN ? R.string.q2s_checking :
                task == COPY ? R.string.q2s_copying : task == INSTALL ? R.string.q2s_loading : task == FETCH ? R.string.q2s_saving :
                notice != 0 ? notice : cached ? R.string.q2s_verified : onlineFailed ? R.string.q2s_offline : 0;
        show(ui.message, text != 0);
        if (text != 0) {
            ui.message.setText(text);
            ui.message.setTextColor(text == R.string.q2s_verified || text == R.string.q2s_copied || task != IDLE ? MINT : GOLD);
        }
        show(ui.meter, busy);
        show(ui.meterText, task == FETCH);
        show(ui.stop, busy);
        show(ui.play, installed && !busy && canInstall);
        show(ui.download, !busy && canInstall && !same);
        enable(ui.download, task == IDLE);
        ui.download.setText(cached ? (bridge.installerAllowed() ? R.string.q2s_install : R.string.q2s_allow)
                : notice == R.string.q2s_failed ? R.string.q2s_retry : R.string.q2s_download);
        ui.download.setBackgroundResource(installed ? R.drawable.q2_minor : R.drawable.q2_launch);
        ui.download.setTextColor(installed ? WHITE : INK);
        show(ui.tools, installed && canInstall && !busy);
        boolean small = "x86".equals(abi) || "armeabi-v7a".equals(abi);
        // Some x86 devices advertise ARM through a translation layer. Installing an
        // ARM64 APK there does not imply that its native graphics engine will run.
        boolean translated = ARM64.equals(abi) && !abi.equals(Source.UPSTREAM.abi(Build.SUPPORTED_ABIS));
        show(ui.subtitle, small || translated);
        ui.subtitle.setText(translated ? R.string.q2s_translation : R.string.q2s_limited);
    }

    private interface Link { Intent intent(); }
    private void dispatch(Link link) {
        try { startActivity(link.intent()); }
        catch (RuntimeException unavailable) { unavailable(); }
    }

    private void unavailable() {
        Toast.makeText(this, R.string.q2s_unavailable, Toast.LENGTH_LONG).show();
    }

    void web(String url) {
        dispatch(() -> new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE));
    }

    private void details() {
        Release r = release;
        if (r == null) {
            web(source.releases());
            return;
        }
        String msg = StarlingTrust.packageName(r.source) + "\n" + r.tag + "   ·   " + r.abi
                + "\n\nSHA-256\n" + r.full.sha256;
        if (r.update != null) msg += "\n\nΔ  SHA-256\n" + r.update.sha256;
        if (!r.notes.isEmpty()) msg += "\n\n" + r.notes.substring(0, Math.min(1800, r.notes.length()));
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(R.string.q2s_details).setMessage(msg)
                .setPositiveButton(R.string.q2s_release, (d, i) -> web(r.source.page(r.tag)))
                .setNegativeButton(android.R.string.ok, null).show();
    }

    private void choose(boolean directory) {
        if (!installed || pickedFor != null) return;
        try {
            pickedFor = source;
            startActivityForResult(bridge.pick(source, directory), PICK);
        } catch (RuntimeException absent) {
            pickedFor = null;
            unavailable();
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != PICK && request != FOLDER) return;
        final Uri file = pack;
        pack = null;
        final Source dst = pickedFor;
        pickedFor = null;
        if (result != RESULT_OK || data == null || dst == null || dst != source) return;
        Uri uri = data.getData();
        if (request == FOLDER) {
            if (file != null && StarlingPacks.accepts(dst, uri)) copyPack(dst, file, uri);
            else Toast.makeText(this, R.string.q2s_folder, Toast.LENGTH_LONG).show();
            return;
        }
        if (uri == null || !"content".equals(uri.getScheme())) {
            unavailable();
            return;
        }
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(R.string.q2s_ask)
                .setItems(new String[]{getString(R.string.q2s_receive), getString(R.string.q2s_share),
                        getString(R.string.q2s_direct)}, (dialog, index) -> {
                    if (index < 2) dispatch(() -> bridge.handOff(dst, uri, index == 1));
                    else folder(dst, uri);
                })
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    private void folder(Source dst, Uri uri) {
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(R.string.q2s_direct).setMessage(R.string.q2s_folder)
                .setPositiveButton(android.R.string.ok, (d, i) -> {
                    try {
                        pack = uri;
                        pickedFor = dst;
                        startActivityForResult(StarlingPacks.destination(dst), FOLDER);
                    } catch (RuntimeException absent) {
                        pack = null;
                        pickedFor = null;
                        unavailable();
                    }
                }).setNegativeButton(android.R.string.cancel, null).show();
    }

    private void copyPack(Source dst, Uri file, Uri tree) {
        StarlingNetwork token = begin(COPY);
        ui.meter.setIndeterminate(true);
        transfer = pool.submit(() -> {
            boolean verified = false;
            try {
                StarlingPacks.copy(getApplicationContext(), bridge, dst, file, tree);
                verified = true;
            } catch (IOException | RuntimeException ignored) {
                // Only the verification result may reach the UI, never an external URI or path.
            }
            final int result = verified ? R.string.q2s_copied : R.string.q2s_pack_failed;
            post(token, () -> {
                transfer = null;
                task = IDLE;
                active = null;
                notice = result;
                render();
            });
        });
    }
}
