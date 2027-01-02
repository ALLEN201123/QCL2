package com.qcl.launcher.launcher.q2;

import android.content.Context;
import android.content.pm.PackageManager;

import com.qcl.launcher.launcher.launch.RendererCompat;
import com.qcl.launcher.launcher.launch.SfpewLayer;
import com.qcl.launcher.launcher.setting.game.PrivateGameSetting;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** A single background snapshot. Never initialize a driver or enumerate packages on the UI thread. */
final class RendererCatalog {
    static final class Entry {
        final RendererCompat.Info info;
        final String directory;
        final boolean builtin;
        final boolean inRange;
        final boolean needsLayer;
        final boolean needsVulkan;

        Entry(Context c, RendererCompat.Info info, String path, String game, RendererVersion version) {
            this.info = info;
            String builtIn = RendererCompat.findBuiltinRendererLibDir(c, info.id);
            String resolved = builtIn;
            if (resolved == null) {
                try {
                    resolved = RendererCompat.resolveRendererLibDir(c, info.id, path, game);
                } catch (RuntimeException unavailable) {
                    // A plugin can disappear mid-scan; this must not disable the other choices.
                }
            }
            builtin = builtIn != null;
            directory = present(resolved, info.glName) ? resolved : null;
            inRange = version == null || version.supports(info);
            needsLayer = "mg".equals(info.id) && version != null && version.needsFixedPipeline()
                    && !SfpewLayer.isFpeEmulatorModPresent();
            needsVulkan = "zink".equals(info.id) && !advertisesVulkan(c);
        }

        private static boolean advertisesVulkan(Context c) {
            try {
                return c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION);
            } catch (RuntimeException unknown) {
                return false;
            }
        }

        boolean available() { return directory != null; }
    }

    final List<Entry> entries = new ArrayList<>();
    final RendererSelection.Profile profile;
    final RendererVersion version;
    final Entry inherited;
    final String path, root, current, globalId, saved;
    final boolean fixed, layer, plugins, relaxed;

    RendererCatalog(Context c, PrivateGameSetting global, String path, String root) throws IOException {
        this.path = path;
        this.root = root;
        fixed = RendererSelection.nougat();
        version = path == null ? null : RendererVersion.inspect(RendererSelection.directory(path));
        profile = fixed ? null : new RendererSelection.Profile(path, global);
        PrivateGameSetting local = profile == null ? null : profile.local;
        globalId = RendererSelection.effective(global, null);
        current = RendererSelection.effective(global, local);
        saved = !fixed && path != null && (!RendererSelection.active(local)
                || RendererSelection.blank(RendererSelection.id(local))) ? "" : current;
        layer = !fixed && SfpewLayer.isAvailable(c)
                && present(c.getApplicationInfo().nativeLibraryDir, SfpewLayer.LIB_NAME);
        plugins = layer && SfpewLayer.isPluginLayerEnabled(c);
        relaxed = layer && SfpewLayer.isRelaxedContextEnabled(c);
        for (RendererCompat.Info info : RendererCompat.ALL) {
            if (fixed && !RendererSelection.HOLY.equals(info.id)) continue;
            entries.add(probe(c, global, info, false));
        }
        // The current global renderer and an override may look in different custom folders.
        RendererCompat.Info fallback = RendererCompat.find(globalId);
        inherited = path != null && !fixed && fallback != null
                ? (profile.local != null && !RendererSelection.active(profile.local)
                   ? probe(c,global,fallback,true) : entry(globalId)) : null;
    }

    private Entry probe(Context c, PrivateGameSetting global, RendererCompat.Info info, boolean inherit) {
        PrivateGameSetting local = profile == null ? null : profile.local;
        // Selecting a specific renderer activates the saved version directory. Following the
        // global renderer on an already-active profile still uses that profile's JVM and folder.
        PrivateGameSetting s = local != null && (!inherit || RendererSelection.active(local)) ? local : global;
        String base = path == null ? root : RendererCompat.gameDirOf(path);
        String game = base;
        if (s != null && s.gameDirSetting != null) {
            String dir = PrivateGameSetting.getGameDir(base, path, s.gameDirSetting);
            if (!RendererSelection.blank(dir)) game = dir;
        }
        return new Entry(c, info, path, game, version);
    }

    private static boolean present(String dir, String name) {
        if (RendererSelection.blank(dir) || RendererSelection.blank(name)) return false;
        try {
            File file = new File(dir, name);
            if (file.isFile()) return file.length() > 0 && file.canRead();
            File[] all = new File(dir).listFiles();
            if (all != null) for (File f : all) {
                if (name.equalsIgnoreCase(f.getName()) && f.isFile() && f.length() > 0 && f.canRead())
                    return true;
            }
        } catch (SecurityException ignored) {}
        return false;
    }

    Entry entry(String choice) {
        if (choice.isEmpty()) return inherited;
        String id = choice;
        for (Entry e : entries) if (e.info.id.equals(id)) return e;
        return null;
    }

    boolean enablesProfile(String choice) {
        return profile != null && path != null && !choice.isEmpty()
                && !RendererSelection.active(profile.local);
    }

    /** Re-check volatile state just before writing. Empty choice is always renderer-only inheritance. */
    synchronized boolean apply(Context c, PrivateGameSetting global, String choice,
            boolean usePlugins, boolean relax) {
        if (fixed || global == null || profile == null) return false;
        boolean change = !saved.equals(choice);
        boolean options = plugins != usePlugins || relaxed != relax;
        if (!change && !options) return false;
        if (!change) {
            try {
                if (!profile.unchanged()) return false;
            } catch (IOException removed) {
                return false;
            }
        }
        if (options && (!layer || !SfpewLayer.isAvailable(c)
                || !present(c.getApplicationInfo().nativeLibraryDir,SfpewLayer.LIB_NAME)
                || plugins != SfpewLayer.isPluginLayerEnabled(c)
                || relaxed != SfpewLayer.isRelaxedContextEnabled(c))) return false;
        if (change) {
            Entry picked = entry(choice);
            if (picked == null || !picked.available() || !globalId.equals(RendererSelection.effective(global, null)))
                return false;
            Entry now = probe(c, global, picked.info, choice.isEmpty());
            if (!picked.directory.equals(now.directory) || picked.needsVulkan != now.needsVulkan
                    || picked.needsLayer != now.needsLayer) return false;
            if (path != null) {
                try {
                    RendererVersion latest = RendererVersion.inspect(RendererSelection.directory(path));
                    if (!version.name.equals(latest.name) || version.known() != latest.known()
                            || version.supports(picked.info) != latest.supports(picked.info)) return false;
                } catch (IOException removed) {
                    return false;
                }
            }
            if (!RendererSelection.commit(profile, choice, choice.isEmpty())) return false;
        }
        if (plugins != usePlugins) SfpewLayer.setPluginLayerEnabled(c, usePlugins);
        if (relaxed != relax) SfpewLayer.setRelaxedContextEnabled(c, relax);
        return true;
    }
}
