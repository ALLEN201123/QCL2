package com.qcl.launcher.update;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Parse the generated header with the shipping selector; optionally stream the exact signed APK files locally. */
public final class FeedTest {
    public static void main(String[] args)throws Exception{
        String raw;
        try(InputStream in=Files.newInputStream(Paths.get(args[0]))){raw=UpdateJSON.read(in);}
        JsonObject feed=JsonParser.parseString(raw).getAsJsonObject();
        JsonObject item=feed.getAsJsonArray("releases").get(0).getAsJsonObject();
        int code=item.get("versionCode").getAsInt();
        String version=item.get("versionName").getAsString();
        String title=version.replace(' ','-');
        String base="https://github.com/ALLEN201123/QCL2/releases/download/qcl2-"+title.toLowerCase(Locale.ROOT)+"/";
        if(code<1 || code>2100000000)throw new AssertionError("bad code");
        // Only an in-memory test copy advances the code to exercise the upgrade branch.
        item.addProperty("versionCode",code+1);
        Map<String,Path> apks=new HashMap<>();
        for(int i=1;i<args.length;i++){
            Path apk=Paths.get(args[i]);
            apks.put(apk.getFileName().toString(),apk);
        }
        int verified=0;
        for(String key:new String[]{"arm64","arm","x86","x86_64","all"}) {
            if(UpdateJSON.select(raw,UpdateJSON.APPLICATION,key,code,version)!=null)
                throw new AssertionError("would reinstall the same build");
            LauncherVersion v=UpdateJSON.select(feed.toString(),UpdateJSON.APPLICATION,key,code,version);
            String file="QCL2-"+title+"-"+(key.equals("all")?"universal":key)+".apk";
            if(v==null || v.versionCode!=code+1 || !v.url().equals(base+file))throw new AssertionError(key);
            Path p=apks.remove(file);
            if(p==null)continue;
            if(Files.size(p)!=v.bytes)throw new AssertionError("unexpected bytes");
            try(InputStream in=Files.newInputStream(p)) {
                int[] last={-1};
                v.copy(in,new OutputStream(){
                    public void write(int b){}
                    public void write(byte[] b,int off,int len){}
                },()->false,pct->{
                    if(pct<=last[0] || pct>100)throw new AssertionError("progress");
                    last[0]=pct;
                });
                if(last[0]!=100)throw new AssertionError("unfinished");
            }
            System.out.println("VERIFIED "+file+" "+v.bytes+" "+v.sha256);
            verified++;
        }
        if(!apks.isEmpty() || verified!=args.length-1)throw new AssertionError("unknown or duplicate APK");
        System.out.println("PASS: 5 feed selectors, same-code rejection and "+verified+" full offline APK streams");
    }
}
