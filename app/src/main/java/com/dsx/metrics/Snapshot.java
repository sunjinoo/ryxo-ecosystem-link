package com.dsx.metrics;

import java.util.Collections;
import java.util.List;

/** One immutable reading of real system counters. Nulls mean "this system does not expose it". */
public final class Snapshot {
    public static final class Proc {
        public final String name; public final int pid; public final double cpu; public final long memBytes;
        public Proc(String name, int pid, double cpu, long memBytes) { this.name = name; this.pid = pid; this.cpu = cpu; this.memBytes = memBytes; }
    }

    public final long ts;
    public final double cpuLoad;
    public final double[] perCore;
    public final String cpuName;
    public final int cores;
    public final long ramTotal;
    public final long ramAvailable;
    public final long diskTotal;
    public final long diskUsable;
    public final String diskLabel;
    public final double netRxPerSec;
    public final double netTxPerSec;
    public final long netRxTotal;
    public final long netTxTotal;
    public final Double cpuTemp;
    public final String gpuName;
    public final long gpuVram;
    /** GPU utilisation in percent, or -1 when this machine exposes no route to it. */
    public final double gpuLoadPct;
    public final long uptimeSec;
    public final int processCount;
    public final List<Proc> topProcesses;
    public final int displayCount;
    public final String osText;

    public Snapshot(long ts, double cpuLoad, double[] perCore, String cpuName, int cores, long ramTotal, long ramAvailable,
                    long diskTotal, long diskUsable, String diskLabel, double netRxPerSec, double netTxPerSec,
                    long netRxTotal, long netTxTotal, Double cpuTemp, String gpuName, long gpuVram, double gpuLoadPct, long uptimeSec,
                    int processCount, List<Proc> topProcesses, int displayCount, String osText) {
        this.ts = ts; this.cpuLoad = cpuLoad; this.perCore = perCore; this.cpuName = cpuName; this.cores = cores;
        this.ramTotal = ramTotal; this.ramAvailable = ramAvailable; this.diskTotal = diskTotal; this.diskUsable = diskUsable;
        this.diskLabel = diskLabel; this.netRxPerSec = netRxPerSec; this.netTxPerSec = netTxPerSec;
        this.netRxTotal = netRxTotal; this.netTxTotal = netTxTotal; this.cpuTemp = cpuTemp; this.gpuName = gpuName;
        this.gpuVram = gpuVram; this.gpuLoadPct = gpuLoadPct; this.uptimeSec = uptimeSec; this.processCount = processCount;
        this.topProcesses = topProcesses == null ? Collections.emptyList() : topProcesses;
        this.displayCount = displayCount; this.osText = osText;
    }

    public double ramUsedPct() { return ramTotal <= 0 ? 0 : 100.0 * (ramTotal - ramAvailable) / ramTotal; }
    public double diskUsedPct() { return diskTotal <= 0 ? 0 : 100.0 * (diskTotal - diskUsable) / diskTotal; }
    public long ramUsed() { return Math.max(0, ramTotal - ramAvailable); }
    public long diskUsed() { return Math.max(0, diskTotal - diskUsable); }
}
