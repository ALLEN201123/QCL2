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

    // These four pc/rd names identify byte-identical Pre-Classic clients.
    // Other archive "otherName" values can be descriptions or distinct builds.
    private static final String[][] PRE_CLASSIC = {
        {"pc-132011", "rd-132211"},
        {"pc-132128", "rd-132328"},
        {"pc-152252", "rd-160052"},
        {"pc-161148", "rd-161348"},
    };

    /** Merge for display only. The archive itself remains complete for modpacks. */
    public static void addArchive(Map<String,VersionManifest.Version> rows, VersionManifest.Version row) {
        if (row == null || row.id == null || rows.containsKey(row.id)) return;
        for (String[] pair : PRE_CLASSIC) {
            if (row.id.equals(pair[0]) && rows.containsKey(pair[1])) return;
        }
        rows.put(row.id, row);
    }

    public static boolean matchesAlternate(String id, String query) {
        if (id == null || query == null || query.isEmpty()) return false;
        for (String[] pair : PRE_CLASSIC) {
            if (id.equals(pair[0])) return pair[1].contains(query);
            if (id.equals(pair[1])) return pair[0].contains(query);
        }
        return false;
    }

    // A historical .info file can still name an HTTP endpoint. Never retry it
    // in cleartext on a TLS error; stick to the platform HTTPS verifier.
    static String archiveHttps(String address) throws IOException {
        if (address == null) throw new IOException("Missing archive URL");
        try {
            URI uri = URI.create(address);
            if (uri.getHost() != null && uri.getRawUserInfo() == null && uri.getRawFragment() == null) {
                if ("https".equalsIgnoreCase(uri.getScheme())) return address;
                if ("http".equalsIgnoreCase(uri.getScheme())) return "https:" + uri.getRawSchemeSpecificPart();
            }
        } catch (IllegalArgumentException invalid) {
            throw new IOException("Invalid archive URL", invalid);
        }
        throw new IOException("Unsupported archive URL");
    }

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
