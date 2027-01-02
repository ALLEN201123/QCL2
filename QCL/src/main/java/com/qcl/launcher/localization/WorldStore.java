package com.qcl.launcher.localization;

import java.io.*;
import java.nio.file.*;
import java.text.SimpleDateFormat;
import java.util.*;

/** The Android side owns the library, the picker, naming and publication.
 * The JVM only reads/writes the operation's private "world" file, never an external destination. */
final class WorldStore {
    enum Problem { NAME, EXISTS, CHANGED, FOREIGN, INVALID, SPACE, DISK }
    static final class Issue extends IOException {
        final Problem why;
        Issue(Problem p){super(p.name());why=p;}
    }
    static final class Entry {
        final String name,file;
        final boolean historical;
        final long bytes,modified;
        Entry(File f,boolean history,String ext){
            file=f.getName();name=file.substring(0,file.length()-ext.length());
            bytes=f.length();modified=f.lastModified();historical=history;
        }
        String title(){
            // Private history names carry a timestamp and a collision suffix, not part of the visible title.
            return historical?name.replaceFirst("(?<=.)-[0-9]{8}-[0-9]{6}-[0-9]+$",""):name;
        }
    }
    static final class Plan {
        final File target;
        final String original;
        final Entry selected;
        Plan(File file,String hash,Entry entry){target=file;original=hash;selected=entry;}
    }
    /** Capture the exact file before showing the final confirmation, not merely a row number. */
    static final class Choice {
        final Entry entry;
        private final String hash;
        private final WorldStore owner;
        private Choice(WorldStore owner,Entry entry,String hash){
            this.owner=owner;this.entry=entry;this.hash=hash;
        }
    }
    private final File saves,history,records;
    final boolean indev;
    final String id,ext;
    WorldStore(File game,File privateRoot,LegacyFont profile)throws IOException{
        if(!profile.worlds()||!game.isAbsolute()||!game.isDirectory()||!privateRoot.isDirectory())
            throw new IOException("Unknown world profile");
        this.id=profile.id;
        indev=id.startsWith("in-");ext=indev?".mclevel":".mine";
        saves=new File(game.getCanonicalFile(),"saves");
        history=new File(saves,".qcl2-history");
        records=new File(privateRoot.getCanonicalFile(),"receipts");
        checkDir(saves,false);
    }
    private static boolean checkDir(File dir,boolean create)throws IOException{
        if(Files.isSymbolicLink(dir.toPath())||!dir.getCanonicalFile().equals(dir))throw new Issue(Problem.DISK);
        if(create&&!dir.isDirectory()&&!dir.mkdir()&&!dir.isDirectory())throw new Issue(Problem.DISK);
        if(dir.exists()&&!dir.isDirectory())throw new Issue(Problem.DISK);
        return dir.isDirectory();
    }
    private static boolean safe(String raw){
        if(raw==null||raw.isEmpty()||raw.length()>160||!raw.equals(raw.trim())||
           raw.startsWith(".")||raw.endsWith(".")||raw.contains(".."))return false;
        for(int i=0;i<raw.length();i++){
            char c=raw.charAt(i);
            if(Character.isHighSurrogate(c)){
                if(i+1>=raw.length()||!Character.isLowSurrogate(raw.charAt(++i)))return false;
                continue;
            }
            if(Character.isLowSurrogate(c))return false;
            if("\\/:*?\"<>|".indexOf(c)>=0||Character.isISOControl(c)||Character.getType(c)==Character.FORMAT)return false;
        }
        return true;
    }
    private static boolean regular(File f)throws IOException{
        return f.isFile()&&!Files.isSymbolicLink(f.toPath())&&f.equals(f.getCanonicalFile());
    }
    private void collect(List<Entry> out,File dir,boolean old)throws IOException{
        if(!checkDir(dir,false))return;
        try(DirectoryStream<Path> files=Files.newDirectoryStream(dir.toPath())){
            for(Path path:files){
                File f=path.toFile();
                String name=f.getName();
                if(name.length()<=ext.length()||!name.toLowerCase(Locale.ROOT).endsWith(ext)||!safe(name)||!regular(f))continue;
                out.add(new Entry(f,old,ext));
            }
        }
    }
    List<Entry> list(boolean saving)throws IOException{
        List<Entry> out=new ArrayList<>();
        if(!checkDir(saves,false))return out;
        collect(out,saves,false);if(!saving)collect(out,history,true);
        Collections.sort(out,(a,b)->{
            if(a.historical!=b.historical)return a.historical?1:-1;
            int order=Long.compare(b.modified,a.modified);
            return order!=0?order:a.file.compareToIgnoreCase(b.file);
        });
        return out;
    }
    private File file(Entry e)throws IOException{
        if(e==null||!safe(e.file)||!e.file.toLowerCase(Locale.ROOT).endsWith(ext))throw new Issue(Problem.NAME);
        File parent=e.historical?history:saves;
        if(!checkDir(saves,false)||!checkDir(parent,false))throw new Issue(Problem.CHANGED);
        File result=new File(parent,e.file);
        if(!regular(result)||result.length()!=e.bytes||result.lastModified()!=e.modified)throw new Issue(Problem.CHANGED);
        return result;
    }
    private File destination(String typed)throws IOException{
        String name=typed==null?"":typed.trim();
        if(name.toLowerCase(Locale.ROOT).endsWith(ext))name=name.substring(0,name.length()-ext.length());
        if(!safe(name)||name.codePointCount(0,name.length())>48||
                name.matches("(?i)(con|prn|aux|nul|com[1-9]|lpt[1-9])(?:\\..*)?"))throw new Issue(Problem.NAME);
        return new File(saves,name+ext);
    }
    Plan plan(String typed,Entry overwrite)throws IOException{
        if(overwrite==null){
            File target=destination(typed);
            checkDir(saves,false);
            if(target.exists()||Files.isSymbolicLink(target.toPath()))throw new Issue(Problem.EXISTS);
            return new Plan(target,null,null);
        }
        if(overwrite.historical)throw new Issue(Problem.NAME);
        File target=file(overwrite);
        String before=LegacyFont.hash(target,LevelCheck.MAX);
        allowed(before);
        return new Plan(target,before,overwrite);
    }
    private void allowed(String hash)throws IOException{
        boolean own=false,recorded=false;
        if(checkDir(records,false)){
            File record=new File(records,hash);
            if(checkDir(record,false)){
                recorded=true;
                own=regular(new File(record,id));
            }
        }
        // Classic uses ObjectInputStream. Never send an imported, changed or cross-version file to it.
        if(!own&&(!indev||recorded))throw new Issue(Problem.FOREIGN);
    }
    private void record(String hash)throws IOException{
        checkDir(records,true);
        File folder=new File(records,hash);
        checkDir(folder,true);
        File mark=new File(folder,id);
        if(!mark.createNewFile()&&!regular(mark))throw new Issue(Problem.DISK);
    }
    private static void room(File dir,long size)throws IOException{
        long free=dir.getUsableSpace();
        if(free>0&&free<size+4L*1024*1024)throw new Issue(Problem.SPACE);
    }
    private static void copy(File from,File dst,String hash)throws IOException{
        if(!regular(from)||!regular(dst)||dst.length()!=0)throw new Issue(Problem.DISK);
        try(InputStream in=Files.newInputStream(from.toPath(),LinkOption.NOFOLLOW_LINKS);
            FileOutputStream out=new FileOutputStream(dst)){
            byte[] buf=new byte[32768];int total=0;
            for(int n;(n=in.read(buf))>0;){
                if((total+=n)>LevelCheck.MAX)throw new Issue(Problem.INVALID);
                out.write(buf,0,n);
            }
            out.getFD().sync();
        }
        if(!hash.equals(LegacyFont.hash(dst,LevelCheck.MAX)))throw new Issue(Problem.CHANGED);
    }
    private static void verify(File f,boolean indev)throws IOException{
        try{LevelCheck.verify(f,indev);}
        catch(LevelCheck.Invalid error){throw new Issue(Problem.INVALID);}
    }
    void load(Entry choice,File job)throws IOException{
        File source=file(choice);
        if(choice.bytes<24||choice.bytes>LevelCheck.MAX)throw new Issue(Problem.INVALID);
        String hash=LegacyFont.hash(source,LevelCheck.MAX);
        allowed(hash);
        File dst=new File(job,"world");
        room(job,choice.bytes);
        if(!dst.createNewFile())throw new Issue(Problem.DISK);
        try{
            copy(source,dst,hash);
            verify(dst,indev);
        }catch(IOException problem){dst.delete();throw problem;}
    }
    private void unchanged(Plan plan)throws IOException{
        if(plan.selected==null){
            if(plan.target.exists()||Files.isSymbolicLink(plan.target.toPath()))throw new Issue(Problem.EXISTS);
        }else if(!file(plan.selected).equals(plan.target)||!LegacyFont.hash(plan.target,LevelCheck.MAX).equals(plan.original))
            throw new Issue(Problem.CHANGED);
    }
    synchronized Choice inspect(Entry selected)throws IOException{
        File path=file(selected);
        if(selected.bytes<24||selected.bytes>LevelCheck.MAX)throw new Issue(Problem.INVALID);
        String hash=LegacyFont.hash(path,LevelCheck.MAX);
        allowed(hash);
        // Never deserialize Classic objects here. Verify only the bounded save envelope.
        verify(path,indev);
        file(selected);
        return new Choice(this,selected,hash);
    }
    private Plan checked(Choice c)throws IOException{
        if(c==null||c.owner!=this)throw new Issue(Problem.CHANGED);
        Plan plan=new Plan(file(c.entry),c.hash,c.entry);
        unchanged(plan);
        allowed(c.hash);
        return plan;
    }
    /** Removing a current world is reversible. Only a separately confirmed history row is permanent. */
    synchronized void remove(Choice c)throws IOException{
        Plan src=checked(c);
        if(!c.entry.historical){
            room(saves,c.entry.bytes);
            File kept=archive(src);
            if(!regular(kept)||!c.hash.equals(LegacyFont.hash(kept,LevelCheck.MAX)))throw new Issue(Problem.DISK);
        }
        // Re-check parent, name, timestamp, length and contents after any copy.
        unchanged(src);
        Files.delete(src.target.toPath());
        // A receipt belongs to the content, not to one filename. Other copies may still need it.
    }
    /** Restore as a new current world; neither consumes the history row nor replaces an existing file. */
    synchronized void restore(Choice c,String name)throws IOException{
        Plan src=checked(c);
        if(!c.entry.historical)throw new Issue(Problem.NAME);
        Plan dst=plan(name,null);
        room(saves,c.entry.bytes);
        File temp=File.createTempFile(".q2-",".part",saves);
        try{
            copy(src.target,temp,c.hash);
            verify(temp,indev);
            unchanged(src);
            unchanged(dst);
            Files.move(temp.toPath(),dst.target.toPath());
        }finally{if(temp.exists())temp.delete();}
    }
    private File archive(Plan plan)throws IOException{
        checkDir(history,true);
        String prefix=new SimpleDateFormat("yyyyMMdd-HHmmss",Locale.US).format(new Date());
        String name=plan.selected.name;
        if(name.codePointCount(0,name.length())>48)name=name.substring(0,name.offsetByCodePoints(0,48));
        File file=File.createTempFile(name+"-"+prefix+"-",ext,history);
        try{copy(plan.target,file,plan.original);return file;}
        catch(IOException failure){file.delete();throw failure;}
    }
    synchronized File publish(Plan plan,File job)throws IOException{
        File input=new File(job,"world");
        if(!regular(input)||!regular(new File(job,"written")))throw new Issue(Problem.INVALID);
        verify(input,indev);
        String hash=LegacyFont.hash(input,LevelCheck.MAX);
        checkDir(saves,true);unchanged(plan);
        room(saves,input.length()+(plan.selected==null?0:plan.selected.bytes));
        File stage=File.createTempFile(".q2-",".part",saves),backup=null;
        try{
            copy(input,stage,hash);
            if(plan.original!=null)backup=archive(plan);
            record(hash);
            unchanged(plan);
            if(plan.original==null)Files.move(stage.toPath(),plan.target.toPath());
            else Files.move(stage.toPath(),plan.target.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            if(!hash.equals(LegacyFont.hash(plan.target,LevelCheck.MAX)))throw new Issue(Problem.DISK);
            return backup;
        }finally{if(stage.exists())stage.delete();}
    }
}
