package com.qcl.launcher.launcher.launch.check;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.regex.Pattern;

/** Local pre-launch projection only. Network policy stays with the normal asset verifier. */
final class LegacyAssets {
    private static final Pattern HASH=Pattern.compile("[0-9a-f]{40}");
    private static final Pattern ID=Pattern.compile("[A-Za-z0-9_-][A-Za-z0-9_.-]{0,127}");
    private final Path assets,game;
    private final String id;
    private final boolean resources;
    int copied,found,missing,restored,failed,overrides;
    boolean hasMusic,hasClick;

    LegacyAssets(File root,File gameDir,String id,boolean resources){
        if(!validIndex(id))throw new IllegalArgumentException("asset index id");
        this.assets=root.toPath().toAbsolutePath().normalize().resolve("assets");
        this.game=gameDir.toPath().toAbsolutePath().normalize();
        this.id=id;
        this.resources=resources;
    }
    static boolean validIndex(String id){
        return id!=null && ID.matcher(id).matches() && !id.contains("..");
    }
    static boolean valid(String key,String hash){
        if(key==null||key.isEmpty()||key.length()>512||key.contains("\\")||key.contains(":")||
                key.startsWith("/")||key.contains("..")||key.indexOf(0)>=0||hash==null||!HASH.matcher(hash).matches())return false;
        for(String part:key.split("/",-1))if(part.isEmpty()||part.equals("."))return false;
        return true;
    }
    private static Path under(Path root,String name)throws IOException{
        Path file=root.resolve(name).normalize();
        if(!file.startsWith(root)||file.equals(root))throw new IOException("Unsafe path");
        for(Path p=file;p!=null;p=p.getParent()){
            if(Files.isSymbolicLink(p))throw new IOException("Linked asset");
            if(p.equals(root))break;
        }
        return file;
    }
    private static boolean matches(Path p,String hash,long size)throws IOException{
        if(!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)||Files.size(p)<=0||(size>0&&Files.size(p)!=size))return false;
        MessageDigest md;
        try{md=MessageDigest.getInstance("SHA-1");}catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
        byte[] buf=new byte[16384];
        try(InputStream in=Files.newInputStream(p)){
            for(int n;(n=in.read(buf))!=-1;)md.update(buf,0,n);
        }
        byte[] digest=md.digest();
        for(int i=0;i<digest.length;i++)if((digest[i]&255)!=
                (Character.digit(hash.charAt(2*i),16)*16+Character.digit(hash.charAt(2*i+1),16)))return false;
        return true;
    }
    private Path object(String hash)throws IOException{
        return under(assets,"objects/"+hash.substring(0,2)+"/"+hash);
    }
    private static void publish(Path src,Path dest,String hash,long size)throws IOException{
        Files.createDirectories(dest.getParent());
        Path tmp=Files.createTempFile(dest.getParent(),".qcl-",".part");
        try{
            Files.copy(src,tmp,StandardCopyOption.REPLACE_EXISTING);
            if(!matches(tmp,hash,size))throw new IOException("Incomplete asset");
            try{Files.move(tmp,dest,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
            catch(AtomicMoveNotSupportedException unavailable){Files.move(tmp,dest,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(tmp);}
    }
    /** If objects/ was cleared, an exact local copy is just as valid offline. */
    boolean recover(String key,String hash,long size){
        if(!valid(key,hash))return false;
        try{
            Path target=object(hash),v=under(assets,"virtual/"+id+"/"+key);
            if(matches(v,hash,size))publish(v,target,hash,size);
            else if(resources){
                Path r=under(game,"resources/"+key);
                if(!matches(r,hash,size))return false;
                publish(r,target,hash,size);
            }else return false;
            restored++;return true;
        }catch(IOException|SecurityException error){return false;}
    }
    private boolean place(Path src,Path root,String key,String hash,long size,boolean preserve){
        try{
            Path dest=under(root,key);
            if(matches(dest,hash,size)){found++;return true;}
            if(preserve&&Files.isRegularFile(dest,LinkOption.NOFOLLOW_LINKS)&&Files.size(dest)>0){
                overrides++;return false; // May be an intentional resource override. Keep the verified copy in virtual/.
            }
            publish(src,dest,hash,size);
            copied++;
            return true;
        }catch(IOException|SecurityException unavailable){failed++;return false;}
    }
    void project(String key,String hash,long size){
        if(!valid(key,hash)){failed++;return;}
        try{
            Path src=object(hash);
            if(!matches(src,hash,size)){missing++;return;}
            boolean projected=place(src,assets,"virtual/"+id+"/"+key,hash,size,false);
            if(resources)projected|=place(src,game,"resources/"+key,hash,size,true);
            if(key.startsWith("icons/")||key.startsWith("pack."))place(src,assets,key,hash,size,true);
            if(!projected)return;
            if((key.startsWith("music/calm")||key.startsWith("sounds/music/game/calm"))&&key.endsWith(".ogg"))hasMusic=true;
            if(key.equals("newsound/random/click.ogg")||key.equals("sound3/random/click.ogg")
                    ||key.equals("sound/random/click.ogg")||key.equals("sounds/random/click.ogg"))hasClick=true;
        }catch(IOException|SecurityException unavailable){failed++;}
    }
    @Override public String toString(){
        return id+" mapped="+copied+" ready="+found+" restored="+restored+" missing="+missing+
                " skipped="+failed+" overrides="+overrides+" click="+hasClick+" calm="+hasMusic;
    }
}
