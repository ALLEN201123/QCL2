package dev.qcl2.zh;

import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Run once on the client's resource worker. Old clients register a sound only while processing
 * an online manifest; having a resources directory alone is insufficient. No HTTP, game-file
 * writes, replacement sound engine, background polling or interception of ordinary effects.
 */
final class LocalAudio {
    private static final Pattern PART=Pattern.compile("[a-zA-Z0-9_ -]{1,100}");
    private static final Pattern TRACK=Pattern.compile("[a-zA-Z0-9_ -]{1,100}\\.(ogg|wav)",Pattern.CASE_INSENSITIVE);
    private static final int BUDGET=4096;
    private final Map<String,File> files=new LinkedHashMap<>();
    private final boolean classic, direct, later;
    private final Object receiver;
    private final Method sound, music;
    private final File resources;
    private int visited, skipped, effects, tracks;
    private boolean click, calm;

    private static Field field(Class<?> owner,String name)throws ReflectiveOperationException{
        Field f=owner.getDeclaredField(name);
        if(Modifier.isStatic(f.getModifiers()))throw new NoSuchFieldException(name);
        f.setAccessible(true);return f;
    }
    private static Method call(Class<?> owner,String name,Class<?>... args)throws ReflectiveOperationException{
        Method m=owner.getDeclaredMethod(name,args);
        if(Modifier.isStatic(m.getModifiers())||m.getReturnType()!=void.class)throw new NoSuchMethodException(name);
        m.setAccessible(true);return m;
    }
    private static Field pool(Class<?> owner,boolean classic)throws ReflectiveOperationException{
        Field found=null;
        for(Field f:owner.getDeclaredFields()){
            String t=f.getType().getName();
            boolean ok=classic?(t.equals("com.mojang.minecraft.b.k")||t.equals("com.mojang.minecraft.c.k")):
                    (t.equals("net.minecraft.client.d.c")||t.equals("net.minecraft.client.e.c"));
            if(!ok||Modifier.isStatic(f.getModifiers()))continue;
            // Early Classic also uses *.c.k for a GUI type. Require the actual registration pair.
            try{
                call(f.getType(),"a",String.class,File.class);
                if(classic)call(f.getType(),"a",File.class,String.class);
                else call(f.getType(),"b",String.class,File.class);
            }catch(NoSuchMethodException unrelated){continue;}
            if(found!=null)throw new NoSuchFieldException("Ambiguous sound engine");
            found=f;
        }
        if(found==null)throw new NoSuchFieldException("No sound engine");
        found.setAccessible(true);return found;
    }
    private LocalAudio(Object worker,int plan)throws ReflectiveOperationException{
        if(!(worker instanceof Thread)||plan<1||plan>36)throw new IllegalArgumentException();
        Class<?> type=worker.getClass();
        classic=plan==1;
        direct=plan>=8;
        later=plan>20;
        boolean named=type.getName().equals("net.minecraft.client.BackgroundDownloader");
        boolean shifted=classic||plan==10||plan==11;
        Field dir=field(type,named?"workingDirectory":shifted?"b":"a");
        Field game=field(type,named?"minecraft":shifted?"c":"b");
        if(dir.getType()!=File.class)throw new NoSuchFieldException("Resource root");
        resources=(File)dir.get(worker);
        Object client=game.get(worker);
        if(resources==null||client==null||!"resources".equals(resources.getName()))throw new IllegalArgumentException();
        if(direct){
            receiver=client;
            sound=music=call(game.getType(),named?"fileDownloaded":"a",String.class,File.class);
        }else{
            Field engine=pool(game.getType(),classic);
            receiver=engine.get(client);
            if(receiver==null)throw new IllegalStateException("No sound engine");
            Class<?> manager=engine.getType();
            sound=classic?call(manager,"a",File.class,String.class):call(manager,"a",String.class,File.class);
            music=call(manager,classic?"a":"b",String.class,File.class);
        }
    }
    private static boolean directory(File f){
        return Files.isDirectory(f.toPath(),LinkOption.NOFOLLOW_LINKS);
    }
    private static boolean usable(File f){
        long n=f.length();
        if(n<12||n>33554432L||!Files.isRegularFile(f.toPath(),LinkOption.NOFOLLOW_LINKS))return false;
        try(DataInputStream in=new DataInputStream(new FileInputStream(f))){
            int tag=in.readInt();
            if(f.getName().toLowerCase(Locale.ROOT).endsWith(".ogg"))return tag==0x4f676753;
            in.readInt();return tag==0x52494646&&in.readInt()==0x57415645;
        }catch(IOException e){return false;}
    }
    private void scan(File folder,String prefix,int depth){
        if(depth>5||visited>=BUDGET||!directory(folder))return;
        try(DirectoryStream<Path> entries=Files.newDirectoryStream(folder.toPath())){
            for(Path path:entries){
                if(++visited>BUDGET)break;
                String part=path.getFileName().toString();
                if(PART.matcher(part).matches()){
                    scan(path.toFile(),prefix+part+"/",depth+1);
                }else if(TRACK.matcher(part).matches()){
                    String key=prefix+part;
                    if(files.containsKey(key))continue;
                    if(classic && !key.startsWith("music/")&&!key.startsWith("sound/step/")&&
                            !key.equals("sound/random/click.ogg"))continue;
                    File f=path.toFile();
                    if(!usable(f)){skipped++;continue;}
                    files.put(key,f);
                }
            }
        }catch(IOException|DirectoryIteratorException unavailable){skipped++;}
    }
    private void scanRecords(File root){
        File dir=new File(root,"streaming");
        if(!directory(dir))return;
        try(DirectoryStream<Path> entries=Files.newDirectoryStream(dir.toPath())){
            for(Path entry:entries){
                if(++visited>BUDGET)break;
                String name=entry.getFileName().toString();
                String key="streaming/"+name;
                if(files.containsKey(key))continue;
                // The original client handles its own .mus codec; never rewrite or transcode the file.
                if(name.matches("[A-Za-z0-9_ -]{1,100}\\.mus")){
                    if(!Files.isRegularFile(entry,LinkOption.NOFOLLOW_LINKS) || Files.size(entry)<=0
                            || Files.size(entry)>33554432)continue;
                }else if(!TRACK.matcher(name).matches() || !usable(entry.toFile()))continue;
                files.put(key,entry.toFile());
            }
        }catch(IOException|DirectoryIteratorException unavailable){skipped++;}
    }
    private void scan(File root){
        if(!directory(root))return;
        // Prefer original sounds and the original three music tracks. Normalize later directory
        // names before resolving the old pool key ("random/click.ogg" -> "random.click").
        scan(new File(root,"music"),"music/",0);
        scan(new File(root,"sound"),"sound/",0);
        scan(new File(root,"newsound"),"sound/",0);
        scan(new File(root,"sound3"),"sound/",0);
        if(later){
            scan(new File(root,"newmusic"),"music/",0);
            scanRecords(root);
        }
    }
    private void add(String key,File f){
        boolean song=key.startsWith("music/");
        String name=key.substring(6);
        try{
            if(direct)sound.invoke(receiver,key,f);
            else if(song)music.invoke(receiver,name,f);
            else if(classic)sound.invoke(receiver,f,name);
            else sound.invoke(receiver,name,f);
            if(song){
                tracks++;
                if(name.matches("calm[0-9]*\\.(ogg|wav)"))calm=true;
            }else{
                effects++;
                if(name.equals("random/click.ogg"))click=true;
            }
        }catch(ReflectiveOperationException|LinkageError|RuntimeException failure){skipped++;}
    }
    private void load(){
        scan(resources);
        String base=System.getProperty("pojav.path.minecraft","");
        if(!base.isEmpty()){
            File shared=new File(base,"resources");
            if(!shared.equals(resources))scan(shared);
            File assets=new File(base,"assets"),virtual=new File(assets,"virtual");
            if(directory(assets)&&directory(virtual))scan(new File(virtual,"pre-1.6"));
        }
        // Register the high-priority pools first. One bad file must not block the remaining sounds.
        for(Map.Entry<String,File> e:files.entrySet()){
            if(Thread.currentThread().isInterrupted())break;
            if(e.getKey().startsWith("music/")||e.getKey().equals("sound/random/click.ogg"))add(e.getKey(),e.getValue());
        }
        for(Map.Entry<String,File> e:files.entrySet()){
            if(Thread.currentThread().isInterrupted())break;
            if(!e.getKey().startsWith("music/")&&!e.getKey().equals("sound/random/click.ogg"))add(e.getKey(),e.getValue());
        }
        System.err.println("[QCL2-AUDIO] local effects="+effects+" music="+tracks+" click="+click+
                " calm="+calm+" skipped="+skipped+" limit="+(visited>BUDGET));
    }
    static boolean register(Object worker,int plan){
        try{
            new LocalAudio(worker,plan).load();
            return true;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError incompatible){
            System.err.println("[QCL2-AUDIO] original resource worker: "+incompatible.getClass().getSimpleName());
            return false;
        }
    }
}
