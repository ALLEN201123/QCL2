package com.qcl.launcher.utils.io;

import com.qcl.launcher.launcher.list.install.DownloadTaskListBean;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

/** Fixed number of consumers; no discarded submissions, spinning on a queue or unbounded thread count. */
public final class DownloadBatch {
    public interface Events {
        void start(DownloadTaskListBean file);
        void progress(DownloadTaskListBean file);
        void speed(long bytesPerSecond);
        void finish(DownloadTaskListBean file);
    }
    private DownloadBatch(){}
    public static int percent(long current,long total) {
        return total<=0 || current<=0?0:current>=total?100:(int)(current*100.0/total);
    }
    public static ArrayList<DownloadTaskListBean> run(List<DownloadTaskListBean> input,
            int requested,BooleanSupplier cancelled,Events events) throws InterruptedException {
        ArrayList<DownloadTaskListBean> files=new ArrayList<>(input);
        int n=files.size(), workers=Math.min(n,Math.max(1,Math.min(32,requested)));
        if(n==0)return files;
        boolean[] ok=new boolean[n];
        AtomicInteger next=new AtomicInteger();
        ExecutorService executor=Executors.newFixedThreadPool(workers);
        ArrayList<Future<?>> futures=new ArrayList<>();
        try {
            for(int i=0;i<workers;i++)futures.add(executor.submit(()->{
                while(!Thread.currentThread().isInterrupted() && !cancelled.getAsBoolean()) {
                    int index=next.getAndIncrement();
                    if(index>=n)break;
                    DownloadTaskListBean item=files.get(index);
                    if(item==null)continue;
                    try {
                        ok[index]=get(item,cancelled,events);
                    } catch(IOException | RuntimeException error) {
                        // A failed callback or a malformed file must not be counted as success.
                        ok[index]=false;
                    }
                }
            }));
            executor.shutdown();
            while(!executor.awaitTermination(100,TimeUnit.MILLISECONDS)) {
                if(cancelled.getAsBoolean())throw new InterruptedException("Download cancelled");
            }
            for(Future<?> f:futures) {
                try {f.get();}
                catch(ExecutionException e){throw new IllegalStateException("Download worker failed",e.getCause());}
            }
            if(cancelled.getAsBoolean())throw new InterruptedException("Download cancelled");
        } finally {executor.shutdownNow();}
        ArrayList<DownloadTaskListBean> failed=new ArrayList<>();
        for(int i=0;i<n;i++)if(!ok[i])failed.add(files.get(i));
        return failed;
    }
    private static boolean get(DownloadTaskListBean file,BooleanSupplier cancelled,Events events)
            throws IOException {
        if(VerifiedDownload.valid(new java.io.File(file.path),file.sha1,cancelled))return true;
        if(cancelled.getAsBoolean())return false;
        file.progress=0;
        events.start(file);
        try {
            return VerifiedDownload.fetch(file,true,5,cancelled,new VerifiedDownload.Monitor(){
                public void progress(long current,long total) {
                    file.progress=percent(current,total);
                    if(!cancelled.getAsBoolean())events.progress(file);
                }
                public void speed(long bytes){if(!cancelled.getAsBoolean())events.speed(bytes);}
            });
        } finally {events.finish(file);}
    }
}
