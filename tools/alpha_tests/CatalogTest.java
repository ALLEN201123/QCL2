package com.qcl.launcher.launcher.download.game;

import java.io.*;
import java.nio.file.*;
import java.util.*;

public class CatalogTest {
    static int tests;
    static void ok(boolean b){if(!b)throw new AssertionError("case "+tests);tests++;}
    static String entry(String id,String type,String url){
        return "{\"id\":\""+id+"\",\"url\":\""+url+"\""+(type==null?"":",\"type\":\""+type+"\"")+"}";
    }
    static String list(String... entries){return "{\"versions\":["+String.join(",",entries)+"]}";}
    public static void main(String[] args)throws Exception{
        File tmp=new File(args[0]);
        Map<String,VersionManifest.Version> rows=new LinkedHashMap<>();
        String one="https://test.invalid/a",two="https://test.invalid/b";
        VersionCatalog.merge(list(entry("99.0",null,one),entry("99.1","",one),
                entry("99.2","snapshot",one),entry("99.3","release",one),
                entry("99.4-rc1",null,one),entry("25w06a","snapshot",one),
                entry("bad1","release","http://test.invalid/a"),entry("bad2","release","file:///sample"),
                entry("bad3","release","https://person@test.invalid/a"),
                entry("bad4","release","https:///"),"null"),rows);
        ok(rows.size()==5);
        VersionCatalog.merge(list(entry("99.0","snapshot",two),entry("99.1",null,two),
                entry("99.2","release",two),entry("99.3",null,two)),rows);
        ok(rows.size()==5);
        ok(rows.get("99.0").url.equals(two));
        ok(rows.get("99.2").url.equals(one));
        for(String id:new String[]{"99.0","99.2","25w06a"})
            ok(VersionKind.classify(id,rows.get(id).type,false).equals("snapshot"));
        ok(VersionKind.classify("99.1",rows.get("99.1").type,false).equals("release"));
        ok(VersionKind.classify("2.0","release",true).equals("april"));
        for(String broken:new String[]{null,"","{","{}","{\"versions\":null}"}) {
            try{VersionCatalog.merge(broken,rows);throw new AssertionError("invalid manifest");}
            catch(IOException expected){ok(true);}
        }
        VersionCatalog.remember(tmp,rows);
        Map<String,VersionManifest.Version> clone=new HashMap<>();
        ok(VersionCatalog.restore(tmp,clone));ok(rows.keySet().equals(clone.keySet()));
        VersionCatalog.remember(tmp,new HashMap<>());
        clone.clear();ok(VersionCatalog.restore(tmp,clone));ok(clone.size()==5);
        Path cache=tmp.toPath().resolve("qcl2-minecraft-list.json");
        Files.write(cache,new byte[]{0},StandardOpenOption.TRUNCATE_EXISTING);
        clone.clear();ok(!VersionCatalog.restore(tmp,clone));ok(clone.isEmpty());
        try(RandomAccessFile oversized=new RandomAccessFile(cache.toFile(),"rw")){oversized.setLength(5L<<20);}
        ok(!VersionCatalog.restore(tmp,clone));ok(clone.isEmpty());
        System.out.println("PASS "+tests+" version catalog checks: merge precedence, numeric fallback, invalid sources, cache and corruption");
    }
}
