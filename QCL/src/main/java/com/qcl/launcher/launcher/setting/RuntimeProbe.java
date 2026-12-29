package com.qcl.launcher.launcher.setting;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Readiness is based on files for this ABI, never a boolean saved by a previous install. */
public final class RuntimeProbe {
    private RuntimeProbe(){}
    public static boolean needed(String key,String arch){
        return !("java25".equals(key) && "x86".equals(arch));
    }
    public static boolean nonempty(File root,String child){
        File f=new File(root,child);
        return f.isFile() && f.length()>0;
    }
    static String vmLocation(String arch,boolean eight) {
        if(!eight)return "lib/server/libjvm.so";
        switch(arch){
            case "arm64":return "lib/aarch64/server/libjvm.so";
            case "arm":return "lib/aarch32/client/libjvm.so";
            case "x86":return "lib/i386/client/libjvm.so";
            case "x86_64":return "lib/amd64/server/libjvm.so";
            default:throw new IllegalArgumentException("ABI");
        }
    }
    public static boolean javaReady(File home,boolean eight,String arch) {
        if(!nonempty(home,"bin/java") || !nonempty(home,eight?"lib/rt.jar":"lib/modules")
                || !nonempty(home,vmLocation(arch,eight)))return false;
        File marker=new File(home,".qcl2-abi");
        try{
            return marker.length()>0 && marker.length()<=16 &&
                arch.equals(new String(Files.readAllBytes(marker.toPath()),StandardCharsets.UTF_8).trim());
        }catch(IOException error){return false;}
    }
    static Path inside(Path root,String path) throws IOException {
        Path resolved=root.resolve(path).normalize();
        if(!resolved.startsWith(root) || new File(path).isAbsolute())throw new IOException("Outside runtime");
        return resolved;
    }
    static Path relativeLink(Path root,Path file,String target) throws IOException {
        Path rel=new File(target).toPath();
        if(rel.isAbsolute() || file.getParent()==null || !file.getParent().resolve(rel).normalize().startsWith(root))
            throw new IOException("Outside runtime");
        return rel;
    }
}
