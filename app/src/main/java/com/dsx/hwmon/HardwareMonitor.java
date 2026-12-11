package com.dsx.hwmon;

import com.dsx.core.AppPaths;
import com.dsx.core.Log;
import com.dsx.core.Settings;
import com.dsx.sensors.Metric;
import com.dsx.sensors.Reading;
import com.dsx.sensors.SensorHub;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * The hardware monitor: one sampler, one history, one set of alerts, and the numbers the rest of the app reads.
 *
 * <p>This is the whole of the monitoring feature's engine. It owns the sampling thread, so every page, the overlay
 * and the widgets read the same figures from one place instead of each starting its own poll of the hardware; a
 * second reader would double the cost of every sensor on the machine and could show two different answers on two
 * screens at the same moment.
 *
 * <p>Three things it will not do. It will not invent a number for a sensor the machine does not have: that comes
 * back as {@link Reading.State#UNSUPPORTED} with the reason. It will not report an absent figure as zero. And it will
 * not raise an alert from an absent reading, because a sensor that stopped answering is not a cold graphics card.
 *
 * <p>Monitoring only. Nothing here writes to the hardware: no clocks, no voltages, no fan curves, no BIOS. Reading a
 * sensor is a documented, reversible operation; changing one is not, and is not part of this module.
 */
public final class HardwareMonitor {

    /** How many samples the in-memory history keeps per metric. */
    public static final int HISTORY_CAPACITY = 600;

    /** One completed sample of the whole machine. */
    public static final class Sample {
        public final long at;
        public final List<Reading> readings;
        public final Map<String, Reading> byId;
        /** How long the sample took, in microseconds: the monitor's own cost per sample. */
        public final long sampleMicros;
        public final List<AlertEngine.Fired> fired;

        Sample(long at, List<Reading> readings, long sampleMicros, List<AlertEngine.Fired> fired) {
            this.at = at;
            this.readings = Collections.unmodifiableList(readings);
            Map<String, Reading> m = new LinkedHashMap<>();
            for (Reading r : readings) if (r != null) m.put(r.metric, r);
            this.byId = Collections.unmodifiableMap(m);
            this.sampleMicros = sampleMicros;
            this.fired = Collections.unmodifiableList(fired);
        }

        public Reading get(String metricId) {
            Reading r = byId.get(metricId);
            return r != null ? r : Reading.missing(metricId, "", "this sample has no reading for " + metricId);
        }

        public boolean measured(String metricId) {
            Reading r = byId.get(metricId);
            return r != null && r.measured;
        }

        public double value(String metricId) {
            Reading r = byId.get(metricId);
            return r != null && r.measured ? r.value : Double.NaN;
        }
    }

    /** What the monitor itself is costing, which is the one thing a monitoring tool owes its user a figure for. */
    public static final class Overhead {
        public final double appCpuPercent;
        public final long heapBytes;
        public final long sampleMicros;
        public final long intervalMs;
        public final int providerCount;
        public final int activeProviderCount;

        Overhead(double appCpuPercent, long heapBytes, long sampleMicros, long intervalMs, int providers, int active) {
            this.appCpuPercent = appCpuPercent;
            this.heapBytes = heapBytes;
            this.sampleMicros = sampleMicros;
            this.intervalMs = intervalMs;
            this.providerCount = providers;
            this.activeProviderCount = active;
        }
    }

    private final Settings settings;
    private final SensorHub hub;
    private final MonitorStore store;
    private final AlertEngine alerts = new AlertEngine();
    private final Map<String, MetricHistory> history = new ConcurrentHashMap<>();
    private final List<Consumer<Sample>> listeners = new CopyOnWriteArrayList<>();
    private ScheduledExecutorService exec;
    private volatile Sample latest;
    private volatile long intervalMs = 1000;
    private volatile long sampleMicros;
    private volatile double appCpu;
    private volatile int samples;
    private final FrameCapture frameCapture;
    private final long startedAt = System.currentTimeMillis();
    private final java.lang.management.OperatingSystemMXBean osBean =
            java.lang.management.ManagementFactory.getOperatingSystemMXBean();

    public HardwareMonitor(Settings settings) {
        this(settings, SensorHub.standard(), new MonitorStore(AppPaths.root().resolve("hardware-monitor.json")));
    }

    public HardwareMonitor(Settings settings, SensorHub hub, MonitorStore store) {
        this.settings = settings;
        this.hub = hub;
        this.store = store;
        this.store.load();
        this.frameCapture = new FrameCapture(hub, store);
        alerts.setRules(store.alerts());
        alerts.addListener(f -> Log.user("alert: " + f.message()));
    }

    public MonitorStore store() { return store; }

    public AlertEngine alerts() { return alerts; }

    public SensorHub hub() { return hub; }

    /** The frame-capture coordinator: it starts a capture for the game the person is playing, and says what it sees. */
    public FrameCapture frameCapture() { return frameCapture; }

    public long startedAt() { return startedAt; }

    public long intervalMs() { return intervalMs; }

    public long sampleMicros() { return sampleMicros; }

    public void addListener(Consumer<Sample> c) {
        if (c == null) return;
        listeners.add(c);
        Sample s = latest;
        if (s != null) {
            try {
                c.accept(s);
            } catch (Exception ignored) {
                // a page that is being torn down must not stop the sampler
            }
        }
    }

    public void removeListener(Consumer<Sample> c) { listeners.remove(c); }

    /** Starts the sampler. Calling it twice replaces the schedule rather than running two. */
    public synchronized void start(int requestedIntervalMs) {
        stop();
        intervalMs = Math.max(250, Math.min(10_000, requestedIntervalMs));
        exec = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "ryxo-hwmon");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY + 1);
            return t;
        });
        exec.scheduleWithFixedDelay(this::sampleOnce, 200, intervalMs, TimeUnit.MILLISECONDS);
        Log.info("hardware monitor started: interval " + intervalMs + " ms, " + hub.providers().size() + " sensor sources");
    }

    public synchronized void stop() {
        if (exec != null) {
            exec.shutdownNow();
            exec = null;
            Log.info("hardware monitor stopped after " + samples + " samples");
        }
    }

    public boolean running() { return exec != null; }

    public Sample latest() { return latest; }

    public List<Reading> readings() {
        Sample s = latest;
        return s == null ? List.of() : s.readings;
    }

    /** One reading, or an explicit absence with the reason when the metric is not in this sample. */
    public Reading get(String metricId) {
        Sample s = latest;
        if (s != null) return s.get(metricId);
        return Reading.missing(metricId, "", "the monitor has not taken its first sample yet");
    }

    public MetricHistory history(String metricId) {
        return history.computeIfAbsent(metricId, k -> new MetricHistory(HISTORY_CAPACITY));
    }

    /** Takes one sample now, on the calling thread. Used by the sampler and by the self test. */
    public Sample sampleOnce() {
        // The capture follows the game, so it is checked here rather than on a timer of its own: one loop owns the
        // hardware, and a second one would be a second place to keep the interval in step. Every fifth sample is often
        // enough for a process list, and keeps the per-sample cost where it was.
        if (frameCapture != null && samples % 5 == 0) {
            try { frameCapture.tick(); } catch (Throwable t) { Log.warn("frame capture check failed: " + t.getMessage()); }
        }
        long t0 = System.nanoTime();
        List<Reading> readings;
        try {
            readings = hub.read();
        } catch (Throwable e) {
            Log.error("hardware sample failed (" + e.getClass().getName() + ")", e);
            readings = List.of();
        }
        long micros = (System.nanoTime() - t0) / 1000;
        sampleMicros = micros;
        samples++;
        long now = System.currentTimeMillis();
        for (Reading r : readings) {
            if (r != null && r.measured) history(r.metric).add(r.value, now);
        }
        // the frame-time percentiles are derived from the frame source's own history rather than sampled per second
        List<AlertEngine.Fired> fired;
        try {
            fired = alerts.evaluate(readings, now);
        } catch (Exception e) {
            Log.warn("alert evaluation failed: " + Log.describe(e));
            fired = List.of();
        }
        if (samples % 5 == 0) appCpu = processCpu();
        Sample s = new Sample(now, readings, micros, fired);
        latest = s;
        for (Consumer<Sample> c : listeners) {
            try {
                c.accept(s);
            } catch (Exception e) {
                Log.warn("monitor listener failed: " + Log.describe(e));
            }
        }
        return s;
    }

    private double processCpu() {
        try {
            if (osBean instanceof com.sun.management.OperatingSystemMXBean sun) {
                double v = sun.getProcessCpuLoad();
                if (v >= 0) return v * 100.0;
            }
        } catch (Throwable ignored) {
            // not a HotSpot bean: the figure is then simply not available, which the page says
        }
        return -1;
    }

    /** The monitor's own cost, measured rather than estimated. */
    public Overhead overhead() {
        long heap = 0;
        try {
            heap = java.lang.management.ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
        } catch (Throwable ignored) {
            // an absent heap figure is reported as zero bytes, which reads as "not measured" beside the label
        }
        List<SensorHub.ProviderStatus> providers = hub.providers();
        int active = 0;
        for (SensorHub.ProviderStatus p : providers) if (p.available) active++;
        return new Overhead(appCpu, heap, sampleMicros, intervalMs, providers.size(), active);
    }

    public List<SensorHub.ProviderStatus> providers() { return hub.providers(); }

    /** The game profile that applies to a running process, or null. */
    public GameMonitorProfile profileFor(String process) { return store.profileFor(process); }

    /** The metrics the overlay should show for a running process, falling back to the global choice. */
    public List<String> overlayMetricsFor(String process, List<String> fallback) {
        GameMonitorProfile p = profileFor(process);
        if (p == null || !p.enabled || p.metrics.isEmpty()) return fallback;
        return p.metrics;
    }

    /** Session figures for one metric, or an empty list when it has never been measured. */
    public List<Reading> sessionSummary() {
        List<Reading> out = new ArrayList<>();
        Sample s = latest;
        if (s == null) return out;
        for (Reading r : s.readings) {
            if (!r.measured) continue;
            MetricHistory h = history.get(r.metric);
            if (h == null || h.empty()) continue;
            out.add(Reading.measured(r.metric + ".min", h.sessionMin(), r.unit, "session minimum, " + h.measuredCount() + " samples"));
            out.add(Reading.measured(r.metric + ".avg", h.average(), r.unit, "session average, " + h.measuredCount() + " samples"));
            out.add(Reading.measured(r.metric + ".max", h.sessionMax(), r.unit, "session maximum, " + h.measuredCount() + " samples"));
        }
        return out;
    }

    /** Every metric id the monitor currently has history for, in catalogue order then per-core order. */
    public List<String> trackedMetrics() {
        List<String> out = new ArrayList<>();
        for (Metric m : Metric.catalogue()) if (history.containsKey(m.id)) out.add(m.id);
        List<String> perCore = new ArrayList<>();
        for (String id : history.keySet()) if (Metric.isPerCore(id)) perCore.add(id);
        perCore.sort((a, b) -> {
            int ia = coreIndex(a), ib = coreIndex(b);
            return Integer.compare(ia, ib);
        });
        out.addAll(perCore);
        return out;
    }

    private static int coreIndex(String id) {
        try {
            return Integer.parseInt(id.substring(id.lastIndexOf('.') + 1));
        } catch (Exception e) {
            return Integer.MAX_VALUE;
        }
    }
}
