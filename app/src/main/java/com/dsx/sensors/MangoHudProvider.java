package com.dsx.sensors;

import com.dsx.i18n.T;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;

import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Frame rate on Linux, read from the per-frame log MangoHud writes while a game runs.
 *
 * <p>MangoHud sits in the game's own graphics stack, so the numbers here are frames the game actually presented, not
 * a guess from the desktop's refresh rate. RYXO arms it when it launches a game from the library (see
 * {@link #newLogFile(String)}), which is the only way it can see a frame without injecting into the game's process.
 *
 * <p>Where the log is absent the provider says so and names what it looked for. It never reports a frame rate it did
 * not read: on a machine with no MangoHud, every frame metric comes back unmeasured with the reason attached.
 */
public final class MangoHudProvider implements SensorProvider {

    /** How recently the log must have been written for a game to count as running now. */
    private static final long LIVE_WINDOW_MS = 20_000L;
    /** Rows kept for the average and the 1% low: the last few seconds of frames. */
    private static final int WINDOW_ROWS = 240;
    /** The last rows used for the current figure, so one slow frame does not make the reading jump. */
    private static final int CURRENT_ROWS = 15;

    @Override public String id() { return "mangohud"; }

    @Override public String describe() {
        return "MangoHud";
    }

    /** Where frame logs live: a property for tests, otherwise the user's own data directory. */
    public static Path directory() {
        String override = com.dsx.core.BuildFlags.testProperty("ryxo.fps.dir", "");
        if (!override.isBlank()) return Path.of(override);
        return Path.of(System.getProperty("user.home", "."), ".local", "share", "ryxo", "fps");
    }

    /** The log file a launch will write into, created so MangoHud has a place to put it. */
    public static Path newLogFile(String gameName) throws java.io.IOException {
        Path dir = directory();
        Files.createDirectories(dir);
        String base = (gameName == null ? "game" : gameName).toLowerCase(java.util.Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        if (base.isBlank()) base = "game";
        String name = base + "-" + System.currentTimeMillis() + ".csv";
        Path log = dir.resolve(name);
        Files.deleteIfExists(log);
        return log;
    }

    /** Whether a MangoHud launcher exists here, which is what makes a frame log possible at all. */
    public static boolean mangohudInstalled() {
        if (!PlatformInfo.LINUX) return false;
        List<Path> candidates = new ArrayList<>();
        candidates.add(Path.of("/usr/bin/mangohud"));
        candidates.add(Path.of("/usr/local/bin/mangohud"));
        String path = System.getenv("PATH");
        if (path != null) for (String part : path.split(java.io.File.pathSeparator)) {
            if (!part.isBlank()) candidates.add(Path.of(part, "mangohud"));
        }
        for (Path p : candidates) {
            try {
                if (Files.isRegularFile(p) && Files.isExecutable(p)) return true;
            } catch (Exception ignored) {
                // a path this process cannot look at is simply not the one
            }
        }
        return false;
    }

    /** The newest log that was written in the last few seconds, or null when no game is writing one now. */
    public static Path newestLiveLog() {
        Path dir = directory();
        if (!Files.isDirectory(dir)) return null;
        Path newest = null;
        long newestAt = 0;
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.csv")) {
            for (Path p : stream) {
                long at = Files.getLastModifiedTime(p).toMillis();
                if (at > newestAt) { newestAt = at; newest = p; }
            }
        } catch (Exception e) {
            Log.warn("frame log directory unreadable: " + Log.describe(e));
            return null;
        }
        if (newest == null) return null;
        return System.currentTimeMillis() - newestAt <= LIVE_WINDOW_MS ? newest : null;
    }

    /** The four things the Linux frame capture can be doing, the same four the Windows one has. */
    public enum CaptureState { NOT_STARTED, REFUSED, RUNNING_NO_FRAMES, READING }

    /**
     * Which of the four it is in right now. A missing MangoHud and a log that is being written but has no frames yet
     * are different states with different sentences, because they call for different things from the person reading.
     */
    public CaptureState state() {
        if (!PlatformInfo.LINUX) return CaptureState.NOT_STARTED;
        Path dir = directory();
        if (!Files.isDirectory(dir)) return CaptureState.NOT_STARTED;
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.csv")) {
            for (Path ignored : stream) { }   // reading it is the point: an unreadable directory throws below
        } catch (Exception e) {
            return CaptureState.REFUSED;
        }
        Path log = newestLiveLog();
        if (log == null) return CaptureState.NOT_STARTED;
        return tailFrameTimes(log).size() >= 2 ? CaptureState.READING : CaptureState.RUNNING_NO_FRAMES;
    }

    /** What is happening, in one sentence a person can act on. Empty only while frames are being read. */
    public String stateSentence() {
        Path dir = directory();
        switch (state()) {
            case READING:
                return "";
            case REFUSED:
                return T.fmt("The frame log directory {0} could not be read, so a log MangoHud writes there cannot be "
                        + "counted. Check that this account may read it.", dir.toString());
            case RUNNING_NO_FRAMES:
                Path log = newestLiveLog();
                return T.fmt("A game is writing a frame log ({0}) and it holds no frames yet, so there is nothing to "
                        + "count. A log MangoHud has just opened starts empty.",
                        log == null ? dir.toString() : log.getFileName().toString());
            default:
                return unavailableReason();
        }
    }

    /** This source is a Linux interface: on any other platform it was never an option, so it is not asked. */
    @Override public boolean applies() { return PlatformInfo.LINUX; }

    @Override public boolean available() { return newestLiveLog() != null; }

    @Override public String unavailableReason() {
        Path dir = directory();
        if (!PlatformInfo.LINUX) {
            // What was observed, not which system this is: the sentence used to name both platforms, and a reason that
            // names a platform is a claim about the machine it is printed on. The detail goes to the log.
            return Cause.of(Cause.NO_SENSOR, "this system has no MangoHud frame log");
        }
        if (!Files.isDirectory(dir)) {
            return T.fmt("no game launched from RYXO is writing a frame log ({0} does not exist), and MangoHud is {1}, so nothing here can count a game's frames",
                    dir.toString(),
                    T.t(mangohudInstalled() ? "installed but not running" : "not installed on this machine"));
        }
        Path newest = null;
        long newestAt = 0;
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.csv")) {
            for (Path p : stream) {
                long at = Files.getLastModifiedTime(p).toMillis();
                if (at > newestAt) { newestAt = at; newest = p; }
            }
        } catch (Exception e) {
            return "the frame log directory " + dir + " could not be read: " + Log.describe(e);
        }
        if (newest == null) {
            return "no game launched from RYXO has written a frame log in " + dir
                    + " yet, so there is no frame rate to read";
        }
        long age = (System.currentTimeMillis() - newestAt) / 1000;
        return "the newest frame log in " + dir + " (" + newest.getFileName() + ") is " + age
                + " seconds old, so no game is writing one now";
    }

    /** The last rows of the log as frame times in milliseconds, oldest first. */
    private static List<Double> tailFrameTimes(Path log) {
        List<Double> out = new ArrayList<>();
        try (RandomAccessFile raf = new RandomAccessFile(log.toFile(), "r")) {
            long len = raf.length();
            int take = (int) Math.min(len, 96 * 1024);
            raf.seek(len - take);
            byte[] bytes = new byte[take];
            raf.readFully(bytes);
            String text = new String(bytes, StandardCharsets.UTF_8);
            String[] lines = text.split("\n");
            for (int i = 1; i < lines.length; i++) {          // the first line may be cut in half
                String line = lines[i].trim();
                if (line.isEmpty()) continue;
                String[] parts = line.split(",");
                if (parts.length < 2) continue;
                try {
                    double ms = Double.parseDouble(parts[1].trim());
                    if (ms > 0 && ms < 5000) out.add(ms);
                } catch (NumberFormatException ignored) {
                    // a header row or a partial line: not a frame
                }
            }
        } catch (Exception e) {
            Log.warn("frame log unreadable: " + Log.describe(e));
        }
        if (out.size() > WINDOW_ROWS) out = out.subList(out.size() - WINDOW_ROWS, out.size());
        return out;
    }

    private static double mean(List<Double> values) {
        if (values.isEmpty()) return 0;
        double sum = 0;
        for (double v : values) sum += v;
        return sum / values.size();
    }

    /** The metrics this provider answers, so an absent capture reports each of them with the same sentence. */
    private static final String[] FRAME_METRICS = {"fps.current", "fps.average", "frametime.average", "fps.low1"};

    @Override public List<Reading> read() {
        List<Reading> out = new ArrayList<>();
        if (state() != CaptureState.READING) {
            // Never an empty list: an absent frame rate is a fact with a reason, and a blank row on the page says
            // nothing about why the figure is missing.
            String why = stateSentence();
            for (String id : FRAME_METRICS) {
                Metric m = Metric.describe(id);
                out.add(Reading.missing(id, m == null ? "" : m.unit, why));
            }
            return out;
        }
        Path log = newestLiveLog();
        if (log == null) return out;
        List<Double> frames = tailFrameTimes(log);
        if (frames.size() < 2) return out;
        String src = com.dsx.i18n.T.fmt("the MangoHud frame log {0}, {1} frames", log.getFileName(), frames.size());

        List<Double> current = frames.subList(Math.max(0, frames.size() - CURRENT_ROWS), frames.size());
        double currentMs = mean(current);
        double averageMs = mean(frames);

        List<Double> slowest = new ArrayList<>(frames);
        slowest.sort((a, b) -> Double.compare(b, a));         // longest frame first
        int take = Math.max(1, (int) Math.ceil(slowest.size() * 0.01));
        double lowMs = mean(slowest.subList(0, take));

        out.add(Reading.measured("fps.current", 1000.0 / currentMs, "fps", src));
        out.add(Reading.measured("fps.average", 1000.0 / averageMs, "fps", src));
        out.add(Reading.measured("frametime.average", averageMs, "ms", src));
        if (frames.size() >= 20) {
            out.add(Reading.measured("fps.low1", 1000.0 / lowMs, "fps",
                    src));
        }
        return out;
    }
}
