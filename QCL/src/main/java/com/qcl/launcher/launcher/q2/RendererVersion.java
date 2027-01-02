package com.qcl.launcher.launcher.q2;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.qcl.launcher.launcher.launch.RendererCompat;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A folder like BetterMC isn't a Beta build. Prefer explicit game metadata, never guess from a letter. */
final class RendererVersion {
    private static final Pattern EARLY = Pattern.compile(
            "(?i)^(?:(?:rd|pc|in|inf|indev|infdev)[-_ ]?\\d|(?:alpha|beta|classic|[abc])[-_ ]?\\d+\\.)");
    private static final Pattern NUMBER = Pattern.compile(
            "^(\\d{1,3})\\.(\\d{1,3})(?:\\.(\\d{1,3}))?(?=$|[-+_ ])");
    private static final int MAX_JSON = 2 * 1024 * 1024;

    final String name;
    private final int number; // -1 unknown, 0 pre-release era, positive sorted release
    private RendererVersion(String name, int number) {
        this.name = name;
        this.number = number;
    }

    static RendererVersion parse(String text) {
        if (text == null || text.length() > 255) return new RendererVersion("", -1);
        String v = text.trim();
        if (EARLY.matcher(v).find()) return new RendererVersion(v, 0);
        Matcher m = NUMBER.matcher(v);
        if (!m.find()) return new RendererVersion("", -1);
        int major = Integer.parseInt(m.group(1));
        if (major < 1) return new RendererVersion("", -1);
        int minor = Integer.parseInt(m.group(2));
        int patch = m.group(3) == null ? 0 : Integer.parseInt(m.group(3));
        return new RendererVersion(m.group(), (major * 1000 + minor) * 1000 + patch);
    }

    boolean known() { return number >= 0; }
    boolean needsFixedPipeline() { return known() && number < 1017000; }

    boolean supports(RendererCompat.Info info) {
        if (info == null) return false;
        if (!known()) return true; // advisory only; show a separate "unknown" state
        return (info.minMcVer.isEmpty() || number >= parse(info.minMcVer).number)
                && (info.maxMcVer.isEmpty() || number <= parse(info.maxMcVer).number);
    }

    private static String string(JsonObject o, String key) {
        JsonElement v = o.get(key);
        return v != null && v.isJsonPrimitive() && v.getAsJsonPrimitive().isString()
                ? v.getAsString() : null;
    }

    static RendererVersion inspect(File dir) {
        String folder = dir.getName();
        File file = new File(dir, folder + ".json");
        try {
            if (!file.isFile() || file.length() > MAX_JSON || !file.equals(file.getCanonicalFile()))
                return parse(folder);
            try (InputStreamReader reader = new InputStreamReader(
                    new FileInputStream(file), StandardCharsets.UTF_8.newDecoder())) {
                JsonObject o = JsonParser.parseReader(reader).getAsJsonObject();
                for (String key : new String[]{"minecraftVersion", "clientVersion", "inheritsFrom"}) {
                    RendererVersion v = parse(string(o, key));
                    if (v.known()) return v;
                }
                if (o.has("patches") && o.get("patches").isJsonArray()) {
                    for (JsonElement part : o.getAsJsonArray("patches")) {
                        if (!part.isJsonObject()) continue;
                        JsonObject patch = part.getAsJsonObject();
                        String id = string(patch, "id");
                        if ("game".equals(id) || "minecraft".equals(id) || "net.minecraft".equals(id)) {
                            RendererVersion v = parse(string(patch, "version"));
                            if (v.known()) return v;
                        }
                    }
                }
                RendererVersion id = parse(string(o, "id"));
                if (id.known()) return id;
                String type = string(o, "type");
                if ("old_alpha".equals(type) || "old_beta".equals(type))
                    return new RendererVersion(folder, 0);
                if ("snapshot".equals(type)) return parse(null);
            }
        } catch (IOException | RuntimeException | StackOverflowError ignored) {
            // Missing, unreadable or nonstandard metadata is not a reason to edit the version.
        }
        return parse(folder);
    }
}
