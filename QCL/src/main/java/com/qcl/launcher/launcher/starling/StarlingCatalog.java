package com.qcl.launcher.launcher.starling;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Starling is a separate Android application, not a Java version or a replacement renderer. */
final class StarlingCatalog {
    static final String PROJECT = "https://github.com/kuangxing6367/starling-zh-cn";
    static final String SITE = "https://starling.wenrongxx.top/";
    static final String MIRROR = "https://dl.starling.wenrongxx.top/";
    static final String GITHUB = "https://github.com/";
    static final long MAX_BYTES = 320L * 1024 * 1024;
    static final String ARM64 = "arm64-v8a";
    enum Source {
        CHINESE("wenrongxx/starling-zh-cn", "version.json"),
        TEST("wenrongxx/starling-zh-cn-beta", "beta.json"),
        UPSTREAM("starling-client/starling", null);

        final String repository, manifest;
        Source(String repository, String file) {
            this.repository = repository;
            manifest = file == null ? null : SITE + file;
        }
        String githubApi() {
            return "https://api.github.com/repos/" + repository +
                    (this == TEST ? "/releases?per_page=8" : "/releases/latest");
        }
        String releases() { return GITHUB + repository + "/releases"; }
        String page(String tag) { return releases() + "/tag/" + tag; }
        String github(String tag, String file) { return releases() + "/download/" + tag + "/" + file; }

        String abi(String[] device) {
            // Package installs are for the device, not necessarily the ABI of the running QCL process.
            for (String a : device) {
                if (ARM64.equals(a) || (this == UPSTREAM &&
                        ("armeabi-v7a".equals(a) || "x86_64".equals(a) || "x86".equals(a)))) return a;
            }
            return null;
        }
    }

    enum Origin { SITE, GITHUB, BUNDLED }

    static final class Artifact {
        final String sha256;
        final long bytes; // zero: the site only supplied a rounded human-readable size
        final String label;
        final List<String> mirrors;

        Artifact(String sha, long bytes, String label, Set<String> mirrors) {
            check(hash(sha) && !mirrors.isEmpty() && bytes >= 0 && bytes <= MAX_BYTES);
            this.sha256 = sha.toLowerCase(Locale.ROOT);
            this.bytes = bytes;
            this.label = bytes > 0 ? String.format(Locale.ROOT, "%.1f MiB", bytes / 1048576.0)
                    : label.matches("[0-9]{1,3}(?:[.][0-9]{1,2})? ?(?:MiB|MB)") ? label : "";
            this.mirrors = Collections.unmodifiableList(new ArrayList<>(mirrors));
        }
    }

    static final class Release {
        final Source source;
        final Origin origin;
        final String version, tag, abi, notes;
        final int build;
        final Artifact full, update;
        Release(Source source, Origin origin, String tag, String abi, int build, String notes,
                Artifact full, Artifact update) {
            check(validTag(source, tag) && abi != null && abi.equals(source.abi(new String[]{abi})));
            this.source = source;
            this.origin = origin;
            this.tag = tag;
            this.version = tag.substring(1);
            this.abi = abi;
            this.build = build;
            this.notes = notes.replaceAll("[\\p{Cntrl}&&[^\\n]]|[\\u202a-\\u202e\\u2066-\\u2069]", " ").trim();
            this.full = full;
            this.update = update;
        }
        boolean matches(String sha) {
            return full.sha256.equals(sha) || (update != null && update.sha256.equals(sha));
        }
        List<Artifact> files(boolean canPatch) {
            List<Artifact> choices = new ArrayList<>();
            if (canPatch && update != null) choices.add(update);
            choices.add(full);
            return choices;
        }
    }

    private static void check(boolean ok) {
        if (!ok) throw new IllegalArgumentException("Invalid Starling release");
    }
    private static boolean hash(String s) { return s != null && s.matches("[a-fA-F0-9]{64}"); }
    private static String string(JsonObject object, String key) {
        JsonElement item = object.get(key);
        return item != null && item.isJsonPrimitive() && item.getAsJsonPrimitive().isString()
                ? item.getAsString() : "";
    }

    private static boolean validTag(Source s, String tag) {
        String suffix = s == Source.UPSTREAM ? "" : "-zh-cn\\.[0-9]{1,6}" +
                (s == Source.TEST ? "-beta\\.[0-9]{1,6}" : "");
        return tag.matches("v[0-9]{1,4}\\.[0-9]{1,4}\\.[0-9]{1,4}" + suffix);
    }
    private static boolean name(Source s, String tag, String file, String abi, boolean update) {
        if (s == Source.UPSTREAM) {
            return !update && file.equals("starling-" + tag.substring(1) + "-" + abi + ".apk");
        }
        if (s == Source.TEST) {
            return file.equals("starling-beta-" + tag.substring(1) + (update ? "-update" : "") + ".apk")
                    || file.equals("starling-beta-0.9.0-arm64-v8a" + (update ? "-update" : "") + ".apk");
        }
        String v = tag.substring(1, tag.indexOf('-'));
        return file.matches("starling-" + v.replace(".", "\\.") + "-arm64-v8a-zh-cn-" +
                (update ? "update" : "built") + "-r[0-9]{1,6}\\.apk");
    }

    // Compare the complete URL rather than treating an arbitrary host in a feed as a download service.
    private static boolean allowed(Source s, String tag, String file, String url) {
        return s.github(tag, file).equals(url) || (s != Source.UPSTREAM && (MIRROR + file).equals(url));
    }
    static boolean redirect(String url) {
        URI u = URI.create(url);
        if (!"https".equals(u.getScheme()) || u.getRawUserInfo() != null || u.getPort() != -1
                || u.getRawFragment() != null) return false;
        String host = u.getRawAuthority();
        return "github.com".equals(host) || "release-assets.githubusercontent.com".equals(host)
                || "objects.githubusercontent.com".equals(host) || "github-releases.githubusercontent.com".equals(host)
                || "dl.starling.wenrongxx.top".equals(host);
    }

    static Release fromSite(Source s, String json) {
        check(s != Source.UPSTREAM);
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        String tag = string(root, "tag");
        check(validTag(s, tag) && tag.substring(1).equals(string(root, "version")));
        JsonElement build = root.get("build");
        check(build != null && build.isJsonPrimitive() && build.getAsJsonPrimitive().isNumber()
                && build.getAsString().matches("[1-9][0-9]{0,8}"));
        String file = string(root, "apk_name");
        check(name(s, tag, file, ARM64, false));
        String fullHash = string(root, "apk_full_sha256");
        if (fullHash.isEmpty()) fullHash = string(root, "sha256");
        String fullSize = string(root, "apk_full_size");
        if (fullSize.isEmpty()) fullSize = string(root, "size");
        Set<String> urls = new LinkedHashSet<>();
        JsonElement all = root.get("apk_urls");
        if (all != null && all.isJsonArray()) {
            for (JsonElement x : all.getAsJsonArray()) {
                if (x.isJsonPrimitive() && allowed(s,tag,file,x.getAsString())) urls.add(x.getAsString());
            }
        }
        String single = string(root, "apk_url");
        if (allowed(s,tag,file,single)) urls.add(single);
        check(!urls.isEmpty());
        urls.add(s.github(tag,file));
        Artifact full = new Artifact(fullHash, 0, fullSize, urls);
        String patch = string(root, "apk_update_url");
        String updateFile = patch.substring(patch.lastIndexOf('/') + 1);
        String patchHash = string(root, "apk_update_sha256");
        Artifact update = null;
        if (hash(patchHash) && !fullHash.equalsIgnoreCase(patchHash) &&
                name(s, tag, updateFile, ARM64, true) && allowed(s,tag,updateFile,patch)) {
            Set<String> small = new LinkedHashSet<>();
            small.add(patch);
            small.add(s.github(tag,updateFile));
            update = new Artifact(patchHash, 0, string(root, "apk_update_size"), small);
        }
        return new Release(s,Origin.SITE,tag,ARM64,build.getAsInt(),string(root,"notes"),full,update);
    }

    static Release fromGitHub(Source s, String abi, String json) {
        JsonElement response = JsonParser.parseString(json);
        if (s == Source.TEST && response.isJsonArray()) {
            for (JsonElement item : response.getAsJsonArray()) {
                if (!item.isJsonObject()) continue;
                JsonObject row = item.getAsJsonObject();
                if (validTag(s, string(row, "tag_name")) && !row.get("draft").getAsBoolean())
                    return githubRow(s,abi,row);
            }
            throw new IllegalArgumentException("No test release");
        }
        return githubRow(s,abi,response.getAsJsonObject());
    }

    private static Release githubRow(Source s, String abi, JsonObject row) {
        String tag = string(row,"tag_name");
        check(validTag(s,tag) && !row.get("draft").getAsBoolean()
                && (s == Source.TEST || !row.get("prerelease").getAsBoolean()));
        Artifact full = null, update = null;
        for (JsonElement element : row.getAsJsonArray("assets")) {
            JsonObject asset = element.getAsJsonObject();
            String file = string(asset, "name");
            boolean small = name(s,tag,file,abi,true);
            if (!small && !name(s,tag,file,abi,false)) continue;
            String hash = string(asset,"digest");
            if (!hash.matches("sha256:[0-9a-fA-F]{64}")) continue;
            check(s.github(tag,file).equals(string(asset,"browser_download_url")));
            check(asset.get("size").getAsString().matches("[1-9][0-9]{0,8}"));
            Artifact entry = new Artifact(hash.substring(7),asset.get("size").getAsLong(),"",
                    Collections.singleton(s.github(tag,file)));
            if (small) {check(update == null);update = entry;}
            else {check(full == null);full = entry;}
        }
        check(full != null);
        return new Release(s,Origin.GITHUB,tag,abi,0,string(row,"body"),full,update);
    }

    // The Chinese builds may retain a constant versionName/versionCode. Only compare within one channel.
    static int compare(Release a, Release b) {
        check(a.source == b.source && a.abi.equals(b.abi));
        if (a.build > 0 && b.build > 0) return Integer.compare(a.build,b.build);
        String[] left = a.version.split("[.-]"), right = b.version.split("[.-]");
        for (int i=0; i<left.length; i++) {
            if (!left[i].equals(right[i])) return Integer.compare(Integer.parseInt(left[i]), Integer.parseInt(right[i]));
        }
        return 0;
    }
    private StarlingCatalog() {}
}
