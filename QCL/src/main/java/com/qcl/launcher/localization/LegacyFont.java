package com.qcl.launcher.localization;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.*;
import java.util.Locale;
import java.util.zip.ZipFile;

/** A client is selected by its content, never by substring matching a folder or by a remote class name. */
final class LegacyFont {
    final String id,font,load,save;
    final int mode,proxyPort,audioPlan;
    static final LegacyFont RD_HUMAN = new LegacyFont("pc-161148",-2,
            "com/mojang/minecraft/character/Zombie","","");
    static final LegacyFont PATCHED=new LegacyFont("",-1,"","","");
    LegacyFont(String id,int mode,String font,String load,String save){
        this(id,mode,font,load,save,0,0);
    }
    LegacyFont(String id,int mode,String font,String load,String save,int port,int plan){
        this.id=id;this.mode=mode;this.font=font;this.load=load;this.save=save;
        this.proxyPort=port;this.audioPlan=plan;
    }
    /** Defaults live for this JVM only. Never replace a custom/disabled proxy or an explicit port. */
    String launchDefaults(String current){
        if(proxyPort==0)return current;
        boolean host=false,port=false,sort=false;
        for(String arg:current.trim().split("\\s+")){
            if(arg.startsWith("-Dhttp.proxyHost=")||arg.equals("-Dhttp.proxyHost")){
                if(!arg.equalsIgnoreCase("-Dhttp.proxyHost=betacraft.uk"))return current;
                host=true;
            }
            if(arg.startsWith("-Dhttp.proxyPort=")||arg.equals("-Dhttp.proxyPort"))port=true;
            if(arg.startsWith("-Djava.util.Arrays.useLegacyMergeSort="))sort=true;
            if(arg.startsWith("-DsocksProxyHost=")||arg.equals("-Djava.net.useSystemProxies=true"))return current;
        }
        // A port without a host can be part of a custom proxy selector. Do not pair it with our host.
        if(port&&!host)return current;
        String flags=(host?"":"-Dhttp.proxyHost=betacraft.uk ")+(port?"":"-Dhttp.proxyPort="+proxyPort+" ")+
                (sort?"":"-Djava.util.Arrays.useLegacyMergeSort=true ");
        return flags.isEmpty()?current:(flags+current.trim()).trim();
    }
    boolean audioEnabled(String flags){
        return audioPlan!=0 && !(" "+flags.trim()+" ").contains(" -Dqcl2.legacyAudio=false ");
    }
    boolean worlds(){
        return !load.isEmpty() && !save.isEmpty() && (id.startsWith("c0.") ||
                id.startsWith("in-") && id.length()>=11 && id.substring(3,11).compareTo("20100223")<=0);
    }
    static String hex(byte[] b){
        char[] alpha="0123456789abcdef".toCharArray(), out=new char[b.length*2];
        for(int i=0;i<b.length;i++){
            out[2*i]=alpha[(b[i]>>>4)&15];out[2*i+1]=alpha[b[i]&15];
        }
        return new String(out);
    }
    static MessageDigest digest(){
        try{return MessageDigest.getInstance("SHA-256");}
        catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    static String hash(File file,long limit)throws IOException{
        if(!file.isFile()||Files.isSymbolicLink(file.toPath())||file.length()<1||file.length()>limit)
            throw new IOException("Invalid file");
        try(InputStream in=new FileInputStream(file)){
            MessageDigest md=digest();
            byte[] buffer=new byte[32768];
            long total=0;
            for(int n;(n=in.read(buffer))>0;){
                if((total+=n)>limit)throw new IOException("File limit");
                md.update(buffer,0,n);
            }
            if(total!=file.length())throw new IOException("File changed");
            return hex(md.digest());
        }
    }
    private static String value(JsonObject o,String key){
        JsonElement v=o.get(key);
        if(v==null||v.isJsonNull())return "";
        if(!v.isJsonPrimitive()||!v.getAsJsonPrimitive().isString())throw new IllegalArgumentException(key);
        return v.getAsString().toLowerCase(Locale.ROOT);
    }
    boolean motionEnabled(String flags){
        if(this!=RD_HUMAN)return false;
        for(String arg:flags.trim().split("\\s+")){
            if(arg.equalsIgnoreCase("-Dqcl2.humanMotion=false"))return false;
            // Do not combine the constructor probe with an unknown transformer/debugger.
            if(arg.startsWith("-javaagent:")||arg.startsWith("-agentpath:")||arg.startsWith("-agentlib:"))return false;
        }
        return true;
    }
    private boolean consistent(String name){
        if(this==RD_HUMAN){
            if(name.equals("rd-161348")||name.equals("rd161348")||name.equals("rd-20090515"))return true;
            if(name.matches("rd[0-9].*"))return false;
        }
        if(name.equals(id)||name.isEmpty()||id.equals("1.0")&&name.equals("1.0.0"))return true;
        // Never enable an Indev menu on an Infdev/modern instance, even if the wrong JAR was copied there.
        return !name.matches("(?:pc-|rd-|c0\\.|in-|inf-|a1\\.|b1\\.|[0-9]+\\.[0-9]|[0-9]{2}w[0-9]).*");
    }
    private boolean matches(File json)throws IOException{
        if(!json.isFile()||Files.isSymbolicLink(json.toPath())||json.length()<2||json.length()>1048576)return false;
        try(Reader reader=new InputStreamReader(new FileInputStream(json),StandardCharsets.UTF_8)){
            JsonObject o=JsonParser.parseReader(reader).getAsJsonObject();
            for(String key:new String[]{"id","clientVersion","minecraftVersion","inheritsFrom","jar"})
                if(!consistent(value(o,key)))return false;
            if(o.has("patches")&&!o.get("patches").isJsonNull()){
                for(JsonElement el:o.getAsJsonArray("patches")){
                    if(!el.isJsonObject())return false;
                    JsonObject patch=el.getAsJsonObject();
                    if("game".equals(value(patch,"id"))&&!consistent(value(patch,"version")))return false;
                }
            }
            return true;
        }catch(RuntimeException malformed){return false;}
    }
    static LegacyFont inspect(File version)throws IOException{
        if(version==null||!version.isDirectory()||Files.isSymbolicLink(version.toPath()))return null;
        String name=version.getName();
        File jar=new File(version,name+".jar");
        if(!jar.isFile()||Files.isSymbolicLink(jar.toPath())||jar.length()<32768||jar.length()>4194304)return null;
        LegacyFont found=Catalog.lookup(hash(jar,4194304));
        if(found==null){
            try(ZipFile z=new ZipFile(jar)){
                if(z.getEntry("lang/en_US_orig.lang")!=null || z.getEntry("QclLangScreen.class")!=null ||
                   z.getEntry("font/glyph_sizes.bin")!=null&&z.getEntry("lang/zh_CN.lang")!=null)return PATCHED;
            }catch(java.util.zip.ZipException invalid){return null;}
            return null;
        }
        if(!found.consistent(name.toLowerCase(Locale.ROOT))||!found.matches(new File(version,name+".json")))return null;
        return found;
    }
}
