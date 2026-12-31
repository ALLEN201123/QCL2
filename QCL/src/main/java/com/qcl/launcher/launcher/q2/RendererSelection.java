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
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/** Read the same effective choice as GameLaunchSetting. Selection never changes a running JVM. */
public final class RendererSelection {
    static final String HOLY = "opengles2", KRYPTON = "ng_gl4es";
    private static final Gson JSON = new Gson();

    private RendererSelection() {}

    static boolean nougat() { return Build.VERSION.SDK_INT < 26; }

    public static boolean usesGl4es(String id) { return HOLY.equals(id) || KRYPTON.equals(id); }

    private static String id(PrivateGameSetting s) {
        return s == null || s.pojavLauncherSetting == null ? null : s.pojavLauncherSetting.renderer;
    }

    private static boolean blank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static boolean active(PrivateGameSetting s) {
        return s != null && (s.forceEnable || s.enable);
    }

    static String effective(PrivateGameSetting global, PrivateGameSetting local) {
        if (nougat()) return HOLY;
        String choice = active(local) ? id(local) : null;
        if (blank(choice)) choice = id(global);
        return blank(choice) ? RendererCompat.defaultRendererId() : choice;
    }

    private static JsonObject read(File f) throws IOException {
        if (!f.isFile() || f.length() > 1024 * 1024) throw new IOException("Invalid settings file");
        try (InputStreamReader in = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }

    public static PrivateGameSetting version(String path) {
        if (blank(path)) return null;
        File f = new File(path, "qcl.cfg");
        try {
            return f.isFile() ? JSON.fromJson(read(f), PrivateGameSetting.class) : null;
        } catch (IOException | RuntimeException malformed) {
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

    /** A missing version directory is NOT a request to change the global renderer. */
    static boolean save(PrivateGameSetting global, String path, String renderer) {
        if (nougat() || RendererCompat.find(renderer) == null) return false;
        if (path == null && (global == null || blank(AppManifest.SETTING_DIR))) return false;
        if (path != null && blank(path)) return false;
        try {
            File dir = new File(path == null ? AppManifest.SETTING_DIR : path);
            if (!dir.isAbsolute() || !dir.isDirectory()) return false;
            dir = dir.getCanonicalFile();
            File target = new File(dir, path == null ? "private_game_setting.json" : "qcl.cfg");
            if (!target.equals(target.getCanonicalFile())) return false;
            // Never alias the global object into a version profile, or rewrite an unreadable file.
            boolean create = !target.exists();
            if (create && global == null) return false;
            JsonObject obj = create ? JSON.toJsonTree(global).getAsJsonObject() : read(target);
            PrivateGameSetting settings = JSON.fromJson(obj, PrivateGameSetting.class);
            if (settings == null || settings.gameDirSetting == null || settings.ramSetting == null
                    || settings.javaSetting == null || settings.boatLauncherSetting == null) return false;
            if (path != null && (create || !active(settings))) {
                if (create) obj.addProperty("forceEnable", false);
                obj.addProperty("enable", true);
            }
            if (settings.pojavLauncherSetting == null) {
                obj.add("pojavLauncherSetting", JSON.toJsonTree(new PojavLauncherSetting(true, renderer, "default")));
            } else {
                obj.getAsJsonObject("pojavLauncherSetting").addProperty("renderer", renderer);
            }
            File tmp = File.createTempFile(".qcl-renderer-", ".tmp", dir);
            try {
                try (FileOutputStream stream = new FileOutputStream(tmp)) {
                    stream.write(obj.toString().getBytes(StandardCharsets.UTF_8));
                    stream.getFD().sync();
                }
                if (!obj.equals(read(tmp))) return false;
                // The picker is read-only on API 24/25. Never remove a valid file before replacing it.
                Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } finally {
                if (tmp.exists()) tmp.delete();
            }
            if (path == null) {
                if (global.pojavLauncherSetting == null) {
                    global.pojavLauncherSetting = JSON.fromJson(obj.get("pojavLauncherSetting"), PojavLauncherSetting.class);
                } else {
                    global.pojavLauncherSetting.renderer = renderer;
                }
            }
            return true;
        } catch (IOException | RuntimeException failure) {
            return false;
        }
    }
}
