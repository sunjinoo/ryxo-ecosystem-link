package com.dsx.sensors;

import com.dsx.i18n.T;

import com.dsx.core.Log;
import com.dsx.hwmon.LinuxGpuProvider;
import com.dsx.hwmon.WindowsCpuProvider;
import com.dsx.hwmon.WindowsGpuProvider;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The one place the rest of the product asks for a hardware number.
 *
 * <p>Every metric in {@link Metric#catalogue()} comes back as either a measured value that names the file or the
 * library call behind it, a statement that this machine cannot provide it at all, or a statement that it is not
 * available at this moment. Pages and the overlay read from here and never from a library directly, so a new sensor
 * source is a new {@link SensorProvider} and nothing else changes.
 */
public final class SensorHub {

    public static final class ProviderStatus {
        public final String id;
        public final String describe;
        public final boolean available;
        public final String reason;

        ProviderStatus(String id, String describe, boolean available, String reason) {
            this.id = id;
            this.describe = describe;
            this.available = available;
            this.reason = reason;
        }
    }

    private final List<SensorProvider> providers;

    public SensorHub(List<SensorProvider> providers) {
        this.providers = List.copyOf(providers);
    }

    /** The sources that can exist on this platform. Absent ones say so instead of disappearing. */
    public static SensorHub standard() {
        List<SensorProvider> p = new ArrayList<>();
        p.add(new OshiProvider());
        p.add(new HwmonProvider());
        p.add(new LinuxGpuProvider());
        p.add(new NvmlProvider());
        p.add(new WindowsGpuProvider());
        p.add(new WindowsCpuProvider());
        // Optional extras: another program on the machine may already be reading sensors, and if the user has it
        // running these answer from it. None of them is required, and each says so when it is not there.
        p.add(new LibreHardwareMonitorProvider());
        p.add(new MangoHudProvider());
        p.add(new PresentMonProvider());
        p.add(new AdlProvider());
        p.add(new PdhGpuProvider());
        p.add(new IglProvider());
        return new SensorHub(p);
    }

    /**
     * The PresentMon provider on a machine that has one, so a caller can start and stop a capture. Null when this build
     * or this platform has no frame source, and every caller treats that as "nothing to capture" rather than a fault.
     */
    public PresentMonProvider presentMon() {
        for (SensorProvider p : providers) if (p instanceof PresentMonProvider pm) return pm;
        return null;
    }

    public List<ProviderStatus> providers() {
        List<ProviderStatus> out = new ArrayList<>();
        for (SensorProvider p : providers) {
            if (!p.applies()) continue;      // never an option on this platform, so nothing to say about it
            boolean ok;
            String reason;
            try {
                ok = p.available();
                reason = ok ? "" : p.unavailableReason();
            } catch (Exception e) {
                ok = false;
                reason = T.fmt("the source failed to start: {0}", e.getMessage());
            }
            out.add(new ProviderStatus(p.id(), T.t(p.describe()), ok, T.t(reason)));
        }
        return out;
    }

    /**
     * Every metric in the catalogue, measured or explicitly not, in catalogue order, then any extra rows a provider
     * added such as one per processor core.
     */
    public List<Reading> read() {
        return readFrom(providers, null);
    }


    /** The metric groups each known source can answer. A source not listed here is never skipped. */
    private static List<Metric.Group> groupsOf(String providerId) {
        switch (providerId) {
            case "oshi": return List.of(Metric.Group.CPU, Metric.Group.MEMORY, Metric.Group.STORAGE, Metric.Group.NETWORK);
            case "hwmon": return List.of(Metric.Group.CPU, Metric.Group.GPU, Metric.Group.STORAGE);
            case "nvml": case "windows-gpu-counters": case "linux-drm": return List.of(Metric.Group.GPU);
            case "windows-cpu-counters": return List.of(Metric.Group.CPU);
            case "mangohud": case "presentmon": return List.of(Metric.Group.FRAME);
            default: return null;
        }
    }

    /**
     * Only the metrics asked for. A source whose groups hold none of them is not called at all, which is the point:
     * an overlay that draws FPS does not read the disks. The answer has exactly the requested ids, each measured or
     * explicitly absent, in the order asked.
     */
    public List<Reading> readOnly(java.util.Collection<String> metricIds) {
        java.util.Set<Metric.Group> needed = new java.util.HashSet<>();
        java.util.Set<String> ids = new java.util.LinkedHashSet<>(metricIds);
        for (String id : ids) {
            Metric m = Metric.describe(id);
            if (m == null) continue;
            needed.add(m.group);
        }
        List<SensorProvider> used = new ArrayList<>();
        for (SensorProvider p : providers) {
            List<Metric.Group> g = groupsOf(p.id());
            boolean skip = g != null && java.util.Collections.disjoint(g, needed);
            if (!skip) used.add(p);
        }
        return readFrom(used, ids);
    }

    private List<Reading> readFrom(List<SensorProvider> from, java.util.Set<String> only) {
        List<Reading> all = readAll(from, only);
        if (only == null) return all;
        List<Reading> out = new ArrayList<>();
        for (String id : only) {
            Reading hit = null;
            for (Reading r : all) if (r.metric.equals(id)) { hit = r; break; }
            if (hit == null) {
                Metric m = Metric.describe(id);
                hit = Reading.missing(id, m == null ? "" : m.unit, "this build has no metric called " + id);
            }
            out.add(hit);
        }
        return out;
    }

    private List<Reading> readAll(List<SensorProvider> from, java.util.Set<String> only) {
        Map<String, Reading> measured = new LinkedHashMap<>();
        Map<String, Reading> declaredAbsent = new LinkedHashMap<>();
        List<String> absentReasons = new ArrayList<>();
        for (SensorProvider p : from) {
            if (!p.applies()) continue;
            try {
                if (!p.available()) {
                    absentReasons.add(p.id() + ": " + p.unavailableReason());
                    continue;
                }
                for (Reading r : only == null ? p.read() : p.read(only)) {
                    if (r == null) continue;
                    if (r.measured) measured.putIfAbsent(r.metric, r);
                    else declaredAbsent.putIfAbsent(r.metric, r);
                }
            } catch (Exception e) {
                absentReasons.add(p.id() + ": " + e.getMessage());
                Log.warn("sensor provider " + p.id() + " failed: " + e.getMessage());
            }
        }
        List<Reading> out = new ArrayList<>();
        for (Metric m : Metric.catalogue()) {
            Reading r = measured.get(m.id);
            if (r == null) r = declaredAbsent.get(m.id);
            out.add(r != null ? r : absent(m, absentReasons));
        }
        for (Map.Entry<String, Reading> e : measured.entrySet()) {
            if (Metric.byId(e.getKey()) == null) out.add(e.getValue());
        }
        for (Map.Entry<String, Reading> e : declaredAbsent.entrySet()) {
            if (Metric.byId(e.getKey()) == null && !measured.containsKey(e.getKey())) out.add(e.getValue());
        }
        return out;
    }

    /** Which sources could have answered a metric of this group, so the reason names the ones that were tried. */
    /** The ids of the sources that could answer a metric here, so a Linux-only name never joins a Windows reason. */
    private List<String> applicableCandidates(Metric.Group group) {
        List<String> out = new ArrayList<>();
        for (String id : candidatesFor(group)) {
            for (SensorProvider p : providers) {
                if (p.id().equals(id) && p.applies()) { out.add(id); break; }
            }
        }
        return out.isEmpty() ? candidatesFor(group) : out;
    }

    private static List<String> candidatesFor(Metric.Group group) {
        switch (group) {
            case GPU: return List.of("nvml", "windows-gpu-counters", "linux-drm", "librehardwaremonitor", "hwmon");
            case FRAME: return List.of("presentmon", "mangohud");
            case CPU: return List.of("oshi", "windows-cpu-counters", "hwmon", "librehardwaremonitor");
            default: return List.of("oshi", "hwmon", "librehardwaremonitor");
        }
    }

    /**
     * What to say about a metric no source produced. When none of the sources that could answer it is present on
     * this machine, the metric cannot be provided here at all and is reported that way; when they are present but
     * had nothing this time, it is reported as not available now. The two lead a user to different places.
     */
    private Reading absent(Metric m, List<String> absentReasons) {
        List<String> wanted = applicableCandidates(m.group);
        List<String> reasons = new ArrayList<>();
        int present = 0;
        for (String id : wanted) {
            boolean wasAbsent = false;
            for (String reason : absentReasons) {
                if (reason.startsWith(id + ":")) {
                    reasons.add(reason.substring(id.length() + 1).trim());
                    wasAbsent = true;
                    break;
                }
            }
            if (!wasAbsent) present++;
        }
        String joined = reasons.isEmpty() ? Cause.NO_SENSOR : String.join("; ", reasons);
        if (present == 0) {
            // Nothing on this machine can report it, and the first candidate's own sentence is the wrong thing to
            // show: on a Linux machine with no frame capture the first candidate is PresentMon, so the tile said
            // "Only Windows reports this" - a false statement about the machine the person is sitting at. The cause
            // says what is true whichever candidate was asked, and every candidate's own words go to the log.
            Cause.of(Cause.UNKNOWN, joined);
            return Reading.unsupported(m.id, m.unit, m.group == Metric.Group.FRAME ? Cause.TOOL_MISSING : Cause.NO_SENSOR);
        }
        // The card says one cause a person can act on; the list of sources that answered with nothing goes to the log.
        return Reading.missing(m.id, m.unit, Cause.of(Cause.NO_READING, joined));
    }

    /** One reading by id, or a not-measured answer naming the metric when the id is not in the catalogue. */
    public Reading get(String metricId) {
        for (Reading r : read()) if (r.metric.equals(metricId)) return r;
        Metric m = Metric.describe(metricId);
        return Reading.missing(metricId, m == null ? "" : m.unit, "this build has no metric called " + metricId);
    }
}
