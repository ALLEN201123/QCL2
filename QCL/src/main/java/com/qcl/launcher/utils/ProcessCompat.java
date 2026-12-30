package com.qcl.launcher.utils;

import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.TimeUnit;

/** Process.waitFor(timeout), isAlive and Redirect are not present on Android N. */
public final class ProcessCompat {
    private ProcessCompat() {}

    public static boolean alive(Process child) {
        try {
            child.exitValue();
            return false;
        } catch (IllegalThreadStateException running) {
            return true;
        }
    }

    public static boolean waitFor(Process child, long timeout, TimeUnit unit) throws InterruptedException {
        long budget = unit.toNanos(timeout);
        long start = System.nanoTime();
        while (alive(child)) {
            long remaining = budget - (System.nanoTime() - start);
            if (remaining <= 0) return !alive(child);
            TimeUnit.NANOSECONDS.sleep(Math.min(TimeUnit.MILLISECONDS.toNanos(20), remaining));
        }
        return true;
    }

    /** Drain a merged output pipe while waiting, including when a corrupt archive is verbose. */
    public static void drain(Process child) {
        InputStream output = child.getInputStream();
        Thread reader = new Thread(() -> {
            try (InputStream in = output) {
                byte[] buffer = new byte[4096];
                while (in.read(buffer) != -1) { /* discard */ }
            } catch (IOException closed) {
                // Terminating the process also closes the pipe.
            }
        }, "QCL2-unpack-output");
        reader.setDaemon(true);
        reader.start();
    }
}
