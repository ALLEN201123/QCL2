package com.qcl.launcher.launcher.q2;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Environment;
import android.os.SystemClock;
import android.view.View;
import android.widget.*;
import com.qcl.launcher.R;
import com.qcl.launcher.launcher.MainActivity;
import com.qcl.launcher.launcher.download.DownloadCenter;
import com.qcl.launcher.manifest.AppManifest;
import com.qcl.launcher.utils.file.UriUtils;
import com.tungsten.filepicker.FolderChooser;
import java.io.File;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

public final class TransferDialog {
    public static final int PICK=0x5142;
    private static final AtomicBoolean ACTIVE=new AtomicBoolean();
    private TransferDialog(){}
    public static String units(long bytes) {
        if(bytes<1024)return bytes+" B";
        double value=bytes;
        String[] names={"B","KiB","MiB","GiB","TiB"};int i=0;
        while(value>=1024 && i<4){value/=1024;i++;}
        return String.format(Locale.getDefault(),"%.1f %s",value,names[i]);
    }
    public static void result(MainActivity a,int code,Intent data){
        if(code!=Activity.RESULT_OK || data==null)return;
        String s=data.getStringExtra("path");
        try{
            if(s==null && data.getData()!=null)s=UriUtils.getRealPathFromUri_AboveApi19(a,data.getData());
        }catch(RuntimeException ignored){}
        if(s!=null && !s.isEmpty())show(a,new File(s));
        else Sheet.notice(a,R.string.q2_migrate,a.getString(R.string.q2_source_error));
    }
    private static CheckBox option(Sheet d,int id,boolean selected){
        CheckBox box=new CheckBox(d.a);box.setText(id);box.setTextSize(14);box.setTextColor(Sheet.INK);
        box.setButtonTintList(android.content.res.ColorStateList.valueOf(Sheet.ACCENT));
        box.setMinHeight(d.dp(42));box.setChecked(selected);
        d.body.addView(box,-1,-2);return box;
    }
    static String path(MainActivity a,File file){
        File app=a.getExternalFilesDir(null);
        java.nio.file.Path p=file.toPath().toAbsolutePath().normalize();
        if(app!=null && p.startsWith(app.toPath()))return a.getString(R.string.q2_private_prefix)+"/"+app.toPath().relativize(p).toString().replace(File.separatorChar,'/');
        java.nio.file.Path shared=Environment.getExternalStorageDirectory().toPath();
        if(p.startsWith(shared))return a.getString(R.string.q2_shared_prefix)+"/"+shared.relativize(p).toString().replace(File.separatorChar,'/');
        return file.getAbsolutePath();
    }
    public static void accessResult(MainActivity a){
        if(StorageChoice.granted(a))show(a,null);
        else Toast.makeText(a,R.string.q2_access_again,Toast.LENGTH_LONG).show();
    }
    public static void show(MainActivity a,File picked){
        if(!StorageChoice.granted(a)) {
            new android.app.AlertDialog.Builder(a).setTitle(R.string.q2_migrate)
                .setMessage(R.string.q2_access_migrate)
                .setPositiveButton(R.string.q2_access,(dialog,id)->StorageChoice.request(a,StorageChoice.MIGRATE))
                .setNegativeButton(R.string.q2_cancel,null).show();
            return;
        }
        File legacy=new File(Environment.getExternalStorageDirectory(),"QCL/.minecraft");
        File src=picked==null ? legacy : new File(picked,".minecraft").isDirectory()?new File(picked,".minecraft"):picked;
        File dst=new File(AppManifest.DEFAULT_GAME_DIR);
        Sheet d=new Sheet(a,R.string.q2_migrate);
        d.item(R.drawable.q2_folder,a.getString(R.string.q2_source)+"\n"+path(a,src),()->{
            Intent picker=new Intent(a,FolderChooser.class);
            picker.putExtra("SELECTION_MODE",0);
            picker.putExtra("INITIAL_DIRECTORY",src.isDirectory()?src.getAbsolutePath():Environment.getExternalStorageDirectory().getAbsolutePath());
            a.startActivityForResult(picker,PICK);
        }).setContentDescription(a.getString(R.string.q2_pick)+": "+src);
        if (!src.isDirectory()) d.label(R.string.q2_missing).setTextColor(0xffffcb91);
        d.label(a.getString(R.string.q2_dest,path(a,dst)));
        if(a.launcherSetting!=null && !dst.toString().equals(a.launcherSetting.gameFileDirectory))d.label(R.string.q2_default_only);
        CheckBox worlds=option(d,R.string.q2_transfer_saves,true);
        CheckBox game=option(d,R.string.q2_transfer_game,false);
        CheckBox extras=option(d,R.string.q2_transfer_extras,false);
        d.label(R.string.q2_migration_policy);
        d.action(R.string.q2_preview,()->{
            int mask=(worlds.isChecked()?LibraryTransfer.WORLDS:0)|(game.isChecked()?LibraryTransfer.GAME:0)
                    |(extras.isChecked()?LibraryTransfer.EXTRAS:0);
            if(mask==0 || !src.isDirectory()){
                Toast.makeText(a,mask==0?R.string.q2_choice:R.string.q2_missing,Toast.LENGTH_LONG).show();return;
            }
            if(ACTIVE.get()||DownloadCenter.get().hasActive()) {
                Toast.makeText(a,R.string.q2_busy,Toast.LENGTH_SHORT).show();return;
            }
            d.dialog.dismiss();
            Sheet.load(a,R.string.q2_preview,()->LibraryTransfer.scan(src,dst,mask),
                    plan->review(a,plan,R.string.q2_migrate,()->{
                        if(a.uiManager!=null) {
                            a.backToHome();
                            if(a.uiManager.currentUI==a.uiManager.mainUI)a.uiManager.mainUI.refreshCurrentVersionDisplay();
                        }
                    }),R.string.q2_source_error);
        });
        d.show();
    }
    static void review(MainActivity a,LibraryTransfer.Plan plan,int title,Runnable done){
        if(plan.count()==0){Sheet.notice(a,title,a.getString(R.string.q2_none));return;}
        String summary=a.getString(R.string.q2_summary,plan.files,units(plan.bytes),plan.skipped);
        if(plan.relocated>0)summary+="\n"+a.getString(R.string.q2_relocated,plan.relocated);
        summary+="\n\n"+path(a,plan.source.toFile())+"\n→ "+path(a,plan.destination.toFile());
        for(String where:plan.preview(5))summary+="\n   •  "+where.replace(File.separatorChar,'/');
        if(plan.count()>5)summary+="\n   …  +"+(plan.count()-5);
        if(!plan.enoughSpace()){Sheet.notice(a,title,summary+"\n"+a.getString(R.string.q2_space));return;}
        new AlertDialog.Builder(a).setTitle(title).setMessage(summary)
            .setNegativeButton(R.string.q2_cancel,null).setPositiveButton(R.string.q2_copy,
                (d,which)->execute(a,plan,title,done)).show();
    }
    private static void execute(MainActivity a,LibraryTransfer.Plan plan,int title,Runnable done){
        if(DownloadCenter.get().hasActive()||!ACTIVE.compareAndSet(false,true)){
            Toast.makeText(a,R.string.q2_busy,Toast.LENGTH_SHORT).show();return;
        }
        AtomicBoolean stop=new AtomicBoolean();
        android.app.ProgressDialog progress=new android.app.ProgressDialog(a);
        progress.setTitle(R.string.q2_copying);progress.setProgressStyle(android.app.ProgressDialog.STYLE_HORIZONTAL);
        progress.setIndeterminate(false);progress.setMax(1000);progress.setCancelable(false);
        progress.setProgressNumberFormat(null);
        progress.setButton(AlertDialog.BUTTON_NEGATIVE,a.getString(R.string.q2_cancel),(d,i)->stop.set(true));
        try {progress.show();}catch(RuntimeException e){ACTIVE.set(false);return;}
        progress.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v->{stop.set(true);v.setEnabled(false);});
        new Thread(()->{
            int result=R.string.q2_published;
            try {
                LibraryTransfer.execute(plan,new LibraryTransfer.Progress(){
                    long last;
                    public boolean cancelled(){return stop.get() || a.isFinishing() || a.isDestroyed();}
                    public void update(long n,long total,int published){
                        long now=SystemClock.uptimeMillis();
                        if(now-last<110 && n<total)return;
                        last=now;
                        a.runOnUiThread(()->{
                            if(Sheet.alive(a) && progress.isShowing())progress.setProgress(total==0?1000:(int)(n*1000.0/total));
                        });
                    }
                });
            }catch(LibraryTransfer.Cancelled e){result=R.string.q2_cancelled;}
            catch(LibraryTransfer.Changed e){result=R.string.q2_changed;}
            catch(Exception ex){result=R.string.q2_failed;}
            finally {ACTIVE.set(false);}
            final int label=result;
            a.runOnUiThread(()->{
                if(!Sheet.alive(a))return;
                progress.dismiss();
                if(plan.published>0)done.run();
                String status=a.getString(label,plan.published);
                if(label==R.string.q2_changed)status+="\n"+a.getString(R.string.q2_failed,plan.published);
                Sheet.notice(a,title,status);
            });
        },"qcl2-copy-verify").start();
    }
}
