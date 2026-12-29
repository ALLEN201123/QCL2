package com.qcl.launcher.utils.io;

import com.qcl.launcher.launcher.list.install.DownloadTaskListBean;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Game files, not launcher updates. Publish only after EOF, length and any Mojang
 * SHA-1 have been checked. A failed or cancelled transfer never replaces a target.
 */
public final class VerifiedDownload {
    private static final Pattern RANGE=Pattern.compile("bytes (\\d+)-(\\d+)/(\\d+)");
    private static final ReentrantLock[] GATES=new ReentrantLock[97];
    static {for(int i=0;i<GATES.length;i++)GATES[i]=new ReentrantLock();}
    private VerifiedDownload(){}

    public interface Monitor {
        void progress(long current,long total);
        void speed(long bytesPerSecond);
    }

    private static boolean known(String hash){return hash!=null && !hash.isEmpty();}
    private static void check(BooleanSupplier stopped) throws InterruptedIOException {
        if(Thread.currentThread().isInterrupted() || stopped.getAsBoolean())throw new InterruptedIOException("Cancelled");
    }
    public static boolean valid(String path,String hash) {
        if(path==null || path.isEmpty())return false;
        try {return valid(new File(path),hash,()->false);}
        catch(IOException | RuntimeException e){return false;}
    }
    static boolean valid(File f,String hash,BooleanSupplier stopped) throws IOException {
        if(!f.isFile() || f.length()==0 || Files.isSymbolicLink(f.toPath()))return false;
        if(!known(hash))return true;
        MessageDigest md;
        try{md=MessageDigest.getInstance("SHA-1");}
        catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
        byte[] buf=new byte[65536];
        try(InputStream in=new FileInputStream(f)) {
            int n;
            while((n=in.read(buf))!=-1){check(stopped);md.update(buf,0,n);}
        }
        byte[] sum=md.digest();
        if(hash.length()!=sum.length*2)return false;
        for(int i=0;i<sum.length;i++) {
            int hi=Character.digit(hash.charAt(i*2),16),lo=Character.digit(hash.charAt(i*2+1),16);
            if(hi<0 || lo<0 || (hi*16+lo)!=(sum[i]&255))return false;
        }
        return true;
    }

    public static boolean fetch(DownloadTaskListBean item,boolean cache,int attempts,
                                BooleanSupplier stopped,Monitor monitor) throws IOException {
        if(item.path==null || item.path.isEmpty() || attempts<1)throw new IOException("Missing download target");
        Path target=new File(item.path).toPath().toAbsolutePath().normalize();
        Path parent=target.getParent();
        if(parent==null)throw new IOException("Invalid file name");
        ReentrantLock gate=GATES[(target.hashCode() & 0x7fffffff)%GATES.length];
        check(stopped);
        try {
            while(!gate.tryLock(150,TimeUnit.MILLISECONDS)) check(stopped);
        } catch(InterruptedException e) {
            Thread.currentThread().interrupt();throw new InterruptedIOException();
        }
        try {
            check(stopped);
            if(Files.isSymbolicLink(target) || Files.isDirectory(target))throw new IOException("Not a regular file");
            if(cache && valid(target.toFile(),item.sha1,stopped))return true;
            Files.createDirectories(parent);
            Path part=Files.createTempFile(parent,".q2-",".part");
            try {
                for(int i=0;i<attempts;i++) {
                    check(stopped);
                    if(i>0)pause(Math.min(1600,200L<<(Math.min(i,4)-1)),stopped);
                    String url=item.urlForAttempt(i);
                    try {
                        receive(url,part,known(item.sha1),stopped,monitor);
                    } catch(IOException e) {
                        check(stopped);
                        if(i+1>=attempts)throw e;
                        continue;
                    }
                    check(stopped);
                    if(!valid(part.toFile(),item.sha1,stopped)) {
                        clear(part);
                        continue;
                    }
                    check(stopped);
                    try {
                        Files.move(part,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
                    } catch(AtomicMoveNotSupportedException unsupported) {
                        Files.move(part,target,StandardCopyOption.REPLACE_EXISTING);
                    }
                    return true;
                }
                return false;
            } finally {Files.deleteIfExists(part);}
        } finally {gate.unlock();}
    }
    private static void pause(long millis,BooleanSupplier stopped)throws InterruptedIOException {
        while(millis>0) {
            check(stopped);
            try {Thread.sleep(Math.min(millis,100));}
            catch(InterruptedException e){Thread.currentThread().interrupt();throw new InterruptedIOException();}
            millis-=100;
        }
        check(stopped);
    }
    private static void clear(Path file)throws IOException {
        try(OutputStream out=Files.newOutputStream(file,StandardOpenOption.TRUNCATE_EXISTING)){}
    }
    static long rate(long bytes,long elapsedNanos) {
        return bytes<=0 || elapsedNanos<=0?0:Math.round(bytes*1_000_000_000.0/elapsedNanos);
    }
    private static void receive(String address,Path part,boolean canResume,BooleanSupplier stopped,Monitor monitor)
            throws IOException {
        if(address==null || address.isEmpty())throw new IOException("Missing file URL");
        URL url=new URL(address);
        if(!"https".equals(url.getProtocol()) && !"http".equals(url.getProtocol()))
            throw new IOException("Unsupported download scheme");
        HttpURLConnection c=(HttpURLConnection)url.openConnection();
        try {
            long offset=canResume?Files.size(part):0;
            c.setConnectTimeout(15000);
            c.setReadTimeout(20000);
            c.setRequestProperty("Accept-Encoding","identity");
            if(offset>0)c.setRequestProperty("Range","bytes="+offset+"-");
            c.setInstanceFollowRedirects(true);
            check(stopped);
            int code=c.getResponseCode();
            long length=c.getContentLengthLong();
            long total=length;
            if(code==206) {
                String range=c.getHeaderField("Content-Range");
                Matcher m=RANGE.matcher(range==null?"":range);
                try {
                    if(!m.matches() || offset<=0 || Long.parseLong(m.group(1))!=offset)
                        throw new NumberFormatException();
                    long end=Long.parseLong(m.group(2));total=Long.parseLong(m.group(3));
                    if(total<=offset || end!=total-1 || (length>=0 && length!=total-offset))
                        throw new NumberFormatException();
                } catch(NumberFormatException invalid) {
                    clear(part);throw new IOException("Inconsistent response range");
                }
            } else if(code==200) {
                offset=0;
            } else {
                if(code==416)clear(part);
                throw new IOException("HTTP "+code);
            }
            check(stopped);
            if(total==0)throw new EOFException("Empty response");
            try(InputStream in=c.getInputStream();
                OutputStream out=Files.newOutputStream(part,StandardOpenOption.WRITE,
                        offset>0?StandardOpenOption.APPEND:StandardOpenOption.TRUNCATE_EXISTING)) {
                byte[] buffer=new byte[65536];
                long done=offset,lastBytes=offset,last=System.nanoTime(),lastProgress=0;
                int count;
                while((count=in.read(buffer))!=-1) {
                    check(stopped);
                    if(total>0 && count>total-done)throw new IOException("Too much data");
                    out.write(buffer,0,count);done+=count;
                    long now=System.nanoTime();
                    if(monitor!=null) {
                        if(now-last>=1_000_000_000L) {
                            monitor.speed(rate(done-lastBytes,now-last));
                            lastBytes=done;last=now;
                        }
                        if(lastProgress==0 || now-lastProgress>=100_000_000L) {
                            // Old loader callbacks assume a positive denominator.
                            monitor.progress(total>0?done:0,total>0?total:1);
                            lastProgress=now;
                        }
                    }
                }
                if(done==0 || (total>0 && done!=total))throw new EOFException("Incomplete response");
                if(monitor!=null)monitor.progress(done,done);
                check(stopped);
            }
        } finally {c.disconnect();}
    }
}
