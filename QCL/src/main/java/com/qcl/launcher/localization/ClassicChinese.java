package com.qcl.launcher.localization;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.qcl.launcher.R;
import com.qcl.launcher.launcher.q2.Sheet;
import com.qcl.launcher.manifest.AppManifest;
import java.io.File;
import java.nio.file.Files;

/** Launch preferences, never an installer. Language and manual saves are separate switches. */
public final class ClassicChinese {
    private static final String TAG="QCL2-Classic";
    private static final String[] MODES={"zh_CN","font","en_US"};
    private static final int[] LABELS={R.string.q2_zh_full,R.string.q2_zh_font,R.string.q2_zh_off};
    private static final int[] DETAILS={R.string.q2_zh_full_help,R.string.q2_zh_font_help,R.string.q2_zh_off_help};
    private ClassicChinese(){}
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("qcl_legacy_cn",Context.MODE_PRIVATE);}
    static int selected(Context c){
        String s=prefs(c).getString("lang",MODES[0]);
        for(int i=0;i<MODES.length;i++)if(MODES[i].equals(s))return i;
        return 2;
    }
    public static int title(Context c){return LABELS[selected(c)];}
    public static void show(Activity a,Runnable refresh){
        Sheet sheet=new Sheet(a,R.string.q2_zh);
        SheetChoice.addIntro(a,sheet,R.string.q2_zh_intro);
        int current=selected(a);
        for(int i=0;i<MODES.length;i++){
            final int mode=i;
            SheetChoice.choice(a,sheet,i==current,LABELS[i],DETAILS[i],()->{
                prefs(a).edit().putString("lang",MODES[mode]).apply();
                if(refresh!=null)refresh.run();
                Toast.makeText(a,R.string.q2_zh_next,Toast.LENGTH_SHORT).show();
            });
        }
        sheet.label(R.string.q2_zh_clean);
        sheet.show();
    }
    static boolean worlds(Context c){return prefs(c).getBoolean("world_picker",true);}
    public static void picker(Activity a){
        Sheet sheet=new Sheet(a,R.string.q2_zh_picker);
        SheetChoice.addIntro(a,sheet,R.string.q2_zh_scope);
        boolean active=worlds(a);
        for(int i=0;i<2;i++){
            final boolean on=i==0;
            SheetChoice.choice(a,sheet,on==active,on?R.string.q2_zh_pick_on:R.string.q2_zh_pick_off,
                on?R.string.q2_zh_pick_help:R.string.q2_zh_pick_original,()->{
                    prefs(a).edit().putBoolean("world_picker",on).apply();
                    Toast.makeText(a,R.string.q2_zh_next,Toast.LENGTH_SHORT).show();
                });
        }
        sheet.label(R.string.q2_zh_limits);
        sheet.show();
    }
    private static final class SheetChoice {
        static void addIntro(Activity a,Sheet d,int id){
            TextView t=d.label(id);t.setTextColor(Sheet.ACCENT);
        }
        static void choice(Activity a,Sheet d,boolean checked,int title,int detail,Runnable choose){
            String caption=a.getString(title);
            if(checked)caption=a.getString(R.string.q2_zh_selected,caption);
            LinearLayout cell=d.item(checked?R.drawable.q2_zh_checked:R.drawable.q2_zh_empty,caption,choose);
            cell.setSelected(checked);
            if(checked)((TextView)cell.getChildAt(1)).setTextColor(Sheet.ACCENT);
            TextView hint=d.label(detail);hint.setTextSize(13);hint.setPadding(d.dp(40),0,d.dp(5),d.dp(7));
        }
    }
    public static String forLaunch(Context ctx,String version,String game,String javaHome,String flags){
        String original=flags==null?"":flags;
        if(ctx==null||version==null||javaHome==null||original.contains("libqcl2zh.so")||
            original.contains("-agentlib:jdwp")||original.contains("-Xrunjdwp"))return original;
        try{
            int style=selected(ctx);
            boolean picker=worlds(ctx);
            LegacyFont info=LegacyFont.inspect(new File(version));
            if(info==null)return original;
            if(info==LegacyFont.PATCHED){
                Log.i(TAG,"Old patched client left untouched");
                new android.os.Handler(android.os.Looper.getMainLooper()).post(
                    ()->Toast.makeText(ctx,R.string.q2_zh_patched,Toast.LENGTH_LONG).show());
                return original;
            }
            boolean motion=info.motionEnabled(original);
            if(info==LegacyFont.RD_HUMAN&&!motion)return original;
            original=info.launchDefaults(original);
            boolean audio=info.audioEnabled(original);
            if(!motion&&!audio&&style==2&&(!picker||!info.worlds()))return original;
            String arch=AgentFiles.machine(new File(ctx.getApplicationInfo().nativeLibraryDir,"libpojavexec.so"));
            if(!AgentFiles.compatible(new File(AppManifest.JAVA_DIR),new File(javaHome),arch))return original;
            File root=ctx.getDir("qcl2_classic",Context.MODE_PRIVATE).getCanonicalFile();
            File session=null;
            WorldStore store=null;
            Application app=(Application)ctx.getApplicationContext();
            if(picker&&info.worlds()&&game!=null){
                try{
                    store=new WorldStore(new File(game),root,info);
                    session=Files.createTempDirectory(root.toPath(),"play-").toFile();
                }catch(Exception e){Log.w(TAG,"World folder unavailable: "+e.getClass().getSimpleName());}
            }
            boolean registered=false;
            try{
                AgentFiles.Prepared plan=AgentFiles.prepare(root,key->ctx.getAssets().open(key),arch,info,style,session,audio);
                if(plan.option.isEmpty())return original;
                if(plan.picker){
                    new WorldSession(app,store,session).register();
                    registered=true;
                }
                if(motion)Log.i(TAG,"rd-161348: requested human motion timing correction");
                else Log.i(TAG,"Profile "+info.id+"; text="+(plan.text?style:2)+"; local picker="+plan.picker+"; audio plan="+(plan.audio?info.audioPlan:0));
                return original.trim().isEmpty()?plan.option:plan.option+" "+original.trim();
            }finally{
                // Only this launch's new, empty, app-private play-* directory. Never recurse.
                if(session!=null&&!registered){
                    try{Files.deleteIfExists(session.toPath());}
                    catch(java.io.IOException|SecurityException ignored){Log.w(TAG,"Unused picker directory retained");}
                }
            }
        }catch(Exception|LinkageError unavailable){
            Log.w(TAG,"Original client: "+unavailable.getClass().getSimpleName());
            return original;
        }
    }
}
