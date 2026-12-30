package com.qcl.launcher.launcher.download.game;

import android.os.AsyncTask;

import com.google.gson.Gson;
import com.qcl.launcher.R;
import com.qcl.launcher.launcher.MainActivity;
import com.qcl.launcher.launcher.game.Argument;
import com.qcl.launcher.launcher.game.Artifact;
import com.qcl.launcher.launcher.game.AssetIndex;
import com.qcl.launcher.launcher.launch.check.AssetFiles;
import com.qcl.launcher.launcher.game.RuledArgument;
import com.qcl.launcher.launcher.game.Version;
import com.qcl.launcher.launcher.list.install.DownloadTaskListAdapter;
import com.qcl.launcher.launcher.list.install.DownloadTaskListBean;
import com.qcl.launcher.launcher.uis.game.download.DownloadUrlSource;
import com.qcl.launcher.utils.file.FileStringUtils;
import com.qcl.launcher.utils.file.FileUtils;
import com.qcl.launcher.utils.gson.JsonUtils;
import com.qcl.launcher.utils.io.DownloadUtil;
import com.qcl.launcher.utils.platform.Bits;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Objects;

public class AssetsUpdateTask extends AsyncTask<String,Integer, Exception> {

    private MainActivity activity;
    private DownloadTaskListAdapter adapter;
    private AssetsUpdateCallback callback;

    private DownloadTaskListBean bean;

    public AssetsUpdateTask (MainActivity activity,DownloadTaskListAdapter adapter, AssetsUpdateCallback callback) {
        this.activity = activity;
        this.adapter = adapter;
        this.callback = callback;

        this.bean = new DownloadTaskListBean(activity.getString(R.string.dialog_install_assets_check),"","","");
    }

    @Override
    protected void onPreExecute() {
        super.onPreExecute();
        callback.onStart();
        adapter.addDownloadTask(bean);
    }

    @Override
    protected Exception doInBackground(String... strings) {
        String name = strings[0];
        String versionJson = FileStringUtils.getStringFromFile(activity.launcherSetting.gameFileDirectory + "/versions/" + name + "/" + name + ".json");
        Gson gson = JsonUtils.defaultGsonBuilder()
                .registerTypeAdapter(Artifact.class, new Artifact.Serializer())
                .registerTypeAdapter(Bits.class, new Bits.Serializer())
                .registerTypeAdapter(RuledArgument.class, new RuledArgument.Serializer())
                .registerTypeAdapter(Argument.class, new Argument.Deserializer())
                .create();
        ArrayList<DownloadTaskListBean> list;
        try {
            Version version = gson.fromJson(versionJson, Version.class);
            if (version == null) return new IOException("Missing version metadata");
            String root = activity.launcherSetting.gameFileDirectory;
            int source = DownloadUrlSource.getSource(activity.launcherSetting.downloadUrlSource);
            AssetIndex index = AssetFiles.resolve(root, version.getAssetIndex(), source, gson, this::isCancelled);
            list = AssetFiles.missing(root, index, source, this::isCancelled, percent ->
                activity.runOnUiThread(() -> {
                    if (!isCancelled()) {
                        bean.progress = percent;
                        adapter.onProgress(bean);
                    }
                }));
        } catch (IOException | RuntimeException failure) {
            return failure;
        } finally {
            activity.runOnUiThread(() -> {
                if (!isCancelled()) adapter.onComplete(bean);
            });
        }
        if (list.size() == 0) {
            return null;
        }
        else {
            int maxDownloadTask = activity.launcherSetting.maxDownloadTask;
            if (activity.launcherSetting.autoDownloadTaskQuantity) {
                maxDownloadTask = 64;
            }

            DownloadUtil.DownloadMultipleFilesCallback downloadCallback = new DownloadUtil.DownloadMultipleFilesCallback() {
                @Override
                public void onTaskStart(DownloadTaskListBean bean) {
                    if (!isCancelled()) adapter.addDownloadTask(bean);
                }

                @Override
                public void onTaskProgress(DownloadTaskListBean bean) {
                    if (!isCancelled()) adapter.onProgress(bean);
                }

                @Override
                public void onTaskFinish(DownloadTaskListBean bean) {
                    if (!isCancelled()) adapter.onComplete(bean);
                }

                @Override
                public void onFailed(Exception e) {
                    e.printStackTrace();
                    if (!isCancelled()) callback.onFinish(e);
                    cancel(true);
                }
            };

            ArrayList<DownloadTaskListBean> failedAssets = DownloadUtil.downloadMultipleFiles(list, maxDownloadTask, this, activity, downloadCallback);
            if (!failedAssets.isEmpty() && !isCancelled()) {
                // An explicit repair must not announce success if the cache is still incomplete.
                return new IOException(activity.getString(R.string.launch_check_dialog_exception_assets_failed)
                        + " (" + failedAssets.size() + ")");
            }
        }
        return null;
    }

    @Override
    protected void onProgressUpdate(Integer... values) {
        super.onProgressUpdate(values);
    }

    @Override
    protected void onPostExecute(Exception e) {
        super.onPostExecute(e);
        if (!isCancelled()) {
            callback.onFinish(e);
        }
    }

    public static boolean isRightFile(String path,String sha1) {
        if (new File(path).exists()) {
            if (sha1 != null && !sha1.equals("")) {
                return Objects.equals(FileUtils.getFileSha1(path), sha1);
            }
            else {
                return true;
            }
        }
        else {
            return false;
        }
    }

    public interface AssetsUpdateCallback{
        void onStart();
        void onFinish(Exception e);
    }
}
