package com.qcl.launcher.utils;

import java.io.File;
import java.util.concurrent.TimeUnit;

/** Ensures the pre-Oreo process helper neither stalls on a full pipe nor ignores cancellation. */
public final class ProcessCompatTest {
    public static void main(String[] args) throws Exception {
        if (args.length == 1 && "--pipe".equals(args[0])) {
            byte[] data = new byte[4096];
            for (int i=0; i<96; ++i) System.out.write(data);
            System.out.flush();
            if (System.in.read()!=42) throw new AssertionError();
            return;
        }
        String exe = File.separatorChar == '\\' ? "java.exe" : "java";
        File jvm = new File(new File(System.getProperty("java.home"), "bin"), exe);
        Process child = new ProcessBuilder(jvm.getPath(), "-Xmx32m", "-XX:+UseSerialGC", "-cp",
                System.getProperty("java.class.path"), ProcessCompatTest.class.getName(), "--pipe")
                .redirectErrorStream(true).start();
        try {
            ProcessCompat.drain(child);
            assert ProcessCompat.alive(child);
            assert !ProcessCompat.waitFor(child, 15, TimeUnit.MILLISECONDS);
            Thread.currentThread().interrupt();
            try {
                ProcessCompat.waitFor(child, 1, TimeUnit.SECONDS);
                throw new AssertionError("interruption lost");
            } catch (InterruptedException expected) { /* the caller decides whether to re-interrupt */ }
            child.getOutputStream().write(42);
            child.getOutputStream().close();
            assert ProcessCompat.waitFor(child, 15, TimeUnit.SECONDS);
            assert child.exitValue()==0 && !ProcessCompat.alive(child);
        } finally {
            if (ProcessCompat.alive(child)) child.destroy();
        }
        System.out.println("PASS process output, timeout, interrupt, exit");
    }
}
