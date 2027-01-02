package com.qcl.launcher.update;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.widget.Toast;
import com.qcl.launcher.R;
import java.io.*;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import javax.net.ssl.HttpsURLConnection;

/** Checks are coalesced; manual callers always get their row back, including on offline/404. */
public final class UpdateChecker {
    private static final String GITHUB="https://api.github.com/repos/ALLEN201123/QCL2/releases?per_page=5";
    private static final String[] FEEDS={
        GITHUB,
        "https://raw.githubusercontent.com/ALLEN201123/QCL2/main/docs/releases/qcl2_version.json",
        "https://api.github.com/repos/ALLEN201123/QCL2/contents/docs/releases/qcl2_version.json"
    };
    private final Activity activity;
    private final SharedPreferences prefs;
    private final List<UpdateCallback> callbacks=new ArrayList<>();
    private boolean busy, manual;
    private volatile boolean closed;
    private volatile HttpsURLConnection connection;
    private UpdateDialog active;
    public interface UpdateCallback {
        void onCheck();
        void onFinish(boolean noUpdate);
    }
    public UpdateChecker(Context context,Activity activity) {
        this.activity=activity;
        prefs=context.getSharedPreferences("qcl2_update",Context.MODE_PRIVATE);
    }
    public void checkAuto() {
        if(prefs.getBoolean("automatic",true)) check(false,null);
    }
    public void checkManually(UpdateCallback callback) { check(true,callback); }
    public void close() {
        closed=true;
        callbacks.clear();
        HttpsURLConnection pending=connection;
        if(pending!=null) new Thread(pending::disconnect,"QCL2-end-check").start();
        if(active!=null) active.close();
    }
    private void check(boolean explicit,UpdateCallback callback) {
        if(closed || activity.isFinishing() || activity.isDestroyed())return;
        if(callback!=null) { callbacks.add(callback);callback.onCheck(); }
        if(explicit) { manual=true; toast(R.string.update_checking); }
        if(busy)return;
        busy=true;
        new Thread(this::request,"QCL2-check").start();
    }
    private void request() {
        LauncherVersion next=null;
        int status=R.string.q2_update_offline;
        boolean missing=false, readable=false, listed=false;
        try {
            String id=activity.getPackageName();
            PackageInfo app=activity.getPackageManager().getPackageInfo(id,0);
            String abi=activity.getString(R.string.q2_build_abi);
            for(String url:FEEDS) {
                boolean releases=GITHUB.equals(url);
                if(closed)return;
                HttpsURLConnection c=null;
                try {
                    c=(HttpsURLConnection)new URL(url).openConnection();
                    connection=c;
                    if(closed)return;
                    c.setRequestProperty("User-Agent","QCL2-Android");
                    if ("api.github.com".equals(c.getURL().getHost())) {
                        c.setRequestProperty("Accept",releases ? "application/vnd.github+json" :
                                "application/vnd.github.raw+json");
                    }
                    c.setConnectTimeout(4000); c.setReadTimeout(5000);
                    c.setUseCaches(false); c.setInstanceFollowRedirects(false);
                    int http=c.getResponseCode();
                    if(http==404) { missing=true;continue; }
                    if(http!=200 || c.getContentLengthLong()>(releases ?
                            UpdateJSON.RELEASE_LIMIT : UpdateJSON.LIMIT))continue;
                    try(InputStream in=c.getInputStream()) {
                        UpdateJSON.Selection selection=releases
                                ? UpdateJSON.releases(in,id,abi,app.versionCode,app.versionName)
                                : UpdateJSON.inspect(UpdateJSON.read(in),id,abi,app.versionCode,app.versionName);
                        readable=true;
                        listed|=selection.includesInstalled;
                        if(selection.offer!=null && (next==null ||
                                selection.offer.versionCode>next.versionCode)) next=selection.offer;
                        // Direct, published releases win ties. A stale or unavailable
                        // legacy index must never turn an available upgrade into "current".
                        if(!releases && (selection.offer!=null || selection.includesInstalled))break;
                    }
                } catch(IOException|RuntimeException unavailable) {
                    // Keep an earlier valid answer if the other endpoint is unavailable.
                } finally { connection=null; if(c!=null)c.disconnect(); }
            }
            if(next!=null || listed)status=0;
            else if(readable)status=R.string.q2_update_unlisted;
            else if(missing)status=R.string.q2_update_unpublished;
        } catch(Exception unavailable) {
            status=R.string.q2_update_offline;
        }
        final LauncherVersion found=next;
        final int state=status;
        activity.runOnUiThread(()->finish(found,state));
    }
    private void finish(LauncherVersion next,int status) {
        busy=false;
        if(closed || activity.isFinishing() || activity.isDestroyed())return;
        boolean explicit=manual;
        manual=false;
        ArrayList<UpdateCallback> notify=new ArrayList<>(callbacks);callbacks.clear();
        for(UpdateCallback c:notify)c.onFinish(status==0 && next==null);
        if(next==null) {
            if(explicit) {
                if(status==0 || status==R.string.q2_update_unlisted) {
                    int message=status==0?R.string.q2_update_no_offer:status;
                    Toast.makeText(activity,activity.getString(message,
                            activity.getString(R.string.q2_build_version)),Toast.LENGTH_LONG).show();
                } else toast(status);
            }
        } else if((explicit || prefs.getInt("skip",-1)!=next.versionCode)
                && (active==null || !active.showing())) {
            active=new UpdateDialog(activity,next,prefs);active.show();
        }
    }
    private void toast(int message) { Toast.makeText(activity,message,Toast.LENGTH_SHORT).show(); }
}
