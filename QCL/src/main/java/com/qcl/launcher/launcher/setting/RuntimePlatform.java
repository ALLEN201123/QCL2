package com.qcl.launcher.launcher.setting;

import com.qcl.launcher.utils.ProcessCompat;

import java.io.File;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/** The two operations which depend on the Android kernel and installed ABI. */
final class RuntimePlatform {
    private RuntimePlatform() {}

    static void link(Path path, Path relative) throws IOException {
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            Files.createSymbolicLink(path,relative);
        } else {
            try {
                android.system.Os.symlink(relative.toString(), path.toString());
            } catch (android.system.ErrnoException error) {
                throw new IOException("Cannot create runtime link", error);
            }
        }
    }

    static void unpack(File nativeDir,File pack,File output) throws IOException {
        File tool=new File(nativeDir,"libunpack200.so");
        Process p=new ProcessBuilder(tool.getAbsolutePath(),"-r",pack.getAbsolutePath(),output.getAbsolutePath())
                .directory(nativeDir).redirectErrorStream(true).start();
        try {
            ProcessCompat.drain(p);
            if(!ProcessCompat.waitFor(p,120,TimeUnit.SECONDS) || p.exitValue()!=0)
                throw new IOException("Could not unpack "+pack.getName());
        } catch(InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new InterruptedIOException();
        } finally {
            if(ProcessCompat.alive(p))p.destroy();
        }
    }
}
