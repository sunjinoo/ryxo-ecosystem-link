package com.dsx.sensors;

import com.dsx.i18n.T;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;
import com.sun.jna.Callback;
import com.sun.jna.Library;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;

import java.util.ArrayList;
import java.util.List;

/**
 * Graphics numbers from ADL2, the interface the AMD display driver installs (atiadlxx.dll on Windows). It is AMD's own
 * documented C interface, so nothing is redistributed and no vendor tool is needed: if the driver is not there the
 * library does not load and this provider says so.
 *
 * <p>Every value is checked against a range a graphics card could plausibly report before it is passed on. A binding
 * that is wrong about a unit or a structure must fail visibly - the row says it could not be read - rather than put a
 * plausible wrong temperature on the page. That matters here more than anywhere: none of this has been run against an
 * AMD card, so the checks are what stands between an untested call and a number somebody believes.
 *
 * <p>Status: implemented, not verified against an AMD card. On a machine with no AMD driver the library does not load
 * and the provider reports exactly that.
 */
public final class AdlProvider implements SensorProvider {

    private interface Malloc extends Callback {
        Pointer invoke(int size);
    }

    private interface Adl extends Library {
        int ADL2_Main_Control_Create(Malloc callback, int enumConnectedAdapters, Pointer[] context);
        int ADL2_Main_Control_Destroy(Pointer context);
        int ADL2_Adapter_NumberOfAdapters_Get(Pointer context, int[] count);
        int ADL2_Adapter_Active_Get(Pointer context, int adapter, int[] active);
        int ADL2_Overdrive6_Temperature_Get(Pointer context, int adapter, int[] celsius);
        int ADL2_Overdrive6_EngineClock_Get(Pointer context, int adapter, int[] tenKhz);
        int ADL2_Overdrive6_MemoryClock_Get(Pointer context, int adapter, int[] tenKhz);
        int ADL2_Overdrive6_CurrentPower_Get(Pointer context, int adapter, int[] power);
        int ADL2_Overdrive6_FanSpeed_Get(Pointer context, int adapter, FanSpeed speed);
    }

    /** ADLFanSpeedValue: iSize, iSpeedType, iFanSpeed, iFlags. */
    public static class FanSpeed extends com.sun.jna.Structure {
        public int iSize = size();
        public int iSpeedType;
        public int iFanSpeed;
        public int iFlags;
        @Override protected List<String> getFieldOrder() { return List.of("iSize", "iSpeedType", "iFanSpeed", "iFlags"); }
    }

    private static final int ADL_OK = 0;
    /** ADL_DL_FANCTRL_SPEED_TYPE_RPM and _PERCENT. */
    private static final int SPEED_RPM = 1;
    private static final int SPEED_PERCENT = 2;

    private Adl adl;
    private Pointer context;
    private int adapter = -1;
    private String failure = "";
    private boolean probed;
    /** The blocks handed to ADL's allocator have to outlive the call that asked for them. */
    private final List<Memory> allocated = new ArrayList<>();

    @Override public String id() { return "adl"; }

    @Override public String describe() { return "AMD ADL2"; }

    /** ADL is a Windows interface in this build: the Linux equivalent is a different library with a different shape. */
    @Override public boolean applies() { return PlatformInfo.WINDOWS; }

    @Override public boolean available() {
        probe();
        return adl != null && adapter >= 0;
    }

    @Override public String unavailableReason() {
        probe();
        return failure.isEmpty() ? T.t("No AMD display driver answered.") : failure;
    }

    private synchronized void probe() {
        if (probed) return;
        probed = true;
        if (!PlatformInfo.WINDOWS) { failure = T.t("ADL2 is a Windows interface in this build."); return; }
        try {
            adl = Native.load("atiadlxx", Adl.class);
            Malloc malloc = size -> {
                Memory m = new Memory(Math.max(4, size));
                allocated.add(m);
                return m;
            };
            Pointer[] ctx = new Pointer[1];
            int rc = adl.ADL2_Main_Control_Create(malloc, 1, ctx);
            if (rc != ADL_OK || ctx[0] == null) {
                failure = T.t("The AMD display driver refused to open its interface.");
                adl = null;
                return;
            }
            context = ctx[0];
            int[] count = new int[1];
            if (adl.ADL2_Adapter_NumberOfAdapters_Get(context, count) != ADL_OK || count[0] < 1) {
                failure = T.t("No AMD card is present.");
                adl = null;
                return;
            }
            for (int i = 0; i < count[0]; i++) {
                int[] active = new int[1];
                if (adl.ADL2_Adapter_Active_Get(context, i, active) == ADL_OK && active[0] == 1) { adapter = i; break; }
            }
            if (adapter < 0) {
                failure = T.t("No AMD card is active on this machine.");
                adl = null;
            }
        } catch (Throwable t) {
            failure = T.t("The AMD display driver's interface is not installed on this machine.");
            Log.warn("adl: the library did not load: " + Log.describe(t));
            adl = null;
        }
    }

    /** True when a number could plausibly have come from a graphics card. Anything else is not passed on. */
    static boolean plausible(double value, double low, double high) {
        return !Double.isNaN(value) && value >= low && value <= high;
    }

    @Override public List<Reading> read() {
        probe();
        List<Reading> out = new ArrayList<>();
        if (adl == null || adapter < 0) return out;
        String src = "adl2";

        try {
            int[] c = new int[1];
            if (adl.ADL2_Overdrive6_Temperature_Get(context, adapter, c) == ADL_OK && plausible(c[0], -20, 150)) {
                out.add(Reading.measured("gpu.temp", c[0], "C", src));
            }
        } catch (Throwable ignored) { }

        try {
            int[] c = new int[1];
            // ADL reports these clocks in units of 10 kHz, so 200000 is 2000 MHz.
            if (adl.ADL2_Overdrive6_EngineClock_Get(context, adapter, c) == ADL_OK && plausible(c[0] / 100.0, 100, 6000)) {
                out.add(Reading.measured("gpu.clock", c[0] / 100.0, "MHz", src));
            }
        } catch (Throwable ignored) { }

        try {
            int[] c = new int[1];
            if (adl.ADL2_Overdrive6_MemoryClock_Get(context, adapter, c) == ADL_OK && plausible(c[0] / 100.0, 100, 12000)) {
                out.add(Reading.measured("gpu.mem.clock", c[0] / 100.0, "MHz", src));
            }
        } catch (Throwable ignored) { }

        try {
            int[] p = new int[1];
            // ADL's overdrive power is in units of 1/8 W; the range check catches a driver that means something else.
            if (adl.ADL2_Overdrive6_CurrentPower_Get(context, adapter, p) == ADL_OK && plausible(p[0] / 8.0, 0, 1500)) {
                out.add(Reading.measured("gpu.power", p[0] / 8.0, "W", src));
            }
        } catch (Throwable ignored) { }

        try {
            FanSpeed rpm = new FanSpeed();
            rpm.iSpeedType = SPEED_RPM;
            if (adl.ADL2_Overdrive6_FanSpeed_Get(context, adapter, rpm) == ADL_OK && plausible(rpm.iFanSpeed, 1, 20000)) {
                out.add(Reading.measured("gpu.fan.rpm", rpm.iFanSpeed, "RPM", src));
            }
        } catch (Throwable ignored) { }

        try {
            FanSpeed pct = new FanSpeed();
            pct.iSpeedType = SPEED_PERCENT;
            if (adl.ADL2_Overdrive6_FanSpeed_Get(context, adapter, pct) == ADL_OK && plausible(pct.iFanSpeed, 0, 100)) {
                out.add(Reading.measured("gpu.fan", pct.iFanSpeed, "%", src));
            }
        } catch (Throwable ignored) { }

        return out;
    }
}
