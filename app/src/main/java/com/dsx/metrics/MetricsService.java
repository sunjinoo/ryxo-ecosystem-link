package com.dsx.metrics;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;
import oshi.SystemInfo;
import oshi.hardware.*;
import oshi.software.os.OSFileStore;
import oshi.software.os.OSProcess;
import oshi.software.os.OperatingSystem;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Samples real hardware counters through OSHI. Nothing here is synthesised: if the platform does not
 * expose a value the snapshot carries null and the UI says so.
 */
public final class MetricsService {

    /** Total size at which a volume is reporting a placeholder rather than its real capacity (one pebibyte). */
    private static final long PLACEHOLDER_TOTAL = 1L << 50;

    private final SystemInfo si = new SystemInfo();
    private final HardwareAbstractionLayer hal = si.getHardware();
    private final OperatingSystem os = si.getOperatingSystem();
    private final List<Consumer<Snapshot>> listeners = new CopyOnWriteArrayList<>();
    private ScheduledExecutorService exec;
    private volatile Snapshot latest;
    private long[] prevTicks = new long[0];
    private long[][] prevPerCoreTicks = new long[0][];
    private long prevRx, prevTx, prevNetTime;

    public void addListener(Consumer<Snapshot> c) {
        listeners.add(c);
        Snapshot s = latest;
        if (s != null) c.accept(s);
    }

    public Snapshot latest() { return latest; }

    public void start(int intervalMs) {
        stop();
        exec = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "dsx-metrics");
            t.setDaemon(true);
            return t;
        });
        prevTicks = hal.getProcessor().getSystemCpuLoadTicks();
        prevNetTime = System.currentTimeMillis();
        exec.scheduleWithFixedDelay(this::sampleSafely, 300, Math.max(500, intervalMs), TimeUnit.MILLISECONDS);
        Log.info("metrics sampler started, interval=" + intervalMs + "ms, platform=" + PlatformInfo.describe());
    }

    public void stop() {
        if (exec != null) { exec.shutdownNow(); exec = null; }
    }

    private void sampleSafely() {
        try {
            Snapshot s = sample();
            latest = s;
            for (Consumer<Snapshot> c : listeners) {
                try { c.accept(s); } catch (Exception e) { Log.error("metrics listener failed", e); }
            }
        } catch (Throwable e) {
            // Throwable, not Exception: OSHI reaches the platform through JNA, and a native library that cannot be
            // loaded raises UnsatisfiedLinkError, which is an Error. That escaped this catch on Windows, and a task
            // scheduled with scheduleWithFixedDelay stops for good once it throws, so every OSHI-backed tile kept the
            // "Not available" it started with while the clock and the weather - different threads - kept working.
            // Caught here, the reason is logged with its own class name and the sampler survives to try again.
            Log.error("metrics sample failed (" + e.getClass().getName() + ")", e);
            // One failing read used to leave every tile saying "Not available", the date included. Keep the last
            // good sample, and on the first failure fall back to what the JVM itself can see of the machine.
            if (latest == null) {
                Snapshot f = fallback();
                latest = f;
                for (Consumer<Snapshot> c : listeners) {
                    try { c.accept(f); } catch (Exception ignored) { }
                }
            }
        }
    }

    /**
     * The machine as the JVM sees it: CPU load, cores, total and free memory. No native call, so it answers on a
     * system where the OSHI sample failed. Everything it cannot know stays at zero or -1, which the tiles show as
     * unavailable rather than as a wrong number.
     */
    private Snapshot fallback() {
        double load = -1;
        long total = 0, free = 0;
        int cores = Runtime.getRuntime().availableProcessors();
        try {
            java.lang.management.OperatingSystemMXBean b = java.lang.management.ManagementFactory.getOperatingSystemMXBean();
            if (b instanceof com.sun.management.OperatingSystemMXBean sun) {
                double l = sun.getCpuLoad();
                if (l >= 0) load = l * 100.0;
                total = sun.getTotalMemorySize();
                free = sun.getFreeMemorySize();
            }
        } catch (Throwable ignored) { }
        return new Snapshot(System.currentTimeMillis(), load, new double[0], "", cores, total, free,
                0, 0, "", -1, -1, 0, 0, null, null, 0, -1, 0, -1, null, 0,
                com.dsx.core.PlatformInfo.osDisplay());
    }

    private Snapshot sample() {
        CentralProcessor cpu = hal.getProcessor();
        long[] ticks = cpu.getSystemCpuLoadTicks();
        long[] oldTicks = prevTicks;
        double load = 0;
        double[] perCore = new double[cpu.getLogicalProcessorCount()];
        long[][] coreTicks = cpu.getProcessorCpuLoadTicks();
        if (oldTicks.length == ticks.length && oldTicks.length > 0) {
            load = cpu.getSystemCpuLoadBetweenTicks(oldTicks) * 100.0;
            if (prevPerCoreTicks.length == coreTicks.length && prevPerCoreTicks.length > 0) {
                double[] pc = cpu.getProcessorCpuLoadBetweenTicks(prevPerCoreTicks);
                if (pc != null) perCore = pc;
            }
        }
        prevTicks = ticks;
        prevPerCoreTicks = coreTicks;

        GlobalMemory mem = hal.getMemory();
        long ramTotal = mem.getTotal();
        long ramAvail = mem.getAvailable();

        long diskTotal = 0, diskUsable = 0;
        String diskLabel = "";
        List<OSFileStore> stores = os.getFileSystem().getFileStores();
        OSFileStore best = null;
        for (OSFileStore fs : stores) {
            long total = fs.getTotalSpace();
            // A volume that cannot report its size answers with a round placeholder - exactly one petabyte of total
            // and of free space. No desktop disk is a petabyte, so that figure is the volume saying it does not know,
            // and taking it as the largest store put "1024.0 TB free" on the desktop. A reading we cannot stand behind
            // is not printed at all: the store is skipped and the widget is left out when nothing else is readable.
            if (total <= 0 || total >= PLACEHOLDER_TOTAL) continue;
            if (total > diskTotal) { best = fs; diskTotal = total; }
        }
        if (best != null) {
            diskUsable = best.getUsableSpace();
            diskLabel = best.getMount() + " (" + best.getName() + ")";
        }

        long rx = 0, tx = 0;
        for (NetworkIF nif : hal.getNetworkIFs()) {
            nif.updateAttributes();
            rx += nif.getBytesRecv();
            tx += nif.getBytesSent();
        }
        long now = System.currentTimeMillis();
        double dt = Math.max(1, now - prevNetTime) / 1000.0;
        double rxRate = prevNetTime == 0 ? 0 : (rx - prevRx) / dt;
        double txRate = prevNetTime == 0 ? 0 : (tx - prevTx) / dt;
        if (rxRate < 0) rxRate = 0;
        if (txRate < 0) txRate = 0;
        prevRx = rx; prevTx = tx; prevNetTime = now;

        Double temp = null;
        try {
            double t = hal.getSensors().getCpuTemperature();
            if (t > 1.0 && t < 150.0) temp = t;
        } catch (Exception ignored) { }

        String gpuName = null;
        long gpuVram = 0;
        List<GraphicsCard> cards = hal.getGraphicsCards();
        if (!cards.isEmpty()) {
            gpuName = cards.get(0).getName();
            gpuVram = cards.get(0).getVRam();
            if (gpuName != null && gpuName.equalsIgnoreCase("unknown")) gpuName = null;
        }

        List<Snapshot.Proc> procs = new ArrayList<>();
        try {
            List<OSProcess> all = os.getProcesses();
            all.sort((a, b) -> Double.compare(b.getProcessCpuLoadCumulative(), a.getProcessCpuLoadCumulative()));
            for (int i = 0; i < Math.min(8, all.size()); i++) {
                OSProcess p = all.get(i);
                procs.add(new Snapshot.Proc(p.getName(), p.getProcessID(), p.getProcessCpuLoadCumulative() * 100.0, p.getResidentSetSize()));
            }
        } catch (Exception e) {
            Log.debug("process list unavailable: " + Log.describe(e));
        }

        int displays = 1;
        try {
            java.util.List<oshi.hardware.Display> d = hal.getDisplays();
            if (d != null && !d.isEmpty()) displays = d.size();
        } catch (Exception ignored) { }

        return new Snapshot(now, load, perCore, cpu.getProcessorIdentifier().getName(), cpu.getLogicalProcessorCount(),
                ramTotal, ramAvail, diskTotal, diskUsable, diskLabel, rxRate, txRate, rx, tx, temp, gpuName, gpuVram,
                com.dsx.system.GpuLoad.read(),
                os.getSystemUptime(), os.getProcessCount(), procs, displays, os.toString() + " " + os.getVersionInfo().getVersion());
    }
}
