package com.qcl.launcher.localization;

import dev.qcl2.zh.TextBridge;
import org.lwjgl.opengl.GL11;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPOutputStream;

/** Offline regression checks using only synthetic game data. No native library or game client needed. */
public final class ClassicSmoke {
    private static int count;
    private static void check(boolean pass){
        if(!pass)throw new AssertionError("check "+count);
        count++;
    }
    interface Operation{void run()throws Exception;}
    private static void denied(WorldStore.Problem reason,Operation e)throws Exception{
        try{e.run();throw new AssertionError("unexpected success: "+reason);}
        catch(WorldStore.Issue bad){check(bad.why==reason);}
    }
    private static byte[] map(int mark)throws Exception{
        ByteArrayOutputStream buffer=new ByteArrayOutputStream();
        try(DataOutputStream data=new DataOutputStream(new GZIPOutputStream(buffer))){
            data.writeByte(10);data.writeUTF("MinecraftLevel");
            data.writeByte(10);data.writeUTF("Map");
            for(String n:new String[]{"Width","Height","Length"}){
                data.writeByte(2);data.writeUTF(n);data.writeShort(32);
            }
            byte[] blocks=new byte[32*32*32];
            for(String name:new String[]{"Blocks","Data"}){
                data.writeByte(7);data.writeUTF(name);data.writeInt(blocks.length);
                blocks[8456]=(byte)mark;data.write(blocks);
            }
            data.writeShort(0);
        }
        return buffer.toByteArray();
    }
    private static File stage(Path work,byte[] bytes)throws Exception{
        Path d=Files.createTempDirectory(work,"pick-");
        Files.write(d.resolve("world"),bytes);Files.createFile(d.resolve("written"));return d.toFile();
    }
    private static void library(Path work,LegacyFont version)throws Exception{
        WorldStore w=new WorldStore(Files.createDirectory(work.resolve("game")).toFile(),work.toFile(),version);
        check(w.list(false).isEmpty());
        for(String bad:new String[]{"","../filename","CON","a:b","a.b.","\u202ebad","/home","..."})
            denied(WorldStore.Problem.NAME,()->w.plan(bad,null));
        WorldStore.Plan first=w.plan("松林湖畔",null);
        byte[] one=map(1),two=map(2),three=map(3);
        check(w.publish(first,stage(work,one))==null);
        denied(WorldStore.Problem.EXISTS,()->w.plan("松林湖畔.mclevel",null));
        WorldStore.Entry entry=w.list(false).get(0);
        w.publish(w.plan("雪线以北",null),stage(work,two));
        WorldStore.Plan overwrite=w.plan(null,entry);
        denied(WorldStore.Problem.INVALID,()->w.publish(overwrite,stage(work,Arrays.copyOf(one,one.length-9))));
        check(Arrays.equals(one,Files.readAllBytes(first.target.toPath())));
        File copy=w.publish(overwrite,stage(work,three));
        check(copy.isFile()&&Arrays.equals(one,Files.readAllBytes(copy.toPath())));
        check(w.list(true).size()==2&&w.list(false).size()==3);
        for(WorldStore.Entry pick:w.list(false)){
            Path temp=Files.createTempDirectory(work,"read-");
            w.load(pick,temp.toFile());
            byte[] expect=pick.historical?one:pick.title().equals("雪线以北")?two:three;
            check(Arrays.equals(expect,Files.readAllBytes(temp.resolve("world"))));
            if(pick.historical){
                check(pick.title().equals("松林湖畔"));
                denied(WorldStore.Problem.NAME,()->w.plan(null,pick));
            }else if(pick.name.equals("松林湖畔")){
                WorldStore.Plan conflict=w.plan(null,pick);
                Files.write(first.target.toPath(),two);
                denied(WorldStore.Problem.CHANGED,()->w.publish(conflict,stage(work,three)));
                check(Arrays.equals(two,Files.readAllBytes(first.target.toPath())));
            }
        }
    }
    public static void main(String[] args)throws Exception{
        Path root=Paths.get(args[0]).toRealPath();
        int fonts=0,classic=0,indev=0;
        Set<String> seen=new HashSet<>();
        LegacyFont last=null;
        for(String row:Files.readAllLines(Paths.get(args[1]))){
            String[] f=row.split("\t",-1);if(f[0].equals("id"))continue;
            LegacyFont p=Catalog.lookup(f[2]);
            check(f.length==7&&seen.add(f[2])&&p!=null&&p.id.equals(f[0])&&p.mode==Integer.parseInt(f[3]));
            check(p.font.equals(f[4])&&p.load.equals(f[5])&&p.save.equals(f[6]));
            check(p.worlds()==!p.load.isEmpty());
            check(p.audioPlan>=0 && p.audioPlan<=36);
            if(p.id.equals("in-20100223")){
                String proxy=p.launchDefaults("-Dhttp.proxyHost=betacraft.uk -Djava.util.Arrays.useLegacyMergeSort=true");
                check(proxy.contains("-Dhttp.proxyPort=11702"));
                check(proxy.equals(p.launchDefaults(proxy)));
                check(p.audioEnabled("") && !p.audioEnabled("-Dqcl2.legacyAudio=false"));
                for(String custom:new String[]{"-Dhttp.proxyHost=localhost","-Dhttp.proxyHost=",
                    "-Dhttp.proxyPort=8080","-Djava.net.useSystemProxies=true","-DsocksProxyHost=local"})
                    check(custom.equals(p.launchDefaults(custom)));
            }
            if(p.id.startsWith("b1.") || p.id.equals("1.0"))check(p.audioPlan>20);
            if(p.id.startsWith("inf-"))check(!p.worlds());
            if(p.worlds()){
                if(p.id.startsWith("c0."))classic++;
                else{check(p.id.startsWith("in-")&&p.id.substring(3,11).compareTo("20100223")<=0);indev++;}
            }
            if(p.id.equals("in-20100223"))last=p;
            fonts++;
        }
        check(fonts==174&&classic==25&&indev==19&&last!=null);
        check(Catalog.lookup("unknown")==null);
        check(!new LegacyFont("in-20100227",1,"f","l","s").worlds());
        check(!new LegacyFont("inf-20100227-1433",1,"f","l","s").worlds());
        check(TextBridge.setup(args[2],1));
        check(TextBridge.measure("Save level..")==TextBridge.measure("保存关卡…"));
        check(TextBridge.measure("Load level..")==TextBridge.measure("载入关卡…"));
        check(TextBridge.measure("雪线以北")>0&&TextBridge.measure("Not a menu / 572946")<0);
        check(TextBridge.paint(new ClassicSmoke(),"Load level..",0,1,-1,false));
        GL11.balanced();check(GL11.quads==5);
        library(root,last);
        System.out.println("PASS classic: "+count+" assertions, "+fonts+" text profiles, "+classic+" Classic + "+indev+" Indev; synthetic levels / GL");
    }
}
