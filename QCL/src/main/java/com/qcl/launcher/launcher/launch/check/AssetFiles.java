package com.qcl.launcher.launcher.launch.check;

import com.google.gson.Gson;
import com.qcl.launcher.launcher.download.game.InstallPaths;
import com.qcl.launcher.launcher.game.AssetIndex;
import com.qcl.launcher.launcher.game.AssetIndexInfo;
import com.qcl.launcher.launcher.game.AssetObject;
import com.qcl.launcher.launcher.list.install.DownloadTaskListBean;
import com.qcl.launcher.launcher.uis.game.download.DownloadUrlSource;
import com.qcl.launcher.utils.io.VerifiedDownload;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.BooleanSupplier;

/** One verified index for install, repair and launch. Object names are aliases, hashes are identities. */
public final class AssetFiles {
    private AssetFiles() {}

    private static void check(BooleanSupplier stopped) throws InterruptedIOException {
        if (Thread.currentThread().isInterrupted() || stopped.getAsBoolean()) {
            throw new InterruptedIOException("Resource check cancelled");
        }
    }

    private static AssetIndex parse(File path, Gson gson) {
        if (!path.isFile() || path.length() <= 0 || path.length() > 64L * 1024 * 1024) return null;
        try (Reader in = new BufferedReader(new InputStreamReader(new FileInputStream(path),
                StandardCharsets.UTF_8))) {
            AssetIndex data = gson.fromJson(in, AssetIndex.class);
            if (data != null && !data.getObjects().isEmpty()) return data;
        } catch (IOException | RuntimeException badIndex) {
            android.util.Log.w("CheckLibMap", "[QCL2-ASSETS] Unreadable index");
        }
        return null;
    }

    public static AssetIndex resolve(String root, AssetIndexInfo info, int source, Gson gson,
                                     BooleanSupplier stopped) throws IOException {
        check(stopped);
        if (info == null || !LegacyAssets.validIndex(info.id)) throw new IOException("Invalid asset index id");
        File path = new File(InstallPaths.file(root, "assets", "indexes/" + info.id + ".json"));
        if (VerifiedDownload.valid(path.getPath(), info.getSha1())) {
            AssetIndex cached = parse(path, gson);
            if (cached != null) return cached;
        }
        String official = info.getUrl();
        if (official == null || official.isEmpty()) return null;
        Set<String> urls = new LinkedHashSet<>();
        if (official.startsWith("https://launchermeta.mojang.com/") ||
                official.startsWith("https://piston-meta.mojang.com/")) {
            String suffix = official.substring(official.indexOf('/', 8));
            urls.add(DownloadUrlSource.getSubUrl(source, DownloadUrlSource.ASSETS_INDEX_JSON) + suffix);
            urls.add(official);
            urls.add("https://launchermeta.mojang.com" + suffix);
            urls.add("https://piston-meta.mojang.com" + suffix);
            urls.add(DownloadUrlSource.BMCLAPI_BASE + suffix);
        } else {
            urls.add(official);
        }
        for (String url : urls) {
            check(stopped);
            DownloadTaskListBean request = new DownloadTaskListBean(info.id + ".json", url, path.getPath(), info.getSha1());
            try {
                if (VerifiedDownload.fetch(request, false, 1, stopped, null)) {
                    AssetIndex index = parse(path, gson);
                    if (index != null) return index;
                }
            } catch (IOException | RuntimeException unavailable) {
                check(stopped);
                android.util.Log.w("CheckLibMap", "[QCL2-ASSETS] Index: " + unavailable.getClass().getSimpleName());
            }
        }
        return null;
    }

    static DownloadTaskListBean object(String name, String hash, String target, int source) {
        String suffix = "/" + hash.substring(0, 2) + "/" + hash;
        int fallback = source == DownloadUrlSource.DOWNLOAD_URL_SOURCE_OFFICIAL
                ? DownloadUrlSource.DOWNLOAD_URL_SOURCE_BMCLAPI : DownloadUrlSource.DOWNLOAD_URL_SOURCE_OFFICIAL;
        int type = DownloadUrlSource.ASSETS_OBJ;
        return new DownloadTaskListBean(name, DownloadUrlSource.getSubUrl(source, type) + suffix, target, hash)
                .withFallback(DownloadUrlSource.getSubUrl(fallback, type) + suffix);
    }

    /** Keep aliases in the index: the launch step will materialize each of their file names. */
    public static ArrayList<DownloadTaskListBean> missing(String root, AssetIndex index, int source,
                                                          BooleanSupplier stopped) throws IOException {
        return missing(root, index, source, stopped, null);
    }

    public static ArrayList<DownloadTaskListBean> missing(String root, AssetIndex index, int source,
            BooleanSupplier stopped, java.util.function.IntConsumer progress) throws IOException {
        check(stopped);
        if (index == null) throw new IOException("Missing Minecraft asset index");
        ArrayList<DownloadTaskListBean> list = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        int total = index.getObjects().size(), current = 0, previous = -1;
        for (Map.Entry<String, AssetObject> entry : index.getObjects().entrySet()) {
            check(stopped);
            AssetObject data = entry.getValue();
            if (data == null || !LegacyAssets.valid(entry.getKey(), data.getHash()))
                throw new IOException("Invalid Minecraft asset");
            String hash = data.getHash();
            if (seen.add(hash)) {
                String target = InstallPaths.file(root, "assets", "objects/" + data.getLocation());
                if (!VerifiedDownload.valid(target, hash)) list.add(object(hash, hash, target, source));
            }
            int percent = (int) (100L * ++current / total);
            if (progress != null && previous != percent) {
                previous = percent;
                progress.accept(percent);
            }
        }
        return list;
    }
}
