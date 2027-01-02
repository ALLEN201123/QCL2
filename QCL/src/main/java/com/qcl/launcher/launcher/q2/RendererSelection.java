package com.qcl.launcher.launcher.q2;

import android.os.Build;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.qcl.launcher.launcher.launch.RendererCompat;
import com.qcl.launcher.launcher.setting.game.PrivateGameSetting;
import com.qcl.launcher.launcher.setting.game.child.PojavLauncherSetting;
import com.qcl.launcher.manifest.AppManifest;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.nio.charset.StandardCharsets;

/** The picker edits exactly one profile. Opening, browsing and cancelling must leave it intact. */
public final class RendererSelection {
    static final String HOLY = "opengles2", KRYPTON = "ng_gl4es";
    private static final Gson JSON = new Gson();
    private static final int LIMIT = 1024 * 1024;

    private RendererSelection() {}

    static boolean nougat() { return Build.VERSION.SDK_INT < 26; }

    public static boolean usesGl4es(String id) { return HOLY.equals(id) || KRYPTON.equals(id); }

    static String id(PrivateGameSetting s) {
        return s == null || s.pojavLauncherSetting == null ? null : s.pojavLauncherSetting.renderer;
    }

    static boolean blank(String value) { return value == null || value.trim().isEmpty(); }

    public static boolean active(PrivateGameSetting s) { return s != null && (s.forceEnable || s.enable); }

    static String effective(PrivateGameSetting global, PrivateGameSetting local) {
        if (nougat()) return HOLY;
        String choice = active(local) ? id(local) : null;
        if (blank(choice)) choice = id(global);
        return blank(choice) ? RendererCompat.defaultRendererId() : choice;
    }

    private static byte[] bytes(File f) throws IOException {
        long size = f.length();
        if (!f.isFile() || size <= 0 || size > LIMIT) throw new IOException("Invalid profile");
        byte[] data = new byte[(int)size];
        try (FileInputStream in = new FileInputStream(f)) {
            int n = 0;
            while (n < data.length) {
                int got = in.read(data,n,data.length-n);
                if (got <= 0) throw new IOException("Short profile");
                n += got;
            }
            if (in.read() != -1) throw new IOException("Profile changed");
        }
        return data;
    }

    private static JsonObject read(byte[] data) throws IOException {
        String source = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(data)).toString();
        return JsonParser.parseString(source).getAsJsonObject();
    }

    static File directory(String path) throws IOException {
        String value = path == null ? AppManifest.SETTING_DIR : path;
        if (blank(value)) throw new IOException("No profile directory");
        File dir = new File(value);
        if (!dir.isAbsolute() || !dir.isDirectory() || dir.getParentFile() == null
                || ".".equals(dir.getName()) || "..".equals(dir.getName()))
            throw new IOException("Missing profile directory");
        File actual = dir.getCanonicalFile();
        if (!new File(dir.getParentFile().getCanonicalFile(),dir.getName()).equals(actual))
            throw new IOException("Redirected version directory");
        return actual;
    }

    private static File target(String path) throws IOException {
        File f = new File(directory(path), path == null ? "private_game_setting.json" : "qcl.cfg");
        if (!f.equals(f.getCanonicalFile()) || (f.exists() && !f.isFile()))
            throw new IOException("Invalid profile target");
        return f;
    }

    public static boolean complete(PrivateGameSetting s) {
        return s != null && s.gameDirSetting != null && s.ramSetting != null
                && s.javaSetting != null && s.boatLauncherSetting != null;
    }

    public static PrivateGameSetting version(String path) {
        if (blank(path)) return null;
        try {
            File file = target(path);
            if (!file.exists()) return null;
            PrivateGameSetting settings = JSON.fromJson(read(bytes(file)), PrivateGameSetting.class);
            return complete(settings) ? settings : null;
        } catch (IOException | RuntimeException | StackOverflowError malformed) {
            return null;
        }
    }

    public static String current(PrivateGameSetting global, String path) {
        return nougat() ? HOLY : effective(global, version(path));
    }

    public static String label(PrivateGameSetting global, PrivateGameSetting local) {
        String id = effective(global, local);
        RendererCompat.Info info = RendererCompat.find(id);
        return info == null ? id : info.name;
    }

    /** Pin the path and original bytes; never recreate a removed version or overwrite a newer edit. */
    static final class Profile {
        final String path;
        final File file;
        final JsonObject document;
        final PrivateGameSetting local;
        final boolean existed, initialized;
        final byte[] original;

        Profile(String path, PrivateGameSetting global) throws IOException {
            this.path = path;
            file = target(path);
            existed = file.exists();
            original = existed ? bytes(file) : null;
            // 1.0.6 could write exactly "null" while binding sliders with no local settings.
            // Only this exact sentinel can be initialized, and only after explicit confirmation.
            initialized = existed && !(path != null && Arrays.equals(original,
                    "null".getBytes(StandardCharsets.UTF_8)));
            if (!initialized && global == null) throw new IOException("Missing global defaults");
            document = initialized ? read(original) : JSON.toJsonTree(global).getAsJsonObject();
            PrivateGameSetting parsed = JSON.fromJson(document, PrivateGameSetting.class);
            if (!complete(parsed)) throw new IOException("Incomplete profile");
            local = path == null || !initialized ? null : parsed;
        }

        boolean unchanged() throws IOException {
            return file.equals(target(path)) && existed == file.exists()
                    && (!existed || Arrays.equals(original,bytes(file)));
        }
    }

    /** A missing version directory is NOT a request to change the global renderer. */
    static boolean save(PrivateGameSetting global, String path, String renderer) {
        if (nougat() || RendererCompat.find(renderer) == null) return false;
        try {
            Profile p = new Profile(path,global);
            // Silent/programmatic calls must not replace a damaged 1.0.6 sentinel.
            if ((path == null && global == null) || (p.existed && !p.initialized)) return false;
            if (!commit(p,renderer,false)) return false;
            if (path == null) updateGlobal(global,renderer);
            return true;
        } catch (IOException | RuntimeException | StackOverflowError error) {
            return false;
        }
    }

    static void updateGlobal(PrivateGameSetting global, String id) {
        if (global == null) return;
        if (global.pojavLauncherSetting == null)
            global.pojavLauncherSetting = new PojavLauncherSetting(true,id,"default");
        else global.pojavLauncherSetting.renderer = id;
    }

    /** Empty renderer on an active local profile inherits only the renderer, not JVM/RAM/controls. */
    static synchronized boolean commit(Profile p, String renderer, boolean inherit) {
        if (nougat() || p == null) return false;
        if (inherit ? (p.path == null || !active(p.local)) : RendererCompat.find(renderer) == null)
            return false;
        try {
            if (!p.unchanged()) return false;
            JsonObject obj = p.document.deepCopy();
            if (p.path != null && !active(p.local)) {
                if (!p.initialized) obj.addProperty("forceEnable", false);
                obj.addProperty("enable", true);
            }
            String value = inherit ? "" : renderer;
            if (!obj.has("pojavLauncherSetting") || obj.get("pojavLauncherSetting").isJsonNull()) {
                obj.add("pojavLauncherSetting", JSON.toJsonTree(new PojavLauncherSetting(true,value,"default")));
            } else {
                obj.getAsJsonObject("pojavLauncherSetting").addProperty("renderer",value);
            }
            return persist(p,obj);
        } catch (IOException | RuntimeException | StackOverflowError failure) {
            return false;
        }
    }

    /** Preserve extra keys and the global defaults when toggling version isolation. */
    public static synchronized boolean setVersionEnabled(PrivateGameSetting defaults,
                                                        String path, boolean enabled) {
        if (blank(path)) return false;
        try {
            Profile p = new Profile(path,defaults);
            if (!enabled && (p.local == null || p.local.forceEnable)) return false;
            JsonObject obj = p.document.deepCopy();
            if (!p.initialized) obj.addProperty("forceEnable",false);
            obj.addProperty("enable",enabled);
            return persist(p,obj);
        } catch (IOException | RuntimeException | StackOverflowError invalid) {
            return false;
        }
    }

    private static boolean persist(Profile p, JsonObject obj) throws IOException {
        byte[] raw = obj.toString().getBytes(StandardCharsets.UTF_8);
        if (raw.length > LIMIT) return false;
        File tmp = File.createTempFile(".qcl-renderer-", ".tmp", p.file.getParentFile());
        try {
            try (FileOutputStream stream = new FileOutputStream(tmp)) {
                stream.write(raw);
                stream.getFD().sync();
            }
            if (!Arrays.equals(raw,bytes(tmp)) || !p.unchanged()) return false;
            // rename(2) atomically replaces an existing file on the same filesystem.
            // Supported since API 21; no java.nio.file references on Android 7.
            try {
                android.system.Os.rename(tmp.getPath(), p.file.getPath());
            } catch (android.system.ErrnoException error) {
                throw new IOException("Could not replace settings", error);
            }
            return !tmp.exists() && p.file.isFile();
        } finally {
            if (tmp.exists()) tmp.delete();
        }
    }
}
