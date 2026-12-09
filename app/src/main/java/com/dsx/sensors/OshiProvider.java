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
        List<Reading> out = new ArrayList<>();
        String src = "oshi " + System.getProperty("os.name");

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

        long total = mem.getTotal();
        long avail = mem.getAvailable();
        long used = total - avail;
        out.add(Reading.measured("ram.total", total, "B", src + " memory total"));
        out.add(Reading.measured("ram.available", avail, "B", src + " memory available"));
        out.add(Reading.measured("ram.used", used, "B", src + " memory total minus available"));
        if (total > 0) out.add(Reading.measured("ram.percent", used * 100.0 / total, "%", src + " memory total minus available"));

        long diskTotal = 0, diskFree = 0;
        for (OSFileStore fs : os.getFileSystem().getFileStores()) {
            diskTotal += fs.getTotalSpace();
            diskFree += fs.getUsableSpace();
        }
        if (diskTotal > 0) {
            out.add(Reading.measured("disk.total", diskTotal, "B", src + " file store total"));
            out.add(Reading.measured("disk.free", diskFree, "B", src + " file store usable"));
        }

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
