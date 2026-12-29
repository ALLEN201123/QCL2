package com.qcl.launcher.utils.file;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

public class AssetsUtils {

    private static AssetsUtils instance;
    private static final int SUCCESS = 1;
    private static final int FAILED = 0;
    private Context context;
    private FileOperateCallback callback;
    private ProgressCallback progressCallback;
    private volatile boolean isSuccess;
    private String errorStr;

    public static AssetsUtils getInstance(Context context) {
        if (instance == null)
            instance = new AssetsUtils(context);
        return instance;
    }

    private AssetsUtils(Context context) {
        this.context = context.getApplicationContext();
    }

    private Handler handler = new Handler(Looper.getMainLooper()) {
        @Override
        public void handleMessage(Message msg) {
            super.handleMessage(msg);
            if (callback != null) {
                if (msg.what == SUCCESS) {
                    callback.onSuccess();
                }
                if (msg.what == FAILED) {
                    callback.onFailed(msg.obj.toString());
                }
            }
        }
    };

    public static String readAssetsTxt(Context context,String fileName){
        try (InputStream input=context.getAssets().open(fileName);
                java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream()){
            byte[] chunk=new byte[8192];
            int n;
            while((n=input.read(chunk))!=-1)bytes.write(chunk,0,n);
            return bytes.toString("UTF-8");
        } catch (IOException e) { return null; }
    }

    public AssetsUtils copyAssetsToSD(final String srcPath, final String sdPath) {
        currentPosition = 0;
        try {
            totalSize = getTotalSize(context,srcPath);
            Log.e("assetsFileSize",Long.toString(totalSize));
        } catch (IOException e) {
            e.printStackTrace();
        }
        new Thread(() -> {
            copyAssetsToDst(context, srcPath, sdPath);
            if (isSuccess)
                handler.obtainMessage(SUCCESS).sendToTarget();
            else
                handler.obtainMessage(FAILED, errorStr).sendToTarget();
        }).start();
        return this;
    }

    public AssetsUtils copyOnMainThread(final String srcPath, final String sdPath) {
        currentPosition = 0;
        try {
            totalSize = getTotalSize(context,srcPath);
            Log.e("assetsFileSize",Long.toString(totalSize));
        } catch (IOException e) {
            e.printStackTrace();
        }
        copyAssetsToDst(context, srcPath, sdPath);
        if (isSuccess) {
            handler.obtainMessage(SUCCESS).sendToTarget();
        }
        else {
            handler.obtainMessage(FAILED, errorStr).sendToTarget();
        }
        return this;
    }

    /** Synchronous, fail-fast copy for runtime installation; never copies completion markers. */
    public void copyRuntimeOrThrow(String srcPath, String dstPath) throws IOException {
        currentPosition = 0;
        currentProgress = -1;
        totalSize = getTotalSize(context, srcPath);
        copyRuntimeTree(srcPath, new File(dstPath));
    }

    private void copyRuntimeTree(String source, File target) throws IOException {
        String[] children = context.getAssets().list(source);
        if (children == null) throw new IOException("Cannot list asset: " + source);
        if (children.length > 0) {
            if (!target.isDirectory() && !target.mkdirs()) throw new IOException("Cannot create: " + target);
            for (String child : children) {
                if (!"version".equals(child)) copyRuntimeTree(source + "/" + child, new File(target, child));
            }
            return;
        }
        File parent = target.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) throw new IOException("Cannot create: " + parent);
        try (InputStream input = context.getAssets().open(source);
             FileOutputStream output = new FileOutputStream(target)) {
            byte[] bytes = new byte[65536];
            int count;
            while ((count = input.read(bytes)) != -1) {
                output.write(bytes, 0, count);
                currentPosition += count;
                int progress = totalSize == 0 ? 100 : (int) Math.min(100, currentPosition * 100 / totalSize);
                if (progress != currentProgress) {
                    currentProgress = progress;
                    ProgressCallback listener = progressCallback;
                    if (listener != null) handler.post(() -> listener.onProgress(progress));
                }
            }
            output.getFD().sync();
        }
    }

    public AssetsUtils setProgressCallback(ProgressCallback callback) {
        this.progressCallback = callback;
        return instance;
    }

    public void setFileOperateCallback(FileOperateCallback callback) {
        this.callback = callback;
    }

    long currentPosition = 0;
    long totalSize = 0;

    int currentProgress = 0;

    private void copyAssetsToDst(Context context,String srcPath,String dstPath) {
        try {
            copyCompleteTree(context,srcPath,new File(dstPath));
            isSuccess=true;
        } catch(Exception e) {
            errorStr=e.getMessage();
            isSuccess=false;
        }
    }

    // AssetManager paths always use '/', even on a host JVM. Publish version markers last.
    private void copyCompleteTree(Context context,String source,File target) throws IOException {
        String[] names=context.getAssets().list(source);
        if(names==null)throw new IOException("Cannot list "+source);
        if(names.length>0){
            if(!target.isDirectory() && !target.mkdirs())throw new IOException("Cannot create "+target);
            java.util.Arrays.sort(names,java.util.Comparator.comparingInt(
                n->"version".equals(n) || "info.json".equals(n)?1:0));
            for(String name:names)copyCompleteTree(context,source.isEmpty()?name:source+"/"+name,new File(target,name));
            return;
        }
        File parent=target.getParentFile();
        if(parent!=null && !parent.isDirectory() && !parent.mkdirs())throw new IOException("Cannot create "+parent);
        try(InputStream input=context.getAssets().open(source);FileOutputStream out=new FileOutputStream(target)){
            byte[] buffer=new byte[32768];int n;
            while((n=input.read(buffer))!=-1){
                out.write(buffer,0,n);currentPosition+=n;
                int progress=totalSize==0?100:(int)Math.min(100,100L*currentPosition/totalSize);
                ProgressCallback cb=progressCallback;
                if(cb!=null && progress!=currentProgress){currentProgress=progress;handler.post(()->cb.onProgress(progress));}
            }
        }
    }

    private long getTotalSize(Context context,String srcPath) throws IOException {
        String fileNames[] = context.getAssets().list(srcPath);
        long size = 0;
        if (fileNames.length > 0) {
            for (String fileName : fileNames) {
                if (!srcPath.equals("")) { // assets 文件夹下的目录
                    size += getTotalSize(context, srcPath + "/" + fileName);
                } else { // assets 文件夹
                    size += getTotalSize(context, fileName);
                }
            }
        } else {
            try (InputStream is = context.getAssets().open(srcPath)) {
                size += is.available();
            }
        }
        return size;
    }

    public interface FileOperateCallback {
        void onSuccess();
        void onFailed(String error);
    }

    public interface ProgressCallback{
        void onProgress(int progress);
    }

}
