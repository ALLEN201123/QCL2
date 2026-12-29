package com.qcl.launcher.launcher.setting;

import android.content.Context;
import java.io.InterruptedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.LinkOption;
import java.util.Arrays;
import android.util.Log;
import com.qcl.launcher.utils.file.FileStringUtils;
import com.qcl.launcher.utils.io.FileUtils;
import com.qcl.launcher.utils.io.IOUtils;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Objects;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream;

/* loaded from: classes2.dex */
public final class RuntimeUtils {
    private static final String TAG = "RuntimeUtils";

    /* loaded from: classes2.dex */
    public interface InstallListener {
        default void onProgress(int i) {
        }

        void onStage(String str);

        void onUpdate(String str);
    }

    private RuntimeUtils() {
    }

    public static boolean isLatest(Context context, String str, String str2) throws IOException {
        File file=new File(str,"version");
        if(!file.isFile() || file.length()==0 || file.length()>128)return false;
        String expected=readAssetText(context,str2+"/version").trim();
        String stored=new String(Files.readAllBytes(file.toPath()),StandardCharsets.UTF_8).trim();
        return !expected.isEmpty() && expected.equals(stored);
    }

    public static void install(Context context, String str, String str2) throws IOException {
        install(context, str, str2, null);
    }

    public static void install(Context context, String str, String str2, InstallListener installListener) throws IOException {
        resetBuiltIn(context,new File(str));
        copyAssets(context, str2, str, installListener);
    }

    private static void resetBuiltIn(Context context, File dir) throws IOException {
        Path base=context.getDir("runtime",0).getCanonicalFile().toPath();
        Path child=dir.getCanonicalFile().toPath();
        if(!child.startsWith(base) || child.equals(base) || Files.isSymbolicLink(dir.toPath()))
            throw new IOException("Not an internal runtime directory");
        if(dir.exists())FileUtils.deleteDirectory(dir);
        if(!dir.mkdirs() && !dir.isDirectory())throw new IOException("Cannot prepare component");
    }

    public static void installJava(Context context,String target,String assets,String arch,
            InstallListener listener) throws IOException {
        String shared=assets+"/universal.tar.xz", binary=assets+"/bin-"+arch+".tar.xz";
        String version=readAssetText(context,assets+"/version").trim();
        if(version.isEmpty())throw new IOException("Missing runtime version");
        File home=new File(target);
        // Check that both packaged halves exist before removing an old built-in runtime.
        try(InputStream a=context.getAssets().open(shared);InputStream b=context.getAssets().open(binary)){
            resetBuiltIn(context,home);
            if(listener!=null)listener.onStage("universal");
            uncompressTarXz(a,home,listener);
            if(listener!=null)listener.onStage("bin");
            uncompressTarXz(b,home,listener);
        }
        if(listener!=null)listener.onStage("patching");
        patchJava(context,target);
        Files.write(new File(home,".qcl2-abi").toPath(),arch.getBytes(StandardCharsets.UTF_8));
        if(!RuntimeProbe.javaReady(home,assets.endsWith("jre8"),arch))
            throw new IOException("Incomplete Java runtime");
        Files.write(new File(home,"version").toPath(),version.getBytes(StandardCharsets.UTF_8));
    }

    public static void uncompressTarXz(InputStream stream,File home,InstallListener listener) throws IOException {
        uncompressTarXz(stream,home,listener,null,0);
    }

    public static void uncompressTarXz(InputStream stream,File home,InstallListener listener,
            int[] count,int total) throws IOException {
        Path root=home.getCanonicalFile().toPath();
        Files.createDirectories(root);
        byte[] buffer=new byte[65536];
        try(TarArchiveInputStream tar=new TarArchiveInputStream(new XZCompressorInputStream(stream))) {
            TarArchiveEntry entry;
            while((entry=tar.getNextTarEntry())!=null) {
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                Path out=RuntimeProbe.inside(root,entry.getName());
                if(out.equals(root) && entry.isDirectory())continue;
                if(out.equals(root) || !out.getParent().toFile().getCanonicalFile().toPath().startsWith(root))
                    throw new IOException("Invalid path");
                if(listener!=null && !entry.isDirectory())listener.onUpdate(entry.getName());
                if(count!=null && listener!=null && total>0)listener.onProgress(Math.min(100,++count[0]*100/total));
                Files.createDirectories(out.getParent());
                if(entry.isSymbolicLink()) {
                    Path relative=RuntimeProbe.relativeLink(root,out,entry.getLinkName());
                    if(!Files.exists(out,LinkOption.NOFOLLOW_LINKS))RuntimePlatform.link(out,relative);
                    continue;
                }
                if(Files.isSymbolicLink(out))throw new IOException("Refusing to replace a link");
                if(entry.isDirectory()){Files.createDirectories(out);continue;}
                if(!entry.isFile() || entry.isLink())throw new IOException("Unsupported runtime entry");
                long size=0;
                try(java.io.OutputStream dst=Files.newOutputStream(out,java.nio.file.StandardOpenOption.CREATE,
                        java.nio.file.StandardOpenOption.TRUNCATE_EXISTING,java.nio.file.StandardOpenOption.WRITE,
                        LinkOption.NOFOLLOW_LINKS)) {
                    int n;
                    while((n=tar.read(buffer))!=-1) {
                        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                        dst.write(buffer,0,n);size+=n;
                    }
                }
                if(size!=entry.getSize())throw new IOException("Incomplete runtime file");
                if((entry.getMode() & 0111)!=0)out.toFile().setExecutable(true,true);
            }
        }
    }

    public static int countTarXzEntries(InputStream inputStream) {
        int i = 0;
        try {
            TarArchiveInputStream tarArchiveInputStream = new TarArchiveInputStream(new XZCompressorInputStream(inputStream));
            while (tarArchiveInputStream.getNextTarEntry() != null) {
                try {
                    i++;
                } finally {
                }
            }
            tarArchiveInputStream.close();
        } catch (Throwable th) {
            Log.w("RuntimeUtils", "countTarXzEntries failed: " + th.getMessage());
        }
        return i;
    }

    public static void patchJava(Context context, String str) throws IOException {
        File file = new File(str);
        if (file.exists()) {
            String str2 = context.getApplicationInfo().nativeLibraryDir;
            unpack200(str2, str);
            String resolveLibFolder = resolveLibFolder(file);
            File file2 = new File(file, resolveLibFolder + "/libfreetype.so.6");
            File file3 = new File(file, resolveLibFolder + "/libfreetype.so");
            if (file2.exists() && (!file3.exists() || file2.length() != file3.length())) {
                file2.renameTo(file3);
            }
            File file4 = new File(file, resolveLibFolder + "/libawt_xawt.so");
            file4.delete();
            FileUtils.copyFile(new File(str2, "libawt_xawt.so"), file4);
            File file5 = new File(str2, "libjsound.so");
            if (file5.exists()) {
                File file6 = new File(file, resolveLibFolder + "/libjsound.so");
                file6.delete();
                FileUtils.copyFile(file5, file6);
            }
        }
    }

    public static void unpack200(String nativeDir,String home) throws IOException {
        Collection<File> packs=org.apache.commons.io.FileUtils.listFiles(new File(home),new String[]{"pack"},true);
        for(File file:packs) {
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            String path=file.getAbsolutePath();
            File output=new File(path.substring(0,path.length()-5));
            RuntimePlatform.unpack(new File(nativeDir),file,output);
            if(!output.isFile() || output.length()==0)
                throw new IOException("Missing unpacked file: "+output.getName());
        }
    }

    // A single marker may precede most of a component. Compare the small loose files
    // to the installed APK to detect interrupted copies and byte corruption.
    static boolean matchesAssets(Context c,File root,String path) throws IOException {
        return matchesAssets(c,root,path,new byte[32768],new byte[32768]);
    }
    private static boolean matchesAssets(Context c,File file,String path,byte[] a,byte[] b) throws IOException {
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
        if(Files.isSymbolicLink(file.toPath()))return false;
        String[] children=c.getAssets().list(path);
        if(children!=null && children.length!=0) {
            if(!file.isDirectory())return false;
            for(String name:children) {
                if(!matchesAssets(c,new File(file,name),path+"/"+name,a,b))return false;
            }
            return true;
        }
        if(!file.isFile())return false;
        try(InputStream expected=c.getAssets().open(path);
                java.io.DataInputStream actual=new java.io.DataInputStream(new FileInputStream(file))) {
            int n;
            while((n=expected.read(a))!=-1) {
                actual.readFully(b,0,n);
                if(!Arrays.equals(a,b))return false;
            }
            return actual.read()==-1;
        }
    }

    private static String resolveLibFolder(File file) {
        String[] strArr = {"lib/aarch64", "lib/aarch32", "lib/amd64", "lib/i386", "lib/arm", "lib"};
        for (int i = 0; i < strArr.length; i++) {
            String str = strArr[i];
            File file2 = new File(file, str);
            if (file2.isDirectory() && new File(file2, "libjava.so").isFile()) {
                return str;
            }
        }
        return "lib";
    }

    /**
     * ★★★ 远古版本音效：确保 JRE 里用的是 APK 的「OpenAL 版」libjsound.so。
     *
     * JRE8 自带的是 ALSA 版 libjsound.so，Android 上没有 ALSA 后端 → 完全没声音
     * （按钮音、挖方块音都没有）。必须用 APK 里带 OpenAL 后端的 libjsound.so 替换（FCL 同款处理）。
     *
     * 关键点：patchJava 只在「安装 JRE」时执行，而升级 APK 时如果 app_runtime/version 没变
     * （本次 1.1.1 仍是 183），JRE 不会重装 → patchJava 不跑 → JRE 里一直是无用的 ALSA 版。
     * 所以这里在每次启动游戏前兜底检查并替换一次。
     */
    public static void ensureJsound(Context context, String javaPath) {
        try {
            File dest = new File(javaPath);
            if (!dest.exists()) {
                return;
            }
            File src = new File(context.getApplicationInfo().nativeLibraryDir, "libjsound.so");
            if (!src.exists()) {
                return;
            }
            String libFolder = resolveLibFolder(dest);
            File dst = new File(dest, libFolder + "/libjsound.so");
            if (dst.exists() && dst.length() == src.length()) {
                return;
            }
            dst.delete();
            FileUtils.copyFile(src, dst);
        } catch (Throwable t) {
            Log.w(TAG, "ensureJsound failed (不影响启动): " + t.getMessage());
        }
    }

    public static void copyAssets(Context context, String str, String str2) throws IOException {
        copyAssets(context, str, str2, null);
    }

    public static void copyAssets(Context context, String str, String str2, InstallListener installListener) throws IOException {
        copyAssetsInternal(context, str, str2, str, installListener);
    }

    private static void copyAssetsInternal(Context context, String str, String str2, String str3, InstallListener installListener) throws IOException {
        String[] list = context.getAssets().list(str);
        if (list != null && list.length > 0) {
            File file = new File(str2);
            if (!file.exists() && !file.mkdirs()) {
                throw new IOException("Cannot create dir: " + str2);
            }
            for (String str4 : list) {
                copyAssetsInternal(context, str + "/" + str4, str2 + File.separator + str4, str3, installListener);
            }
            return;
        }
        if (installListener != null) {
            installListener.onUpdate(str.equals(str3) ? new File(str).getName() : str.substring(str3.length() + 1));
        }
        File parentFile = new File(str2).getParentFile();
        if (parentFile != null && !parentFile.exists() && !parentFile.mkdirs()) {
            throw new IOException("Cannot create dir: " + parentFile);
        }
        try(InputStream open=openAssetCompat(context,str);FileOutputStream out=new FileOutputStream(str2)){
            byte[] buffer=new byte[65536];int n;
            while((n=open.read(buffer))!=-1){
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                out.write(buffer,0,n);
            }
        }
    }

    private static InputStream openAssetCompat(Context context, String path) throws IOException {
        try {
            return context.getAssets().open(path);
        } catch (IOException first) {
            String alt = path.replace("java/jre8", "java/JRE8")
                    .replace("java/jre17", "java/JRE17")
                    .replace("java/jre21", "java/JRE21")
                    .replace("java/jre25", "java/JRE25");
            if (!alt.equals(path)) {
                try {
                    return context.getAssets().open(alt);
                } catch (IOException ignored) {
                }
            }
            throw first;
        }
    }

    public static String readAssetText(Context context, String str) throws IOException {
        InputStream open = openAssetCompat(context, str);
        try {
            String readFullyAsString = IOUtils.readFullyAsString(open);
            if (open != null) {
                open.close();
            }
            return readFullyAsString;
        } catch (Throwable th) {
            if (open != null) {
                try {
                    open.close();
                } catch (Throwable th2) {
                    th.addSuppressed(th2);
                }
            }
            throw th;
        }
    }

    public static String readLocalText(String str) {
        try {
            FileInputStream fileInputStream = new FileInputStream(str);
            try {
                String readFullyAsString = IOUtils.readFullyAsString(fileInputStream);
                fileInputStream.close();
                return readFullyAsString;
            } finally {
            }
        } catch (IOException unused) {
            return null;
        }
    }

    static {
        Objects.requireNonNull(StandardCharsets.UTF_8);
    }
}
