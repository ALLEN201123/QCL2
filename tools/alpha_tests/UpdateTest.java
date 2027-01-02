package com.qcl.launcher.update;

import java.io.*;
import java.net.URI;
import java.security.MessageDigest;
import java.util.*;
import java.nio.charset.StandardCharsets;

public class UpdateTest {
    static int count;
    static void ok(boolean b){if(!b)throw new AssertionError(count+1);count++;}
    interface Step{void run()throws Exception;}
    static void bad(Step s)throws Exception{try{s.run();}catch(IOException expected){count++;return;}throw new AssertionError("accepted "+(count+1));}
    static LauncherVersion pick(String raw)throws IOException{
        return UpdateJSON.select(raw,UpdateJSON.APPLICATION,"arm64",1,"Alpha 1.0.0");
    }
    private static UpdateJSON.Selection fromReleases(String raw,String arch,int code,String label)
            throws IOException {
        return UpdateJSON.releases(new ByteArrayInputStream(raw.getBytes(StandardCharsets.UTF_8)),
                UpdateJSON.APPLICATION,arch,code,label);
    }
    private static void github(String sha)throws Exception{
        String base="https://github.com/ALLEN201123/QCL2/releases/";
        String tag="qcl2-alpha-1.2.3",file="QCL2-Alpha-1.2.3-arm64.apk";
        String asset="{\"name\":\""+file+"\",\"state\":\"uploaded\",\"size\":4,\"digest\":\"sha256:"+sha+
                "\",\"browser_download_url\":\""+base+"download/"+tag+"/"+file+"\"}";
        String row="{\"draft\":false,\"prerelease\":true,\"tag_name\":\""+tag+"\",\"html_url\":\""+
                base+"tag/"+tag+"\",\"body\":\"# Update\\r\\n**Quanta Craft Launcher 2** · `com.qcl.launcher.v2` · versionCode 12\\r\\nQCL2: Test release\\n\",\"assets\":["+asset+"]}";
        String data="["+row+"]";
        LauncherVersion v=fromReleases(data,"arm64",9,"Alpha 1.0.8").offer;
        ok(v.versionCode==12 && v.url().equals(base+"download/"+tag+"/"+file));
        ok(v.abi.equals("arm64") && v.bytes==4 && v.sha256.equals(sha) && v.notes.equals("Test release"));
        ok(fromReleases(data,"arm64",12,"Alpha 1.2.3").includesInstalled);
        ok(fromReleases(data,"arm64",12,"Alpha 1.2.3").offer==null);
        ok(fromReleases(data,"arm64",13,"Alpha 1.2.4").offer==null);
        ok(fromReleases(data,"arm64",9,"1.0.8").offer==null);
        ok(fromReleases(data,"arm64",9,"Beta 1.0.8").offer==null);
        ok(fromReleases(data.replace("arm64","universal"),"all",9,"Alpha 1.0.8").offer.abi.equals("universal"));
        ok(fromReleases("[null,{},"+row+"]","arm64",1,"Alpha 1.0.0").offer.versionCode==12);
        String newer=row.replace("1.2.3","1.2.4").replace("versionCode 12","versionCode 13");
        ok(fromReleases("["+newer+","+row+"]","arm64",1,"Alpha 1.0.0").offer.versionCode==13);
        ok(fromReleases("["+row+","+newer+"]","arm64",1,"Alpha 1.0.0").offer.versionCode==13);
        String[] invalid={data.replace("false","true"),data.replace("true","false"),data.replace("\"draft\":false","\"draft\":\"false\""),
            data.replace("com.qcl.launcher.v2","com.qcl.launcher"),data.replace("versionCode 12","versionCode 12.3"),
            data.replace("versionCode 12","versionCode 12\\n**Quanta Craft Launcher 2** · `com.qcl.launcher.v2` · versionCode 13"),
            data.replace("versionCode 12","versionCode 2147483648"),data.replace("download/","download/../"),
            data.replace("tag/","tag/bad/"),data.replace("QCL2-Alpha-","QCL-Alpha-"),data.replace("github.com","github.com.example.org"),
            data.replace("uploaded","open"),data.replace("sha256:","sha1:"),data.replace(sha,"BAD"),data.replace("size\":4","size\":0"),
            data.replace("size\":4","size\":900000000"),data.replace(asset,asset+","+asset),data.replace("arm64","x86"),
            data.replace("qcl2-alpha-","qcl2-beta-"),"{}", "[]", "invalid", new String(new char[UpdateJSON.RELEASE_LIMIT+1])};
        for(String value:invalid)bad(()->fromReleases(value,"arm64",2,"Alpha 1.0.0"));
    }
    public static void main(String[] args)throws Exception{
        byte[] bytes="QCL2".getBytes(StandardCharsets.UTF_8);
        String sha=LauncherVersion.hex(MessageDigest.getInstance("SHA-256").digest(bytes));
        String item="{\"versionCode\":2,\"versionName\":\"Alpha 1.0.1\",\"channel\":\"alpha\","
            +"\"notes\":\"preview\",\"artifacts\":{\"arm64\":{\"bytes\":4,\"sha256\":\""+sha+"\"}}}";
        String data="{\"schema\":2,\"packageName\":\"com.qcl.launcher.v2\",\"releases\":["+item+"]}";
        LauncherVersion v=pick(data);
        String app=UpdateJSON.APPLICATION;
        String old="Alpha 1.0.0", now="Alpha 1.0.1";
        UpdateJSON.Selection equal=UpdateJSON.inspect(data,app,"arm64",2,now);
        ok(equal.includesInstalled && equal.offer==null);
        UpdateJSON.Selection stale=UpdateJSON.inspect(data,app,"arm64",7,"Alpha 1.0.6");
        ok(!stale.includesInstalled && stale.offer==null);
        ok(!UpdateJSON.inspect(data,app,"arm64",2,old).includesInstalled);
        ok(!UpdateJSON.inspect(data,app,"x86",2,now).includesInstalled);
        ok(!UpdateJSON.inspect(data,app,"arm64",2,"1.0.1").includesInstalled);
        ok(!UpdateJSON.inspect(data.replace(item,""),app,"arm64",2,now).includesInstalled);
        String first=item.replace("Code\":2","Code\":1").replace(now,old);
        for(String entries:new String[]{item+","+first,first+","+item}) {
            UpdateJSON.Selection mixed=UpdateJSON.inspect(data.replace(item,entries),app,"arm64",1,old);
            ok(mixed.includesInstalled && mixed.offer!=null && mixed.offer.versionCode==2);
        }
        bad(()->UpdateJSON.inspect(data.replace(sha,"corrupt"),app,"arm64",2,now));
        ok(v!=null && v.versionCode==2 && v.sha256.equals(sha) && v.notes.equals("preview"));
        ok(v.url().equals("https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.1/QCL2-Alpha-1.0.1-arm64.apk"));
        ok(LauncherVersion.allowed(URI.create(v.url())));
        for(String invalid:new String[]{v.url().replace("https:","http:"),v.url().replace("github.com/","github.com.example.org/"),
                "https://a@objects.githubusercontent.com/key",v.url().replace("/QCL2/","/Quanta-Craft-Launcher/"),"https://github.com/other/r/download/x",
                "file:///tmp/untrusted","https://objects.githubusercontent.com:4444/file"})
            ok(!LauncherVersion.allowed(URI.create(invalid)));
        ok(LauncherVersion.allowed(URI.create("https://release-assets.githubusercontent.com/a?x=42")));
        bad(()->pick(data.replace("launcher.v2","launcher")));
        bad(()->pick("{\"latestRelease\":{\"versionCode\":378}}"));
        bad(()->pick(data.replace("\"schema\":2","\"schema\":1")));
        bad(()->pick(data.replace(":2,",":2.1,")));
        bad(()->pick(data.replace("Code\":2","Code\":2147483659")));
        bad(()->pick(data.replace(sha,"abcd")));
        bad(()->pick(data.replace(":4,",":900000000,")));
        bad(()->pick(data.replace("Alpha 1.0.1","..%2f1.0.1")));
        bad(()->pick("not a feed"));
        bad(()->pick(new String(new char[65537])));
        bad(()->UpdateJSON.read(new ByteArrayInputStream(new byte[65537])));
        bad(()->UpdateJSON.select(data,"com.qcl.launcher","arm64",1,"Alpha 1.0.0"));
        ok(pick(data.replace("Code\":2","Code\":1"))==null);
        ok(pick(data.replace("arm64","x86"))==null);
        ok(pick(data.replace("alpha","stable"))==null);
        ok(UpdateJSON.select(data,UpdateJSON.APPLICATION,"arm64",1,"1.0.0")==null);
        ok(UpdateJSON.select(data,UpdateJSON.APPLICATION,"arm64",4,"Alpha 1.0.0")==null);
        ok(UpdateJSON.select(data.replace("arm64","universal"),UpdateJSON.APPLICATION,"all",1,"Alpha 1.0.0").abi.equals("universal"));
        String latest=item.replace("Code\":2","Code\":3").replace("Alpha ","").replace("alpha","stable");
        ok(pick(data.replace(item,latest+","+item)).versionCode==3);
        String beta=item.replace("Code\":2","Code\":3").replace("Alpha 1.0.1","Beta 1.1.0").replace("alpha","beta");
        String stable=latest.replace("Code\":3","Code\":4").replace("1.0.1","1.1.0");
        String base="https://github.com/ALLEN201123/QCL2/releases/download/";
        ok(pick(data.replace(item,beta+","+item)).url().equals(base+"qcl2-beta-1.1.0/QCL2-Beta-1.1.0-arm64.apk"));
        ok(pick(data.replace(item,item+","+stable+","+beta)).url().equals(base+"qcl2-1.1.0/QCL2-1.1.0-arm64.apk"));
        ok(UpdateJSON.select(data,UpdateJSON.APPLICATION,"arm64",1,"Beta 1.0.0")==null);
        ok(UpdateJSON.select(data.replace(item,beta),UpdateJSON.APPLICATION,"arm64",1,"1.0.0")==null);
        ok(UpdateJSON.select(data.replace(item,stable),UpdateJSON.APPLICATION,"arm64",3,"Beta 1.1.0").versionCode==4);
        ok(UpdateJSON.select(data.replace(item,stable),UpdateJSON.APPLICATION,"arm64",4,"1.1.0")==null);
        ok(UpdateJSON.select(data.replace(item,stable),UpdateJSON.APPLICATION,"arm64",2,"1.0.1").versionCode==4);
        bad(()->UpdateJSON.select(data,UpdateJSON.APPLICATION,"riscv64",1,"Alpha 1.0.0"));
        ByteArrayOutputStream out=new ByteArrayOutputStream();List<Integer> events=new ArrayList<>();
        v.copy(new ByteArrayInputStream(bytes),out,()->false,events::add);
        ok(Arrays.equals(out.toByteArray(),bytes) && events.get(events.size()-1)==100);
        for(int size:new int[]{2,4,5}) bad(()->v.copy(new ByteArrayInputStream(new byte[size]),out,()->false,i->{}));
        bad(()->v.copy(new ByteArrayInputStream(bytes),out,()->true,i->{}));
        ok(UpdateJSON.read(new ByteArrayInputStream(data.getBytes(StandardCharsets.UTF_8))).equals(data));
        github(sha);
        System.out.println("PASS "+count+" update checks: package, schema, version, channels, arch, redirects, lengths, SHA-256, cancellation");
    }
}
