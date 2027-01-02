package com.qcl.launcher.launcher.starling;


import com.google.gson.*;
import java.net.URL;
import java.io.*;
import java.nio.file.Files;
import java.util.zip.*;
import java.security.cert.Certificate;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import javax.net.ssl.HttpsURLConnection;
import static com.qcl.launcher.launcher.starling.StarlingCatalog.*;

public final class CatalogChecks {
    private static int count;
    private static void check(boolean value) { if (!value) throw new AssertionError(count);count++; }
    interface Attempt {void run()throws Exception;}
    private static void rejects(Attempt tryIt)throws Exception {
        try {tryIt.run();}catch(IOException|RuntimeException refused){count++;return;}
        throw new AssertionError("should reject "+count);
    }
    private static byte[] bytes(String v)throws Exception{return v.getBytes("UTF-8");}
    private static class Connection extends HttpsURLConnection {
        private int code;
        private byte[] bytes;
        String range,location;
        Connection(URL url,int status,byte[] payload){super(url);this.code=status;this.bytes=payload;}
        public int getResponseCode(){return code;}
        public int getContentLength(){return bytes.length;}
        public String getHeaderField(String key){
            if ("Content-Range".equals(key) && "bytes 3-15/16".equals(range)) check("bytes=3-".equals(getRequestProperty("Range")));
            return "Content-Range".equals(key)?range:"Location".equals(key)?location:null;
        }
        public void disconnect(){}
        public InputStream getInputStream(){return new ByteArrayInputStream(bytes);}
        public void connect(){}
        public boolean usingProxy(){return false;}
        public String getCipherSuite(){return "test";}
        public Certificate[] getLocalCertificates(){return null;}
        public Certificate[] getServerCertificates(){return null;}
    }

    private static void zip(File target,String... paths)throws IOException {
        try(ZipOutputStream out=new ZipOutputStream(new FileOutputStream(target))){
            for(String n:paths){
                out.putNextEntry(new ZipEntry(n));
                out.write(new byte[]{123,125});
                out.closeEntry();
            }
        }
    }

    private static void packs(String dir)throws Exception{
        File file=new File(dir,"pack.zip");
        String asset="assets/fixture/lang/en_us.json";
        zip(file,"pack.mcmeta",asset);
        StarlingZip.inspect(file);
        check("雪地.zip".equals(StarlingZip.name("雪地.ZIP")));
        for(String invalid:new String[]{null,"","/sp.zip",".zip","a\\b.zip","..zip","resource.jar","a\u202ezip.zip"})
            check(StarlingZip.name(invalid)==null);
        ByteArrayOutputStream copied=new ByteArrayOutputStream();
        try(InputStream input=new FileInputStream(file)){
            String result=StarlingZip.copy(input,copied);
            check(result.equals(StarlingZip.copy(new ByteArrayInputStream(copied.toByteArray()),null)));
            check(Arrays.equals(copied.toByteArray(),Files.readAllBytes(file.toPath())));
        }
        for(String invalid:new String[]{"../","assets/../x","/assets","a//b","a:b","a\\b","assets/./test"}){
            zip(file,"pack.mcmeta",asset,invalid);
            rejects(()->StarlingZip.inspect(file));
        }
        zip(file,"pack.mcmeta");
        rejects(()->StarlingZip.inspect(file));
        zip(file,"dir/pack.mcmeta",asset);
        rejects(()->StarlingZip.inspect(file));
        rejects(()->StarlingZip.copy(new ByteArrayInputStream(new byte[0]),copied));
        Thread.currentThread().interrupt();
        try{rejects(()->StarlingZip.copy(new ByteArrayInputStream(new byte[]{1}),copied));}
        finally{Thread.interrupted();}
    }
    public static void main(String[] args)throws Exception {
        packs(args[0]);
        File folder=new File(args[0],"cache/packages");
        JsonObject upstream=new JsonObject();
        upstream.addProperty("tag_name",StarlingTrust.bundled(Source.UPSTREAM,"x86").tag);
        upstream.addProperty("draft",false);upstream.addProperty("prerelease",false);
        JsonArray assets=new JsonArray();
        for(String abi:new String[]{ARM64,"armeabi-v7a","x86_64","x86"}){
            Release pin=StarlingTrust.bundled(Source.UPSTREAM,abi);
            String url=pin.full.mirrors.get(0);
            JsonObject asset=new JsonObject();
            asset.addProperty("name",url.substring(url.lastIndexOf('/')+1));
            asset.addProperty("digest","sha256:"+pin.full.sha256);
            asset.addProperty("browser_download_url",url);
            asset.addProperty("size",pin.full.bytes);
            assets.add(asset);
        }
        upstream.add("assets",assets);
        for(Source s:Source.values()){
            if(s==Source.UPSTREAM){
                for(String abi:new String[]{ARM64,"armeabi-v7a","x86_64","x86"}){
                    Release feed=fromGitHub(s,abi,upstream.toString());
                    Release pin=StarlingTrust.bundled(s,abi);
                    check(compare(pin,feed)==0&&pin.full.bytes==feed.full.bytes&&feed.matches(pin.full.sha256));
                }
                continue;
            }
            Release pin=StarlingTrust.bundled(s,ARM64);
            JsonObject fixture=new JsonObject();
            fixture.addProperty("build",pin.build);
            fixture.addProperty("version",pin.version);
            fixture.addProperty("tag",pin.tag);
            String url=pin.full.mirrors.get(0);
            fixture.addProperty("apk_url",url);
            fixture.addProperty("apk_name",url.substring(url.lastIndexOf('/')+1));
            fixture.addProperty("apk_full_sha256",pin.full.sha256);
            fixture.addProperty("size","1 MiB");
            String text=fixture.toString();
            Release release=fromSite(s,text);
            check(release.update==null&&release.files(true).size()==1);
            check(release.matches(pin.full.sha256)&&release.full.mirrors.equals(pin.full.mirrors));
            check(StarlingTrust.acceptable(release,pin));
            check(release.tag.equals(pin.tag)&&release.build==pin.build);
            rejects(()->fromSite(s,text.replace(release.full.sha256,"invalid")));
            rejects(()->fromSite(s,text.replace("https://","http://")));
            rejects(()->fromSite(s,text.replace(release.tag,"v1.0.2/../")));
            rejects(()->fromSite(s,text.replace(release.abi,"other").replace("apk_name","other")));
            rejects(()->StarlingTrust.bundled(s,"x86"));
            check(s.abi(new String[]{"x86_64","x86"})==null);
        }
        StarlingNetwork real=new StarlingNetwork();
        check(Source.UPSTREAM.abi(new String[]{"x86_64",ARM64}).equals("x86_64"));
        check(Source.UPSTREAM.abi(new String[]{"mips"})==null);
        check(Source.CHINESE.abi(new String[]{"x86_64",ARM64}).equals(ARM64));
        check(redirect("https://release-assets.githubusercontent.com/files?id=ok"));
        for(String uri:new String[]{"http://github.com/x","https://github.com.example.org","https://github.com:81/","https://127.0.0.1/","https://github.com#x","https://example.org/"})
            check(!redirect(uri));
        check(!StarlingTrust.accepts(Source.TEST,StarlingTrust.packageName(Source.CHINESE),""));
        check(!StarlingTrust.accepts(Source.CHINESE,StarlingTrust.packageName(Source.CHINESE),""));
        byte[] body=bytes("complete payload");
        String digest=StarlingTrust.hex(StarlingTrust.sha256().digest(body));
        Source channel=Source.UPSTREAM;
        String one="https://github.com/test/one",two="https://github.com/test/two";
        Artifact file=new Artifact(digest,body.length,"",new LinkedHashSet<>(Arrays.asList(one,two)));
        Release mock=new Release(channel,Origin.GITHUB,"v1.1.3","x86",0,"",file,null);
        AtomicInteger hits=new AtomicInteger();
        StarlingNetwork net=new StarlingNetwork(url->{
            hits.incrementAndGet();
            if(url.toString().equals(one)){
                Connection bad=new Connection(url,302,new byte[0]);
                bad.location="https://invalid.example/";
                return bad;
            }
            if(!url.toString().equals(two))throw new AssertionError("untrusted redirect");
            return new Connection(url,200,body);
        });
        AtomicInteger seen=new AtomicInteger();
        StarlingNetwork.Inspector inspector=(f,r)->seen.incrementAndGet();
        File dst=net.download(folder,mock,false,inspector,(n,total)->check(n<=total));
        check(seen.get()==1&&hits.get()>=2);
        check(dst.equals(net.validCache(folder,mock,inspector,false)));
        check(seen.get()==2);
        Files.write(dst.toPath(),bytes("broken"));
        check(net.validCache(folder,mock,inspector,false)==null);
        StarlingNetwork invalid=new StarlingNetwork(url->new Connection(url,200,new byte[body.length]));
        rejects(()->invalid.download(folder,mock,false,inspector,(n,t)->{}));
        check(seen.get()==2);
        StarlingNetwork mismatch=new StarlingNetwork(url->new Connection(url,200,body));
        rejects(()->mismatch.download(folder,mock,false,(f,r)->{throw new IOException("signature");},(n,t)->{}));
        AtomicInteger chunk=new AtomicInteger();
        StarlingNetwork resumable=new StarlingNetwork(url->{
            int offset=chunk.getAndIncrement()==0?0:3;
            int end=offset==0?3:body.length;
            Connection c=new Connection(url,206,Arrays.copyOfRange(body,offset,end));
            c.range="bytes "+offset+"-"+(end-1)+"/"+body.length;
            return c;
        });
        check(dst.equals(resumable.download(folder,mock,false,inspector,(n,t)->{})));
        check(chunk.get()==2&&digest.equals(net.digest(dst)));
        StarlingNetwork badRange=new StarlingNetwork(url->{
            Connection c=new Connection(url,206,body);c.range="bytes 1-17/18";return c;});
        rejects(()->badRange.download(folder,mock,false,inspector,(n,t)->{}));
        net.cancel();
        rejects(()->net.download(folder,mock,true,inspector,(n,t)->{}));
        rejects(()->net.digest(dst));
        check(folder.getParentFile().listFiles(f->f.getName().endsWith(".part.apk")).length==0);
        check(dst.isFile()&&digest.equals(real.digest(dst)));
        StarlingNetwork fakeGit=new StarlingNetwork(url->new Connection(url,200,upstream.toString().getBytes()));
        Release refreshed=fakeGit.refresh(StarlingTrust.bundled(channel,"x86"));
        check(refreshed.origin==Origin.GITHUB);
        check(fakeGit.refresh(mock)==mock);
        System.out.println("Catalog, failover, cancellation, transfer, caching: "+count+" assertions OK");
    }
}
