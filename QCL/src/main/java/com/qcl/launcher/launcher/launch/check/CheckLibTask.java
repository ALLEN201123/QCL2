/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  android.content.Context
 *  android.os.AsyncTask
 *  androidx.recyclerview.widget.RecyclerView
 *  androidx.recyclerview.widget.RecyclerView$Adapter
 *  com.google.gson.Gson
 */
package com.qcl.launcher.launcher.launch.check;

import android.content.Context;
import android.os.AsyncTask;
import androidx.recyclerview.widget.RecyclerView;
import com.google.gson.Gson;
import com.qcl.launcher.launcher.MainActivity;
import com.qcl.launcher.launcher.download.game.LegacyArchiveInstallTask;
import com.qcl.launcher.launcher.game.Argument;
import com.qcl.launcher.launcher.game.Artifact;
import com.qcl.launcher.launcher.game.AssetIndex;
import com.qcl.launcher.launcher.game.AssetIndexInfo;
import com.qcl.launcher.launcher.game.AssetObject;
import com.qcl.launcher.launcher.game.DownloadInfo;
import com.qcl.launcher.launcher.game.Library;
import com.qcl.launcher.launcher.game.RuledArgument;
import com.qcl.launcher.launcher.game.Version;
import com.qcl.launcher.launcher.list.install.DownloadTaskListAdapter;
import com.qcl.launcher.launcher.list.install.DownloadTaskListBean;
import com.qcl.launcher.launcher.setting.game.PrivateGameSetting;
import com.qcl.launcher.launcher.uis.game.download.DownloadUrlSource;
import com.qcl.launcher.task.DownloadTask;
import com.qcl.launcher.utils.file.FileStringUtils;
import com.qcl.launcher.utils.file.FileUtils;
import com.qcl.launcher.utils.gson.GsonUtils;
import com.qcl.launcher.utils.gson.JsonUtils;
import com.qcl.launcher.utils.io.VerifiedDownload;
import com.qcl.launcher.utils.platform.Bits;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Objects;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import com.qcl.launcher.R;
public class CheckLibTask
extends AsyncTask<RecyclerView, Integer, Exception> {
    private final MainActivity activity;
    private final String launchVersion;
    private final CheckLibCallback callback;

    public CheckLibTask(MainActivity activity, String launchVersion, CheckLibCallback callback) {
        this.activity = activity;
        this.launchVersion = launchVersion;
        this.callback = callback;
    }

    protected void onPreExecute() {
        super.onPreExecute();
        this.callback.onStart();
    }

    protected Exception doInBackground(RecyclerView ... recyclerViews) {
        try {
            return check(recyclerViews);
        } catch (RuntimeException invalid) {
            android.util.Log.w("CheckLib", "Check failed: " + invalid.getClass().getSimpleName());
            return new IOException(activity.getString(R.string.launch_check_dialog_exception_lib_failed));
        }
    }

    private Exception check(RecyclerView... recyclerViews) {
        String settingPath = this.launchVersion + "/qcl.cfg";
        PrivateGameSetting privateGameSetting = new File(settingPath).exists() && GsonUtils.getPrivateGameSettingFromFile(settingPath) != null && (GsonUtils.getPrivateGameSettingFromFile((String)settingPath).forceEnable || GsonUtils.getPrivateGameSettingFromFile((String)settingPath).enable) ? GsonUtils.getPrivateGameSettingFromFile(settingPath) : this.activity.privateGameSetting;
        // ★★★ 1.2.5 修：原来这里是 `return null` —— 一开「不检查游戏文件」，
        //   连**音效音乐**（assets 索引 + assets/objects + gameDir/resources 映射）
        //   也一起被跳过了。而 ModLoader / Babric 装完会自动帮这个版本打开这个开关，
        //   结果就是：加载器明明装好了，**远古版本却没有声音**（音频从来没下过）。
        //
        //   现在改成：音效音乐照常检查、照常补下；而且开了这个开关时
        //   文件补不下来**不拦启动**（保持原来「不检查 = 一定能进游戏」的语义，离线也能进）。
        final boolean skipGameFiles = privateGameSetting.notCheckMinecraft;
        String versionJson = FileStringUtils.getStringFromFile(this.launchVersion + "/" + new File(this.launchVersion).getName() + ".json");
        Gson gson = JsonUtils.defaultGsonBuilder().registerTypeAdapter(Artifact.class, (Object)new Artifact.Serializer()).registerTypeAdapter(Bits.class, (Object)new Bits.Serializer()).registerTypeAdapter(RuledArgument.class, (Object)new RuledArgument.Serializer()).registerTypeAdapter(Argument.class, (Object)new Argument.Deserializer()).create();
        Version version = (Version)gson.fromJson(versionJson, Version.class);
        if (version == null) {
            try {
                String id2 = new File(this.launchVersion).getName();
                File jar = new File(this.launchVersion, id2 + ".jar");
                if (jar.isFile()) {
                    String rebuilt = LegacyArchiveInstallTask.buildLegacyJson((Context)this.activity, id2, "");
                    FileStringUtils.writeFile(this.launchVersion + "/" + id2 + ".json", rebuilt);
                    version = (Version)gson.fromJson(rebuilt, Version.class);
                }
            }
            catch (Throwable t) {
                t.printStackTrace();
            }
            if (version == null) {
                return new Exception(this.activity.getString(R.string.launch_check_dialog_exception_lib_failed));
            }
        }
        // ★★★ 1.1.8：old_alpha（infdev/alpha，Applet 结构）旧 json 缺 --tweakClass AlphaVanillaTweaker
        // 时自动重建（老用户升级后无需手动删 json）。默认 VanillaTweaker 会找不存在的
        // net.minecraft.client.Minecraft 而崩溃。
        if (versionJson != null && versionJson.contains("\"old_alpha\"") && !versionJson.contains("tweakClass")) {
            try {
                String id2 = new File(this.launchVersion).getName();
                String rebuilt = LegacyArchiveInstallTask.buildLegacyJson((Context)this.activity, id2, "");
                FileStringUtils.writeFile(this.launchVersion + "/" + id2 + ".json", rebuilt);
                version = (Version)gson.fromJson(rebuilt, Version.class);
            }
            catch (Throwable t) {
                t.printStackTrace();
            }
        }
        // ★★★ 1.3.8：classic/indev/infdev 需要 launchwrapper 1.6（1.5 认不了 com.mojang.minecraft.MinecraftApplet）。
        // 老用户升级前装的 json 里还是 1.5，这里自动重建一次，不用手动删 json。
        if (versionJson != null && LegacyArchiveInstallTask.legacyJsonOutdated(new File(this.launchVersion).getName(), versionJson)) {
            try {
                String id2 = new File(this.launchVersion).getName();
                String rebuilt = LegacyArchiveInstallTask.buildLegacyJson((Context)this.activity, id2, "");
                FileStringUtils.writeFile(this.launchVersion + "/" + id2 + ".json", rebuilt);
                version = (Version)gson.fromJson(rebuilt, Version.class);
            }
            catch (Throwable t) {
                t.printStackTrace();
            }
        }
        ArrayList<DownloadTaskListBean> list = new ArrayList<DownloadTaskListBean>();
        // ===== FCL checkGameCompletionAsync 对齐：版本 jar 缺失或空文件时自动补下 =====
        String versionName = new File(this.launchVersion).getName();
        File versionJarFile = new File(this.launchVersion, versionName + ".jar");
        if (!versionJarFile.isFile() || versionJarFile.length() == 0) {
            DownloadInfo downloadInfo = version.getDownloadInfo();
            String jarUrl = DownloadUrlSource.replaceSubUrl(downloadInfo.getUrl(), DownloadUrlSource.getSource(this.activity.launcherSetting.downloadUrlSource), DownloadUrlSource.VERSION_JAR);
            if (jarUrl == null || jarUrl.equals("")) {
                jarUrl = downloadInfo.getUrl();
            }
            list.add(new DownloadTaskListBean(versionName + ".jar", jarUrl, versionJarFile.getAbsolutePath(), downloadInfo.getSha1()).withFallback(downloadInfo.getUrl()));
        }
        AssetIndexInfo assetIndexInfo = version.getAssetIndex();
        String indexId = assetIndexInfo == null ? null : assetIndexInfo.id;
        if (!LegacyAssets.validIndex(indexId)) return new IOException("Invalid asset index id");
        boolean early = "pre-1.6".equals(indexId);
        boolean legacy = "legacy".equals(indexId);
        int assetSource = DownloadUrlSource.getSource(activity.launcherSetting.downloadUrlSource);
        AssetIndex assetIndex;
        try {
            assetIndex = AssetFiles.resolve(activity.launcherSetting.gameFileDirectory, assetIndexInfo,
                    assetSource, gson, this::isCancelled);
        } catch (IOException invalid) {
            return isCancelled() ? null : invalid;
        }
        if (isCancelled()) return null;
        if (assetIndex == null) {
            // Preserve offline launches. The worker may still have a local resource directory.
            android.util.Log.w("CheckLibMap", "[QCL2-ASSETS] No usable index: " + indexId);
            assetIndex = new AssetIndex();
        }
        for (Library library : version.getLibraries()) {
            String libFallback;
            String libUrl;
            // FCL GameLibrariesTask 对齐：不适用当前环境的库（规则不匹配）直接跳过
            if (!library.appliesToCurrentEnvironment()) continue;
            if (CheckLibTask.isRightFile(this.activity.launcherSetting.gameFileDirectory + "/libraries/" + library.getPath(), library.getDownload().getSha1()) || library.getPath().contains("tv/twitch") || library.getPath().contains("lwjgl-platform-2.9.1-nightly")) continue;
            if (library.getDownload().getUrl() != null && !library.getDownload().getUrl().equals("")) {
                libUrl = library.getDownload().getUrl();
                libFallback = CheckLibTask.alternateSourceUrl(libUrl, 5, null);
            } else {
                libUrl = DownloadUrlSource.getSubUrl(DownloadUrlSource.getSource(this.activity.launcherSetting.downloadUrlSource), 5) + "/" + library.getPath();
                libFallback = "https://bmclapi2.bangbang93.com/maven/" + library.getPath();
            }
            list.add(new DownloadTaskListBean(library.getArtifactFileName(), libUrl, this.activity.launcherSetting.gameFileDirectory + "/libraries/" + library.getPath(), library.getDownload().getSha1()).withFallback(libFallback));
        }
        String gamePath=this.activity.launcherSetting.gameFileDirectory;
        if(privateGameSetting.gameDirSetting.type==1)gamePath=this.launchVersion;
        else if(privateGameSetting.gameDirSetting.type==2)gamePath=privateGameSetting.gameDirSetting.path;
        if(gamePath==null||gamePath.trim().isEmpty())return new IOException("Missing game directory");
        LegacyAssets mirror=null;
        if(assetIndex.isVirtual()||early||legacy){
            try{
                mirror=new LegacyAssets(new File(this.activity.launcherSetting.gameFileDirectory),
                        new File(gamePath),indexId,early||assetIndex.needMapToResources());
            }catch(IllegalArgumentException badIndex){return badIndex;}
        }
        // One hash can have several names. Try every local alias before queuing network I/O.
        java.util.Map<String, DownloadTaskListBean> needed = new java.util.LinkedHashMap<>();
        java.util.HashSet<String> ready = new java.util.HashSet<>();
        for (java.util.Map.Entry<String,AssetObject> item : assetIndex.getObjects().entrySet()) {
            if (isCancelled()) return null;
            AssetObject object=item.getValue();
            if(object==null||!LegacyAssets.valid(item.getKey(),object.getHash()))continue;
            String hash = object.getHash();
            if (ready.contains(hash)) continue;
            String target = this.activity.launcherSetting.gameFileDirectory + "/assets/objects/" + object.getLocation();
            if ((!needed.containsKey(hash) && CheckLibTask.isRightFile(target, hash))
                    || (mirror != null && mirror.recover(item.getKey(), hash, object.getSize()))) {
                needed.remove(hash);
                ready.add(hash);
                continue;
            }
            if (needed.containsKey(hash)) continue;
            needed.put(hash, AssetFiles.object(item.getKey(), hash, target, assetSource));
        }
        list.addAll(needed.values());
        if (!list.isEmpty()) {
            DownloadTaskListAdapter adapter = new DownloadTaskListAdapter(activity);
            activity.runOnUiThread(() -> {
                if (isCancelled() || activity.isFinishing() || activity.isDestroyed()) return;
                recyclerViews[0].setAdapter(adapter);
                recyclerViews[0].setVisibility(android.view.View.VISIBLE);
            });
            try {
                int requested = activity.launcherSetting.autoDownloadTaskQuantity ? 8 : activity.launcherSetting.maxDownloadTask;
                int parallel = Math.min(list.size(), Math.max(1, Math.min(32, requested)));
                java.util.List<DownloadTaskListBean> missing = fetch(list, adapter, parallel);
                if (isCancelled()) return null;
                if (!missing.isEmpty()) {
                    if (!skipGameFiles) return new Exception(activity.getString(R.string.launch_check_dialog_exception_lib_failed));
                    android.util.Log.w("CheckLib", "Optional file check incomplete: " + missing.size());
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return interrupted;
            } catch (IOException failure) {
                return failure;
            } finally {
                activity.runOnUiThread(() -> {
                    adapter.clearFromCenter();
                    recyclerViews[0].setVisibility(android.view.View.GONE);
                });
            }
        }
        // A failed copy must not skip the rest of the index. Registering the files is handled
        // separately on the old client's resource worker (the directory alone is not sufficient).
        if(mirror!=null){
            for(java.util.Map.Entry<String,AssetObject> entry:assetIndex.getObjects().entrySet()){
                if(isCancelled())return null;
                AssetObject object=entry.getValue();
                if(object!=null)mirror.project(entry.getKey(),object.getHash(),object.getSize());
            }
            android.util.Log.i("CheckLibMap","[QCL2-ASSETS] "+mirror);
            if((early||legacy)&&(!mirror.hasClick||!mirror.hasMusic)){
                activity.runOnUiThread(()->{
                    if(!activity.isFinishing()&&!activity.isDestroyed()&&!isCancelled())
                        android.widget.Toast.makeText(activity,R.string.q2_audio_missing,android.widget.Toast.LENGTH_LONG).show();
                });
            }
        }
        return null;
    }

    private java.util.List<DownloadTaskListBean> fetch(java.util.List<DownloadTaskListBean> files,
            DownloadTaskListAdapter adapter, int limit) throws InterruptedException, IOException {
        java.util.List<DownloadTaskListBean> failed = java.util.Collections.synchronizedList(new ArrayList<>());
        ThreadPoolExecutor pool = new ThreadPoolExecutor(limit, limit, 30L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<Runnable>());
        try {
            for (DownloadTaskListBean bean : files) {
                if (isCancelled()) break;
                pool.execute(() -> {
                    if (isCancelled()) return;
                    activity.runOnUiThread(() -> { if (!isCancelled()) adapter.addDownloadTask(bean); });
                    DownloadTask.DownloadFeedback progress = new DownloadTask.DownloadFeedback() {
                        private int last = -1;
                        @Override public void updateProgress(long curr, long max) {
                            if (isCancelled() || max <= 0) return;
                            int pct = (int)Math.min(99, Math.max(0, 100.0 * curr / max));
                            if (last == pct) return;
                            last = pct;
                            activity.runOnUiThread(() -> {
                                if (isCancelled()) return;
                                bean.progress = pct;
                                adapter.onProgress(bean);
                            });
                        }
                        @Override public void updateSpeed(String speed) {}
                    };
                    try {
                        if (VerifiedDownload.fetch(bean, true, 4, this::isCancelled, DownloadTask.wrap(progress))) {
                            activity.runOnUiThread(() -> { if (!isCancelled()) adapter.onComplete(bean); });
                            return;
                        }
                    } catch (IOException | RuntimeException failure) {
                        if (!isCancelled()) android.util.Log.w("CheckLib", "Transfer: " + failure.getClass().getSimpleName());
                    }
                    failed.add(bean);
                });
            }
            pool.shutdown();
            if (!isCancelled() && !pool.awaitTermination(1L, TimeUnit.HOURS))
                throw new IOException(activity.getString(R.string.launch_check_dialog_exception_lib_failed));
            return failed;
        } finally {
            if (!pool.isTerminated()) pool.shutdownNow();
        }
    }

    private static String alternateSourceUrl(String currentUrl, int type, String officialUrl) {
        if (currentUrl == null || currentUrl.isEmpty()) {
            return null;
        }
        if (currentUrl.startsWith("https://bmclapi2.bangbang93.com")) {
            if (officialUrl != null && !officialUrl.equals(currentUrl)) {
                return officialUrl;
            }
            return null;
        }
        String mirror = DownloadUrlSource.replaceSubUrl(currentUrl, 1, type);
        return mirror != null && !mirror.equals(currentUrl) ? mirror : null;
    }

    protected void onProgressUpdate(Integer ... values) {
        super.onProgressUpdate(values);
    }

    protected void onPostExecute(Exception e) {
        super.onPostExecute(e);
        this.callback.onFinish(e);
    }

    public static boolean isRightFile(String path, String sha1) {
        if (new File(path).exists()) {
            if (sha1 != null && !sha1.equals("")) {
                return Objects.equals(FileUtils.getFileSha1(path), sha1);
            }
            return true;
        }
        return false;
    }

    public static interface CheckLibCallback {
        public void onStart();

        public void onFinish(Exception var1);
    }
}

