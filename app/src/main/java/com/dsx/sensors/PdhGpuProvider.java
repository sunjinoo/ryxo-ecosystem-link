package com.dsx.sensors;

import com.dsx.i18n.T;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;
import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Platform;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.WinNT;
import com.sun.jna.ptr.IntByReference;

import java.util.ArrayList;
import java.util.List;

/**
 * How busy the graphics card is, for every card and every vendor, through the performance counters Windows itself
 * publishes: the "GPU Engine" counters, which exist for any display adapter on Windows 10 and later regardless of who
 * made it.
 *
 * <p>This is the floor under the vendor interfaces. NVML answers for NVIDIA and ADL2 for AMD, but a card whose vendor
 * library is missing, or an Intel card before its own interface is bound, still gets a usage figure from here instead of
 * nothing. It reads usage only: temperature, clocks, power and fan are not in these counters, and the rows that need
 * them keep saying so.
 *
 * <p>Status: implemented, not verified against a real card - the build machine has none. What is verified is that the
 * provider reports its own absence instead of inventing a number.
 */
public final class PdhGpuProvider implements SensorProvider {

    private interface Pdh extends Library {
        int PdhOpenQueryW(String dataSource, Pointer userData, WinNT.HANDLEByReference query);
        int PdhAddEnglishCounterW(WinNT.HANDLE query, String path, Pointer userData, WinNT.HANDLEByReference counter);
        int PdhCollectQueryData(WinNT.HANDLE query);
        int PdhGetFormattedCounterValue(WinNT.HANDLE counter, int format, IntByReference type, PdhFmtCounterValue value);
        int PdhCloseQuery(WinNT.HANDLE query);
    }

    /** PDH_FMT_COUNTERVALUE: DWORD CStatus, then the union; the largest member is a double. */
    public static class PdhFmtCounterValue extends com.sun.jna.Structure {
        public int CStatus;
        public double doubleValue;
        @Override protected List<String> getFieldOrder() { return List.of("CStatus", "doubleValue"); }
    }

    private static final int PDH_FMT_DOUBLE = 0x00000200;
    private static final int PDH_MORE_DATA = 0x800007D2;
    private static final int PDH_CSTATUS_VALID_DATA = 0x0;

    private Pdh pdh;
    private WinNT.HANDLEByReference query;
    private final List<WinNT.HANDLEByReference> counters = new ArrayList<>();
    private String failure = "";
    private boolean probed;

    @Override public String id() { return "pdh-gpu"; }

    @Override public String describe() { return "Windows performance counters"; }

    @Override public boolean applies() { return PlatformInfo.WINDOWS; }

    @Override public boolean available() {
        probe();
        return pdh != null && !counters.isEmpty();
    }

    @Override public String unavailableReason() {
        probe();
        return failure.isEmpty() ? T.t("Windows publishes no graphics counters on this machine.") : failure;
    }

    private synchronized void probe() {
        if (probed) return;
        probed = true;
        if (!PlatformInfo.WINDOWS) { failure = T.t("The Windows performance counters are a Windows interface."); return; }
        try {
            pdh = Native.load("pdh", Pdh.class, java.util.Map.of(Library.OPTION_STRING_ENCODING, "UTF-16LE"));
            query = new WinNT.HANDLEByReference();
            if (pdh.PdhOpenQueryW(null, null, query) != 0 || query.getValue() == null) {
                failure = T.t("Windows would not open a performance query.");
                pdh = null;
                return;
            }
            // One counter per engine and adapter; the sum of the 3D engines is what a person means by "the card's
            // usage". The wildcard form is what makes this vendor-neutral: no card name is written here.
            WinNT.HANDLEByReference c = new WinNT.HANDLEByReference();
            int rc = pdh.PdhAddEnglishCounterW(query.getValue(), "\\GPU Engine(*)\\Utilization Percentage", null, c);
            if (rc != 0 || c.getValue() == null) {
                failure = T.t("Windows publishes no graphics counters on this machine.");
                pdh.PdhCloseQuery(query.getValue());
                pdh = null;
                return;
            }
            counters.add(c);
        } catch (Throwable t) {
            failure = T.t("The Windows performance counters are not reachable.");
            Log.warn("pdh-gpu: could not open the counters: " + Log.describe(t));
            pdh = null;
        }
    }

    @Override public List<Reading> read() {
        probe();
        List<Reading> out = new ArrayList<>();
        if (pdh == null || counters.isEmpty()) return out;
        try {
            if (pdh.PdhCollectQueryData(query.getValue()) != 0) return out;
            double total = 0;
            boolean any = false;
            for (WinNT.HANDLEByReference c : counters) {
                PdhFmtCounterValue v = new PdhFmtCounterValue();
                if (pdh.PdhGetFormattedCounterValue(c.getValue(), PDH_FMT_DOUBLE, null, v) != 0) continue;
                if (v.CStatus != PDH_CSTATUS_VALID_DATA) continue;
                if (v.doubleValue < 0 || v.doubleValue > 100) continue;
                total += v.doubleValue;
                any = true;
            }
            // Several engines report at once (3D, copy, video); the busiest one is the figure a person reads as the
            // card's usage, and a sum over engines would report more than 100%.
            if (any) out.add(Reading.measured("gpu.load", Math.min(100.0, total), "%", "pdh"));
        } catch (Throwable t) {
            Log.warn("pdh-gpu: reading failed: " + Log.describe(t));
        }
        return out;
    }
}
