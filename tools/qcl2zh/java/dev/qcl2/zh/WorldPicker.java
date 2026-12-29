package dev.qcl2.zh;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.nio.file.*;

/** One request per original screen, no auto-pick and no waiting inside a frame.
 * Android chooses a name or a world. The VM only sees its own private staging file. */
final class WorldPicker {
    private final String load,save;
    private final Path root;
    private WorldAccess access;
    private Path operation;
    private WeakReference<Object> last=new WeakReference<>(null);
    private long opened,nextCheck,started;
    private boolean executing,offered;
    private static String binary(String signature){
        if(!signature.startsWith("L")||!signature.endsWith(";"))throw new IllegalArgumentException("menu");
        return signature.substring(1,signature.length()-1).replace('/','.');
    }
    WorldPicker(String menu,String saving,String path)throws IOException {
        load=binary(menu);save=binary(saving);
        root=Paths.get(path).toRealPath();
        if(!Files.isDirectory(root,LinkOption.NOFOLLOW_LINKS))throw new IOException("No session");
    }
    private boolean has(String n){return Files.isRegularFile(operation.resolve(n),LinkOption.NOFOLLOW_LINKS);}
    private void signal(String n)throws IOException{Files.createFile(operation.resolve(n));}
    private void finish(boolean success)throws Exception {
        WorldAccess old=access;
        access=null;
        if(old!=null)old.close(success);
    }
    boolean frame(Object screen) {
        if(screen==null)return false;
        long now=System.nanoTime();
        try{
            if(last.get()!=screen){
                if(access!=null && operation!=null)signal("aborted");
                last=new WeakReference<>(screen);
                access=null;operation=null;
                WorldAccess selected=new WorldAccess(screen,load,save);
                if(!selected.current())return false;
                access=selected;
                operation=Files.createTempDirectory(root,"pick-");
                executing=false;offered=false;opened=now;started=0;
                signal(selected.saving?"save":"load");
                nextCheck=now;
            }
            if(access==null)return false;
            if(now-nextCheck<0)return true;
            nextCheck=now+50000000L;
            if(!access.current()){signal("aborted");access=null;return false;}
            if(!offered)offered=has("shown");
            if(has("cancel")||now-opened>(offered?1800L:20L)*1000000000L||
                    executing && now-started>120000000000L){
                signal("aborted");finish(false);return true;
            }
            if(executing){
                if(has("ok"))finish(true);
                return true;
            }
            if(!offered||!has("ready"))return true;
            // Latch before IO. No second write/load even if the next frame arrives late.
            executing=true;started=now;
            Path transfer=operation.resolve("world");
            if(access.saving){
                access.write(transfer);signal("written");
            }else{
                access.load(transfer);signal("loaded");finish(true);
            }
            return true;
        }catch(Throwable failure){
            System.err.println("[QCL2-SAVES] "+failure.getClass().getSimpleName());
            if(operation!=null)try{signal("failed");}catch(Throwable ignored){}
            try{finish(false);}catch(Throwable ignored){}
            return false;
        }
    }
}
