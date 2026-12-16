package com.dsx.tools;

import com.dsx.sensors.Metric;
import com.dsx.sensors.Reading;
import com.dsx.sensors.SensorHub;
import com.dsx.sensors.SensorProvider;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Headless proof that every sensor answer is either measured with its source or absent with its reason. */
public final class SensorHubTest {

    private static int failures = 0;

    public static void main(String[] args) throws Exception {
        SensorHub hub = SensorHub.standard();
        List<Reading> first = hub.read();

        // ---- the catalogue is answered exactly once per metric
        Set<String> ids = new HashSet<>();
        boolean duplicate = false;
        for (Reading r : first) if (!ids.add(r.metric)) duplicate = true;
        failures += check("no metric is answered twice", !duplicate);
        boolean allPresent = true;
        for (Metric m : Metric.catalogue()) if (!ids.contains(m.id)) allPresent = false;
        failures += check("every metric in the catalogue gets an answer", allPresent);

        // ---- the rule that matters: no third state, no invented number
        boolean sourced = true, reasoned = true, noZeroStandIn = true;
        for (Reading r : first) {
            if (r.measured) {
                if (r.source == null || r.source.isBlank()) sourced = false;
                if (r.text == null && (Double.isNaN(r.value) || Double.isInfinite(r.value))) sourced = false;
            } else {
                if (r.reason == null || r.reason.length() < 20) reasoned = false;
                if (r.value != 0 || r.text != null) noZeroStandIn = false;
            }
        }
        failures += check("every measured value names the file, library call or sensor behind it", sourced);
        failures += check("every absent value carries a reason a person can read", reasoned);
        failures += check("an absent value never carries a number that could be mistaken for a reading", noZeroStandIn);

        // ---- what this machine really exposes, and what it does not
        failures += check("the processor is named from the machine", hub.get("cpu.name").measured);
        failures += check("memory total is measured", hub.get("ram.total").measured);
        failures += check("a graphics temperature is not invented on a machine without a graphics driver",
                !hub.get("gpu.temp").measured && hub.get("gpu.temp").reason.length() > 20);
        failures += check("frame rate is not invented without a frame source",
                !hub.get("fps.current").measured && hub.get("fps.current").reason.length() > 20);

        Thread.sleep(1200);
        List<Reading> second = hub.read();
        Reading load = null;
        for (Reading r : second) if (r.metric.equals("cpu.load.total")) load = r;
        failures += check("a rate appears on the second sample and says where it came from",
                load != null && load.measured && load.source.contains("OSHI"));
        boolean perCore = second.stream().anyMatch(r -> r.metric.startsWith("cpu.load.core.") && r.measured);
        failures += check("per-core load is measured once there are two samples", perCore);

        // ---- provider status is stated, not implied
        boolean statusesHonest = true;
        for (SensorHub.ProviderStatus s : hub.providers()) {
            if (!s.available && (s.reason == null || s.reason.length() < 10)) statusesHonest = false;
            if (s.describe == null || s.describe.isBlank()) statusesHonest = false;
        }
        failures += check("every source says what it reads, and why it cannot when it cannot", statusesHonest);
        failures += check("the absent sources are listed rather than dropped",
                hub.providers().size() >= 4);

        // ---- a new source is a class, not a change to a page
        SensorProvider fake = new SensorProvider() {
            @Override public String id() { return "fake"; }
            @Override public String describe() { return "a test source"; }
            @Override public boolean available() { return true; }
            @Override public String unavailableReason() { return ""; }
            @Override public List<Reading> read() {
                return List.of(Reading.measured("gpu.temp", 61, "C", "fake sensor"));
            }
        };
        SensorHub withFake = new SensorHub(List.of(fake));
        failures += check("a provider added at the edge answers its metric without touching the hub",
                withFake.get("gpu.temp").measured && withFake.get("gpu.temp").value == 61);
        failures += check("a metric no provider answers still comes back with its reason",
                !withFake.get("cpu.temp").measured && withFake.get("cpu.temp").reason.length() > 20);

        // ---- one broken source does not take the hub down
        SensorProvider broken = new SensorProvider() {
            @Override public String id() { return "broken"; }
            @Override public String describe() { return "a source that throws"; }
            @Override public boolean available() { return true; }
            @Override public String unavailableReason() { return ""; }
            @Override public List<Reading> read() { throw new IllegalStateException("the driver went away"); }
        };
        SensorProvider good = new SensorProvider() {
            @Override public String id() { return "good"; }
            @Override public String describe() { return "a working source"; }
            @Override public boolean available() { return true; }
            @Override public String unavailableReason() { return ""; }
            @Override public List<Reading> read() { return List.of(Reading.measured("ram.total", 1024, "B", "good source")); }
        };
        SensorHub mixed = new SensorHub(List.of(broken, good));
        List<Reading> mixedRead = mixed.read();
        failures += check("a source that fails does not hide the numbers another source measured",
                mixedRead.stream().anyMatch(r -> r.metric.equals("ram.total") && r.measured));
        failures += check("the rest of the catalogue is still answered when one source fails",
                mixedRead.size() >= Metric.catalogue().size());

        // ---- a narrow request reaches the source as a narrow request, so a source can skip work nobody asked for
        final List<java.util.Collection<String>> narrowed = new ArrayList<>();
        SensorProvider spy = new SensorProvider() {
            @Override public String id() { return "spy"; }
            @Override public String describe() { return "a source that records what it was asked for"; }
            @Override public boolean available() { return true; }
            @Override public String unavailableReason() { return ""; }
            @Override public List<Reading> read() {
                return List.of(Reading.measured("cpu.load.total", 12, "%", "spy"));
            }
            @Override public List<Reading> read(java.util.Collection<String> only) {
                narrowed.add(new ArrayList<>(only));
                return read();
            }
        };
        new SensorHub(List.of(spy)).readOnly(List.of("cpu.load.total"));
        failures += check("a request for one metric reaches the source as one metric, so it can skip the rest",
                narrowed.size() == 1 && narrowed.get(0).contains("cpu.load.total")
                        && narrowed.get(0).size() == 1);

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static int check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        return ok ? 0 : 1;
    }
}
