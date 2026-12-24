package com.dsx.hwmon;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;
import com.dsx.i18n.T;
import com.dsx.sensors.PresentMonProvider;
import com.dsx.sensors.SensorHub;

import java.util.List;
import java.util.Locale;

/**
 * Starts and stops the frame capture for the game the person is actually playing.
 *
 * <p>Most games are started from Steam, a desktop shortcut or a launcher, not from inside this application, so the
 * capture cannot wait for a launch this app performs. It watches instead: a game profile names the executable, and when
 * that program appears the capture starts for it, and when it goes the capture stops. That covers a game started any
 * way at all, as long as the person has a profile for it.
 *
 * <p>It never retries on its own after Windows refuses the trace session. A refused capture stays refused, with the
 * sentence that says why and both ways out, until the program exits or the person presses the retry button. A loop of
 * one refusal a second would fill the log and tell nobody anything.
 */
public final class FrameCapture {

    private final SensorHub hub;
    private final MonitorStore store;
    private final oshi.SystemInfo si = new oshi.SystemInfo();
    private volatile String refusedFor = "";
    private volatile int ticks;

    public FrameCapture(SensorHub hub, MonitorStore store) {
        this.hub = hub;
        this.store = store;
    }

    /** The provider, or null on a build or a machine with no frame source. */
    private PresentMonProvider presentMon() { return hub == null ? null : hub.presentMon(); }

    /** What one tick decides to do. */
    public enum Action { NOTHING, START, STOP }

    /**
     * The decision one tick makes, from what is running and what is being captured.
     *
     * <p>Kept apart from the tick itself so the rule can be checked without a game, a PresentMon or Windows: a program
     * that has gone must stop its capture rather than leave one reading a dead process, and a capture Windows refused
     * must not be asked again on its own, because a refusal a second fills the log and tells nobody anything.
     */
    public static Action decide(String running, boolean capturing, String captured, boolean refusedForRunning) {
        String now = GameMonitorProfile.normalise(running == null ? "" : running);
        if (capturing) {
            if (now.isEmpty()) return Action.STOP;
            return now.equals(GameMonitorProfile.normalise(captured == null ? "" : captured))
                    ? Action.NOTHING : Action.STOP;
        }
        if (now.isEmpty() || refusedForRunning) return Action.NOTHING;
        return Action.START;
    }

    /** One tick: start a capture when a profiled program appears, stop it when that program goes. */
    public synchronized void tick() {
        PresentMonProvider pm = presentMon();
        if (pm == null || !PlatformInfo.WINDOWS) return;
        // The ladder stops one capture to start another. A tick that lands in that gap sees a program running and no
        // capture, and used to start a third - which is how 135 ended up starting PresentMon every six seconds for as
        // long as a profiled program ran.
        if (pm.retrying()) return;
        ticks++;
        String running = profiledProcessRunning();
        String captured = pm.capturing() ? pm.captureProcess() : "";
        boolean refusedForThis = !running.isEmpty()
                && pm.state() == PresentMonProvider.CaptureState.REFUSED
                && GameMonitorProfile.normalise(running).equals(GameMonitorProfile.normalise(refusedFor));
        switch (decide(running, pm.capturing(), captured, refusedForThis)) {
            case STOP:
                Log.info("frame capture stopped: " + captured + " is no longer running");
                pm.stop();
                refusedFor = "";
                return;
            case START:
                String why = pm.start(running);
                if (why.isEmpty()) {
                    refusedFor = "";
                    Log.info("frame capture started for " + running);
                } else {
                    refusedFor = running;
                    Log.warn("frame capture refused for " + running + ": " + why);
                }
                return;
            case NOTHING:
            default:
                if (running.isEmpty()) refusedFor = "";
                return;
        }
    }

    /** Asks for the elevated retry, for the person who pressed the button. */
    public synchronized String retryAsAdministrator() {
        PresentMonProvider pm = presentMon();
        if (pm == null) return T.t("this build has no frame source to start");
        String running = profiledProcessRunning();
        if (running.isEmpty()) running = pm.captureProcess();
        if (running == null || running.isBlank()) {
            return T.t("no program named in a game profile is running, so there is nothing to capture");
        }
        String why = pm.startElevated(running);
        if (why.isEmpty()) {
            refusedFor = "";
            Log.info("frame capture started for " + running + " with administrator rights");
        }
        return why;
    }

    /** What is being captured right now, in one sentence, for the page to print. */
    public String describe() {
        // The platform first: a Linux machine has no capture to describe whatever the build carries, and a sentence
        // about game profiles there would describe something that can never happen.
        if (!PlatformInfo.WINDOWS) {
            // What was observed, not which system this is: the sentence used to name another platform and the tool,
            // and a sentence that names a platform is a claim about the machine it is printed on.
            return T.t("Nothing is captured on this machine: the frame capture this build uses is not available here.");
        }
        PresentMonProvider pm = presentMon();
        if (pm == null) return T.t("No frame source is available in this build, so frame rate cannot be measured.");
        if (pm.state() == PresentMonProvider.CaptureState.READING) {
            return T.fmt("Capturing frames for {0}{1}.", pm.captureProcess(),
                    pm.elevated() ? T.t(" with administrator rights") : "");
        }
        return pm.stateSentence();
    }

    /** True when the page should offer the elevated retry. */
    public boolean canRetryAsAdministrator() {
        PresentMonProvider pm = presentMon();
        return PlatformInfo.WINDOWS && pm != null && pm.state() == PresentMonProvider.CaptureState.REFUSED;
    }

    /** The first running process whose executable a game profile names, or empty. */
    private String profiledProcessRunning() {
        List<GameMonitorProfile> profiles = store == null ? List.of() : store.profiles();
        if (profiles.isEmpty()) return "";
        List<String> wanted = new java.util.ArrayList<>();
        for (GameMonitorProfile p : profiles) {
            if (p != null && p.enabled && p.exe != null && !p.exe.isBlank()) wanted.add(p.exe);
        }
        if (wanted.isEmpty()) return "";
        try {
            for (oshi.software.os.OSProcess proc : si.getOperatingSystem().getProcesses()) {
                String name = GameMonitorProfile.normalise(proc.getName());
                if (name.isEmpty()) continue;
                for (String w : wanted) {
                    if (GameMonitorProfile.normalise(w).equals(name)) return proc.getName().toLowerCase(Locale.ROOT);
                }
            }
        } catch (Throwable t) {
            Log.warn("could not list processes to find a game to capture: " + t.getMessage());
        }
        return "";
    }
}
