package com.qcl.launcher.utils.io;

import android.net.TrafficStats;

/* loaded from: classes2.dex */
public class NetSpeed {
    private static final String TAG = "NetSpeed";
    private long lastTotalRxBytes = 0;
    private long lastTimeStamp = 0;

    public String getNetSpeed(int i) {
        long totalRxBytes = getTotalRxBytes(i);
        long currentTimeMillis = android.os.SystemClock.elapsedRealtime();
        long elapsed = currentTimeMillis - this.lastTimeStamp;
        long j = this.lastTimeStamp == 0 || elapsed <= 0 ? 0
                : Math.max(0L, totalRxBytes - this.lastTotalRxBytes) * 1000L / elapsed;
        this.lastTimeStamp = currentTimeMillis;
        this.lastTotalRxBytes = totalRxBytes;
        if (j < 1024) {
            return String.valueOf(j) + " B/s";
        }
        if (j >= 1024 && j < 1048576) {
            return String.valueOf(j / 1024) + " KB/s";
        }
        return String.valueOf(j / 1048576) + " MB/s";
    }

    public long getTotalRxBytes(int i) {
        return Math.max(0L, TrafficStats.getUidRxBytes(i));
    }
}
