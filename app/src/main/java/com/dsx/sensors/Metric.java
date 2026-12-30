package com.dsx.sensors;

import com.dsx.i18n.T;

import java.util.ArrayList;
import java.util.List;

/** One metric the monitor may show. The catalogue is fixed here, so a page cannot invent a metric. */
public final class Metric {

    public enum Group { CPU, MEMORY, GPU, STORAGE, NETWORK, FRAME }

    public final String id;
    public final String label;
    public final String unit;
    public final Group group;

    private Metric(String id, String label, String unit, Group group) {
        this.id = id;
        this.label = label;
        this.unit = unit;
        this.group = group;
    }

    /** The metric id a provider emits for one logical processor's usage. */
    public static String perCoreId(int index) {
        return "cpu.load.core." + index;
    }

    /** Every metric the product knows how to name, whether or not this machine can measure it. */
    public static List<Metric> catalogue() {
        List<Metric> m = new ArrayList<>();
        m.add(new Metric("cpu.name", "Processor", "", Group.CPU));
        m.add(new Metric("cpu.cores", "Logical processors", "", Group.CPU));
        m.add(new Metric("cpu.load.total", "CPU usage", "%", Group.CPU));
        m.add(new Metric("cpu.clock", "CPU clock", "MHz", Group.CPU));
        m.add(new Metric("cpu.temp", "CPU temperature", "C", Group.CPU));
        m.add(new Metric("cpu.power", "CPU package power", "W", Group.CPU));
        m.add(new Metric("cpu.fan", "CPU fan", "RPM", Group.CPU));
        m.add(new Metric("ram.total", "Memory total", "B", Group.MEMORY));
        m.add(new Metric("ram.used", "Memory used", "B", Group.MEMORY));
        m.add(new Metric("ram.available", "Memory available", "B", Group.MEMORY));
        m.add(new Metric("ram.percent", "Memory in use", "%", Group.MEMORY));
        m.add(new Metric("gpu.name", "Graphics card", "", Group.GPU));
        m.add(new Metric("gpu.driver", "Graphics driver", "", Group.GPU));
        m.add(new Metric("gpu.load", "GPU usage", "%", Group.GPU));
        m.add(new Metric("gpu.mem.used", "VRAM used", "B", Group.GPU));
        m.add(new Metric("gpu.mem.total", "VRAM total", "B", Group.GPU));
        m.add(new Metric("gpu.temp", "GPU temperature", "C", Group.GPU));
        m.add(new Metric("gpu.clock", "GPU clock", "MHz", Group.GPU));
        m.add(new Metric("gpu.mem.clock", "GPU memory clock", "MHz", Group.GPU));
        m.add(new Metric("gpu.power", "GPU power", "W", Group.GPU));
        m.add(new Metric("gpu.fan", "GPU fan", "%", Group.GPU));
        m.add(new Metric("gpu.fan.rpm", "GPU fan speed", "RPM", Group.GPU));
        m.add(new Metric("disk.total", "Storage total", "B", Group.STORAGE));
        m.add(new Metric("disk.free", "Storage free", "B", Group.STORAGE));
        m.add(new Metric("disk.read", "Storage read", "B/s", Group.STORAGE));
        m.add(new Metric("disk.write", "Storage write", "B/s", Group.STORAGE));
        m.add(new Metric("net.rx", "Network in", "B/s", Group.NETWORK));
        m.add(new Metric("net.tx", "Network out", "B/s", Group.NETWORK));
        m.add(new Metric("fps.current", "Frame rate", "fps", Group.FRAME));
        m.add(new Metric("fps.average", "Average frame rate", "fps", Group.FRAME));
        m.add(new Metric("fps.low1", "1% low", "fps", Group.FRAME));
        m.add(new Metric("frametime.average", "Average frame time", "ms", Group.FRAME));
        m.add(new Metric("frametime.p99", "99th percentile frame time", "ms", Group.FRAME));
        m.add(new Metric("gfx.api", "Graphics API", "", Group.FRAME));
        return m;
    }

    public static Metric byId(String id) {
        for (Metric m : catalogue()) if (m.id.equals(id)) return m;
        return null;
    }

    /**
     * The metric behind an id, including the per-core rows a provider adds at runtime. A per-core row is described
     * by this method rather than by a fixed list, because how many there are is the machine's answer, not ours.
     */
    public static Metric describe(String id) {
        Metric fixed = byId(id);
        if (fixed != null) return fixed;
        if (id != null && id.startsWith("cpu.load.core.")) {
            String tail = id.substring("cpu.load.core.".length());
            // One row, "Core {0} usage", with the index substituted at render: a label assembled from an index has no
            // key, which is why this row was English in all six languages.
            return new Metric(id, T.fmt("Core {0} usage", tail.isEmpty() ? "?" : tail), "%", Group.CPU);
        }
        return null;
    }

    /** True for the rows whose count the machine decides, so a page can group them apart from the fixed ones. */
    public static boolean isPerCore(String id) {
        return id != null && id.startsWith("cpu.load.core.");
    }
}
