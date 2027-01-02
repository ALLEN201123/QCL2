package com.qcl.launcher.localization;

import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.util.*;
import java.util.zip.GZIPOutputStream;

/** Disposable, generated level envelopes for every save-enabled profile. No game files needed. */
public final class HistoryTest {
    private static int checks;
    private static void ok(boolean value) {
        if(!value)throw new AssertionError("History check "+checks);
        checks++;
    }
    private interface Task { void run()throws Exception; }
    private static void denied(WorldStore.Problem kind,Task job)throws Exception{
        try{job.run();throw new AssertionError("Should refuse "+kind);}
        catch(WorldStore.Issue ex){ok(ex.why==kind);}
    }
    static byte[] payload(boolean indev,int mark)throws IOException{
        ByteArrayOutputStream sink=new ByteArrayOutputStream();
        try(DataOutputStream out=new DataOutputStream(new GZIPOutputStream(sink))){
            if(indev){
                out.writeByte(10);out.writeUTF("MinecraftLevel");
                out.writeByte(10);out.writeUTF("Map");
                for(String n:new String[]{"Width","Height","Length"}){
                    out.writeByte(2);out.writeUTF(n);out.writeShort(32);
                }
                byte[] b=new byte[32768];b[1089]=(byte)mark;
                for(String n:new String[]{"Blocks","Data"}){
                    out.writeByte(7);out.writeUTF(n);out.writeInt(b.length);out.write(b);
                }
                out.writeShort(0);
            }else{
                out.writeInt(0x271bb788);out.writeByte(1);
                byte[] b=new byte[64];b[18]=(byte)mark;out.write(b);
            }
        }
        return sink.toByteArray();
    }
    static File stage(Path root,byte[] body)throws IOException{
        Path job=Files.createTempDirectory(root,"fixture-");
        Files.write(job.resolve("world"),body);Files.createFile(job.resolve("written"));return job.toFile();
    }
    private static void exercise(Path root,LegacyFont profile,boolean extra)throws Exception{
        Path game=Files.createDirectory(root.resolve("game"));
        WorldStore s=new WorldStore(game.toFile(),root.toFile(),profile);
        byte[] one=payload(s.indev,1),two=payload(s.indev,2);
        ok(s.list(false).isEmpty());
        String name="海边 / 空".replace(" / ","-");
        WorldStore.Plan plan=s.plan(name,null);
        ok(s.publish(plan,stage(root,one))==null);
        WorldStore.Entry initial=s.list(true).get(0);
        WorldStore.Choice stale=s.inspect(initial);
        File archive=s.publish(s.plan(null,initial),stage(root,two));
        ok(archive!=null&&archive.isFile());
        denied(WorldStore.Problem.CHANGED,()->s.remove(stale));
        ok(Arrays.equals(two,Files.readAllBytes(plan.target.toPath())));
        List<WorldStore.Entry> rows=s.list(false);
        ok(rows.size()==2&&rows.get(1).historical&&rows.get(1).title().equals(name));
        WorldStore.Choice history=s.inspect(rows.get(1));
        denied(WorldStore.Problem.EXISTS,()->s.restore(history,name));
        denied(WorldStore.Problem.NAME,()->s.restore(history,"../outside"));
        denied(WorldStore.Problem.NAME,()->s.restore(s.inspect(rows.get(0)),"unused"));
        s.restore(history,"回忆");
        ok(s.list(false).size()==3&&s.list(true).size()==2);
        ok(Arrays.equals(one,Files.readAllBytes(game.resolve("saves/回忆"+s.ext))));
        s.remove(s.inspect(rows.get(0)));
        ok(!plan.target.exists()&&s.list(false).size()==3&&s.list(true).size()==1);
        s.remove(history);
        ok(!archive.exists()&&s.list(false).size()==2&&s.list(true).size()==1);
        denied(WorldStore.Problem.CHANGED,()->s.remove(history));
        WorldStore.Entry remaining=s.list(false).get(1);
        File temp=Files.createTempDirectory(root,"load-").toFile();s.load(remaining,temp);
        ok(Arrays.equals(two,Files.readAllBytes(temp.toPath().resolve("world"))));
        s.restore(s.inspect(remaining),name);
        s.remove(s.inspect(remaining));
        ok(s.list(true).size()==2&&s.list(false).size()==2);
        ok(Arrays.equals(two,Files.readAllBytes(plan.target.toPath())));
        if(!extra)return;
        WorldStore.Entry e=null;
        for(WorldStore.Entry x:s.list(true))if(x.title().equals(name))e=x;
        WorldStore.Choice same=s.inspect(e);
        Path target=plan.target.toPath();
        FileTime time=Files.getLastModifiedTime(target);
        byte[] replaced=two.clone();replaced[replaced.length-2]^=1;
        Files.write(target,replaced);Files.setLastModifiedTime(target,time);
        denied(WorldStore.Problem.CHANGED,()->s.remove(same));
        ok(Arrays.equals(replaced,Files.readAllBytes(target)));
        Files.write(target,two);Files.setLastModifiedTime(target,time);
        WorldStore other=new WorldStore(game.toFile(),root.toFile(),profile);
        denied(WorldStore.Problem.CHANGED,()->other.remove(same));
        Path sentinel=Files.write(game.resolve("saves/keep.txt"),new byte[]{7});
        for(int i=0;i<22;i++){
            s.publish(s.plan("slot"+i,null),stage(root,one));
        }
        List<WorldStore.Entry> live=s.list(true);
        ok(live.size()==24);
        for(WorldStore.Entry item:live)s.remove(s.inspect(item));
        ok(s.list(true).isEmpty()&&s.list(false).size()==24);
        for(WorldStore.Entry item:s.list(false))s.remove(s.inspect(item));
        ok(s.list(false).isEmpty()&&Files.readAllBytes(sentinel)[0]==7);
        StringBuilder astral=new StringBuilder();
        for(int i=0;i<48;i++)astral.appendCodePoint(0x1f30a);
        // Exercise the 48-codepoint limit where the filesystem allows the longest paths.
        if(!File.separator.equals("\\")){
            s.publish(s.plan(astral.toString(),null),stage(root,two));
            s.remove(s.inspect(s.list(true).get(0)));
            ok(s.list(false).get(0).title().contentEquals(astral));
        }
    }
    public static void main(String[] args)throws Exception{
        Path root=Paths.get(args[0]).toRealPath();
        int classic=0,indev=0;
        for(String row:Files.readAllLines(Paths.get(args[1]))){
            String[] cols=row.split("\t",-1);if(cols[0].equals("id"))continue;
            LegacyFont profile=Catalog.lookup(cols[2]);ok(profile!=null);
            if(!profile.worlds())continue;
            boolean old=profile.id.startsWith("c0.");
            exercise(Files.createTempDirectory(root,"w"),profile,profile.id.equals("in-20100223")||(old&&classic==0));
            if(old)classic++;else indev++;
        }
        ok(indev==19&&classic==25);
        System.out.println("History: "+classic+" Classic + "+indev+" Indev; "+checks+" checks OK");
    }
}
