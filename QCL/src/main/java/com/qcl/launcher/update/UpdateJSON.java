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

    // GitHub's "latest" endpoint omits previews; consume only this project's exact
    // release pages and asset paths. The selected build still passes the schema-2
    // channel policy and the installer verifies its digest, package and signer.
    static final int RELEASE_LIMIT=384*1024;
    private static final String PROJECT="https://github.com/ALLEN201123/QCL2/releases/";
    private static final java.util.regex.Pattern TAG=java.util.regex.Pattern.compile(
            "qcl2-(?:(alpha|beta)-)?([0-9]{1,3}\\.[0-9]{1,3}\\.[0-9]{1,4})");
    private static final java.util.regex.Pattern HEADER=java.util.regex.Pattern.compile(
            "(?m)^\\*\\*Quanta Craft Launcher 2\\*\\* · `com\\.qcl\\.launcher\\.v2` · versionCode ([1-9][0-9]{0,9})(?: · Pre-release)?[ \\t]*$");

    private static boolean flag(JsonObject o,String name) throws IOException {
        JsonElement e=o.get(name);
        if(e==null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isBoolean())
            throw new IOException("Missing "+name);
        return e.getAsBoolean();
    }

    private static JsonObject release(JsonObject row,String abi) throws IOException {
        if(flag(row,"draft"))return null;
        String tag=field(row,"tag_name");
        java.util.regex.Matcher version=TAG.matcher(tag);
        if(!version.matches() || !(PROJECT+"tag/"+tag).equals(field(row,"html_url")))return null;
        String channel=version.group(1);
        if(flag(row,"prerelease")!=(channel!=null))return null;
        String label=(channel==null?"":"alpha".equals(channel)?"Alpha ":"Beta ")+version.group(2);
        String body=field(row,"body");
        java.util.regex.Matcher header=HEADER.matcher(body);
        if(!header.find())return null;
        int code=Integer.parseInt(header.group(1));
        if(header.find())return null;
        String expected="QCL2-"+label.replace(' ','-')+"-"+abi+".apk";
        JsonArray assets=row.getAsJsonArray("assets");
        if(assets==null || assets.size()>48)return null;
        JsonObject artifact=null;
        for(JsonElement element:assets){
            JsonObject file=element.getAsJsonObject();
            if(!expected.equals(field(file,"name")))continue;
            if(artifact!=null || !"uploaded".equals(field(file,"state")) ||
                    !(PROJECT+"download/"+tag+"/"+expected).equals(field(file,"browser_download_url")))return null;
            String hash=field(file,"digest");
            int size=number(file,"size");
            if(!hash.matches("sha256:[0-9a-f]{64}") || size>LauncherVersion.MAX_BYTES)return null;
            artifact=new JsonObject();
            artifact.addProperty("bytes",size);
            artifact.addProperty("sha256",hash.substring(7));
        }
        if(artifact==null)return null;
        JsonObject files=new JsonObject();
        files.add(abi,artifact);
        JsonObject item=new JsonObject();
        item.addProperty("versionCode",code);
        item.addProperty("versionName",label);
        item.addProperty("channel",channel==null?"stable":channel);
        item.add("artifacts",files);
        // Plain text only. Never parse release prose for URLs or installation instructions.
        String notes=PROJECT+"tag/"+tag;
        for(String line:body.split("\\r?\\n",128)){
            if(line.startsWith("QCL2: ") && line.length()<=420 && !line.matches(".*[\\p{Cc}\\p{Cf}].*")){
                notes=line.substring(6).trim();break;
            }
        }
        item.addProperty("notes",notes);
        return item;
    }

    static Selection releases(InputStream in,String installed,String arch,int code,String current)
            throws IOException {
        String raw=read(in,RELEASE_LIMIT);
        String abi="all".equals(arch)?"universal":arch;
        try {
            JsonArray rows=JsonParser.parseString(raw).getAsJsonArray();
            if(rows.size()>5)throw new IOException("Too many releases");
            JsonArray list=new JsonArray();
            for(JsonElement row:rows){
                try {
                    JsonObject item=release(row.getAsJsonObject(),abi);
                    if(item!=null)list.add(item);
                } catch(IOException | RuntimeException incomplete){
                    // One incomplete or unrelated release must not hide other valid builds.
                }
            }
            if(list.size()==0)throw new IOException("No applicable GitHub releases");
            JsonObject feed=new JsonObject();
            feed.addProperty("schema",2);
            feed.addProperty("packageName",APPLICATION);
            feed.add("releases",list);
            return inspect(feed.toString(),installed,arch,code,current);
        } catch(RuntimeException bad){throw new IOException("Invalid GitHub releases",bad);}
    }

    static String read(InputStream in) throws IOException {
        return read(in,LIMIT);
    }

    private static String read(InputStream in,int limit) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] b=new byte[4096];
        int n;
        while ((n=in.read(b))!=-1) {
            if(n==0 || n>limit-out.size()) throw new IOException("Oversized feed");
            out.write(b,0,n);
        }
        return new String(out.toByteArray(),StandardCharsets.UTF_8);
    }
}
