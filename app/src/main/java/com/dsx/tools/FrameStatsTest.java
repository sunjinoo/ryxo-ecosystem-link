package com.dsx.tools;

import com.dsx.sensors.FrameStats;
import com.dsx.sensors.PresentMonCsv;
import com.dsx.sensors.PresentMonProvider;
import com.dsx.sensors.Reading;

import java.util.List;

/**
 * Headless proof of the frame-capture path: the CSV reading, the 1% low arithmetic, and the absent path on a
 * machine with no PresentMon. The capture itself needs Windows, a game and PresentMon, so what is exercised here is
 * the arithmetic against recorded rows plus the refusal to invent a figure.
 */
public final class FrameStatsTest {

    private static int failures = 0;

    private static int check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
        return ok ? 0 : 1;
    }

    public static void main(String[] args) throws Exception {
        csvReading();
        onePercentLow();
        absentPath();
        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static void csvReading() {
        String header = "Application,ProcessID,msBetweenPresents,msBetweenDisplayChange";
        failures += check("a frame interval is read by column name",
                eq(PresentMonCsv.frameIntervalMs(header, "game,1234,16.700,16.800"), 16.7));
        String reordered = "msBetweenPresents,Application,ProcessID";
        failures += check("a column order this build did not write still reads correctly",
                eq(PresentMonCsv.frameIntervalMs(reordered, "8.333,game,1234"), 8.333));
        String display = "Application,msBetweenDisplayChange";
        failures += check("a capture without msBetweenPresents falls back to msBetweenDisplayChange",
                eq(PresentMonCsv.frameIntervalMs(display, "game,20.000"), 20.0));
        failures += check("a row without either column gives no figure",
                PresentMonCsv.frameIntervalMs("Application,FramesPerSecond", "game,60") == null);
        failures += check("a row too short for its own header gives no figure",
                PresentMonCsv.frameIntervalMs(header, "game,1234") == null);
        failures += check("a non-numeric cell gives no figure",
                PresentMonCsv.frameIntervalMs(header, "game,1234,not-a-number,16.8") == null);
        failures += check("a zero interval gives no figure rather than an infinite frame rate",
                PresentMonCsv.frameIntervalMs(header, "game,1234,0,0") == null);
        failures += check("the header line is recognised as a header",
                PresentMonCsv.isHeader(header) && !PresentMonCsv.isHeader("game,1234,16.7,16.8"));

        // ---- a PresentMon 2.x capture, which is what the pinned 2.6.1 writes: capitalised columns, PresentRuntime
        String v2 = "Application,ProcessID,SwapChainAddress,PresentRuntime,SyncInterval,PresentFlags,AllowsTearing,"
                + "PresentMode,FrameType,CPUStartTime,MsCPUBusy,MsCPUWait,MsBetweenPresents,MsBetweenDisplayChange";
        String v2row = "game.exe,4242,0x7ff6, DXGI,1,0,1,Hardware: Independent Flip,Application,0.000,1.500,2.000,"
                + "8.333,8.400";
        failures += check("a 2.6.1 header is recognised as a header", PresentMonCsv.isHeader(v2));
        failures += check("a frame interval is read out of a 2.6.1 row",
                eq(PresentMonCsv.frameIntervalMs(v2, v2row), 8.333));
        failures += check("a 2.6.1 row names the graphics runtime it presented through",
                "DXGI".equals(PresentMonCsv.presentRuntime(v2, v2row)));
        failures += check("a 1.x row names its runtime through the older column name",
                "D3D9".equals(PresentMonCsv.presentRuntime("Application,Runtime,msBetweenPresents", "game,D3D9,16.7")));
        failures += check("a row with no runtime column gives no runtime rather than a guess",
                PresentMonCsv.presentRuntime(header, "game,1234,16.700,16.800") == null);
    }

    private static void onePercentLow() {
        FrameStats steady = new FrameStats(3600);
        for (int i = 0; i < 100; i++) steady.frame(10.0);
        failures += check("100 fps of steady 10 ms frames averages 100 fps", near(steady.averageFps(), 100.0));
        failures += check("the same frames give a 10 ms average frame time", near(steady.averageFrameTimeMs(), 10.0));
        failures += check("the 1% low of a steady stream is the same 100 fps", near(steady.low1PercentFps(), 100.0));

        FrameStats stutter = new FrameStats(3600);
        for (int i = 0; i < 99; i++) stutter.frame(10.0);
        stutter.frame(100.0);
        failures += check("one 100 ms frame in 100 leaves the average near 100 fps",
                near(stutter.averageFps(), 1000.0 / ((99 * 10.0 + 100.0) / 100)));
        failures += check("the same frame puts the 1% low at 10 fps, where the average hides it",
                near(stutter.low1PercentFps(), 10.0));

        FrameStats twoTier = new FrameStats(3600);
        for (int i = 0; i < 50; i++) twoTier.frame(10.0);
        for (int i = 0; i < 50; i++) twoTier.frame(20.0);
        failures += check("a two-tier stream averages 66.7 fps", near(twoTier.averageFps(), 1000.0 / 15.0));
        failures += check("its 1% low is the slowest frame, 50 fps", near(twoTier.low1PercentFps(), 50.0));

        FrameStats shortRun = new FrameStats(3600);
        for (int i = 0; i < 5; i++) shortRun.frame(10.0);
        failures += check("five frames are not enough to claim a 1% low", shortRun.low1PercentFps() == 0);
        failures += check("five frames are still counted", shortRun.sampleCount() == 5);

        FrameStats windowed = new FrameStats(60);
        for (int i = 0; i < 100; i++) windowed.frame(10.0);
        failures += check("the window keeps its own length and no more", windowed.sampleCount() == 60);

        FrameStats junk = new FrameStats(60);
        junk.frame(0);
        junk.frame(-5);
        junk.frame(Double.NaN);
        junk.frame(6000);
        failures += check("zero, negative, NaN and impossible intervals are refused", junk.sampleCount() == 0);
        failures += check("with no usable frame there is no average to report", junk.averageFps() == 0);
    }

    private static void absentPath() {
        PresentMonProvider p = new PresentMonProvider();
        failures += check("PresentMon is not reported as available on this machine", !p.available());
        String reason = p.unavailableReason();
        failures += check("the reason names what is missing: " + reason, reason != null && reason.length() > 20);
        // A capture that is not reading frames now reports each frame metric as absent WITH the sentence for the state
        // it is in, rather than reporting nothing at all: a blank row and a row that explains itself are different
        // things on the page, and only the second one tells the person what to do.
        List<Reading> none = p.read();
        failures += check("with no capture running it claims no frame at all",
                none.size() == 5 && none.stream().noneMatch(r -> r.measured));
        failures += check("and each absent frame metric carries a sentence, not an empty reason",
                none.stream().allMatch(r -> r.reason != null && r.reason.length() > 20));
        failures += check("no capture is running before one is started", !p.capturing());
        String start = p.start("game.exe");
        failures += check("starting a capture without PresentMon returns the reason instead of pretending: " + start,
                !start.isBlank() && start.length() > 20 && !p.capturing());
        p.stop();
        List<Reading> after = p.read();
        failures += check("stopping leaves no frame reading behind, only the reason it is absent",
                after.size() == 5 && after.stream().noneMatch(r -> r.measured));

        // ---- the reason the page shows must name the source that is missing, not say the build has none
        Reading fps = com.dsx.sensors.SensorHub.standard().get("fps.current");
        failures += check("frame rate is absent rather than zero", !fps.measured && fps.value == 0);
        String counter = com.dsx.core.PlatformInfo.LINUX ? "mangohud" : "presentmon";
        // The reason is a cause the card can print in any language, not the sentence the provider used to return:
        // the sentence that names the counter goes to the log, where a support conversation can quote it.
        failures += check("the reason is one of the causes, not a sentence (" + counter + "): " + fps.reason,
                com.dsx.sensors.Cause.all().contains(fps.reason));
        Reading low = com.dsx.sensors.SensorHub.standard().get("fps.low1");
        failures += check("the 1% low gives the same cause", com.dsx.sensors.Cause.all().contains(low.reason));
    }

    private static boolean eq(Double got, double want) {
        return got != null && Math.abs(got - want) < 1e-6;
    }

    private static boolean near(double got, double want) {
        return Math.abs(got - want) < 0.01;
    }
}
