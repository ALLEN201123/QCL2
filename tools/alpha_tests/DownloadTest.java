package com.qcl.launcher.utils.io;

import com.qcl.launcher.launcher.list.install.DownloadTaskListBean;
import com.qcl.launcher.launcher.download.game.InstallPaths;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** No real network. Script HTTP responses inside this test JVM, including interrupted streams. */
public final class DownloadTest {
    static final AtomicInteger checks=new AtomicInteger();
    static void ok(boolean b){if(!b)throw new AssertionError("check "+checks.get());checks.incrementAndGet();}
    static byte[] bytes(String s)throws Exception{return s.getBytes("UTF-8");}
    static String sha(byte[] data)throws Exception{
        StringBuilder out=new StringBuilder();
        for(byte b:MessageDigest.getInstance("SHA-1").digest(data))out.append(String.format("%02x",b&255));
        return out.toString();
    }
    static final Map<String,Queue<Response>> replies=new ConcurrentHashMap<>();
    static final AtomicInteger requests=new AtomicInteger(),closed=new AtomicInteger();
    static final byte[] DATA=new byte[164500];
    static final String prefix="https://qcl2-test.invalid/";
    static Path root;
    static class Response {
        int code;byte[] data;int length;String header,expected;
        Response(int code,byte[] data,int length,String header,String expected){
            this.code=code;this.data=data;this.length=length;this.header=header;this.expected=expected;
        }
    }
    static void add(String name,int code,byte[] data,int length,String header,String expected) {
        replies.computeIfAbsent(prefix+name,n->new ConcurrentLinkedQueue<>())
            .add(new Response(code,data,length,header,expected));
    }
    static void good(String name){add(name,200,DATA,DATA.length,null,null);}
    static class Wire extends HttpURLConnection {
        final Response r;
        Wire(URL url)throws IOException {
            super(url);
            Queue<Response> q=replies.get(url.toString());
            if(q==null || (r=q.poll())==null)throw new AssertionError("unexpected "+url);
            requests.incrementAndGet();
        }
        @Override public void connect(){}
        @Override public boolean usingProxy(){return false;}
        @Override public void disconnect(){closed.incrementAndGet();}
        @Override public int getResponseCode(){
            ok(getConnectTimeout()>0 && getReadTimeout()>0);
            ok("identity".equals(getRequestProperty("Accept-Encoding")));
            ok(Objects.equals(getRequestProperty("Range"),r.expected));
            return r.code;
        }
        @Override public long getContentLengthLong(){return r.length;}
        @Override public String getHeaderField(String key){return "Content-Range".equals(key)?r.header:null;}
        @Override public InputStream getInputStream(){return new ByteArrayInputStream(r.data);}
    }
    static DownloadTaskListBean item(String name,String hash){
        return new DownloadTaskListBean(name,prefix+name,root.resolve(name+".jar").toString(),hash);
    }
    static void expectFailure(DownloadTaskListBean f,int tries)throws Exception{
        boolean failed;
        try {failed=!VerifiedDownload.fetch(f,false,tries,()->false,null);}
        catch(IOException expected){failed=true;}
        ok(failed);
    }
    static class Events implements DownloadBatch.Events {
        final AtomicInteger starts=new AtomicInteger(),ends=new AtomicInteger();
        final Set<String> done=ConcurrentHashMap.newKeySet();
        public void start(DownloadTaskListBean f){starts.incrementAndGet();}
        public void progress(DownloadTaskListBean f){ok(f.progress>=0 && f.progress<=100);}
        public void speed(long bytes){ok(bytes>0);}
        public void finish(DownloadTaskListBean f){ends.incrementAndGet();done.add(f.path);}
    }
    static void clean()throws Exception{
        try(java.util.stream.Stream<Path> s=Files.walk(root)){
            ok(!s.anyMatch(p->p.toString().endsWith(".part")));
        }
    }
    public static void main(String[] args)throws Exception{
        URL.setURLStreamHandlerFactory(protocol->
            protocol.equals("https") || protocol.equals("http")?new URLStreamHandler(){
                protected URLConnection openConnection(URL u)throws IOException{return new Wire(u);}
            }:null);
        root=Files.createDirectory(Paths.get(args[0]).resolve("library"));
        ok(InstallPaths.validName("1.21.1 自定义版本"));
        for(String bad:new String[]{"", ".", "..", " name ", "a/b","a\\b","a:b","a?","abc."})
            ok(!InstallPaths.validName(bad));
        String game=root.toString();
        for(String relative:new String[]{"../name", "a/../../b","/a","a//b","a\\b","a/b/.."}) {
            try{InstallPaths.file(game,"libraries",relative);throw new AssertionError("invalid path");}
            catch(IOException expected){ok(true);}
        }
        try{InstallPaths.commit(game,"sample","{}");throw new AssertionError("no client");}
        catch(IOException expected){ok(true);}
        Path client=Paths.get(InstallPaths.file(game,"versions","sample/sample.jar"));
        Files.createDirectories(client.getParent());
        Files.write(client,new byte[]{9});
        InstallPaths.commit(game,"sample","{\"id\":\"sample\"}");
        Path meta=client.resolveSibling("sample.json");
        ok(Arrays.equals(bytes("{\"id\":\"sample\"}"),Files.readAllBytes(meta)));
        try{InstallPaths.commit(game,"sample","");throw new AssertionError("empty manifest");}
        catch(IOException expected){ok(true);}
        ok(Arrays.equals(bytes("{\"id\":\"sample\"}"),Files.readAllBytes(meta)));clean();
        new Random(325).nextBytes(DATA);
        String hash=sha(DATA);
        DownloadTaskListBean f=item("one",hash.toUpperCase(Locale.ROOT));
        Path target=Paths.get(f.path);
        Files.write(target,bytes("previous"));
        byte[] old=Files.readAllBytes(target);
        add("one",200,bytes("wrong"),5,null,null);expectFailure(f,1);
        ok(Arrays.equals(old,Files.readAllBytes(target)));
        add("one",200,new byte[0],0,null,null);expectFailure(f,1);
        add("one",404,new byte[0],0,null,null);expectFailure(f,1);
        add("one",200,DATA,300,null,null);expectFailure(f,1);
        ok(Arrays.equals(old,Files.readAllBytes(target)));
        AtomicBoolean stop=new AtomicBoolean();
        good("one");
        try {
            VerifiedDownload.fetch(f,true,1,stop::get,new VerifiedDownload.Monitor(){
                public void progress(long n,long max){ok(n>0 && max==DATA.length);stop.set(true);}
                public void speed(long bytes){}
            });
            throw new AssertionError("cancelled download committed");
        } catch(InterruptedIOException expected){ok(true);}
        ok(Arrays.equals(old,Files.readAllBytes(target)));clean();
        byte[] a=Arrays.copyOfRange(DATA,0,30000),b=Arrays.copyOfRange(DATA,30000,DATA.length);
        add("one",200,a,DATA.length,null,null);
        add("one",206,b,b.length,"bytes 30000-164499/164500","bytes=30000-");
        ok(VerifiedDownload.fetch(f,true,2,()->false,null));
        ok(Arrays.equals(DATA,Files.readAllBytes(target)));
        ok(VerifiedDownload.valid(f.path,hash));
        int count=requests.get();
        ok(VerifiedDownload.fetch(f,true,1,()->false,null));ok(count==requests.get());
        add("one",200,a,DATA.length,null,null);
        add("one",206,b,b.length,"bytes 20000-164499/164500","bytes=30000-");
        expectFailure(f,2);ok(Arrays.equals(DATA,Files.readAllBytes(target)));
        add("one",200,a,DATA.length,null,null);
        add("one",416,new byte[0],0,null,"bytes=30000-");
        good("one");
        ok(VerifiedDownload.fetch(f,false,3,()->false,null));
        add("one",200,a,DATA.length,null,null);
        add("one",200,DATA,DATA.length,null,"bytes=30000-");
        ok(VerifiedDownload.fetch(f,false,2,()->false,null));
        DownloadTaskListBean unverified=item("one",null);
        add("one",200,a,DATA.length,null,null);expectFailure(unverified,1);
        ok(Arrays.equals(DATA,Files.readAllBytes(target)));
        add("one",200,bytes("chunked"),-1,null,null);
        AtomicLong finalLength=new AtomicLong();
        ok(VerifiedDownload.fetch(unverified,false,1,()->false,new VerifiedDownload.Monitor(){
            public void progress(long n,long max){ok(max>0 && n>=0 && n<=max);finalLength.set(n);}
            public void speed(long bytes){}
        }));
        ok(finalLength.get()==7 && Files.size(target)==7);
        ok(!VerifiedDownload.valid(root.toString(),null));
        ok(!VerifiedDownload.valid(Files.createFile(root.resolve("empty")).toString(),null));
        ok(VerifiedDownload.rate(2048,2_000_000_000L)==1024);
        ok(VerifiedDownload.rate(1000,0)==0);
        ok(DownloadBatch.percent(5,-1)==0 && DownloadBatch.percent(10,0)==0);
        ok(DownloadBatch.percent(1,5)==20 && DownloadBatch.percent(Long.MAX_VALUE,11)==100);
        ArrayList<DownloadTaskListBean> all=new ArrayList<>();
        for(int i=0;i<80;i++){String name="lib"+i;good(name);all.add(item(name,hash));}
        add("missing",503,new byte[0],0,null,null);add("missing",404,new byte[0],0,null,null);good("fallback");
        all.add(item("missing",hash).withFallback(prefix+"fallback"));
        all.add(item("lib0",hash));
        Events log=new Events();
        ok(DownloadBatch.run(all,8,()->false,log).isEmpty());
        ok(log.done.size()==81 && log.starts.get()==log.ends.get());
        for(DownloadTaskListBean row:all)ok(VerifiedDownload.valid(row.path,hash));
        count=requests.get();ok(DownloadBatch.run(all,0,()->false,new Events()).isEmpty());ok(count==requests.get());
        try{DownloadBatch.run(all,900,()->true,new Events());throw new AssertionError("cancelled");}
        catch(InterruptedException cancelled){ok(true);}
        DownloadTaskListBean bad=item("bad",null);bad.path=null;
        ok(DownloadBatch.run(Arrays.asList(bad,all.get(0)),2,()->false,new Events()).equals(Collections.singletonList(bad)));
        clean();
        ok(requests.get()==closed.get());
        for(Queue<Response> q:replies.values())ok(q.isEmpty());
        System.out.println("PASS "+checks.get()+" download checks; "+requests.get()+" in-memory responses; concurrency, retries, mirror, range, speed, cancellation, atomicity");
    }
}
