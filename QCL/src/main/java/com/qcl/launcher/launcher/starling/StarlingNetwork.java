package com.qcl.launcher.launcher.starling;


import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.net.ssl.HttpsURLConnection;

import static com.qcl.launcher.launcher.starling.StarlingCatalog.*;

/** A single cancellable job. No global hook, account, proxy or certificate overrides. */
final class StarlingNetwork {
    private static final int JSON_LIMIT = 1024 * 1024;
    private static final Pattern RANGE = Pattern.compile("bytes ([0-9]{1,9})-([0-9]{1,9})/([0-9]{1,9})");

    interface Progress { void update(long bytes, long total); }
    interface Inspector { void check(File file, Release release) throws IOException; }
    interface Connector { HttpsURLConnection open(URL url) throws IOException; }

    private final Connector connector;
    private volatile boolean cancelled;
    private volatile HttpsURLConnection current;

    StarlingNetwork() { this(url -> (HttpsURLConnection) url.openConnection()); }
    StarlingNetwork(Connector connector) { this.connector = connector; }

    void cancel() {
        cancelled = true;
        HttpsURLConnection c = current;
        // Android implementations may perform I/O while disconnecting.
        if (c != null) new Thread(c::disconnect, "Starling-cancel").start();
    }

    private void active() throws InterruptedIOException {
        if (cancelled || Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
    }

    private HttpsURLConnection connect(String address, boolean json, long offset) throws IOException {
        for (int hop = 0; hop <= 5; hop++) {
            active();
            HttpsURLConnection c = connector.open(new URL(address));
            current = c;
            boolean keep = false;
            try {
                active();
                c.setInstanceFollowRedirects(false);
                c.setConnectTimeout(json ? 7000 : 15000);
                c.setReadTimeout(json ? 10000 : 35000);
                c.setUseCaches(false);
                c.setRequestProperty("User-Agent", "QuantaCraftLauncher2/Starling-Android");
                c.setRequestProperty("Accept-Encoding", "identity");
                if (json) c.setRequestProperty("Accept", "application/json");
                if (offset > 0) c.setRequestProperty("Range", "bytes=" + offset + "-");
                int status = c.getResponseCode();
                if (status == 200 || (!json && status == 206)) {
                    keep = true;
                    return c;
                }
                if (!json && (status == 301 || status == 302 || status == 303 || status == 307 || status == 308)) {
                    String next = c.getHeaderField("Location");
                    if (next == null) throw new IOException("Location");
                    try {
                        if (!redirect(next)) throw new IOException("Origin");
                    } catch (IllegalArgumentException badUri) {
                        throw new IOException("URL");
                    }
                    address = next;
                } else {
                    throw new IOException("HTTP " + status);
                }
            } finally {
                if (!keep) close(c);
            }
        }
        throw new IOException("Redirect limit");
    }

    private void close(HttpsURLConnection c) {
        current = null;
        c.disconnect();
    }

    private String read(String url) throws IOException {
        HttpsURLConnection c = connect(url, true, 0);
        try (InputStream stream = c.getInputStream()) {
            byte[] buf = new byte[16384];
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            int n;
            while ((n = stream.read(buf)) != -1) {
                active();
                if (n + out.size() > JSON_LIMIT) throw new IOException("JSON length");
                out.write(buf, 0, n);
            }
            return out.toString(StandardCharsets.UTF_8.name());
        } finally {
            close(c);
        }
    }

    Release refresh(Release previous) throws InterruptedIOException {
        Source s = previous.source;
        Release base = StarlingTrust.bundled(s, previous.abi);
        for (String url : new String[]{s.manifest, s.githubApi()}) {
            if (url == null) continue;
            active();
            try {
                String text = read(url);
                Release result = url.equals(s.manifest) ? fromSite(s, text) : fromGitHub(s, previous.abi, text);
                active();
                if (StarlingTrust.acceptable(result, base) && StarlingTrust.acceptable(result, previous))
                    return result;
            } catch (IOException | RuntimeException invalid) {
                // No remote text or signed redirect URL in a crash message or app log.
                active();
            }
        }
        return previous; // callers distinguish a failed refresh by identity
    }

    String digest(File file) throws IOException {
        MessageDigest hash = StarlingTrust.sha256();
        byte[] buffer = new byte[65536];
        long bytes = 0;
        try (FileInputStream in = new FileInputStream(file)) {
            int n;
            while ((n = in.read(buffer)) != -1) {
                active();
                if ((bytes += n) > MAX_BYTES) throw new IOException("APK length");
                hash.update(buffer, 0, n);
            }
        }
        return StarlingTrust.hex(hash.digest());
    }

    static File cached(File dir, Artifact artifact) {
        return new File(dir, artifact.sha256 + ".apk");
    }

    static boolean validSize(long bytes, Artifact file) {
        return bytes > 0 && bytes <= MAX_BYTES && (file.bytes == 0 || file.bytes == bytes);
    }

    File validCache(File dir, Release release, Inspector inspector, boolean canPatch) throws IOException {
        for (Artifact artifact : release.files(canPatch)) {
            File file = cached(dir, artifact);
            if (file.isFile() && validSize(file.length(), artifact) && artifact.sha256.equals(digest(file))) {
                inspector.check(file, release);
                return file;
            }
        }
        return null;
    }

    // The total is learned from the server only when the site has no exact byte count.
    // Accept a resumed transfer only at the exact requested byte. A 200 restarts from zero.
    private void transfer(File part, String url, Artifact file, Progress progress) throws IOException {
        long total = file.bytes;
        int failures = 0;
        byte[] buf = new byte[65536];
        for (int chunk = 0; chunk < 96; chunk++) {
            active();
            long position = part.length();
            HttpsURLConnection c = null;
            try {
                c = connect(url, false, position);
                long declared = c.getContentLength();
                long end;
                if (c.getResponseCode() == 206) {
                    Matcher range = RANGE.matcher(String.valueOf(c.getHeaderField("Content-Range")));
                    if (!range.matches() || Long.parseLong(range.group(1)) != position)
                        throw new IOException("Range");
                    end = Long.parseLong(range.group(2)) + 1;
                    long length = Long.parseLong(range.group(3));
                    if (end <= position || end > length || length > MAX_BYTES || (total > 0 && length != total)
                            || (declared >= 0 && declared != end - position)) throw new IOException("Range length");
                    total = length;
                } else {
                    position = 0;
                    if (declared >= 0 && !validSize(declared, file)) throw new IOException("Content length");
                    if (declared > 0) total = declared;
                    end = total;
                }
                if (total > 0 && part.getParentFile().getUsableSpace() < total - position + 1048576)
                    throw new IOException("Space");
                try (InputStream in = c.getInputStream();
                     FileOutputStream out = new FileOutputStream(part, position > 0)) {
                    progress.update(position, total);
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        active();
                        position += n;
                        if (position > MAX_BYTES || (end > 0 && position > end)) throw new IOException("Length");
                        out.write(buf, 0, n);
                        progress.update(position, total);
                    }
                    if (end > 0 && position != end) throw new IOException("Incomplete");
                    if (total == 0 || position == total) {
                        out.getFD().sync();
                        return;
                    }
                }
            } catch (IOException failure) {
                active();
                if (++failures > 2 || (total != 0 && part.length() >= total)) throw failure;
            } finally {
                if (c != null) close(c);
            }
        }
        throw new IOException("Too many parts");
    }

    File download(File dir, Release release, boolean canPatch, Inspector inspector, Progress progress)
            throws IOException {
        if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) throw new IOException("Cache");
        IOException last = new IOException("Download");
        for (Artifact file : release.files(canPatch)) {
            for (String url : file.mirrors) {
                active();
                File part = File.createTempFile("download-", ".part.apk", dir.getParentFile());
                try {
                    transfer(part, url, file, progress);
                    active();
                    if (!validSize(part.length(), file) || !file.sha256.equals(digest(part)))
                        throw new IOException("SHA-256");
                    inspector.check(part, release);
                    active();
                    File dest = cached(dir, file);
                    // Some filesystems refuse to rename over an existing (e.g. truncated) file.
                    // Never remove the old copy until the replacement has passed every check.
                    if (!part.renameTo(dest)) {
                        if (!dest.isFile() || !dest.getCanonicalFile().equals(dest.getAbsoluteFile()))
                            throw new IOException("Rename");
                        if (validSize(dest.length(), file) && file.sha256.equals(digest(dest))) return dest;
                        active();
                        if (!dest.delete() || !part.renameTo(dest)) throw new IOException("Replace");
                    }
                    return dest;
                } catch (IOException problem) {
                    last = problem;
                    active();
                } finally {
                    if (part.exists() && !part.delete()) part.deleteOnExit();
                }
            }
        }
        throw last;
    }
}
