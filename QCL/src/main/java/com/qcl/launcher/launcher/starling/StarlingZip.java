package com.qcl.launcher.launcher.starling;


import java.io.*;
import java.security.MessageDigest;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** A bounded, opaque resource-pack copy. No unpacking, loading, or executing archive contents. */
final class StarlingZip {
    private static final long MAX = 512L << 20;
    private static final long TOTAL = 2L << 30;

    static void check() throws InterruptedIOException {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
    }

    static String name(String title) {
        if (title == null || !title.toLowerCase(Locale.ROOT).endsWith(".zip")) return null;
        String stem = title.substring(0, title.length() - 4).trim();
        if (stem.isEmpty() || stem.startsWith(".") || stem.endsWith(".") ||
                stem.length() > 60 || stem.matches("(?s).*[\\\\/:*?\"<>|\\p{Cntrl}\\p{Cf}].*")) return null;
        return stem + ".zip";
    }

    static String copy(InputStream src, OutputStream dst) throws IOException {
        if (src == null) throw new IOException("Read");
        byte[] buf = new byte[65536];
        long size = 0;
        MessageDigest hash = StarlingTrust.sha256();
        for (;;) {
            check();
            int n = src.read(buf);
            if (n == -1) break;
            if (n <= 0 || (size += n) > MAX) throw new IOException("Pack length");
            hash.update(buf, 0, n);
            if (dst != null) dst.write(buf, 0, n);
        }
        if (size == 0) throw new IOException("Empty");
        return StarlingTrust.hex(hash.digest());
    }

    static void inspect(File tmp) throws IOException {
        boolean metadata = false, assets = false;
        Set<String> seen = new HashSet<>();
        long bytes = 0;
        try (ZipFile zip = new ZipFile(tmp)) {
            if (zip.size() > 60000) throw new IOException("Pack entries");
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                check();
                ZipEntry entry = entries.nextElement();
                String path = entry.getName();
                if (path.isEmpty() || path.length() > 1024 || path.startsWith("/") ||
                        path.contains("//") || path.indexOf('\\') >= 0 || path.indexOf(':') >= 0 ||
                        path.indexOf('\0') >= 0 || !seen.add(path) || entry.getSize() < 0 ||
                        entry.getSize() > MAX || (bytes += entry.getSize()) > TOTAL)
                    throw new IOException("Invalid pack entry");
                for (String part : path.split("/"))
                    if (part.equals("..") || part.equals(".")) throw new IOException("Pack path");
                if (entry.isDirectory()) continue;
                if ("pack.mcmeta".equals(path)) metadata = entry.getSize() > 0 && entry.getSize() <= 1048576;
                if (path.startsWith("assets/")) assets = true;
            }
        }
        if (!metadata || !assets) throw new IOException("Expected a root-format resource pack");
    }
    private StarlingZip() {}
}
