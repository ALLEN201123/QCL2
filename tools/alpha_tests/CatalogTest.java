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
        VersionManifest owner=new VersionManifest(null,new VersionManifest.Version[0]);
        for(String[] p:new String[][]{{"pc-132011","rd-132211"},{"pc-132128","rd-132328"},
                {"pc-152252","rd-160052"},{"pc-161148","rd-161348"}}) {
            VersionManifest.Version saved=owner.new Version(p[0],"old_alpha",one+".info",null,null);
            Map<String,VersionManifest.Version> visible=new LinkedHashMap<>();
            VersionCatalog.addArchive(visible,saved);
            ok(visible.size()==1 && visible.get(p[0])==saved);
            ok(VersionCatalog.matchesAlternate(p[0],p[1]));
            visible.clear();
            VersionCatalog.merge(list(entry(p[1],"old_alpha",two)),visible);
            VersionCatalog.addArchive(visible,saved);
            ok(visible.size()==1 && two.equals(visible.get(p[1]).url));
            ok(VersionCatalog.matchesAlternate(p[1],p[0]));
            ok(!VersionCatalog.matchesAlternate(p[1],"pc-123456"));
        }
        for(String k:new String[]{"pc-161149","c0.30-c-1900-renew","in-20100223","b1.7.3"}) {
            VersionManifest.Version saved=owner.new Version(k,"archive",one+".info",null,null);
            VersionCatalog.addArchive(rows,saved);
            VersionCatalog.addArchive(rows,owner.new Version(k,"archive",two,null,null));
            ok(rows.get(k)==saved && !VersionCatalog.matchesAlternate(k,"rd-161348"));
        }
        ok(VersionCatalog.archiveHttps(one).equals(one));
        ok(VersionCatalog.archiveHttps("http://test.invalid/a%20b?c=1").equals("https://test.invalid/a%20b?c=1"));
        for(String invalid:new String[]{null,"","about:blank","file:///tmp","//host/path",
                "https://u@test.invalid/","https://test.invalid/a#b","https://bad path/"}) {
            try{VersionCatalog.archiveHttps(invalid);throw new AssertionError("bad archive URL");}
            catch(IOException expected){ok(true);}
        }
        System.out.println("PASS "+tests+" version catalog checks: Pre-Classic aliases, archive HTTPS, merge precedence, numeric fallback, invalid sources, cache and corruption");
    }
}
