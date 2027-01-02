package com.qcl.launcher.launcher.setting;

import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.qcl.launcher.R;
import com.qcl.launcher.launcher.MainActivity;
import com.qcl.launcher.launcher.q2.StorageChoice;
import com.qcl.launcher.launcher.setting.launcher.LauncherSetting;
import com.qcl.launcher.manifest.AppManifest;
import com.qcl.launcher.utils.Architecture;
import com.qcl.launcher.utils.LocaleUtils;
import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** One permission decision, one serialized installer, and one handoff to the launcher. */
public class RuntimeInstallActivity extends AppCompatActivity {
    private static final Object INSTALL_LOCK=new Object();
    private final Map<String,Item> items=new LinkedHashMap<>();
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private String arch;
    private boolean busy,entered;
    private volatile boolean closed;
    private View prepareLayout;
    private Button primary,local;
    private TextView title,summary,count;
    public ProgressBar loadingProgress;
    public TextView loadingText,loadingProgressText;
    public LauncherSetting launcherSetting;

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleUtils.setLanguage(base));
    }
    @Override protected void onCreate(Bundle savedState) {
        super.onCreate(savedState);
        AppManifest.initializeManifest(this);
        setContentView(R.layout.activity_runtime_install);
        findViewById(R.id.q2_rust_boot).setOnClickListener(v->{
            if(alive() && !busy && !entered)com.qcl.launcher.launcher.starling.StarlingHub.open(this);
        });
        primary=findViewById(R.id.qcl_runtime_install);
        local=findViewById(R.id.q2_app_storage);
        title=findViewById(R.id.q2_boot_title);
        summary=findViewById(R.id.q2_boot_summary);
        count=findViewById(R.id.q2_boot_count);
        loadingProgress=findViewById(R.id.loading_progress_bar);
        loadingText=findViewById(R.id.loading_text);
        loadingProgressText=findViewById(R.id.loading_progress_text);
        prepareLayout=findViewById(R.id.qcl_prepare_layout);
        arch=architecture();
        bindItems();
        count.setText(arch);
        access(false);
    }
    private String architecture(){
        String requested=getString(R.string.q2_build_abi);
        if(!"all".equals(requested))return requested;
        int cpu=Architecture.getRuntimeArchitecture();
        if(cpu==Architecture.ARCH_ARM || cpu==Architecture.ARCH_ARM64)
            return android.os.Process.is64Bit()?"arm64":"arm";
        return android.os.Process.is64Bit()?"x86_64":"x86";
    }
    private void bindItems() {
        String abi=arch.equals("arm64")?"arm64-v8a":arch.equals("arm")?"armeabi-v7a":arch;
        // LWJGL owns the parent of JNA: install it first and always re-check JNA afterwards.
        add("lwjgl","pojav",AppManifest.POJAV_LIB_DIR,"lwjgl3/lwjgl-glfw-classes.jar",
                R.id.qcl_lwjgl_state,R.id.qcl_lwjgl_detail,R.id.qcl_lwjgl_progress);
        add("jna","lwjgl333/jna",AppManifest.POJAV_LIB_DIR+"/jna",abi+"/libjnidispatch.so",
                R.id.qcl_jna_state,R.id.qcl_jna_detail,R.id.qcl_jna_progress);
        add("cacio","caciocavallo",AppManifest.CACIOCAVALLO_DIR,"QCL_CACIO_PATCH_V4.txt",
                R.id.qcl_cacio_state,R.id.qcl_cacio_detail,R.id.qcl_cacio_progress);
        add("cacio17","caciocavallo17",AppManifest.CACIOCAVALLO17_DIR,"cacio-agent.jar",
                R.id.qcl_cacio17_state,R.id.qcl_cacio17_detail,R.id.qcl_cacio17_progress);
        String nativeDir=getApplicationInfo().nativeLibraryDir;
        add("sdl","",nativeDir==null?new File(getApplicationInfo().dataDir,"lib").getPath():nativeDir,"libSDL3.so",
                R.id.qcl_sdl_state,R.id.qcl_sdl_detail,R.id.qcl_sdl_progress);
        add("java8","java/jre8",AppManifest.JAVA_DIR+"/default",null,
                R.id.qcl_java8_state,R.id.qcl_java8_detail,R.id.qcl_java8_progress);
        add("java17","java/jre17",AppManifest.JAVA_DIR+"/JRE17",null,
                R.id.qcl_java17_state,R.id.qcl_java17_detail,R.id.qcl_java17_progress);
        add("java21","java/jre21",AppManifest.JAVA_DIR+"/JRE21",null,
                R.id.qcl_java21_state,R.id.qcl_java21_detail,R.id.qcl_java21_progress);
        if(RuntimeProbe.needed("java25",arch))
            add("java25","java/jre25",AppManifest.JAVA_DIR+"/JRE25",null,
                    R.id.qcl_java25_state,R.id.qcl_java25_detail,R.id.qcl_java25_progress);
        else {
            ((TextView)findViewById(R.id.qcl_java25_detail)).setText(R.string.q2_boot_skip);
            findViewById(R.id.q2_row_java25).setAlpha(.63f);
            findViewById(R.id.qcl_java25_state).setVisibility(View.INVISIBLE);
        }
    }
    private void add(String key,String asset,String target,String marker,int icon,int text,int progress) {
        items.put(key,new Item(key,"app_runtime/"+asset,new File(target),marker,
                findViewById(icon),findViewById(text),findViewById(progress)));
    }
    private boolean alive(){return !closed && !isFinishing() && !isDestroyed();}
    private void post(Runnable action){if(!closed)main.post(()->{if(alive())action.run();});}
    private void access(boolean returned) {
        if(!alive() || busy || entered)return;
        if(StorageChoice.privateLibrary(this) || StorageChoice.granted(this)){
            StorageChoice.select(this,false);
            check();return;
        }
        boolean initial=StorageChoice.canChoose(this);
        title.setText(R.string.q2_access_title);
        summary.setText(initial?R.string.q2_access_body:R.string.q2_access_restore);
        if(returned)Toast.makeText(this,R.string.q2_access_again,Toast.LENGTH_SHORT).show();
        primary.setEnabled(true);
        primary.setText(R.string.q2_access);
        primary.setOnClickListener(v->StorageChoice.request(this,StorageChoice.BOOT));
        local.setVisibility(initial?View.VISIBLE:View.GONE);
        local.setOnClickListener(v->{
            StorageChoice.select(this,true);
            access(false);
        });
    }
    @Override public void onRequestPermissionsResult(int id,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(id,permissions,results);
        if(id==StorageChoice.BOOT)access(true);
    }
    @Override protected void onActivityResult(int id,int code,Intent data) {
        super.onActivityResult(id,code,data);
        if(id==StorageChoice.BOOT)access(true);
    }
    @Override public void onConfigurationChanged(Configuration c){
        super.onConfigurationChanged(c);LocaleUtils.setLanguage(this);
    }
    private void check() {
        if(!alive() || entered || busy)return;
        busy=true;
        local.setVisibility(View.GONE);
        primary.setEnabled(false);
        primary.setText(R.string.q2_boot_check);
        prepareLayout.setVisibility(View.VISIBLE);
        title.setText(R.string.q2_boot);
        summary.setText(R.string.q2_boot_check);
        worker.execute(()->{
            synchronized(INSTALL_LOCK) {
                if(closed)return;
                try {
                    AppManifest.initializeManifest(this);
                    File game=new File(AppManifest.DEFAULT_GAME_DIR);
                    if(!game.isDirectory() || !game.canWrite())throw new IOException("Game directory");
                    launcherSetting=InitializeSetting.initializeLauncherSetting();
                    if(launcherSetting==null)throw new IOException("Launcher settings");
                    try {
                        InstallLauncherFile.checkBaseFiles(this);
                    } finally {
                        com.qcl.launcher.utils.file.AssetsUtils.getInstance(this).setProgressCallback(null);
                    }
                    for(String path:new String[]{"installer/forge-install-bootstrapper.jar","touch/TouchInjector.jar",
                            "touch/TouchInjector-forge.jar","login/authlib-injector/authlib-injector.jar",
                            "login/nide8auth/nide8auth.jar"}){
                        if(!RuntimeProbe.nonempty(new File(AppManifest.PLUGIN_DIR),path))
                            throw new IOException("Missing "+path);
                    }
                    if(!RuntimeProbe.nonempty(new File(AppManifest.CONTROLLER_DIR),"Default/info.json"))
                        throw new IOException("Default layout missing");
                    checkAll();
                    post(()->finishCheck(null));
                } catch(Exception e) { post(()->retry(getString(R.string.q2_boot_error))); }
            }
        });
    }
    private boolean ready(Item item) {
        try {
            if(item.marker!=null) {
                return RuntimeProbe.nonempty(item.dir,item.marker)
                        && ("sdl".equals(item.key) || RuntimeUtils.matchesAssets(this,item.dir,item.assets));
            }
            return RuntimeProbe.javaReady(item.dir,"java8".equals(item.key),arch)
                    && RuntimeUtils.isLatest(this,item.dir.getPath(),item.assets);
        }catch(Exception e){return false;}
    }
    private void checkAll(){for(Item item:items.values())item.ready=ready(item);}
    private void update() {
        int done=0;
        for(Item item:items.values()) {
            if(item.ready)done++;
            item.icon.setVisibility(View.VISIBLE);
            item.icon.setImageResource(item.ready?R.drawable.ic_baseline_done_black:R.drawable.qcl_line_download);
            item.icon.setColorFilter(item.ready?0xff95f7d4:0xff89ada9);
            item.detail.setText(item.ready?R.string.q2_boot_done:R.string.q2_boot_todo);
            item.detail.setTextColor(item.ready?0xff95f7d4:0xffaccecb);
            item.progress.setVisibility(View.GONE);
        }
        count.setText(getString(R.string.q2_boot_progress,done,items.size()));
    }
    private void finishCheck(String failure){
        busy=false;
        prepareLayout.setVisibility(View.GONE);
        update();
        boolean complete=true;
        for(Item item:items.values())complete&=item.ready;
        if(complete && failure==null){enter();return;}
        primary.setEnabled(true);
        primary.setText(failure==null?R.string.q2_boot_install:R.string.q2_boot_retry);
        primary.setOnClickListener(v->install());
        summary.setText(failure==null?getString(R.string.q2_boot_wait)+"\n\n"+getString(R.string.q2_boot_storage)
                +"\n"+getString(StorageChoice.privateLibrary(this)?R.string.q2_private_prefix:R.string.q2_shared_prefix)
                +"/QCL2/.minecraft":failure);
    }
    private void retry(String message){
        busy=false;prepareLayout.setVisibility(View.GONE);
        summary.setText(message);
        primary.setText(R.string.q2_boot_retry);
        primary.setEnabled(true);
        primary.setOnClickListener(v->access(false));
    }
    private void install(){
        if(!alive() || entered || busy)return;
        busy=true;
        primary.setEnabled(false);
        primary.setText(R.string.q2_boot_installing);
        summary.setText(R.string.q2_boot_wait);
        worker.execute(()->{
            synchronized(INSTALL_LOCK) {
                if(closed)return;
                StringBuilder failures=new StringBuilder();
                for(Item item:items.values()) {
                    if(closed || Thread.currentThread().isInterrupted())return;
                    if(ready(item))continue;
                    post(()->{
                        item.icon.setVisibility(View.GONE);item.progress.setVisibility(View.VISIBLE);
                        item.detail.setText(R.string.q2_boot_installing);
                    });
                    try {
                        if(item.marker==null){
                            RuntimeUtils.installJava(this,item.dir.getPath(),item.assets,arch,listener(item));
                        }else if(!"sdl".equals(item.key)){
                            RuntimeUtils.install(this,item.dir.getPath(),item.assets,listener(item));
                        }
                    } catch(Exception error) {
                        android.util.Log.w("QCL2-Boot",item.key+": "+error.getClass().getSimpleName());
                    }
                    item.ready=ready(item);
                    if(!item.ready) {
                        if(failures.length()>0)failures.append(", ");
                        failures.append(item.key);
                    }
                    post(this::update);
                }
                checkAll();
                String fail=failures.toString();
                post(()->finishCheck(fail.isEmpty()?null:getString(R.string.q2_boot_files,fail)));
            }
        });
    }
    private RuntimeUtils.InstallListener listener(Item item){
        return new RuntimeUtils.InstallListener(){
            long last;
            @Override public void onUpdate(String name) {
                long now=SystemClock.elapsedRealtime();
                if(now-last<120)return;
                last=now;
                post(()->item.detail.setText(new File(name).getName()));
            }
            @Override public void onStage(String stage) {
                post(()->item.detail.setText("patching".equals(stage)?R.string.splash_runtime_patching:R.string.q2_boot_installing));
            }
        };
    }
    private void enter() {
        if(!alive() || entered || busy)return;
        if(!StorageChoice.privateLibrary(this) && !StorageChoice.granted(this)){access(true);return;}
        entered=true;
        Intent intent=new Intent(this,MainActivity.class);
        intent.putExtra("fullscreen",launcherSetting!=null && launcherSetting.fullscreen);
        startActivity(intent);finish();
    }
    @Override public void onBackPressed(){
        if(!busy){super.onBackPressed();return;}
        new AlertDialog.Builder(this).setTitle(R.string.q2_boot_stop).setMessage(R.string.q2_boot_stop_detail)
            .setNegativeButton(R.string.q2_boot_stay,null)
            .setPositiveButton(R.string.q2_boot_exit,(d,i)->{stopWorker();finish();}).show();
    }
    private void stopWorker(){
        closed=true;main.removeCallbacksAndMessages(null);worker.shutdownNow();
    }
    @Override protected void onDestroy(){stopWorker();super.onDestroy();}
    private static final class Item{
        final String key,assets,marker;
        final File dir;
        final ImageView icon;final TextView detail;final ProgressBar progress;
        volatile boolean ready;
        Item(String k,String a,File d,String m,ImageView i,TextView t,ProgressBar p){
            key=k;assets=a;dir=d;marker=m;icon=i;detail=t;progress=p;
        }
    }
}
