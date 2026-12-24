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
    /** Set once the relaxed second attempt has been made, so the ladder can never run twice. */
    private volatile boolean relaxedTried;
    /** Whether the capture now running is the relaxed second attempt. */
    private volatile boolean relaxed;
    /** True only while the ladder is stopping one capture and starting the next: never a refusal, never a start. */
    private volatile boolean retrying;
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
        // The handover between the two rungs is not a refusal. Without this, the moment the ladder stops the first
        // PresentMon the process is gone with no frames, decide() reads that as REFUSED, and the tile blames privilege
        // for a retry we started ourselves - measured on 135: "run RYXO as administrator" while the ladder was mid-flight.
        if (retrying) return CaptureState.RUNNING_NO_FRAMES;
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
                // Keyed to the rung, not only to the state. Before the retry the honest sentence says one attempt has
                // produced nothing and that a second is being made - it does not promise the second will work, and it
                // does not claim two attempts when only one has happened. After the retry it reports both.
                // Both replaced a sentence that named a cause - Vulkan or OpenGL, or a program that had not presented -
                // and on a machine whose display cannot be tracked every clause of that was false while the program was
                // presenting through DXGI the whole time.
                return noFramesSentence(captureProcess, relaxedTried);
            case REFUSED:
                // Short enough to read in a card the width of a thumb. The instruction it used to carry belongs with
                // the retry button, not inside a reason: a reason says what happened, a control says what to do.
                return T.t("Windows refused PresentMon its system trace session.")
                        + (errorTail.length() == 0 ? "" : " " + T.fmt("PresentMon said: {0}", errorTail.toString().trim()));
            default:
                return stoppedDetail.isEmpty()
                        ? T.t("No frame capture is running. Frame rate is measured for a program named in a game "
                        + "profile, and none of them is running.")
                        : stoppedDetail;
        }
    }

    /**
     * The no-frames sentence, keyed to the rung the ladder is on. Before the retry it says one attempt has produced
     * nothing and that a second is being made, without promising the second will work; after the retry it reports both
     * attempts and their outcome. Neither names a cause that was not observed.
     */
    public static String noFramesSentence(String process, boolean relaxedTried) {
        if (!relaxedTried) {
            return T.fmt("PresentMon is capturing for {0} and has reported no frames yet. A second attempt follows "
                    + "with display and GPU tracking turned off.", process);
        }
        return T.fmt("PresentMon is running for {0} and has reported no frames yet. Two capture attempts were made, "
                + "the second with display and GPU tracking turned off, and neither produced a frame.", process);
    }

    /**
     * The argument list a capture starts with, and the relaxed one the ladder falls back to.
     *
     * <p>PresentMon 2.x follows a frame all the way to a display by default, and its own warning says display tracking
     * is required while GPU tracking is on. On a machine that cannot follow a frame to a display - software rendering,
     * a remote session, a virtual adapter - that default records nothing at all, which is indistinguishable from a
     * program that never presented. So the default is kept for machines where it works, and a capture that reports no
     * frames is retried once with both trackers off before the app says it saw no frames.
     */
    public static java.util.List<String> captureArgs(String processName, boolean relaxed) {
        java.util.List<String> a = new java.util.ArrayList<>();
        a.add("--process_name"); a.add(processName);
        a.add("--output_stdout"); a.add("--stop_existing_session"); a.add("--terminate_on_proc_exit");
        if (relaxed) { a.add("--no_track_display"); a.add("--no_track_gpu"); }
        return a;
    }

    /** How long a capture may report nothing before the ladder tries the relaxed arguments. */
    public static final long RELAX_AFTER_MS = 6000;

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
            ProcessBuilder pb = new ProcessBuilder(exe.toString());
            pb.command().addAll(captureArgs(processName, false));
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
            relaxedTried = false;
            relaxed = false;
            readStdout(p);
            readStderr(p);
            armLadder(exe, processName);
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

    /**
     * The second rung: if a capture has reported nothing after {@link #RELAX_AFTER_MS}, stop it and start the same
     * capture with display and GPU tracking off. One retry, once, and never a third attempt: after both the app says it
     * saw no frames and the sentence says what was tried.
     */
    private void armLadder(Path exe, String processName) {
        Thread t = new Thread(() -> {
            try {
                Thread.sleep(RELAX_AFTER_MS);
                Process p = capture;
                if (p == null || !p.isAlive() || relaxedTried || stats.sampleCount() > 0) return;
                relaxedTried = true;
                relaxed = true;
                retrying = true;
                try { p.destroy(); } catch (Exception ignored) { }
                Thread.sleep(300);
                ProcessBuilder pb = new ProcessBuilder(exe.toString());
                pb.command().addAll(captureArgs(processName, true));
                pb.redirectErrorStream(false);
                errorTail.setLength(0);
                Process p2 = pb.start();
                capture = p2;
                retrying = false;
                startedAtMs = System.currentTimeMillis();
                stopped = CaptureState.NOT_STARTED;
                readStdout(p2);
                readStderr(p2);
                Log.info("frame capture: no frames from the default capture, retried with display and GPU tracking off");
            } catch (Exception e) {
                retrying = false;
                Log.warn("the frame capture ladder ended: " + e.getMessage());
            }
        }, "ryxo-presentmon-ladder");
        t.setDaemon(true);
        t.start();
    }

    /** Whether the running capture is the relaxed second attempt. */
    public boolean relaxed() { return relaxed; }

    /** The CSV column the frame interval came from in the running capture, or null before the first row. */
    private volatile String timingColumn;

    /** Whether the ladder is between its two attempts. A caller must not start a capture while this is true. */
    public boolean retrying() { return retrying; }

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
        // Which column the timing came from, recorded once per capture and named in the log: the page says
        // "display timing" when it used the fallback, and the log carries the exact column for anyone checking.
        if (timingColumn == null) {
            String col = PresentMonCsv.timingColumn(header);
            if (col != null) {
                timingColumn = col;
                Log.info("frame capture: timing read from " + col + " for " + captureProcess);
            }
        }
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

    /** What the frame numbers were read from, as keys the page translates. PresentMon is a name and stays Latin. */
    public static final String SOURCE_KEY = "PresentMon";

    /** The same, when the capture carried no between-presents timing and the reader used the display change instead. */
    public static final String SOURCE_DISPLAY_TIMING_KEY = "PresentMon, display timing";

    /** Every source key this provider can put on a reading, so a census can check them without a capture running. */
    public static final String[] SOURCE_KEYS = {SOURCE_KEY, SOURCE_DISPLAY_TIMING_KEY};

    /** What to do when Windows refuses the trace session: a key the page translates, not a finished sentence. */
    public static final String WAY_OUT_KEY =
            "Run RYXO as administrator, or join the Performance Log Users group once and sign in again.";

    /** The metrics this provider answers, so an absent capture reports each of them with the same sentence. */
    private static final String[] FRAME_METRICS = {"fps.current", "fps.average", "frametime.average", "fps.low1", "gfx.api"};

    @Override public List<Reading> read() {
        List<Reading> out = new ArrayList<>();
        if (state() != CaptureState.READING) {
            String why = stateSentence();
            // A refused trace session is the one absence with something to do about it, so the way out travels with the
            // reading and the page puts it under the reason. The key is English here; the page translates it.
            boolean refused = state() == CaptureState.REFUSED;
            for (String id : FRAME_METRICS) {
                Metric m = Metric.describe(id);
                String unit = m == null ? "" : m.unit;
                out.add(refused
                        ? Reading.missingWithWayOut(id, unit, why, WAY_OUT_KEY)
                        : Reading.missing(id, unit, why));
            }
            return out;
        }
        Reading api = gfxApi();
        if (api != null) out.add(api);
        String src = "msBetweenDisplayChange".equals(timingColumn) ? SOURCE_DISPLAY_TIMING_KEY : SOURCE_KEY;
        out.add(Reading.measured("fps.current", stats.currentFps(), "fps", src));
        out.add(Reading.measured("fps.average", stats.averageFps(), "fps", src));
        out.add(Reading.measured("frametime.average", stats.averageFrameTimeMs(), "ms", src));
        if (stats.sampleCount() >= 20) {
            out.add(Reading.measured("fps.low1", stats.low1PercentFps(), "fps", src));
        }
        return out;
    }
}
