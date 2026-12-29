package com.qcl.launcher.launcher.q2;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.qcl.launcher.R;
import com.qcl.launcher.launcher.MainActivity;
import com.qcl.launcher.manifest.AppManifest;
import java.io.*;
import java.nio.file.*;
import java.text.SimpleDateFormat;
import java.util.*;

final class LibraryTools {
    private static final int[] TYPES={R.string.q2_world_bytes,R.string.q2_mods,R.string.q2_packs,
            R.string.q2_runtime_files,R.string.q2_game_files,R.string.q2_other};
    private static final int[] COLORS={0xff99f4d1,0xffa4ceff,0xffffcc91,0xffbbb7fb,0xfffcacac,0xff88acbd};
    private final MainActivity a;
    private final File root;
    private final File backups=new File(AppManifest.LAUNCHER_DIR,"snapshots");
    LibraryTools(MainActivity a){
        this.a=a;root=new File(a.launcherSetting.gameFileDirectory);
    }
    void space(){
        Sheet.load(a,R.string.q2_storage,()->StorageLens.read(root),lens->{
            Sheet d=new Sheet(a,R.string.q2_storage);
            d.section(a.getString(R.string.q2_total)+"    "+TransferDialog.units(lens.total));
            d.label(TransferDialog.path(a,root));
            d.body.addView(new View(a){
                final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
                @Override protected void onDraw(Canvas c){
                    float x=0;
                    for(int i=0;i<TYPES.length;i++) {
                        float width=getWidth()*(lens.bytes[i]/(float)Math.max(1,lens.total));
                        paint.setColor(COLORS[i]);c.drawRect(x,0,x+width,getHeight(),paint);x+=width;
                    }
                }
            },-1,d.dp(7));
            for(int i=0;i<TYPES.length;i++){
                LinearLayout row=d.row();row.setPadding(d.dp(5),d.dp(8),d.dp(5),d.dp(5));
                TextView caption=d.text("■    "+a.getString(TYPES[i]),14,COLORS[i]);
                row.addView(caption,new LinearLayout.LayoutParams(0,-2,1));
                row.addView(d.text(TransferDialog.units(lens.bytes[i]),14,Sheet.INK),-2,-2);
                d.body.addView(row,-1,-2);
            }
            if(lens.skipped>0)d.label(a.getString(R.string.q2_skipped,lens.skipped));
            d.show();
        },R.string.q2_error);
    }
    private static boolean folder(File f){return Files.isDirectory(f.toPath(),LinkOption.NOFOLLOW_LINKS);}
    private static File[] dirs(File f){
        if(!folder(f))return new File[0];
        File[] dirs=f.listFiles(p->!p.getName().startsWith(".") && folder(p));
        if(dirs==null)return new File[0];
        Arrays.sort(dirs,Comparator.comparing(File::getName,String.CASE_INSENSITIVE_ORDER));
        return dirs;
    }
    private void sources(Map<File,String> rows,File base,String group) {
        for(File f:dirs(new File(base,"saves"))) rows.put(f,group);
    }
    void worlds(){
        Sheet.load(a,R.string.q2_worlds,()->{
            Map<File,String> rows=new LinkedHashMap<>();
            sources(rows,root,a.getString(R.string.q2_shared));
            for(File v:dirs(new File(root,"versions"))){
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                sources(rows,v,v.getName());
            }
            for(File f:dirs(backups))rows.put(f,null);
            return rows;
        },this::list,R.string.q2_error);
    }
    private void list(Map<File,String> rows){
        Sheet d=new Sheet(a,R.string.q2_worlds);
        if(rows.isEmpty()) d.label(R.string.q2_no_worlds);
        else {
            // Inflate a page at a time so large collections do not block first paint.
            ArrayList<File> files=new ArrayList<>(rows.keySet());
            int pageSize=24;
            final int[] offset={0};
            Runnable next=new Runnable(){
                public void run(){
                    if(offset[0]>0)d.body.removeViewAt(d.body.getChildCount()-1);
                    int end=Math.min(files.size(),offset[0]+pageSize);
                    while(offset[0]<end) {
                        File f=files.get(offset[0]++);String group=rows.get(f);
                        d.item(group==null?R.drawable.q2_stack:R.drawable.qcl_line_box,
                                f.getName()+"   ·   "+(group==null?a.getString(R.string.q2_snapshots):group),()->world(f,group==null));
                    }
                    if(end<files.size()) {
                        TextView more=d.label("＋    "+end+" / "+files.size());more.setTextColor(Sheet.ACCENT);
                        more.setMinHeight(d.dp(46));more.setOnClickListener(v->run());
                    }
                }
            };next.run();
        }
        d.show();
    }
    private void world(File folder,boolean restore) {
        Sheet.load(a,R.string.q2_worlds,()->StorageLens.regions(folder),map->{
            Sheet d=new Sheet(a,folder.getName());
            d.label(a.getString(R.string.q2_map,map.regions,map.chunks));
            if(map.unreadable!=0)d.label(a.getString(R.string.q2_map_bad,map.unreadable));
            if(map.regions>0){
                View chart=new View(a){
                    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
                    @Override protected void onDraw(Canvas c){
                        float step=Math.min(getWidth(),getHeight())/(float)StorageLens.SIDE;
                        float dx=(getWidth()-step*StorageLens.SIDE)*.5f;
                        for(int i=0;i<map.grid.length;i++){
                            float x=dx+i%StorageLens.SIDE*step,y=i/StorageLens.SIDE*step;
                            int alpha=map.grid[i]==0?21:75+(int)(180*Math.sqrt(map.grid[i]/1024.0));
                            paint.setColor(Sheet.ACCENT);paint.setAlpha(alpha);
                            c.drawRoundRect(x+1,y+1,x+step-1,y+step-1,2,2,paint);
                        }
                    }
                };
                d.body.addView(chart,-1,d.dp(155));d.label(R.string.q2_map_note);
            }
            d.label(restore?R.string.q2_restore_note:R.string.q2_snapshot_note);
            int title=restore?R.string.q2_restore_copy:R.string.q2_save_snapshot;
            d.action(title,()->{
                d.dialog.dismiss();
                Sheet.load(a,title,()->{
                    File out=restore?new File(root,"saves"):backups;
                    if(Files.isSymbolicLink(out.toPath()) || !folder(out.getParentFile()))throw new IOException();
                    if(!out.isDirectory()&&!out.mkdir())throw new IOException();
                    String stamp=new SimpleDateFormat("yyyyMMdd-HHmmss",Locale.ROOT).format(new Date());
                    String name=folder.getName();
                    if(restore)name=name.replaceFirst("^[0-9]{8}-[0-9]{6} _ ","")+" _ "+stamp;
                    else name=stamp+" _ "+name;
                    return LibraryTransfer.snapshot(folder,out,name);
                },p->TransferDialog.review(a,p,title,()->{}),R.string.q2_error);
            });
            d.show();
        },R.string.q2_error);
    }
}
