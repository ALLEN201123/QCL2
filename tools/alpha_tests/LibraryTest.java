package com.qcl.launcher.launcher.q2;

import com.qcl.launcher.launcher.download.game.VersionKind;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import static com.qcl.launcher.launcher.q2.LibraryTransfer.*;

public final class LibraryTest {
    static int checks;
    static void ok(boolean b){if(!b)throw new AssertionError("check "+(checks+1));checks++;}
    interface Action{void run() throws Exception;}
    static void reject(Action a) throws Exception{
        try{a.run();throw new AssertionError("expected rejection");}catch(IOException expected){checks++;}
    }
    static File dir(File p,String n)throws IOException{return Files.createDirectories(p.toPath().resolve(n)).toFile();}
    static File file(File p,String n,String v)throws IOException{
        Path f=p.toPath().resolve(n);Files.createDirectories(f.getParent());
        return Files.write(f,v.getBytes("UTF-8")).toFile();
    }
    static String contents(File root,String name)throws IOException{return new String(Files.readAllBytes(new File(root,name).toPath()),"UTF-8");}
    static Map<String,String> inventory(File root)throws IOException{
        Map<String,String> m=new TreeMap<>();
        try(java.util.stream.Stream<Path> files=Files.walk(root.toPath())){
            for(Path p:(Iterable<Path>)files::iterator)
                if(Files.isRegularFile(p))m.put(root.toPath().relativize(p).toString(),Base64.getEncoder().encodeToString(Files.readAllBytes(p)));
        }return m;
    }
    static class Reporter implements Progress{
        long previous;
        boolean abort;
        public boolean cancelled(){return abort;}
        public void update(long n,long total,int published){ok(n>=previous && n<=total);previous=n;}
    }
    static void version(File source,String name)throws IOException{
        file(source,"versions/"+name+"/"+name+".json","{}");file(source,"versions/"+name+"/"+name+".jar","fixture");
    }
    public static void main(String[] args)throws Exception{
        File sandbox=new File(args[0]);
        File src=dir(sandbox,"QCL/.minecraft"),dst=dir(sandbox,"QCL2/.minecraft");
        version(src,"1.20.1");version(src,"测试版");
        file(src,"versions/1.20.1/saves/home/level.dat","old_world");
        file(src,"versions/1.20.1/saves/home/session.lock","lock");
        file(src,"versions/1.20.1/qcl.cfg","absolute-path");
        file(src,"versions/1.20.1/controls/mouse.json","ce");
        file(src,"versions/1.20.1/renderer.xml","ce");
        file(src,"versions/1.20.1/secondary.jar","ce");
        file(src,"versions/1.20.1/mods/TouchInjector-forge.jar","ce");
        file(src,"versions/1.20.1/mods/qclce-input.jar","ce");
        file(src,"libraries/qclce/bridge/ce.jar","ce");
        file(src,"libraries/org/example/libpojavexec.so","ce");
        file(src,"versions/1.20.1/mods/play.jar","mod");
        file(src,"versions/1.20.1/logs/latest.log","log");
        file(src,"versions/测试版/config/untrusted.json","do not copy");
        file(src,"versions/测试版/token.key","key");
        file(src,"versions/partial/a.json","not a version");
        file(src,"versions/partial/saves/lost/level.dat","rescue");
        file(src,"saves/家/level.dat","world");
        file(src,"saves/家/region/abc","chunks");
        file(src,"saves/Control/level.dat","legitimate");
        file(src,"saves/家/datapacks/test/data/control/functions/test.mcfunction","world namespace");
        file(src,"saves/家/control/mouse.json","ce");
        file(src,"saves/家/CE-input.jar","ce");
        file(src,"saves/Controllers/mouse.json","ce");
        file(src,"versions/1.20.1/saves/home/data/config/example.dat","mod namespace");
        file(src,"versions/1.20.1/saves/home/renderers/mouse.json","ce");
        file(src,"versions/1.20.1/saves/home/unsafe.so","ce");
        file(src,"saves/conflict/level.dat","old");
        file(src,"saves/old.mclevel","single");
        file(src,"assets/indexes/old.json","index");
        file(src,"libraries/example/a.jar","dep");
        file(src,"libraries/existing/b.jar","old-jar");
        file(src,"mods/m.jar","mod");
        file(src,"resourcepacks/winter.zip","pack");
        file(src,"shaderpacks/frost.zip","shader");
        file(src,"options.txt","launch options");
        file(src,"accounts.json","account");
        file(src,"launcher_accounts.json","auth");
        file(src,"public_game_setting.json","private");
        file(src,"screenshots/.hidden","skip");
        file(dst,"saves/conflict/level.dat","new");
        file(dst,"libraries/existing/b.jar","new-jar");
        Map<String,String> before=inventory(src);
        reject(()->scan(src,src,7));reject(()->scan(sandbox,src,1));reject(()->scan(src,new File(src,"saves"),7));
        reject(()->scan(new File(sandbox,"missing"),dst,1));
        Plan p=scan(src,dst,7);ok(p.bytes>0 && p.count()>4 && p.files>8);ok(p.relocated==1);
        ok(p.preview(2).size()==2);
        ok(p.preview(0).isEmpty());
        for(String name:p.preview(40))ok(!new File(name).isAbsolute());
        ok(inventory(dst).size()==2);
        execute(p,new Reporter());ok(p.published==p.count());
        ok(contents(dst,"saves/conflict/level.dat").equals("new"));
        ok(contents(dst,"saves/家/level.dat").equals("world"));
        ok(contents(dst,"saves/old.mclevel").equals("single"));
        ok(contents(dst,"saves/Control/level.dat").equals("legitimate"));
        ok(contents(dst,"saves/家/datapacks/test/data/control/functions/test.mcfunction").equals("world namespace"));
        ok(contents(dst,"versions/1.20.1/saves/home/data/config/example.dat").equals("mod namespace"));
        for(String excluded:new String[]{"saves/家/control","saves/家/CE-input.jar","saves/Controllers",
                "versions/1.20.1/saves/home/renderers","versions/1.20.1/saves/home/unsafe.so"})
            ok(!new File(dst,excluded).exists());
        ok(contents(dst,"versions/1.20.1/saves/home/level.dat").equals("old_world"));
        ok(contents(dst,"saves/lost (partial)/level.dat").equals("rescue"));
        ok(contents(dst,"libraries/example/a.jar").equals("dep"));
        ok(contents(dst,"libraries/existing/b.jar").equals("new-jar"));
        ok(contents(dst,"versions/1.20.1/mods/play.jar").equals("mod"));
        ok(contents(dst,"versions/测试版/测试版.json").equals("{}"));
        for(String excluded:new String[]{"versions/1.20.1/controls","versions/1.20.1/renderer.xml",
                "versions/1.20.1/secondary.jar","versions/1.20.1/mods/TouchInjector-forge.jar",
                "versions/1.20.1/mods/qclce-input.jar","libraries/qclce","libraries/org/example/libpojavexec.so",
                "versions/1.20.1/saves/home/session.lock","versions/1.20.1/qcl.cfg",
            "versions/测试版/token.key","versions/测试版/config","launcher_accounts.json","accounts.json","public_game_setting.json",
            "versions/1.20.1/logs","versions/partial","screenshots/.hidden"})ok(!new File(dst,excluded).exists());
        ok(scan(src,dst,7).count()==0);ok(inventory(src).equals(before));
        try{execute(p,new Reporter());throw new AssertionError();}catch(IllegalStateException expected){checks++;}
        File only=dir(sandbox,"worlds-only");
        Plan saves=scan(src,only,WORLDS);execute(saves,new Reporter());
        ok(contents(only,"saves/home (1.20.1)/level.dat").equals("old_world"));ok(!new File(only,"versions").exists());
        ok(!new File(only,"mods").exists());ok(!new File(only,"assets").exists());
        File games=dir(sandbox,"games-only");
        execute(scan(src,games,GAME),new Reporter());ok(!new File(games,"versions/1.20.1/saves").exists());
        ok(!new File(games,"versions/1.20.1/mods").exists());
        execute(scan(src,games,WORLDS|EXTRAS),new Reporter());
        ok(new File(games,"versions/1.20.1/saves/home/level.dat").isFile());
        ok(new File(games,"versions/1.20.1/mods/play.jar").isFile());
        File snaps=dir(sandbox,"snapshots"),world=new File(src,"saves/家");
        reject(()->snapshot(world,snaps,"../bad"));reject(()->snapshot(world,snaps,"a/b"));
        Plan snap=snapshot(world,snaps,"home");
        execute(snap,new Reporter());ok(snapshot(world,snaps,"home").count()==0);
        Plan restore=snapshot(new File(snaps,"home"),new File(dst,"saves"),"home recovery");
        execute(restore,new Reporter());ok(contents(dst,"saves/home recovery/level.dat").equals("world"));
        ok(contents(dst,"saves/home recovery/datapacks/test/data/control/functions/test.mcfunction").equals("world namespace"));
        ok(!new File(dst,"saves/home recovery/control").exists());
        File tmp=dir(sandbox,"simulate"),target=dir(sandbox,"results");
        file(tmp,"level.dat","one");
        Plan drift=snapshot(tmp,target,"changed");file(tmp,"level.dat","changed payload");
        reject(()->execute(drift,new Reporter()));ok(!new File(target,"changed").exists());
        Files.write(new File(tmp,"big.dat").toPath(),new byte[400000]);
        Plan cancel=snapshot(tmp,target,"cancelled");
        try{execute(cancel,new Reporter(){public void update(long n,long total,int published){abort=true;}});throw new AssertionError();}
        catch(Cancelled expected){ok(expected.published==0);}
        ok(target.list().length==0);
        Plan conflict=snapshot(tmp,target,"race");
        file(target,"race/level.dat","winner");
        execute(conflict,new Reporter());ok(contents(target,"race/level.dat").equals("winner"));ok(conflict.published==0);
        ok(inventory(src).equals(before));
        File regions=dir(tmp,"region");
        File reg=new File(regions,"r.0.0.mca");
        try(RandomAccessFile f=new RandomAccessFile(reg,"rw")){f.setLength(4*4096);f.writeInt((2<<8)|1);f.writeInt((3<<8)|1);}
        file(regions,"r.1.0.mcr","tiny");file(regions,"bad.mca","x");
        StorageLens.Regions map=StorageLens.regions(tmp);
        ok(map.chunks==2 && map.regions==1 && map.unreadable==1);ok(map.grid[112]==2);
        try(RandomAccessFile f=new RandomAccessFile(reg,"rw")){f.writeInt((90000<<8)|1);}
        ok(StorageLens.regions(tmp).unreadable==2);
        StorageLens lens=StorageLens.read(dst);
        ok(Arrays.stream(lens.bytes).sum()==lens.total && lens.skipped==0);
        for(int i=0;i<5;i++)ok(lens.bytes[i]>0);
        ok(VersionKind.classify("1.4.3","snapshot",false).equals("snapshot"));
        ok(VersionKind.classify("1.21.5","",false).equals("release"));
        ok(VersionKind.classify("26.3.1",null,false).equals("release"));
        ok(VersionKind.classify("1.0","archive",false).equals("archive"));
        ok(VersionKind.classify("25w14craftmine","snapshot",true).equals("april"));
        ok(VersionKind.classify("26.1-pre1","snapshot",false).equals("snapshot"));
        ok(!VersionKind.looksLikeRelease("1.21-rc1"));
        System.out.println("PASS library/CE: "+checks+" checks, including progress invariants; source unchanged, collision/cancel/drift isolated");
    }
}
