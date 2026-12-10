package com.dsx.sensors;

import com.dsx.i18n.T;

import com.dsx.core.Log;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The one place the rest of the product asks for a hardware number.
 *
 * <p>Every metric in {@link Metric#catalogue()} comes back as either a measured value that names the file or the
 * library call behind it, or a plain statement that this machine does not expose it and why. Pages and the overlay
 * read from here and never from a library directly, so a new sensor source is a new {@link SensorProvider} and
 * nothing else changes.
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
        p.add(new NvmlProvider());
        p.add(new LibreHardwareMonitorProvider());
        p.add(new MangoHudProvider());
        p.add(new PresentMonProvider());
        return new SensorHub(p);
    }

    public List<ProviderStatus> providers() {
        List<ProviderStatus> out = new ArrayList<>();
        for (SensorProvider p : providers) {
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

    /** Every metric in the catalogue, measured or explicitly not, in catalogue order, then any extra per-core rows. */
    public List<Reading> read() {
        Map<String, Reading> got = new LinkedHashMap<>();
        List<String> absentReasons = new ArrayList<>();
        for (SensorProvider p : providers) {
            try {
                if (!p.available()) {
                    absentReasons.add(p.id() + ": " + p.unavailableReason());
                    continue;
                }
                for (Reading r : p.read()) {
                    if (r == null) continue;
                    if (r.measured) got.putIfAbsent(r.metric, r);
                }
            } catch (Exception e) {
                absentReasons.add(p.id() + ": " + e.getMessage());
                Log.warn("sensor provider " + p.id() + " failed: " + e.getMessage());
            }
        }
        List<Reading> out = new ArrayList<>();
        for (Metric m : Metric.catalogue()) {
            Reading r = got.get(m.id);
            out.add(r != null ? r : Reading.missing(m.id, m.unit, reasonFor(m, absentReasons)));
        }
        for (Map.Entry<String, Reading> e : got.entrySet()) {
            if (Metric.byId(e.getKey()) == null) out.add(e.getValue());
        }
        return out;
    }

    /** Which sources could have answered a metric of this group, so the reason names the ones that were tried. */
    private static List<String> candidatesFor(Metric.Group group) {
        switch (group) {
            case GPU: return List.of("nvml", "librehardwaremonitor", "hwmon");
            case FRAME: return List.of("mangohud", "presentmon");
            default: return List.of("oshi", "hwmon", "librehardwaremonitor");
        }
    }

    private static String reasonFor(Metric m, List<String> absentReasons) {
        List<String> wanted = candidatesFor(m.group);
        for (String id : wanted) {
            for (String reason : absentReasons) {
                if (reason.startsWith(id + ":")) return reason.substring(id.length() + 1).trim();
            }
        }
        return "no sensor source on this machine exposes it";
    }

    /** One reading by id, or a not-measured answer naming the metric when the id is not in the catalogue. */
    public Reading get(String metricId) {
        for (Reading r : read()) if (r.metric.equals(metricId)) return r;
        Metric m = Metric.byId(metricId);
        return Reading.missing(metricId, m == null ? "" : m.unit, "this build has no metric called " + metricId);
    }
}
