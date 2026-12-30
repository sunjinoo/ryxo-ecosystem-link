package com.dsx.sensors;

import com.dsx.i18n.T;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;
import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.PointerByReference;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Graphics numbers from IGCL, Intel's Graphics Control Library - the interface the Intel graphics driver installs
 * (ControlLib.dll / igcl_api.dll). Temperature and the resolved clock come from it, so an Intel machine gets real
 * numbers instead of the empty rows the hardware monitor leaves when it is not running.
 *
 * <p>The structures below are written from Intel's own published header (igcl_api.h in
 * intel/drivers.gpu.control-library), field for field and in the same order, including the size and version fields the
 * driver checks. That check is also the safety net: if a structure this build hands over does not match what the driver
 * expects, the driver refuses the call and the row says so, rather than a wrong number reaching the page.
 *
 * <p>Status: implemented, not verified. It has never run on a machine with an Intel graphics driver. What is checked on
 * a machine without one is that the library does not load and the provider says exactly that.
 */
public final class IglProvider implements SensorProvider {

    /** ctl_application_id_t: Data1, Data2, Data3, Data4[8]. */
    public static class ApplicationId extends Structure {
        public int Data1;
        public short Data2;
        public short Data3;
        public byte[] Data4 = new byte[8];
        @Override protected List<String> getFieldOrder() { return List.of("Data1", "Data2", "Data3", "Data4"); }
    }

    /** ctl_init_args_t. Size and Version are checked by the driver, so they are set to the header's own values. */
    public static class InitArgs extends Structure {
        public int Size;
        public byte Version;
        public int AppVersion;
        public int flags;
        public int SupportedVersion;
        public ApplicationId ApplicationUID = new ApplicationId();
        public InitArgs() { Size = size(); }
        @Override protected List<String> getFieldOrder() {
            return List.of("Size", "Version", "AppVersion", "flags", "SupportedVersion", "ApplicationUID");
        }
    }

    /** ctl_freq_state_t: size, version, then five doubles and the throttle flags. */
    public static class FreqState extends Structure {
        public int Size;
        public byte Version;
        public double currentVoltage;
        public double request;
        public double tdp;
        public double efficient;
        public double actual;
        public int throttleReasons;
        public FreqState() { Size = size(); }
        @Override protected List<String> getFieldOrder() {
            return List.of("Size", "Version", "currentVoltage", "request", "tdp", "efficient", "actual", "throttleReasons");
        }
    }

    private interface Ctl extends Library {
        int ctlInit(InitArgs args, PointerByReference api);
        int ctlClose(Pointer api);
        int ctlEnumerateDevices(Pointer api, IntByReference count, Pointer[] devices);
        int ctlEnumTemperatureSensors(Pointer device, IntByReference count, Pointer[] sensors);
        int ctlTemperatureGetState(Pointer sensor, double[] celsius);
        int ctlEnumFrequencyDomains(Pointer device, IntByReference count, Pointer[] domains);
        int ctlFrequencyGetState(Pointer domain, FreqState state);
    }

    private static final int CTL_IMPL_MAJOR = 1;
    private static final int CTL_IMPL_MINOR = 1;

    private Ctl ctl;
    private Pointer api;
    private Pointer device;
    private String failure = "";
    private boolean probed;

    @Override public String id() { return "igcl"; }

    @Override public String describe() { return "Intel IGCL"; }

    @Override public boolean applies() { return PlatformInfo.WINDOWS; }

    @Override public boolean available() {
        probe();
        return ctl != null && device != null;
    }

    @Override public String unavailableReason() {
        probe();
        return failure.isEmpty() ? T.t("No Intel graphics driver answered.") : failure;
    }

    private synchronized void probe() {
        if (probed) return;
        probed = true;
        if (!PlatformInfo.WINDOWS) { failure = T.t("IGCL is a Windows interface in this build."); return; }
        String[] names = {"ControlLib", "igcl_api", "igcl"};
        for (String name : names) {
            try {
                ctl = Native.load(name, Ctl.class);
                break;
            } catch (Throwable ignored) {
                ctl = null;
            }
        }
        if (ctl == null) {
            failure = T.t("The Intel graphics driver's library is not installed on this machine.");
            return;
        }
        try {
            InitArgs args = new InitArgs();
            args.Version = 0;
            args.AppVersion = (CTL_IMPL_MAJOR << 16) | (CTL_IMPL_MINOR & 0xffff);
            args.flags = 0;
            PointerByReference handle = new PointerByReference();
            int rc = ctl.ctlInit(args, handle);
            if (rc != 0 || handle.getValue() == null) {
                failure = T.t("The Intel graphics driver refused to open its interface.");
                ctl = null;
                return;
            }
            api = handle.getValue();
            IntByReference count = new IntByReference(0);
            if (ctl.ctlEnumerateDevices(api, count, null) != 0 || count.getValue() < 1) {
                failure = T.t("No Intel graphics card is present.");
                ctl = null;
                return;
            }
            Pointer[] devices = new Pointer[count.getValue()];
            IntByReference real = new IntByReference(count.getValue());
            if (ctl.ctlEnumerateDevices(api, real, devices) != 0 || devices.length < 1 || devices[0] == null) {
                failure = T.t("The Intel graphics driver listed no card this build can open.");
                ctl = null;
                return;
            }
            device = devices[0];
        } catch (Throwable t) {
            failure = T.t("The Intel graphics driver's interface could not be opened.");
            Log.warn("igcl: init failed: " + Log.describe(t));
            ctl = null;
        }
    }

    @Override public List<Reading> read() {
        probe();
        List<Reading> out = new ArrayList<>();
        if (ctl == null || device == null) return out;
        String src = "igcl";

        try {
            IntByReference count = new IntByReference(1);
            Pointer[] sensors = new Pointer[1];
            if (ctl.ctlEnumTemperatureSensors(device, count, sensors) == 0 && sensors[0] != null) {
                double[] celsius = new double[1];
                if (ctl.ctlTemperatureGetState(sensors[0], celsius) == 0 && plausible(celsius[0], -20, 150)) {
                    out.add(Reading.measured("gpu.temp", celsius[0], "C", src));
                }
            }
        } catch (Throwable t) {
            Log.warn("igcl: temperature read failed: " + Log.describe(t));
        }

        try {
            IntByReference count = new IntByReference(1);
            Pointer[] domains = new Pointer[1];
            if (ctl.ctlEnumFrequencyDomains(device, count, domains) == 0 && domains[0] != null) {
                FreqState state = new FreqState();
                state.Version = 0;
                if (ctl.ctlFrequencyGetState(domains[0], state) == 0 && plausible(state.actual, 100, 6000)) {
                    out.add(Reading.measured("gpu.clock", state.actual, "MHz", src));
                }
            }
        } catch (Throwable t) {
            Log.warn("igcl: frequency read failed: " + Log.describe(t));
        }

        return out;
    }

    /** True when a number could plausibly have come from a graphics card. Anything else is not passed on. */
    static boolean plausible(double value, double low, double high) {
        return !Double.isNaN(value) && value >= low && value <= high;
    }

    /** Kept for the self tests: the structures this build hands the driver, with the sizes the header states. */
    static String structureSizes() {
        InitArgs args = new InitArgs();
        FreqState freq = new FreqState();
        return "init=" + args.size() + " freq=" + freq.size();
    }
}
