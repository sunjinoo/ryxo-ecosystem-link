package com.dsx.sensors;

import com.dsx.i18n.T;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Frame rate, frame times and 1% low from PresentMon, Intel's MIT-licensed frame capture tool. PresentMon traces
 * presentation through the operating system, so the game is not touched: no injection, no hooking.
 *
 * <p>It has four states and says which one it is in, because a frame rate that is absent for four different reasons
 * must not read the same in all four. Nothing started means nobody asked for a capture; refused means PresentMon
 * started and Windows would not let it open a trace session; running with no frames means it is listening and the
 * program has presented nothing it can see, which is what a Vulkan or OpenGL program does because PresentMon traces
 * Direct3D only; reading means rows are arriving. The first three are reported as UNAVAILABLE with their own
 * sentence, never as a zero and never as a bare dash.
 */
public final class PresentMonProvider implements SensorProvider {

    /** The four things a frame capture can be doing. */
    public enum CaptureState { NOT_STARTED, REFUSED, RUNNING_NO_FRAMES, READING }

    private final FrameStats stats = new FrameStats(3600);
    private volatile Process capture;
    private volatile String captureProcess = "";
    private volatile String lastFailure = "";
    /** The runtime and process id of the newest frame row, so gfx.api can name the API that presented it. */
    private volatile String lastRuntime;
    private volatile long lastProcessId;
    private volatile CaptureState stopped = CaptureState.NOT_STARTED;
    private volatile String stoppedDetail = "";
    private volatile long startedAtMs;
    private volatile int exitCode = Integer.MIN_VALUE;
    private volatile boolean elevated;
    private final StringBuilder errorTail = new StringBuilder();

    @Override public String id() { return "presentmon"; }

    @Override public String describe() { return "PresentMon"; }

    /** Where a PresentMon executable would be looked for: beside the application, then on the path. */
    public static List<Path> searchPaths() {
        List<Path> out = new ArrayList<>();
        try {
            Path self = Path.of(PresentMonProvider.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path dir = Files.isDirectory(self) ? self : self.getParent();
            if (dir != null) {
                out.add(dir.resolve("PresentMon.exe"));
                out.add(dir.resolve("tools").resolve("PresentMon.exe"));
            }
        } catch (Exception ignored) {
            // running from somewhere without a resolvable location: the path is then the only place left
        }
        String path = System.getenv("PATH");
        if (path != null) for (String p : path.split(java.io.File.pathSeparator)) {
            if (!p.isBlank()) out.add(Path.of(p).resolve("PresentMon.exe"));
        }
        return out;
    }

    public static Path found() {
        for (Path p : searchPaths()) if (Files.isRegularFile(p)) return p;
        return null;
    }

    /** This source is a Windows interface: on any other platform it was never an option, so it is not asked. */
    @Override public boolean applies() { return PlatformInfo.WINDOWS; }

    @Override public boolean available() {
        return PlatformInfo.WINDOWS && found() != null;
    }

    @Override public String unavailableReason() {
        if (!PlatformInfo.WINDOWS) return Cause.of(Cause.NO_SENSOR, "this system has no PresentMon frame capture");
        return T.t("PresentMon was not found beside the application or on the path, so frame rate is not measured");
    }

    public boolean capturing() {
        Process p = capture;
        return p != null && p.isAlive();
    }

    /** Which of the four states the capture is in right now. */
    public CaptureState state() {
        Process p = capture;
        boolean alive = p != null && p.isAlive();
        if (p != null && !alive) {
            try { exitCode = p.exitValue(); } catch (Exception ignored) { }
        }
        return decide(p != null, alive, stats.sampleCount(), stopped);
    }

    /**
     * The state, from the four facts that decide it.
     *
     * <p>One function so the rule can be checked on a machine that has no PresentMon: the combination that matters is a
     * process that has gone with no frames, which is a refusal and must never be reported as a capture that is running.
     */
    public static CaptureState decide(boolean hasProcess, boolean alive, int frames, CaptureState stopped) {
        if (!hasProcess) return stopped == null ? CaptureState.NOT_STARTED : stopped;
        if (frames > 0) return CaptureState.READING;
        return alive ? CaptureState.RUNNING_NO_FRAMES : CaptureState.REFUSED;
    }

    /** The program being captured, or empty. */
    public String captureProcess() { return captureProcess; }

    /** Whether the running capture was started with administrator rights. */
    public boolean elevated() { return elevated; }

    /**
     * What is happening, in one sentence a person can act on. Empty only when frames are arriving, because then there
     * is nothing to explain.
     */
    public String stateSentence() {
        return sentenceFor(state());
    }

    /** The sentence for one state. Empty only for READING, where the frame readings themselves are the answer. */
    public String sentenceFor(CaptureState s) {
        switch (s) {
            case READING:
                return "";
            case RUNNING_NO_FRAMES:
                return T.fmt("PresentMon is running for {0} and has reported no frames yet. A program presenting "
                        + "through Vulkan or OpenGL produces no rows at all, because PresentMon traces Direct3D only; "
                        + "otherwise it has not presented a frame since the capture started.", captureProcess);
            case REFUSED:
                return T.t("PresentMon started and stopped before it reported a frame. It needs a system trace "
                        + "session, and Windows refuses that without privilege: run RYXO as administrator now, or "
                        + "join the Performance Log Users group once and sign in again.")
                        + (errorTail.length() == 0 ? "" : " " + T.fmt("PresentMon said: {0}", errorTail.toString().trim()));
            default:
                return stoppedDetail.isEmpty()
                        ? T.t("No frame capture is running. Frame rate is measured for a program named in a game "
                        + "profile, and none of them is running.")
                        : stoppedDetail;
        }
    }

    /**
     * Starts a capture for one process. PresentMon writes one row per presented frame; the rows are folded into the
     * statistics as they arrive. Returns empty on success, or the reason it could not start.
     */
    public synchronized String start(String processName) {
        if (capturing()) return "";
        Path exe = found();
        if (exe == null) return unavailableReason();
        if (processName == null || processName.isBlank()) return T.t("no game process was named, so there is nothing to capture");
        try {
            ProcessBuilder pb = new ProcessBuilder(exe.toString(),
                    "--process_name", processName,
                    "--output_stdout", "--stop_existing_session", "--terminate_on_proc_exit");
            pb.redirectErrorStream(false);
            errorTail.setLength(0);
            exitCode = Integer.MIN_VALUE;
            elevated = false;
            Process p = pb.start();
            capture = p;
            captureProcess = processName;
            startedAtMs = System.currentTimeMillis();
            stopped = CaptureState.NOT_STARTED;
            stoppedDetail = "";
            stats.reset();
            lastRuntime = null;
            lastProcessId = 0;
            readStdout(p);
            readStderr(p);
            return "";
        } catch (Exception e) {
            lastFailure = T.fmt("PresentMon could not be started: {0}", String.valueOf(e.getMessage()));
            capture = null;
            stopped = CaptureState.REFUSED;
            stoppedDetail = lastFailure;
            return lastFailure;
        }
    }

    /**
     * Starts the same capture with administrator rights, because the trace session was refused. This is the one place
     * the app asks for privilege, it is asked once, and it is asked by the person pressing the button: nothing here
     * elevates on its own, and the normal start never carries PresentMon's own restart flag.
     *
     * <p>An elevated child cannot hand its output to a normal-privilege parent, so this path has PresentMon write a CSV
     * file and the reader tails that file. Same reader, same rows, one mechanism.
     */
    public synchronized String startElevated(String processName) {
        if (!PlatformInfo.WINDOWS) return T.t("running a capture as administrator is a Windows step");
        if (capturing()) return "";
        Path exe = found();
        if (exe == null) return unavailableReason();
        if (processName == null || processName.isBlank()) return T.t("no game process was named, so there is nothing to capture");
        try {
            Path csv = Files.createTempFile("ryxo-presentmon-", ".csv");
            String params = "--process_name " + processName
                    + " --output_file \"" + csv.toAbsolutePath() + "\""
                    + " --stop_existing_session --terminate_on_proc_exit";
            com.sun.jna.platform.win32.WinDef.INT_PTR rc = com.sun.jna.platform.win32.Shell32.INSTANCE.ShellExecute(
                    null, "runas", exe.toAbsolutePath().toString(), params,
                    exe.toAbsolutePath().getParent() == null ? null : exe.toAbsolutePath().getParent().toString(), 1);
            if (rc == null || rc.intValue() <= 32) {
                stopped = CaptureState.REFUSED;
                stoppedDetail = T.fmt("Windows did not start PresentMon as administrator ({0}). The capture is still "
                        + "refused; the other way out is to join the Performance Log Users group once and sign in again.",
                        rc == null ? "no answer" : String.valueOf(rc.intValue()));
                return stoppedDetail;
            }
            errorTail.setLength(0);
            exitCode = Integer.MIN_VALUE;
            elevated = true;
            captureProcess = processName;
            startedAtMs = System.currentTimeMillis();
            stopped = CaptureState.NOT_STARTED;
            stoppedDetail = "";
            stats.reset();
            lastRuntime = null;
            lastProcessId = 0;
            capture = null;
            tailCsv(csv, processName);
            return "";
        } catch (Exception e) {
            stopped = CaptureState.REFUSED;
            stoppedDetail = T.fmt("PresentMon could not be started as administrator: {0}", String.valueOf(e.getMessage()));
            return stoppedDetail;
        }
    }

    public synchronized void stop() {
        Process p = capture;
        if (p != null) p.destroy();
        capture = null;
        captureProcess = "";
        elevated = false;
        stats.reset();
        stopped = CaptureState.NOT_STARTED;
        stoppedDetail = "";
    }

    private void readStdout(Process p) {
        Thread t = new Thread(() -> {
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                String header = null;
                while ((line = r.readLine()) != null) {
                    if (PresentMonCsv.isHeader(line)) { header = line; continue; }
                    if (header == null) continue;
                    frame(header, line);
                }
            } catch (Exception e) {
                lastFailure = T.fmt("the frame capture ended: {0}", String.valueOf(e.getMessage()));
                Log.warn(lastFailure);
            }
        }, "ryxo-presentmon");
        t.setDaemon(true);
        t.start();
    }

    private void readStderr(Process p) {
        Thread t = new Thread(() -> {
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getErrorStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    if (line.isBlank()) continue;
                    synchronized (errorTail) {
                        if (errorTail.length() > 400) errorTail.setLength(0);
                        if (errorTail.length() > 0) errorTail.append(' ');
                        errorTail.append(line.trim());
                    }
                }
            } catch (Exception ignored) {
                // the capture is gone; its state sentence carries the reason
            }
        }, "ryxo-presentmon-err");
        t.setDaemon(true);
        t.start();
    }

    /** Reads a CSV file PresentMon writes, for the elevated path where its output cannot come back through a pipe. */
    private void tailCsv(Path csv, String processName) {
        Thread t = new Thread(() -> {
            try {
                long position = 0;
                String header = null;
                while (true) {
                    if (!Files.exists(csv)) {
                        Thread.sleep(200);
                        continue;
                    }
                    List<String> lines = Files.readAllLines(csv, StandardCharsets.UTF_8);
                    if (header == null) {
                        for (String line : lines) {
                            if (PresentMonCsv.isHeader(line)) { header = line; break; }
                        }
                    }
                    if (header != null) {
                        for (int i = (int) position; i < lines.size(); i++) {
                            String line = lines.get(i);
                            if (line.isBlank() || PresentMonCsv.isHeader(line)) continue;
                            frame(header, line);
                        }
                        position = lines.size();
                    }
                    if (!elevated) return;
                    Thread.sleep(250);
                }
            } catch (Exception e) {
                Log.warn("the elevated frame capture ended: " + e.getMessage());
            }
        }, "ryxo-presentmon-file");
        t.setDaemon(true);
        t.start();
    }

    private void frame(String header, String line) {
        Double ms = PresentMonCsv.frameIntervalMs(header, line);
        if (ms != null) stats.frame(ms);
        String runtime = PresentMonCsv.presentRuntime(header, line);
        if (runtime != null) lastRuntime = runtime;
        long pid = PresentMonCsv.processId(header, line);
        if (pid > 0) lastProcessId = pid;
    }

    /**
     * The graphics API the captured process presents through, from PresentMon's own runtime column and refined by the
     * modules that process has loaded. No rows means no API, and the state sentence says why.
     */
    private Reading gfxApi() {
        String fromPresentMon = GfxApi.fromPresentRuntime(lastRuntime);
        java.util.Set<String> modules = lastProcessId > 0
                ? WindowsProcessModules.loadedModules(lastProcessId) : java.util.Set.of();
        String fromModules = GfxApi.fromModules(modules);
        String value = GfxApi.reconcile(fromPresentMon, fromModules);
        if (value == null) return null;
        return Reading.measuredText("gfx.api", value, GfxApi.source(fromPresentMon, fromModules));
    }

    /** The metrics this provider answers, so an absent capture reports each of them with the same sentence. */
    private static final String[] FRAME_METRICS = {"fps.current", "fps.average", "frametime.average", "fps.low1", "gfx.api"};

    @Override public List<Reading> read() {
        List<Reading> out = new ArrayList<>();
        if (state() != CaptureState.READING) {
            String why = stateSentence();
            for (String id : FRAME_METRICS) {
                Metric m = Metric.describe(id);
                out.add(Reading.missing(id, m == null ? "" : m.unit, why));
            }
            return out;
        }
        Reading api = gfxApi();
        if (api != null) out.add(api);
        String src = "presentmon msBetweenPresents";
        out.add(Reading.measured("fps.current", stats.currentFps(), "fps", src));
        out.add(Reading.measured("fps.average", stats.averageFps(), "fps", src));
        out.add(Reading.measured("frametime.average", stats.averageFrameTimeMs(), "ms", src));
        if (stats.sampleCount() >= 20) {
            out.add(Reading.measured("fps.low1", stats.low1PercentFps(), "fps", src));
        }
        return out;
    }
}
