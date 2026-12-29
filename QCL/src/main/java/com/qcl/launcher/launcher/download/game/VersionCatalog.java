package com.qcl.launcher.launcher.download.game;

import com.google.gson.Gson;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Map;

/** A cached list is for discovery only. Never bundle tokens, download state or game data. */
public final class VersionCatalog {
    private static final String FILE="qcl2-minecraft-list.json";
    private static final int LIMIT=4*1024*1024;
    private VersionCatalog(){}

    private static boolean typed(VersionManifest.Version v) {
        return v.type!=null && !v.type.trim().isEmpty();
    }
    public static void merge(String text,Map<String,VersionManifest.Version> map)throws IOException {
        if(text==null || text.isEmpty() || text.length()>LIMIT)throw new IOException("Invalid list length");
        VersionManifest data;
        try {data=new Gson().fromJson(text,VersionManifest.class);}
        catch(RuntimeException e){throw new IOException("Invalid version list",e);}
        if(data==null || data.versions==null || data.versions.length>20000)throw new IOException("Invalid list");
        for(VersionManifest.Version v:data.versions) {
            if(v==null || v.id==null || v.id.trim().isEmpty() || v.url==null)continue;
            if(!typed(v) && !VersionKind.looksLikeRelease(v.id))continue;
            try {
                URI uri=URI.create(v.url);
                if(!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost()==null || uri.getUserInfo()!=null)continue;
            } catch(IllegalArgumentException invalid){continue;}
            VersionManifest.Version prior=map.get(v.id);
            // Preserve source priority except when the other catalog can supply an explicit type.
            if(prior==null || (!typed(prior) && typed(v)))map.put(v.id,v);
        }
    }

    public static boolean restore(File cache,Map<String,VersionManifest.Version> rows) {
        File path=new File(cache,FILE);
        if(!path.isFile() || path.length()>LIMIT)return false;
        try {
            merge(new String(Files.readAllBytes(path.toPath()),StandardCharsets.UTF_8),rows);
            return !rows.isEmpty();
        } catch(IOException | RuntimeException invalid){return false;}
    }

    public static void remember(File cache,Map<String,VersionManifest.Version> rows) {
        if(rows.isEmpty() || !cache.isDirectory())return;
        try {
            VersionManifest data=new VersionManifest(null,rows.values().toArray(new VersionManifest.Version[0]));
            byte[] bytes=new Gson().toJson(data).getBytes(StandardCharsets.UTF_8);
            if(bytes.length>LIMIT)return;
            Path dest=new File(cache,FILE).toPath();
            Path part=Files.createTempFile(cache.toPath(),"q2-catalog-",".part");
            try {
                Files.write(part,bytes);
                Files.move(part,dest,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
            } finally {Files.deleteIfExists(part);}
        } catch(IOException | RuntimeException ignored) {
            // Cache failure must not prevent browsing the live list.
        }
    }
}
