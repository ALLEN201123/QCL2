package com.qcl.launcher.localization;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.concurrent.TimeUnit;

/** Only transient messages owned by the app. Never descend into saves, receipts or payloads. */
final class WorldMailbox {
    private WorldMailbox(){}
    private static boolean directory(File item,String pattern,long cutoff)throws IOException{
        return item.getName().matches(pattern)&&item.isDirectory()&&!Files.isSymbolicLink(item.toPath())&&
            item.getCanonicalFile().equals(item)&&item.lastModified()>0&&item.lastModified()<cutoff;
    }
    private static boolean marker(String s){
        switch(s){
            case "load":case "save":case "shown":case "ready":case "world":case "written":
            case "loaded":case "ok":case "failed":case "aborted":case "cancel":return true;
            default:return false;
        }
    }
    private static void expired(File job,long cutoff)throws IOException{
        if(!directory(job,"pick-[0-9]{1,24}",cutoff))return;
        File[] files=job.listFiles();
        if(files==null||files.length>11)return;
        for(File f:files){
            if(!marker(f.getName())||!f.isFile()||Files.isSymbolicLink(f.toPath())||
                !f.getCanonicalFile().equals(f)||f.lastModified()<=0||f.lastModified()>=cutoff)return;
        }
        for(File f:files)if(!f.delete())return;
        job.delete(); // Empty directories only; unexpected data is never removed.
    }
    static void prune(File current,long now){
        if(!current.getName().matches("play-[0-9]{1,24}"))return;
        long cutoff=now-TimeUnit.DAYS.toMillis(2);
        try{
            if(!current.equals(current.getCanonicalFile())||Files.isSymbolicLink(current.toPath()))return;
            File[] sessions=current.getParentFile().listFiles();
            if(sessions==null)return;
            for(File session:sessions){
                if(session.equals(current)||!directory(session,"play-[0-9]{1,24}",cutoff))continue;
                File[] jobs=session.listFiles();
                if(jobs==null)continue;
                for(File job:jobs)expired(job,cutoff);
                session.delete();
            }
        }catch(IOException|SecurityException ignored){
            // Best effort only. Failure must not delay opening the player's world.
        }
    }
}
