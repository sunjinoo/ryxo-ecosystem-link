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
 * <p>Status: implemented, not verified. There is no Windows machine with a game and no PresentMon here, so what has
 * been exercised is the absent path: with no PresentMon and no capture running, every frame metric says so. The CSV
 * reading and the 1% low arithmetic are covered by tests against recorded rows.
 */
public final class PresentMonProvider implements SensorProvider {

    private final FrameStats stats = new FrameStats(3600);
    private Process capture;
    private String captureProcess = "";
    private String lastFailure = "";
    /** The runtime and process id of the newest frame row, so gfx.api can name the API that presented it. */
    private volatile String lastRuntime;
    private volatile long lastProcessId;

    @Override public String id() { return "presentmon"; }

    @Override public String describe() { return "Frame rate and frame times from PresentMon, if it is installed"; }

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

    @Override public boolean available() {
        return PlatformInfo.WINDOWS && found() != null;
    }

    @Override public String unavailableReason() {
        if (!PlatformInfo.WINDOWS) return T.t("frame capture through PresentMon exists on Windows only");
        return T.t("PresentMon was not found beside the application or on the path, so frame rate is not measured");
    }

    public boolean capturing() { return capture != null && capture.isAlive(); }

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
            capture = pb.start();
            captureProcess = processName;
            stats.reset();
            lastRuntime = null;
            lastProcessId = 0;
            String headerLine = null;
            BufferedReader r = new BufferedReader(new InputStreamReader(capture.getInputStream(), StandardCharsets.UTF_8));
            Thread t = new Thread(() -> {
                try {
                    String line;
                    String header = null;
                    while ((line = r.readLine()) != null) {
                        if (PresentMonCsv.isHeader(line)) { header = line; continue; }
                        if (header == null) continue;
                        Double ms = PresentMonCsv.frameIntervalMs(header, line);
                        if (ms != null) stats.frame(ms);
                        String runtime = PresentMonCsv.presentRuntime(header, line);
                        if (runtime != null) lastRuntime = runtime;
                        long pid = PresentMonCsv.processId(header, line);
                        if (pid > 0) lastProcessId = pid;
                    }
                } catch (Exception e) {
                    lastFailure = T.fmt("the frame capture ended: {0}", String.valueOf(e.getMessage()));
                    Log.warn(lastFailure);
                }
            }, "ryxo-presentmon");
            t.setDaemon(true);
            t.start();
            return "";
        } catch (Exception e) {
            lastFailure = T.fmt("PresentMon could not be started: {0}", String.valueOf(e.getMessage()));
            capture = null;
            return lastFailure;
        }
    }

    public synchronized void stop() {
        if (capture != null) {
            capture.destroy();
            capture = null;
            captureProcess = "";
        }
        stats.reset();
    }

    public String captureProcess() { return captureProcess; }

    /**
     * The graphics API the captured process presents through, from PresentMon's own runtime column and refined by the
     * modules that process has loaded. A frame rate with no rows has no API either, and the hub then reports the
     * absence with its reason rather than this provider inventing one.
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

    @Override public List<Reading> read() {
        List<Reading> out = new ArrayList<>();
        if (!capturing() || stats.sampleCount() == 0) return out;
        Reading api = gfxApi();
        if (api != null) out.add(api);
        String src = "presentmon msBetweenPresents";
        out.add(Reading.measured("fps.current", stats.currentFps(), "fps", src));
        out.add(Reading.measured("fps.average", stats.averageFps(), "fps", src));
        out.add(Reading.measured("frametime.average", stats.averageFrameTimeMs(), "ms", src));
        if (stats.sampleCount() >= 20) {
            out.add(Reading.measured("fps.low1", stats.low1PercentFps(), "fps", src + ", slowest 1% of " + stats.sampleCount() + " frames"));
        }
        return out;
    }
}
