package com.qcl.launcher.utils.io;

import android.app.Activity;
import android.content.Context;
import android.os.AsyncTask;
import com.qcl.launcher.launcher.list.install.DownloadTaskListBean;
import com.qcl.launcher.task.DownloadTask;
import java.io.IOException;
import java.util.ArrayList;

public class DownloadUtil {
    public static void downloadSingleFile(Context context,DownloadTaskListBean bean,DownloadTask.Feedback feedback) {
        ArrayList<DownloadTaskListBean> list=new ArrayList<>();
        list.add(bean);
        new DownloadTask(context,feedback).execute(list);
    }
    public static ArrayList<DownloadTaskListBean> downloadMultipleFiles(ArrayList<DownloadTaskListBean> files,
            int maxTask,AsyncTask task,Activity activity,DownloadMultipleFilesCallback callback) {
        try {
            return DownloadBatch.run(files,maxTask,task::isCancelled,new DownloadBatch.Events() {
                public void start(DownloadTaskListBean file) {
                    activity.runOnUiThread(()->{if(!task.isCancelled())callback.onTaskStart(file);});
                }
                public void progress(DownloadTaskListBean file) {
                    activity.runOnUiThread(()->{if(!task.isCancelled())callback.onTaskProgress(file);});
                }
                public void speed(long bytes){}
                public void finish(DownloadTaskListBean file) {
                    activity.runOnUiThread(()->{if(!task.isCancelled())callback.onTaskFinish(file);});
                }
            });
        } catch(InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch(RuntimeException failure) {
            if(!task.isCancelled())callback.onFailed(failure);
        }
        return new ArrayList<>(files);
    }

    // Single-file callers select their own mirrors and need a fresh copy even without a hash.
    public static boolean downloadFile(String url,String path,String sha1,DownloadTask.DownloadFeedback monitor)
            throws IOException {
        return VerifiedDownload.fetch(new DownloadTaskListBean("",url,path,sha1),false,1,
                ()->false,DownloadTask.wrap(monitor));
    }
    public static boolean isRightFile(String path,String sha1){return VerifiedDownload.valid(path,sha1);}
    public static String formetFileSize(long value){return DownloadTask.formetFileSize(value);}

    public interface DownloadMultipleFilesCallback{
        void onTaskStart(DownloadTaskListBean bean);
        void onTaskProgress(DownloadTaskListBean bean);
        void onTaskFinish(DownloadTaskListBean bean);
        void onFailed(Exception e);
    }

}
