package com.qcl.launcher.localization;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import android.util.Log;
import com.qcl.launcher.R;
import com.qcl.launcher.launcher.launch.pojav.PojavMinecraftActivity;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.*;

/** Installed once for a matching game launch. Activity lifecycle is observed, never patched. */
final class WorldSession implements Application.ActivityLifecycleCallbacks {
    private final Application app;
    private final WorldStore worlds;
    private final File root;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ScheduledExecutorService queue=Executors.newSingleThreadScheduledExecutor(r->{
        Thread t=new Thread(r,"QCL2-local-maps");t.setDaemon(true);return t;
    });
    private final Set<String> handled=new HashSet<>();
    private volatile Activity owner;
    private volatile boolean resumed,closed;
    private Job active;
    private WorldPanel dialog;
    private boolean scheduled;
    private static final String TAG="QCL2-Worlds";
    private static final class Job {
        final File dir;
        final boolean saving;
        WorldStore.Plan plan;
        boolean pending;
        Job(File dir){this.dir=dir;saving=has("save");}
        boolean has(String s){return new File(dir,s).isFile();}
        void signal(String s)throws IOException{
            if(!new File(dir,s).createNewFile())throw new IOException("Duplicate operation");
        }
        void cancel(){
            try{if(!has("ok")&&!has("cancel"))signal("cancel");}
            catch(IOException ignored){}
        }
    }
    WorldSession(Application app,WorldStore worlds,File root){
        this.app=app;this.worlds=worlds;this.root=root;
    }
    void register(){app.registerActivityLifecycleCallbacks(this);}
    @Override public void onActivityResumed(Activity a){
        if(a instanceof PojavMinecraftActivity)resume(a);
    }
    void resume(Activity a){
        if(closed)return;
        owner=a;resumed=true;
        if(!scheduled){
            scheduled=true;
            queue.execute(()->WorldMailbox.prune(root,System.currentTimeMillis()));
            queue.scheduleWithFixedDelay(this::tick,0,150,TimeUnit.MILLISECONDS);
        }
    }
    @Override public void onActivityPaused(Activity a){if(owner==a)resumed=false;}
    @Override public void onActivityDestroyed(Activity a){
        if(owner!=a)return;
        closed=true;resumed=false;
        dismiss();owner=null;
        app.unregisterActivityLifecycleCallbacks(this);
        queue.execute(()->{
            if(active!=null&&!active.pending)active.cancel();
        });
        queue.shutdown();
    }
    @Override public void onActivityStarted(Activity a){}
    @Override public void onActivityCreated(Activity a,Bundle state){
        if(!closed&&a instanceof PojavMinecraftActivity)owner=a;
    }
    @Override public void onActivitySaveInstanceState(Activity a,Bundle state){}
    @Override public void onActivityStopped(Activity a){}
    private void dismiss(){
        if(dialog!=null){dialog.close();dialog=null;}
    }
    private void toast(int message){
        if(!closed)Toast.makeText(app,message,Toast.LENGTH_LONG).show();
    }
    private static int explain(Exception error){
        if(error instanceof WorldStore.Issue){
            switch(((WorldStore.Issue)error).why){
                case NAME:return R.string.q2_w_bad_name;
                case EXISTS:return R.string.q2_w_exists;
                case CHANGED:return R.string.q2_w_changed;
                case FOREIGN:return R.string.q2_w_foreign;
                case SPACE:return R.string.q2_w_space;
                case INVALID:return R.string.q2_w_invalid;
                default:break;
            }
        }
        return R.string.q2_w_disk;
    }
    private void complete(Job job,int message){
        if(job!=active)return;
        active=null;
        // Only the temporary payload created for this exact request; retain the receipt until the VM consumes it.
        File temp=new File(job.dir,"world");
        boolean terminal=job.has("ok")||job.has("loaded")||job.has("aborted")||job.has("failed")||
                job.has("cancel")&&(!job.pending||job.has("written"));
        if(terminal&&temp.isFile()&&!Files.isSymbolicLink(temp.toPath()))temp.delete();
        ui.post(()->{dismiss();if(message!=0)toast(message);});
    }
    private void send(Runnable r){if(!closed&&!queue.isShutdown())try{queue.execute(r);}catch(RejectedExecutionException ignored){}}
    private void choose(Job job,WorldStore.Entry selected,String typed){
        if(active!=job||job.pending||closed)return;
        try{
            if(job.saving)job.plan=worlds.plan(typed,selected);
            else worlds.load(selected,job.dir);
            if(job.has("aborted")||closed){job.cancel();complete(job,0);return;}
            job.signal("ready");
            job.pending=true;
            // Return focus to the game for the next render tick, including while a soft keyboard was visible.
            ui.post(()->{dismiss();toast(job.saving?R.string.q2_w_saving:R.string.q2_w_loading);});
        }catch(Exception error){
            int why=explain(error);
            ui.post(()->{if(dialog!=null)dialog.error(why);});
        }
    }
    // Use the existing single-threaded queue. Library management must not signal "ready"
    // or change the active game request, even when invoked in the middle of a save.
    private final class Manager implements WorldPanel.Library {
        private final Job job;
        Manager(Job job){this.job=job;}
        private boolean live(){
            return active==job&&!job.pending&&!closed&&!job.has("aborted")&&!job.has("failed");
        }
        private void failed(Exception e){
            int why=explain(e);
            ui.post(()->{if(!closed&&dialog!=null)dialog.error(why);});
        }
        private void list(int message){
            if(!live())return;
            try{
                List<WorldStore.Entry> latest=worlds.list(false);
                ui.post(()->{if(!closed&&dialog!=null)dialog.updated(latest,message);});
            }catch(Exception error){
                if(message==0)failed(error);
                else {job.cancel();complete(job,R.string.q2_lib_updated);}
            }
        }
        @Override public void refresh(){send(()->list(0));}
        @Override public void inspect(WorldStore.Entry entry,WorldPanel.Action op){
            send(()->{
                if(!live())return;
                try{
                    WorldStore.Choice c=worlds.inspect(entry);
                    if(live())ui.post(()->{if(!closed&&dialog!=null)dialog.review(c,op);});
                }catch(Exception error){failed(error);}
            });
        }
        @Override public void change(WorldStore.Choice c,WorldPanel.Action op,String as){
            send(()->{
                if(!live())return;
                try{
                    switch(op){
                        case RESTORE:
                            worlds.restore(c,as);list(R.string.q2_lib_restored);break;
                        case REMOVE:
                            worlds.remove(c);list(c.entry.historical?R.string.q2_lib_purged:R.string.q2_lib_moved);break;
                        default:throw new IOException("Unknown library action");
                    }
                }catch(Exception error){failed(error);}
            });
        }
    }
    private void offer(Job job)throws IOException{
        List<WorldStore.Entry> rows=worlds.list(false); // history is visible in both modes
        ui.post(()->{
            Activity a=owner;
            if(closed||!resumed||a==null||a.isFinishing()||a.isDestroyed()||job.has("aborted")||job.has("failed")){
                send(()->{job.cancel();complete(job,0);});return;
            }
            try{
                dialog=new WorldPanel(a,worlds,job.saving,rows,
                    (entry,name)->send(()->choose(job,entry,name)),
                    ()->send(()->{if(active==job&&!job.pending){job.cancel();complete(job,0);}}),
                    new Manager(job));
                dialog.show();
                send(()->{
                    if(active==job)try{job.signal("shown");}
                    catch(IOException error){job.cancel();complete(job,R.string.q2_w_disk);}
                });
            }catch(RuntimeException failure){
                send(()->{job.cancel();complete(job,R.string.q2_w_disk);});
            }
        });
    }
    private void tick(){
        if(closed||!resumed)return;
        try{
            Job job=active;
            if(job!=null){
                if(job.has("failed")){complete(job,R.string.q2_w_io_failed);return;}
                if(job.has("aborted")){complete(job,0);return;}
                if(!job.pending)return;
                if(!job.saving){
                    if(job.has("loaded"))complete(job,R.string.q2_w_loaded);
                    return;
                }
                if(!job.has("written"))return;
                File backup=worlds.publish(job.plan,job.dir);
                job.signal("ok");
                complete(job,backup==null?R.string.q2_w_saved:R.string.q2_w_saved_backup);
                return;
            }
            File[] dirs=root.listFiles();
            if(dirs==null)return;
            for(File dir:dirs){
                if(!dir.getName().startsWith("pick-")||handled.contains(dir.getName())||
                    Files.isSymbolicLink(dir.toPath())||!dir.isDirectory()||!dir.getCanonicalFile().equals(dir))continue;
                Job candidate=new Job(dir);
                if(candidate.has("load")==candidate.saving)continue;
                handled.add(dir.getName());
                if(candidate.has("aborted")||candidate.has("failed"))continue;
                active=candidate;offer(active);break;
            }
        }catch(Exception error){
            Log.w(TAG,"Local map: "+error.getClass().getSimpleName());
            if(active!=null){active.cancel();complete(active,explain(error));}
        }
    }
}
