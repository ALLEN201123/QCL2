package com.qcl.launcher.launcher.setting;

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
        Files.createSymbolicLink(path,relative);
    }

    static void unpack(File nativeDir,File pack,File output) throws IOException {
        File tool=new File(nativeDir,"libunpack200.so");
        Process p=new ProcessBuilder(tool.getAbsolutePath(),"-r",pack.getAbsolutePath(),output.getAbsolutePath())
                .directory(nativeDir).redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.to(new File("/dev/null"))).start();
        try {
            if(!p.waitFor(120,TimeUnit.SECONDS) || p.exitValue()!=0)
                throw new IOException("Could not unpack "+pack.getName());
        } catch(InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new InterruptedIOException();
        } finally {
            if(p.isAlive())p.destroy();
        }
    }
}
