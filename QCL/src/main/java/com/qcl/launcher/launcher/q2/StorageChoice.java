package com.qcl.launcher.launcher.q2;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.Settings;
import android.widget.Toast;
import com.qcl.launcher.R;
import java.io.File;

/** A private installation requires no shared-storage permission. Never switch a live library on denial. */
public final class StorageChoice {
    public static final int BOOT=1000, MIGRATE=0x5143;
    private StorageChoice(){}
    public static boolean granted(Context c){
        if(Build.VERSION.SDK_INT>=30)return Environment.isExternalStorageManager();
        return c.checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE)==0
                && c.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)==0;
    }
    public static boolean privateLibrary(Context c){
        return c.getSharedPreferences("qcl2_library",0).getBoolean("private",false);
    }
    public static boolean canChoose(Context c) {
        return !new File(c.getFilesDir(),"settings/launcher_setting.json").isFile()
                && !c.getSharedPreferences("qcl2_library",0).contains("private");
    }
    public static void select(Context c,boolean usePrivate){
        if(canChoose(c))c.getSharedPreferences("qcl2_library",0).edit().putBoolean("private",usePrivate).apply();
    }
    public static File root(Context c){
        if(privateLibrary(c)){
            File dir=c.getExternalFilesDir(null);
            return new File(dir==null?c.getFilesDir():dir,"QCL2");
        }
        return new File(Environment.getExternalStorageDirectory(),"QCL2");
    }
    public static void request(Activity activity,int requestCode){
        try {
            if(Build.VERSION.SDK_INT<30){
                activity.requestPermissions(new String[]{android.Manifest.permission.READ_EXTERNAL_STORAGE,
                        android.Manifest.permission.WRITE_EXTERNAL_STORAGE},requestCode);
                return;
            }
            Intent i=new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.fromParts("package",activity.getPackageName(),null));
            try { activity.startActivityForResult(i,requestCode); }
            catch(android.content.ActivityNotFoundException unsupported) {
                activity.startActivityForResult(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),requestCode);
            }
        }catch(RuntimeException unavailable){
            Toast.makeText(activity,R.string.q2_access_unavailable,Toast.LENGTH_LONG).show();
        }
    }
}
