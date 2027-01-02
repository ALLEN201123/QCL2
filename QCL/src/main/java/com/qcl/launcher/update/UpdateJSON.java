package com.qcl.launcher.update;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Generation-2 metadata only. Never interpret a 1.x version code as a QCL 2 update. */
public final class UpdateJSON {
    public static final int LIMIT = 65536;
    public static final String APPLICATION = "com.qcl.launcher.v2";
    private UpdateJSON() {}

    private static String field(JsonObject o,String key) throws IOException {
        JsonElement e=o.get(key);
        if (e==null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString())
            throw new IOException("Missing "+key);
        return e.getAsString();
    }

    private static int number(JsonObject o,String key) throws IOException {
        JsonElement e=o.get(key);
        if(e==null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()
                || !e.getAsString().matches("[1-9][0-9]{0,9}")) throw new IOException("Invalid "+key);
        return Integer.parseInt(e.getAsString());
    }

    static LauncherVersion select(String raw,String installed,String arch,int code,String current)
            throws IOException {
        return inspect(raw,installed,arch,code,current).offer;
    }

    /** A readable feed need not include this installed version or this ABI. */
    static final class Selection {
        final LauncherVersion offer;
        final boolean includesInstalled;
        Selection(LauncherVersion offer,boolean includesInstalled) {
            this.offer=offer;
            this.includesInstalled=includesInstalled;
        }
    }

    static Selection inspect(String raw,String installed,String arch,int code,String current)
            throws IOException {
        if(!APPLICATION.equals(installed) || raw==null || raw.length()>LIMIT || code<1 || current==null)
            throw new IOException("Invalid feed");
        String abi="all".equals(arch) ? "universal" : arch;
        if(abi==null || !abi.matches("arm64|arm|x86_64|x86|universal")) throw new IOException("Unknown ABI");
        try {
            JsonObject root=JsonParser.parseString(raw).getAsJsonObject();
            if (number(root,"schema")!=2 || !installed.equals(field(root,"packageName")))
                throw new IOException("Wrong application");
            JsonArray list=root.getAsJsonArray("releases");
            if(list==null || list.size()>32) throw new IOException("Invalid releases");
            boolean alpha=current.startsWith("Alpha ");
            boolean beta=alpha || current.startsWith("Beta ");
            LauncherVersion best=null;
            boolean listed=false;
            for(JsonElement e:list) {
                JsonObject item=e.getAsJsonObject();
                int next=number(item,"versionCode");
                if(next<code || (best!=null && next<=best.versionCode && next!=code)) continue;
                String name=field(item,"versionName");
                String channel=field(item,"channel");
                if(!name.matches("(?:(?:Alpha|Beta) )?[0-9]{1,3}\\.[0-9]{1,3}\\.[0-9]{1,4}"))
                    throw new IOException("Invalid version");
                if(name.startsWith("Alpha ")) {
                    if(!alpha || !"alpha".equals(channel)) continue;
                } else if(name.startsWith("Beta ")) {
                    if(!beta || !"beta".equals(channel)) continue;
                } else if(!"stable".equals(channel)) continue;
                JsonObject artifacts=item.getAsJsonObject("artifacts");
                if(artifacts==null || !artifacts.has(abi)) continue;
                JsonObject asset=artifacts.getAsJsonObject(abi);
                int size=number(asset,"bytes");
                String sha=field(asset,"sha256").toLowerCase(Locale.ROOT);
                String notes=item.has("notes")?field(item,"notes"):"";
                if(size>LauncherVersion.MAX_BYTES || !sha.matches("[0-9a-f]{64}") || notes.length()>2000)
                    throw new IOException("Invalid asset");
                if(next==code) {
                    if(name.equals(current)) listed=true;
                    continue; // Identical codes must never prompt a reinstall.
                }
                best=new LauncherVersion(name,next,notes,abi,sha,size);
            }
            return new Selection(best,listed);
        } catch(RuntimeException invalid) {
            throw new IOException("Invalid feed",invalid);
        }
    }

    static String read(InputStream in) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] b=new byte[4096];
        int n;
        while ((n=in.read(b))!=-1) {
            if(n==0 || n>LIMIT-out.size()) throw new IOException("Oversized feed");
            out.write(b,0,n);
        }
        return new String(out.toByteArray(),StandardCharsets.UTF_8);
    }
}
