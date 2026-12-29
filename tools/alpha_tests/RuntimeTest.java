package com.qcl.launcher.launcher.setting;

import java.io.*;
import java.nio.file.*;

public class RuntimeTest {
    static int tests;
    static void ok(boolean test){if(!test)throw new AssertionError(tests+1);tests++;}
    static void marker(Path root,String child,String value)throws IOException{
        Path target=root.resolve(child);Files.createDirectories(target.getParent());
        Files.write(target,value.getBytes("UTF-8"),StandardOpenOption.CREATE_NEW);
    }
    public static void main(String[] args)throws Exception{
        Path temp=Paths.get(args[0]).toRealPath().resolve("mock_android");
        for(String arch:new String[]{"arm","arm64","x86","x86_64"}){
            for(String key:new String[]{"java8","java17","java21","java25"}){
                ok(RuntimeProbe.needed(key,arch)==!(arch.equals("x86") && key.equals("java25")));
                if(!RuntimeProbe.needed(key,arch))continue;
                boolean eight=key.equals("java8");
                Path home=temp.resolve(key+"-"+arch);
                ok(!RuntimeProbe.javaReady(home.toFile(),eight,arch));
                marker(home,"bin/java","binary");
                marker(home,eight?"lib/rt.jar":"lib/modules","lib");
                marker(home,".qcl2-abi",arch);
                ok(!RuntimeProbe.javaReady(home.toFile(),eight,arch));
                marker(home,RuntimeProbe.vmLocation(arch,eight),"jvm");
                ok(RuntimeProbe.javaReady(home.toFile(),eight,arch));
                ok(!RuntimeProbe.javaReady(home.toFile(),eight,arch.equals("arm64")?"arm":"arm64"));
                ok(!RuntimeProbe.javaReady(home.toFile(),!eight,arch));
                Files.write(home.resolve("bin/java"),new byte[0],StandardOpenOption.TRUNCATE_EXISTING);
                ok(!RuntimeProbe.javaReady(home.toFile(),eight,arch));
            }
        }
        ok(RuntimeProbe.inside(temp,"./lib/x").equals(temp.resolve("lib/x")));
        ok(RuntimeProbe.relativeLink(temp,temp.resolve("lib/server/libjsig.so"),"../libjsig.so")
                .equals(Paths.get("../libjsig.so")));
        for(String bad:new String[]{"../outside","lib/../../outside",temp.resolve("abs").toString()}) {
            try{RuntimeProbe.inside(temp,bad);throw new AssertionError();}catch(IOException e){ok(true);}
        }
        for(String bad:new String[]{"../../../outside",temp.resolve("abs").toString()}){
            try{RuntimeProbe.relativeLink(temp,temp.resolve("lib/server/foo"),bad);throw new AssertionError();}catch(IOException e){ok(true);}
        }
        System.out.println("PASS "+tests+" runtime checks: all 15 JRE/ABI pairs, partial and stale installs, contained links");
    }
}
