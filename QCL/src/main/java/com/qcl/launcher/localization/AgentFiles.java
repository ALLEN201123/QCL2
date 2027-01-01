package com.qcl.launcher.localization;

import com.qcl.launcher.launcher.setting.RuntimeProbe;
import java.io.*;
import java.nio.file.*;

/** Only built-in, digest-pinned components in an app-private directory. No code or options from saves. */
final class AgentFiles {
    interface Assets {InputStream open(String path)throws IOException;}
    private static final int LIMIT=2*1024*1024;
    static String machine(File elf)throws IOException{
        byte[] h=new byte[20];
        try(DataInputStream in=new DataInputStream(new FileInputStream(elf))){in.readFully(h);}
        if(h[0]!=127||h[1]!='E'||h[2]!='L'||h[3]!='F'||h[5]!=1||h[16]!=3||h[17]!=0||h[19]!=0)
            throw new IOException("Not a shared ELF");
        switch(h[18]&255){
            case 183:if(h[4]==2)return "arm64";break;
            case 40:if(h[4]==1)return "arm";break;
            case 62:if(h[4]==2)return "x86_64";break;
            case 3:if(h[4]==1)return "x86";break;
        }
        throw new IOException("Unknown ELF ABI");
    }
    static String abi(String arch){
        if("arm64".equals(arch))return "arm64-v8a";
        if("arm".equals(arch))return "armeabi-v7a";
        if("x86".equals(arch)||"x86_64".equals(arch))return arch;
        throw new IllegalArgumentException("Unsupported ABI");
    }
    static boolean compatible(File javaRoot,File home,String arch)throws IOException{
        String name=home.getName();
        boolean eight=name.equals("default");
        if(!eight&&!name.equals("JRE17")&&!name.equals("JRE21")&&!name.equals("JRE25"))return false;
        if(!new File(javaRoot.getCanonicalFile(),name).equals(home.getCanonicalFile())
                ||Files.isSymbolicLink(home.toPath())||!RuntimeProbe.javaReady(home,eight,arch))return false;
        String path="lib/server/libjvm.so";
        if(eight){
            switch(arch){
                case "arm64":path="lib/aarch64/server/libjvm.so";break;
                case "arm":path="lib/aarch32/client/libjvm.so";break;
                case "x86_64":path="lib/amd64/server/libjvm.so";break;
                case "x86":path="lib/i386/client/libjvm.so";break;
                default:return false;
            }
        }
        return machine(new File(home,path)).equals(arch);
    }
    static File child(File base,String name)throws IOException{
        if(!name.matches("[a-zA-Z0-9_-]{1,80}"))throw new IOException("Invalid component");
        File f=new File(base.getCanonicalFile(),name);
        if(Files.isSymbolicLink(f.toPath())||!f.getCanonicalFile().equals(f)||(!f.isDirectory()&&!f.mkdir()&&!f.isDirectory()))
            throw new IOException("Invalid private directory");
        return f;
    }
    private static File install(File root,Assets assets,String key)throws IOException{
        String expected=Payload.sha(key);
        File dir=child(root,expected), out=new File(dir,new File(key).getName());
        if(Files.isSymbolicLink(out.toPath()))throw new IOException("Unexpected link");
        if(out.isFile()&&out.length()>0&&out.length()<=LIMIT&&LegacyFont.hash(out,LIMIT).equals(expected)){
            if(out.canWrite()&&!out.setReadOnly())throw new IOException("Read only");
            return out;
        }
        File temp=File.createTempFile("new-",".tmp",dir);
        try{
            try(InputStream in=assets.open("qcl2zh/"+key);FileOutputStream stream=new FileOutputStream(temp)){
                if(!temp.setReadOnly())throw new IOException("Read only");
                byte[] buffer=new byte[32768];int total=0;
                for(int n;(n=in.read(buffer))>0;){
                    if((total+=n)>LIMIT)throw new IOException("Language component too large");
                    stream.write(buffer,0,n);
                }
                stream.getFD().sync();
            }
            if(!LegacyFont.hash(temp,LIMIT).equals(expected))throw new IOException("Language component checksum");
            Files.move(temp.toPath(),out.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            if(!LegacyFont.hash(out,LIMIT).equals(expected))throw new IOException("Language component changed");
            return out;
        }finally{
            if(temp.exists()){temp.setWritable(true,true);temp.delete();}
        }
    }
    private static String argument(File file)throws IOException{
        String value=file.getCanonicalPath();
        if(value.length()>800||!value.matches("[a-zA-Z0-9./_:#!{}\\\\-]+"))
            throw new IOException("Unsafe agent path");
        return value;
    }
    static synchronized String option(File root,Assets assets,String arch,LegacyFont info,int style,File session)throws IOException{
        return option(root,assets,arch,info,style,session,false);
    }
    private static File tryInstall(File root,Assets assets,String key){
        try{return install(root,assets,key);}catch(IOException unavailable){return null;}
    }
    // The lifecycle listener and diagnostics must follow installed slots, not requested toggles.
    static final class Prepared {
        final String option;
        final boolean text,picker,audio;
        private Prepared(String option,boolean text,boolean picker,boolean audio){
            this.option=option;this.text=text;this.picker=picker;this.audio=audio;
        }
    }
    private static final Prepared OFF=new Prepared("",false,false,false);
    static String option(File root,Assets assets,String arch,LegacyFont info,int style,File session,boolean audio)throws IOException{
        return prepare(root,assets,arch,info,style,session,audio).option;
    }
    static synchronized Prepared prepare(File root,Assets assets,String arch,LegacyFont info,int style,File session,boolean audio)throws IOException{
        boolean motion=info==LegacyFont.RD_HUMAN;
        if(style<0||style>2||info==null||(!motion&&info.mode<0)||info.mode>3||
                (session!=null&&!info.worlds())||(motion&&audio))
            throw new IOException("Profile");
        if(audio&&(info.audioPlan<1||info.audioPlan>36))throw new IOException("Audio profile");
        if(!motion&&style==2&&session==null&&!audio)return OFF;
        argument(root);
        File lib=install(root,assets,abi(arch)+"/libqcl2zh.so");
        if(!machine(lib).equals(arch))throw new IOException("Language component ABI");
        int mode=(motion||style==2)?8:info.mode+4*style;
        File text=mode<8?tryInstall(root,assets,"bridge-text.jar"):null;
        File saves=!motion&&session!=null?tryInstall(root,assets,"bridge-saves.jar"):null;
        File voice=!motion&&audio?tryInstall(root,assets,"bridge-audio.jar"):null;
        File mover=motion?tryInstall(root,assets,"bridge-motion.jar"):null;
        // Mode 8 can be just a local picker, with no translation or audio.
        if(text==null&&saves==null&&voice==null&&mover==null)return OFF;
        String opt="-agentpath:"+argument(lib)+"="+mode+","+info.font+","
                +(text==null?"-":argument(text))+","+(saves==null?"-":argument(saves))+","
                +(voice==null?"-":argument(voice))+","+(mover==null?"-":argument(mover));
        if(motion)return new Prepared(opt+",human1",false,false,false);
        if(audio&&voice!=null)opt+=",audio"+info.audioPlan;
        if(session!=null&&saves!=null){
            if(!session.isDirectory()||Files.isSymbolicLink(session.toPath())||
                !session.getCanonicalFile().toPath().startsWith(root.getCanonicalFile().toPath()))throw new IOException("Private session");
            opt+=","+info.load+","+info.save+",";
            // This one client greys out both local actions even in a signed-in single-player world.
            if("c0.24_st_03".equals(info.id))opt+="local24,";
            opt+=argument(session);
        }
        return new Prepared(opt,text!=null,saves!=null,voice!=null);
    }
    private AgentFiles(){}
}
