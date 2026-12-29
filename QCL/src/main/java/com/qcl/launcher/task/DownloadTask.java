package com.qcl.launcher.task;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.AsyncTask;
import com.qcl.launcher.launcher.list.install.DownloadTaskListBean;
import com.qcl.launcher.utils.io.DownloadBatch;
import com.qcl.launcher.utils.io.VerifiedDownload;
import java.io.IOException;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

/** Android adapter. All file transfer paths share the same validated writer. */
public class DownloadTask extends AsyncTask<ArrayList<DownloadTaskListBean>,Integer,ArrayList<DownloadTaskListBean>> {
    private final AtomicBoolean cancelled=new AtomicBoolean();
    private final Feedback feedback;
    private int maxTask=8;

    public DownloadTask(Context context,Feedback feedback){this.feedback=feedback;}
    public void setMaxTask(int maxTask){this.maxTask=maxTask;}
    public void requestCancel(){cancelled.set(true);cancel(true);}
    private boolean stopped(){return cancelled.get() || isCancelled();}
    @Override public void onPreExecute(){}
    @Override @SuppressLint("WrongThread")
    public ArrayList<DownloadTaskListBean> doInBackground(ArrayList<DownloadTaskListBean>... args) {
        try {
            return DownloadBatch.run(args[0],maxTask,this::stopped,new DownloadBatch.Events(){
                public void start(DownloadTaskListBean file){feedback.addTask(file);}
                public void progress(DownloadTaskListBean file){feedback.updateProgress(file);}
                public void speed(long bytes){feedback.updateSpeed(formetFileSize(bytes)+"/s");}
                public void finish(DownloadTaskListBean file){feedback.removeTask(file);}
            });
        } catch(InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return new ArrayList<>(args[0]);
        } catch(RuntimeException failed) {
            return new ArrayList<>(args[0]);
        }
    }
    @Override public void onPostExecute(ArrayList<DownloadTaskListBean> result){feedback.onFinished(result);}
    @Override protected void onCancelled(ArrayList<DownloadTaskListBean> result){feedback.onCancelled();}

    public static boolean isRightFile(String path,String sha1){return VerifiedDownload.valid(path,sha1);}
    public static boolean downloadFileMonitored(String url,String path,String sha1,DownloadFeedback monitor){
        return downloadFileMonitored(url,path,sha1,monitor,null);
    }
    public static boolean downloadFileMonitored(String url,String path,String sha1,DownloadFeedback monitor,
            AtomicBoolean cancelled) {
        try {
            return VerifiedDownload.fetch(new DownloadTaskListBean("",url,path,sha1),true,4,
                    ()->cancelled!=null && cancelled.get(),wrap(monitor));
        } catch(IOException | RuntimeException failure){return false;}
    }
    public static VerifiedDownload.Monitor wrap(DownloadFeedback monitor){
        if(monitor==null)return null;
        return new VerifiedDownload.Monitor(){
            public void progress(long n,long total){monitor.updateProgress(n,total);}
            public void speed(long bytes){monitor.updateSpeed(formetFileSize(bytes)+"/s");}
        };
    }
    public static String formetFileSize(long fileS) {
        DecimalFormat df = new DecimalFormat("#.00");
        String fileSizeString = "";
        fileSizeString = fileS < 1024L ? df.format((double)fileS) + "B" : (fileS < 0x100000L ? df.format((double)fileS / 1024.0) + "K" : (fileS < 0x40000000L ? df.format((double)fileS / 1048576.0) + "M" : df.format((double)fileS / 1.073741824E9) + "G"));
        return fileSizeString;
    }

    public static abstract class Feedback {
        public abstract void addTask(DownloadTaskListBean var1);

        public abstract void updateProgress(DownloadTaskListBean var1);

        public abstract void updateSpeed(String var1);

        public abstract void removeTask(DownloadTaskListBean var1);

        public abstract void onFinished(ArrayList<DownloadTaskListBean> var1);

        public abstract void onCancelled();
    }

    public static abstract class DownloadFeedback {
        public abstract void updateProgress(long var1, long var3);

        public abstract void updateSpeed(String var1);
    }
}

