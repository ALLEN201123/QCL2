package com.qcl.launcher.launcher.download.game;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Arrays;

/** Keep version labels and downloaded artifact names inside the selected game library. */
public final class InstallPaths {
    private InstallPaths() {}
    public static boolean validName(String name) {
        if(name==null || name.isEmpty() || !name.equals(name.trim()) || name.startsWith(".")
                || name.endsWith(".") || name.getBytes(StandardCharsets.UTF_8).length>240)return false;
        for(int i=0;i<name.length();i++) {
            char ch=name.charAt(i);
            if(ch<32 || "\\/:*?\"<>|".indexOf(ch)>=0)return false;
        }
        return true;
    }
    public static String file(String root,String category,String relative) throws IOException {
        if(root==null || root.isEmpty() || relative==null || relative.isEmpty())throw new IOException("Missing path");
        if(!category.equals("versions") && !category.equals("libraries") && !category.equals("assets"))
            throw new IOException("Unknown game folder");
        File base=new File(root).getCanonicalFile();
        File target=new File(base,category);
        for(String name:relative.split("/",-1)) {
            if(!validName(name))throw new IOException("Invalid file name");
            target=new File(target,name);
        }
        if(!target.getCanonicalFile().equals(target))throw new IOException("Unexpected linked directory");
        return target.getAbsolutePath();
    }
    public static void commit(String root,String name,String json) throws IOException {
        if(!validName(name) || json==null || json.trim().isEmpty())throw new IOException("Invalid version");
        Path client=new File(file(root,"versions",name+"/"+name+".jar")).toPath();
        if(!Files.isRegularFile(client) || Files.size(client)==0)throw new IOException("Missing game JAR");
        Path dest=new File(file(root,"versions",name+"/"+name+".json")).toPath();
        Path part=Files.createTempFile(dest.getParent(),".q2-",".part");
        try {
            byte[] data=json.getBytes(StandardCharsets.UTF_8);
            Files.write(part,data);
            if(!Arrays.equals(data,Files.readAllBytes(part)))throw new IOException("Incomplete version JSON");
            try {Files.move(part,dest,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException e){Files.move(part,dest,StandardCopyOption.REPLACE_EXISTING);}
        } finally {Files.deleteIfExists(part);}
    }
}
