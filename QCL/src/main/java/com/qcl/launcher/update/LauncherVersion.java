package com.qcl.launcher.update;

import java.io.*;
import java.net.URI;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

/** A selected, exact APK. Neither the file name nor the download host comes from a URL in the feed. */
public final class LauncherVersion {
    static final long MAX_BYTES = 768L * 1024 * 1024;
    private static final String RELEASES =
        "https://github.com/ALLEN201123/QCL2/releases/download/";
    public final String versionName, notes, abi, sha256;
    public final int versionCode;
    public final long bytes;

    LauncherVersion(String name, int code, String notes, String abi, String sha, long size) {
        this.versionName=name; this.versionCode=code; this.notes=notes;
        this.abi=abi; this.sha256=sha; this.bytes=size;
    }

    public String url() {
        String title=versionName.replace(' ','-');
        return RELEASES + "qcl2-" + title.toLowerCase(Locale.ROOT)
            + "/QCL2-" + title + "-" + abi + ".apk";
    }

    static boolean allowed(URI uri) {
        if (uri==null || !"https".equalsIgnoreCase(uri.getScheme()) || uri.getUserInfo()!=null
                || uri.getPort()!=-1 || uri.getFragment()!=null || uri.getHost()==null) return false;
        switch (uri.getHost().toLowerCase(Locale.ROOT)) {
            case "github.com": return uri.toString().startsWith(RELEASES);
            case "release-assets.githubusercontent.com":
            case "objects.githubusercontent.com":
            case "github-releases.githubusercontent.com": return true;
            default: return false;
        }
    }

    public static String hex(byte[] digest) {
        StringBuilder out=new StringBuilder(digest.length*2);
        for (byte b:digest) out.append(String.format(Locale.ROOT,"%02x",b & 255));
        return out.toString();
    }

    /** Fail closed on cancellation, short/overlong responses or a digest mismatch. */
    void copy(InputStream in, OutputStream out, BooleanSupplier canceled, IntConsumer progress)
            throws IOException {
        MessageDigest sha;
        try { sha=MessageDigest.getInstance("SHA-256"); }
        catch(NoSuchAlgorithmException impossible) { throw new IOException(impossible); }
        byte[] buffer=new byte[64*1024];
        long done=0;
        int last=-1;
        while(true) {
            if(canceled.getAsBoolean()) throw new InterruptedIOException();
            int n=in.read(buffer);
            if(n<0) break;
            if(n==0 || done+n>bytes) throw new IOException("Invalid length");
            out.write(buffer,0,n);
            sha.update(buffer,0,n);
            done+=n;
            int percent=(int)(done*100/bytes);
            if (percent!=last) { progress.accept(percent); last=percent; }
        }
        if (done!=bytes || !hex(sha.digest()).equals(sha256)) throw new IOException("Invalid download");
        if(canceled.getAsBoolean()) throw new InterruptedIOException();
    }
}
