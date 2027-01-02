package com.qcl.launcher.update;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.text.format.Formatter;
import android.widget.ProgressBar;
import android.widget.Toast;
import androidx.core.content.FileProvider;
import com.qcl.launcher.R;
import java.io.*;
import java.net.URI;
import java.util.Arrays;
import javax.net.ssl.HttpsURLConnection;

/** User-initiated hand-off to the Android package installer. No silent install or public file path. */
final class UpdateDialog {
    private final Activity a;
    private final LauncherVersion v;
    private final SharedPreferences prefs;
    private volatile boolean cancelled;
    private volatile HttpsURLConnection net;
    private AlertDialog panel;
    UpdateDialog(Activity a,LauncherVersion v,SharedPreferences prefs) {
        this.a=a;this.v=v;this.prefs=prefs;
    }
    boolean showing(){return panel!=null && panel.isShowing();}
    private boolean alive(){return !cancelled && !a.isFinishing() && !a.isDestroyed();}
    void close(){
        cancelled=true;
        HttpsURLConnection c=net;
        if(c!=null)new Thread(c::disconnect,"QCL2-stop-download").start();
        if(showing())panel.dismiss();
    }
    void show(){
        String details=v.abi+"  ·  "+ Formatter.formatFileSize(a,v.bytes)+"\n\n"+v.notes;
        panel=new AlertDialog.Builder(a).setTitle("QCL 2  ·  "+v.versionName)
            .setMessage(details.trim()).setPositiveButton(R.string.q2_update_fetch,(d,i)->prepare())
            .setNeutralButton(R.string.q2_update_skip,(d,i)->prefs.edit().putInt("skip",v.versionCode).apply())
            .setNegativeButton(R.string.q2_cancel,null).show();
    }
    private void prepare(){
        if(!alive())return;
        if(Build.VERSION.SDK_INT>=26 && !a.getPackageManager().canRequestPackageInstalls()){
            panel=new AlertDialog.Builder(a).setTitle(R.string.q2_updates)
                .setMessage(R.string.q2_update_permission)
                .setPositiveButton(R.string.q2_settings,(d,i)->{
                    try {
                        a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:"+a.getPackageName())));
                    } catch(ActivityNotFoundException|SecurityException e){fail();}
                }).setNegativeButton(R.string.q2_cancel,null).show();
            return;
        }
        ProgressBar progress=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true);
        panel=new AlertDialog.Builder(a).setTitle(R.string.q2_update_verify)
            .setView(progress).setNegativeButton(R.string.q2_cancel,(d,i)->close())
            .setOnCancelListener(d->close()).show();
        panel.setCanceledOnTouchOutside(false);
        new Thread(()->download(progress),"QCL2-update").start();
    }
    private void download(ProgressBar progress) {
        File file=null;
        try {
            File cache=new File(a.getCacheDir(),"qcl2-updates");
            if(!cache.isDirectory() && !cache.mkdirs())throw new IOException();
            File[] old=cache.listFiles();
            if(old!=null)for(File f:old) {
                if(f.isFile() && f.getName().startsWith("qcl2-")
                        && f.lastModified()<System.currentTimeMillis()-86400000L) f.delete();
            }
            if(cache.getUsableSpace()<v.bytes+8*1024*1024L) throw new IOException("Not enough space");
            file=File.createTempFile("qcl2-",".apk",cache);
            URI next=URI.create(v.url());
            for(int link=0;link<5;link++) {
                if(!alive() || !LauncherVersion.allowed(next)) throw new IOException();
                HttpsURLConnection c=(HttpsURLConnection)next.toURL().openConnection();
                try {
                    net=c;
                    c.setConnectTimeout(12000);c.setReadTimeout(20000);
                    c.setInstanceFollowRedirects(false);c.setUseCaches(false);
                    c.setRequestProperty("Accept-Encoding","identity");
                    int code=c.getResponseCode();
                    if(code==301 || code==302 || code==303 || code==307 || code==308){
                        String location=c.getHeaderField("Location");
                        if(location==null)throw new IOException();
                        next=next.resolve(location);continue;
                    }
                    long count=c.getContentLengthLong();
                    if(code!=200 || (count!=-1 && count!=v.bytes))throw new IOException();
                    try(InputStream in=c.getInputStream(); FileOutputStream out=new FileOutputStream(file)){
                        v.copy(in,out,()->cancelled,percent->a.runOnUiThread(()->{
                            if(alive()){progress.setIndeterminate(false);progress.setProgress(percent);}
                        }));
                        out.getFD().sync();
                    }
                    break;
                } finally {net=null;c.disconnect();}
            }
            if(file.length()!=v.bytes || !alive() || !verified(file))throw new IOException();
            final File apk=file;
            a.runOnUiThread(()->install(apk));
        } catch(Exception e) {
            if(file!=null)file.delete();
            a.runOnUiThread(this::fail);
        }
    }
    private Signature[] signatures(PackageInfo info) {
        if(Build.VERSION.SDK_INT>=28)
            return info.signingInfo==null?null:info.signingInfo.getApkContentsSigners();
        return info.signatures;
    }
    private boolean verified(File path) throws PackageManager.NameNotFoundException {
        int flag=Build.VERSION.SDK_INT>=28 ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
        PackageManager pm=a.getPackageManager();
        PackageInfo current=pm.getPackageInfo(a.getPackageName(),flag);
        PackageInfo candidate=pm.getPackageArchiveInfo(path.getAbsolutePath(),flag);
        if(candidate==null || !UpdateJSON.APPLICATION.equals(candidate.packageName)
                || !current.packageName.equals(candidate.packageName) || !v.versionName.equals(candidate.versionName)
                || v.versionCode!=candidate.versionCode || v.versionCode<=current.versionCode) return false;
        if(Build.VERSION.SDK_INT>=28 && v.versionCode!=candidate.getLongVersionCode())return false;
        Signature[] trusted=signatures(current);
        return trusted!=null && trusted.length>0 && Arrays.equals(trusted,signatures(candidate));
    }
    private void install(File file) {
        if(!alive()){file.delete();return;}
        if(showing())panel.dismiss();
        try{
            Uri uri=FileProvider.getUriForFile(a,a.getPackageName()+".filepicker.provider",file);
            Intent i=new Intent(Intent.ACTION_INSTALL_PACKAGE).setDataAndType(uri,"application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            a.startActivity(i);
        } catch(RuntimeException e){file.delete();fail();}
    }
    private void fail(){
        if(!alive())return;
        if(showing())panel.dismiss();
        Toast.makeText(a,R.string.q2_update_failed,Toast.LENGTH_LONG).show();
    }
}
