package com.dsx.sensors;

import oshi.SystemInfo;
import oshi.hardware.CentralProcessor;
import oshi.hardware.GlobalMemory;
import oshi.software.os.OSFileStore;
import oshi.software.os.OperatingSystem;

import java.util.ArrayList;
import java.util.List;

/**
 * The counters every desktop platform exposes: processor, memory, storage and network. Read through OSHI, which is
 * the same library on Windows, Linux and macOS.
 *
 * <p>The first read after start has no previous tick to compare against, so CPU usage and network rates come back
 * as not measured for that one sample rather than as a zero that looks like an idle machine.
 */
public final class OshiProvider implements SensorProvider {

    private final SystemInfo si = new SystemInfo();
    private final CentralProcessor cpu = si.getHardware().getProcessor();
    private final GlobalMemory mem = si.getHardware().getMemory();
    private final OperatingSystem os = si.getOperatingSystem();

    private long[] prevTicks;
    private long[][] prevCore;
    private long prevRx, prevTx, prevNetAt;

    @Override public String id() { return "oshi"; }

    @Override public String describe() {
        return "Processor, memory, storage and network counters through OSHI";
    }

    @Override public boolean available() { return true; }

    @Override public String unavailableReason() { return ""; }

    @Override public List<Reading> read() {
        return readGroups(java.util.EnumSet.allOf(Metric.Group.class));
    }

    /**
     * Reads only the groups the asked-for metrics belong to. The overlay draws CPU usage a thousand times an hour and
     * asks for nothing else, and enumerating the file stores and every network interface for it cost more than the
     * processor sample it wanted: on this machine the whole read was 10.9 ms warm, and the processor ticks alone are
     * a fraction of that.
     */
    @Override public List<Reading> read(java.util.Collection<String> only) {
        java.util.EnumSet<Metric.Group> wanted = java.util.EnumSet.noneOf(Metric.Group.class);
        for (String id : only) {
            Metric m = Metric.describe(id);
            if (m != null) wanted.add(m.group);
        }
        return readGroups(wanted);
    }

    private List<Reading> readGroups(java.util.EnumSet<Metric.Group> wanted) {
        List<Reading> out = new ArrayList<>();
        String src = "oshi " + System.getProperty("os.name");

        boolean wantCpu = wanted.contains(Metric.Group.CPU);
        boolean wantMemory = wanted.contains(Metric.Group.MEMORY);
        boolean wantStorage = wanted.contains(Metric.Group.STORAGE);
        boolean wantNetwork = wanted.contains(Metric.Group.NETWORK);
        if (!wantCpu && !wantMemory && !wantStorage && !wantNetwork) return out;

        if (!wantCpu) {
            // nothing asked about the processor: leave the previous ticks where they are, so the next processor
            // sample is a rate over the time that really passed rather than over a window this read pretended to see
            return readMemoryAndIo(out, src, wantMemory, wantStorage, wantNetwork);
        }
        out.add(Reading.measuredText("cpu.name", cpu.getProcessorIdentifier().getName().trim(), src + " processor identifier"));
        out.add(Reading.measured("cpu.cores", cpu.getLogicalProcessorCount(), "", src + " logical processor count"));

        long[] ticks = cpu.getSystemCpuLoadTicks();
        long[][] core = cpu.getProcessorCpuLoadTicks();
        if (prevTicks != null && prevTicks.length == ticks.length) {
            out.add(Reading.measured("cpu.load.total", cpu.getSystemCpuLoadBetweenTicks(prevTicks) * 100.0, "%",
                    src + " processor ticks"));
            if (prevCore != null && prevCore.length == core.length) {
                double[] per = cpu.getProcessorCpuLoadBetweenTicks(prevCore);
                for (int i = 0; i < per.length; i++) {
                    out.add(Reading.measured("cpu.load.core." + i, per[i] * 100.0, "%", src + " processor ticks, core " + i));
                }
            }
        } else {
            out.add(Reading.missing("cpu.load.total", "%", "the processor counters need two samples, so the first one has no figure yet"));
        }
        prevTicks = ticks;
        prevCore = core;

        return readMemoryAndIo(out, src, wantMemory, wantStorage, wantNetwork);
    }

    private List<Reading> readMemoryAndIo(List<Reading> out, String src, boolean wantMemory, boolean wantStorage,
                                          boolean wantNetwork) {
        if (!wantMemory && !wantStorage && !wantNetwork) return out;
        if (wantMemory) {
            long total = mem.getTotal();
            long avail = mem.getAvailable();
            long used = total - avail;
            out.add(Reading.measured("ram.total", total, "B", src + " memory total"));
            out.add(Reading.measured("ram.available", avail, "B", src + " memory available"));
            out.add(Reading.measured("ram.used", used, "B", src + " memory total minus available"));
            if (total > 0) {
                out.add(Reading.measured("ram.percent", used * 100.0 / total, "%", src + " memory total minus available"));
            }
        }

        if (wantStorage) {
            long diskTotal = 0, diskFree = 0;
            for (OSFileStore fs : os.getFileSystem().getFileStores()) {
                diskTotal += fs.getTotalSpace();
                diskFree += fs.getUsableSpace();
            }
            if (diskTotal > 0) {
                out.add(Reading.measured("disk.total", diskTotal, "B", src + " file store total"));
                out.add(Reading.measured("disk.free", diskFree, "B", src + " file store usable"));
            }
        }

        if (!wantNetwork) return out;
        long now = System.currentTimeMillis();
        long rx = 0, tx = 0;
        for (var ni : si.getHardware().getNetworkIFs()) {
            ni.updateAttributes();
            rx += ni.getBytesRecv();
            tx += ni.getBytesSent();
        }
        if (prevNetAt > 0 && now > prevNetAt) {
            double secs = (now - prevNetAt) / 1000.0;
            out.add(Reading.measured("net.rx", Math.max(0, rx - prevRx) / secs, "B/s", src + " network interface counters"));
            out.add(Reading.measured("net.tx", Math.max(0, tx - prevTx) / secs, "B/s", src + " network interface counters"));
        } else {
            out.add(Reading.missing("net.rx", "B/s", "the network counters need two samples, so the first one has no rate yet"));
            out.add(Reading.missing("net.tx", "B/s", "the network counters need two samples, so the first one has no rate yet"));
        }
        prevRx = rx;
        prevTx = tx;
        prevNetAt = now;
        return out;
    }
}
